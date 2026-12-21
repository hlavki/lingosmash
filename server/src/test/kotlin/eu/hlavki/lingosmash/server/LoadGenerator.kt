package eu.hlavki.lingosmash.server

import eu.hlavki.lingosmash.api.v1.TranslateRequest
import eu.hlavki.lingosmash.api.v1.TranslationServiceGrpc
import io.grpc.ManagedChannelBuilder
import org.json.JSONObject
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.ceil

/** A text of the public corpus and the language it goes into. */
class LoadText(val text: String, val target: String)

/** How one translation ended for the client that waited for it; times in seconds. */
class Outcome(
    val index: Int,
    val toFirst: Double,
    val toLast: Double,
    val tokens: Int,
    val pieces: Int,
    val translation: String,
    val error: String?,
)

/** What [clients] at once got: the [outcomes] of the texts, and the tokens a second of all clients together. */
class Load(val clients: Int, val outcomes: List<Outcome>, val tokensPerSecond: Double) {
    private val good = outcomes.filter { it.error == null }
    val errors = outcomes.size - good.size

    fun toFirst(percent: Int) = percentile(good.map { it.toFirst }, percent)

    fun toLast(percent: Int) = percentile(good.map { it.toLast }, percent)

    /** Tokens a second as one client sees them, from the first piece to the last. */
    fun perRequest(percent: Int) =
        percentile(good.filter { it.tokens > 1 && it.toLast > it.toFirst }.map { (it.tokens - 1) / (it.toLast - it.toFirst) }, percent)

    /** How many translations are not word for word those of [alone], of the texts both translated. */
    fun changedFrom(alone: Load): Int {
        val expected = alone.outcomes.filter { it.error == null }.associate { it.index to it.translation }
        return good.count { outcome -> expected[outcome.index]?.let { it != outcome.translation } ?: false }
    }

    companion object {
        /** The smallest of [values] that [percent] % of them do not exceed; NaN for none. */
        fun percentile(values: List<Double>, percent: Int): Double =
            if (values.isEmpty()) Double.NaN else values.sorted()[(ceil(values.size * percent / 100.0).toInt() - 1).coerceAtLeast(0)]
    }
}

/**
 * Puts a load on [translate], which gives the pieces of a translation to its last argument as they come and returns
 * the model's count of tokens. A closed loop: each client asks for the next text once it has its translation.
 */
class LoadGenerator(private val texts: List<LoadText>, private val translate: (LoadText, (String) -> Unit) -> Int) {
    /**
     * Every text once, by [clients] at the same time. The clients go on from the first text again until the last one
     * is done, so that all of them are translated under the same load; those repeats count in no percentile.
     */
    fun run(clients: Int): Load {
        val next = AtomicInteger()
        val left = AtomicInteger(texts.size)
        val outcomes = ConcurrentLinkedQueue<Outcome>()
        val pieces = AtomicInteger()
        val started = System.nanoTime()
        val finished = AtomicReference<Long>()
        val piecesThen = AtomicInteger()
        val workers = List(clients) {
            Thread.ofVirtual().start {
                while (left.get() > 0) {
                    val index = next.getAndIncrement()
                    val outcome = ask(index % texts.size, pieces)
                    if (index >= texts.size) continue
                    outcomes += outcome
                    if (left.decrementAndGet() == 0) {
                        // the pieces first: one that comes in between is left out, and adds no speed
                        piecesThen.set(pieces.get())
                        finished.set(System.nanoTime())
                    }
                }
            }
        }
        workers.forEach { it.join() }
        val good = outcomes.filter { it.error == null }
        // tokens under way at the end count too, by their pieces: a piece is a token, but for a character of several
        val tokensPerPiece = good.sumOf { it.tokens }.toDouble() / good.sumOf { it.pieces }.coerceAtLeast(1)
        return Load(clients, outcomes.toList(), piecesThen.get() * tokensPerPiece / ((finished.get() - started) / 1e9))
    }

    private fun ask(index: Int, pieces: AtomicInteger): Outcome {
        val started = System.nanoTime()
        var first: Long? = null
        var count = 0
        val translation = StringBuilder()
        fun since(time: Long) = (time - started) / 1e9
        return try {
            val tokens = translate(texts[index]) { piece ->
                first = first ?: System.nanoTime()
                pieces.incrementAndGet()
                count++
                translation.append(piece)
            }
            val now = System.nanoTime()
            Outcome(index, since(first ?: now), since(now), tokens, count, translation.toString(), null)
        } catch (e: Exception) {
            val now = System.nanoTime()
            Outcome(index, since(first ?: now), since(now), 0, count, translation.toString(), e.message ?: e.toString())
        }
    }
}

/**
 * The load test of a running LingoSmash server, started by server/scripts/load-test.sh:
 * HOST:PORT CLIENTS[,CLIENTS...] TEXTS RESULT CORPUS... Prints a line for each number of clients and writes every
 * outcome, with its translation of the public corpus, to RESULT as JSON lines.
 */
fun main(args: Array<String>) {
    val (address, clients, count, result) = args
    val texts = corpus(args.drop(4).map(Path::of), count.toInt())
    val channel = ManagedChannelBuilder.forTarget(address).usePlaintext().build()
    val generator = LoadGenerator(texts) { text, onPiece ->
        val request = TranslateRequest.newBuilder().setText(text.text).setSourceLanguage("en").setTargetLanguage(text.target).build()
        var tokens = 0
        TranslationServiceGrpc.newBlockingStub(channel).withDeadlineAfter(10, TimeUnit.MINUTES).translate(request).forEach {
            if (it.hasText()) onPiece(it.text) else tokens = it.done.generatedTokens
        }
        tokens
    }
    println("clients  tokens/s  per request  first word p50/p95  whole text p50/p95  errors  changed")
    var alone: Load? = null
    Files.newBufferedWriter(Path.of(result)).use { out ->
        for (load in clients.split(',').asSequence().map { generator.run(it.toInt()) }) {
            if (load.clients == 1) alone = load
            println(
                String.format(
                    Locale.ROOT, "%7d  %8.1f  %11.1f  %8.2f / %5.2f s  %8.2f / %5.2f s  %6d  %s", load.clients, load.tokensPerSecond,
                    load.perRequest(50), load.toFirst(50), load.toFirst(95), load.toLast(50), load.toLast(95), load.errors,
                    alone?.let { "${load.changedFrom(it)}" } ?: "-",
                ),
            )
            for (outcome in load.outcomes) out.appendLine(json(load.clients, outcome).toString())
        }
    }
    channel.shutdownNow()
}

private fun json(clients: Int, outcome: Outcome) = JSONObject()
    .put("clients", clients).put("text", outcome.index).put("first", outcome.toFirst).put("last", outcome.toLast)
    .put("tokens", outcome.tokens).put("translation", outcome.translation).put("error", outcome.error)

/** [count] texts of the WMT24++ [files], the same ones in the same order every time. */
private fun corpus(files: List<Path>, count: Int): List<LoadText> = files
    .flatMap { file -> Files.readAllLines(file).map(::JSONObject) }
    .filterNot { it.getBoolean("is_bad_source") }
    .map { LoadText(it.getString("source"), it.getString("lp").substringAfter('-').substringBefore('_')) }
    .shuffled(java.util.Random(SEED))
    .take(count)

private const val SEED = 20261221L
