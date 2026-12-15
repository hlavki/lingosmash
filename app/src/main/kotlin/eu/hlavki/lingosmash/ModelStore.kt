package eu.hlavki.lingosmash

import java.io.IOException
import java.io.PrintStream
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.WRITE
import java.util.Locale

/** A known model in the models folder: its [file], complete or ([complete] false) what arrived of its download. */
class StoredModel(val model: KnownModel, val file: Path, val bytes: Long, val complete: Boolean)

/**
 * Something in the models folder that could go to free space ([ModelStore.freeable]): a known [model] that is not
 * in use, downloaded or begun, or (with no model) a file of an earlier version.
 */
class Freeable(val label: String, val file: Path, val bytes: Long, val model: KnownModel?)

/**
 * The models folder ([Locations.modelsDir]): what the catalog's models take there, and freeing it. Only the
 * catalog's files are touched (complete, partly downloaded, or of an earlier version): a GGUF file of one's own
 * that lies there is not, and neither is the `models` folder of a source checkout.
 */
object ModelStore {

    /** The known models in [dir], complete or partly downloaded. */
    fun stored(dir: Path): List<StoredModel> = KnownModel.entries.mapNotNull { model ->
        val file = dir.resolve(model.file)
        val part = dir.resolve(model.file + ".part")
        when {
            Files.isRegularFile(file) -> StoredModel(model, file, Files.size(file), complete = true)
            Files.isRegularFile(part) -> StoredModel(model, part, Files.size(part), complete = false)
            else -> null
        }
    }

    /** Files of earlier versions in [dir] (see [KnownModel.replaces]), and what arrived of them. */
    fun earlierVersions(dir: Path): List<Path> = KnownModel.entries.flatMap { model ->
        model.replaces.flatMap { listOf(dir.resolve(it), dir.resolve("$it.part")) }
    }.filter { Files.isRegularFile(it) }

    /**
     * Removes [model] from [dir], its file and what arrived of its download, and returns the bytes freed. A
     * [Failure] while it is being downloaded (by this or another process: its lock is held).
     */
    fun remove(model: KnownModel, dir: Path): Long {
        val lock = dir.resolve(model.file + ".lock")
        if (Files.exists(lock)) {
            try {
                FileChannel.open(lock, WRITE).use { channel ->
                    channel.tryLock()?.release() ?: throw Failure("${model.title} is being downloaded; remove it once that is done")
                }
            } catch (_: OverlappingFileLockException) {
                throw Failure("${model.title} is being downloaded; remove it once that is done")
            } catch (_: IOException) {
                // a lock file that cannot be opened is no download under way
            }
        }
        var freed = 0L
        for (path in listOf(dir.resolve(model.file), dir.resolve(model.file + ".part"))) {
            try {
                val size = if (Files.isRegularFile(path)) Files.size(path) else 0L
                if (Files.deleteIfExists(path)) freed += size
            } catch (e: IOException) {
                throw Failure("cannot remove $path: ${describe(e)}")
            }
        }
        return freed
    }

    /**
     * Removes the files of earlier versions whose replacement is complete in [dir], and what arrived of them: they
     * are not used any more. Returns what it removed.
     */
    fun removeReplaced(dir: Path): List<Path> {
        val removed = mutableListOf<Path>()
        for (model in KnownModel.entries) {
            if (!Files.isRegularFile(dir.resolve(model.file))) continue
            for (old in model.replaces) {
                for (path in listOf(dir.resolve(old), dir.resolve("$old.part"))) {
                    try {
                        if (Files.deleteIfExists(path)) removed.add(path)
                    } catch (_: IOException) {
                        // left where it is
                    }
                }
            }
        }
        return removed
    }

    /**
     * What could go from [dir] to free space when [inUse] is the model the app uses: files of earlier versions,
     * and the other known models, downloaded or begun. Largest first.
     */
    fun freeable(dir: Path, inUse: KnownModel?): List<Freeable> {
        val earlier = earlierVersions(dir).map { path ->
            val owner = KnownModel.entries.first { model -> model.replaces.any { path.fileName.toString().startsWith(it) } }
            Freeable("${path.fileName}, an earlier version of ${owner.title}", path, sizeOf(path), model = null)
        }
        val others = stored(dir).filter { it.model != inUse }.map { stored ->
            val label = if (stored.complete) stored.model.title else "${stored.model.title}, a download that did not finish"
            Freeable(label, stored.file, stored.bytes, stored.model)
        }
        return (earlier + others).sortedByDescending { it.bytes }
    }

    /** Removes [items] (see [freeable]) from [dir] and returns the bytes freed; a [Failure] at the first that cannot go. */
    fun free(items: List<Freeable>, dir: Path): Long = items.sumOf { item ->
        if (item.model != null) {
            remove(item.model, dir)
        } else {
            try {
                val size = sizeOf(item.file)
                if (Files.deleteIfExists(item.file)) size else 0L
            } catch (e: IOException) {
                throw Failure("cannot remove ${item.file}: ${describe(e)}")
            }
        }
    }

    private fun sizeOf(path: Path) = try {
        Files.size(path)
    } catch (_: IOException) {
        0L
    }

    /** Removes the files of earlier versions in [dir], their replacement there or not, and returns the bytes freed. */
    fun removeEarlierVersions(dir: Path): Long = earlierVersions(dir).sumOf { path ->
        try {
            val size = Files.size(path)
            if (Files.deleteIfExists(path)) size else 0L
        } catch (e: IOException) {
            throw Failure("cannot remove $path: ${describe(e)}")
        }
    }

    /** `lingosmash --models`: the folder, each known model as it is there, earlier versions, and what it all takes. */
    fun report(out: PrintStream, dir: Path) {
        fun line(label: String, value: String) = out.println("%-20s%s".format(Locale.ROOT, "$label:", value))
        val stored = stored(dir).associateBy { it.model }
        line("models folder", dir.toString())
        for (model in KnownModel.entries) {
            val here = stored[model]
            line(
                model.id,
                when {
                    here == null -> "not downloaded (${model.size})"
                    here.complete -> "downloaded, ${gb(here.bytes)}"
                    else -> "partly downloaded, ${gb(here.bytes)} of ${model.size} (the next use continues it)"
                },
            )
        }
        val earlier = earlierVersions(dir)
        for (path in earlier) line(path.fileName.toString(), "an earlier version, unused, ${gb(Files.size(path))}")
        line("in all", gb(stored.values.sumOf { it.bytes } + earlier.sumOf { Files.size(it) }))
        if (stored.isNotEmpty() || earlier.isNotEmpty()) {
            out.println()
            out.println(
                "lingosmash --remove-model MODEL removes one (it downloads again when it is used)" +
                        if (earlier.isNotEmpty()) "; --remove-model old the earlier versions" else ""
            )
        }
    }

    fun gb(bytes: Long) = "%.1f GB".format(Locale.ROOT, bytes / 1e9)
}
