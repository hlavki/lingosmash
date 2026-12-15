package eu.hlavki.lingosmash

import java.io.IOException
import java.net.InetSocketAddress
import java.net.ProxySelector
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption.APPEND
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.TRUNCATE_EXISTING
import java.nio.file.StandardOpenOption.WRITE
import java.security.MessageDigest
import java.time.Duration

/** How far a download has got: [done] of [total] bytes, while downloading or, at the end, while checking. */
data class DownloadProgress(val model: ModelSource, val done: Long, val total: Long, val checking: Boolean, val bytesPerSecond: Double)

/**
 * Gets a known model onto the disk: downloads it to `<file>.part`, continuing what an earlier, interrupted
 * run left there, checks size and SHA-256, and only then gives it its name. A file that is already there is
 * used as it is (checking 4 GB on every start would take seconds). Two processes that need the same model at
 * the same time do not both download it: the second waits for the first. Every failure is a [Failure].
 */
object ModelDownload {
    private const val ATTEMPTS = 5

    /** Before the second attempt; doubled, tripled... for the next ones. Short in tests. */
    internal var retryPause = 2_000L

    /**
     * The model file, downloaded first if it is not there. [onProgress] is called a few times a second; once the
     * download is complete, the files it [ModelSource.replaces] in the same folder are removed, each told to [onRemoved].
     */
    fun ensure(
        model: ModelSource,
        file: Path,
        onRemoved: (Path) -> Unit = {},
        /** What a failure to write the folder adds: where else it could go. */
        elsewhere: String = "\$LINGOSMASH_MODELS names another folder",
        onProgress: (DownloadProgress) -> Unit,
    ): Path {
        if (Files.isRegularFile(file)) return file
        val part = file.resolveSibling(file.fileName.toString() + ".part")
        // The lock file stays. Deleted, it would let a process that starts later lock a new file of the same
        // name while one that waited holds the old one, and both would write the .part.
        val lock = file.resolveSibling(file.fileName.toString() + ".lock")
        try {
            Files.createDirectories(file.parent)
            FileChannel.open(lock, CREATE, WRITE).use { channel ->
                channel.lock().use {
                    // Another process may have finished it while this one waited for the lock.
                    if (!Files.isRegularFile(file)) {
                        download(model, part, onProgress)
                        check(model, part, onProgress)
                        Files.move(part, file, StandardCopyOption.ATOMIC_MOVE)
                        removeReplaced(model, file, onRemoved)
                    }
                }
            }
        } catch (e: IOException) {
            throw Failure("cannot store ${model.title} in ${file.parent}: ${describe(e)} ($elsewhere)")
        }
        return file
    }

    /** The earlier versions of [model] beside [file], and what arrived of them: unused now, and big. */
    private fun removeReplaced(model: ModelSource, file: Path, onRemoved: (Path) -> Unit) {
        for (name in model.replaces) {
            val old = file.resolveSibling(name)
            if (old == file) continue
            try {
                Files.deleteIfExists(old.resolveSibling("$name.part"))
                if (Files.deleteIfExists(old)) onRemoved(old)
            } catch (_: IOException) {
                // left where it is: the new model is there all the same
            }
        }
    }

    private fun download(model: ModelSource, part: Path, onProgress: (DownloadProgress) -> Unit) {
        val client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL) // Hugging Face answers with a redirect to its CDN
            .connectTimeout(Duration.ofSeconds(30))
            .proxy(proxy())
            .build()
        var failure: IOException? = null
        for (attempt in 1..ATTEMPTS) {
            var have = if (Files.exists(part)) Files.size(part) else 0L
            if (have > model.bytes) {
                Files.delete(part)
                have = 0
            }
            if (have == model.bytes) return
            try {
                val request = HttpRequest.newBuilder(URI.create(model.url))
                    .header("User-Agent", "lingosmash")
                    .apply { if (have > 0) header("Range", "bytes=$have-") }
                    .build()
                val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())
                val append = when (response.statusCode()) {
                    206 -> true // the rest, from where the earlier attempt stopped
                    200 -> false // the whole file: the server ignored the range
                    else -> {
                        response.body().close()
                        throw IOException("${model.url} answered HTTP ${response.statusCode()}")
                    }
                }
                var done = if (append) have else 0L
                val started = System.nanoTime()
                val startedAt = done
                var reported = 0L
                response.body().use { body ->
                    Files.newOutputStream(part, CREATE, WRITE, if (append) APPEND else TRUNCATE_EXISTING).use { out ->
                        val buffer = ByteArray(1 shl 20)
                        while (true) {
                            val n = body.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            done += n
                            // more than the model is not the model: the next attempt starts again
                            if (done > model.bytes) throw IOException("the server sent more than the ${model.bytes} bytes of the model")
                            val now = System.nanoTime()
                            if (now - reported > 250_000_000) {
                                reported = now
                                val speed = (done - startedAt) / ((now - started) / 1e9).coerceAtLeast(0.001)
                                onProgress(DownloadProgress(model, done, model.bytes, checking = false, speed))
                            }
                        }
                    }
                }
                if (done == model.bytes) return
                throw IOException("the connection ended after $done of ${model.bytes} bytes")
            } catch (e: IOException) {
                failure = e
                if (attempt < ATTEMPTS) Thread.sleep(retryPause * attempt)
            }
        }
        throw Failure(
            "cannot download ${model.title} from ${model.url}: ${failure?.let(::describe)} " +
                    "(what has arrived is kept in $part; the next run continues it)",
        )
    }

    private fun check(model: ModelSource, part: Path, onProgress: (DownloadProgress) -> Unit) {
        val digest = MessageDigest.getInstance("SHA-256")
        var done = 0L
        var reported = 0L
        Files.newInputStream(part).use { input ->
            val buffer = ByteArray(1 shl 20)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
                done += n
                val now = System.nanoTime()
                if (now - reported > 250_000_000) {
                    reported = now
                    onProgress(DownloadProgress(model, done, model.bytes, checking = true, 0.0))
                }
            }
        }
        val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
        if (done != model.bytes || sha256 != model.sha256) {
            Files.delete(part)
            throw Failure("the download of ${model.title} is not the expected file (size $done, SHA-256 $sha256); deleted it, run again")
        }
    }

    /** HTTPS_PROXY / https_proxy, as curl and most command-line programs read it; Java itself does not. */
    internal fun proxy(): ProxySelector {
        val setting = System.getenv("HTTPS_PROXY") ?: System.getenv("https_proxy")
        if (setting.isNullOrBlank() || System.getProperty("https.proxyHost") != null) return ProxySelector.getDefault()
        val uri = URI.create(if ("://" in setting) setting else "http://$setting")
        return ProxySelector.of(InetSocketAddress(uri.host, if (uri.port > 0) uri.port else 80))
    }
}
