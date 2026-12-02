package com.example.kpzi.coop

import com.example.kpzi.domain.model.InstalledMod
import com.example.kpzi.domain.model.ModDependency
import com.example.kpzi.domain.model.ModManifest
import com.example.kpzi.engine.installer.PendingModInstall
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

private val idPattern = Regex("[A-Za-z0-9_.-]{1,128}")
internal val roomVersionPattern = Regex("[0-9][0-9A-Za-z.+-]{0,47}")
private val controlCharacters = Regex("[\\p{Cc}\\p{Cf}]")
private val updateKeyPattern = Regex(
    "(?:Nexus|ModDrop):[0-9]{1,12}(?:@[A-Za-z0-9_. -]{1,60})?|GitHub:[\\w.-]{1,100}/[\\w.-]{1,100}(?:@[A-Za-z0-9_. -]{1,60})?",
    RegexOption.IGNORE_CASE,
)

data class RoomMod(val id: String, val name: String, val version: String, val author: String, val updateKeys: List<String>, val url: String? = null) {
    internal fun json() = JSONObject().put("id", id).put("name", name).put("version", version)
        .put("author", author).put("updateKeys", JSONArray(updateKeys)).put("url", url)

    companion object {
        internal fun parse(json: JSONObject) = RoomMod(
            json.getString("id"), json.getString("name"), json.getString("version"),
            json.optString("author"), json.optJSONArray("updateKeys").strings(),
            json.optString("url").let(::trustedModUrl),
        )
    }
}

data class RoomModRules(val exactVersions: Boolean, val onlyAllowed: Boolean, val smapiVersion: String, val mods: List<RoomMod>) {
    internal val ids get() = mods.mapTo(mutableSetOf()) { it.id.lowercase() }
    internal fun json() = JSONObject().put("exactVersions", exactVersions).put("onlyAllowed", onlyAllowed)
        .put("smapiVersion", smapiVersion).put("mods", JSONArray(mods.map { it.json() }))

    companion object {
        internal fun parse(json: JSONObject): RoomModRules {
            val mods = json.getJSONArray("mods")
            require(mods.length() <= 256)
            return RoomModRules(json.getBoolean("exactVersions"), json.getBoolean("onlyAllowed"), json.getString("smapiVersion"),
                List(mods.length()) { RoomMod.parse(mods.getJSONObject(it)) })
        }
    }
}

data class ModRoomDraft(
    val enabled: Boolean = false,
    val exactVersions: Boolean = true,
    val onlyAllowed: Boolean = false,
    val ids: Set<String> = emptySet(),
    val urls: Map<String, String> = emptyMap(),
    val installed: List<InstalledMod>? = null,
    val failed: Boolean = false,
)

data class RoomModSnapshot(val game: String?, val smapi: String?, val installed: List<InstalledMod>)
enum class RoomModStatus { READY, MISSING, WRONG_VERSION, DISABLED, UNAPPROVED, DEPENDENCY }
data class RoomModRow(val mod: RoomMod, val status: RoomModStatus, val installedVersion: String? = null, val problem: String? = null)
data class RoomModReview(val room: CoopRoom, val check: RoomModCheck? = null, val failed: Boolean = false)
data class RoomModCheck(
    val rows: List<RoomModRow>,
    val extra: List<RoomModRow>,
    val requiredGame: String?,
    val installedGame: String?,
    val requiredSmapi: String,
    val installedSmapi: String?,
    internal val enabled: List<InstalledMod>,
) {
    val gameOk get() = installedGame != null && requiredGame == installedGame
    val smapiOk get() = installedSmapi != null && exactModVersion(installedSmapi, requiredSmapi)
    val ready get() = rows.count { it.status == RoomModStatus.READY }
    val canJoin get() = gameOk && smapiOk && ready == rows.size && extra.isEmpty()

    internal fun proof(): JSONObject = JSONObject().put("smapiVersion", installedSmapi)
        .put("enabled", JSONArray(enabled.map { JSONObject().put("id", it.uniqueId).put("version", it.manifest.version) }))
}

private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else
    List(minOf(length(), 4)) { optString(it) }.filter { updateKeyPattern.matches(it) }

