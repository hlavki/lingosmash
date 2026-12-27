package eu.hlavki.lingosmash

import eu.hlavki.lingosmash.api.v1.FormattedPiece
import eu.hlavki.lingosmash.api.v1.FormattedText
import eu.hlavki.lingosmash.api.v1.GetServerInfoRequest
import eu.hlavki.lingosmash.api.v1.GetServerInfoResponse
import eu.hlavki.lingosmash.api.v1.TranslateDocumentRequest
import eu.hlavki.lingosmash.api.v1.TranslateDocumentResponse
import eu.hlavki.lingosmash.api.v1.TranslateRequest
import eu.hlavki.lingosmash.api.v1.TranslateResponse
import eu.hlavki.lingosmash.api.v1.TranslatedText
import eu.hlavki.lingosmash.api.v1.TranslationDone
import eu.hlavki.lingosmash.api.v1.TranslationServiceGrpc
import eu.hlavki.lingosmash.api.v1.Waiting
import io.grpc.InsecureServerCredentials
import io.grpc.Metadata
import io.grpc.Server
import io.grpc.ServerCall
import io.grpc.ServerCallHandler
import io.grpc.ServerInterceptor
import io.grpc.ServerInterceptors
import io.grpc.Status
import io.grpc.okhttp.OkHttpServerBuilder
import io.grpc.stub.ServerCallStreamObserver
import io.grpc.stub.StreamObserver
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

/**
 * A LingoSmash server for the tests: gRPC on 127.0.0.1 with the contract of `proto/`, made with grpc-okhttp's own
 * server. It runs a "Hy-MT3 7B" ([profile]) and "translates" as the real server's fake llama-server does, by naming
 * the target before the text word by word: "[Slovak] Good morning". A text that says it is in the target
 * ("Slovak: Dobrý deň") goes into the second language when the request names one. A document's text keeps its
 * pieces, after the target's name; one that begins with "Long" is too long. It keeps every request and the
 * authorization each came with, and answers what it is told to fail with in the server's own words.
 */
