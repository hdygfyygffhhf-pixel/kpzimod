package com.example.kpzi.ui.coop

import android.content.Intent
import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.kpzi.coop.CoopConfig
import com.example.kpzi.coop.CoopDiagnostics
import com.example.kpzi.coop.CoopFarm
import com.example.kpzi.coop.CoopFarmTypes
import com.example.kpzi.coop.CoopPlayer
import com.example.kpzi.coop.CoopRecent
import com.example.kpzi.coop.CoopRoom
import com.example.kpzi.coop.CoopSaves
import com.example.kpzi.coop.CoopScreen
import com.example.kpzi.coop.CoopTags
import com.example.kpzi.coop.CoopUiState
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.LocalKpziColors
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

/** Everything the co-op pages can ask the app to do. */
class CoopActions(
    val back: () -> Unit,
    val go: (CoopScreen) -> Unit,
    val openRecent: (CoopRecent) -> Unit,
    val forgetRecent: (String) -> Unit,
    val setPlayerName: (String) -> Unit,
    val selectFarm: (String) -> Unit,
    val setMaxPlayers: (Int) -> Unit,
    val createRoom: () -> Unit,
    val setCode: (String) -> Unit,
    val setReady: (Boolean) -> Unit,
    val startGame: () -> Unit,
    val leave: () -> Unit,
    val clearError: () -> Unit,
    val openGame: () -> Unit,
    val toggleSearch: () -> Unit,
    val toggleFilter: () -> Unit,
    val setQuery: (String) -> Unit,
    val setTagFilter: (String?) -> Unit,
    val setSpaceOnly: (Boolean) -> Unit,
    val clearFilters: () -> Unit,
    val joinPublic: (CoopRoom) -> Unit,
    val setRoomName: (String) -> Unit,
    val setTagInput: (String?) -> Unit,
    val setPublic: (Boolean) -> Unit,
    val toggleDiagnostics: () -> Unit,
    val refreshDiagnostics: () -> Unit,
    val sendLog: () -> Unit,
    val setPin: (String) -> Unit,
    val submitJoin: () -> Unit,
    val setCreatePin: (String) -> Unit,
    val regeneratePin: () -> Unit,
    val deleteFarm: (String) -> Unit = {},
    val selectNewFarm: () -> Unit = {},
    val setRoomChat: (Boolean) -> Unit = {},
    val setRoomVoice: (Boolean) -> Unit = {},
    val refreshBrowser: () -> Unit = {},
    val modControls: RoomModActions? = null,
    val openFriends: (() -> Unit)? = null,
)

// ------------------------------------------------------------------ look
private const val COOP_SCALE = 0.8f
private val CardShape = RoundedCornerShape(24.dp)
private val ThumbShape = RoundedCornerShape(18.dp)

@Composable
private fun isDark() = MaterialTheme.colorScheme.background.luminance() < 0.4f

/** Pastel chip colours for the fixed room tags (bg, fg). */
@Composable
private fun tagColors(tag: String): Pair<Color, Color> {
    val light = when (tag) {
        "coop" -> Color(0xFFE2F2D8) to Color(0xFF2E6B1E)
        "chill" -> Color(0xFFEDE5FB) to Color(0xFF6A43B5)
        "coop_en" -> Color(0xFFFCE3E7) to Color(0xFFB8334E)
        "decor" -> Color(0xFFE1ECFB) to Color(0xFF2D5FA8)
        "chat" -> Color(0xFFDDF0F9) to Color(0xFF1F6F92)
        "quest" -> Color(0xFFFBF0CC) to Color(0xFF85600B)
        else -> Color(0xFFEDEDED) to Color(0xFF555555)
    }
    return if (isDark()) light.second.copy(alpha = 0.22f) to lerpLight(light.second) else light
}

private fun lerpLight(c: Color) = Color(
    red = c.red + (1f - c.red) * 0.55f, green = c.green + (1f - c.green) * 0.55f, blue = c.blue + (1f - c.blue) * 0.55f,
)

@DrawableRes
fun farmThumb(type: String?, seed: String = ""): Int = when (type ?: CoopFarmTypes.keys.elementAt((seed.hashCode() and 0x7fffffff) % CoopFarmTypes.keys.size)) {
    "riverland" -> R.drawable.coop_farm_riverland
    "forest" -> R.drawable.coop_farm_forest
    "hilltop" -> R.drawable.coop_farm_hilltop
    "wilderness" -> R.drawable.coop_farm_wilderness
    "four_corners" -> R.drawable.coop_farm_four_corners
    "beach" -> R.drawable.coop_farm_beach
    "meadowlands" -> R.drawable.coop_farm_meadowlands
    else -> R.drawable.coop_farm_standard
}

private val greyscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
private fun FarmThumb(type: String?, seed: String, size: Int, dim: Boolean = false) {
    Image(
        painter = painterResource(farmThumb(type, seed)),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        colorFilter = if (dim) greyscale else null,
        modifier = Modifier.size(size.dp).clip(ThumbShape).alpha(if (dim) 0.6f else 1f),
    )
}

