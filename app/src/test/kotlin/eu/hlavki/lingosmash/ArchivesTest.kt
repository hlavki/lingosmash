package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermission
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A small tar writer: ustar headers, GNU long names, pax records; enough to make what the releases contain. */
internal class TarWriter {
    private val out = ByteArrayOutputStream()

    private fun header(name: String, type: Char, size: Long, mode: Int, link: String): ByteArray {
        val header = ByteArray(512)
        fun put(text: String, offset: Int, length: Int) {
            val bytes = text.toByteArray()
            bytes.copyInto(header, offset, 0, minOf(length, bytes.size))
        }
        put(name, 0, 100)
        put("%07o".format(mode), 100, 8)
        put("%07o".format(0), 108, 8)
        put("%07o".format(0), 116, 8)
        put("%011o".format(size), 124, 12)
        put("%011o".format(0), 136, 12)
        header[156] = type.code.toByte()
        put(link, 157, 100)
        put("ustar", 257, 6)
        put("00", 263, 2)
        for (i in 148 until 156) header[i] = ' '.code.toByte()
        put("%06o".format(header.sumOf { it.toInt() and 0xff }) + "\u0000 ", 148, 8)
        return header
    }

    private fun data(bytes: ByteArray) {
        out.write(bytes)
        out.write(ByteArray(((512 - bytes.size % 512) % 512)))
    }

    fun entry(name: String, type: Char, content: ByteArray = ByteArray(0), mode: Int = 0b110_100_100, link: String = "") = apply {
        out.write(header(name, type, content.size.toLong(), mode, link))
        data(content)
    }

    fun file(name: String, text: String, mode: Int = 0b110_100_100) = entry(name, '0', text.toByteArray(), mode)
    fun dir(name: String) = entry(name, '5', mode = 0b111_101_101)
    fun link(name: String, target: String) = entry(name, '2', link = target)

    /** A GNU long name for the next entry. */
    fun longName(name: String) = entry("././@LongLink", 'L', (name + "\u0000").toByteArray())

    /** pax records for the next entry. */
    fun pax(vararg records: Pair<String, String>) = entry(
        "PaxHeaders/x", 'x',
        records.joinToString("") { (key, value) ->
            val body = " $key=$value\n"
            var length = body.toByteArray().size + 1
            while ((length.toString() + body).toByteArray().size != length) length++
            length.toString() + body
        }.toByteArray(),
    )

    fun gzip(to: Path, end: Boolean = true): Path {
        if (end) out.write(ByteArray(1024))
        GZIPOutputStream(Files.newOutputStream(to)).use { it.write(out.toByteArray()) }
        return to
    }
}

class ArchivesTest {
    private val dir: Path = createTempDirectory("lingosmash-archives")
    private val into: Path = dir.resolve("into")
    private val posix = "posix" in FileSystems.getDefault().supportedFileAttributeViews()

    @Test
    fun `a release's tar - folders, modes, links, long names and pax names`() {
        val long = "lingosmash-macos-arm64/LingoSmash.app/Contents/runtime/Contents/Home/lib/" + "a-rather-long-name".repeat(6) + ".dylib"
        val paxName = "lingosmash-macos-arm64/" + "pax-named-file-".repeat(8) + ".txt"
        val archive = TarWriter()
            .dir("lingosmash-linux-x86_64/")
            .dir("lingosmash-linux-x86_64/bin/")
            .file("lingosmash-linux-x86_64/bin/lingosmash-ui", "#!/bin/sh\n", mode = 0b111_101_101)
            .file("lingosmash-linux-x86_64/lib/native/lib/libllama.so.1.2.0", "ELF")
            // links need a privilege on Windows that a build server may not have; the releases have them only for Linux and macOS
            .apply { if (posix) link("lingosmash-linux-x86_64/lib/native/lib/libllama.so.1", "libllama.so.1.2.0") }
            .longName(long).file("ignored-short-name", "long")
            .pax("path" to paxName, "mtime" to "1.5").file("ignored-too", "pax")
            .file("lingosmash-macos-arm64/._README.txt", "AppleDouble")
            .gzip(dir.resolve("a.tar.gz"))
        Archives.unpack(archive, into)
        val launcher = into.resolve("lingosmash-linux-x86_64/bin/lingosmash-ui")
        assertEquals("#!/bin/sh\n", Files.readString(launcher))
        if (posix) {
            assertTrue(PosixFilePermission.OWNER_EXECUTE in Files.getPosixFilePermissions(launcher))
            assertFalse(PosixFilePermission.OWNER_EXECUTE in Files.getPosixFilePermissions(into.resolve("lingosmash-linux-x86_64/lib/native/lib/libllama.so.1.2.0")))
            val link = into.resolve("lingosmash-linux-x86_64/lib/native/lib/libllama.so.1")
            assertTrue(Files.isSymbolicLink(link))
            assertEquals("ELF", Files.readString(link))
        }
        assertEquals("long", Files.readString(into.resolve(long)))
        assertEquals("pax", Files.readString(into.resolve(paxName)))
        assertFalse(Files.exists(into.resolve("lingosmash-macos-arm64/._README.txt")), "AppleDouble files stay out")
        assertFalse(Files.exists(into.resolve("ignored-short-name")))
    }

