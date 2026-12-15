package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The check of the computer, on made-up computers, and once on this one. */
class SystemCheckTest {
    private val gib = 1L shl 30

    private fun machine(
        memory: Double = 16.0,
        free: Double = memory * 0.7,
        bandwidth: Double = 80e9,
        vectors: String? = "AVX2",
        gpus: List<Gpu> = emptyList(),
        disk: Long = 500_000_000_000,
    ) = Machine("Test CPU", 8, vectors, (memory * gib).toLong(), (free * gib).toLong(), gpus, bandwidth, Path.of("/models"), disk)

    private fun verdict(machine: Machine, model: KnownModel, downloaded: Boolean = false) = SystemCheck.verdict(machine, model, downloaded)

    @Test
    fun `the computer this was calibrated on gets the speeds measured there`() {
        // 90 GB/s, integrated GPU: measured 19.8 (Hy-MT3-7B Q4_K_M), 69.3 and 38.7 tokens/s on the GPU
        val here = machine(memory = 62.0, bandwidth = 90e9, gpus = listOf(Gpu("Arc B390", integrated = true, 0, 0)))
        for ((model, measured) in listOf(
            KnownModel.HYMT3_7B to 19.8,
            KnownModel.HYMT3_1_8B to 69.3,
            KnownModel.TRANSLATEGEMMA_4B to 38.7
        )) {
            val estimate = verdict(here, model).tokensPerSecond!!
            assertTrue(estimate in measured / 1.3..measured * 1.3, "$model: $estimate tokens/s against $measured measured")
        }
        assertEquals("hymt3-7b, the default: it runs well here", SystemCheck.recommendation(SystemCheck.verdicts(here) { false }))
    }

    @Test
    fun `a computer with 4 GiB gets the small model, and the big one is refused with what to do`() {
        val small = machine(memory = 4.0, bandwidth = 20e9)
        assertEquals(Fit.NO_MEMORY, verdict(small, KnownModel.HYMT3_7B).fit)
        assertEquals(Fit.GOOD, verdict(small, KnownModel.HYMT3_1_8B).fit)
        assertContains(SystemCheck.recommendation(SystemCheck.verdicts(small) { false }), "hymt3-1.8b")

        val refused = assertFailsWith<Failure> { SystemCheck.requireUsable(small, KnownModel.HYMT3_7B, "--no-check") }
        assertEquals(1, refused.exitCode)
        for (part in listOf("hymt3-7b needs 5.2 GiB of memory", "4.0 GiB in all", "-m hymt3-1.8b", "--server http://", "--no-check")) {
            assertContains(refused.message!!, part)
        }
        assertEquals(Fit.GOOD, SystemCheck.requireUsable(small, KnownModel.HYMT3_1_8B, "--no-check").fit)
    }

    @Test
    fun `a slow computer gets the small model with a warning, and the big one is too slow`() {
        val slow = machine(bandwidth = 12e9)
        val big = verdict(slow, KnownModel.HYMT3_7B)
        assertEquals(Fit.TOO_SLOW, big.fit)
        assertContains(big.problem!!, "would translate at about 2 tokens/s here")
        assertEquals(Fit.SLOW, verdict(slow, KnownModel.HYMT3_1_8B).fit)
        val recommendation = SystemCheck.recommendation(SystemCheck.verdicts(slow) { false })
        assertContains(recommendation, "hymt3-1.8b (-m hymt3-1.8b), slowly")
        assertContains(recommendation, "--server")
    }

    @Test
    fun `a computer too small for every model is told to use a server`() {
        val tiny = machine(memory = 2.0, bandwidth = 8e9)
        assertTrue(SystemCheck.verdicts(tiny) { false }.none { it.fit.usable })
        assertContains(SystemCheck.recommendation(SystemCheck.verdicts(tiny) { false }), "too small for the models")
        val refused = assertFailsWith<Failure> { SystemCheck.requireUsable(tiny, KnownModel.HYMT3_1_8B, "--no-check") }
        assertContains(refused.message!!, "--server")
        assertTrue("-m hymt3-1.8b" !in refused.message!!, "no smaller model to propose")
    }

    @Test
    fun `a discrete GPU with room for the model takes it, whatever the memory of the computer`() {
        val gaming = machine(memory = 4.0, bandwidth = 20e9, gpus = listOf(Gpu("GeForce", integrated = false, 7 * gib, 8 * gib)))
        val big = verdict(gaming, KnownModel.HYMT3_7B)
        assertEquals(Fit.GOOD, big.fit)
        assertNull(big.tokensPerSecond)
        assertEquals("GPU: GeForce", big.device)
        // a GPU too small for it does not count
        val small = machine(memory = 4.0, bandwidth = 20e9, gpus = listOf(Gpu("GeForce", integrated = false, 2 * gib, 2 * gib)))
        assertEquals(Fit.NO_MEMORY, verdict(small, KnownModel.HYMT3_7B).fit)
    }

