package com.example.kpzi.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.kpzi.ui.i18n.tr
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
data class FriendsPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val glassSurface: Color,
    val glassHighlight: Color,
    val border: Color,
    val purpleBorder: Color,
    val primaryPurple: Color,
    val secondaryPurple: Color,
    val purpleDeep: Color,
    val softPurpleContainer: Color,
    val primarySoftText: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val onlineGreen: Color,
    val inGamePurple: Color,
    val idleYellow: Color,
    val offlineGray: Color,
    val dangerRed: Color,
    val warningAmber: Color,
)

internal fun friendsPalette(isDark: Boolean): FriendsPalette {
    return if (isDark) {
        FriendsPalette(
            isDark = true,
            background = Color(0xFF13111B),
            surface = Color(0xFF1D1929),
            surfaceElevated = Color(0xFF231E33),
            surfaceSubtle = Color(0xFF262138),
            glassSurface = Color(0xE81B1728),
            glassHighlight = Color(0xFF292044),
            border = Color(0xFF332B49),
            purpleBorder = Color(0xFF5D468A),
            primaryPurple = Color(0xFF9F67FF),
            secondaryPurple = Color(0xFFA855F7),
            purpleDeep = Color(0xFF7038D4),
            softPurpleContainer = Color(0xFF2A2044),
            primarySoftText = Color(0xFFD9C9FF),
            textPrimary = Color(0xFFF4F4F7),
            textSecondary = Color(0xFFA6A0B8),
            onlineGreen = Color(0xFF22C55E),
            inGamePurple = Color(0xFFA855F7),
            idleYellow = Color(0xFFFACC15),
            offlineGray = Color(0xFF71717A),
            dangerRed = Color(0xFFF87171),
            warningAmber = Color(0xFFFBBF24),
        )
    } else {
        FriendsPalette(
            isDark = false,
            background = Color(0xFFF8F7FC),
            surface = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFFAF8FE),
            surfaceSubtle = Color(0xFFF3F0FA),
            glassSurface = Color(0xF5FFFFFF),
            glassHighlight = Color(0xFFF1EBFE),
            border = Color(0xFFE7E2F3),
            purpleBorder = Color(0xFFC4B5FD),
            primaryPurple = Color(0xFF7C3AED),
            secondaryPurple = Color(0xFF8B5CF6),
            purpleDeep = Color(0xFF5B21B6),
            softPurpleContainer = Color(0xFFF1EBFE),
            primarySoftText = Color(0xFF6D28D9),
            textPrimary = Color(0xFF18181B),
            textSecondary = Color(0xFF71717A),
            onlineGreen = Color(0xFF16A34A),
            inGamePurple = Color(0xFF7C3AED),
            idleYellow = Color(0xFFD97706),
            offlineGray = Color(0xFF9CA3AF),
            dangerRed = Color(0xFFEF4444),
            warningAmber = Color(0xFFD97706),
        )
    }
}

internal fun FriendsPalette.presenceColor(status: PresenceStatus): Color = when (status) {
    PresenceStatus.IN_GAME -> inGamePurple
    PresenceStatus.ONLINE -> onlineGreen
    PresenceStatus.IDLE -> idleYellow
    PresenceStatus.OFFLINE -> offlineGray
}

internal fun FriendsPalette.primaryButtonBrush(): Brush = Brush.verticalGradient(
    colors = listOf(primaryPurple, purpleDeep),
)

private val OfflineGrayscaleFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply { setToSaturation(0f) },
)

@Composable
internal fun FriendAvatarWithPresence(
    displayName: String,
    photoUrl: String?,
    presenceStatus: PresenceStatus,
    palette: FriendsPalette,
    sizeDp: Int = 46,
    showDot: Boolean = true,
    dimOffline: Boolean = presenceStatus == PresenceStatus.OFFLINE,
    squircle: Boolean = false,
) {
    val initialChar = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "F"
    val dotColor = palette.presenceColor(presenceStatus)
    val ringColor = when (presenceStatus) {
        PresenceStatus.IN_GAME -> palette.inGamePurple.copy(alpha = 0.88f)
        PresenceStatus.ONLINE -> palette.onlineGreen.copy(alpha = 0.80f)
        PresenceStatus.IDLE -> palette.idleYellow.copy(alpha = 0.78f)
        PresenceStatus.OFFLINE -> palette.border
    }
    val isDimmed = dimOffline && presenceStatus == PresenceStatus.OFFLINE
    val avatarShape: Shape = if (squircle) RoundedCornerShape((sizeDp * 0.28f).dp) else CircleShape

    Box(modifier = Modifier.size(sizeDp.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(avatarShape)
                .border(1.5.dp, ringColor, avatarShape)
                .background(if (isDimmed) palette.surfaceSubtle else palette.softPurpleContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (!photoUrl.isNullOrBlank()) {
                SubcomposeAsyncImage(
                    model = safeFriendAvatar(photoUrl),
                    contentDescription = tr("รูปโปรไฟล์ $displayName", "$displayName profile photo"),
                    contentScale = ContentScale.Crop,
                    colorFilter = if (isDimmed) OfflineGrayscaleFilter else null,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (isDimmed) 0.62f else 1f),
                    error = {
                        Text(
                            text = initialChar,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isDimmed) palette.textSecondary else palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    },
                )
            } else {
                Text(
                    text = initialChar,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isDimmed) palette.textSecondary else palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.alpha(if (isDimmed) 0.72f else 1f),
                )
            }
        }

        if (showDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = if (squircle) 2.dp else 0.dp, y = if (squircle) 2.dp else 0.dp)
                    .size((sizeDp * 0.28f).coerceIn(11f, 15f).dp)
                    .clip(CircleShape)
                    .background(palette.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
    }
}

