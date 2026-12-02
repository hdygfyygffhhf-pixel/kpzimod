package com.example.kpzi.coop

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.kpzi.ui.IosBottomTabBar
import com.example.kpzi.ui.KpziRoutes
import com.example.kpzi.ui.mainTabs
import com.example.kpzi.ui.coop.CoopActions
import com.example.kpzi.ui.coop.PlayTogetherScreen
import com.example.kpzi.ui.coop.roomCover
import com.example.kpzi.ui.coop.visibleLobbyRooms
import com.example.ui.theme.KpziTheme
import com.example.ui.theme.LocalKpziColors
import com.example.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class MultiplayerBrowserTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val open = room("782461", "ฟาร์มริมแม่น้ำ", "พลอย")
    private val full = room("601549", "ฟาร์มหน้าหนาว", "ต้น", full = true)
    private val barn = room("327505", "โรงนาแสงเย็น", "เมย์")
    private val privateRoom = room("237891", "ฟาร์มเพื่อน", "กัน", public = false)

    @Test fun browserSearchesForTheHostAndBlocksFullRooms() {
        var state by mutableStateOf(CoopUiState(publicRooms = listOf(open, full, barn)))
        val actions = callbacks(
            onSearch = { state = state.copy(searchOpen = !state.searchOpen) },
            onQuery = { state = state.copy(query = it) },
        )
        compose.setContent {
            Frame(state, actions, ThemeMode.DARK)
        }
        assertHeightAtMost("coop_farm_banner", 90.dp)
        assertHeightAtMost("coop_room_${open.code}", 73.dp)
        compose.onNodeWithTag("coop_join_${full.code}").assertIsNotEnabled()
        compose.onNodeWithText("ในรายการ 8 คน").assertIsDisplayed()
        screenshot("lobby-dark")
        compose.onNodeWithTag("coop_search").performClick()
        compose.onNodeWithTag("coop_search_field").performTextInput("พลอย")
        compose.onNodeWithTag("coop_room_${open.code}").assertIsDisplayed()
        compose.onNodeWithTag("coop_room_${full.code}").assertDoesNotExist()
        compose.onNodeWithText("ในรายการ 8 คน").assertExists()
    }

    @Config(qualifiers = "w320dp-h740dp-xhdpi")
    @Test fun narrowEmptyPageShowsCreateActionAndKeepsTheHeaderUsable() {
        var target: CoopScreen? = null
        val actions = callbacks(onGo = { target = it })
        compose.setContent {
            Frame(CoopUiState(publicRooms = emptyList()), actions, ThemeMode.LIGHT)
        }
        compose.onNodeWithTag("coop_create").assertIsDisplayed()
        assertHeightAtMost("coop_farm_banner", 90.dp)
        compose.onNodeWithText("เชื่อมต่อเล่น Stardew Valley กับเพื่อน").assertIsDisplayed()
        compose.onNodeWithText("ยังไม่มีห้องที่เปิดอยู่ตอนนี้").assertIsDisplayed()
        screenshot("lobby-light-320")
        compose.onNodeWithText("สร้างห้องใหม่").performClick()
        assertEquals(CoopScreen.PICK_FARM, target)
    }

    @Test fun authorizedPrivateRoomsAreIncludedWithoutDuplicatesAndCoversStayStable() {
        val recent = CoopRecent(privateRoom.code, "client", "token", privateRoom.roomName!!, 1L)
        val rooms = CoopUiState(
            recent = listOf(recent), recentLive = mapOf(privateRoom.code to privateRoom),
            publicRooms = listOf(open, open, full, privateRoom),
        )
        assertEquals(listOf(open, full), visibleLobbyRooms(rooms))
        assertEquals(listOf(open, full, privateRoom), visibleLobbyRooms(rooms.copy(privateRoomCodes = setOf(privateRoom.code))))
        assertTrue((100000..100999).map { roomCover(it.toString()) }.toSet().size >= 30)
        assertEquals(roomCover(open.code), roomCover(open.copy(players = 3).code))
    }

    @Config(qualifiers = "w800dp-h960dp-mdpi")
    @Test fun tabletRoomCardsKeepTheirActionAndCanSaveFavorites() {
        val actions = callbacks()
        compose.setContent {
            Frame(CoopUiState(publicRooms = listOf(open, full, barn)), actions, ThemeMode.LIGHT)
        }
        val favorite = compose.onNodeWithTag("coop_favorite_${open.code}")
        favorite.assertIsDisplayed().performClick()
        compose.onNodeWithTag("coop_join_${open.code}").assertIsDisplayed()
        compose.onNodeWithTag("coop_join_${full.code}").assertIsNotEnabled()
        screenshot("lobby-light-tablet")
    }

    @Composable
    private fun Frame(state: CoopUiState, actions: CoopActions, theme: ThemeMode) {
        KpziTheme(themeMode = theme) {
            val colors = LocalKpziColors.current
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    PlayTogetherScreen(state, "", actions, installedGameVersion = "1.6.15.3")
                }
                IosBottomTabBar(
                    tabs = mainTabs, currentHierarchy = null,
                    coopInRoom = state.active != null, selectedRoute = KpziRoutes.PLAY_TOGETHER,
                    borderColor = colors.border, mutedColor = colors.mutedText, onSelectTab = {},
                )
            }
        }
    }

    private fun assertHeightAtMost(tag: String, maximum: Dp) {
        val view = compose.onNodeWithTag(tag).assertIsDisplayed().fetchSemanticsNode()
        val height = with(compose.density) { view.boundsInRoot.height.toDp() }
        assertTrue("$tag height $height exceeds $maximum", height <= maximum)
    }

    private fun screenshot(name: String) {
        val folder = System.getenv("KPZI_LOBBY_SHOTS")?.let(::File) ?: return
        folder.mkdirs()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File(folder, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }

    private fun room(code: String, name: String, host: String, full: Boolean = false, public: Boolean = true) = CoopRoom(
        code, name, if (full) 4 else 2, 4, if (full) "full" else "open", true, true, "1.6.15.3", host, isPublic = public,
    )

    private fun callbacks(
        onGo: (CoopScreen) -> Unit = {},
        onSearch: () -> Unit = {},
        onQuery: (String) -> Unit = {},
    ) = CoopActions(
        back = {}, go = onGo, openRecent = {}, forgetRecent = {}, setPlayerName = {}, selectFarm = {},
        setMaxPlayers = {}, createRoom = {}, setCode = {}, setReady = {}, startGame = {}, leave = {},
        clearError = {}, openGame = {}, toggleSearch = onSearch, toggleFilter = {}, setQuery = onQuery, setTagFilter = {},
        setSpaceOnly = {}, clearFilters = {}, joinPublic = {}, setRoomName = {}, setTagInput = {}, setPublic = {},
        toggleDiagnostics = {}, refreshDiagnostics = {}, sendLog = {}, setPin = {}, submitJoin = {}, setCreatePin = {}, regeneratePin = {},
    )
}
