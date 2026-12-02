package com.example.kpzi.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.example.kpzi.data.local.PlaySessionEntity
import com.example.kpzi.data.local.SettingsPreferences
import com.example.kpzi.domain.model.CompatibilityLevel
import com.example.kpzi.domain.model.GameDetectionResult
import com.example.kpzi.domain.model.InstalledMod
import com.example.kpzi.domain.model.ModDependency
import com.example.kpzi.domain.model.ModManifest
import com.example.kpzi.domain.model.SmapiStatus
import com.example.kpzi.ui.i18n.AppLanguage
import com.example.kpzi.ui.i18n.LocalAppLanguage
import com.example.kpzi.ui.screens.HomeScreen
import com.example.kpzi.ui.screens.MyModsScreen
import com.example.ui.theme.KpziTheme
import com.example.ui.theme.LocalKpziColors
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
class DashboardScreensTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w320dp-h740dp-xhdpi")
    @Test fun homeShowsRealStateAndOffersLaunchAndNavigationOnANarrowPhone() {
        val taps = mutableListOf<String>()
        var language by mutableStateOf(AppLanguage.THAI)
        compose.setContent {
            CompositionLocalProvider(LocalAppLanguage provides language) {
                Frame(KpziRoutes.HOME, ThemeMode.LIGHT) {
                    HomeScreen(
                        detection = GameDetectionResult(true, "com.chucklefish.stardewvalley", "1.6.15.3", 119,
                            listOf("arm64-v8a"), true, "Android 15", 35, 10_000_000L, 100_000_000L, null,
                            emptyList(), "embedded", true, null),
                        smapiStatus = SmapiStatus(true, null, "4.3.2", "พร้อมเปิดเกม", true, hasEmbeddedHost = true),
                        installedMods = emptyList(),
                        userProfile = null,
                        totalPlaytimeSeconds = 49_320L,
                        activePlaytimeStartMs = null,
                        totalLaunchCount = 14,
                        lastSessionSeconds = 2_500,
                        longestSessionSeconds = 7_000,
                        lastPlayedEpochMs = 1_797_027_000_000L,
                        recentSessions = listOf(PlaySessionEntity(1, 1_797_024_500_000L, 1_797_027_000_000L, 2_500, 3, "SMAPI")),
                        onLaunchGame = { taps += "launch" },
                        onOpenSmapiManager = { taps += "smapi" },
                        onRefreshStats = {},
                        onToggleLanguage = { language = if (language == AppLanguage.THAI) AppLanguage.ENGLISH else AppLanguage.THAI },
                        onOpenAccount = { taps += "account" },
                        onResetPlayStats = { taps += "reset" },
                        onOpenMods = { taps += "mods" },
                        onOpenCoop = { taps += "coop" },
                    )
                }
            }
        }
        compose.onNodeWithText("พร้อมเล่น").assertIsDisplayed()
        compose.onNodeWithText("สวัสดีชาวฟาร์ม").assertIsDisplayed()
        compose.onNodeWithTag("launch_game_button").assertTextContains("เล่นผ่าน KPZI")
        compose.onNodeWithTag("nav_${KpziRoutes.DOWNLOADS}").assertDoesNotExist()
        compose.onNodeWithTag("home_language_toggle_button").performClick()
        compose.onNodeWithText("Ready").assertIsDisplayed()
        compose.onNodeWithTag("launch_game_button").assertTextContains("Play via KPZI")
        compose.onNodeWithTag("nav_${KpziRoutes.MY_MODS}").assertTextContains("My Mods").assertIsDisplayed()
        compose.onNodeWithTag("home_language_toggle_button").performClick()
        screenshot("reference-home-light")
        val home = compose.onNodeWithTag("home_content")
        for (tag in listOf("launch_game_button", "home_manage_smapi_button", "home_account_button", "home_open_mods", "home_open_coop")) {
            if (tag != "home_account_button") home.performScrollToNode(hasTestTag(tag))
            compose.onNodeWithTag(tag).performClick()
        }
        home.performScrollToNode(hasTestTag("home_play_session_mode_1"))
        compose.onNodeWithTag("home_play_session_mode_1").assertTextContains("KPZI")
        home.performScrollToNode(hasTestTag("home_reset_play_stats_button"))
        compose.onNodeWithTag("home_reset_play_stats_button").performClick()
        compose.onNodeWithText("รีเซ็ต", substring = false).performClick()
        assertEquals(listOf("launch", "smapi", "account", "mods", "coop", "reset"), taps)
    }

    @Test fun languageSelectionIsReadFromExistingSettings() = runBlocking {
        val context = compose.activity.applicationContext
        val preferences = SettingsPreferences(context)
        val original = preferences.settingsFlow.first()
        try {
            preferences.setAppLanguage(AppLanguage.ENGLISH)
            assertEquals(
                original.copy(appLanguage = AppLanguage.ENGLISH),
                SettingsPreferences(context).settingsFlow.first(),
            )
            preferences.setAppLanguage(AppLanguage.THAI)
            assertEquals(
                AppLanguage.THAI,
                SettingsPreferences(context).settingsFlow.first().appLanguage,
            )
        } finally {
            preferences.setAppLanguage(original.appLanguage)
        }
    }

    @Test fun modsCanBeSearchedByAuthorAndToggledFromTheSearchResults() {
        val imports = mutableListOf<String>()
        var mods by mutableStateOf(listOf(
            mod("Pathoschild.ContentPatcher", "Content Patcher", "Pathoschild"),
            mod("CJBok.CheatsMenu", "CJB Cheats Menu", "CJBok"),
            mod("spacechase0.SpaceCore", "SpaceCore", "spacechase0"),
            mod("FlashShifter.Expanded", "Stardew Valley Expanded", "FlashShifter", enabled = false),
        ))
        compose.setContent {
            Frame(KpziRoutes.MY_MODS, ThemeMode.DARK) {
                MyModsScreen(
                    mods = mods,
                    onToggleMod = { id -> mods = mods.map { if (it.uniqueId == id) it.copy(isEnabled = !it.isEnabled) else it } },
                    onUninstallMod = {},
                    onImportZip = { imports += "zip" },
                    onImportFolder = { imports += "folder" },
                )
            }
        }
        compose.onNodeWithTag("stat_enabled_card").assertIsDisplayed()
        compose.onNodeWithTag("mymods_view_switch_track")
            .assertWidthIsEqualTo(56.dp)
            .assertHeightIsEqualTo(26.dp)
        val listView = compose.onNodeWithTag("mymods_view_list").assertIsSelected()
        val gridView = compose.onNodeWithTag("mymods_view_grid").assertHeightIsEqualTo(48.dp)
        gridView.performTouchInput { click(Offset(center.x, center.y * 0.2f)) }
        gridView.assertIsSelected()
        listView.performTouchInput { click(Offset(center.x, center.y * 1.8f)) }
        listView.assertIsSelected()
        screenshot("reference-mymods-dark")
        compose.onNodeWithTag("mymods_import_zip").performClick()
        compose.onNodeWithTag("mymods_import_folder").performClick()
        assertEquals(listOf("zip", "folder"), imports)
        compose.onNodeWithTag("mymods_search_toggle").performClick()
        compose.onNodeWithTag("mymods_search_input").performTextInput("Pathoschild")
        val grid = compose.onNodeWithTag("mymods_content")
        grid.performScrollToNode(hasTestTag("filter_pill_enabled"))
        compose.onNodeWithTag("filter_pill_enabled").performClick()
        val toggle = "toggle_mod_Pathoschild.ContentPatcher"
        grid.performScrollToNode(hasTestTag(toggle))
        compose.onNodeWithTag("mod_card_CJBok.CheatsMenu").assertDoesNotExist()
        compose.onNodeWithTag(toggle).performClick()
        assertEquals(false, mods.first().isEnabled)
        grid.performScrollToNode(hasTestTag("filter_pill_disabled"))
        compose.onNodeWithTag("filter_pill_disabled").performClick()
        val card = "mod_card_Pathoschild.ContentPatcher"
        grid.performScrollToNode(hasTestTag(card))
        compose.onNodeWithTag(card).performClick()
        compose.onNodeWithText("ผู้พัฒนา: Pathoschild").assertIsDisplayed()
    }

    @Test fun bulkRemovalKeepsSelectionsAcrossSearchAndWaitsForConfirmation() {
        val alpha = mod("Test.Alpha", "Alpha", "First")
        val beta = mod("Test.Beta", "Beta", "Second", enabled = false)
        val gamma = mod("Test.Gamma", "Gamma", "Third").let {
            it.copy(manifest = it.manifest.copy(dependencies = listOf(ModDependency(alpha.uniqueId))))
        }
        var mods by mutableStateOf(listOf(alpha, beta, gamma))
        val deleted = mutableListOf<String>()
        compose.setContent {
            Frame(KpziRoutes.MY_MODS, ThemeMode.DARK) {
                MyModsScreen(
                    mods = mods, onToggleMod = {}, onUninstallMod = {}, onImportZip = {}, onImportFolder = {},
                    onUninstallMods = { selected ->
                        deleted += selected.map { it.uniqueId }
                        mods = mods - selected.toSet()
                    },
                )
            }
        }
        val grid = compose.onNodeWithTag("mymods_content")
        val trash = "delete_mod_Test.Alpha"
        grid.performScrollToNode(hasTestTag(trash))
        compose.onNodeWithTag(trash).performClick()
        compose.onNodeWithTag("mymods_single_to_multiple").assertIsDisplayed().performClick()
        compose.onNodeWithTag("mymods_remove_item_Test.Alpha").assertIsOn()
        compose.onNodeWithTag("mymods_remove_search").performTextInput("Beta")
        compose.onNodeWithTag("mymods_remove_item_Test.Beta").performClick()
        compose.onNodeWithText("เลือกแล้ว 2 มอด").assertIsDisplayed()
        compose.onNodeWithTag("mymods_remove_review").performClick()
        compose.onNodeWithText("ยืนยันลบ 2 มอด").assertIsDisplayed()
        compose.onNodeWithText("• Gamma").assertIsDisplayed()
        compose.onNodeWithText("กลับไปเลือก").performClick()
        compose.runOnIdle { assertEquals(emptyList<String>(), deleted) }
        compose.onNodeWithText("เลือกแล้ว 2 มอด").assertIsDisplayed()
        compose.onNodeWithTag("mymods_remove_review").performClick()
        compose.onNodeWithTag("mymods_remove_confirm").performClick()
        compose.runOnIdle {
            assertEquals(listOf(alpha.uniqueId, beta.uniqueId), deleted)
            assertEquals(listOf(gamma), mods)
        }
    }

    @Composable
    private fun Frame(route: String, mode: ThemeMode, content: @Composable () -> Unit) {
        KpziTheme(themeMode = mode) {
            val ext = LocalKpziColors.current
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Box(Modifier.weight(1f).fillMaxWidth()) { content() }
                IosBottomTabBar(tabs = mainTabs, currentHierarchy = null, coopInRoom = false,
                    selectedRoute = route, borderColor = ext.border, mutedColor = ext.mutedText, onSelectTab = {})
            }
        }
    }

    private fun screenshot(name: String) {
        val folder = System.getenv("KPZI_DASHBOARD_SHOTS")?.let(::File) ?: return
        folder.mkdirs()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(image))
            File(folder, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            image.recycle()
        }
    }

    private fun mod(id: String, name: String, author: String, enabled: Boolean = true) = InstalledMod(
        id, name, "/Mods/$name",
        ModManifest(id, name, author, "2.3.1", "", null, null, null, emptyList(), emptyList()),
        enabled, CompatibilityLevel.LIKELY_COMPATIBLE, sizeBytes = 785_000L,
    )
}