class FakeLingoSmashServer(
    /** The key it wants, as the server's `lingosmash.api-keys`; null: none. */
    private val apiKey: String? = null,
) : AutoCloseable {
    @Volatile
    var profile: String = "hymt3-7b"

    /** What every call to Translate ends with instead of a translation, or null. */
    @Volatile
    var failWith: Status? = null

    /**
     * What the next calls to Translate end with, one each, before one is translated: a status, the seconds after
     * which to come back (null: not said), and how many pieces are sent before.
     */
    val refusals = ConcurrentLinkedQueue<Refusal>()

    class Refusal(val status: Status, val retryAfter: Int? = null, val pieces: Int = 0)

    /**
     * Answers GetServerInfo as server 0.4.0 did, before the contract had more than the text and its languages: a
     * version, the model, its profile and whether it needs the source, nothing of a form of address or detection.
     */
    @Volatile
    var outdated = false

    /** A pause before each piece, so that a call can be aborted in the middle. */
    @Volatile
    var pieceDelay: Long = 0

    /** Makes something else of a document's text than its translation. */
    @Volatile
    var spoil: (TranslatedText.Builder) -> Unit = {}

    /** The licence of LingoSmash Enterprise it was given, as `lingosmash.licence` of the server; empty: none. */
    @Volatile
    var licence = ""

    /** Whether it answers GetServerInfo; one whose llama-server is away does not. */
    @Volatile
    var isAway = false

    /** How often it was asked what it is. */
    val asked = AtomicInteger()

    val requests = CopyOnWriteArrayList<TranslateRequest>()
    val documentRequests = CopyOnWriteArrayList<TranslateDocumentRequest>()
    val authorizations = CopyOnWriteArrayList<String?>()

    /** Counted down when a client gave up a translation under way. */
    val cancelled = CountDownLatch(1)

    private val languages get() = Profile.byId(profile)?.languages ?: Languages.HYMT3

    private val service = object : TranslationServiceGrpc.TranslationServiceImplBase() {
        override fun getServerInfo(request: GetServerInfoRequest, answer: StreamObserver<GetServerInfoResponse>) {
            asked.incrementAndGet()
            if (isAway) return answer.onError(Status.UNAVAILABLE.withDescription("no llama-server answers").asRuntimeException())
            val info = GetServerInfoResponse.newBuilder().setModel("Hy-MT3-7B-IQ2.gguf").setProfile(profile).setNeedsSourceLanguage(false)
            answer.onNext(
                if (outdated) info.setVersion("0.4.0").build()
                else info.setVersion("0.9.0").setTakesFormality(true).setDetectsSourceLanguage(true).setLicence(licence).build(),
            )
            answer.onCompleted()
        }

        override fun translate(request: TranslateRequest, answer: StreamObserver<TranslateResponse>) {
            requests += request
            (answer as ServerCallStreamObserver<TranslateResponse>).setOnCancelHandler { cancelled.countDown() }
            failWith?.let { return answer.onError(it.asRuntimeException()) }
            val refusal = refusals.poll()
            val target = languages.find(request.targetLanguage)!!
            val second = request.secondLanguage.takeIf(String::isNotEmpty)?.let(languages::find)
            val into = if (second != null && request.text.startsWith("${target.name}: ")) second else target
            val words = "[${into.name}] ${request.text}".split(" ")
            val sent = if (request.maxTokens > 0) words.take(request.maxTokens) else words
            // waiting for its turn, as the server says every few seconds
            answer.onNext(TranslateResponse.newBuilder().setWaiting(Waiting.getDefaultInstance()).build())
            for ((i, word) in sent.withIndex()) {
                if (i == refusal?.pieces) break
                if (pieceDelay > 0) Thread.sleep(pieceDelay)
                if (answer.isCancelled) return
                answer.onNext(TranslateResponse.newBuilder().setText(if (i == 0) word else " $word").build())
            }
            if (refusal != null) {
                val trailers = Metadata()
                refusal.retryAfter?.let { trailers.put(RETRY_AFTER, it.toString()) }
                return answer.onError(refusal.status.asRuntimeException(trailers))
            }
            val done = TranslationDone.newBuilder().setComplete(sent.size == words.size).setGeneratedTokens(sent.size)
                .setSeconds(0.5).setLanguage(into.code)
            if (request.detectSourceLanguage) done.setSourceLanguage(if (into == target) "en" else target.code)
            answer.onNext(TranslateResponse.newBuilder().setDone(done).build())
            answer.onCompleted()
        }

        override fun translateDocument(request: TranslateDocumentRequest, answer: StreamObserver<TranslateDocumentResponse>) {
            // a server before documents has no such method
            if (outdated) return super.translateDocument(request, answer)
            documentRequests += request
            (answer as ServerCallStreamObserver<TranslateDocumentResponse>).setOnCancelHandler { cancelled.countDown() }
            val refusal = refusals.poll()
            val target = languages.find(request.targetLanguage)!!
            answer.onNext(TranslateDocumentResponse.newBuilder().setWaiting(Waiting.getDefaultInstance()).build())
            for ((i, text) in request.textsList.withIndex()) {
                if (i == refusal?.pieces) break
                if (pieceDelay > 0) Thread.sleep(pieceDelay)
                if (answer.isCancelled) return
                val translated = TranslatedText.newBuilder()
                if (text.piecesList.first().text.startsWith("Long")) {
                    translated.tooLong = true
                } else {
                    translated.setTranslation(FormattedText.newBuilder().addPieces(FormattedPiece.newBuilder().setText("[${target.name}] ")).addAllPieces(text.piecesList))
                        .setFormattingKept(true).setComplete(true).setGeneratedTokens(2)
                }
                answer.onNext(TranslateDocumentResponse.newBuilder().setText(translated.also(spoil)).build())
            }
            if (refusal != null) {
                val trailers = Metadata()
                refusal.retryAfter?.let { trailers.put(RETRY_AFTER, it.toString()) }
                return answer.onError(refusal.status.asRuntimeException(trailers))
            }
            answer.onCompleted()
        }
    }

    /** The key's check, in the words of the server's ApiKeyInterceptor; it keeps what each call carried. */
    private val keys = object : ServerInterceptor {
        override fun <Q, A> interceptCall(call: ServerCall<Q, A>, headers: Metadata, next: ServerCallHandler<Q, A>): ServerCall.Listener<Q> {
            val given = headers.get(AUTHORIZATION)
            authorizations += given
            if (apiKey != null && given != "Bearer $apiKey") {
                call.close(Status.UNAUTHENTICATED.withDescription("an API key is needed: Authorization: Bearer KEY"), Metadata())
                return object : ServerCall.Listener<Q>() {}
            }
            return next.startCall(call, headers)
        }
    }

    private val server: Server = OkHttpServerBuilder.forPort(0, InsecureServerCredentials.create())
        .addService(ServerInterceptors.intercept(service, keys))
        .build()
        .start()

    /** Its address, as `--server` takes it. */
    val url: String get() = "grpc://127.0.0.1:${server.port}"

    override fun close() {
        server.shutdownNow()
    }

    private companion object {
        val RETRY_AFTER: Metadata.Key<String> = Metadata.Key.of("lingosmash-retry-after", Metadata.ASCII_STRING_MARSHALLER)
        val AUTHORIZATION: Metadata.Key<String> = Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER)
    }
}
