package eu.hlavki.lingosmash.server

import eu.hlavki.lingosmash.api.v1.GetServerInfoRequest
import eu.hlavki.lingosmash.api.v1.GetServerInfoResponse
import eu.hlavki.lingosmash.api.v1.ListLanguagesRequest
import eu.hlavki.lingosmash.api.v1.ListLanguagesResponse
import eu.hlavki.lingosmash.api.v1.TranslateRequest
import eu.hlavki.lingosmash.api.v1.TranslateResponse
import eu.hlavki.lingosmash.api.v1.TranslationDone
import eu.hlavki.lingosmash.api.v1.TranslationService
import eu.hlavki.lingosmash.Formality
import eu.hlavki.lingosmash.WrappedLines
import io.grpc.Status
import io.micrometer.core.instrument.MeterRegistry
import io.quarkus.grpc.GrpcService
import io.smallrye.common.annotation.Blocking
import io.smallrye.mutiny.Multi
import io.smallrye.mutiny.Uni
import org.eclipse.microprofile.config.inject.ConfigProperty
import org.jboss.logging.Logger
import eu.hlavki.lingosmash.api.v1.Formality as ApiFormality
import eu.hlavki.lingosmash.api.v1.Language as ApiLanguage
import eu.hlavki.lingosmash.api.v1.Waiting as ApiWaiting

/**
 * `lingosmash.v1.TranslationService` of `proto/lingosmash/v1/translator.proto`. The methods run on worker
 * threads (`@Blocking`): the first call asks the llama-server for its model.
 */
@GrpcService
class TranslationGrpcService(
    private val backend: LlamaServerBackend,
    private val registry: MeterRegistry,
    @param:ConfigProperty(name = "quarkus.application.version") private val version: String,
) : TranslationService {
    init {
        registry.gauge("lingosmash.queue.length", backend) { it.line.length.toDouble() }
        registry.gauge("lingosmash.queue.expected.wait.seconds", backend) { it.line.expectedWait }
    }

    @Blocking
    override fun translate(request: TranslateRequest): Multi<TranslateResponse> {
        val profile = try {
            backend.model().profile
        } catch (e: BackendException) {
            return Multi.createFrom().failure(unavailable(e))
        }
        // joined first: the length, the paragraphs, the watch for a copy and the language question all read it so
        val text = (if (request.joinWrappedLines) WrappedLines.join(request.text) else request.text).trim()
        if (text.isEmpty()) return Multi.createFrom().failure(invalid("the text is empty"))
        if (request.maxTokens < 0) return Multi.createFrom().failure(invalid("max_tokens is ${request.maxTokens}: 0 or more"))
        if (text.length > MAX_TEXT_LENGTH) return Multi.createFrom()
            .failure(invalid("the text has ${text.length} characters, more than $MAX_TEXT_LENGTH"))
        val target = profile.languages.find(request.targetLanguage)
            ?: return Multi.createFrom()
                .failure(invalid("unknown target language \"${request.targetLanguage}\" (ListLanguages lists them)"))
        // A model that needs the source must be given it; one that detects it is told a source that is given
        // (Profile.sourceNote), so that a word spelled alike in two languages is read in the right one.
        val source = if (request.sourceLanguage.isBlank()) {
            if (profile.needsSource) return Multi.createFrom().failure(invalid("the server's model needs source_language"))
            null
        } else {
            profile.languages.find(request.sourceLanguage)
                ?: return Multi.createFrom()
                    .failure(invalid("unknown source language \"${request.sourceLanguage}\" (ListLanguages lists them)"))
        }
        val formality = when (request.formality) {
            ApiFormality.FORMALITY_FORMAL -> Formality.FORMAL
            ApiFormality.FORMALITY_INFORMAL -> Formality.INFORMAL
            // unspecified, or a value of a newer client's: as the model chooses
            else -> null
        }
        val second = if (request.secondLanguage.isBlank()) {
            null
        } else {
            profile.languages.find(request.secondLanguage)
                ?: return Multi.createFrom()
                    .failure(invalid("unknown second language \"${request.secondLanguage}\" (ListLanguages lists them)"))
        }
        return backend.translate(
            text, source, target, profile, formality, second, request.detectSourceLanguage,
            context = !request.noContext,
            maxTokens = request.maxTokens.takeIf { it > 0 },
        )
            .map { piece ->
                when (piece) {
                    is Piece.Text -> TranslateResponse.newBuilder().setText(piece.text).build()
                    is Piece.Waiting -> TranslateResponse.newBuilder().setWaiting(ApiWaiting.getDefaultInstance()).build()
                    is Piece.Done -> {
                        registry.counter("lingosmash.generated.tokens").increment(piece.generatedTokens.toDouble())
                        TranslateResponse.newBuilder().setDone(
                            TranslationDone.newBuilder().setComplete(piece.complete).setGeneratedTokens(piece.generatedTokens)
                                .setSeconds(piece.seconds).setLanguage(piece.language.code)
                                .setSourceLanguage(piece.source?.code.orEmpty()),
                        ).build()
                    }
                }
            }
            .onCompletion().invoke { count("ok") }
            .onCancellation().invoke { count("cancelled") }
            .onFailure().invoke { e -> count(if (e is BusyException) "busy" else "failed") }
            .onFailure(BusyException::class.java).transform { busy(it as BusyException) }
            .onFailure(BackendException::class.java).transform { unavailable(it as BackendException) }
            .onFailure(RequestException::class.java).transform { invalid(it.message.orEmpty()) }
    }

    @Blocking
    override fun listLanguages(request: ListLanguagesRequest): Uni<ListLanguagesResponse> = Uni.createFrom().item {
        val languages = try {
            backend.model().profile.languages.all
        } catch (e: BackendException) {
            throw unavailable(e)
        }
        ListLanguagesResponse.newBuilder()
            .addAllLanguages(languages.map { ApiLanguage.newBuilder().setCode(it.code).setName(it.name).build() })
            .build()
    }

    @Blocking
    override fun getServerInfo(request: GetServerInfoRequest): Uni<GetServerInfoResponse> = Uni.createFrom().item {
        val model = try {
            backend.model()
        } catch (e: BackendException) {
            throw unavailable(e)
        }
        GetServerInfoResponse.newBuilder()
            .setVersion(version)
            .setModel(model.name)
            .setProfile(model.profile.id)
            .setNeedsSourceLanguage(model.profile.needsSource)
            .setTakesFormality(model.profile.takesHints)
            .setDetectsSourceLanguage(model.profile.languageQuestion() != null)
            .build()
    }

    private fun count(outcome: String) = registry.counter("lingosmash.translations", "outcome", outcome).increment()

    private fun invalid(message: String) = Status.INVALID_ARGUMENT.withDescription(message).asRuntimeException()

    /** The client reads the server's words; the operator finds what happened, addresses and all, in the log. */
    private fun unavailable(e: BackendException): RuntimeException {
        log.warnf("unavailable: %s", e.detail ?: e.message)
        return Status.UNAVAILABLE.withDescription(e.message).asRuntimeException()
    }

    /** UNAVAILABLE, which every client reads with the server's words, and when to come back, for one that does. */
    private fun busy(e: BusyException): RuntimeException =
        Status.UNAVAILABLE.withDescription(e.message).asRuntimeException(retryAfter(e.retryAfter))

    companion object {
        /** About ten pages, translated paragraph by paragraph. */
        const val MAX_TEXT_LENGTH = 20_000

        private val log: Logger = Logger.getLogger(TranslationGrpcService::class.java)
    }
}