@Composable
private fun WhiteCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .shadow(if (isDark()) 0.dp else 10.dp, CardShape, ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = .10f), spotColor = MaterialTheme.colorScheme.primary.copy(alpha = .16f))
            .background(MaterialTheme.colorScheme.surface, CardShape)
            .then(if (isDark()) Modifier.border(0.8.dp, LocalKpziColors.current.border, CardShape) else Modifier)
            .clip(CardShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content,
    )
}

@Composable
private fun RoundIconButton(icon: ImageVector, label: String, filled: Boolean = false, active: Boolean = false, tag: String = "", onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(46.dp)
            .shadow(if (filled || isDark()) 0.dp else 6.dp, CircleShape, ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = .10f), spotColor = MaterialTheme.colorScheme.primary.copy(alpha = .16f))
            .background(if (filled) primary else if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface, CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = label, tint = if (filled) MaterialTheme.colorScheme.onPrimary else primary, modifier = Modifier.size(if (filled) 26.dp else 22.dp)) }
}

@Composable
private fun PillButton(
    text: String,
    icon: ImageVector? = Icons.Rounded.SportsEsports,
    enabled: Boolean = true,
    busy: Boolean = false,
    modifier: Modifier = Modifier,
    tag: String = "",
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !busy,
        shape = RoundedCornerShape(50),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            disabledContainerColor = LocalKpziColors.current.mutedText.copy(alpha = 0.18f),
            disabledContentColor = LocalKpziColors.current.mutedText,
        ),
        modifier = modifier.heightIn(min = 50.dp).testTag(tag),
    ) {
        if (busy) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
        else {
            if (icon != null) { Icon(icon, null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(6.dp)) }
            Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
        }
    }
}

@Composable
private fun TagChip(tag: String, selected: Boolean = true, onClick: (() -> Unit)? = null) {
    val (bg, fg) = tagColors(tag)
    val label = CoopTags.labels[tag] ?: tag
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) bg else Color.Transparent)
            .border(if (selected) 0.dp else 1.dp, if (selected) Color.Transparent else LocalKpziColors.current.border, RoundedCornerShape(50))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick).heightIn(min = 36.dp) else Modifier)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (selected) fg else LocalKpziColors.current.mutedText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun StatusChip(text: String, bg: Color, fg: Color) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

// ------------------------------------------------------------------ root
/**
 * "เล่นด้วยกัน" — full-screen tab: public room browser, create room (pick farm), lobby, enter code, connecting.
 * Every list is live from the room server and the game's save folder; nothing is mocked.
 */
@Composable
fun PlayTogetherScreen(
    state: CoopUiState,
    gameLine: String,
    actions: CoopActions,
    modifier: Modifier = Modifier,
    installedGameVersion: String? = null,
    onInviteFriends: (() -> Unit)? = null,
) {
    if (state.screen == CoopScreen.HOME && !state.diagOpen) {
        MultiplayerBrowser(state, actions, installedGameVersion, modifier.testTag("coop_screen"))
        return
    }
    if (state.screen == CoopScreen.CHECK_MODS) {
        actions.modControls?.let { RequiredModsScreen(state.modReview, state.busy, state.error, actions.back, it, modifier) }
        return
    }
    // 1.0.8: whole page at ~80% scale (dp and sp), denser and smaller than 1.0.7
    val base = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(base.density * COOP_SCALE, base.fontScale),
    ) {
    Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground, modifier = modifier.fillMaxSize().testTag("coop_screen")) {
        when (state.screen) {
            CoopScreen.HOME -> SubPage("ตรวจสอบมอด Co-op", gameLine, state, actions, onBack = actions.toggleDiagnostics) { DiagnosticsCard(state, actions, forceOpen = true) }
            CoopScreen.PICK_FARM -> SubPage("สร้างห้อง", "เลือกฟาร์มที่จะเปิดให้เพื่อนเข้า", state, actions) { PickFarmContent(state, actions) }
            CoopScreen.LOBBY -> SubPage(state.active?.roomName ?: "ห้องรอ", "ห้องรอ · รหัส ${state.active?.ticket?.code ?: ""}", state, actions) { LobbyContent(state, actions, onInviteFriends) }
            CoopScreen.ENTER_CODE -> SubPage("ใส่รหัสห้อง", "เข้าห้องของเพื่อนด้วยรหัส 6 หลัก", state, actions) { EnterCodeContent(state, actions) }
            CoopScreen.CHECK_MODS -> Unit // Rendered above at normal density.
            CoopScreen.CONNECTING -> SubPage("กำลังเชื่อมต่อ", state.active?.let { "ห้อง #${it.ticket.code}" } ?: "", state, actions) { ConnectingContent(state, actions) }
        }
    }
    }
}

@Composable
private fun SubPage(title: String, subtitle: String, state: CoopUiState, actions: CoopActions, onBack: () -> Unit = actions.back, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "ย้อนกลับ", tag = "coop_back", onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) Text(subtitle, fontSize = 13.sp, color = LocalKpziColors.current.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            state.error?.let { ErrorStrip(it, actions.clearError) }
            content()
        }
    }
}

@Composable
internal fun ErrorStrip(text: String, onDismiss: () -> Unit) {
    val ext = LocalKpziColors.current
    Surface(color = ext.errorContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().testTag("coop_error")) {
        Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.ErrorOutline, null, tint = ext.error, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, color = ext.error, fontSize = 13.sp, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
            IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "ปิดข้อความ", tint = ext.error, modifier = Modifier.size(18.dp)) }
        }
    }
}

