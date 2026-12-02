package com.example.kpzi.ui.screens

import android.graphics.Bitmap
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import coil.compose.SubcomposeAsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import com.example.kpzi.ui.i18n.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val MAX_ZOOM = 4f
private const val EXPORT_MAX_SIDE = 2048

@Composable
internal fun ModImageViewer(url: String, title: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedMessage = tr("บันทึกภาพแล้ว", "Image saved.")
    val failedMessage = tr("บันทึกภาพไม่ได้ ลองอีกครั้ง", "Could not save the image. Try again.")
    var pendingUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val saveImage = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { destination ->
        val sourceUrl = pendingUrl
        pendingUrl = null
        if (destination != null && sourceUrl != null) {
            saving = true
            scope.launch(Dispatchers.Main.immediate) {
                val success = try {
                    withContext(Dispatchers.IO) {
                        val request = ImageRequest.Builder(context)
                            .data(sourceUrl)
                            .size(EXPORT_MAX_SIDE)
                            .scale(Scale.FIT)
                            .allowHardware(false)
                            .build()
                        val drawable = (context.imageLoader.execute(request) as? SuccessResult)?.drawable
                            ?: return@withContext false
                        val bitmap = drawable.toBitmap(config = Bitmap.Config.ARGB_8888)
                        context.contentResolver.openOutputStream(destination, "w")?.use {
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                        } == true
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Log.w("ModImageViewer", "Image export failed", failure)
                    false
                } finally {
                    saving = false
                }
                Toast.makeText(context, if (success) savedMessage else failedMessage, Toast.LENGTH_SHORT).show()
            }
        }
    }

    var scale by rememberSaveable(url) { mutableFloatStateOf(1f) }
    var offset by remember(url) { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var aspect by remember(url) { mutableFloatStateOf(0f) }
    var loaded by remember(url) { mutableStateOf(false) }

    fun zoom(factor: Float, focus: Offset = Offset(viewport.width / 2f, viewport.height / 2f), pan: Offset = Offset.Zero) {
        val target = (scale * factor).coerceIn(1f, MAX_ZOOM)
        val center = Offset(viewport.width / 2f, viewport.height / 2f)
        val ratio = target / scale
        val proposed = offset * ratio + (focus - center) * (1f - ratio) + pan
        val fitWidth = if (aspect > 0f) minOf(viewport.width.toFloat(), viewport.height * aspect) else viewport.width.toFloat()
        val fitHeight = if (aspect > 0f) minOf(viewport.height.toFloat(), viewport.width / aspect) else viewport.height.toFloat()
        val maxX = ((fitWidth * target - viewport.width) / 2f).coerceAtLeast(0f)
        val maxY = ((fitHeight * target - viewport.height) / 2f).coerceAtLeast(0f)
        offset = Offset(proposed.x.coerceIn(-maxX, maxX), proposed.y.coerceIn(-maxY, maxY))
        scale = target
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().testTag("mod_image_viewer"), color = MaterialTheme.colorScheme.surface) {
            Column {
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("image_viewer_close")) {
                        Icon(Icons.Rounded.Close, tr("ปิดภาพ", "Close image"))
                    }
                    Text(title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium)
                    IconButton(
                        enabled = loaded && !saving && pendingUrl == null,
                        onClick = {
                            val name = title.replace(Regex("[^\\p{L}\\p{N} _-]"), "_").trim().take(60).ifEmpty { "mod-image" }
                            pendingUrl = url
                            saveImage.launch("$name.png")
                        },
                        modifier = Modifier.testTag("image_viewer_save"),
                    ) {
                        Icon(Icons.Rounded.Download, tr("บันทึกภาพ", "Save image"))
                    }
                }
                Box(
                    Modifier.weight(1f).fillMaxWidth().clipToBounds()
                        .onSizeChanged { viewport = it; zoom(1f) }
                        .pointerInput(url) {
                            detectTapGestures(onDoubleTap = { point ->
                                if (loaded) zoom(if (scale > 1f) 1f / scale else 2f, point)
                            })
                        }
                        .pointerInput(url) {
                            detectTransformGestures(panZoomLock = true) { focus, pan, factor, _ ->
                                if (loaded) zoom(factor, focus, pan)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    SubcomposeAsyncImage(
                        model = url,
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                        onSuccess = { state ->
                            val drawable = state.result.drawable
                            if (drawable.intrinsicWidth > 0 && drawable.intrinsicHeight > 0) {
                                aspect = drawable.intrinsicWidth.toFloat() / drawable.intrinsicHeight
                                zoom(1f)
                            }
                            loaded = true
                        },
                        onLoading = { loaded = false },
                        onError = { loaded = false },
                        loading = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() } },
                        error = {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(tr("เปิดภาพไม่ได้", "Could not load the image"))
                            }
                        },
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(onClick = { zoom(1f / 1.5f) }, enabled = loaded && scale > 1f) {
                        Icon(Icons.Rounded.ZoomOut, tr("ย่อภาพ", "Zoom out"))
                    }
                    TextButton(onClick = { zoom(1f / scale) }, enabled = loaded,
                        modifier = Modifier.testTag("image_viewer_scale")) {
                        Text("${(scale * 100).roundToInt()}%")
                    }
                    FilledTonalIconButton(onClick = { zoom(1.5f) }, enabled = loaded && scale < MAX_ZOOM,
                        modifier = Modifier.testTag("image_viewer_zoom_in")) {
                        Icon(Icons.Rounded.ZoomIn, tr("ขยายภาพ", "Zoom in"))
                    }
                }
            }
        }
    }
}
