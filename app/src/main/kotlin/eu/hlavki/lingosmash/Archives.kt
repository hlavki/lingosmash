package eu.hlavki.lingosmash

import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.attribute.PosixFilePermission
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

/**
 * Unpacks the releases' archives: `.tar.gz` (Linux and macOS, made by GNU tar and bsdtar: ustar, GNU long names,
 * pax headers, symbolic links, file modes) and `.zip` (Windows). Nothing lands outside the folder it unpacks
 * into: an entry or a link that would leave it is a [Failure], as is an archive that ends too early.
 */
object Archives {
    private val posix = "posix" in FileSystems.getDefault().supportedFileAttributeViews()

    fun unpack(archive: Path, into: Path) {
        Files.createDirectories(into)
        val name = archive.fileName.toString()
        try {
            Files.newInputStream(archive).use { input ->
                when {
                    name.endsWith(".zip") -> unzip(input, into)
                    name.endsWith(".tar.gz") || name.endsWith(".tgz") -> untar(GZIPInputStream(BufferedInputStream(input), 1 shl 16), into)
                    else -> throw Failure("$name is no archive LingoSmash knows (.tar.gz or .zip)")
                }
            }
        } catch (e: IOException) {
            throw Failure("cannot unpack $name into $into: ${describe(e)}")
        }
    }

    /** [entry] inside [into], or a [Failure] when it would be outside (absolute, or with `..` past the top). */
    internal fun inside(into: Path, entry: String): Path {
        val clean = entry.replace('\\', '/').trimEnd('/')
        if (clean.isEmpty() || clean.startsWith("/") || Regex("^[A-Za-z]:").containsMatchIn(clean)) throw Failure("an archive entry with an absolute path: $entry")
        val target = into.resolve(clean).normalize()
        if (!target.startsWith(into.normalize()) || target == into.normalize()) throw Failure("an archive entry outside its folder: $entry")
        return target
    }

    /** Whether [name] is macOS's AppleDouble metadata (`._file`, `__MACOSX/`), which bsdtar can add and nothing uses. */
    private fun metadata(name: String) = name.split('/').any { it.startsWith("._") || it == "__MACOSX" }