@Composable
private fun PeopleCount(players: Int, max: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Groups, null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(5.dp))
        Text("$players / $max", color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun RecentCard(r: CoopRecent, live: CoopRoom?, loading: Boolean, actions: CoopActions) {
    val ext = LocalKpziColors.current
    val closed = live == null && !loading || live?.isClosed == true
    val full = live?.isFull == true && r.role != "host"
    val clickable = live != null && !closed && !full
    WhiteCard(onClick = if (clickable) ({ actions.openRecent(r) }) else null, modifier = Modifier.testTag("coop_recent_${r.code}")) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            FarmThumb(live?.farmType, r.code, 56, dim = closed || full)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(r.roomName.ifBlank { "ห้อง ${r.code}" }, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (closed || full) ext.mutedText else MaterialTheme.colorScheme.onSurface)
                Text((if (r.role == "host") "คุณเป็นโฮสต์" else "เพื่อนเป็นโฮสต์") + " · #${r.code}", fontSize = 12.sp, color = ext.mutedText)
            }
            when {
                live == null && loading -> CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                closed -> {
                    StatusChip("ปิดแล้ว", ext.mutedText.copy(alpha = 0.14f), ext.mutedText)
                    IconButton(onClick = { actions.forgetRecent(r.code) }) { Icon(Icons.Rounded.Close, contentDescription = "ลบออกจากรายการ", tint = ext.mutedText, modifier = Modifier.size(18.dp)) }
                }
                live!!.isFull -> { PeopleCount(live.players, live.maxPlayers, ext.mutedText); Spacer(Modifier.width(6.dp)); StatusChip("เต็ม", ext.warningContainer, ext.warning) }
                else -> PeopleCount(live.players, live.maxPlayers, ext.success)
            }
        }
    }
}

@Composable
internal fun NameDialog(current: String, onDone: (String?) -> Unit) {
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        title = { Text("ชื่อที่เพื่อนเห็น") },
        text = { OutlinedTextField(value = text, onValueChange = { text = it.take(CoopConfig.PLAYER_NAME_MAX * 2) }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onDone(text) }, enabled = text.isNotBlank()) { Text("บันทึก") } },
        dismissButton = { TextButton(onClick = { onDone(null) }) { Text("ยกเลิก") } },
    )
}

// ------------------------------------------------------------------ diagnostics
@Composable
private fun DiagnosticsCard(state: CoopUiState, actions: CoopActions, forceOpen: Boolean = false) {
    val ext = LocalKpziColors.current
    val d = state.diag
    WhiteCard(modifier = Modifier.testTag("coop_diag")) {
        Row(Modifier.fillMaxWidth().clickable(onClick = actions.toggleDiagnostics).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.BugReport, null, tint = ext.mutedText, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("ตรวจสอบมอด Co-op", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(diagSummary(d), fontSize = 12.sp, color = if (d?.modLoadedInLog == false) ext.warning else ext.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = ext.mutedText)
        }
        if (state.diagOpen || forceOpen) {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = actions.refreshDiagnostics, shape = RoundedCornerShape(50), modifier = Modifier.heightIn(min = 44.dp)) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("ตรวจใหม่", fontSize = 13.sp)
                    }
                    PillButton("ส่ง log", icon = Icons.Rounded.Share, busy = state.logSending, tag = "coop_send_log", onClick = actions.sendLog)
                }
                state.logResult?.let { Text(it, fontSize = 12.sp, color = if (it.startsWith("ส่งแล้ว")) ext.success else ext.error, modifier = Modifier.testTag("coop_log_result")) }
                if (d == null) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else {
                    DiagRow(d.modVersion != null, "มอด Kpzi Co-op ในโฟลเดอร์ Mods", d.modVersion?.let { "v$it" } ?: "ยังไม่ติดตั้ง")
                    DiagRow(d.smapiLogFound, "SMAPI log (ErrorLogs/SMAPI-latest.txt)", if (d.smapiLogFound) (d.smapiVersion?.let { "SMAPI $it · " } ?: "") + fmtTime(d.smapiLogTime) else "ยังไม่มี — เปิดเกมผ่าน Kpzi ก่อน")
                    DiagRow(d.modLoadedInLog == true, "SMAPI โหลดมอดแล้ว", when (d.modLoadedInLog) { true -> "โหลดแล้ว"; false -> d.modFailReason ?: "ไม่พบในรอบล่าสุด"; null -> "ยังไม่รู้" })
                    DiagRow(d.coopUnlocked, "ปลดล็อกปุ่ม Co-op", if (d.coopUnlocked) "แล้ว" else "ยัง")
                    DiagRow(d.statusError == null && d.statusState != null, "สถานะล่าสุดจากมอด",
                        (d.statusState?.let { statusTh(it) } ?: "ยังไม่มี") + (d.statusError?.let { " · $it" } ?: "") + (d.statusTime?.let { " · " + fmtTime(it) } ?: ""))
                    if (d.sessionPending) Text("มีคำขอเข้าห้องรออยู่ เกมจะต่อห้องให้เมื่อถึงหน้าแรกของเกม", fontSize = 12.sp, color = ext.info)
                }
                Text("ส่งเฉพาะ SMAPI log และสถานะมอด ไม่ส่งเซฟหรือรหัสผ่าน", fontSize = 11.sp, color = ext.mutedText)
            }
        }
    }
}