    @Test
    fun `nothing lands outside the folder`() {
        for ((case, archive) in listOf(
            "dot-dot" to TarWriter().file("lingosmash/../../evil", "x"),
            "absolute" to TarWriter().file("/tmp/evil", "x"),
            "link out" to TarWriter().link("lingosmash/out", "../../outside"),
            "absolute link" to TarWriter().link("lingosmash/etc", "/etc/passwd"),
            "long name out" to TarWriter().longName("../evil").file("x", "x"),
        )) {
            val failure = assertFailsWith<Failure>(case) {
                Archives.unpack(
                    archive.gzip(dir.resolve("$case.tar.gz".replace(' ', '-'))),
                    dir.resolve("into-${case.replace(' ', '-')}")
                )
            }
            assertContains(failure.message!!, "archive", message = case)
        }
        assertFalse(Files.exists(dir.resolve("evil")))
        assertFailsWith<Failure> { Archives.inside(into, "C:/Windows/evil") }
        assertFailsWith<Failure> { Archives.inside(into, "lingosmash\\..\\..\\evil") }
    }

    @Test
    fun `an archive that ends early is a failure`() {
        val archive = TarWriter().file("lingosmash/a", "x".repeat(2000)).gzip(dir.resolve("whole.tar.gz"), end = false)
        val bytes = java.util.zip.GZIPInputStream(Files.newInputStream(archive)).readAllBytes()
        val cut = dir.resolve("cut.tar.gz")
        GZIPOutputStream(Files.newOutputStream(cut)).use { it.write(bytes, 0, 1200) }
        assertContains(assertFailsWith<Failure> { Archives.unpack(cut, into) }.message!!, "ends in the middle")
    }

    @Test
    fun `a zip, as the Windows build is`() {
        val zip = dir.resolve("w.zip")
        ZipOutputStream(Files.newOutputStream(zip)).use { out ->
            out.putNextEntry(ZipEntry("lingosmash-windows-x64/"))
            out.putNextEntry(ZipEntry("lingosmash-windows-x64/lingosmash-ui.exe"))
            out.write("MZ".toByteArray())
            out.putNextEntry(ZipEntry("lingosmash-windows-x64/app/lingosmash-ui.cfg"))
            out.write("[Application]".toByteArray())
        }
        Archives.unpack(zip, into)
        assertEquals("MZ", Files.readString(into.resolve("lingosmash-windows-x64/lingosmash-ui.exe")))
        assertEquals("[Application]", Files.readString(into.resolve("lingosmash-windows-x64/app/lingosmash-ui.cfg")))
        val evil = dir.resolve("evil.zip")
        ZipOutputStream(Files.newOutputStream(evil)).use { out ->
            out.putNextEntry(ZipEntry("../evil.exe"))
            out.write("MZ".toByteArray())
        }
        assertFailsWith<Failure> { Archives.unpack(evil, dir.resolve("into-evil")) }
        assertFalse(Files.exists(dir.resolve("evil.exe")))
        assertFailsWith<Failure> { Archives.unpack(dir.resolve("w.rar").also { Files.writeString(it, "") }, into) }
    }
}
