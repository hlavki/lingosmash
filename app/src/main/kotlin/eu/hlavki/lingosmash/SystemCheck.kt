package eu.hlavki.lingosmash

import eu.hlavki.lingosmash.ffi.llama_h
import java.io.IOException
import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout
import java.lang.management.ManagementFactory
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/** A GPU as llama.cpp sees it; memory in bytes, 0 when its backend does not tell. */
class Gpu(val name: String, val integrated: Boolean, val freeMemory: Long, val totalMemory: Long)

/** What this computer offers a model; [SystemCheck.machine] measures it. */
class Machine(
    val cpu: String,
    val cores: Int,
    /** The widest vector instructions llama.cpp uses on this CPU ("AVX2", "AVX-512", "NEON"), null when unknown. */
    val vectors: String?,
    val totalMemory: Long,
    val availableMemory: Long,
    /** Empty with --cpu, and when the libraries are not loaded. */
    val gpus: List<Gpu>,
    /** How fast the memory reads, in bytes per second, with as many threads as a translation uses. */
    val bandwidth: Double,
    val modelsDir: Path,
    val freeDisk: Long,
)

enum class Fit(val usable: Boolean) {
    GOOD(true),
    SLOW(true),
    TOO_SLOW(false),
    NO_MEMORY(false),
    NO_DISK(false),
}

/**
 * How [model] would run here. [tokensPerSecond] is an estimate, null on a discrete GPU (fast, but not
 * estimated); [device] is where it would compute; [problem] says what is wrong for a fit that is not usable, in
 * the command line's English; [needed] is the memory or the disk space, in bytes, when there is too little of it.
 */
class Verdict(
    val model: KnownModel,
    val fit: Fit,
    val tokensPerSecond: Double?,
    val device: String,
    val notes: List<String>,
    val problem: String?,
    val needed: Long? = null,
)

/**
 * Whether this computer can run the models, before one is downloaded: memory, disk, and the speed to expect.
 *
 * The speed of a model on the CPU is limited by how fast the memory reads: every token reads all of the
 * model's weights. The check measures that speed and takes the share of it that each model reached on the
 * computer this was calibrated on (an Intel Core Ultra X9 388H, 8 threads: 90 GB/s measured; Hy-MT3-1.8B 52,
 * TranslateGemma-4B 27 tokens/s). Hy-MT3-7B (Q4_K_M) and TranslateGemma-12B were measured later in one
 * session with TranslateGemma-4B, whose calibrated share corrected that session's lower speeds (other programs
 * were busy; the same correction gives Hy-MT3-1.8B its calibrated share again). Its integrated GPU was 1.2 to
 * 1.45 times as fast as the CPU. A discrete GPU with room for the model is fast, and not estimated. The
 * estimates are rough, a factor of 1.5 either way.
 */
object SystemCheck {
    /** Translations below this speed are slow; below [TOO_SLOW] they are not worth the download. */
    const val GOOD_SPEED = 8.0
    const val TOO_SLOW = 3.0

    private const val GIB = 1L shl 30

    /**
     * Memory a model takes on the CPU or an integrated GPU, with the default context: the measured peak RSS for
     * the first three. For Hy-MT3-7B and TranslateGemma-12B the anonymous memory and the file pages of the
     * weights llama.cpp does not repack: it keeps a repacked copy of most Q4_K weights, and the kernel can drop
     * the file's pages of those (their RSS, 8.0 and 13.3 GiB, counts them all).
     */
    fun memoryNeed(model: KnownModel): Long = when (model) {
        KnownModel.HYMT3_7B -> (5.2 * GIB).toLong()
        KnownModel.TRANSLATEGEMMA_4B -> (4.5 * GIB).toLong()
        KnownModel.HYMT3_1_8B -> (2.1 * GIB).toLong()
        KnownModel.TRANSLATEGEMMA_12B -> (7.5 * GIB).toLong()
    }

    /** The share of the memory's read speed that the model reached, as tokens times its size. */
    private fun efficiency(model: KnownModel): Double = when (model) {
        KnownModel.HYMT3_7B -> 0.80
        KnownModel.TRANSLATEGEMMA_4B -> 0.73
        KnownModel.HYMT3_1_8B -> 0.78
        KnownModel.TRANSLATEGEMMA_12B -> 0.78
    }

    /** What the system lets the operating system and other programs keep: models get the rest. */
    private const val SYSTEM_RESERVE = GIB