internal fun trustedModUrl(value: String): String? {
    if (value.length > 350) return null
    val uri = runCatching { URI(value) }.getOrNull() ?: return null
    if (uri.normalize() != uri || uri.scheme != "https" || uri.port != -1 || uri.userInfo != null || uri.query != null || uri.fragment != null) return null
    val path = uri.rawPath.orEmpty().removeSuffix("/")
    val matches = when (uri.host?.lowercase()) {
        "www.nexusmods.com", "nexusmods.com" -> Regex("/stardewvalley/mods/[0-9]+").matches(path)
        "www.moddrop.com", "moddrop.com" -> Regex("/stardew-valley/mods?/[0-9]+(?:-[a-z0-9-]+)?", RegexOption.IGNORE_CASE).matches(path)
        "github.com" -> Regex("/[\\w.-]+/[\\w.-]+(?:/releases(?:/tag/[\\w.+-]+)?)?").matches(path)
        else -> false
    }
    return value.takeIf { matches }
}

internal fun urlFromUpdateKey(key: String): String? {
    if (!updateKeyPattern.matches(key)) return null
    val item = key.substringAfter(':').substringBefore('@')
    if (item.split('/').any { it == "." || it == ".." }) return null
    return when (key.substringBefore(':').lowercase()) {
        "nexus" -> "https://www.nexusmods.com/stardewvalley/mods/$item"
        "moddrop" -> "https://www.moddrop.com/stardew-valley/mods/$item"
        "github" -> "https://github.com/$item/releases"
        else -> null
    }
}

internal fun ModManifest.asRoomMod(link: String? = null): RoomMod {
    val keys = updateKeys.filter { updateKeyPattern.matches(it) }.distinct().take(4)
    return RoomMod(uniqueId, name.replace(controlCharacters, "").trim().take(140).ifBlank { uniqueId },
        version, author.replace(controlCharacters, "").trim().take(100), keys,
        link?.let(::trustedModUrl) ?: keys.firstNotNullOfOrNull(::urlFromUpdateKey))
}

private fun versionCore(version: String) = version.substringBefore('+').substringBefore('-').split('.')
private fun versionSuffix(version: String) = version.substringBefore('+').substringAfter('-', "").lowercase()
internal fun exactModVersion(first: String, second: String): Boolean =
    canonicalVersion(first) == canonicalVersion(second)

private fun canonicalVersion(value: String): Pair<List<String>, String> {
    val parts = versionCore(value.lowercase()).toMutableList()
    while (parts.size > 1 && parts.last() == "0") parts.removeAt(parts.lastIndex)
    return parts to versionSuffix(value)
}

internal fun versionAtLeast(actual: String, minimum: String): Boolean {
    val a = versionCore(actual)
    val b = versionCore(minimum)
    if ((a + b).any { it.toLongOrNull() == null }) return exactModVersion(actual, minimum)
    for (i in 0 until maxOf(a.size, b.size)) {
        val result = (a.getOrNull(i)?.toLong() ?: 0L).compareTo(b.getOrNull(i)?.toLong() ?: 0L)
        if (result != 0) return result > 0
    }
    val first = versionSuffix(actual)
    val second = versionSuffix(minimum)
    if (first == second || first.isEmpty()) return true
    if (second.isEmpty()) return false
    val l = first.split('.')
    val r = second.split('.')
    for (i in 0 until minOf(l.size, r.size)) {
        if (l[i] == r[i]) continue
        val left = l[i].toLongOrNull()
        val right = r[i].toLongOrNull()
        return when {
            left != null && right != null -> left > right
            left != null -> false
            right != null -> true
            else -> l[i] > r[i]
        }
    }
    return l.size > r.size
}

internal fun ModManifest.requiredDependencies(): List<ModDependency> =
    dependencies.filter { it.isRequired } + listOfNotNull(
        contentPackForUniqueId?.let { ModDependency(it, contentPackMinimumVersion) },
    )

private val bundledSmapiIds = setOf("smapi.consolecommands", "smapi.savebackup")

