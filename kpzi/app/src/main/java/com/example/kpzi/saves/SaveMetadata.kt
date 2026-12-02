package com.example.kpzi.saves

import android.util.Xml
import com.example.kpzi.coop.CoopSaves
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.util.zip.InflaterInputStream

internal const val MAX_SAVE_BYTES = 256L * 1024 * 1024

enum class FarmMode { SOLO, COOP, UNKNOWN }

data class GameSave(
    val slot: String,
    val farm: String?,
    val farmer: String?,
    val day: Int?,
    val season: Int?,
    val year: Int?,
    val legacyDate: String?,
    val gold: Long?,
    val playMillis: Long?,
    val lastPlayed: Long?,
    val bytes: Long,
    val map: String?,
    val version: String?,
    val mode: FarmMode,
)

internal fun readGameSave(slot: String, files: List<File>, validateWorld: Boolean): GameSave {
    val info = files.singleOrNull { it.name == "SaveGameInfo" } ?: throw SaveFailure(SaveIssue.MISSING_FILES)
    val main = files.singleOrNull { it.name == slot } ?: throw SaveFailure(SaveIssue.MISSING_FILES)
    val summary = CoopSaves.readSaveInfo(info)
    var mainVersion: String? = null
    var map: String? = null
    var hasFarmer = false
    var hasLocation = false
    var farmerDepth = 0
    var locationsDepth = 0
    var mainFarmer: String? = null
    var mainFarm: String? = null
    var worldId: ULong? = null
    var hasFarmhands = false
    var hasLegacyCabin = false
    var farmhandsDepth: Int? = null
    var legacyFarmerDepth: Int? = null
    readSaveXml(main, "SaveGame", allowCompressed = true) { parser ->
        val depth = parser.depth
        if (farmhandsDepth != null && depth <= farmhandsDepth!!) farmhandsDepth = null
        if (legacyFarmerDepth != null && depth <= legacyFarmerDepth!!) legacyFarmerDepth = null
        if (depth <= farmerDepth) farmerDepth = 0
        if (depth <= locationsDepth) locationsDepth = 0
        when {
            depth == 2 && parser.name == "player" -> {
                hasFarmer = true
                farmerDepth = depth
            }
            depth == 2 && parser.name == "locations" -> locationsDepth = depth
            depth == 2 && parser.name == "uniqueIDForThisGame" -> worldId = parser.nextText().trim().toULongOrNull()
            depth == 3 && locationsDepth == 2 && parser.name == "GameLocation" -> hasLocation = true
            depth == 3 && farmerDepth == 2 && parser.name == "name" -> mainFarmer = parser.nextText()
            depth == 3 && farmerDepth == 2 && parser.name == "farmName" -> mainFarm = parser.nextText()
            depth == 2 && parser.name == "gameVersion" -> mainVersion = parser.nextText().trim().takeIf { it.isNotEmpty() }
            depth == 2 && parser.name == "whichFarm" -> map = parser.nextText().trim().takeIf { it.isNotEmpty() }
            depth == 2 && parser.name == "farmhands" -> {
                farmhandsDepth = depth
            }
            depth == 3 && farmhandsDepth == 2 && parser.name == "Farmer" -> hasFarmhands = true
            parser.name == "indoors" && parser.getAttributeValue("http://www.w3.org/2001/XMLSchema-instance", "type") == "Cabin" ->
                hasLegacyCabin = true
            parser.name.equals("farmhand", ignoreCase = true) && depth > 2 -> legacyFarmerDepth = depth
            legacyFarmerDepth == depth - 1 && parser.name == "name" ->
                if (parser.nextText().isNotBlank()) hasFarmhands = true
        }
    }
    val farmer = summary["name"]?.takeIf(String::isNotBlank)
    val farm = summary["farmName"]?.takeIf(String::isNotBlank)
    if (!hasFarmer || farmer == null || farm == null) throw SaveFailure(SaveIssue.INVALID_SAVE)
    if (validateWorld && (!hasLocation || worldId == null || mainFarmer != farmer || mainFarm != farm)) {
        throw SaveFailure(SaveIssue.INVALID_SAVE)
    }
    val documentedVersion = summary["gameVersion"]?.trim()?.takeIf { it.isNotEmpty() && it != "-1" }
    val version = listOfNotNull(mainVersion?.takeUnless { it == "-1" }, documentedVersion).maxWithOrNull { a, b ->
        compareGameVersions(a, b) ?: 0
    }
    val saveTime = summary["saveTime"]?.toLongOrNull()?.takeIf { it in 1..200_000_000L }
        ?.let { 1_340_323_200_000L + it * 60_000L } // 2012-06-22 UTC, Stardew's saveTime epoch.
    return GameSave(
        slot = slot,
        farm = farm,
        farmer = farmer,
        day = summary["dayOfMonthForSaveGame"]?.toIntOrNull()?.takeIf { it in 1..28 },
        season = summary["seasonForSaveGame"]?.toIntOrNull()?.takeIf { it in 0..3 },
        year = summary["yearForSaveGame"]?.toIntOrNull()?.takeIf { it >= 1 },
        legacyDate = summary["dateStringForSaveGame"]?.takeIf(String::isNotBlank),
        gold = summary["money"]?.toLongOrNull()?.takeIf { it >= 0 },
        playMillis = summary["millisecondsPlayed"]?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }?.toLong(),
        lastPlayed = saveTime ?: maxOf(main.lastModified(), info.lastModified()).takeIf { it > 0 },
        bytes = files.sumOf { it.length() },
        map = map,
        version = version,
        mode = when {
            hasFarmhands -> FarmMode.COOP
            !hasLegacyCabin -> FarmMode.SOLO
            else -> FarmMode.UNKNOWN
        },
    )
}