    /** Measures this computer. Uses llama.cpp's devices when [librariesLoaded]. */
    fun machine(modelsDir: Path, threads: Int, cpuOnly: Boolean, librariesLoaded: Boolean): Machine {
        val (total, available) = memory()
        val devices =
            if (librariesLoaded) (0 until llama_h.ggml_backend_dev_count()).map { llama_h.ggml_backend_dev_get(it) } else emptyList()

        fun type(device: MemorySegment) = llama_h.ggml_backend_dev_type(device)

        // trimmed: Windows pads some CPU names with spaces
        fun description(device: MemorySegment) = llama_h.ggml_backend_dev_description(device).getString(0).trim()
        val cpu = devices.firstOrNull { type(it) == llama_h.GGML_BACKEND_DEVICE_TYPE_CPU() }?.let(::description) ?: cpuName()
        val gpus = if (cpuOnly) {
            emptyList()
        } else {
            devices.filter { type(it) == llama_h.GGML_BACKEND_DEVICE_TYPE_GPU() || type(it) == llama_h.GGML_BACKEND_DEVICE_TYPE_IGPU() }
                .map { device ->
                    Arena.ofConfined().use { arena ->
                        val free = arena.allocate(ValueLayout.JAVA_LONG)
                        val all = arena.allocate(ValueLayout.JAVA_LONG)
                        llama_h.ggml_backend_dev_memory(device, free, all)
                        Gpu(
                            description(device),
                            type(device) == llama_h.GGML_BACKEND_DEVICE_TYPE_IGPU(),
                            free.get(ValueLayout.JAVA_LONG, 0),
                            all.get(ValueLayout.JAVA_LONG, 0)
                        )
                    }
                }
        }
        val vectors = if (librariesLoaded) vectors(llama_h.llama_print_system_info().getString(0)) else null
        return Machine(
            cpu,
            Runtime.getRuntime().availableProcessors(),
            vectors,
            total,
            available,
            gpus,
            bandwidth(threads),
            modelsDir,
            freeDisk(modelsDir)
        )
    }

    /** How [model] would run on [machine]; [downloaded] models need no disk space any more. */
    fun verdict(machine: Machine, model: KnownModel, downloaded: Boolean): Verdict {
        val notes = mutableListOf<String>()
        val discrete = machine.gpus.firstOrNull { !it.integrated && it.freeMemory >= model.bytes + GIB / 2 }
        val integrated = machine.gpus.firstOrNull { it.integrated }
        // On a discrete GPU the weights are in its memory; the process keeps about 0.2 GiB.
        val need = if (discrete != null) GIB / 2 else memoryNeed(model)

        var speed: Double? = null
        val device = when {
            discrete != null -> "GPU: ${discrete.name}"
            else -> {
                var estimate = efficiency(model) * machine.bandwidth / model.bytes
                // Without AVX2 (or NEON) llama.cpp's CPU code is several times slower. Unknown (the libraries did not
                // load) is not taken for slow.
                if (machine.vectors in setOf("SSE", "AVX")) {
                    estimate /= 3
                    notes += "the CPU has no AVX2, which llama.cpp's CPU code is made for"
                }
                if (integrated != null) estimate *= 1.3
                speed = estimate
                if (integrated != null) "integrated GPU: ${integrated.name}" else "CPU: ${machine.cpu}"
            }
        }

        val problem: String?
        var needed: Long? = null
        val fit = when {
            !downloaded && machine.freeDisk < model.bytes + GIB / 2 -> {
                needed = model.bytes + GIB / 2
                problem = "${model.id} needs ${model.size} in ${machine.modelsDir}, which has ${gb(machine.freeDisk)} free: " +
                        "free some space, or set LINGOSMASH_MODELS to a folder on another disk"
                Fit.NO_DISK
            }

            machine.totalMemory < need + SYSTEM_RESERVE -> {
                needed = need
                problem = "${model.id} needs ${gib(need)} of memory, and this computer has ${gib(machine.totalMemory)} in all"
                Fit.NO_MEMORY
            }

            speed != null && speed < TOO_SLOW -> {
                problem = "${model.id} would translate at about ${tokens(speed)} here, a sentence in ${sentence(speed)}"
                Fit.TOO_SLOW
            }

            else -> {
                problem = null
                if (speed != null && speed < GOOD_SPEED) Fit.SLOW else Fit.GOOD
            }
        }
        if (fit.usable && machine.availableMemory < need) {
            notes += "only ${gib(machine.availableMemory)} of memory is free now, ${gib(need)} needed: close other programs"
        }
        return Verdict(model, fit, speed, device, notes, problem, needed)
    }

    /** The verdicts on all known models. */
    fun verdicts(machine: Machine, downloaded: (KnownModel) -> Boolean): List<Verdict> =
        KnownModel.entries.map { verdict(machine, it, downloaded(it)) }

