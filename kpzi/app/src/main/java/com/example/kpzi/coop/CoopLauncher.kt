package com.example.kpzi.coop

import android.content.Context
import android.preference.PreferenceManager
import com.example.R
import com.example.kpzi.data.local.SettingsPreferences
import com.example.kpzi.ui.i18n.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * Prepares a co-op game start for the bundled SMAPI mod "Kpzi Co-op":
 *  - installs/updates Mods/KpziCoop from the APK (res/raw), re-enabling it if the user disabled it,
 *  - unlocks the hidden mobile co-op menu,
 *  - writes <external files>/kpzi-coop/session.json, which the mod reads once at game start.
 */
object CoopLauncher {
    const val MOD_FOLDER = "KpziCoop"

    private fun root(context: Context) = context.getExternalFilesDir(null) ?: context.filesDir

    suspend fun installMod(context: Context) = withContext(Dispatchers.IO) {
        val base = root(context)
        val mods = File(base, "Mods").apply { mkdirs() }
        // a disabled copy (DisabledMods/KpziCoop or Mods/.KpziCoop) would shadow or duplicate the mod
        File(base, "DisabledMods/$MOD_FOLDER").deleteRecursively()
        File(mods, ".$MOD_FOLDER").deleteRecursively()
        val dir = File(mods, MOD_FOLDER).apply { mkdirs() }
        copyRaw(context, R.raw.kpzicoop_dll, File(dir, "KpziCoop.dll"))
        copyRaw(context, R.raw.kpzicoop_manifest, File(dir, "manifest.json"))
    }

    private fun copyRaw(context: Context, id: Int, target: File) {
        val bytes = context.resources.openRawResource(id).use { it.readBytes() }
        if (target.isFile && target.length() == bytes.size.toLong() && target.readBytes().contentEquals(bytes)) return
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) { target.delete(); tmp.renameTo(target) }
    }

    /** Same key the game uses for Game1.UnlockedMultiplayer (default shared preferences of this package). */
    @Suppress("DEPRECATION")
    suspend fun unlockCoopMenu(context: Context) = withContext(Dispatchers.IO) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        // the game process shares this file: skip the disk write when it is already unlocked
        if (!prefs.getBoolean("unlocked_multiplayer", false)) prefs.edit().putBoolean("unlocked_multiplayer", true).commit()
        Unit
    }

    suspend fun writeSession(
        context: Context,
        role: String,
        ticket: CoopTicket,
        roomName: String,
        maxPlayers: Int,
        saveSlot: String?,
        playerName: String = "",
        newFarm: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        val dir = File(root(context), "kpzi-coop").apply { mkdirs() }
        val settings = try {
            SettingsPreferences(context).settingsFlow.first()
        } catch (_: IOException) {
            null
        }
        val body = JSONObject()
            .put("role", role)
            .put("code", ticket.code)
            .put("token", ticket.token)
            .put("memberId", ticket.memberId)
            .put("chatEnabled", ticket.room.chatEnabled)
            .put("voiceEnabled", ticket.room.voiceEnabled)
            .put("uiLanguage", (settings?.appLanguage ?: AppLanguage.THAI).code)
            .put("showPlayerNameTags", settings?.showPlayerNameTags ?: true)
            .put("relayHost", ticket.relay.host)
            .put("relayPort", ticket.relay.port)
            .put("relayWs", ticket.relay.ws)
            .put("transport", "auto")
            .put("saveSlot", saveSlot.orEmpty())
            .put("newFarm", newFarm)
            .put("roomName", roomName)
            .put("maxPlayers", maxPlayers)
            .put("playerName", playerName)
            .put("createdAt", System.currentTimeMillis())
        val tmp = File(dir, "session.json.tmp")
        tmp.writeText(body.toString())
        val target = File(dir, "session.json")
        if (!tmp.renameTo(target)) { target.delete(); tmp.renameTo(target) }
        File(dir, "status.json").delete()
    }

    /** The game is running a co-op farm right now (the mod rewrites status.json every few seconds while it is). */
    fun gameBusyWithFarm(context: Context): Boolean = runCatching {
        val f = File(root(context), "kpzi-coop/status.json")
        if (!f.isFile || System.currentTimeMillis() - f.lastModified() > 30_000) false
        else JSONObject(f.readText()).optString("state").let { it.startsWith("host") || it.startsWith("client") || it == "joined_farm" || it == "joining" }
    }.getOrDefault(false)

    /** true while the mod has not picked the request up yet (it renames session.json when it starts handling it). */
    fun sessionPending(context: Context): Boolean = File(root(context), "kpzi-coop/session.json").isFile

    fun clearSession(context: Context) {
        val dir = File(root(context), "kpzi-coop")
        File(dir, "session.json").delete()
        File(dir, "session.used.json").delete()
    }

    fun clearCreatedFarmSlot(context: Context, code: String) {
        if (code.matches(Regex("[0-9]{6}"))) File(root(context), "kpzi-coop/farm-$code.txt").delete()
    }

    fun readCreatedFarmSlot(context: Context, code: String): String? = runCatching {
        if (!code.matches(Regex("[0-9]{6}"))) return null
        val slot = File(root(context), "kpzi-coop/farm-$code.txt").readText().trim()
        if (slot.isBlank() || slot.contains('/') || slot.contains('\\') || slot == "." || slot == "..") return null
        val save = File(CoopSaves.savesDir(context), slot)
        slot.takeIf { File(save, slot).isFile && File(save, "SaveGameInfo").isFile }
    }.getOrNull()

    /** Last state written by the mod (status.json), e.g. waiting_host, joining, hosting. */
    fun readStatus(context: Context): String? = runCatching {
        val f = File(root(context), "kpzi-coop/status.json")
        if (!f.isFile || System.currentTimeMillis() - f.lastModified() > 10 * 60_000) null
        else JSONObject(f.readText()).optString("state").ifBlank { null }
    }.getOrNull()
}
