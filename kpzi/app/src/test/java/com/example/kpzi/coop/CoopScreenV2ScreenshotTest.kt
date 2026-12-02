package com.example.kpzi.coop

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.test.core.app.ApplicationProvider
import com.example.kpzi.ui.IosBottomTabBar
import com.example.kpzi.ui.KpziRoutes
import com.example.kpzi.ui.coop.CoopActions
import com.example.kpzi.ui.coop.PlayTogetherScreen
import com.example.kpzi.ui.mainTabs
import com.example.ui.theme.KpziTheme
import com.example.ui.theme.LocalKpziColors
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the full-screen "เล่นด้วยกัน" pages (v2) with the real 6-tab bottom bar. The room browser, the
 * search/filter results and the lobby use LIVE data from the production relay: rooms are created for the
 * shot and closed afterwards.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class CoopScreenV2ScreenshotTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val out = File(System.getenv("COOP_SHOT_DIR") ?: "/workspace/myapp/screenshots").apply { mkdirs() }
    private val noop = CoopActions(
        {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {},
        {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {},
    )

    private fun <T> io(block: suspend () -> T): T = runBlocking(kotlinx.coroutines.Dispatchers.IO) { block() }

    private val current = androidx.compose.runtime.mutableStateOf<Pair<CoopUiState, Boolean>?>(null)
    private var contentSet = false

    private fun shot(name: String, state: CoopUiState, dark: Boolean = false) {
        current.value = state to dark
        if (!contentSet) { contentSet = true; compose.setContent { Frame() } }
        repeat(10) {
            compose.mainClock.advanceTimeByFrame()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
        compose.mainClock.advanceTimeBy(1500)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val view = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        println("shot $name ${view.width}x${view.height}")
        File(out, "coop-v3-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @androidx.compose.runtime.Composable
    private fun Frame() {
        val (state, dark) = current.value ?: return
        KpziTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
            val ext = LocalKpziColors.current
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    PlayTogetherScreen(state, "Stardew Valley 1.6.15.3 · SMAPI พร้อม", noop)
                }
                IosBottomTabBar(
                    tabs = mainTabs, currentHierarchy = null, 
                    coopInRoom = state.active != null, selectedRoute = KpziRoutes.PLAY_TOGETHER,
                    borderColor = ext.border, mutedColor = ext.mutedText, onSelectTab = {},
                )
            }
        }
    }

    @Test
    fun renderPages() {
        compose.mainClock.autoAdvance = false
        val api = CoopApi()
        val v = "1.6.15.3"
        // a room this phone hosted earlier and closed (kept in "ห้องล่าสุดของคุณ")
        val oldHost = io { api.createRoom("ริมน้ำ", "Vghh", v, 4, null, "forest", false, pin = "123456") }
        io { api.leave(oldHost.code, oldHost.token) }
        // live public rooms (the relay allows 3 open rooms per IP): open with a friend, full, open
        val host = io { api.createRoom("ทุ่งดาวกระจาย 🌻", "Vghh", v, 4, "coop", "standard", true) }
        val friend = io { api.joinRoom(host.code, "พลอย", v) }
        io { api.ready(host.code, friend.token, true) }
        val fullHost = io { api.createRoom("บ้านไก่ชิลๆ 🐔", "Mali", v, 2, "chill", "riverland", true) }
        io { api.joinRoom(fullHost.code, "Ton", v) }
        val thirdHost = io { api.createRoom("ฟาร์มริมหาด 🏖️✨", "Bee", v, 4, "decor", "beach", true) }
        try {
            val publicRooms = io { api.publicRooms() }.filter { it.code in setOf(host.code, fullHost.code, thirdHost.code) }
            assertEquals(3, publicRooms.size)
            assertEquals("ทุ่งดาวกระจาย 🌻", publicRooms.first { it.code == host.code }.roomName)
            assertEquals("full", publicRooms.first { it.code == fullHost.code }.state)
            val recent = listOf(CoopRecent(oldHost.code, "host", oldHost.token, "ริมน้ำ", 1))
            val live = io { api.rooms(recent.map { it.code }) }.associateBy { it.code }
            assertEquals("closed", live[oldHost.code]!!.state)

            val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
            io { CoopLauncher.installMod(ctx) }
            val diag = io { CoopDiagnostics.read(ctx) }
            assertEquals("1.2.4", diag.modVersion)
            val logId = io { api.uploadLog(CoopDiagnostics.buildUpload(ctx, diag), "1.0.7-screenshot-test", diag.modVersion ?: "", "robolectric") }
            assertTrue(logId.isNotBlank())
            println("uploaded log id $logId")

            val base = CoopUiState(panelOpen = true, playerName = "Vghh", recent = recent, recentLive = live, publicRooms = publicRooms, diag = diag)
            shot("1-browser", base)
            shot("1-browser-dark", base, dark = true)

            val searched = io { api.publicRooms(query = "ไก่") }.filter { it.code == fullHost.code }
            assertEquals(1, searched.size)
            shot("1b-search", base.copy(searchOpen = true, query = "ไก่", publicRooms = searched))
            val filtered = io { api.publicRooms(tag = "decor") }.filter { it.code == thirdHost.code }
            assertEquals(1, filtered.size)
            shot("1c-filter", base.copy(filterOpen = true, tagFilter = "decor", publicRooms = filtered))

            val farms = listOf( // preview farms (the box has no game saves); the app reads Saves/*/SaveGameInfo
                CoopFarm("ทุ่งดาว_412345678", "ทุ่งดาว", "Vghh", 2, 1, 14, 3, 0, "standard"),
                CoopFarm("ริมน้ำ_398765432", "ริมน้ำ", "Vghh", 1, 3, 2, 1, 0, "riverland"),
            )
            shot("2-create", base.copy(screen = CoopScreen.PICK_FARM, farms = farms, selectedSlot = farms[0].slot, maxPlayers = 4, roomNameInput = "ทุ่งดาวกระจาย 🌻", tagInput = "coop"))
            shot("2b-create-private", base.copy(screen = CoopScreen.PICK_FARM, farms = farms, selectedSlot = farms[0].slot, maxPlayers = 4, roomNameInput = "บ้านลับ 🔒", isPublic = false, createPin = "483920"))

            val lobby = io { api.lobby(host.code, host.token) }
            assertTrue(lobby.players.any { it.name == "พลอย" && it.ready })
            val active = ActiveRoom(host, "host", "ทุ่งดาวกระจาย 🌻", farms[0].slot)
            shot("3-lobby-host", base.copy(screen = CoopScreen.LOBBY, active = active, lobby = lobby))
            shot("3b-lobby-private", base.copy(screen = CoopScreen.LOBBY, active = ActiveRoom(host.copy(pin = "483920"), "host", "ทุ่งดาวกระจาย 🌻", farms[0].slot), lobby = lobby))
            val friendLobby = io { api.lobby(host.code, friend.token) }
            shot("3-lobby-friend", base.copy(screen = CoopScreen.LOBBY, active = ActiveRoom(friend, "client", "ทุ่งดาวกระจาย 🌻", null), lobby = friendLobby))
            shot("4-enter-code", base.copy(screen = CoopScreen.ENTER_CODE, codeInput = host.code.take(4)))
            shot("4b-enter-code-pin", base.copy(screen = CoopScreen.ENTER_CODE, codeInput = host.code, pinNeeded = true, pinInput = "12", error = "PIN ไม่ถูกต้อง"))
            shot("5-connecting", base.copy(screen = CoopScreen.CONNECTING, active = ActiveRoom(friend, "client", "ทุ่งดาวกระจาย 🌻", null), lobby = friendLobby, connectingStep = "กำลังเข้าฟาร์มของโฮสต์… เกมจะเข้าห้องให้เอง"))
            shot("6-diagnostics", base.copy(diagOpen = true, recent = emptyList(), publicRooms = emptyList(), publicError = null, logResult = "ส่งแล้ว รหัส log: $logId"))
        } finally {
            runCatching { io { api.leave(host.code, host.token) } }
            runCatching { io { api.leave(fullHost.code, fullHost.token) } }
            runCatching { io { api.leave(thirdHost.code, thirdHost.token) } }
        }
    }
}
