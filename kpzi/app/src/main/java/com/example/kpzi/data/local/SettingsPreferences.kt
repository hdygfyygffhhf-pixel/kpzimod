package com.example.kpzi.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.kpzi.domain.model.NexusModSummary
import com.example.kpzi.ui.i18n.AppLanguage
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val favoriteModsKey = stringPreferencesKey("favorite_nexus_mods")
private val favoriteModsAdapter by lazy {
    Moshi.Builder().build().adapter<List<NexusModSummary>>(
        Types.newParameterizedType(List::class.java, NexusModSummary::class.java),
    )
}

private fun readFavoriteMods(json: String?): List<NexusModSummary> =
    json?.let { runCatching { favoriteModsAdapter.fromJson(it) }.getOrNull() }.orEmpty()

private val Context.kpziDataStore by preferencesDataStore(name = "kpzi_settings")
const val DEFAULT_SMAPI_VERSION = "4.3.2.5"

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val safModsUri: String? = null,
    val safSavesUri: String? = null,
    val safLogUri: String? = null,
    val preferredSmapiVersion: String = DEFAULT_SMAPI_VERSION,
    val autoTranslateDescriptions: Boolean = false,
    val totalPlaytimeSeconds: Long = 0L,
    val activePlaytimeStartMs: Long? = null,
    val totalLaunchCount: Int = 0,
    val lastSessionSeconds: Long = 0L,
    val longestSessionSeconds: Long = 0L,
    val lastPlayedEpochMs: Long? = null,
    val appLanguage: AppLanguage = AppLanguage.THAI,
    val showPlayerNameTags: Boolean = true,
    val allowOfflineInvites: Boolean = false,
)

data class StoppedPlaySession(
    val startedAtMs: Long,
    val endedAtMs: Long,
    val durationSeconds: Long,
    val activeModCount: Int,
    val launchMode: String,
    val newTotalSeconds: Long,
)

class SettingsPreferences(private val context: Context, private val processId: String = currentProcessId) {