    @Test
    fun `disk space counts only for a model that is not downloaded yet`() {
        val full = machine(disk = 2_000_000_000)
        val big = verdict(full, KnownModel.HYMT3_7B)
        assertEquals(Fit.NO_DISK, big.fit)
        assertContains(big.problem!!, "LINGOSMASH_MODELS")
        assertEquals(Fit.GOOD, verdict(full, KnownModel.HYMT3_7B, downloaded = true).fit)
        assertEquals(Fit.GOOD, verdict(full, KnownModel.HYMT3_1_8B).fit)
    }

    @Test
    fun `notes for a CPU without AVX2 and for memory that is taken`() {
        val old = machine(vectors = "AVX", bandwidth = 40e9)
        val withAvx2 = verdict(machine(bandwidth = 40e9), KnownModel.HYMT3_1_8B).tokensPerSecond!!
        val without = verdict(old, KnownModel.HYMT3_1_8B)
        assertEquals(withAvx2 / 3, without.tokensPerSecond!!, 0.001)
        assertContains(without.notes.single(), "no AVX2")

        val busy = verdict(machine(memory = 16.0, free = 1.0), KnownModel.HYMT3_7B)
        assertEquals(Fit.GOOD, busy.fit)
        assertContains(busy.notes.single(), "close other programs")
    }

    @Test
    fun `vector support that is not known is not taken for slow`() {
        val known = verdict(machine(vectors = "AVX2"), KnownModel.HYMT3_1_8B).tokensPerSecond!!
        val unknown = verdict(machine(vectors = null), KnownModel.HYMT3_1_8B)
        assertEquals(known, unknown.tokensPerSecond!!, 0.001)
        assertTrue(unknown.notes.isEmpty())
    }

    @Test
    fun `the server hint works from another computer`() {
        assertContains(SystemCheck.SERVER_HINT, "--host 0.0.0.0")
    }

    @Test
    fun `what the system tells`() {
        val meminfo = "MemTotal:       65326472 kB\nMemFree:         1000000 kB\nMemAvailable:   39182176 kB\n"
        assertEquals(65326472L * 1024 to 39182176L * 1024, SystemCheck.parseMeminfo(meminfo))
        assertEquals(2048L * 1024 to 1024L * 1024, SystemCheck.parseMeminfo("MemTotal: 2048 kB\nMemFree: 1024 kB\n"))
        assertNull(SystemCheck.parseMeminfo("nothing"))

        val info = "CPU : SSE3 = 1 | SSSE3 = 1 | AVX = 1 | AVX_VNNI = 1 | AVX2 = 1 | F16C = 1 | FMA = 1 |"
        assertEquals("AVX2", SystemCheck.vectors(info))
        assertEquals("AVX-512", SystemCheck.vectors("CPU : AVX = 1 | AVX2 = 1 | AVX512 = 1 |"))
        assertEquals("AVX", SystemCheck.vectors("CPU : SSE3 = 1 | AVX = 1 | AVX_VNNI = 0 |"))
        assertEquals("NEON", SystemCheck.vectors("CPU : NEON = 1 | ARM_FMA = 1 |"))
        assertNull(SystemCheck.vectors("CPU : AVX2 = 0 |"))
    }

    @Test
    fun `this computer is measured, and --check reports without the libraries too`() {
        val dir = createTempDirectory("lingosmash-check")
        val here = SystemCheck.machine(dir.resolve("not/yet/there"), threads = 2, cpuOnly = true, librariesLoaded = false)
        assertTrue(here.totalMemory > here.availableMemory && here.availableMemory > 0)
        assertTrue(here.bandwidth > 1e9, "${here.bandwidth}")
        assertTrue(here.freeDisk > 0)
        assertTrue(here.cpu.isNotBlank())

        // with the libraries where the tests find them, else without (the report says so): either way it reports
        val out = ByteArrayOutputStream()
        val status = run(
            arrayOf("--check", "--cpu", "--lib-dir", TestEnv.libDir.toString()),
            "".byteInputStream(),
            out,
            PrintStream(ByteArrayOutputStream())
        )
        assertEquals(0, status)
        val report = out.toString(Charsets.UTF_8)
        assertContains(report, "memory speed:")
        assertContains(report, "recommended:")
        KnownModel.entries.forEach { assertContains(report, "${it.id}:") }
    }
}
