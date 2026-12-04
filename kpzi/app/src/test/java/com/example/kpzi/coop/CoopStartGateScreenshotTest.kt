package com.example.kpzi.coop

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.kpzi.ui.coop.CoopActions
import com.example.kpzi.ui.coop.CoopLaunchOverlay
import com.example.kpzi.ui.coop.PlayTogetherScreen
import com.example.ui.theme.KpziTheme
import com.example.ui.theme.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Start button gate (needs every friend ready) and the full-screen "กำลังเข้าฟาร์ม…" page. Offline: no relay needed. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class CoopStartGateScreenshotTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val out = File(System.getenv("COOP_SHOT_DIR") ?: "/workspace/myapp/screenshots").apply { mkdirs() }
    private val noop = actions()
    private fun actions(setMaxPlayers: (Int) -> Unit = {}) = CoopActions(
        {}, {}, {}, {}, {}, {}, setMaxPlayers, {}, {}, {}, {}, {}, {}, {},
        {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {},
    )
    private val current = androidx.compose.runtime.mutableStateOf<CoopUiState?>(null)
    private var contentSet = false
    private var onInviteFriends: (() -> Unit)? = null

    private fun room(started: Boolean = false) = CoopRoom("482913", "ทุ่งดาวกระจาย 🌻", 2, 4, "open", started, false, "1.6.15.3", "Vghh", "coop", "standard", true, false)
    private fun lobby(friendReady: Boolean, started: Boolean = false, youId: Int = 1) = CoopLobby(
        room(started),
        listOf(CoopPlayer(1, "Vghh", true, true, false, true), CoopPlayer(2, "พลอย", false, friendReady, false, true)),
        youId, youId == 1,
    )
    private fun active(role: String) = ActiveRoom(CoopTicket("482913", "t", if (role == "host") 1 else 2, CoopRelay("h", 1, "w"), room(), null), role, "ทุ่งดาวกระจาย 🌻", "slot")

    private fun shot(name: String, state: CoopUiState) {
        current.value = state
        if (!contentSet) {
            contentSet = true
            compose.setContent {
                val s = current.value ?: return@setContent
                KpziTheme(themeMode = ThemeMode.LIGHT) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        PlayTogetherScreen(s, "Stardew Valley 1.6.15.3 · SMAPI พร้อม", noop, onInviteFriends = onInviteFriends)
                        CoopLaunchOverlay(s, onCancel = {})
                    }
                }
            }
        }
        repeat(10) {
            compose.mainClock.advanceTimeByFrame()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
        compose.mainClock.advanceTimeBy(1500)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val view = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        File(out, "coop-1012-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun farmPickerDeleteDialog() {
        compose.mainClock.autoAdvance = false
        val farms = listOf(
            CoopFarm("Sunny_111", "Sunny", "Vghh", 2, 1, 14, 3, 2, "standard"),
            CoopFarm("Pond_222", "ริมน้ำ", "พลอย", 1, 0, 5, 1, 1, "riverland"),
        )
        val base = CoopUiState(panelOpen = true, playerName = "Vghh", farms = farms, selectedSlot = "Sunny_111")
        shot("farm-picker", base.copy(screen = CoopScreen.PICK_FARM))
        compose.onNodeWithTag("coop_delete_Pond_222").performClick()
        repeat(5) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText("ลบฟาร์ม \"ริมน้ำ\" ? ลบแล้วกู้คืนไม่ได้ และจะหายจากในเกมด้วย").assertExists()
        compose.onNodeWithText("ยกเลิก").assertExists()
        shot("farm-delete-dialog", base.copy(screen = CoopScreen.PICK_FARM))
    }

    @Test
    fun createRoomDoesNotRequireAnExistingFarm() {
        compose.mainClock.autoAdvance = false
        shot("new-farm-room", CoopUiState(panelOpen = true, screen = CoopScreen.PICK_FARM, farms = emptyList()))
        compose.onNodeWithTag("coop_new_farm").assertExists()
        compose.onNodeWithTag("coop_create_room").performScrollTo().assertIsEnabled()
    }

    @Test
    fun newFarmRoomCanChooseSixteenPlayers() {
        val form = androidx.compose.runtime.mutableStateOf(
            CoopUiState(panelOpen = true, screen = CoopScreen.PICK_FARM, farms = emptyList(), creatingFarm = true),
        )
        compose.setContent {
            KpziTheme(themeMode = ThemeMode.LIGHT) {
                PlayTogetherScreen(form.value, "Stardew Valley", actions(setMaxPlayers = { count ->
                    form.value = form.value.copy(maxPlayers = count)
                }))
            }
        }
        compose.onNodeWithTag("coop_capacity_16").performScrollTo().performClick()
        compose.onNodeWithText("ฟาร์มใหม่จะหาพื้นที่วางกระท่อม 15 หลังให้เพื่อน").assertExists()
        compose.onNodeWithTag("coop_create_room").performScrollTo().assertIsEnabled()
    }

    @Test
    fun runningPublicFarmOffersDirectJoin() {
        compose.mainClock.autoAdvance = false
        val online = room(started = true).copy(hostOnline = true)
        shot("public-farm-online", CoopUiState(panelOpen = true, publicRooms = listOf(online)))
        compose.onNodeWithText("กำลังเล่น").assertExists()
        compose.onNodeWithText("เข้าเล่น").assertIsEnabled()
    }

    @Test
    fun hostsCanChooseChatAndVoiceIndependently() {
        compose.mainClock.autoAdvance = false
        val form = CoopUiState(panelOpen = true, screen = CoopScreen.PICK_FARM, farms = emptyList())
        shot("comms-disabled-defaults", form)
        compose.onNodeWithTag("coop_allow_chat").performScrollTo().assertIsOff()
        compose.onNodeWithTag("coop_allow_voice").performScrollTo().assertIsOff()
        shot("comms-voice-only", form.copy(createVoiceEnabled = true))
        compose.onNodeWithTag("coop_allow_chat").performScrollTo().assertIsOff()
        compose.onNodeWithTag("coop_allow_voice").performScrollTo().assertIsOn()
    }

    @Test
    fun lobbyOnlyShowsControlsTheHostEnabled() {
        compose.mainClock.autoAdvance = false
        val state = CoopUiState(panelOpen = true, screen = CoopScreen.LOBBY, active = active("host"))
        val lobby = lobby(friendReady = true)
        shot("comms-plain-room", state.copy(lobby = lobby))
        compose.onNodeWithTag("coop_room_comms").assertDoesNotExist()
        shot("comms-chat-room", state.copy(lobby = lobby.copy(room = lobby.room.copy(chatEnabled = true))))
        compose.onNodeWithTag("coop_room_chat").performScrollTo().assertExists()
        compose.onNodeWithTag("coop_room_mic").assertDoesNotExist()
        shot("comms-voice-room", state.copy(lobby = lobby.copy(room = lobby.room.copy(voiceEnabled = true))))
        compose.onNodeWithTag("coop_room_chat").assertDoesNotExist()
        compose.onNodeWithTag("coop_room_mic").performScrollTo().assertExists()
        shot("comms-chat-and-voice", state.copy(lobby = lobby.copy(room = lobby.room.copy(chatEnabled = true, voiceEnabled = true))))
        compose.onNodeWithTag("coop_room_chat").performScrollTo().assertExists()
        compose.onNodeWithTag("coop_room_mic").performScrollTo().assertExists()
    }

    @Test
    fun hostCanOpenFriendPickerFromRoom() {
        var opened = false
        onInviteFriends = { opened = true }
        compose.mainClock.autoAdvance = false
        shot("host-invite-friends", CoopUiState(panelOpen = true, screen = CoopScreen.LOBBY, active = active("host"), lobby = lobby(friendReady = true)))
        compose.onNodeWithTag("coop_lobby_invite_friends").performScrollTo().assertIsEnabled().performClick()
        org.junit.Assert.assertTrue(opened)
    }

    @Test
    fun startGateAndOverlay() {
        compose.mainClock.autoAdvance = false
        val base = CoopUiState(panelOpen = true, playerName = "Vghh")
        shot("host-wait-ready", base.copy(screen = CoopScreen.LOBBY, active = active("host"), lobby = lobby(friendReady = false)))
        compose.onNodeWithTag("coop_start").assertIsNotEnabled()
        compose.onNodeWithTag("coop_start_hint").assertExists()
        shot("host-all-ready", base.copy(screen = CoopScreen.LOBBY, active = active("host"), lobby = lobby(friendReady = true)))
        compose.onNodeWithTag("coop_start").assertIsEnabled()
        shot("friend-launch", base.copy(screen = CoopScreen.CONNECTING, active = active("client"), lobby = lobby(true, true, 2), connectingStep = "กำลังเข้าฟาร์มของโฮสต์… เกมจะเข้าห้องให้เอง", launchProgress = 0.7f))
        compose.onNodeWithTag("coop_launch_overlay").assertExists()
        shot("friend-launch-background", base.copy(screen = CoopScreen.CONNECTING, active = active("client"), lobby = lobby(true, true, 2), connectingStep = "โฮสต์เริ่มเกมแล้ว! แตะการแจ้งเตือนหรือเปิดแอปเพื่อเข้าฟาร์ม", launchProgress = 0.7f, launchWaitingForeground = true))
    }
}