internal fun formatActivePlayDuration(
    startedAtMs: Long?,
    nowMs: Long = System.currentTimeMillis(),
    isEnglish: Boolean,
): String {
    if (startedAtMs == null || startedAtMs <= 0L) {
        return if (isEnglish) "Playing" else "กำลังเล่น"
    }
    val elapsedSec = ((nowMs - startedAtMs).coerceAtLeast(0L)) / 1000L
    val mins = elapsedSec / 60L
    val hours = mins / 60L
    val remMins = mins % 60L
    return when {
        hours > 0L -> if (isEnglish) "${hours}h ${remMins}m" else "$hours ชม. $remMins นาที"
        mins > 0L -> if (isEnglish) "${mins}m" else "$mins นาที"
        else -> if (isEnglish) "Just started" else "เพิ่งเริ่มเล่น"
    }
}

internal fun formatIdleDurationRelative(
    lastSeenMs: Long?,
    nowMs: Long = System.currentTimeMillis(),
    isEnglish: Boolean,
): String {
    if (lastSeenMs == null || lastSeenMs <= 0L) {
        return if (isEnglish) "Idle" else "ไม่ได้ใช้งาน"
    }
    val diffMin = ((nowMs - lastSeenMs).coerceAtLeast(0L)) / 60_000L
    return when {
        diffMin < 1L -> if (isEnglish) "Idle" else "ไม่ได้ใช้งาน"
        diffMin < 60L -> if (isEnglish) "Idle • ${diffMin}m ago" else "ไม่ได้ใช้งาน • $diffMin นาทีที่แล้ว"
        else -> {
            val hours = diffMin / 60L
            if (isEnglish) "Idle • ${hours}h ago" else "ไม่ได้ใช้งาน • $hours ชม. ที่แล้ว"
        }
    }
}

internal fun formatLastSeenRelative(
    lastSeenMs: Long?,
    nowMs: Long = System.currentTimeMillis(),
    isEnglish: Boolean,
): String {
    if (lastSeenMs == null || lastSeenMs <= 0L) {
        return if (isEnglish) "Offline" else "ออฟไลน์"
    }
    val diffMin = ((nowMs - lastSeenMs).coerceAtLeast(0L)) / 60_000L
    val diffHours = diffMin / 60L
    val diffDays = diffHours / 24L
    return when {
        diffMin < 2L -> if (isEnglish) "Offline • Just now" else "ออฟไลน์ • เมื่อสักครู่"
        diffMin < 60L -> if (isEnglish) "Offline • ${diffMin}m ago" else "ออฟไลน์ • $diffMin นาทีที่แล้ว"
        diffHours < 24L -> if (isEnglish) "Offline • ${diffHours}h ago" else "ออฟไลน์ • $diffHours ชั่วโมงที่แล้ว"
        diffDays < 7L -> if (isEnglish) "Offline • ${diffDays}d ago" else "ออฟไลน์ • $diffDays วันที่แล้ว"
        else -> {
            val formatted = SimpleDateFormat("d MMM HH:mm", Locale.getDefault()).format(Date(lastSeenMs))
            if (isEnglish) "Offline • $formatted" else "ออฟไลน์ • $formatted"
        }
    }
}

internal fun formatCoPlayDuration(totalSeconds: Long, isEnglish: Boolean): String {
    if (totalSeconds <= 0L) return if (isEnglish) "0m" else "0 นาที"
    val mins = totalSeconds / 60L
    val hours = mins / 60L
    val remMins = mins % 60L
    return when {
        hours > 0L -> if (isEnglish) "${hours}h ${remMins}m" else "$hours ชม. $remMins นาที"
        mins > 0L -> if (isEnglish) "${mins}m" else "$mins นาที"
        else -> if (isEnglish) "<1m" else "<1 นาที"
    }
}

internal fun formatConnectedDate(epochMs: Long, isEnglish: Boolean): String {
    if (epochMs <= 0L) return if (isEnglish) "Recently" else "เมื่อเร็วๆ นี้"
    val locale = if (isEnglish) Locale.US else Locale("th", "TH")
    return SimpleDateFormat("d MMM yyyy", locale).format(Date(epochMs))
}

internal fun formatInviteExpiryRemaining(
    expiresAtMs: Long,
    nowMs: Long = System.currentTimeMillis(),
    isEnglish: Boolean,
): String {
    val remainingSec = ((expiresAtMs - nowMs) / 1000L).coerceAtLeast(0L)
    if (remainingSec == 0L) return if (isEnglish) "Expired" else "หมดอายุแล้ว"
    val mins = (remainingSec / 60L).coerceAtLeast(1L)
    return if (isEnglish) "Expires in ${mins}m" else "หมดอายุใน $mins นาที"
}

internal fun generateQrCodeBitmap(
    payload: String,
    sizePx: Int = 512,
    foregroundColor: Int = android.graphics.Color.parseColor("#1D1929"),
    backgroundColor: Int = android.graphics.Color.WHITE,
): ImageBitmap? {
    if (payload.isBlank()) return null
    return runCatching {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix.get(x, y)) foregroundColor else backgroundColor
            }
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        bitmap.asImageBitmap()
    }.getOrNull()
}