    /**
     * What to use here: the best model that runs well, else the small one if it runs at all, else a
     * llama-server. TranslateGemma is not proposed: it needs the source language on every call.
     */
    fun recommendation(verdicts: List<Verdict>): String {
        val big = verdicts.first { it.model == KnownModel.HYMT3_7B }
        val small = verdicts.first { it.model == KnownModel.HYMT3_1_8B }
        return when {
            big.fit == Fit.GOOD -> "hymt3-7b, the default: it runs well here"
            small.fit == Fit.GOOD -> "hymt3-1.8b (-m hymt3-1.8b, or LINGOSMASH_MODEL=hymt3-1.8b): it runs well here" +
                    if (big.fit == Fit.SLOW) "; hymt3-7b translates better, but slowly here" else ""

            big.fit == Fit.SLOW -> "hymt3-7b, slowly; or its model on a faster computer: $SERVER_HINT"
            small.fit == Fit.SLOW -> "hymt3-1.8b (-m hymt3-1.8b), slowly; or a model on a faster computer: $SERVER_HINT"
            else -> "this computer is too small for the models: run one on another computer, $SERVER_HINT"
        }
    }

    const val SERVER_HINT = "llama-server -m MODEL --host 0.0.0.0 --port 8080 there, lingosmash --server http://THERE:8080 here"

    /**
     * The check before [model] is downloaded: a [Failure] when it cannot run here or would be too slow,
     * with what to do instead. Returns the verdict of a usable model.
     */
    fun requireUsable(machine: Machine, model: KnownModel, option: String): Verdict {
        val verdict = verdict(machine, model, downloaded = false)
        if (verdict.fit.usable) return verdict
        val smaller = KnownModel.HYMT3_1_8B.takeIf { it != model && verdict(machine, it, downloaded = false).fit.usable }
        throw Failure(
            "${verdict.problem}. " +
                    (smaller?.let { "The small model would do: -m ${it.id}. " } ?: "") +
                    "Or the model on another computer: $SERVER_HINT. " +
                    "(lingosmash --check tells more; $option downloads it anyway)",
        )
    }

    /** `lingosmash --check`. */
    fun report(out: java.io.PrintStream, machine: Machine, verdicts: List<Verdict>, librariesNote: String?) {
        fun line(label: String, value: Any) = out.println("%-20s%s".format(Locale.ROOT, "$label:", value))
        line("CPU", "${machine.cpu}, ${machine.cores} threads${machine.vectors?.let { ", $it" } ?: ""}")
        line("memory", "${gib(machine.totalMemory)}, ${gib(machine.availableMemory)} free now")
        line("memory speed", "%.0f GB/s (read, measured)".format(Locale.ROOT, machine.bandwidth / 1e9))
        if (machine.gpus.isEmpty()) line("GPU", librariesNote ?: "none that llama.cpp can use")
        for (gpu in machine.gpus) {
            val memory =
                if (gpu.totalMemory > 0) ", ${gib(gpu.totalMemory)}${if (gpu.integrated) " shared" else ""}, ${gib(gpu.freeMemory)} free" else ""
            line("GPU", "${gpu.name} (${if (gpu.integrated) "integrated" else "discrete"}$memory)")
        }
        line("disk", "${if (machine.freeDisk == Long.MAX_VALUE) "unknown space" else gb(machine.freeDisk)} free in ${machine.modelsDir}")
        out.println()
        for (verdict in verdicts) {
            val speed = verdict.tokensPerSecond?.let { "about ${tokens(it)}, a sentence in ${sentence(it)}" } ?: "fast"
            val what = when (verdict.fit) {
                Fit.GOOD -> "good: $speed"
                Fit.SLOW -> "slow: $speed"
                else -> "no: ${verdict.problem}"
            }
            line(verdict.model.id, what)
            if (verdict.fit.usable) out.println("%-20s%s".format(Locale.ROOT, "", "on the ${verdict.device}"))
            verdict.notes.forEach { out.println("%-20s%s".format(Locale.ROOT, "", it)) }
        }
        out.println()
        line("recommended", recommendation(verdicts))
    }

    // --- measuring

    /** Total and available memory: /proc/meminfo on Linux (MemAvailable counts the page cache as free), else the JDK's. */
    private fun memory(): Pair<Long, Long> {
        val meminfo = Path.of("/proc/meminfo")
        readable(meminfo)?.let(::parseMeminfo)?.let { return it }
        val os = ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean
        return os.totalMemorySize to os.freeMemorySize
    }

