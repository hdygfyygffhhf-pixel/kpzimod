package com.example.kpzi.engine.installer

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Installs the SMAPI Android payload as a normalized archive in the app's private files. */
class SmapiRuntimePackage(private val filesDir: File) {
    val installedArchive = File(filesDir, "smapi-runtime.zip")

    enum class State { MISSING, INSTALLED, INVALID }

    fun state(): State {
        if (!installedArchive.exists()) return State.MISSING
        if (!installedArchive.isFile || installedArchive.length() !in 1..MAX_NORMALIZED_BYTES) {
            return State.INVALID
        }
        return try {
            ZipFile(installedArchive).use { archive ->
                val allRequired = REQUIRED_FILES.all { name ->
                    archive.getEntry(name)?.let { !it.isDirectory && it.size > 0 } == true
                }
                if (archive.size() !in 1..MAX_ENTRIES || !allRequired) return State.INVALID
                val hasAssemblyHeader = archive.getInputStream(archive.getEntry(MAIN_ASSEMBLY)).use { data ->
                    data.read() == 'M'.code && data.read() == 'Z'.code
                }
                if (hasAssemblyHeader) State.INSTALLED else State.INVALID
            }
        } catch (_: java.io.IOException) {
            State.INVALID
        }
    }

    /** Reads the version resource of the installed assembly, independent of the selected download version. */
    fun installedVersion(): String? = try {
        if (state() != State.INSTALLED) null else ZipFile(installedArchive).use { archive ->
            val entry = archive.getEntry(MAIN_ASSEMBLY)
            if (entry.size !in 2..16_777_216L) null
            else archive.getInputStream(entry).use { assemblyVersion(it.readBytes()) }
        }
    } catch (_: java.io.IOException) {
        null
    }

    fun install(source: InputStream) {
        val input = File.createTempFile("smapi-download-", ".zip", filesDir)
        try {
            input.outputStream().buffered().use { copyBounded(source, it, MAX_ZIP_BYTES) }
            val staged = File.createTempFile("smapi-install-", ".zip", filesDir)
            try {
                normalizeArchive(input, staged)
                RandomAccessFile(staged, "rw").use { it.fd.sync() }
                // Both files are on the same Android filesystem. A failed rename preserves the old archive.
                check(staged.renameTo(installedArchive)) { "บันทึกไฟล์ SMAPI ไม่สำเร็จ" }
            } finally {
                staged.delete()
            }
        } finally {
            input.delete()
        }
    }

    private fun normalizeArchive(input: File, output: File) {
        ZipFile(input).use { archive ->
            require(archive.size() in 1..MAX_ENTRIES) { "จำนวนไฟล์ใน ZIP ของ SMAPI ไม่ถูกต้อง" }
            val files = archive.entries().asSequence().filterNot(ZipEntry::isDirectory).toList()
            val main = files.singleOrNull { it.name.substringAfterLast('/') == MAIN_ASSEMBLY }
                ?: error("ไม่พบ $MAIN_ASSEMBLY ใน ZIP ของ SMAPI สำหรับ Android")
            val prefix = main.name.substringBeforeLast('/', missingDelimiterValue = "")
            require(prefix.isEmpty() || (prefix.startsWith("SMAPI-") && '/' !in prefix)) {
                "โครงสร้างโฟลเดอร์ SMAPI ไม่ตรงกับแพ็กเกจ Android"
            }

            val seen = mutableSetOf<String>()
            var remaining = MAX_EXPANDED_BYTES
            ZipOutputStream(output.outputStream().buffered()).use { normalized ->
                for (entry in files) {
                    val fullPath = entry.name
                    val parts = fullPath.split('/')
                    val path = if (prefix.isEmpty()) fullPath else fullPath.removePrefix("$prefix/")
                    require(
                        (prefix.isEmpty() || fullPath.startsWith("$prefix/")) &&
                            parts.all { it.isNotEmpty() && it != "." && it != ".." } &&
                            fullPath.none { it == '\\' || it == ':' || it.isISOControl() } &&
                            seen.add(path),
                    ) { "พบเส้นทางไฟล์ที่ไม่รองรับใน ZIP ของ SMAPI" }
                    require(
                        (path.startsWith("smapi-internal/") || ('/' !in path && path.endsWith(".dll"))) &&
                            entry.size > 0,
                    ) { "พบไฟล์ที่ไม่รองรับใน ZIP ของ SMAPI" }

                    normalized.putNextEntry(ZipEntry(path))
                    archive.getInputStream(entry).buffered().use { data ->
                        if (path == MAIN_ASSEMBLY) {
                            data.mark(2)
                            require(data.read() == 'M'.code && data.read() == 'Z'.code) { "ไฟล์ SMAPI DLL เสียหาย" }
                            data.reset()
                        }
                        remaining -= copyBounded(data, normalized, remaining)
                    }
                    normalized.closeEntry()
                }
            }
            require(seen.containsAll(REQUIRED_FILES)) {
                "ไฟล์ตั้งค่าของ SMAPI ใน ZIP ไม่ครบ"
            }
        }
    }

