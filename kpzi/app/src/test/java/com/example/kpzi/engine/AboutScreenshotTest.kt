package com.example.kpzi.engine

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import com.example.kpzi.ui.screens.AboutAppScreen
import com.example.kpzi.ui.screens.BundledLicenses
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

/** Renders the real "เกี่ยวกับแอป" page and checks every bundled licence text is present. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class AboutScreenshotTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val out = File(System.getenv("COOP_SHOT_DIR") ?: "/workspace/myapp/screenshots").apply { mkdirs() }
    private val content = mutableStateOf<(@Composable () -> Unit)?>(null)
    private var set = false

    private fun idle() { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle() }

    private fun show(body: @Composable () -> Unit) {
        content.value = body
        if (!set) { set = true; compose.setContent { content.value?.let { KpziTheme(themeMode = ThemeMode.LIGHT) { it() } } } }
        settle()
    }

    private fun settle() {
        repeat(10) { compose.mainClock.advanceTimeByFrame(); idle() }
        compose.mainClock.advanceTimeBy(800); idle()
    }

    private fun shot(name: String) {
        val v = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(bmp))
        File(out, "mm-1010-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("shot $name")
    }

    @Test
    fun render() {
        val ctx = compose.activity
        BundledLicenses.forEach { l ->
            val text = ctx.assets.open(l.asset).bufferedReader().use { it.readText() }
            assertTrue("${l.asset} too short", text.length > 900)
        }
        compose.mainClock.autoAdvance = false
        show { AboutAppScreen(onBack = {}, versionName = "1.0.14", versionCode = 15) }
        compose.onNodeWithTag("about_source").assertDoesNotExist()
        shot("about-1-top")
        for ((name, pos) in listOf("about-2-credits" to (2 to 0), "about-3-libraries" to (6 to 0), "about-4-libraries-more" to (6 to 1500), "about-5-licenses-warranty" to (8 to 0))) {
            show { androidx.compose.runtime.key(name) { AboutAppScreen(onBack = {}, versionName = "1.0.14", versionCode = 15, initialScrollIndex = pos.first, initialScrollOffset = pos.second) } }
            shot(name)
        }
        show { AboutAppScreen(onBack = {}, versionName = "1.0.14", versionCode = 15, initialLicense = "GPL-3.0") }
        compose.onNodeWithTag("license_viewer").assertExists()
        shot("about-6-gpl-viewer")
    }
}
