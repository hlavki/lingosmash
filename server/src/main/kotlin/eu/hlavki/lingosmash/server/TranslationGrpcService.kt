package eu.hlavki.lingosmash.server

import eu.hlavki.lingosmash.api.v1.GetServerInfoRequest
import eu.hlavki.lingosmash.api.v1.GetServerInfoResponse
import eu.hlavki.lingosmash.api.v1.ListLanguagesRequest
import eu.hlavki.lingosmash.api.v1.ListLanguagesResponse
import eu.hlavki.lingosmash.api.v1.FormattedPiece
import eu.hlavki.lingosmash.api.v1.TranslateDocumentRequest
import eu.hlavki.lingosmash.api.v1.TranslateDocumentResponse
import eu.hlavki.lingosmash.api.v1.TranslateRequest
import eu.hlavki.lingosmash.api.v1.TranslateResponse
import eu.hlavki.lingosmash.api.v1.TranslatedText
import eu.hlavki.lingosmash.api.v1.TranslationDone
import eu.hlavki.lingosmash.api.v1.TranslationService
import eu.hlavki.lingosmash.Formality
import eu.hlavki.lingosmash.FormattedText
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.Profile
import eu.hlavki.lingosmash.Translator
import eu.hlavki.lingosmash.WrappedLines
import io.grpc.Status
import io.micrometer.core.instrument.MeterRegistry
import io.quarkus.grpc.GrpcService
import io.smallrye.common.annotation.Blocking
import io.smallrye.mutiny.Multi
import io.smallrye.mutiny.Uni
import org.eclipse.microprofile.config.inject.ConfigProperty
import org.jboss.logging.Logger
import eu.hlavki.lingosmash.Piece as TextPiece
import eu.hlavki.lingosmash.api.v1.Formality as ApiFormality
import eu.hlavki.lingosmash.api.v1.FormattedText as ApiFormattedText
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
    private val config: ServerConfig,
    @param:ConfigProperty(name = "quarkus.application.version") private val version: String,
) : TranslationService {
    init {
        registry.gauge("lingosmash.queue.length", backend) { it.line.length.toDouble() }
        registry.gauge("lingosmash.queue.expected.wait.seconds", backend) { it.line.expectedWait }
    }

    @Blocking
    override fun translate(request: TranslateRequest): Multi<TranslateResponse> = refusing {
        val profile = backend.model().profile
        // joined first: the length, the paragraphs, the watch for a copy and the language question all read it so
        val text = (if (request.joinWrappedLines) WrappedLines.join(request.text) else request.text).trim()
        if (text.isEmpty()) throw RequestException("the text is empty")
        if (text.length > MAX_TEXT_LENGTH) throw RequestException("the text has ${text.length} characters, more than $MAX_TEXT_LENGTH")
        val second = request.secondLanguage.takeIf(String::isNotBlank)?.let { language(profile, it, "second") }
        backend.translate(
            text, source(profile, request.sourceLanguage), language(profile, request.targetLanguage, "target"), profile,
            formality(request.formality), second, request.detectSourceLanguage,
            context = !request.noContext,
            maxTokens = maxTokens(request.maxTokens),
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
    }

    @Blocking
    override fun translateDocument(request: TranslateDocumentRequest): Multi<TranslateDocumentResponse> = refusing {
        val profile = backend.model().profile
        val texts = request.textsList.map(::textOf)
        if (texts.isEmpty()) throw RequestException("there is no text to translate")
        texts.indexOfFirst { it.plain.isBlank() }.let { if (it >= 0) throw RequestException("text ${it + 1} has no words") }
        // by its number the client knows where an answer's piece belongs
        request.textsList.indexOfFirst { !hasOwnFormats(it) }.let {
            if (it >= 0) throw RequestException("the formats of text ${it + 1} are not numbers from 1 on, each on one piece")
        }
        val length = texts.sumOf { it.plain.length }
        if (length > MAX_TEXT_LENGTH) throw RequestException("the texts have $length characters, more than $MAX_TEXT_LENGTH: send fewer at once")
        // what is read of them: whatever else a client sends would stay here for as long as the request waits
        val before = Translator.textsBefore(request.textsBeforeList, request.textsBeforeCount)
        backend.translateDocument(
            texts, before, source(profile, request.sourceLanguage), language(profile, request.targetLanguage, "target"),
            profile, formality(request.formality),
            context = !request.noContext,
            maxTokens = maxTokens(request.maxTokens),
        )
            .map { piece ->
                val response = TranslateDocumentResponse.newBuilder()
                when (piece) {
                    is DocumentPiece.Waiting -> response.setWaiting(ApiWaiting.getDefaultInstance())
                    is DocumentPiece.Text -> {
                        registry.counter("lingosmash.generated.tokens").increment(piece.generatedTokens.toDouble())
                        response.setText(answerOf(piece))
                    }
                }.build()
            }
    }

    /** A document's text as core has it, each format by the client's number. */
    private fun textOf(text: ApiFormattedText) =
        FormattedText(text.piecesList.map { piece -> TextPiece(piece.text.ifEmpty { null }, piece.format.takeIf { it != 0 }) })

    /** Whether every format of [text] is a number above 0 of its own; a piece without words must have one, 0 is the others'. */
    private fun hasOwnFormats(text: ApiFormattedText): Boolean {
        val formats = text.piecesList.filter { it.format != 0 || it.text.isEmpty() }.map { it.format }
        return formats.all { it > 0 } && formats.distinct().size == formats.size
    }

    private fun answerOf(piece: DocumentPiece.Text): TranslatedText.Builder {
        val answer = TranslatedText.newBuilder().setGeneratedTokens(piece.generatedTokens)
        val translation = piece.translation ?: return answer.setTooLong(true)
        val pieces = translation.pieces.map { FormattedPiece.newBuilder().setText(it.text.orEmpty()).setFormat(it.format ?: 0).build() }
        return answer.setTranslation(ApiFormattedText.newBuilder().addAllPieces(pieces))
            .setFormattingKept(translation.formatKept).setComplete(translation.complete)
    }

    /**
     * The [answer] to a request that translates, counted, and with what it can end with as the status a client reads:
     * what is wrong with the request, a llama-server that is not there, a line too long to wait in. A request
     * refused before it is an answer is not counted.
     */
    private fun <T : Any> refusing(answer: () -> Multi<T>): Multi<T> = try {
        answer()
            .onCompletion().invoke { count("ok") }
            .onCancellation().invoke { count("cancelled") }
            .onFailure().invoke { e -> count(if (e is BusyException) "busy" else "failed") }
            .onFailure(BusyException::class.java).transform { busy(it as BusyException) }
            .onFailure(BackendException::class.java).transform { unavailable(it as BackendException) }
            .onFailure(RequestException::class.java).transform { invalid(it.message.orEmpty()) }
    } catch (e: RequestException) {
        Multi.createFrom().failure(invalid(e.message.orEmpty()))
    } catch (e: BackendException) {
        Multi.createFrom().failure(unavailable(e))
    }

    /** The language the request names as its [role], by its code or English name. */
    private fun language(profile: Profile, name: String, role: String): Language =
        profile.languages.find(name) ?: throw RequestException("unknown $role language \"$name\" (ListLanguages lists them)")

    /**
     * A model that needs the source must be given it; one that detects it is told a source that is given
     * (Profile.sourceNote), so that a word spelled alike in two languages is read in the right one.
     */
    private fun source(profile: Profile, name: String): Language? {
        if (name.isNotBlank()) return language(profile, name, "source")
        if (profile.needsSource) throw RequestException("the server's model needs source_language")
        return null
    }

    private fun formality(asked: ApiFormality): Formality? = when (asked) {
        ApiFormality.FORMALITY_FORMAL -> Formality.FORMAL
        ApiFormality.FORMALITY_INFORMAL -> Formality.INFORMAL
        // unspecified, or a value of a newer client's: as the model chooses
        else -> null
    }

    private fun maxTokens(asked: Int): Int? {
        if (asked < 0) throw RequestException("max_tokens is $asked: 0 or more")
        return asked.takeIf { it > 0 }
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
            .setLicence(config.licence().orElse(""))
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