private fun diagSummary(d: CoopDiagnostics?): String = when {
    d == null -> "แตะเพื่อตรวจว่าเกมโหลดมอดหรือยัง"
    d.modVersion == null -> "ยังไม่ได้ติดตั้งมอด"
    d.modLoadedInLog == true -> "มอด v${d.modVersion} โหลดในเกมแล้ว" + (d.statusState?.let { " · " + statusTh(it) } ?: "")
    d.modLoadedInLog == false -> "เกมรอบล่าสุดไม่ได้โหลดมอด แตะเพื่อดู/ส่ง log"
    else -> "ติดตั้งมอด v${d.modVersion} แล้ว · ยังไม่ได้เปิดเกม"
}

private fun statusTh(s: String): String = when {
    s == "loaded" -> "โหลดมอดแล้ว"
    s == "ready_no_request" -> "พร้อม (ไม่มีคำขอห้อง)"
    s == "request_found" -> "พบคำขอห้อง"
    s == "host_creating_farm" -> "กำลังตั้งค่าฟาร์มใหม่"
    s == "host_loading" -> "กำลังโหลดฟาร์มเป็นโฮสต์"
    s == "host_farm_loaded" -> "โหลดฟาร์มแล้ว"
    s == "hosting" || s.startsWith("hosting:") -> "เปิดห้องในเกมแล้ว" + s.substringAfter(':', "").let { if (it.isNotEmpty()) " ($it)" else "" }
    s == "waiting_host" -> "รอโฮสต์เปิดฟาร์ม"
    s == "joining" || s.startsWith("client:") -> "กำลังเข้าฟาร์มโฮสต์"
    s == "joined_farm" -> "เข้าฟาร์มแล้ว"
    s == "error" -> "ผิดพลาด"
    s.startsWith("stopped:") -> "หยุดแล้ว (${s.substringAfter(':')})"
    else -> s
}

private fun fmtTime(t: Long?): String = t?.let { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it)) } ?: ""

