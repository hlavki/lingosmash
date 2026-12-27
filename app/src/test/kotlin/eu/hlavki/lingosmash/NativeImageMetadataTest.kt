package eu.hlavki.lingosmash

import eu.hlavki.lingosmash.ee.PolicyCalls
import org.json.JSONObject
import eu.hlavki.lingosmash.ffi.ggml_log_callback
import eu.hlavki.lingosmash.ffi.llama_h
import java.lang.foreign.AddressLayout
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.MemoryLayout
import java.lang.foreign.PaddingLayout
import java.lang.foreign.StructLayout
import java.lang.foreign.ValueLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

private const val FILE = "META-INF/native-image/eu.hlavki.lingosmash/lingosmash/reachability-metadata.json"

/**
 * A native image (./build-native.sh) can only do what it was told about when it was built. The file above
 * lists the signature of every foreign call, the classes that are used by reflection and the resources.
 * These tests keep it in step with the code; the foreign signatures are derived from the bindings.
 */
class NativeImageMetadataTest {
    private val metadata = JSONObject(javaClass.getResource("/$FILE")!!.readText())

    @Test
    fun `the foreign calls are exactly those of the bindings`() {
        // A binding looks its symbol up when it is asked for its descriptor, so the libraries must be loaded.
        TestEnv.requireNativeLibs()
        val upcalls = listOf(ggml_log_callback.descriptor())
        // The generated class of a callback also makes a downcall handle, for calling such a pointer from Java.
        val downcalls = llama_h::class.java.methods
            .filter { it.name.endsWith("\$descriptor") }
            .map { it.invoke(null) as FunctionDescriptor } + HandWrittenCalls.ALL + PolicyCalls.ALL + upcalls

        val foreign = metadata.getJSONObject("foreign")
        for ((kind, descriptors) in listOf("downcalls" to downcalls, "upcalls" to upcalls)) {
            val expected = descriptors.map(::entry).toSortedSet().toList()
            val listed = foreign.getJSONArray(kind).map { it as JSONObject }
                .map { entry(it.getString("returnType"), it.getJSONArray("parameterTypes").map(Any::toString)) }
            assertEquals(expected, listed, "the \"$kind\" of $FILE should be:\n" + expected.joinToString(",\n"))
        }
    }

    @Test
    fun `the classes and resources it names exist`() {
        val types = metadata.getJSONArray("reflection").map { (it as JSONObject).getString("type") }
        for (type in types) Class.forName(type)
        assertEquals(Options::class.java.name, types.first(), "picocli reads the options by reflection")

        for (resource in metadata.getJSONArray("resources").map { it as JSONObject }) {
            if (!resource.has("module")) assertNotNull(javaClass.getResource("/" + resource.getString("glob").removeSuffix("*")), resource.toString())
        }
    }

    private fun entry(descriptor: FunctionDescriptor): String =
        entry(descriptor.returnLayout().map(::typeName).orElse("void"), descriptor.argumentLayouts().map(::typeName))

    /** One line of the file. */
    private fun entry(returnType: String, parameterTypes: List<String>): String =
        """{"returnType": "$returnType", "parameterTypes": [${parameterTypes.joinToString(", ") { "\"$it\"" }}]}"""

    /** A layout in the notation of native-image: "jint", "void*", "struct(jint,padding(4),void*)". */
    private fun typeName(layout: MemoryLayout): String = when (layout) {
        is AddressLayout -> "void*"
        is ValueLayout -> "j" + layout.carrier().name
        is PaddingLayout -> "padding(${layout.byteSize()})"
        is StructLayout -> layout.memberLayouts().joinToString(",", "struct(", ")", transform = ::typeName)
        else -> error("no native-image notation known for $layout")
    }
}
