package eu.hlavki.lingosmash

import eu.hlavki.lingosmash.ffi.llama_context_params
import eu.hlavki.lingosmash.ffi.llama_model_params
import eu.hlavki.lingosmash.ffi.llama_sampler_chain_params
import java.lang.foreign.AddressLayout
import java.lang.foreign.GroupLayout
import java.lang.foreign.MemoryLayout
import java.lang.foreign.PaddingLayout
import java.lang.foreign.ValueLayout
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The structs that cross the C boundary by value must have exactly the layout the C compiler gives them.
 * `layouts.tsv` is the ground truth: sizeof/alignof/offsetof printed by a C program compiled with gcc
 * against the pinned llama.h (x86_64 Linux). Needs no native library.
 */
class LayoutTest {
    private val generated = mapOf(
        "llama_model_params" to llama_model_params.layout(),
        "llama_context_params" to llama_context_params.layout(),
        "llama_sampler_chain_params" to llama_sampler_chain_params.layout(),
    )

    @Test
    fun `generated struct layouts equal the layouts of the C compiler`() {
        // columns: struct, field, offset, size, align, ffm, c_type
        val rows = javaClass.getResource("/layouts.tsv")!!.readText().lines().drop(1).filter { it.isNotBlank() }.map { it.split('\t') }
        assertEquals(generated.keys, rows.map { it[0] }.toSet())
        for ((struct, layout) in generated) {
            val expected = rows.filter { it[0] == struct }.map { it.subList(1, 6).joinToString(" ") }
            assertEquals(expected, describe(layout), struct)
        }
    }

    /** One line per member in the column order of layouts.tsv (field offset size align ffm), the struct itself first. */
    private fun describe(struct: GroupLayout): List<String> {
        val lines = mutableListOf("(struct) 0 ${struct.byteSize()} ${struct.byteAlignment()} -")
        var offset = 0L
        for (member in struct.memberLayouts()) {
            if (member !is PaddingLayout) {
                lines += "${member.name().get()} $offset ${member.byteSize()} ${member.byteAlignment()} ${kind(member)}"
            }
            offset += member.byteSize()
        }
        return lines
    }

    private fun kind(layout: MemoryLayout): String = when (layout) {
        is AddressLayout -> "ADDRESS"
        is ValueLayout.OfInt -> "JAVA_INT"
        is ValueLayout.OfLong -> "JAVA_LONG"
        is ValueLayout.OfFloat -> "JAVA_FLOAT"
        is ValueLayout.OfBoolean -> "JAVA_BOOLEAN"
        else -> layout.toString()
    }
}
