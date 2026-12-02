package com.example.kpzi.coop

import android.content.Context
import android.preference.PreferenceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile

/**
 * What the app can see about the co-op mod on this phone (shown in the "ตรวจสอบมอด" card):
 *  - Mods/KpziCoop/manifest.json (installed + version)
 *  - <external files>/ErrorLogs/SMAPI-latest.txt (SMAPI Android Constants.LogDir), whether it mentions the mod
 *  - kpzi-coop/status.json written by the mod at every step
 */
data class CoopDiagnostics(
    val modVersion: String?,
    val smapiLogFound: Boolean,
    val smapiLogTime: Long?,
    val smapiVersion: String?,
    /** true = log says the mod loaded, false = the log exists but the mod is missing/failed, null = no log */
    val modLoadedInLog: Boolean?,
    val modFailReason: String?,
    val statusState: String?,
    val statusError: String?,
    val statusTime: Long?,
    val coopUnlocked: Boolean,
    val sessionPending: Boolean,
) {
    companion object {
        private fun root(context: Context) = context.getExternalFilesDir(null) ?: context.filesDir
        fun smapiLog(context: Context) = File(root(context), "ErrorLogs/SMAPI-latest.txt")

        @Suppress("DEPRECATION")
        suspend fun read(context: Context): CoopDiagnostics = withContext(Dispatchers.IO) {
            val base = root(context)
            val manifest = File(base, "Mods/${CoopLauncher.MOD_FOLDER}/manifest.json")
            val modVersion = runCatching { JSONObject(manifest.readText().trimStart('\uFEFF')).optString("Version").ifBlank { null } }.getOrNull()
            val log = smapiLog(context)
            val head = if (log.isFile) runCatching { readHead(log, 256 * 1024) }.getOrDefault("") else ""
            val smapiVersion = Regex("SMAPI (\\d+\\.\\d+\\.\\d+[\\w.\\-]*)").find(head)?.groupValues?.get(1)
            val loaded = when {
                !log.isFile -> null
                head.contains("Kpzi Co-op 1.") || head.contains("[Kpzi Co-op]") -> true
                else -> false
            }
            val fail = if (log.isFile) Regex("Kpzi Co-op[^\\n]*because ([^\\n]+)").find(head)?.groupValues?.get(1)?.take(160) else null
            val statusFile = File(base, "kpzi-coop/status.json")
            val status = runCatching { JSONObject(statusFile.readText()) }.getOrNull()
            CoopDiagnostics(
                modVersion = modVersion,
                smapiLogFound = log.isFile,
                smapiLogTime = log.takeIf { it.isFile }?.lastModified(),
                smapiVersion = smapiVersion,
                modLoadedInLog = if (fail != null) false else loaded,
                modFailReason = fail,
                statusState = status?.optString("state")?.ifBlank { null },
                statusError = status?.optString("error")?.ifBlank { null },
                statusTime = statusFile.takeIf { it.isFile }?.lastModified(),
                coopUnlocked = status?.optBoolean("coopUnlocked")
                    ?: PreferenceManager.getDefaultSharedPreferences(context).getBoolean("unlocked_multiplayer", false),
                sessionPending = File(base, "kpzi-coop/session.json").isFile,
            )
        }

        private fun readHead(f: File, max: Int): String {
            RandomAccessFile(f, "r").use { raf ->
                val n = minOf(raf.length(), max.toLong()).toInt()
                val buf = ByteArray(n); raf.readFully(buf)
                return String(buf, Charsets.UTF_8)
            }
        }

        private fun readTail(f: File, max: Int): String {
            RandomAccessFile(f, "r").use { raf ->
                val start = maxOf(0L, raf.length() - max)
                raf.seek(start)
                val buf = ByteArray((raf.length() - start).toInt()); raf.readFully(buf)
                return String(buf, Charsets.UTF_8)
            }
        }

        /** Text sent by "ส่ง log": diagnostics summary + status.json + SMAPI log (head + tail, ≤ 600 KB). Never includes session.json (it has the room token). */
        suspend fun buildUpload(context: Context, d: CoopDiagnostics): String = withContext(Dispatchers.IO) {
            val base = root(context)
            val sb = StringBuilder()
            sb.append("== Kpzi Co-op diagnostics ==\n")
            sb.append("mod installed: ${d.modVersion ?: "no"}\n")
            sb.append("smapi log: ${if (d.smapiLogFound) "found" else "missing"} smapi=${d.smapiVersion ?: "?"}\n")
            sb.append("mod in log: ${d.modLoadedInLog} ${d.modFailReason ?: ""}\n")
            sb.append("status: ${d.statusState} error=${d.statusError}\n")
            sb.append("coop unlocked: ${d.coopUnlocked} session pending: ${d.sessionPending}\n")
            sb.append("mods: ").append(File(base, "Mods").listFiles().orEmpty().filter { it.isDirectory }.joinToString { it.name }).append("\n\n")
            runCatching { sb.append("== status.json ==\n").append(File(base, "kpzi-coop/status.json").readText()).append("\n\n") }
            val log = smapiLog(context)
            if (log.isFile) {
                if (log.length() <= 600_000) sb.append("== SMAPI-latest.txt ==\n").append(log.readText())
                else sb.append("== SMAPI-latest.txt (head) ==\n").append(readHead(log, 200_000))
                    .append("\n...\n== SMAPI-latest.txt (tail) ==\n").append(readTail(log, 380_000))
            } else sb.append("(no SMAPI-latest.txt at ${log.absolutePath})\n")
            // the server proxy accepts ~1 MB of JSON: keep the UTF-8 payload under 700 KB (drop the middle)
            var text = sb.toString()
            while (text.toByteArray(Charsets.UTF_8).size > 700_000) {
                val cut = text.length / 5
                text = text.substring(0, text.length / 2 - cut) + "\n...(cut)...\n" + text.substring(text.length / 2 + cut)
            }
            text
        }
    }
}
