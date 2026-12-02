package com.example.kpzi.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.kpzi.domain.model.CompatibilityLevel
import com.example.kpzi.domain.model.InstalledMod
import com.example.kpzi.domain.model.ModManifest
import com.example.kpzi.engine.installer.ModImageStore
import com.example.kpzi.ui.screens.ModImageSheetContent
import com.example.kpzi.ui.screens.MyModsScreen
import com.example.ui.theme.KpziTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class ModImagesTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()
    @get:Rule val tmp = TemporaryFolder()
    private val out = System.getenv("COOP_SHOT_DIR")?.let { File(it).apply { mkdirs() } }

    // Robolectric's ContentResolver can't open file:// URIs; on a device the photo picker hands over content:// ones.
    private fun store(ctx: android.content.Context) = ModImageStore(ctx) { u -> File(u.path!!).inputStream() }

    private fun png(file: File, w: Int, h: Int, color: Int) {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(b).apply { drawColor(color); drawCircle(w / 2f, h / 2f, minOf(w, h) / 3f, Paint().apply { this.color = Color.WHITE; isAntiAlias = true }) }
        file.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun mod(dir: File, id: String, name: String, enabled: Boolean = true) = InstalledMod(
        uniqueId = id, folderName = dir.name, folderPath = dir.absolutePath,
        manifest = ModManifest(id, name, "someone", "1.2.0", "", null, "$name.dll", null, emptyList(), emptyList()),
        isEnabled = enabled, compatibility = CompatibilityLevel.UNVERIFIED, sizeBytes = 120_000,
    )

    @Test
    fun storeCropsSquareKeepsPerUniqueIdAndCleansUp() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = store(ctx)
        val modDir = tmp.newFolder("Mods", "FolderA")
        val m = mod(modDir, "Author.Cool", "Cool")
        val big = tmp.newFile("big.png"); png(big, 2000, 1000, Color.rgb(120, 70, 220))
        assertNull(store.resolve(m))
        assertTrue(store.setFromUri(m.uniqueId, Uri.fromFile(big)))
        val img = store.resolve(m)!!
        assertTrue(img.custom)
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(img.file.absolutePath, o)
        assertEquals(o.outWidth, o.outHeight)
        assertTrue("size ${o.outWidth}", o.outWidth in 256..512)
        // keyed by UniqueID, not folder: renaming the folder (update) keeps it; the mod folder is untouched
        val renamed = m.copy(folderName = "FolderA-v2", folderPath = File(modDir.parentFile, "FolderA-v2").absolutePath)
        assertTrue(store.resolve(renamed)!!.custom)
        assertEquals(emptyList<String>(), modDir.list()!!.toList())
        // not an image -> refused, old image kept
        val junk = tmp.newFile("junk.png"); junk.writeText("not an image")
        assertFalse(store.setFromUri(m.uniqueId, Uri.fromFile(junk)))
        assertTrue(store.resolve(m)!!.custom)
        // reset -> default; remove -> gone
        store.reset(m.uniqueId); assertNull(store.resolve(m))
        store.setFromUri(m.uniqueId, Uri.fromFile(big)); store.remove(m.uniqueId)
        assertFalse(store.customFile(m.uniqueId).exists())
    }

    @Test
    fun shippedIconIsUsedUntilCustomOverridesIt() = runBlocking<Unit> {
        val store = store(ApplicationProvider.getApplicationContext())
        val d = tmp.newFolder("Mods", "WithIcon"); png(File(d, "Icon.PNG"), 300, 300, Color.RED)
        val m = mod(d, "A.Icon", "Icon")
        val r = store.resolve(m)!!
        assertFalse(r.custom); assertEquals("Icon.PNG", r.file.name)
        val c = tmp.newFile("c.png"); png(c, 600, 400, Color.BLUE)
        store.setFromUri(m.uniqueId, Uri.fromFile(c))
        assertTrue(store.resolve(m)!!.custom)
        store.remove(m.uniqueId)
    }

    @Test
    fun replacementInvalidatesOldCoverAndPersistsAcrossStoreInstances() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dir = tmp.newFolder("Replacement")
        val m = mod(dir, "Author.Replacement", "Replacement")
        val first = tmp.newFile("first.png").also { png(it, 640, 480, Color.RED) }
        val second = tmp.newFile("second.png").also { png(it, 640, 480, Color.BLUE) }
        val opened = mutableSetOf<Uri>()
        val store = ModImageStore(ctx) { uri ->
            check(opened.add(uri)) { "The selected content can only be opened once" }
            File(requireNotNull(uri.path)).inputStream()
        }
        store.reset(m.uniqueId)
        try {
            assertTrue(store.setFromUri(m.uniqueId, Uri.fromFile(first)))
            val original = store.resolve(m)!!
            val originalBytes = original.file.readBytes()

            // Even if the filesystem would assign the same timestamp, the new cover must
            // be a different UI value so StateFlow and Coil both refresh it.
            assertTrue(original.file.setLastModified(System.currentTimeMillis() + 2_000))
            val beforeReplacement = store.resolveAll(listOf(m))
            assertTrue(store.setFromUri(m.uniqueId, Uri.fromFile(second)))
            val afterReplacement = store.resolveAll(listOf(m))
            assertNotEquals(beforeReplacement, afterReplacement)
            val updated = afterReplacement.getValue(m.uniqueId)
            assertEquals(original.file, updated.file)
            val updatedBytes = updated.file.readBytes()
            assertFalse(originalBytes.contentEquals(updatedBytes))

            val reopened = ModImageStore(ctx)
            val reloaded = reopened.resolve(m.copy(folderPath = File(dir, "updated").path))!!
            assertEquals(updated, reloaded)
            val junk = tmp.newFile("broken.png").apply { writeText("invalid image") }
            assertFalse(store.setFromUri(m.uniqueId, Uri.fromFile(junk)))
            assertTrue(reloaded.file.readBytes().contentEquals(updatedBytes))
        } finally {
            store.reset(m.uniqueId)
        }
    }

    @Test
    fun listAndSheetScreenshots() = runBlocking<Unit> {
        val store = store(ApplicationProvider.getApplicationContext())
        val a = tmp.newFolder("Mods", "A"); val b = tmp.newFolder("Mods", "B"); val c = tmp.newFolder("Mods", "C")
        png(File(b, "icon.png"), 256, 256, Color.rgb(240, 150, 40))
        val src = tmp.newFile("pick.png"); png(src, 900, 600, Color.rgb(120, 70, 220))
        val mods = listOf(mod(a, "A.Mine", "รูปที่ฉันเลือกเอง"), mod(b, "B.Ships", "มอดที่มีไอคอนมาในตัว"), mod(c, "C.Plain", "มอดไม่มีรูป (รูปเริ่มต้น)"))
        store.setFromUri("A.Mine", Uri.fromFile(src))
        val images = store.resolveAll(mods)
        assertEquals(setOf("A.Mine", "B.Ships"), images.keys)
        compose.setContent {
            KpziTheme(themeMode = ThemeMode.LIGHT) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    MyModsScreen(mods, {}, {}, {}, {}, modifier = Modifier.weight(1f), modImages = images)
                    androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.surface) {
                        ModImageSheetContent("รูปที่ฉันเลือกเอง", hasCustom = true, onPick = {}, onReset = {}, onCancel = {})
                    }
                }
            }
        }
        Thread.sleep(1500)
        repeat(10) {
            compose.mainClock.advanceTimeByFrame()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(100)
        }
        compose.onNodeWithTag("mod_image_A.Mine").assertExists()
        compose.onNodeWithText("เลือกรูปจากเครื่อง").assertExists()
        compose.onNodeWithText("ใช้รูปเริ่มต้น").assertExists()
        compose.onNodeWithText("ยกเลิก").assertExists()
        out?.let {
            val view = compose.activity.window.decorView
            val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp))
            File(it, "mods-1014-list-and-sheet.png").outputStream().use { output ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, output)
            }
            bmp.recycle()
        }
        store.remove("A.Mine")
    }
}