/** Mobile's fourth number identifies a platform build, not a save-format revision. */
internal fun compareGameVersions(left: String?, right: String?): Int? {
    val version = Regex("""^(\d+)\.(\d+)(?:\.(\d+))?(?:\.\d+)?(?:[-+].*)?$""")
    fun parts(value: String?): List<Int>? {
        val match = value?.let { version.matchEntire(it) } ?: return null
        return (1..3).map { match.groupValues[it].ifEmpty { "0" }.toIntOrNull() ?: return null }
    }
    val a = parts(left) ?: return null
    val b = parts(right) ?: return null
    for (index in a.indices) {
        val order = a[index].compareTo(b[index])
        if (order != 0) return order
    }
    return 0
}

/** A bounded, non-resolving XML reader. The game also accepts older zlib main saves. */
internal fun readSaveXml(
    file: File,
    root: String,
    allowCompressed: Boolean,
    onElement: (XmlPullParser) -> Unit,
) {
    if (file.length() !in 1..MAX_SAVE_BYTES) throw SaveFailure(SaveIssue.INVALID_SAVE)
    file.inputStream().buffered().use { raw ->
        raw.mark(1)
        val first = raw.read()
        raw.reset()
        val input = if (allowCompressed && first == 0x78) InflaterInputStream(raw) else raw
        input.use {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
            parser.setInput(BoundedSaveInput(input), null)
            var foundRoot = false
            while (true) {
                when (parser.nextToken()) {
                    XmlPullParser.DOCDECL -> throw SaveFailure(SaveIssue.INVALID_SAVE)
                    XmlPullParser.START_TAG -> {
                        if (parser.depth > 128) throw SaveFailure(SaveIssue.INVALID_SAVE)
                        if (parser.depth == 1) {
                            if (foundRoot || parser.name != root) throw SaveFailure(SaveIssue.INVALID_SAVE)
                            foundRoot = true
                        }
                        onElement(parser)
                    }
                    XmlPullParser.END_DOCUMENT -> break
                }
            }
            if (!foundRoot) throw SaveFailure(SaveIssue.INVALID_SAVE)
        }
    }
}

private class BoundedSaveInput(input: InputStream) : FilterInputStream(input) {
    private var bytes = 0L

    override fun read(): Int = super.read().also { if (it >= 0) count(1) }
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        super.read(buffer, offset, length).also { if (it > 0) count(it) }

    private fun count(amount: Int) {
        bytes += amount
        if (bytes > MAX_SAVE_BYTES) throw SaveFailure(SaveIssue.TOO_LARGE)
    }
}