    private fun copyBounded(source: InputStream, output: OutputStream, maxBytes: Long): Long {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val bytes = source.read(buffer)
            if (bytes < 0) return total
            total += bytes
            require(total <= maxBytes) { "ขนาดไฟล์ SMAPI เกินที่รองรับ" }
            output.write(buffer, 0, bytes)
        }
    }

    internal companion object {
        private fun readWord(bytes: ByteArray, pos: Int) = (bytes[pos].toInt() and 255) or ((bytes[pos + 1].toInt() and 255) shl 8)

        private fun readInt(bytes: ByteArray, pos: Int) = readWord(bytes, pos) or (readWord(bytes, pos + 2) shl 16)

        /**
         * SMAPI Android builds keep the upstream ProductVersion and expose their own patch
         * version through Constants.ApiVersionForAndroid. The getter's ldstr is in #US.
         */
        private fun androidVersion(bytes: ByteArray, upstream: String): String? {
            val pattern = Regex(Regex.escape(upstream.split('.').take(3).joinToString(".")) + "\\.[0-9]{1,6}")
            for (base in 0 until bytes.size - 24) {
                if (bytes[base] != 0x42.toByte() || readInt(bytes, base) != 0x424a5342) continue // BSJB
                val versionLength = readInt(bytes, base + 12)
                if (versionLength !in 4..128 || base + 20 + versionLength > bytes.size) continue
                var header = base + 16 + versionLength
                val count = readWord(bytes, header + 2)
                if (count !in 1..16) continue
                header += 4
                val streams = mutableMapOf<String, IntRange>()
                repeat(count) {
                    if (header > bytes.size - 12) return@repeat
                    val relativeOffset = readInt(bytes, header)
                    val size = readInt(bytes, header + 4)
                    val nameOffset = header + 8
                    var end = nameOffset
                    while (end < minOf(nameOffset + 32, bytes.size) && bytes[end] != 0.toByte()) end++
                    if (end == minOf(nameOffset + 32, bytes.size)) return@repeat
                    val start = base.toLong() + relativeOffset
                    if (relativeOffset >= 0 && size > 0 && start + size <= bytes.size) {
                        streams[String(bytes, nameOffset, end - nameOffset, Charsets.US_ASCII)] = start.toInt() until start.toInt() + size
                    }
                    header = (end + 4) and -4
                }
                val names = streams["#Strings"] ?: continue
                val literals = streams["#US"] ?: continue
                val name = "get_ApiVersionForAndroid".toByteArray(Charsets.US_ASCII)
                if (names.none { at -> at + name.size < names.last && bytes[at] == name[0] &&
                        name.indices.all { bytes[at + it] == name[it] } && bytes[at + name.size] == 0.toByte() }) continue
                val matches = mutableSetOf<String>()
                var offset = literals.first + 1
                while (offset <= literals.last) {
                    val first = bytes[offset++].toInt() and 255
                    val length = when {
                        first < 128 -> first
                        first < 192 && offset <= literals.last -> ((first and 63) shl 8) or (bytes[offset++].toInt() and 255)
                        first < 224 && offset + 2 <= literals.last -> {
                            val result = ((first and 31) shl 24) or ((bytes[offset].toInt() and 255) shl 16) or
                                ((bytes[offset + 1].toInt() and 255) shl 8) or (bytes[offset + 2].toInt() and 255)
                            offset += 3
                            result
                        }
                        else -> break
                    }
                    if (length > literals.last + 1 - offset) break
                    if (length in 13..45 && length % 2 == 1) {
                        val value = String(bytes, offset, length - 1, Charsets.UTF_16LE)
                        if (pattern.matches(value)) matches.add(value)
                    }
                    offset += length
                }
                // Multiple candidates are ambiguous; keep the upstream API version instead.
                return matches.singleOrNull()
            }
            return null
        }

        // Windows/.NET string version resources consist of a length header and a
        // NUL-terminated UTF-16 key, followed by a DWORD-aligned UTF-16 value.
        fun assemblyVersion(data: ByteArray): String? {
            fun word(index: Int) = (data[index].toInt() and 255) or ((data[index + 1].toInt() and 255) shl 8)
            val version = Regex("[0-9]+(?:\\.[0-9]+){1,3}(?:-[A-Za-z0-9.-]+)?(?:\\+[A-Za-z0-9.-]+)?")
            for (field in listOf("ProductVersion", "FileVersion")) {
                val key = (field + '\u0000').toByteArray(Charsets.UTF_16LE)
                for (offset in 6 until data.size - key.size) {
                    if (data[offset] != key[0] || !key.indices.all { data[offset + it] == key[it] }) continue
                    val length = word(offset - 6)
                    val valueLength = word(offset - 4)
                    val valueOffset = (offset + key.size + 3) and -4
                    if (word(offset - 2) != 1 || valueLength !in 2..100 ||
                        valueOffset + valueLength * 2 > minOf(data.size, offset - 6 + length)
                    ) continue
                    val text = String(data, valueOffset, (valueLength - 1) * 2, Charsets.UTF_16LE).trim()
                    if (version.matches(text)) {
                        val upstream = text.substringBefore('+')
                        return androidVersion(data, upstream) ?: upstream
                    }
                }
            }
            return null
        }

        const val MAIN_ASSEMBLY = "StardewModdingAPI.dll"
        val REQUIRED_FILES = setOf(MAIN_ASSEMBLY, "smapi-internal/config.json", "smapi-internal/i18n/default.json")
        const val MAX_NORMALIZED_BYTES = 100L * 1024 * 1024
        const val MAX_ENTRIES = 512
        const val MAX_ZIP_BYTES = 32L * 1024 * 1024
        const val MAX_EXPANDED_BYTES = 96L * 1024 * 1024
    }
}
