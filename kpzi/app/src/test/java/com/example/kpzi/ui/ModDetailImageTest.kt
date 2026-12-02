package com.example.kpzi.ui

import android.graphics.Bitmap
import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.core.app.ActivityOptionsCompat
import com.example.kpzi.ModDetailUiState
import com.example.kpzi.domain.model.NexusModDetail
import com.example.kpzi.domain.model.NexusModSummary
import com.example.kpzi.ui.screens.ModDetailScreen
import com.example.ui.theme.KpziTheme
import com.example.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class ModDetailImageTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val temporary = TemporaryFolder()

    @Test fun coverAndScreenshotOpenTheViewerAndTheScreenshotCanBeSaved() {
        val cover = image("cover.png", Color.RED)
        val screenshot = image("screenshot.png", Color.BLUE)
        val finished = AtomicBoolean(false)
        val exported = object : ByteArrayOutputStream() {
            override fun close() {
                super.close()
                finished.set(true)
            }
        }
        val destination = Uri.parse("content://test.mod.images/export.png")
        val context = compose.activity
        Shadows.shadowOf(context.contentResolver).registerOutputStream(destination, exported)
        val launched = AtomicBoolean(false)
        val delivered = AtomicBoolean(false)
        val registry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?,
            ) {
                assertEquals("Test Mod.png", input)
                launched.set(true)
                Handler(Looper.getMainLooper()).post {
                    delivered.set(dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(destination)))
                }
            }
        }
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = registry
        }
        val state = ModDetailUiState(detail = NexusModDetail(
            summary = NexusModSummary(1L, "Test Mod", "", "Test", "1", "Tools", cover, 0L, 0L, 0L),
            description = "Test description",
            previewImageUrls = listOf(screenshot),
            files = emptyList(),
            dependencies = emptyList(),
            supportedGameVersions = emptyList(),
            requiredSmapiVersion = null,
            changelogs = emptyList(),
            licenseName = "",
            nexusUrl = "https://example.invalid",
        ))
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                KpziTheme(themeMode = ThemeMode.DARK) {
                    ModDetailScreen(state, null, {}, {}, { _, _ -> }, {})
                }
            }
        }
        compose.onNodeWithTag("detail_cover_zoom").performClick()
        compose.onNodeWithTag("mod_image_viewer").assertIsDisplayed()
        waitForImage()
        compose.onNodeWithTag("image_viewer_zoom_in").performClick()
        compose.onNodeWithTag("image_viewer_scale").assertTextContains("150%")
        compose.onNodeWithTag("image_viewer_scale").performClick()
        compose.onNodeWithTag("image_viewer_scale").assertTextContains("100%")
        compose.onNodeWithTag("image_viewer_close").performClick()
        compose.onNodeWithTag("mod_image_viewer").assertDoesNotExist()

        compose.onNodeWithTag("mod_detail_content").performScrollToNode(hasTestTag("detail_preview_0"))
        compose.onNodeWithTag("detail_preview_0").performClick()
        waitForImage()
        compose.onNodeWithTag("image_viewer_save").performClick()
        compose.waitUntil(5_000) { launched.get() }
        try {
            compose.waitUntil(8_000) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                finished.get()
            }
        } catch (error: androidx.compose.ui.test.ComposeTimeoutException) {
            throw AssertionError("Picker delivered: ${delivered.get()}; toast: ${ShadowToast.getTextOfLatestToast()}", error)
        }
        val png = exported.toByteArray()
        val saved = requireNotNull(BitmapFactory.decodeByteArray(png, 0, png.size))
        try {
            assertEquals(Color.BLUE, saved.getPixel(saved.width / 2, saved.height / 2))
        } finally {
            saved.recycle()
        }
    }

    private fun waitForImage() {
        compose.waitUntil(8_000) {
            compose.onAllNodes(hasTestTag("image_viewer_save") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun image(name: String, color: Int): String {
        val path = temporary.newFile(name)
        val bitmap = Bitmap.createBitmap(48, 36, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(color)
            path.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally {
            bitmap.recycle()
        }
        return Uri.fromFile(path).toString()
    }
}
