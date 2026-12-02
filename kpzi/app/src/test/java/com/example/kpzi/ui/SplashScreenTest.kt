package com.example.kpzi.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.BuildConfig
import com.example.R
import com.example.kpzi.SplashStartupPhase
import com.example.kpzi.SplashStartupState
import com.example.kpzi.ui.components.KpziSplashOverlay
import com.example.kpzi.ui.components.SplashArt
import com.example.kpzi.ui.components.SplashCast
import com.example.kpzi.ui.i18n.AppLanguage
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class SplashScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun progressCountsCompletedLaunchStages() {
        assertEquals(listOf(0f, .25f, .50f, .75f, 1f),
            SplashStartupPhase.entries.map { SplashStartupState(it).progress })
        assertTrue(SplashStartupState(SplashStartupPhase.READING_BACKUPS, minimumDisplayElapsed = true).visible)
        assertFalse(SplashStartupState(SplashStartupPhase.READY, minimumDisplayElapsed = true).visible)
    }

    @Test fun thaiSceneShowsTheBuildVersionAndMovesOnAtReadiness() {
        var state by mutableStateOf(SplashStartupState())
        var onShownCalls = 0
        compose.setContent { KpziSplashOverlay(state, allowMotion = false, onArtworkShown = { onShownCalls++ }) }
        compose.onNodeWithTag("splash_percent").assertTextEquals("0%")
        compose.onNodeWithText("กำลังเริ่มต้น...").assertDoesNotExist()
        compose.runOnIdle { state = SplashStartupState(SplashStartupPhase.READING_BACKUPS, AppLanguage.THAI) }
        waitForArtwork()
        compose.onNodeWithTag("splash_version").assertTextEquals("v${BuildConfig.VERSION_NAME}")
        compose.onNodeWithText("สำหรับ Stardew Valley").assertIsDisplayed()
        compose.onNodeWithText("กำลังเริ่มต้น...").assertIsDisplayed()
        assertProgress(.75f, "75%")
        assertLayout()
        screenshot("splash-th")
        compose.runOnIdle { state = state.copy(phase = SplashStartupPhase.READY) }
        compose.onNodeWithTag("splash_scene").assertIsDisplayed()
        assertProgress(1f, "100%")
        compose.runOnIdle {
            assertEquals(1, onShownCalls)
            state = state.copy(minimumDisplayElapsed = true)
        }
        compose.onNodeWithTag("splash_scene").assertDoesNotExist()
    }

    @Config(qualifiers = "w320dp-h600dp-xhdpi")
    @Test fun englishSceneFitsANarrowPhone() {
        compose.setContent {
            KpziSplashOverlay(SplashStartupState(SplashStartupPhase.RESTORING_PLAYTIME, AppLanguage.ENGLISH),
                allowMotion = false)
        }
        waitForArtwork()
        compose.onNodeWithText("For Stardew Valley").assertIsDisplayed()
        compose.onNodeWithText("Starting...").assertIsDisplayed()
        assertProgress(.50f, "50%")
        assertLayout()
        screenshot("splash-en-narrow")
    }

    @Test fun theAnimatedCastRendersDifferentFrames() {
        val resources = compose.activity.resources
        val open = BitmapFactory.decodeResource(resources, R.drawable.splash_farm_cast)
        val closed = BitmapFactory.decodeResource(resources, R.drawable.splash_farm_cast_blink)
        val image = open.asImageBitmap()
        val art = SplashArt(image, image, open, closed)
        var time by mutableLongStateOf(0L)
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                SplashCast(art.cast, art.blink, { time }, animate = true, lowRam = false, modifier = Modifier.fillMaxSize())
            }
        }
        lateinit var first: Bitmap
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            first = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(first))
            time = 1_200_000_000L
        }
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val second = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(second))
                assertFalse(first.sameAs(second))
            } finally {
                first.recycle()
                second.recycle()
            }
        }
    }

    private fun waitForArtwork() {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("splash_cast").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("splash_wordmark").assertIsDisplayed()
    }

    private fun assertProgress(progress: Float, percent: String) {
        compose.onNodeWithTag("splash_percent").assertTextEquals(percent)
        compose.onNodeWithTag("splash_progress_bar").assert(SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(progress, 0f..1f),
        ))
    }

    private fun assertLayout() {
        val scene = compose.onNodeWithTag("splash_scene").fetchSemanticsNode().boundsInRoot
        val backdrop = compose.onNodeWithTag("splash_farm").fetchSemanticsNode().boundsInRoot
        val cast = compose.onNodeWithTag("splash_cast").fetchSemanticsNode().boundsInRoot
        val loader = compose.onNodeWithTag("splash_loader").fetchSemanticsNode().boundsInRoot
        assertEquals(scene, backdrop)
        assertTrue((loader.center.y - scene.top) / scene.height in .88f..0.92f)
        assertTrue(cast.width < scene.width && cast.bottom < loader.top)
    }

    private fun screenshot(name: String) {
        val folder = System.getenv("KPZI_SPLASH_SHOTS")?.let(::File) ?: return
        folder.mkdirs()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File(folder, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }
}