@Composable
private fun DiagRow(ok: Boolean, label: String, value: String) {
    val ext = LocalKpziColors.current
    Row(verticalAlignment = Alignment.Top) {
        Icon(if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning, null, tint = if (ok) ext.success else ext.warning, modifier = Modifier.size(16.dp).padding(top = 1.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(value, fontSize = 12.sp, color = ext.mutedText)
        }
    }
}

// ------------------------------------------------------------------ 2. create room (pick farm)
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.PickFarmContent(state: CoopUiState, actions: CoopActions) {
    val ext = LocalKpziColors.current
    val farms = state.farms
    if (farms == null) {
        Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(26.dp)) }
        return
    }
    val newFarm = state.creatingFarm || farms.isEmpty()
    SectionTitle("เลือกฟาร์ม")
    WhiteCard(onClick = actions.selectNewFarm, modifier = Modifier.testTag("coop_new_farm")) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("สร้างฟาร์มใหม่", fontWeight = FontWeight.Bold)
                Text("สร้างห้องได้เลย แล้วตั้งค่าฟาร์มในเกมตอนกดเริ่มเล่น", fontSize = 12.sp, color = ext.mutedText)
            }
            if (newFarm) androidx.compose.material3.RadioButton(selected = true, onClick = null)
        }
    }
    var pendingDelete by remember { mutableStateOf<CoopFarm?>(null) }
    farms.forEach { f -> FarmCard(f, f.slot == state.selectedSlot, deleting = state.deletingSlot == f.slot, onDelete = { pendingDelete = f }) { actions.selectFarm(f.slot) } }
    pendingDelete?.let { f ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("ลบฟาร์ม?") },
            text = { Text("ลบฟาร์ม \"${f.farmName}\" ? ลบแล้วกู้คืนไม่ได้ และจะหายจากในเกมด้วย", modifier = Modifier.testTag("coop_delete_text")) },
            confirmButton = { TextButton(onClick = { pendingDelete = null; actions.deleteFarm(f.slot) }, modifier = Modifier.testTag("coop_delete_confirm")) { Text("ลบ", color = ext.error, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("ยกเลิก") } },
        )
    }
    val farm = if (newFarm) null else farms.firstOrNull { it.slot == state.selectedSlot }

    SectionTitle("ชื่อห้อง")
    WhiteCard {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            BasicTextField(
                value = state.roomNameInput, onValueChange = actions.setRoomName, singleLine = true,
                textStyle = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.fillMaxWidth().testTag("coop_room_name"),
                decorationBox = { inner -> Box { if (state.roomNameInput.isEmpty()) Text(farm?.farmName ?: "ชื่อห้อง", fontSize = 17.sp, color = ext.mutedText); inner() } },
            )
            Spacer(Modifier.height(4.dp))
            Text("ใส่อีโมจิได้ 🌻🐔 · ${graphemeCount(state.roomNameInput)}/${CoopConfig.ROOM_NAME_MAX}", fontSize = 12.sp, color = ext.mutedText)
        }
    }

    SectionTitle("แท็กห้อง (ไม่บังคับ)")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CoopTags.keys.forEach { t -> TagChip(t, selected = state.tagInput == t, onClick = { actions.setTagInput(t) }) }
    }

    SectionTitle("จำนวนผู้เล่นสูงสุด")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (2..CoopConfig.MAX_PLAYERS).forEach { n ->
            val sel = n == state.maxPlayers
            Box(
                Modifier.size(44.dp, 46.dp).testTag("coop_capacity_$n")
                    .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
                    .border(1.dp, if (sel) MaterialTheme.colorScheme.primary else ext.border, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp)).clickable { actions.setMaxPlayers(n) },
                contentAlignment = Alignment.Center,
            ) { Text("$n", color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold) }
        }
    }
    if (newFarm) {
        Text("ฟาร์มใหม่จะหาพื้นที่วางกระท่อม ${state.maxPlayers - 1} หลังให้เพื่อน",
            fontSize = 12.sp, color = ext.mutedText)
    } else if (farm != null && farm.cabins < state.maxPlayers - 1) {
        Text(
            if (farm.cabins == 0) "ฟาร์มนี้ยังไม่มีกระท่อม เพื่อนจะเข้าไม่ได้ — สร้างกระท่อมที่ร้านโรบินก่อน"
            else "มีกระท่อม ${farm.cabins} หลัง เพื่อนเข้าได้ ${farm.cabins} คน (สร้างเพิ่มที่ร้านโรบิน)",
            fontSize = 12.sp, color = ext.warning,
        )
    }

    WhiteCard {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Public, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("ประเภทห้อง: สาธารณะ / ส่วนตัว", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(if (state.isPublic) "สาธารณะ: ทุกคนเห็นและกดเข้าร่วมได้" else "ส่วนตัว: ไม่ขึ้นในรายการ ต้องค้นหาไอดีห้อง + PIN", fontSize = 12.sp, color = ext.mutedText)
            }
            Switch(checked = state.isPublic, onCheckedChange = actions.setPublic, modifier = Modifier.testTag("coop_public"))
        }
    }
    if (!state.isPublic) WhiteCard {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("PIN 6 หลักของห้องส่วนตัว", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = actions.regeneratePin) { Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("สุ่มใหม่", fontSize = 13.sp) }
            }
            BasicTextField(
                value = state.createPin, onValueChange = actions.setCreatePin, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                textStyle = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, letterSpacing = 6.sp, color = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp).testTag("coop_create_pin"),
            )
            Text("เพื่อนต้องค้นหาไอดีห้องแล้วใส่ PIN นี้ถึงจะเข้าได้ ห้องจะไม่โผล่ในรายการสาธารณะ", fontSize = 12.sp, color = ext.mutedText)
        }
    }
    SectionTitle("การสื่อสารในห้อง")
    WhiteCard {
        Column(Modifier.padding(horizontal = 14.dp)) {
            CoopCommsSwitch("แชท", "ให้สมาชิกพิมพ์คุยกันในห้อง", state.createChatEnabled, "coop_allow_chat", actions.setRoomChat)
            CoopCommsSwitch("ช่องเสียง", "ให้สมาชิกเปิดไมค์และฟังเพื่อนตอนเล่น", state.createVoiceEnabled, "coop_allow_voice", actions.setRoomVoice)
        }
    }
    actions.modControls?.let { RoomModSetup(state.modDraft, state.modError, it) }
    PillButton("สร้างห้อง", icon = Icons.Rounded.Add, enabled = (newFarm || farm != null) && (state.isPublic || state.createPin.length == 6), busy = state.busy, modifier = Modifier.fillMaxWidth().height(54.dp), tag = "coop_create_room", onClick = actions.createRoom)
}

private fun graphemeCount(s: String): Int {
    val b = java.text.BreakIterator.getCharacterInstance(); b.setText(s)
    var n = 0; while (b.next() != java.text.BreakIterator.DONE) n++
    return n
}

@Composable
private fun SectionTitle(text: String) = Text(text, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 4.dp))

@Composable
private fun FarmCard(f: CoopFarm, selected: Boolean, deleting: Boolean = false, onDelete: () -> Unit = {}, onClick: () -> Unit) {
    val ext = LocalKpziColors.current
    val primary = MaterialTheme.colorScheme.primary
    WhiteCard(onClick = onClick, modifier = Modifier.then(if (selected) Modifier.border(2.dp, primary, CardShape) else Modifier).testTag("coop_farm_${f.slot}")) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            FarmThumb(f.farmType, f.slot, 64)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("ฟาร์ม ${f.farmName}", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${f.farmerName} · ปี ${f.year} ${CoopSaves.seasonTh(f.season)} วันที่ ${f.day}", fontSize = 12.sp, color = ext.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${CoopFarmTypes.labels[f.farmType] ?: ""} · กระท่อม ${f.cabins} หลัง", fontSize = 12.sp, color = ext.mutedText, maxLines = 1)
            }
            Icon(Icons.Rounded.CheckCircle, null, tint = if (selected) primary else ext.border, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(2.dp))
            if (deleting) Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) }
            else IconButton(onClick = onDelete, modifier = Modifier.size(44.dp).testTag("coop_delete_${f.slot}")) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "ลบฟาร์ม ${f.farmName}", tint = ext.error, modifier = Modifier.size(22.dp))
            }
        }
    }
}

