package com.example.kpzi.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.kpzi.data.remote.FriendQrCode
import com.example.kpzi.ui.i18n.isEnglishLanguage
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NotoSansThaiFontFamily
import com.google.zxing.BinaryBitmap
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun FriendQrCenterDialog(
    myCard: SourcePlayerCard,
    palette: FriendsPalette,
    initialTab: Int = 0,
    onQrScanned: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val isEnglish = isEnglishLanguage()
    val cameraError = tr("เปิดกล้องไม่ได้ เลือกรูป QR แทนได้", "Camera unavailable. Choose a QR image instead.")
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            onShowMessage(
                if (isEnglish) {
                    "Camera permission denied. You can still pick a QR image from Gallery."
                } else {
                    "ยังไม่ได้รับสิทธิ์กล้อง สามารถเลือกรูป QR Code จากแกลเลอรีแทนได้"
                },
            )
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val decoded = decodeGalleryQr(context, uri)?.let(FriendQrCode::parse)
            if (!decoded.isNullOrBlank()) {
                onQrScanned(decoded)
                onDismiss()
            } else {
                onShowMessage(
                    if (isEnglish) "No valid QR Code found in that image" else "ไม่พบ QR Code ในรูปที่เลือก",
                )
            }
        }
    }

    val qrPayload = remember(myCard.userId, myCard.friendCode) {
        FriendQrCode.parse(myCard.friendCode)?.let(FriendQrCode::create)
    }
    val qrBitmap = remember(qrPayload) {
        qrPayload?.let { generateQrCodeBitmap(it, sizePx = 560) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp)),
            shape = RoundedCornerShape(24.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.purpleBorder),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = null,
                            tint = palette.secondaryPurple,
                        )
                        Text(
                            text = tr("QR Code เพื่อน", "Friend QR Code"),
                            fontFamily = NotoSansThaiFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = palette.textPrimary,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = tr("ปิด", "Close"),
                            tint = palette.textSecondary,
                        )
                    }
                }

                // Tab switcher: My QR vs Scan QR
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.background)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    QrTabButton(
                        selected = selectedTab == 0,
                        label = tr("QR ของฉัน", "My QR"),
                        palette = palette,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.weight(1f),
                    )
                    QrTabButton(
                        selected = selectedTab == 1,
                        label = tr("สแกน QR", "Scan QR"),
                        palette = palette,
                        onClick = {
                            selectedTab = 1
                            if (!hasCameraPermission) {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                if (selectedTab == 0) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = myCard.displayName,
                            fontFamily = NotoSansThaiFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White,
                            border = BorderStroke(2.dp, palette.secondaryPurple),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(210.dp)
                                    .padding(12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (qrBitmap != null) {
                                    Image(
                                        bitmap = qrBitmap,
                                        contentDescription = tr("คิวอาร์โค้ดสำหรับเพิ่มเพื่อน", "QR Code to add friend"),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.softPurpleContainer,
                                border = BorderStroke(1.dp, palette.purpleBorder),
                            ) {
                                Text(
                                    text = myCard.friendCode,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = palette.secondaryPurple,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(myCard.friendCode))
                                    onShowMessage(
                                        if (isEnglish) {
                                            "Copied Friend Code ${myCard.friendCode}"
                                        } else {
                                            "คัดลอกรหัสเพื่อน ${myCard.friendCode} แล้ว"
                                        },
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(tr("คัดลอกรหัส", "Copy"), fontSize = 12.sp)
                            }
                        }
                        if (myCard.userId.isNotBlank()) {
                            Text(
                                text = "ID: ${myCard.userId}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (hasCameraPermission) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(2.dp, palette.secondaryPurple, RoundedCornerShape(18.dp))
                                    .background(Color.Black),
                                contentAlignment = Alignment.Center,
                            ) {
                                QrCamera(
                                    onFailure = {
                                        hasCameraPermission = false
                                        onShowMessage(cameraError)
                                    },
                                    onDetected = { code ->
                                        onQrScanned(code)
                                        onDismiss()
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(180.dp)
                                        .border(
                                            width = 2.dp,
                                            color = palette.secondaryPurple.copy(alpha = 0.9f),
                                            shape = RoundedCornerShape(16.dp),
                                        ),
                                )
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(12.dp),
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.Black.copy(alpha = 0.65f),
                                ) {
                                    Text(
                                        text = tr("เล็งกล้องไปที่ QR Code ของเพื่อน", "Point camera at friend's QR Code"),
                                        fontSize = 11.5.sp,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        } else {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp),
                                shape = RoundedCornerShape(18.dp),
                                color = palette.background,
                                border = BorderStroke(1.dp, palette.border),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCodeScanner,
                                        contentDescription = null,
                                        tint = palette.secondaryPurple,
                                        modifier = Modifier.size(36.dp),
                                    )
                                    Text(
                                        text = tr(
                                            "อนุญาตสิทธิ์กล้องเพื่อสแกน QR Code เพื่อนได้ทันที",
                                            "Allow camera permission to scan a friend's QR Code",
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                        textAlign = TextAlign.Center,
                                    )
                                    Button(
                                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryPurple),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("qr_request_camera_button"),
                                    ) {
                                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(tr("เปิดกล้องสแกน", "Enable Camera"), color = Color.White)
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.purpleBorder),
                            contentPadding = PaddingValues(vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("qr_pick_gallery_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                tint = palette.secondaryPurple,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = tr("เลือกรูป QR จากแกลเลอรี", "Pick QR Image from Gallery"),
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QrTabButton(
    selected: Boolean,
    label: String,
    palette: FriendsPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) palette.primaryPurple else Color.Transparent,
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontFamily = NotoSansThaiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = if (selected) Color.White else palette.textSecondary,
            )
        }
    }
}

@Composable
private fun QrCamera(onDetected: (String) -> Unit, onFailure: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val onCode by rememberUpdatedState(onDetected)
    val onError by rememberUpdatedState(onFailure)
    val view = remember(context) { PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
    AndroidView(factory = { view }, modifier = modifier)
    DisposableEffect(owner, view) {
        val main = ContextCompat.getMainExecutor(context)
        val worker = Executors.newSingleThreadExecutor()
        val reader = QRCodeReader()
        val camera = ProcessCameraProvider.getInstance(context)
        val preview = Preview.Builder().build()
        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        var provider: ProcessCameraProvider? = null
        val active = AtomicBoolean(true)
        val delivered = AtomicBoolean(false)
        var lastFrameNs = 0L
        analysis.setAnalyzer(worker) { frame ->
            try {
                val timestamp = frame.imageInfo.timestamp
                // A few frames per second are enough for a stationary QR and avoid queuing work.
                if (active.get() && !delivered.get() && timestamp - lastFrameNs >= 140_000_000L) {
                    lastFrameNs = timestamp
                    val code = decodeCameraQr(frame, reader)?.let(FriendQrCode::parse)
                    if (code != null && delivered.compareAndSet(false, true)) {
                        main.execute { if (active.get()) onCode(code) }
                    }
                }
            } finally {
                frame.close()
            }
        }
        camera.addListener({
            if (active.get()) {
                try {
                    provider = camera.get()
                    preview.surfaceProvider = view.surfaceProvider
                    provider?.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                } catch (_: Exception) { if (active.get()) onError() }
            }
        }, main)
        onDispose {
            active.set(false)
            analysis.clearAnalyzer()
            provider?.unbind(preview, analysis)
            worker.shutdown()
        }
    }
}

private fun decodeCameraQr(frame: ImageProxy, reader: QRCodeReader): String? {
    val plane = frame.planes.firstOrNull() ?: return null
    if (plane.pixelStride != 1) return null
    val buffer = plane.buffer
    val width = frame.width
    val height = frame.height
    val padding = plane.rowStride - width
    if (padding < 0 || buffer.remaining() < (height - 1) * plane.rowStride + width) return null
    val luminance = ByteArray(width * height)
    repeat(height) { row ->
        buffer.get(luminance, row * width, width)
        if (row + 1 < height) buffer.position(buffer.position() + padding)
    }
    val source = PlanarYUVLuminanceSource(luminance, width, height, 0, 0, width, height, false)
    return try {
        reader.decode(BinaryBitmap(HybridBinarizer(source))).text
    } catch (_: ReaderException) {
        null
    }
}

private suspend fun decodeGalleryQr(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > 2048) {
                decoder.setTargetSize((info.size.width.toLong() * 2048 / longest).toInt().coerceAtLeast(1),
                    (info.size.height.toLong() * 2048 / longest).toInt().coerceAtLeast(1))
            }
        }
        try {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bitmap.width, bitmap.height, pixels)))).text
        } finally { bitmap.recycle() }
    }.getOrNull()
}
