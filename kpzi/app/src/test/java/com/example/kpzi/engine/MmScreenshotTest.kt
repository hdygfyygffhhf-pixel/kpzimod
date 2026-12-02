package com.example.kpzi.engine

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.kpzi.data.local.InstalledModRepository
import com.example.kpzi.data.local.KpziDatabase
import com.example.kpzi.domain.model.InstalledMod
import com.example.kpzi.engine.installer.ModInstallationEngine
import com.example.kpzi.engine.installer.ZipBatchImporter
import com.example.kpzi.engine.installer.ZipBatchState
import com.example.kpzi.engine.loader.AssetManager
import com.example.kpzi.engine.loader.CompatibilityEngine
import com.example.kpzi.engine.loader.LogManager
import com.example.kpzi.ui.IosBottomTabBar
import com.example.kpzi.ui.KpziRoutes
import com.example.kpzi.ui.components.ZipBatchContent
import com.example.kpzi.ui.components.ZipPasswordContent
import com.example.kpzi.ui.mainTabs
import com.example.kpzi.ui.screens.MyModsScreen
import com.example.ui.theme.KpziTheme
import com.example.ui.theme.LocalKpziColors
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the real "มอดของฉัน" list + multi-ZIP progress + password prompt from a real engine run. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class MmScreenshotTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val out = File(System.getenv("COOP_SHOT_DIR") ?: "/workspace/myapp/screenshots").apply { mkdirs() }
    private val work = File(ctx.cacheDir, "mmshots").apply { deleteRecursively(); mkdirs() }
    private val content = mutableStateOf<(@Composable () -> Unit)?>(null)
    private var set = false

    private fun manifest(id: String, name: String, ver: String, author: String) =
        """{"Name":"$name","Author":"$author","Version":"$ver","Description":"d","UniqueID":"$id","EntryDll":"x.dll"}"""

    private fun makeZip(file: String, id: String, name: String, ver: String, author: String, pw: String? = null): File {
        val src = File(work, "src_$file").apply { mkdirs() }
        File(src, name).mkdirs()
        File(src, "$name/manifest.json").writeText(manifest(id, name, ver, author))
        File(src, "$name/x.dll").writeBytes(ByteArray(300_000) { (it % 251).toByte() })
        val out = File(work, file)
        val zf = if (pw != null) ZipFile(out, pw.toCharArray()) else ZipFile(out)
        val p = ZipParameters().apply { if (pw != null) { isEncryptFiles = true; encryptionMethod = EncryptionMethod.AES; aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256 } }
        zf.addFolder(File(src, name), p)
        return out
    }

    private fun shot(name: String, body: @Composable () -> Unit) {
        content.value = body
        if (!set) { set = true; compose.setContent { content.value?.let { KpziTheme(themeMode = ThemeMode.LIGHT) { it() } } } }
        repeat(10) { compose.mainClock.advanceTimeByFrame(); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle() }
        compose.mainClock.advanceTimeBy(1200)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val v = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(bmp))
        File(out, "mm-109-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("shot $name")
    }

    @Composable
    private fun Page(overlay: (@Composable () -> Unit)? = null, mods: List<InstalledMod>) {
        val ext = LocalKpziColors.current
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) { MyModsScreen(mods, {}, {}, {}, {}) }
                IosBottomTabBar(tabs = mainTabs, currentHierarchy = null, coopInRoom = false,
                    selectedRoute = KpziRoutes.MY_MODS, borderColor = ext.border, mutedColor = ext.mutedText, onSelectTab = {})
            }
            if (overlay != null) {
                Box(Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.Center) {
                    Box(Modifier.padding(horizontal = 28.dp)) { overlay() }
                }
            }
        }
    }

    private fun pump() { compose.mainClock.advanceTimeByFrame(); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle() }

    @Test
    fun render() = runBlocking {
        compose.mainClock.autoAdvance = false
        val assets = AssetManager(ctx)
        val db = Room.inMemoryDatabaseBuilder(ctx, KpziDatabase::class.java).allowMainThreadQueries().build()
        val engine = ModInstallationEngine(ctx, assets, CompatibilityEngine(), LogManager(ctx, assets), InstalledModRepository(db.modDao()))
        // our own mod + two mods the user already had
        File(assets.modsRootDir, "KpziCoop").apply { mkdirs() }.also {
            File(it, "manifest.json").writeText(manifest("Kpzi.Coop", "Kpzi Co-op", "1.1.0", "Kpzi")); File(it, "KpziCoop.dll").writeText("x")
        }
        File(assets.modsRootDir, "CJBCheatsMenu").apply { mkdirs() }.also { File(it, "manifest.json").writeText(manifest("CJBok.CheatsMenu", "CJB Cheats Menu", "2.2.0", "CJBok")) }
        File(assets.modsRootDir, "ContentPatcher").apply { mkdirs() }.also { File(it, "manifest.json").writeText(manifest("Pathoschild.ContentPatcher", "Content Patcher", "2.3.0", "Pathoschild")) }
        val before = engine.rescanInstalledMods("4.3.2")
        // "before" (1.0.8): the same list would also have contained our co-op mod
        val coopEntry = before.first().copy(uniqueId = "Kpzi.Coop", folderName = "KpziCoop",
            manifest = before.first().manifest.copy(uniqueId = "Kpzi.Coop", name = "Kpzi Co-op", version = "1.1.0", author = "Kpzi"))
        shot("1-my-mods-before-1.0.8") { Page(mods = before + coopEntry) }
        shot("1-my-mods") { Page(mods = before) }

        val files = listOf(
            makeZip("ContentPatcher-2.4.4.zip", "Pathoschild.ContentPatcher", "Content Patcher", "2.4.4", "Pathoschild"),
            makeZip("Lookup Anything 1.50.zip", "Pathoschild.LookupAnything", "Lookup Anything", "1.50.0", "Pathoschild"),
            makeZip("Stardew Valley Expanded 1.15.zip", "FlashShifter.SVE", "Stardew Valley Expanded", "1.15.8", "FlashShifter", "farm-2026"),
            makeZip("CJB Cheats Menu (copy).zip", "CJBok.CheatsMenu", "CJB Cheats Menu", "2.2.0", "CJBok"),
            makeZip("Farm Type Manager.zip", "Esca.FarmTypeManager", "Farm Type Manager", "1.20.0", "Esca", "locked-one"),
            File(work, "broken-download.zip").apply { writeText("not a zip") },
        )
        val importer = ZipBatchImporter(engine, CompatibilityEngine()::compareVersions) {}
        val job = launch(Dispatchers.IO) { importer.run(files.map { Uri.fromFile(it) }) { "4.3.2" } }
        suspend fun waitFor(cond: (ZipBatchState) -> Boolean): ZipBatchState {
            repeat(4000) { importer.state.value?.let { if (cond(it)) return it }; pump(); kotlinx.coroutines.delay(10) }
            error("timeout")
        }
        val s1 = waitFor { it.prompt != null && !it.prompt!!.wrong }
        shot("2-multi-progress") { Page(mods = before, overlay = { ZipBatchContent(s1) {} }) }
        shot("3-password") { Page(mods = before, overlay = { ZipPasswordContent(s1.prompt!!, {}, {}) }) }
        importer.submitPassword("wrong-guess".toCharArray())
        val s2 = waitFor { it.prompt?.wrong == true }
        shot("3b-password-wrong") { Page(mods = before, overlay = { ZipPasswordContent(s2.prompt!!, {}, {}, initialText = "") }) }
        importer.submitPassword("farm-2026".toCharArray())
        waitFor { it.prompt != null && it.prompt!!.name.startsWith("Farm Type") }
        importer.skipPassword()
        val s3 = waitFor { it.finished }
        job.join()
        shot("4-multi-done") { Page(mods = engine.installedMods.value, overlay = { ZipBatchContent(s3) {} }) }
        shot("5-my-mods-after-import") { Page(mods = engine.installedMods.value) }
        assertTrue(s3.okCount == 3 && s3.skippedCount == 2 && s3.failedCount == 1)
        db.close()
    }
}