    internal fun parseMeminfo(text: String): Pair<Long, Long>? {
        fun kib(key: String) = Regex("^$key:\\s+(\\d+) kB", RegexOption.MULTILINE).find(text)?.groupValues?.get(1)?.toLong()?.times(1024)
        val total = kib("MemTotal") ?: return null
        return total to (kib("MemAvailable") ?: kib("MemFree") ?: 0)
    }

    internal fun vectors(systemInfo: String): String? {
        fun has(feature: String) = Regex("\\b$feature = 1\\b").containsMatchIn(systemInfo)
        return when {
            has("AVX512") || has("AVX512F") -> "AVX-512"
            has("AVX2") -> "AVX2"
            has("NEON") -> "NEON"
            has("AVX") -> "AVX"
            has("SSE3") -> "SSE"
            else -> null
        }
    }

    private fun cpuName(): String {
        readable(Path.of("/proc/cpuinfo"))?.let { cpuinfo ->
            Regex("^model name\\s*:\\s*(.+)$", RegexOption.MULTILINE).find(cpuinfo)?.let { return it.groupValues[1].trim() }
        }
        return System.getenv("PROCESSOR_IDENTIFIER") ?: System.getProperty("os.arch")
    }

    /** Free space where [directory] is or would be; [Long.MAX_VALUE] when the system does not tell: not a reason to refuse. */
    private fun freeDisk(directory: Path): Long {
        var existing: Path? = directory.toAbsolutePath()
        while (existing != null && !Files.exists(existing)) existing = existing.parent
        return try {
            existing?.let { Files.getFileStore(it).usableSpace } ?: Long.MAX_VALUE
        } catch (_: IOException) {
            Long.MAX_VALUE
        }
    }

    /** A system file's text; null when it is not there or cannot be read (then the check knows less). */
    private fun readable(file: Path): String? = try {
        if (Files.isReadable(file)) Files.readString(file) else null
    } catch (_: IOException) {
        null
    }

    /**
     * Reads 256 MiB, far more than any CPU cache, with [threads] threads at once, again and again for half a
     * second, and returns the best speed. One pass alone varies by a factor of 3 or more: the JIT compiles
     * the loop during the first ones, the CPU raises its clock, and other programs want the memory too.
     *
     * A Java array, not native memory: a native image reads a MemorySegment element by element at about
     * 1 GB/s, an array at the memory's speed. With a small Java heap the array is smaller.
     */
    fun bandwidth(requestedThreads: Int): Double {
        val threads = requestedThreads.coerceAtLeast(1)
        val memory = try {
            LongArray(32 shl 20)
        } catch (_: OutOfMemoryError) {
            LongArray(8 shl 20)
        }
        memory.fill(1)
        val chunk = memory.size / threads / 4 * 4
        val pool = Executors.newFixedThreadPool(threads) { Thread(it, "memory-speed").apply { isDaemon = true } }
        try {
            var best = 0.0
            val until = System.nanoTime() + 500_000_000L
            var passes = 0
            while (passes < 4 || (System.nanoTime() < until && passes < 40)) {
                passes++
                val started = System.nanoTime()
                val sum = pool.invokeAll((0 until threads).map { t ->
                    Callable {
                        // four sums: the reads do not wait for one another (chunk is a multiple of 4)
                        var a = 0L
                        var b = 0L
                        var c = 0L
                        var d = 0L
                        var i = t * chunk
                        val end = i + chunk
                        while (i < end) {
                            a += memory[i]
                            b += memory[i + 1]
                            c += memory[i + 2]
                            d += memory[i + 3]
                            i += 4
                        }
                        a + b + c + d
                    }
                }).sumOf { it.get() }
                check(sum == chunk.toLong() * threads)
                best = maxOf(best, 8.0 * chunk * threads / ((System.nanoTime() - started) / 1e9))
            }
            // The native executable's portable code (-march=compatibility) reads 15 % slower than the JIT's on
            // the same computer (77 against 91 GB/s here), and the models were calibrated with the JIT's number.
            return if (System.getProperty("org.graalvm.nativeimage.imagecode") == "runtime") best * 1.18 else best
        } finally {
            pool.shutdownNow()
        }
    }

    // --- numbers for people

    internal fun gib(bytes: Long) = "%.1f GiB".format(Locale.ROOT, bytes / GIB.toDouble())

    internal fun gb(bytes: Long) = "%.1f GB".format(Locale.ROOT, bytes / 1e9)

    internal fun tokens(perSecond: Double) = "%.0f tokens/s".format(Locale.ROOT, perSecond)

    /** The time for a sentence of 30 tokens. */
    internal fun sentence(perSecond: Double): String {
        val seconds = 30 / perSecond
        return if (seconds < 10) "%.1f s".format(Locale.ROOT, seconds) else "%.0f s".format(Locale.ROOT, seconds)
    }
}
