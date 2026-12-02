package com.example.kpzi.coop

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** One farm the host can open for co-op, read from the game's own save folder. */
data class CoopFarm(
    /** Save folder name, e.g. "Kpzi_123456789" — passed to SaveGame.Load by the mod. */
    val slot: String,
    /** Farm name from SaveGameInfo <farmName>; becomes the room name. */
    val farmName: String,
    val farmerName: String,
    val year: Int,
    val season: Int,
    val day: Int,
    val cabins: Int,
    val lastModified: Long,
    /** [CoopFarmTypes] key from <whichFarm>; picks the room thumbnail. */
    val farmType: String = "standard",
)

object CoopSaves {
    /** The embedded game keeps saves in <external files>/Saves (SMAPILoader SaveManager.GetSavesDir). */
    fun savesDir(context: Context): File = File(context.getExternalFilesDir(null) ?: context.filesDir, "Saves")

    suspend fun list(context: Context): List<CoopFarm> = withContext(Dispatchers.IO) {
        savesDir(context).listFiles().orEmpty()
            .filter { it.isDirectory && File(it, "SaveGameInfo").isFile && File(it, it.name).isFile }
            .mapNotNull { dir -> runCatching { read(dir) }.getOrNull() }
            .sortedByDescending { it.lastModified }
    }

    sealed interface DeleteResult {
        data object Deleted : DeleteResult
        data object NotFound : DeleteResult
        data object Unsafe : DeleteResult
        data class Failed(val reason: String) : DeleteResult
    }

    /**
     * Deletes ONE farm: the whole <Saves>/<slot>/ folder (main save, SaveGameInfo and the game's *_old copies).
     * The slot must be a plain folder name that resolves to a direct child of the Saves dir; nothing else is touched.
     * (SMAPI's own save backups and Kpzi's backup tool live elsewhere and are not removed.)
     */
    suspend fun delete(context: Context, slot: String): DeleteResult = withContext(Dispatchers.IO) {
        delete(savesDir(context), slot)
    }

    internal fun delete(saves: File, slot: String): DeleteResult {
        if (slot.isBlank() || slot == "." || slot == ".." || slot.contains('/') || slot.contains('\\') || slot.contains('\u0000')) return DeleteResult.Unsafe
        return try {
            val root = saves.canonicalFile
            val dir = File(root, slot)
            if (!dir.exists()) return DeleteResult.NotFound
            val canon = dir.canonicalFile
            if (canon.parentFile != root || !canon.isDirectory || java.nio.file.Files.isSymbolicLink(dir.toPath())) return DeleteResult.Unsafe
            if (canon.deleteRecursively()) DeleteResult.Deleted else DeleteResult.Failed("ลบไฟล์ไม่หมด")
        } catch (e: Exception) {
            DeleteResult.Failed(e.message ?: "ลบไม่สำเร็จ")
        }
    }

    private fun read(dir: File): CoopFarm {
        val info = File(dir, "SaveGameInfo")
        val fields = readSaveInfo(info)
        val main = File(dir, dir.name)
        val scan = scanMain(main)
        return CoopFarm(
            slot = dir.name,
            farmName = fields["farmName"].orEmpty().ifBlank { dir.name.substringBeforeLast('_') },
            farmerName = fields["name"].orEmpty(),
            year = fields["yearForSaveGame"]?.toIntOrNull() ?: 1,
            season = fields["seasonForSaveGame"]?.toIntOrNull() ?: 0,
            day = fields["dayOfMonthForSaveGame"]?.toIntOrNull() ?: 1,
            cabins = scan.first,
            lastModified = maxOf(main.lastModified(), info.lastModified()),
            farmType = CoopFarmTypes.fromWhichFarm(scan.second),
        )
    }

    /** Shared metadata reader for the multiplayer picker and the save manager. */
    internal fun readSaveInfo(info: File): Map<String, String> {
        val fields = mutableMapOf<String, String>()
        val wanted = setOf(
            "name", "farmName", "yearForSaveGame", "seasonForSaveGame", "dayOfMonthForSaveGame",
            "dateStringForSaveGame", "money", "millisecondsPlayed", "saveTime", "gameVersion", "gameVersionLabel",
        )
        com.example.kpzi.saves.readSaveXml(info, "Farmer", allowCompressed = false) { parser ->
            if (parser.depth == 2 && parser.name in wanted) {
                val key = parser.name
                fields[key] = parser.nextText().also { require(it.length <= 4096) }
            }
        }
        return fields
    }

    /**
     * One streaming pass over the main save: counts cabins (<indoors xsi:type="Cabin">, each farmhand needs one)
     * and reads <whichFarm>N</whichFarm> (the farm map type).
     */
    private fun scanMain(main: File): Pair<Int, Int?> {
        val cabin = "xsi:type=\"Cabin\"".toByteArray()
        val farm = "<whichFarm>".toByteArray()
        var count = 0
        var mc = 0
        var mf = 0
        var which: Int? = null
        var digits: StringBuilder? = null
        main.inputStream().buffered(64 * 1024).use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                for (i in 0 until n) {
                    val b = buf[i]
                    if (digits != null) {
                        if (b in '0'.code.toByte()..'9'.code.toByte() && digits!!.length < 3) { digits!!.append(b.toInt().toChar()); continue }
                        which = digits!!.toString().toIntOrNull(); digits = null
                    }
                    mc = if (b == cabin[mc]) mc + 1 else if (b == cabin[0]) 1 else 0
                    if (mc == cabin.size) { count++; mc = 0 }
                    if (which == null) {
                        mf = if (b == farm[mf]) mf + 1 else if (b == farm[0]) 1 else 0
                        if (mf == farm.size) { digits = StringBuilder(); mf = 0 }
                    }
                }
            }
        }
        return count to which
    }

    fun seasonTh(season: Int) = when (season) { 0 -> "ฤดูใบไม้ผลิ"; 1 -> "ฤดูร้อน"; 2 -> "ฤดูใบไม้ร่วง"; 3 -> "ฤดูหนาว"; else -> "" }
}