    val settingsFlow: Flow<UserSettings> = context.kpziDataStore.data.map { prefs ->
        val themeStr = prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name
        val theme = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.SYSTEM)
        val activeStart = prefs[KEY_ACTIVE_PLAYTIME_START_MS]?.takeIf { prefs[KEY_PROCESS] == processId && it > 0L }
        UserSettings(
            themeMode = theme,
            appLanguage = AppLanguage.entries.firstOrNull { it.name == prefs[KEY_APP_LANGUAGE] } ?: AppLanguage.THAI,
            showPlayerNameTags = prefs[KEY_SHOW_PLAYER_NAME_TAGS] ?: true,
            allowOfflineInvites = prefs[KEY_ALLOW_OFFLINE_INVITES] ?: false,
            safModsUri = prefs[KEY_SAF_MODS_URI],
            safSavesUri = prefs[KEY_SAF_SAVES_URI],
            safLogUri = prefs[KEY_SAF_LOG_URI],
            preferredSmapiVersion = prefs[KEY_PREFERRED_SMAPI_VERSION] ?: DEFAULT_SMAPI_VERSION,
            autoTranslateDescriptions = prefs[KEY_AUTO_TRANSLATE] ?: false,
            totalPlaytimeSeconds = prefs[KEY_TOTAL_PLAYTIME_SECONDS] ?: 0L,
            activePlaytimeStartMs = activeStart,
            totalLaunchCount = prefs[KEY_TOTAL_LAUNCH_COUNT] ?: 0,
            lastSessionSeconds = prefs[KEY_LAST_SESSION_SECONDS] ?: 0L,
            longestSessionSeconds = prefs[KEY_LONGEST_SESSION_SECONDS] ?: 0L,
            lastPlayedEpochMs = prefs[KEY_LAST_PLAYED_EPOCH_MS]?.takeIf { it > 0L },
        )
    }

    val favoriteMods: Flow<List<NexusModSummary>> = context.kpziDataStore.data.map { prefs ->
        readFavoriteMods(prefs[favoriteModsKey])
    }

    suspend fun toggleFavoriteMod(mod: NexusModSummary) {
        context.kpziDataStore.edit { prefs ->
            val favorites = readFavoriteMods(prefs[favoriteModsKey])
            val updated = if (favorites.any { it.modId == mod.modId }) {
                favorites.filterNot { it.modId == mod.modId }
            } else {
                listOf(mod) + favorites
            }
            prefs[favoriteModsKey] = favoriteModsAdapter.toJson(updated)
        }
    }

    val modCategoriesFlow: Flow<ModCategorySettings> = context.kpziDataStore.data.map { prefs ->
        parseModCategories(prefs[MOD_CATEGORIES_KEY])
    }

    suspend fun setModCategory(uniqueId: String, categoryId: String?) {
        val key = modCategoryKey(uniqueId)
        if (key.isEmpty()) return
        context.kpziDataStore.edit { prefs ->
            val current = parseModCategories(prefs[MOD_CATEGORIES_KEY])
            val next = if (categoryId == null) current.assignments - key else {
                if (categoryId !in current.custom && !categoryId.startsWith("built-in:")) return@edit
                current.assignments + (key to categoryId)
            }
            prefs[MOD_CATEGORIES_KEY] = current.copy(assignments = next).encode()
        }
    }

    suspend fun createModCategory(uniqueId: String, name: String, iconId: String? = null) {
        val key = modCategoryKey(uniqueId)
        val label = modCategoryName(name)
        require(key.isNotEmpty() && validModCategoryName(label))
        context.kpziDataStore.edit { prefs ->
            val current = parseModCategories(prefs[MOD_CATEGORIES_KEY])
            // Concurrent requests for the same name reuse one category.
            val existing = current.custom.entries.firstOrNull { it.value.equals(label, ignoreCase = true) }?.key
            val categoryId = existing ?: "custom:${java.util.UUID.randomUUID()}"
            val categories = if (existing == null) current.custom + (categoryId to label) else current.custom
            val icons = if (existing == null && iconId != null) current.icons + (categoryId to iconId) else current.icons
            prefs[MOD_CATEGORIES_KEY] = current.copy(
                custom = categories, assignments = current.assignments + (key to categoryId), icons = icons,
            ).encode()
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.kpziDataStore.edit { it[KEY_APP_LANGUAGE] = language.name }
    }

    suspend fun setAllowOfflineInvites(enabled: Boolean) {
        context.kpziDataStore.edit { it[KEY_ALLOW_OFFLINE_INVITES] = enabled }
    }

    suspend fun setShowPlayerNameTags(enabled: Boolean) {
        context.kpziDataStore.edit { it[KEY_SHOW_PLAYER_NAME_TAGS] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.kpziDataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setSafModsUri(uri: String?) {
        context.kpziDataStore.edit {
            if (uri == null) it.remove(KEY_SAF_MODS_URI) else it[KEY_SAF_MODS_URI] = uri
        }
    }

    suspend fun setSafSavesUri(uri: String?) {
        context.kpziDataStore.edit {
            if (uri == null) it.remove(KEY_SAF_SAVES_URI) else it[KEY_SAF_SAVES_URI] = uri
        }
    }

    suspend fun setSafLogUri(uri: String?) {
        context.kpziDataStore.edit {
            if (uri == null) it.remove(KEY_SAF_LOG_URI) else it[KEY_SAF_LOG_URI] = uri
        }
    }

    suspend fun setPreferredSmapiVersion(version: String) {
        context.kpziDataStore.edit { it[KEY_PREFERRED_SMAPI_VERSION] = version }
    }

    suspend fun setAutoTranslateDescriptions(enabled: Boolean) {
        context.kpziDataStore.edit { it[KEY_AUTO_TRANSLATE] = enabled }
    }

    suspend fun startPlaytimeSession(
        startEpochMs: Long = System.currentTimeMillis(),
        activeModCount: Int = 0,
        launchMode: String = "Stardew Valley",
        gameId: String = java.util.UUID.randomUUID().toString(),
    ): Long {
        var resolvedStart = startEpochMs
        context.kpziDataStore.edit { prefs ->
            val existing = prefs[KEY_ACTIVE_PLAYTIME_START_MS]
            if (existing != null && existing > 0L) {
                resolvedStart = existing
            } else {
                prefs[KEY_ACTIVE_PLAYTIME_START_MS] = startEpochMs
                prefs[KEY_ACTIVE_LAUNCH_MODE] = launchMode
                prefs[KEY_ACTIVE_MOD_COUNT] = activeModCount
                prefs[KEY_PROCESS] = processId
                prefs[KEY_LAST_CONFIRMED] = startEpochMs
                if (prefs[KEY_GAME_ID] != gameId) {
                    prefs[KEY_TOTAL_LAUNCH_COUNT] = (prefs[KEY_TOTAL_LAUNCH_COUNT] ?: 0) + 1
                    prefs[KEY_GAME_ID] = gameId
                }
                prefs[KEY_LAST_PLAYED_EPOCH_MS] = startEpochMs
            }
        }
        return resolvedStart
    }

    suspend fun checkpointPlaytime(endMs: Long) {
        context.kpziDataStore.edit { prefs ->
            if (prefs[KEY_PROCESS] == processId && prefs[KEY_ACTIVE_PLAYTIME_START_MS] != null) {
                prefs[KEY_LAST_CONFIRMED] = endMs
            }
        }
    }

    suspend fun stopPlaytimeSession(
        nowEpochMs: Long = System.currentTimeMillis(),
        interruptedOnly: Boolean = false,
    ): StoppedPlaySession? {
        var stopped: StoppedPlaySession? = null
        context.kpziDataStore.edit { prefs ->
            val existingTotal = prefs[KEY_TOTAL_PLAYTIME_SECONDS] ?: 0L
            val activeStart = prefs[KEY_ACTIVE_PLAYTIME_START_MS]
            if (interruptedOnly && prefs[KEY_PROCESS] == processId) return@edit
            if (activeStart != null && activeStart > 0L) {
                val end = if (prefs[KEY_PROCESS] == processId) nowEpochMs else prefs[KEY_LAST_CONFIRMED] ?: activeStart
                prefs.remove(KEY_PROCESS)
                prefs.remove(KEY_LAST_CONFIRMED)
                if (end == activeStart && interruptedOnly) {
                    prefs.remove(KEY_ACTIVE_PLAYTIME_START_MS)
                    prefs.remove(KEY_ACTIVE_LAUNCH_MODE)
                    prefs.remove(KEY_ACTIVE_MOD_COUNT)
                    return@edit
                }
                val deltaSeconds = ((end - activeStart).coerceAtLeast(0L)) / 1000L
                val newTotal = existingTotal + deltaSeconds
                val prevLongest = prefs[KEY_LONGEST_SESSION_SECONDS] ?: 0L
                val modCount = prefs[KEY_ACTIVE_MOD_COUNT] ?: 0
                val mode = prefs[KEY_ACTIVE_LAUNCH_MODE] ?: "Stardew Valley"

                prefs[KEY_TOTAL_PLAYTIME_SECONDS] = newTotal
                prefs[KEY_LAST_SESSION_SECONDS] = deltaSeconds
                prefs[KEY_LONGEST_SESSION_SECONDS] = maxOf(prevLongest, deltaSeconds)
                prefs[KEY_LAST_PLAYED_EPOCH_MS] = end
                prefs.remove(KEY_ACTIVE_PLAYTIME_START_MS)
                prefs.remove(KEY_ACTIVE_LAUNCH_MODE)
                prefs.remove(KEY_ACTIVE_MOD_COUNT)

                stopped = StoppedPlaySession(
                    startedAtMs = activeStart,
                    endedAtMs = end,
                    durationSeconds = deltaSeconds,
                    activeModCount = modCount,
                    launchMode = mode,
                    newTotalSeconds = newTotal,
                )
            }
        }
        return stopped
    }

    suspend fun resetPlayStats() {
        context.kpziDataStore.edit { prefs ->
            prefs.remove(KEY_PROCESS)
            prefs.remove(KEY_GAME_ID)
            prefs.remove(KEY_LAST_CONFIRMED)
            prefs.remove(KEY_TOTAL_PLAYTIME_SECONDS)
            prefs.remove(KEY_ACTIVE_PLAYTIME_START_MS)
            prefs.remove(KEY_ACTIVE_LAUNCH_MODE)
            prefs.remove(KEY_ACTIVE_MOD_COUNT)
            prefs.remove(KEY_TOTAL_LAUNCH_COUNT)
            prefs.remove(KEY_LAST_SESSION_SECONDS)
            prefs.remove(KEY_LONGEST_SESSION_SECONDS)
            prefs.remove(KEY_LAST_PLAYED_EPOCH_MS)
        }
    }

    private companion object {
        val currentProcessId = java.util.UUID.randomUUID().toString()
        val KEY_PROCESS = stringPreferencesKey("game_timer_process")
        val KEY_GAME_ID = stringPreferencesKey("game_timer_launch")
        val KEY_LAST_CONFIRMED = longPreferencesKey("game_timer_confirmed_end")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
        val KEY_ALLOW_OFFLINE_INVITES = booleanPreferencesKey("allow_offline_invites")
        val KEY_SHOW_PLAYER_NAME_TAGS = booleanPreferencesKey("show_player_name_tags")
        val KEY_SAF_MODS_URI = stringPreferencesKey("saf_mods_uri")
        val KEY_SAF_SAVES_URI = stringPreferencesKey("saf_saves_uri")
        val KEY_SAF_LOG_URI = stringPreferencesKey("saf_log_uri")
        val KEY_PREFERRED_SMAPI_VERSION = stringPreferencesKey("preferred_smapi_version")
        val KEY_AUTO_TRANSLATE = booleanPreferencesKey("auto_translate")
        val KEY_TOTAL_PLAYTIME_SECONDS = longPreferencesKey("total_playtime_seconds")
        val KEY_ACTIVE_PLAYTIME_START_MS = longPreferencesKey("active_playtime_start_ms")
        val KEY_ACTIVE_LAUNCH_MODE = stringPreferencesKey("active_launch_mode")
        val KEY_ACTIVE_MOD_COUNT = intPreferencesKey("active_mod_count")
        val KEY_TOTAL_LAUNCH_COUNT = intPreferencesKey("total_launch_count")
        val KEY_LAST_SESSION_SECONDS = longPreferencesKey("last_session_seconds")
        val KEY_LONGEST_SESSION_SECONDS = longPreferencesKey("longest_session_seconds")
        val KEY_LAST_PLAYED_EPOCH_MS = longPreferencesKey("last_played_epoch_ms")
    }
}