// ------------------------------------------------------------------ 3. lobby
@Composable
private fun ColumnScope.LobbyContent(state: CoopUiState, actions: CoopActions, onInviteFriends: (() -> Unit)?) {
    val ext = LocalKpziColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val active = state.active ?: return
    val code = active.ticket.code
    val room = state.lobby?.room ?: active.ticket.room
    val isHost = active.role == "host"
    var showQr by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1500); copied = false } }

    WhiteCard {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            FarmThumb(room.farmType, code, 76)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(room.roomName ?: active.roomName, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                PeopleCount(room.players, room.maxPlayers, if (room.isFull) ext.warning else ext.success)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    room.tag?.let { TagChip(it) }
                    StatusChip(if (room.isPublic) "สาธารณะ" else "ส่วนตัว", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), RoundedCornerShape(18.dp)).padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("รหัสห้อง", fontSize = 12.sp, color = ext.mutedText)
                    Text(code.chunked(3).joinToString(" "), fontFamily = FontFamily.Monospace, fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, modifier = Modifier.testTag("coop_lobby_code"))
                }
            }
            active.ticket.pin?.let { pin ->
                Row(Modifier.fillMaxWidth().padding(top = 8.dp).background(MaterialTheme.colorScheme.background, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) { Text("PIN ห้องส่วนตัว", fontSize = 11.sp, color = ext.mutedText); Text(pin, fontFamily = FontFamily.Monospace, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp, modifier = Modifier.testTag("coop_lobby_pin")) }
                    TextButton(onClick = { clipboard.setText(AnnotatedString(pin)) }) { Text("คัดลอก", fontSize = 12.sp) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                SmallAction(Icons.Rounded.ContentCopy, if (copied) "คัดลอกแล้ว" else "คัดลอก") { clipboard.setText(AnnotatedString(code)); copied = true }
                SmallAction(Icons.Rounded.Share, "แชร์") {
                    val text = "มาเล่น Stardew ด้วยกัน! ห้อง ${active.roomName}\nรหัสห้อง: $code" + (active.ticket.pin?.let { "\nPIN: $it" } ?: "") + "\nเปิด Kpzi Mod Manager → เล่นด้วยกัน → ค้นหาไอดีห้อง"
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "แชร์รหัสห้อง"))
                }
                SmallAction(Icons.Rounded.QrCode2, if (showQr) "ซ่อน QR" else "QR") { showQr = !showQr }
            }
            LobbyInviteButton(isHost, enabled = !state.busy && !room.isFull && !room.isClosed, onInvite = onInviteFriends)
            if (showQr) {
                val bmp = remember(code) { qrBitmap(CoopConfig.JOIN_PAGE + code, 360) }
                Image(bmp.asImageBitmap(), contentDescription = "QR รหัสห้อง $code", modifier = Modifier.size(150.dp).background(Color.White, RoundedCornerShape(12.dp)).padding(8.dp))
                Text("ให้เพื่อนสแกนด้วยกล้อง แล้วกดคัดลอกรหัส", fontSize = 12.sp, color = ext.mutedText)
            }
        }
    }

    if (room.chatEnabled || room.voiceEnabled) {
        CoopRoomComms(ticket = active.ticket, chatEnabled = room.chatEnabled, voiceEnabled = room.voiceEnabled)
    }

    SectionTitle("ผู้เล่น")
    WhiteCard {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            val players = state.lobby?.players
            if (players == null) Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) }
            else {
                players.forEach { PlayerRow(it, it.id == state.lobby.youId) }
                if (players.size < 2) Text(if (isHost) "รอเพื่อนกดเข้าร่วมหรือใส่รหัส…" else "รอโฮสต์…", fontSize = 13.sp, color = ext.mutedText, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
    }
    if (isHost) {
        // everyone who joined must press "พร้อม" first (the relay enforces the same rule)
        val friends = state.lobby?.players?.filter { !it.isHost }.orEmpty()
        val total = friends.size + 1
        val readyCount = 1 + friends.count { it.ready }
        val waitingForFriends = !room.started && readyCount < total
        PillButton(
            if (room.started) "เปิดฟาร์มอีกครั้ง" else "เริ่มเล่น",
            enabled = state.lobby != null && !waitingForFriends,
            modifier = Modifier.fillMaxWidth().height(54.dp), tag = "coop_start", onClick = actions.startGame,
        )
        if (waitingForFriends) Text("รอเพื่อนกดพร้อม ($readyCount/$total)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ext.warning, modifier = Modifier.testTag("coop_start_hint"))
        Text(
            if (active.newFarm && active.saveSlot == null) "เกมจะเปิดหน้าตั้งค่าฟาร์ม Co-op ให้ เมื่อเปิดฟาร์มสำเร็จ เพื่อนจะกดเข้าเล่นได้"
            else "เกมจะเปิดฟาร์มให้เอง เมื่อฟาร์มพร้อม เพื่อนในห้องจะตามเข้าเกมได้",
            fontSize = 12.sp, color = ext.mutedText,
        )
    } else {
        val me = state.lobby?.players?.firstOrNull { it.id == state.lobby.youId }
        val ready = me?.ready == true
        Button(
            onClick = { actions.setReady(!ready) },
            shape = RoundedCornerShape(50),
            colors = if (ready) ButtonDefaults.buttonColors(containerColor = ext.successContainer, contentColor = ext.success) else ButtonDefaults.buttonColors(),
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("coop_ready"),
        ) { Text(if (ready) "พร้อมแล้ว ✓ (แตะเพื่อยกเลิก)" else "พร้อม", fontWeight = FontWeight.Bold) }
        if (room.canEnterFarm) PillButton("เข้าฟาร์มของโฮสต์", modifier = Modifier.fillMaxWidth().height(50.dp), tag = "coop_join_game", onClick = actions.startGame)
        Text(
            when {
                room.canEnterFarm -> "ฟาร์มพร้อมแล้ว กำลังพาเข้าเกม…"
                room.started -> "โฮสต์กำลังเปิดฟาร์ม แอปจะพาเข้าเกมเมื่อฟาร์มพร้อม"
                else -> "เมื่อโฮสต์เปิดฟาร์มแล้ว เกมจะพาคุณตามเข้าไปเอง"
            }, fontSize = 12.sp, color = ext.mutedText)
    }
    TextButton(onClick = { confirmLeave = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
        Text(if (isHost) "ปิดห้อง" else "ออกจากห้อง", color = ext.error, fontWeight = FontWeight.SemiBold)
    }
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(if (isHost) "ปิดห้องนี้?" else "ออกจากห้อง?") },
            text = { Text(if (isHost) "เพื่อนทุกคนจะหลุดออกจากฟาร์ม และรหัส $code จะใช้ไม่ได้อีก" else "ถ้าจะกลับเข้าห้องนี้ต้องกดเข้าร่วมหรือใส่รหัสใหม่") },
            confirmButton = { TextButton(onClick = { confirmLeave = false; actions.leave() }) { Text(if (isHost) "ปิดห้อง" else "ออก", color = ext.error) } },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("ยกเลิก") } },
        )
    }
}