// Check the entire dependency chain, using enabled manifests only. A quiet false result
// would hide the missing mod ID, which a player needs to fix the setup.
internal fun dependencyProblem(
    manifest: ModManifest,
    enabled: Map<String, List<ModManifest>>,
    smapi: String?,
): String? {
    val active = mutableSetOf<String>()
    val checked = mutableSetOf<String>()
    fun visit(mod: ModManifest): String? {
        val id = mod.uniqueId.lowercase()
        if (id in checked) return null
        if (!active.add(id)) return mod.uniqueId
        val minApi = mod.minimumApiVersion
        if (minApi != null && (smapi == null || !versionAtLeast(smapi, minApi))) return "SMAPI ≥ $minApi"
        for (dep in mod.requiredDependencies()) {
            val key = dep.uniqueId.lowercase()
            if (key in bundledSmapiIds && smapi != null && (dep.minimumVersion == null || versionAtLeast(smapi, dep.minimumVersion))) continue
            val child = enabled[key]?.singleOrNull() ?: return dep.uniqueId
            if (dep.minimumVersion != null && !versionAtLeast(child.version, dep.minimumVersion)) return "${dep.uniqueId} ≥ ${dep.minimumVersion}"
            visit(child)?.let { return it }
        }
        active.remove(id)
        checked.add(id)
        return null
    }
    return visit(manifest)
}

internal fun makeRoomModRules(draft: ModRoomDraft, snapshot: RoomModSnapshot): RoomModRules {
    val smapi = snapshot.smapi?.takeIf(roomVersionPattern::matches) ?: throw ModRuleError("smapi_required")
    val enabled = snapshot.installed.filter { it.isEnabled }.groupBy { it.uniqueId.lowercase() }
    val manifests = enabled.mapValues { (_, mods) -> mods.map { it.manifest } }
    val selected = linkedMapOf<String, RoomMod>()
    fun add(id: String) {
        if (id in selected || id in bundledSmapiIds) return
        val mod = manifests[id]?.singleOrNull() ?: throw ModRuleError("invalid_mods", id)
        if (!idPattern.matches(mod.uniqueId) || !roomVersionPattern.matches(mod.version)) throw ModRuleError("invalid_mods", mod.name)
        if (selected.size >= 256) throw ModRuleError("too_many_mods")
        selected[id] = mod.asRoomMod(draft.urls[id])
        mod.requiredDependencies().forEach { add(it.uniqueId.lowercase()) }
    }
    for (id in draft.ids) {
        val mod = manifests[id]?.singleOrNull() ?: throw ModRuleError("invalid_mods", id)
        dependencyProblem(mod, manifests, smapi)?.let { throw ModRuleError("invalid_mods", it) }
        add(id)
    }
    if (selected.isEmpty() && !draft.onlyAllowed) throw ModRuleError("no_mods_selected")
    return RoomModRules(draft.exactVersions, draft.onlyAllowed, smapi, selected.values.toList())
}

internal class ModRuleError(val key: String, val detail: String? = null) : IllegalStateException(key)

internal fun checkRoomMods(room: CoopRoom, snapshot: RoomModSnapshot): RoomModCheck {
    val rules = requireNotNull(room.modRules)
    val installed = snapshot.installed.groupBy { it.uniqueId.lowercase() }
    val enabled = snapshot.installed.filter { it.isEnabled && it.uniqueId.lowercase() !in bundledSmapiIds }
    val enabledManifests = enabled.groupBy({ it.uniqueId.lowercase() }, { it.manifest })
    val rows = rules.mods.map { required ->
        val group = installed[required.id.lowercase()].orEmpty()
        val candidates = group.filter { it.isEnabled }
        val manifest = candidates.singleOrNull()?.manifest
        val version = manifest?.version ?: group.firstOrNull()?.manifest?.version
        val problem = manifest?.let { dependencyProblem(it, enabledManifests, snapshot.smapi) }
        val status = when {
            group.isEmpty() -> RoomModStatus.MISSING
            candidates.isEmpty() -> RoomModStatus.DISABLED
            manifest == null -> RoomModStatus.DEPENDENCY
            rules.exactVersions && !exactModVersion(manifest.version, required.version) -> RoomModStatus.WRONG_VERSION
            problem != null -> RoomModStatus.DEPENDENCY
            else -> RoomModStatus.READY
        }
        RoomModRow(required, status, version, problem ?: required.id.takeIf { candidates.size > 1 })
    }
    val ids = rules.ids
    val extra = if (rules.onlyAllowed) enabled.filter { it.uniqueId.lowercase() !in ids }.map {
        RoomModRow(it.manifest.asRoomMod(), RoomModStatus.UNAPPROVED, it.manifest.version)
    } else emptyList()
    return RoomModCheck(rows, extra, room.gameVersion, snapshot.game, rules.smapiVersion, snapshot.smapi,
        enabled.filter { rules.onlyAllowed || it.uniqueId.lowercase() in ids })
}


