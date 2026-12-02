package com.example.kpzi.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.kpzi.saves.GameSaveStore
import com.example.kpzi.saves.SaveManagerController
import com.example.kpzi.ui.i18n.AppLanguage
import com.example.kpzi.ui.i18n.LocalAppLanguage
import com.example.kpzi.ui.saves.SaveManagerScreen
import com.example.ui.theme.KpziTheme
import com.example.ui.theme.LocalKpziColors
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class SaveManagerScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val temp = TemporaryFolder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @After fun stopWork() { scope.cancel() }

    @Test fun thaiListUsesRealSaveDataAndDeleteRequiresConfirmation() {
        val saves = temp.newFolder("Saves")
        val slot = "Fern_9182"
        val farm = File(saves, slot).apply { mkdir() }
        File(farm, slot).writeText("<SaveGame><player/><whichFarm>7</whichFarm><farmhands/></SaveGame>")
        File(farm, "SaveGameInfo").writeText("""
            <Farmer><name>Fern</name><farmName>Moonflower</farmName><money>52430</money>
            <millisecondsPlayed>3600000</millisecondsPlayed><yearForSaveGame>2</yearForSaveGame>
            <seasonForSaveGame>0</seasonForSaveGame><dayOfMonthForSaveGame>14</dayOfMonthForSaveGame></Farmer>
        """.trimIndent())
        val controller = controller(saves)
        show(controller, AppLanguage.THAI, ThemeMode.LIGHT)
        awaitTag("save_card_Fern_9182")
        compose.onNodeWithText("52,430 G", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("save_empty").assertDoesNotExist()
        compose.onNodeWithText("ไฟล์สำรอง").assertDoesNotExist()
        compose.onNodeWithTag("saves_pick_folder").assertIsDisplayed()
        awaitTag("save_portrait_Fern_9182")
        screenshot("save-manager-th")
        compose.onNodeWithTag("save_fav_Fern_9182").performClick()
        val display = compose.activity.getSharedPreferences("kpzi_save_display", android.content.Context.MODE_PRIVATE)
        org.junit.Assert.assertTrue(display.getStringSet("favorites", null).orEmpty().contains(slot))
        compose.onNodeWithTag("save_card_Fern_9182").performClick()
        awaitTag("save_farm_detail_screen")
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        awaitTag("save_card_Fern_9182")
        compose.onNodeWithTag("save_more_Fern_9182").performClick()
        compose.onNodeWithText("ลบเซฟ").performClick()
        compose.onNodeWithTag("save_delete_confirmation").assertIsDisplayed()
        compose.onNodeWithText("ยกเลิก").performClick()
        assertEquals("Moonflower", controller.state.value.inventory?.saves?.single()?.farm)
    }

    @Test
    @Config(qualifiers = "w320dp-h700dp-xhdpi")
    fun narrowEnglishEmptyScreenHasBothActionsAndSixTabs() {
        val controller = controller(temp.newFolder("Saves"))
        var creations = 0
        show(controller, AppLanguage.ENGLISH, ThemeMode.DARK) { creations++ }
        awaitText("No Saved Farms Yet")
        compose.onNodeWithTag("nav_save_games").assertIsDisplayed()
        compose.onNodeWithTag("nav_settings").assertIsDisplayed()
        compose.onNodeWithTag("kpzi_bottom_bar").assertHeightIsEqualTo(64.dp)
        compose.onNodeWithText("Backups").assertDoesNotExist()
        compose.onNodeWithTag("empty_import_save_btn").assertIsDisplayed()
        compose.onNodeWithTag("empty_new_farm_btn").performClick()
        assertEquals(1, creations)
        compose.onNodeWithTag("save_import_preview").assertDoesNotExist()
        screenshot("save-manager-empty-en")
    }

    @Test fun duplicateImportIsASeparateScreenWithBackupRequired() {
        val saves = temp.newFolder("Saves")
        val slot = "Fern_9182"
        val folder = File(saves, slot).apply { mkdir() }
        val main = "<SaveGame><player><name>Fern</name><farmName>Moonflower</farmName></player>" +
            "<uniqueIDForThisGame>9182</uniqueIDForThisGame><locations><GameLocation/></locations></SaveGame>"
        val summary = "<Farmer><name>Fern</name><farmName>Moonflower</farmName><gameVersion>1.6.15</gameVersion></Farmer>"
        File(folder, slot).writeText(main)
        File(folder, "SaveGameInfo").writeText(summary)
        val archive = temp.newFile("import.zip")
        java.util.zip.ZipOutputStream(archive.outputStream()).use { zip ->
            for ((name, data) in mapOf(slot to main, "SaveGameInfo" to summary)) {
                zip.putNextEntry(java.util.zip.ZipEntry("$slot/$name"))
                zip.write(data.toByteArray())
                zip.closeEntry()
            }
        }
        val controller = controller(saves)
        show(controller, AppLanguage.ENGLISH, ThemeMode.LIGHT)
        awaitTag("save_card_Fern_9182")
        compose.runOnIdle { controller.chooseBackup(archive) }
        awaitText("Save slot already exists")
        compose.onNodeWithTag("save_import_preview").assertIsDisplayed()
        compose.onNodeWithText("Save Games").assertDoesNotExist()
        compose.onNodeWithText("Back up & replace").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        awaitTag("save_card_Fern_9182")
        assertEquals(summary, File(folder, "SaveGameInfo").readText())
    }

    @Test fun activeCoopRoomProtectsItsSaveInTheNewManager() {
        val saves = temp.newFolder("Saves")
        val slot = "Fern_9182"
        val folder = File(saves, slot).apply { mkdir() }
        File(folder, slot).writeText("<SaveGame><player/><whichFarm>7</whichFarm></SaveGame>")
        File(folder, "SaveGameInfo").writeText("<Farmer><name>Fern</name><farmName>Moonflower</farmName></Farmer>")
        val controller = controller(saves) { it == slot }
        show(controller, AppLanguage.ENGLISH, ThemeMode.LIGHT)
        awaitTag("save_card_Fern_9182")
        compose.runOnIdle {
            controller.deleteSave(checkNotNull(controller.state.value.inventory).saves.single())
        }
        awaitText("Close this farm’s co-op room before deleting or replacing its save.")
        org.junit.Assert.assertTrue(folder.isDirectory)
        org.junit.Assert.assertFalse(File(temp.root, "Backups").exists())
    }

    @Test fun backupCanBeRestoredThroughImportWithoutAStandaloneBackupRow() {
        val saves = temp.newFolder("Saves")
        val slot = "Fern_9182"
        val folder = File(saves, slot).apply { mkdir() }
        File(folder, slot).writeText(
            "<SaveGame><player><name>Fern</name><farmName>Moonflower</farmName></player>" +
                "<uniqueIDForThisGame>9182</uniqueIDForThisGame><locations><GameLocation/></locations></SaveGame>",
        )
        File(folder, "SaveGameInfo").writeText("<Farmer><name>Fern</name><farmName>Moonflower</farmName></Farmer>")
        val store = GameSaveStore(saves, File(temp.root, "Backups"), File(temp.root, "game.lock"))
        val backup = store.backup(slot)
        val controller = controller(saves)
        show(controller, AppLanguage.ENGLISH, ThemeMode.LIGHT)
        awaitTag("save_card_Fern_9182")
        assertEquals(listOf(backup), controller.state.value.archives)
        compose.onNodeWithText("Backups").assertDoesNotExist()
        compose.onNodeWithTag("saves_import_btn").performClick()
        compose.onNodeWithTag("import_pick_archive").performClick()
        compose.onNodeWithText("Restore save").assertIsDisplayed()
        compose.onNodeWithText("Restore", substring = false).performClick()
        awaitTag("save_import_preview")
        compose.onNodeWithText("Back up & replace").assertIsDisplayed()
    }

    private fun controller(saves: File, protectedSlot: (String) -> Boolean = { false }): SaveManagerController = SaveManagerController(
        compose.activity.applicationContext, scope, GameSaveStore(saves, File(temp.root, "Backups"), File(temp.root, "game.lock")),
        isHostingSave = protectedSlot,
    )

    private fun show(controller: SaveManagerController, language: AppLanguage, theme: ThemeMode, create: () -> Unit = {}) {
        compose.setContent {
            CompositionLocalProvider(LocalAppLanguage provides language) {
                KpziTheme(themeMode = theme, onThemeModeChange = {}) {
                    Column(Modifier.fillMaxSize()) {
                        androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                            SaveManagerScreen(controller, "1.6.15.3", false, create, allowMotion = false)
                        }
                        val colors = LocalKpziColors.current
                        IosBottomTabBar(mainTabs, null, false, KpziRoutes.SAVE_GAMES, colors.border, colors.mutedText) {}
                    }
                }
            }
        }
    }

    private fun awaitTag(tag: String) {
        val matcher = androidx.compose.ui.test.hasTestTag(tag)
        compose.waitUntil(8000) { compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed()
    }

    private fun awaitText(text: String) {
        compose.waitUntil(8000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    private fun screenshot(name: String) {
        val directory = System.getenv("KPZI_SAVE_SHOTS")?.let(::File) ?: return
        compose.waitUntil(8000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("save_header_art")).fetchSemanticsNodes().isNotEmpty() }
        compose.runOnIdle {
            val decor = compose.activity.window.decorView
            val image = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
            decor.draw(Canvas(image))
            File(directory, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