@Composable
internal fun LobbyInviteButton(isHost: Boolean, enabled: Boolean, onInvite: (() -> Unit)?) {
    if (!isHost || onInvite == null) return

    Button(
        onClick = onInvite,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 5.dp).testTag("coop_lobby_invite_friends"),
    ) {
        Icon(Icons.Rounded.PersonAdd, null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(7.dp))
        Text(tr("เชิญเพื่อน", "Invite friends"), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SmallAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 44.dp)) {
        Icon(icon, null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 13.sp)
    }
}

@Composable
private fun PlayerRow(p: CoopPlayer, isMe: Boolean) {
    val ext = LocalKpziColors.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Text(p.name.take(1), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(10.dp))
        if (p.isHost) { Icon(Icons.Rounded.Star, contentDescription = "โฮสต์", tint = ext.accent, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)) }
        Text(p.name + if (isMe) " (คุณ)" else "", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        when {
            p.inGame -> StatusChip("ในเกม", ext.infoContainer, ext.info)
            p.isHost -> StatusChip("โฮสต์", ext.accentContainer, ext.onAccentContainer)
            !p.online -> StatusChip("ออฟไลน์", ext.mutedText.copy(alpha = 0.12f), ext.mutedText)
            p.ready -> StatusChip("พร้อม", ext.successContainer, ext.success)
            else -> StatusChip("ยังไม่พร้อม", ext.warningContainer, ext.warning)
        }
    }
}

internal fun qrBitmap(text: String, size: Int, quietZone: Int = 1): Bitmap {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to quietZone))
    val pixels = IntArray(size * size) { i -> if (matrix.get(i % size, i / size)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}

// ------------------------------------------------------------------ 4. enter code
@Composable
private fun ColumnScope.EnterCodeContent(state: CoopUiState, actions: CoopActions) {
    val ext = LocalKpziColors.current
    val clipboard = LocalClipboardManager.current
    val clipCode = remember(state.codeInput) { Regex("(?<!\\d)\\d{6}(?!\\d)").find(clipboard.getText()?.text.orEmpty())?.value }
    WhiteCard {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(64.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Key, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            }
            Text("ใส่ไอดีห้อง 6 หลักที่เพื่อนส่งมา (ถ้าห้องมี PIN จะมีช่องให้ใส่เพิ่ม)", fontSize = 14.sp, color = ext.mutedText, textAlign = TextAlign.Center)
            BasicTextField(
                value = state.codeInput,
                onValueChange = actions.setCode,
                enabled = !state.busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("coop_code_field"),
                decorationBox = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
                        repeat(6) { i ->
                            val ch = state.codeInput.getOrNull(i)?.toString() ?: ""
                            val focused = i == state.codeInput.length
                            Box(
                                Modifier.size(width = 44.dp, height = 56.dp)
                                    .background(MaterialTheme.colorScheme.background, RoundedCornerShape(14.dp))
                                    .border(if (focused) 2.dp else 1.dp, if (focused) MaterialTheme.colorScheme.primary else ext.border, RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center,
                            ) { Text(ch, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center) }
                        }
                    }
                },
            )
            if (state.busy) Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(8.dp)); Text("กำลังหาห้อง…", fontSize = 13.sp)
            }
        }
    }
    if (state.pinNeeded) {
        WhiteCard {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("ห้องนี้ต้องใส่ PIN", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                BasicTextField(
                    value = state.pinInput, onValueChange = actions.setPin, singleLine = true, enabled = !state.busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    textStyle = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, letterSpacing = 8.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background, RoundedCornerShape(14.dp)).border(1.dp, ext.border, RoundedCornerShape(14.dp)).padding(vertical = 12.dp).testTag("coop_pin_field"),
                )
                PillButton("เข้าห้อง", enabled = state.codeInput.length == 6 && state.pinInput.length == 6, busy = state.busy, modifier = Modifier.fillMaxWidth(), tag = "coop_submit_join", onClick = actions.submitJoin)
            }
        }
    }
    if (clipCode != null && clipCode != state.codeInput) {
        PillButton("วางรหัส $clipCode", icon = Icons.Rounded.ContentPaste, modifier = Modifier.fillMaxWidth()) { actions.setCode(clipCode) }
    }
    Text("มี QR? สแกนด้วยกล้องมือถือ → กด \"คัดลอกรหัส\" → กลับมาที่นี่ แล้วกดวางรหัส", fontSize = 12.sp, color = ext.mutedText)
}