internal fun planRoomModInstall(
    rules: RoomModRules,
    installed: List<InstalledMod>,
    chosen: List<PendingModInstall>,
    smapi: String,
    english: Boolean,
): List<PendingModInstall> {
    fun reject(thai: String, en: String, detail: String): Nothing =
        throw IllegalArgumentException((if (english) en else thai) + " · " + detail)

    val active = installed.filter { it.isEnabled }.groupBy { it.uniqueId.lowercase() }
    val selected = chosen.groupBy { it.manifest.uniqueId.lowercase() }
    val required = rules.mods.associateBy { it.id.lowercase() }
    val allowed = required.keys.toMutableSet()
    if (!rules.onlyAllowed) {
        val toCheck = allowed.toMutableList()
        var index = 0
        while (index < toCheck.size) {
            val id = toCheck[index++]
            val manifest = selected[id]?.singleOrNull()?.manifest ?: active[id]?.singleOrNull()?.manifest ?: continue
            for (dependency in manifest.requiredDependencies()) {
                val dependencyId = dependency.uniqueId.lowercase()
                if (allowed.add(dependencyId)) toCheck.add(dependencyId)
            }
        }
    }

    val combined = active.mapValuesTo(mutableMapOf()) { it.value.map { mod -> mod.manifest } }
    val pending = linkedMapOf<String, PendingModInstall>()
    for ((id, group) in selected) {
        val item = group.singleOrNull() ?: reject("พบมอดซ้ำใน ZIP", "Duplicate mod in selected ZIPs", id)
        val manifest = item.manifest
        if (id !in allowed || id in bundledSmapiIds) reject("มอดไม่อยู่ในรายการที่ห้องต้องใช้", "Mod is not required by this room", manifest.name)
        if (!idPattern.matches(manifest.uniqueId) || !roomVersionPattern.matches(manifest.version)) {
            reject("ข้อมูล manifest ไม่ถูกต้อง", "Invalid manifest", manifest.name)
        }
        val version = required[id]?.version
        if (rules.exactVersions && version != null && !exactModVersion(manifest.version, version)) {
            reject("เวอร์ชันใน ZIP ไม่ตรง", "ZIP version does not match", "${manifest.name} · v$version")
        }
        val previous = installed.filter { it.uniqueId.equals(id, true) }
        if (previous.size > 1) reject("ติดตั้งมอดนี้ซ้ำอยู่", "Mod is already installed more than once", manifest.name)
        val current = previous.singleOrNull()
        if (current != null && exactModVersion(current.manifest.version, manifest.version)) continue
        if (current?.isEnabled != false) combined[id] = listOf(manifest)
        pending[id] = item
    }
    for (item in pending.values) {
        dependencyProblem(item.manifest, combined, smapi)?.let { problem ->
            reject("Dependencies ไม่ครบหรือ SMAPI ไม่รองรับ", "Dependency or SMAPI requirement not met", "${item.manifest.name} · $problem")
        }
    }
    // Install prerequisites first so a failed write cannot leave newly installed dependants behind.
    val ordered = mutableListOf<PendingModInstall>()
    val added = mutableSetOf<String>()
    fun visit(id: String) {
        val item = pending[id] ?: return
        if (!added.add(id)) return
        item.manifest.requiredDependencies().forEach { visit(it.uniqueId.lowercase()) }
        ordered.add(item)
    }
    pending.keys.forEach(::visit)
    return ordered
}
