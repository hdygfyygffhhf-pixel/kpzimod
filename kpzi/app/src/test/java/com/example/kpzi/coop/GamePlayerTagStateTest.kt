package com.example.kpzi.coop

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.kpzi.data.local.SettingsPreferences
import com.example.kpzi.data.local.UserSettings
import com.example.kpzi.domain.model.SmapiStatus
import com.example.kpzi.ui.i18n.AppLanguage
import com.example.kpzi.ui.i18n.LocalAppLanguage
import com.example.kpzi.ui.screens.SettingsScreen
import com.example.ui.theme.KpziTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GamePlayerTagStateTest {
    private val room = GameCommsSession("120456", "test", 1, chat = false, voice = true, createdAt = 58)

    @Test fun onlyRemoteActiveMicrophonesAreSentAndMuteClearsTheWave() {
        val owner = Any()
        try {
            val live = listOf(
                player(1), player(2), player(3).copy(serverMuted = true),
                player(4).copy(online = false), player(5).copy(speaking = false),
            )
            GamePlayerTagState.publish(owner, room, enabled = true, players = live, realtime = true)
            val active = read()
            assertEquals("[[2,3],[5,1]]", active.getJSONArray("voices").toString())
            GamePlayerTagState.publish(owner, room, enabled = true, players = live, realtime = true)
            assertNull(GamePlayerTagState.read(room.code, room.memberId, room.createdAt, active.getLong("revision")))
            assertEquals("", GamePlayerTagState.read(room.code, room.memberId, room.createdAt + 1, 0))

            val muted = live.map { if (it.id == 2) it.copy(micOn = false) else it }
            GamePlayerTagState.publish(owner, room, enabled = true, players = muted, realtime = true)
            assertEquals("[[5,1]]", read().getJSONArray("voices").toString())
            GamePlayerTagState.publish(owner, room, enabled = true, players = live, realtime = false)
            assertEquals("[[2,1],[5,1]]", read().getJSONArray("voices").toString())
            GamePlayerTagState.publish(owner, room, enabled = false, players = live, realtime = true)
            assertFalse(read().getBoolean("enabled"))
            assertEquals(0, read().getJSONArray("voices").length())
        } finally {
            GamePlayerTagState.clear(owner)
        }
        assertEquals("", GamePlayerTagState.read(room.code, room.memberId, room.createdAt, 0))
    }

    @Test fun aSixteenPlayerRoomKeepsAllFifteenRemoteMics() {
        val owner = Any()
        try {
            GamePlayerTagState.publish(owner, room, true, (1..16).map(::player), realtime = true)
            val voices = read().getJSONArray("voices")
            assertEquals(15, voices.length())
            assertEquals(16, voices.getJSONArray(14).getInt(0))
        } finally {
            GamePlayerTagState.clear(owner)
        }
    }

    @Test fun nameTagSettingPersistsAndDefaultsToEnabled() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pref = SettingsPreferences(context)
        assertTrue(pref.settingsFlow.first().showPlayerNameTags)
        try {
            pref.setShowPlayerNameTags(false)
            assertFalse(SettingsPreferences(context).settingsFlow.first().showPlayerNameTags)
        } finally {
            pref.setShowPlayerNameTags(true)
        }
    }

    private fun read() = JSONObject(requireNotNull(GamePlayerTagState.read(room.code, room.memberId, room.createdAt, 0)))

    private fun player(id: Int) = CoopPlayer(id, "ชื่อ $id", false, true, true, true,
        inVoice = true, speaking = true, micOn = true)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class PlayerNameTagSettingsUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun settingsSwitchTogglesAndHasThaiAndEnglishLabels() {
        var settings by mutableStateOf(UserSettings())
        var language by mutableStateOf(AppLanguage.THAI)
        compose.setContent {
            KpziTheme(ThemeMode.LIGHT) {
                CompositionLocalProvider(LocalAppLanguage provides language) {
                    SettingsScreen(
                        settings = settings,
                        smapiStatus = SmapiStatus(false, null, "4.3.2.5", "", false),
                        userProfile = null, conflictCount = 0, notificationsEnabled = true,
                        onConfigureNotifications = {}, onPickGameModsFolder = {}, onOpenSmapiManager = {},
                        onOpenConflictDetection = {}, onOpenNexusAccount = {},
                        onOpenSaveBackup = {}, onOpenLogs = {}, onThemeModeChange = {},
                        onLanguageChange = { language = it },
                        onShowPlayerNameTagsChange = { settings = settings.copy(showPlayerNameTags = it) },
                    )
                }
            }
        }

        compose.onNodeWithText("ป้ายชื่อผู้เล่นในเกม").assertIsDisplayed()
        val toggle = compose.onNodeWithTag("settings_player_name_tags")
        toggle.assertIsOn().performClick()
        toggle.assertIsOff()
        compose.runOnIdle { language = AppLanguage.ENGLISH }
        compose.onNodeWithText("In-game player name tags").assertIsDisplayed()
        toggle.performClick().assertIsOn()
    }
}