// ------------------------------------------------------------------ 5. connecting
@Composable
private fun ColumnScope.ConnectingContent(state: CoopUiState, actions: CoopActions) {
    val ext = LocalKpziColors.current
    val active = state.active
    WhiteCard {
        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FarmThumb(state.lobby?.room?.farmType ?: active?.ticket?.room?.farmType, active?.ticket?.code ?: "", 120)
            if (state.launchFailed == null) CircularProgressIndicator(Modifier.size(30.dp))
            Text(state.launchFailed ?: state.connectingStep, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                color = if (state.launchFailed != null) ext.error else MaterialTheme.colorScheme.onSurface, modifier = Modifier.testTag("coop_connecting_step"))
            if (active != null) Text("ห้อง #${active.ticket.code} · ${active.roomName}", fontSize = 13.sp, color = ext.mutedText)
        }
    }
    WhiteCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("ไม่ต้องกดอะไรในเกม", fontWeight = FontWeight.Bold)
            Text(
                if (active?.role == "host" && active.newFarm) "ตั้งค่าฟาร์มใหม่ในเกม แล้วห้องจะพร้อมให้เพื่อนเข้า"
                else if (active?.role == "host") "เกมจะโหลดฟาร์มของคุณและเปิดห้องให้เพื่อนเอง (ไม่ต้องกด \"โหลด\")"
                else "เกมจะข้ามหน้าแรกและพาเข้าฟาร์มของโฮสต์เอง (ไม่ต้องกด \"เริ่มเกม\" หรือ \"โหลด\")",
                fontSize = 13.sp, color = ext.mutedText,
            )
            Text("ถ้าค้างที่หน้าแรกของเกมนานเกิน 20 วินาที: แตะปุ่ม Co-op ในเกม หรือกลับมาที่แอปแล้วกด \"ตรวจสอบมอด Co-op\" → ส่ง log", fontSize = 12.sp, color = ext.mutedText)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = actions.back, shape = RoundedCornerShape(50), modifier = Modifier.weight(1f).height(50.dp)) { Text("กลับห้องรอ") }
        PillButton("เปิดเกมอีกครั้ง", modifier = Modifier.weight(1f).height(50.dp), onClick = actions.startGame)
    }
    DiagnosticsCard(state, actions)
}


/**
 * Full-screen page shown the moment a game start begins (host pressed start / friend followed the host),
 * until the game takes over the screen. Covers the whole app including the bottom bar.
 */
@Composable
fun CoopLaunchOverlay(state: CoopUiState, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val visible = state.screen == CoopScreen.CONNECTING && state.launchFailed == null && !state.launched
    if (!visible) return
    val ext = LocalKpziColors.current
    val active = state.active
    val host = active?.role == "host"
    val progress by androidx.compose.animation.core.animateFloatAsState(state.launchProgress.coerceIn(0.05f, 1f), label = "coopLaunchProgress")
    Surface(color = MaterialTheme.colorScheme.background, modifier = modifier.fillMaxSize().testTag("coop_launch_overlay")) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            FarmThumb(state.lobby?.room?.farmType ?: active?.ticket?.room?.farmType, active?.ticket?.code ?: "", 132)
            Spacer(Modifier.height(20.dp))
            Text(if (host) "กำลังเปิดฟาร์ม…" else "กำลังเข้าฟาร์ม…", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            if (active != null) Text("ห้อง #${active.ticket.code} · ${active.roomName}", fontSize = 14.sp, color = ext.mutedText, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(24.dp))
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)))
            Spacer(Modifier.height(14.dp))
            Text(state.connectingStep, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.testTag("coop_launch_step"))
            Text(
                if (state.launchWaitingForeground) "แอปอยู่เบื้องหลัง Android จึงเปิดเกมเองไม่ได้ แตะการแจ้งเตือนหรือกลับมาที่แอปนี้"
                else "ไม่ต้องกดอะไร เกมจะเปิดและเข้าฟาร์มให้เอง ครั้งแรกอาจใช้เวลาครึ่งนาทีถึงหนึ่งนาที",
                fontSize = 12.sp, color = ext.mutedText, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
            )
            Spacer(Modifier.height(24.dp))
            TextButton(onClick = onCancel) { Text("ยกเลิก") }
        }
    }
}