    private fun unzip(input: InputStream, into: Path) {
        ZipInputStream(BufferedInputStream(input)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (metadata(entry.name)) continue
                val target = inside(into, entry.name)
                if (entry.isDirectory) {
                    Files.createDirectories(target)
                } else {
                    Files.createDirectories(target.parent)
                    Files.copy(zip, target, REPLACE_EXISTING)
                }
            }
        }
    }

    private fun untar(input: InputStream, into: Path) {
        val header = ByteArray(512)
        var longName: String? = null
        var longLink: String? = null
        var pax = emptyMap<String, String>()
        while (true) {
            if (!readBlock(input, header)) throw Failure("the archive ends in the middle")
            if (header.all { it == 0.toByte() }) return // the end
            val type = header[156].toInt().toChar()
            val size = number(header, 124, 12)
            when (type) {
                // what names the next entry
                'L' -> {
                    longName = String(readData(input, size), Charsets.UTF_8).trimEnd('\u0000'); continue
                }

                'K' -> {
                    longLink = String(readData(input, size), Charsets.UTF_8).trimEnd('\u0000'); continue
                }

                'x' -> {
                    pax = paxRecords(readData(input, size)); continue
                }

                'g' -> {
                    skip(input, padded(size)); continue
                }
            }
            val name = longName ?: pax["path"] ?: ustarName(header)
            val link = longLink ?: pax["linkpath"] ?: text(header, 157, 100)
            longName = null
            longLink = null
            pax = emptyMap()
            if (metadata(name) || name.trimEnd('/') == "." || name.trimEnd('/').isEmpty()) {
                skip(input, padded(size))
                continue
            }
            val target = inside(into, name)
            when (type) {
                '0', '\u0000', '7' -> {
                    Files.createDirectories(target.parent)
                    Files.newOutputStream(target).use { out -> copy(input, out, size) }
                    skip(input, padded(size) - size)
                    permissions(target, number(header, 100, 8).toInt())
                }

                '5' -> {
                    Files.createDirectories(target)
                    skip(input, padded(size))
                }

                '2' -> {
                    // a link may point only inside the folder, and only relatively
                    if (link.startsWith("/")) throw Failure("an archive link to an absolute path: $name -> $link")
                    val resolved = target.parent.resolve(link).normalize()
                    if (!resolved.startsWith(into.normalize())) throw Failure("an archive link outside its folder: $name -> $link")
                    Files.createDirectories(target.parent)
                    Files.deleteIfExists(target)
                    Files.createSymbolicLink(target, target.parent.relativize(resolved))
                    skip(input, padded(size))
                }

                '1' -> {
                    // a hard link: a copy of an entry before it
                    val source = inside(into, link)
                    Files.createDirectories(target.parent)
                    Files.copy(source, target, REPLACE_EXISTING, NOFOLLOW_LINKS)
                    skip(input, padded(size))
                }

                else -> skip(input, padded(size)) // devices, fifos: not in a release
            }
        }
    }

    /** ustar's name: the prefix (with the "ustar" magic) and the name. */
    private fun ustarName(header: ByteArray): String {
        val name = text(header, 0, 100)
        val magic = String(header, 257, 5, Charsets.US_ASCII)
        val prefix = if (magic == "ustar") text(header, 345, 155) else ""
        return if (prefix.isEmpty()) name else "$prefix/$name"
    }

    private fun text(header: ByteArray, offset: Int, length: Int): String {
        var end = offset
        while (end < offset + length && header[end] != 0.toByte()) end++
        return String(header, offset, end - offset, Charsets.UTF_8)
    }

    /** An octal number, or GNU's base-256 for large ones (the high bit of the first byte set). */
    private fun number(header: ByteArray, offset: Int, length: Int): Long {
        if (header[offset].toInt() and 0x80 != 0) {
            var value = (header[offset].toLong() and 0x7f)
            for (i in offset + 1 until offset + length) value = (value shl 8) or (header[i].toLong() and 0xff)
            return value
        }
        val digits = text(header, offset, length).trim().trimEnd(' ')
        return if (digits.isEmpty()) 0 else digits.toLong(8)
    }

    /** pax records: `<length> <key>=<value>\n`, the length counting the whole record. */
    private fun paxRecords(bytes: ByteArray): Map<String, String> {
        val records = mutableMapOf<String, String>()
        var at = 0
        while (at < bytes.size) {
            var space = at
            while (space < bytes.size && bytes[space] != ' '.code.toByte()) space++
            val length = String(bytes, at, space - at, Charsets.US_ASCII).toIntOrNull() ?: break
            if (length <= 0 || at + length > bytes.size) break
            val record = String(bytes, space + 1, at + length - space - 2, Charsets.UTF_8)
            val equals = record.indexOf('=')
            if (equals > 0) records[record.substring(0, equals)] = record.substring(equals + 1)
            at += length
        }
        return records
    }

    private fun permissions(file: Path, mode: Int) {
        if (!posix) return
        val set = mutableSetOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)
        if (mode and 0b001_000_000 != 0) set += PosixFilePermission.OWNER_EXECUTE
        if (mode and 0b000_100_000 != 0) set += PosixFilePermission.GROUP_READ
        if (mode and 0b000_001_000 != 0) set += PosixFilePermission.GROUP_EXECUTE
        if (mode and 0b000_000_100 != 0) set += PosixFilePermission.OTHERS_READ
        if (mode and 0b000_000_001 != 0) set += PosixFilePermission.OTHERS_EXECUTE
        Files.setPosixFilePermissions(file, set)
    }

    private fun padded(size: Long) = (size + 511) / 512 * 512

    /** The data of a header entry (a long name, pax records), and the padding after it. */
    private fun readData(input: InputStream, size: Long): ByteArray {
        if (size > 1 shl 20) throw Failure("an archive header of $size bytes")
        val bytes = input.readNBytes(size.toInt())
        if (bytes.size.toLong() != size) throw Failure("the archive ends in the middle")
        skip(input, padded(size) - size)
        return bytes
    }

    private fun readBlock(input: InputStream, block: ByteArray): Boolean = input.readNBytes(block, 0, block.size) == block.size

    private fun copy(input: InputStream, out: java.io.OutputStream, size: Long) {
        val buffer = ByteArray(1 shl 16)
        var left = size
        while (left > 0) {
            val n = input.read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
            if (n < 0) throw Failure("the archive ends in the middle")
            out.write(buffer, 0, n)
            left -= n
        }
    }

    private fun skip(input: InputStream, count: Long) {
        var left = count
        while (left > 0) {
            val n = input.skip(left)
            if (n <= 0) {
                if (input.read() < 0) throw Failure("the archive ends in the middle")
                left--
            } else {
                left -= n
            }
        }
    }
}
