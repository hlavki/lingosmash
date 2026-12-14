package eu.hlavki.lingosmash

import eu.hlavki.lingosmash.ffi.llama_h
import java.lang.foreign.SymbolLookup
import java.nio.file.Files
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Calls into the real libraries; skipped when `native/lib` was not fetched. */
class NativeSmokeTest {
    @BeforeTest
    fun loadLibraries() = TestEnv.requireNativeLibs()

    @Test
    fun `a backend is registered and the library answers`() {
        assertTrue(llama_h.ggml_backend_reg_count() > 0)
        assertTrue(llama_h.ggml_backend_dev_count() > 0)
        assertTrue(llama_h.llama_version().getString(0).isNotEmpty())
        assertContains(llama_h.llama_print_system_info().getString(0), "CPU")
    }

    /** A binding looks its symbol up on first use, so a missing one would otherwise show only when it is called. */
    @Test
    fun `every function of the bindings is exported by the loaded libraries`() {
        val functions = Files.readAllLines(Locations.home.resolve("jextract/llama.includes"))
            .filter { it.startsWith("--include-function ") }
            .map { it.substringAfter(' ').trim() }
        assertTrue(functions.size > 40, "functions listed in jextract/llama.includes: ${functions.size}")
        val libraries = SymbolLookup.loaderLookup()
        assertEquals(emptyList(), functions.filter { libraries.find(it).isEmpty })
    }

    @Test
    fun `a model that is not there or cannot be loaded is a failure, not a crash`() {
        val missing = assertFailsWith<Failure> { Model.load(TestEnv.modelsDir.resolve("no-such-model.gguf"), cpuOnly = true) }
        assertContains(missing.message!!, "./get-model.sh")
        for (notAModel in listOf("pom.xml", "src")) {
            val failure = assertFailsWith<Failure> { Model.load(Locations.home.resolve(notAModel), cpuOnly = true) }
            assertEquals(1, failure.exitCode)
            assertContains(failure.message!!, "cannot load model")
        }
    }

    /** The first buffer of Model.piece() has 64 bytes; this token of Hy-MT3-1.8B has 512, the most of all three models. */
    @Test
    fun `a token longer than the first buffer comes back whole`() {
        Model.load(TestEnv.requireModel("Hy-MT3-1.8B-Q4_K_M.gguf"), cpuOnly = true).use { model ->
            assertEquals(512, model.piece(118976).size)
        }
    }
}
