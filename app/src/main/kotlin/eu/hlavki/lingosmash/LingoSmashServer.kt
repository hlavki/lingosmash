package eu.hlavki.lingosmash

import eu.hlavki.lingosmash.api.v1.GetServerInfoRequest
import eu.hlavki.lingosmash.api.v1.TranslateRequest
import eu.hlavki.lingosmash.api.v1.TranslationServiceGrpc
import io.grpc.Context
import io.grpc.ManagedChannel
import io.grpc.Metadata
import io.grpc.Status
import io.grpc.StatusRuntimeException
import io.grpc.okhttp.OkHttpChannelBuilder
import io.grpc.stub.MetadataUtils
import java.net.URI
import java.net.URISyntaxException
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import eu.hlavki.lingosmash.api.v1.Formality as ApiFormality

/**
 * A LingoSmash server (`server/` of this repository, gRPC over HTTP/2): it holds the llama-servers and translates
 * itself, with the code this program has, so a request carries the text and its wishes, not a prompt. To the
 * program what [LlamaServer] is to a llama-server: made with an address and an API key, it asks at once what the
 * server runs; its calls block on the thread that makes them; [abort] ends the call under way from another
 * thread; [close] gives the connection up. Nothing it reports carries the text or the key.
 */
class LingoSmashServer(
    url: String,
    private val apiKey: String? = null,
    /** How long a translation goes on trying a server that cannot be reached any more, or cannot translate. */
    private val patience: Duration = Duration.ofSeconds(60),
) : AutoCloseable {
    val url: URI = parse(url)

    private val channel: ManagedChannel = OkHttpChannelBuilder.forAddress(this.url.host, this.url.port).let {
        if (this.url.scheme == "grpcs") it.useTransportSecurity() else it.usePlaintext()
    }.build()

    private val stub = TranslationServiceGrpc.newBlockingStub(channel).let { stub ->
        if (apiKey == null) {
            stub
        } else {
            val headers = Metadata().apply { put(AUTHORIZATION, "Bearer $apiKey") }
            stub.withInterceptors(MetadataUtils.newAttachHeadersInterceptor(headers))
        }
    }

    /** The server's version, its model and the prompt profile of the model, as GetServerInfo tells them. */
    val version: String
    val modelName: String
    val profile: Profile

    /**
     * Whether the server is older than the contract this program speaks: it does not say that its model takes a
     * form of address, or can tell which language a text is in, where the model's profile can. Such a server
     * (0.4.0 and before) ignores the form of address, the second language, the question which language a text is
     * in, `no_context` and `max_tokens`, without a word. With a model that can do neither (TranslateGemma) it cannot
     * be told.
     */
    val isOutdated: Boolean

    init {
        try {
            val info = call { stub.withDeadlineAfter(INFO_SECONDS, TimeUnit.SECONDS).getServerInfo(GetServerInfoRequest.getDefaultInstance()) }
            version = info.version
            modelName = info.model
            profile = Profile.byId(info.profile) ?: throw Failure(
                "the LingoSmash server at ${this.url} runs a model of the profile ${info.profile}, which this version of " +
                        "LingoSmash does not know: update it",
            )
            isOutdated = (profile.takesHints && !info.takesFormality) ||
                    (profile.languageQuestion() != null && !info.detectsSourceLanguage)
        } catch (e: Exception) {
            close()
            throw e
        }
    }

    /**
     * What TranslationDone said: [language] is the one the translation is in (the target, or the second language),
     * [source] what the model took the text for, when [translate] asked for it and the model could tell.
     */
    class Done(val complete: Boolean, val generatedTokens: Int, val language: Language, val source: Language?)

    /** A translation under way, with its call or between two of them, for [abort]. */
    private class UnderWay {
        val aborted = CountDownLatch(1)

        @Volatile
        var call: Context.CancellableContext? = null
    }

    @Volatile
    private var running: UnderWay? = null

    /**
     * Translates [text] into [target], or into [second] when the text already is in the target, with the wishes
     * of the command line and the window. [onPiece] gets each piece of the translation as it arrives, on this
     * thread; an exception from it ends the call. A call that sends nothing for a while is given up.
     *
     * No text is lost to a server that is busy, or that stops and starts again: the request is sent again, when the
     * server said to come back or a little later each time, for ten minutes and for [patience]. [onRetry] is told
     * why, and in how many seconds. A translation that broke off in the middle starts again only with [onRestart],
     * which forgets the pieces so far, and not for ever: it may be the text that brings the server down. Without
     * [onRestart], that is a failure.
     */
    fun translate(
        text: String,
        source: Language?,
        target: Language,
        second: Language? = null,
        formality: Formality? = null,
        context: Boolean = true,
        maxTokens: Int? = null,
        detectSource: Boolean = false,
        onRetry: (why: String, seconds: Int) -> Unit = { _, _ -> },
        onRestart: (() -> Unit)? = null,
        onPiece: (String) -> Unit,
    ): Done {
        val request = TranslateRequest.newBuilder()
            .setText(text)
            .setTargetLanguage(target.code)
            .setSourceLanguage(source?.code.orEmpty())
            .setSecondLanguage(second?.code.orEmpty())
            .setFormality(
                when (formality) {
                    Formality.FORMAL -> ApiFormality.FORMALITY_FORMAL
                    Formality.INFORMAL -> ApiFormality.FORMALITY_INFORMAL
                    null -> ApiFormality.FORMALITY_UNSPECIFIED
                },
            )
            .setNoContext(!context)
            .setMaxTokens(maxTokens ?: 0)
            .setDetectSourceLanguage(detectSource && source == null)
            .build()
        val underWay = UnderWay()
        running = underWay
        val started = System.nanoTime()
        var pause = 1
        var unanswered: Long? = null
        var restarts = 0
        try {
            while (true) {
                var hasPieces = false
                try {
                    return translate(request, target, underWay) { piece ->
                        hasPieces = true
                        onPiece(piece)
                    }
                } catch (e: ComeBack) {
                    val now = System.nanoTime()
                    // a server that answers is there: its trouble before that is over
                    if (e.seconds != null || hasPieces) unanswered = null
                    if (unanswered == null) pause = 1
                    val seconds = e.seconds ?: pause.also { pause = (pause * 2).coerceAtMost(LONGEST_PAUSE_SECONDS) }
                    val since = if (e.seconds != null) started else unanswered ?: now.also { unanswered = it }
                    val limit = if (e.seconds != null) Duration.ofSeconds(FIRST_ANSWER_SECONDS) else patience
                    val left = limit.toMillis() - TimeUnit.NANOSECONDS.toMillis(now - since)
                    if (seconds * 1000L > left) throw e
                    if (hasPieces) {
                        if (onRestart == null || ++restarts > MOST_RESTARTS) throw e
                        onRestart()
                    }
                    onRetry(e.message.orEmpty(), seconds)
                    // not everybody who was sent away in the same moment comes back in the same moment, nor after the limit
                    val wait = (seconds * 1000L + Random.nextLong(seconds * 250L)).coerceAtMost(left)
                    if (underWay.aborted.await(wait, TimeUnit.MILLISECONDS)) throw givenUp()
                    // gRPC waits longer and longer by itself before it connects again; the pause was ours
                    channel.resetConnectBackoff()
                }
            }
        } finally {
            running = null
        }
    }

    /** One call to Translate. */
    private fun translate(request: TranslateRequest, target: Language, underWay: UnderWay, onPiece: (String) -> Unit): Done {
        // the call belongs to this context: cancelling it (abort, the watchdog, the end of this function) ends the call
        val cancellable = Context.current().withCancellation()
        underWay.call = cancellable
        if (underWay.aborted.count == 0L) throw givenUp()
        var idle: ScheduledFuture<*>? = null
        fun waitFor(seconds: Long) {
            idle?.cancel(false)
            idle = watchdog.schedule({ cancellable.cancel(GaveUp(seconds)) }, seconds, TimeUnit.SECONDS)
        }
        try {
            return call(cancellable) {
                waitFor(FIRST_ANSWER_SECONDS)
                val answers = cancellable.call { stub.translate(request) }
                var done: Done? = null
                while (answers.hasNext()) {
                    waitFor(IDLE_SECONDS)
                    val answer = answers.next()
                    when {
                        answer.hasText() -> onPiece(answer.text)
                        answer.hasDone() -> done = answer.done.let {
                            Done(
                                it.complete, it.generatedTokens,
                                profile.languages.find(it.language) ?: target,
                                it.sourceLanguage.takeIf(String::isNotEmpty)?.let(profile.languages::find),
                            )
                        }
                    }
                }
                done ?: throw ComeBack("the LingoSmash server at $url ended its answer without finishing it", null)
            }
        } finally {
            idle?.cancel(false)
            underWay.call = null
            // an exception from onPiece, or a failure: the server's work for this call stops too
            cancellable.cancel(null)
        }
    }

    /** Ends the call under way, from another thread: nobody waits for it any more. */
    fun abort() {
        running?.let {
            it.aborted.countDown()
            it.call?.cancel(Aborted())
        }
    }

    override fun close() {
        channel.shutdownNow()
    }

    /** [block], with what the call can end with turned into a [Failure] in the user's words. */
    private fun <T> call(context: Context.CancellableContext? = null, block: () -> T): T = try {
        block()
    } catch (e: StatusRuntimeException) {
        throw failureOf(e, context?.cancellationCause())
    }

    private fun failureOf(e: StatusRuntimeException, cancelled: Throwable?): Failure {
        val status = e.status
        val said = status.description?.take(200).orEmpty()
        val comeBack = e.trailers?.get(RETRY_AFTER)?.toIntOrNull()?.coerceIn(1, 600)
        if (status.code == Status.Code.RESOURCE_EXHAUSTED && comeBack != null) {
            return ComeBack("the LingoSmash server at $url: too many requests", comeBack)
        }
        if (status.code == Status.Code.UNAVAILABLE) {
            return ComeBack(
                status.cause?.let { "cannot reach the LingoSmash server at $url: ${it.message ?: "connection refused"}" }
                    ?: "the LingoSmash server at $url: $said",
                comeBack,
            )
        }
        return Failure(
            when (status.code) {
                Status.Code.CANCELLED -> when (cancelled) {
                    is GaveUp -> "the LingoSmash server at $url sent nothing for ${cancelled.seconds} s; gave it up"
                    else -> return givenUp()
                }

                Status.Code.INVALID_ARGUMENT -> "the LingoSmash server at $url refuses the request: $said"
                Status.Code.UNAUTHENTICATED -> if (apiKey == null) {
                    "the LingoSmash server at $url wants an API key: give it in \$LINGOSMASH_SERVER_KEY or the window's settings"
                } else {
                    "the LingoSmash server at $url does not take the API key of \$LINGOSMASH_SERVER_KEY or the window's settings"
                }

                Status.Code.RESOURCE_EXHAUSTED -> "the LingoSmash server at $url: too many requests: try again in a minute"
                Status.Code.DEADLINE_EXCEEDED -> "the LingoSmash server at $url did not answer in time"
                Status.Code.UNIMPLEMENTED -> "the server at $url is no LingoSmash server this version can talk to"
                else -> "the LingoSmash server at $url failed (${status.code})" + if (said.isEmpty()) "" else ": $said"
            },
        )
    }

    private fun givenUp() = Failure("the call to the LingoSmash server at $url was given up")

    /** The server cannot translate now; the same request may do later: in [seconds], when the server said so. */
    private class ComeBack(message: String, val seconds: Int?) : Failure(message)

    /** Why a call was cancelled: nothing came for [seconds]. */
    private class GaveUp(val seconds: Long) : RuntimeException(null, null, false, false)

    /** Why a call was cancelled: [abort]. */
    private class Aborted : RuntimeException(null, null, false, false)

    companion object {
        /** gRPC's port of a LingoSmash server (its quarkus.http.port), and that of a TLS proxy in front of it. */
        private const val PORT = 8070
        private const val TLS_PORT = 443

        /** GetServerInfo asks the server's llama-server too: as long as [LlamaServer] waits for /props. */
        private const val INFO_SECONDS = 30L

        /** The first piece can take as long as a model's load on the server, then each the next as llama-server's. */
        private const val FIRST_ANSWER_SECONDS = 600L
        private const val IDLE_SECONDS = 120L

        private const val LONGEST_PAUSE_SECONDS = 15

        /** How often a translation that broke off in the middle starts again. */
        private const val MOST_RESTARTS = 3

        /** When a client that was sent away may come back, in seconds (`proto/`, Translate). */
        private val RETRY_AFTER: Metadata.Key<String> = Metadata.Key.of("lingosmash-retry-after", Metadata.ASCII_STRING_MARSHALLER)

        private val AUTHORIZATION: Metadata.Key<String> = Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER)

        /** Gives up calls that stall; one daemon thread for every server. */
        private val watchdog = Executors.newSingleThreadScheduledExecutor { Thread(it, "lingosmash-server-watchdog").apply { isDaemon = true } }

        /** Whether [url] names a LingoSmash server, by its scheme: grpc://host:8070, or grpcs://host. */
        fun isNamedBy(url: String): Boolean = url.trim().substringBefore("://").lowercase() in setOf("grpc", "grpcs")

        /**
         * The address with its port: 8070 for grpc://, 443 for grpcs://. A path is a usage error: a gRPC method has
         * its own, and nothing can go in front of it. So is a port no connection can have, which [URI] lets through.
         */
        fun parse(url: String): URI {
            val uri = try {
                URI(url.trim())
            } catch (_: URISyntaxException) {
                null
            }
            val scheme = uri?.scheme?.lowercase()
            if (uri == null || scheme !in setOf("grpc", "grpcs") || uri.host == null || (uri.port != -1 && uri.port !in 1..65535) ||
                uri.path.orEmpty().trimEnd('/').isNotEmpty() || uri.query != null || uri.fragment != null || uri.userInfo != null
            ) {
                throw usageError("--server takes a LingoSmash server as grpc://host:8070 or grpcs://host, without a path, not \"$url\"")
            }
            val port = if (uri.port != -1) uri.port else if (scheme == "grpcs") TLS_PORT else PORT
            return URI(scheme, null, uri.host, port, null, null, null)
        }
    }
}
