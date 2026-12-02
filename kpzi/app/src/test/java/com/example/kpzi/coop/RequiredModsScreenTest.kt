package com.example.kpzi.coop

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.kpzi.ui.coop.RequiredModsScreen
import com.example.kpzi.ui.coop.RoomModActions
import com.example.kpzi.ui.i18n.AppLanguage
import com.example.kpzi.ui.i18n.LocalAppLanguage
import com.example.ui.theme.KpziTheme
import com.example.ui.theme.ThemeMode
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
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class RequiredModsScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val mod = RoomMod("Test.Farm", "Farm Help", "2.1.0", "Author", emptyList())
    private val rules = RoomModRules(exactVersions = true, onlyAllowed = false, smapiVersion = "4.3.2.5", mods = listOf(mod))
    private val room = CoopRoom("527628", "Cozy Farm", 2, 4, "open", false, true, "1.6.15.3", "Host", modRules = rules)
    private val check = RoomModCheck(listOf(RoomModRow(mod, RoomModStatus.MISSING)), emptyList(), "1.6.15.3",
        "1.6.15.3", "4.3.2.5", "4.3.2.5", emptyList())
    private fun actions(join: () -> Unit = {}) = RoomModActions({}, {}, {}, {}, {}, { _, _ -> }, {}, join, {}, {},
        { RoomModSource("https://github.com/Author/Mod/releases", null, false) })

    @Test fun missingModsLockTheJoinButtonInThai() {
        val localMods = listOf(
            RoomMod("Pathoschild.ContentPatcher", "Content Patcher", "2.9.1", "Pathoschild", emptyList()),
            RoomMod("FlashShifter.StardewValleyExpandedCP", "Stardew Valley Expanded", "1.15.6", "FlashShifter", emptyList()),
            RoomMod("Esca.FarmTypeManager", "Farm Type Manager", "1.24.0", "Esca", emptyList()),
            RoomMod("spacechase0.GenericModConfigMenu", "Generic Mod Config Menu", "1.16.0", "spacechase0", emptyList()),
        )
        val view = check.copy(rows = listOf(
            RoomModRow(localMods[0], RoomModStatus.READY, "2.9.1"),
            RoomModRow(localMods[1], RoomModStatus.MISSING),
            RoomModRow(localMods[2], RoomModStatus.WRONG_VERSION, "1.23.0"),
            RoomModRow(localMods[3], RoomModStatus.READY, "1.16.0"),
        ))
        val draft = room.copy(roomName = "ฟาร์มสหาย", hostName = "Nima", players = 6, maxPlayers = 16, modRules = rules.copy(mods = localMods))
        compose.setContent {
            KpziTheme(ThemeMode.DARK) { RequiredModsScreen(RoomModReview(draft, view), false, null, {}, actions()) }
        }
        compose.onNodeWithText("ห้องนี้ต้องใช้มอดต่อไปนี้").assertIsDisplayed()
        compose.onNodeWithText("พร้อม 2/4 มอด").assertIsDisplayed()
        compose.onNodeWithText("50%").assertIsDisplayed()
        compose.onNodeWithTag("required_mods_join").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithTag("required_mods_zip").assertIsDisplayed()
        screenshot("required-mods-th")
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun narrowLightScreenKeepsControlsVisibleAndConfirmsImport() {
        compose.setContent {
            KpziTheme(ThemeMode.LIGHT) { RequiredModsScreen(RoomModReview(room, check), false, null, {}, actions()) }
        }
        compose.onNodeWithTag("required_mods_join").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithTag("required_mods_zip").assertIsDisplayed().performClick()
        compose.onNodeWithText("เลือกไฟล์").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w720dp-h320dp-land-mdpi")
    fun englishLandscapeKeepsJoinAndImportVisible() {
        var joined = false
        val review = mutableStateOf(RoomModReview(room, check))
        compose.setContent {
            KpziTheme(ThemeMode.DARK) {
                CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                    RequiredModsScreen(review.value, false, null, {}, actions { joined = true })
                }
            }
        }
        compose.onNodeWithText("Import ZIP").assertIsDisplayed()
        compose.onNodeWithTag("required_mods_join").assertIsDisplayed().assertIsNotEnabled()
        compose.runOnIdle { review.value = RoomModReview(room, check.copy(rows = listOf(RoomModRow(mod, RoomModStatus.READY)))) }
        compose.onNodeWithTag("required_mods_join").performClick()
        compose.runOnIdle { assertTrue(joined) }
        screenshot("required-mods-en-landscape")
    }

    private fun screenshot(name: String) {
        val folder = System.getenv("KPZI_SAVE_SHOTS")?.let(::File) ?: return
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File(folder, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }

}
