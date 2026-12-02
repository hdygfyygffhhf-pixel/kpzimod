package com.example.kpzi.ui.coop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.kpzi.coop.*
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.LocalKpziColors
import kotlinx.coroutines.CancellationException

class RoomModActions(
    val enable: (Boolean) -> Unit,
    val exact: (Boolean) -> Unit,
    val strict: (Boolean) -> Unit,
    val toggle: (String) -> Unit,
    val all: (Boolean) -> Unit,
    val link: (String, String) -> Unit,
    val recheck: () -> Unit,
    val join: () -> Unit,
    val pickZip: () -> Unit,
    val openMyMods: () -> Unit,
    val resolve: suspend (RoomMod) -> RoomModSource?,
)

private val RoomCardShape = RoundedCornerShape(16.dp)

@Composable
internal fun RoomModSetup(draft: ModRoomDraft, error: String?, actions: RoomModActions) {
    var sourceEditor by remember { mutableStateOf<RoomMod?>(null) }
    RoomPanel {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RoomSwitch(tr("กำหนดมอดสำหรับเข้าร่วมห้อง", "Set required mods for this room"), draft.enabled, actions.enable)
            if (draft.enabled) {
                RoomSwitch(tr("ใช้มอดเวอร์ชันเดียวกับโฮสต์", "Use the host’s mod versions"), draft.exactVersions, actions.exact)
                RoomSwitch(tr("ใช้เฉพาะมอดที่อนุญาต", "Allow only the listed mods"), draft.onlyAllowed, actions.strict)
                Text(tr("เลือกจากมอดของฉัน ระบบจะรวมมอดที่ต้องใช้ร่วมกันให้อัตโนมัติ",
                    "Choose from My Mods. Required dependencies are added automatically."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val mods = draft.installed
                when {
                    draft.failed -> TextButton(onClick = { actions.enable(true) }) {
                        Text(tr("อ่านรายการมอดไม่ได้ ลองอีกครั้ง", "Could not read mods. Try again"))
                    }
                    mods == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    mods.isEmpty() -> Text(tr("ไม่มีมอดในมอดของฉัน", "No mods in My Mods"), style = MaterialTheme.typography.bodySmall)
                    else -> {
                        val enabled = mods.filter { it.isEnabled }
                        val all = enabled.isNotEmpty() && enabled.all { it.uniqueId.lowercase() in draft.ids }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("เลือกแล้ว ${draft.ids.size} รายการ", "${draft.ids.size} selected"),
                                modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                            TextButton(enabled = enabled.isNotEmpty(), onClick = { actions.all(!all) }) {
                                Text(if (all) tr("ล้างที่เลือก", "Clear selection") else tr("เลือกทั้งหมด", "Select all"))
                            }
                        }
                        // Bounded lazy content inside the room form, including on a short landscape screen.
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 276.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            items(mods) { mod ->
                                val checked = mod.uniqueId.lowercase() in draft.ids
                                val roomMod = mod.manifest.asRoomMod(draft.urls[mod.uniqueId.lowercase()])
                                Row(Modifier.fillMaxWidth().toggleable(checked, enabled = mod.isEnabled, role = Role.Checkbox,
                                    onValueChange = { actions.toggle(mod.uniqueId) }), verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked, onCheckedChange = null, enabled = mod.isEnabled, modifier = Modifier.padding(8.dp))
                                    Column(Modifier.weight(1f).padding(vertical = 7.dp)) {
                                        Text(roomMod.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodyMedium)
                                        Text("v${roomMod.version}" + if (mod.isEnabled) "" else tr(" · ปิดใช้งาน", " · Disabled"),
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (checked) IconButton(onClick = { sourceEditor = roomMod }) {
                                        Icon(Icons.Rounded.Link, tr("แก้ลิงก์มอด", "Edit mod link"))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            error?.let { Text(modRuleError(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
    }
    sourceEditor?.let { mod ->
        var input by remember(mod.id) { mutableStateOf(draft.urls[mod.id.lowercase()].orEmpty()) }
        val valid = input.isBlank() || trustedModUrl(input.trim()) != null
        AlertDialog(
            onDismissRequest = { sourceEditor = null },
            title = { Text(tr("ลิงก์ต้นทางของมอด", "Mod source link")) },
            text = {
                Column {
                    Text(mod.name)
                    OutlinedTextField(input, { input = it.take(350) }, label = { Text("https://…") }, singleLine = true,
                        isError = !valid, supportingText = { Text("Nexus Mods, GitHub, ModDrop") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(enabled = valid, onClick = { actions.link(mod.id, input.trim()); sourceEditor = null }) {
                    Text(tr("บันทึก", "Save"))
                }
            },
            dismissButton = { TextButton(onClick = { sourceEditor = null }) { Text(tr("ยกเลิก", "Cancel")) } },
        )
    }
}

@Composable
private fun modRuleError(value: String): String {
    val label = when (value.substringBefore('|')) {
        "smapi_required" -> tr("อ่านเวอร์ชัน SMAPI ที่ติดตั้งไม่ได้ กรุณาตรวจการติดตั้ง", "Could not read the installed SMAPI version. Check your installation.")
        "server_unsupported" -> tr("เซิร์ฟเวอร์ยังไม่รองรับกติกามอด", "The server does not support mod rules yet.")
        "no_mods_selected" -> tr("เลือกมอดอย่างน้อยหนึ่งรายการ", "Select at least one mod.")
        "too_many_mods" -> tr("กำหนดได้สูงสุด 256 มอดต่อห้อง", "Rooms can require up to 256 mods.")
        else -> tr("ตรวจมอดและมอดที่ต้องใช้ร่วมกันอีกครั้ง", "Check this mod and its required dependencies.")
    }
    return value.substringAfter('|', "").takeIf { it.isNotBlank() }?.let { "$label · $it" } ?: label
}

@Composable
private fun RoomSwitch(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = change),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
internal fun RequiredModsScreen(
    review: RoomModReview?,
    busy: Boolean,
    error: String?,
    back: () -> Unit,
    actions: RoomModActions,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val room = review?.room
    val check = review?.check
    var confirmImport by remember { mutableStateOf(false) }

    Surface(modifier.fillMaxSize().testTag("coop_required_mods"), color = colors.background, contentColor = colors.onBackground) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 560.dp && maxHeight < 500.dp && LocalDensity.current.fontScale <= 1.25f
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                ReviewHeader(busy, back)
                LazyColumn(
                    Modifier.weight(1f).widthIn(max = 720.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (room != null) {
                        item { ReviewBanner(compact = wide) }
                        item { RoomSummary(room) }
                    }
                    if (error != null) item { ReviewNotice(Icons.Rounded.Warning, error, tone = colors.error) }
                    when {
                        review?.failed == true -> item {
                            ReviewNotice(Icons.Rounded.Warning,
                                tr("ตรวจรายการมอดไม่ได้ ลองตรวจสอบอีกครั้ง", "Could not check the room’s mods. Try again."),
                                tone = colors.error)
                        }
                        room == null -> item {
                            ReviewNotice(Icons.Rounded.Info, tr("ไม่พบกติกามอดของห้อง", "The room’s mod rules are unavailable."))
                        }
                        check == null -> item {
                            ReviewNotice(Icons.Rounded.Refresh, tr("กำลังตรวจมอดในเครื่อง…", "Checking installed mods…"))
                            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp).clip(CircleShape))
                        }
                        else -> {
                            item { RuntimeStatus(check) }
                            item {
                                ReviewSection(Icons.Rounded.Layers,
                                    tr("มอดที่ห้องต้องใช้ (${check.rows.size})", "Required mods (${check.rows.size})"))
                            }
                            if (check.rows.isEmpty()) item {
                                ReviewNotice(Icons.Rounded.ExtensionOff,
                                    tr("ห้องนี้อนุญาตให้เล่นโดยไม่เปิดมอด", "This room requires all optional mods to be disabled."))
                            }
                            items(check.rows, key = { "required:" + it.mod.id }) { row ->
                                ReviewMod(row, actions.resolve, exact = room.modRules?.exactVersions == true)
                            }
                            if (check.extra.isNotEmpty()) {
                                item { ReviewSection(Icons.Rounded.Block, tr("มอดที่ห้องไม่อนุญาต", "Mods not allowed in this room")) }
                                items(check.extra) { row -> ReviewMod(row, actions.resolve, exact = false) }
                            }
                            if (check.extra.isNotEmpty() || check.rows.any {
                                    it.status == RoomModStatus.DISABLED || it.status == RoomModStatus.DEPENDENCY
                                }) {
                                item {
                                    OutlinedButton(actions.openMyMods, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                                        Icon(Icons.Rounded.FolderOpen, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(tr("เปิดมอดของฉัน", "Open My Mods"))
                                    }
                                }
                            }
                            if (check.rows.any { it.status == RoomModStatus.MISSING || it.status == RoomModStatus.WRONG_VERSION }) {
                                item {
                                    ReviewNotice(Icons.Rounded.Info,
                                        tr("เปิดเว็บต้นทาง ดาวน์โหลด ZIP แล้วนำเข้าที่หน้านี้ได้เลย",
                                            "Open the mod’s website, download its ZIP, then import it here."))
                                }
                            }
                        }
                    }
                }
                ReviewFooter(
                    check = check,
                    busy = busy,
                    canImport = room != null,
                    canRecheck = review?.failed == true || check != null,
                    wide = wide,
                    onImport = { confirmImport = true },
                    actions = actions,
                )
            }
        }
    }

    if (confirmImport) AlertDialog(
        onDismissRequest = { confirmImport = false },
        icon = { Icon(Icons.Rounded.FolderZip, null) },
        title = { Text(tr("นำเข้ามอดจาก ZIP", "Import mods from ZIP")) },
        text = {
            Text(tr("เลือกได้หลายไฟล์ แอปจะตรวจรายการก่อนติดตั้ง หากแทนที่มอดเดิมจะสำรองไว้ก่อน",
                "Select multiple files if needed. KPZI checks them first and backs up any existing mod before replacing it."))
        },
        confirmButton = {
            TextButton(onClick = { confirmImport = false; actions.pickZip() }) { Text(tr("เลือกไฟล์", "Choose files")) }
        },
        dismissButton = { TextButton(onClick = { confirmImport = false }) { Text(tr("ยกเลิก", "Cancel")) } },
    )
}

@Composable
private fun RoomPanel(
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    container: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable () -> Unit,
) {
    Surface(Modifier.fillMaxWidth(), shape = RoomCardShape, color = container,
        border = BorderStroke(1.dp, borderColor), content = content)
}

@Composable
private fun ReviewHeader(busy: Boolean, back: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(start = 14.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        IconButton(back, enabled = !busy, modifier = Modifier.size(48.dp)) {
            Box(Modifier.size(39.dp).background(colors.surfaceContainer, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("ย้อนกลับ", "Back"), Modifier.size(21.dp), tint = colors.onBackground)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(tr("เข้าร่วมห้อง", "Join room"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(tr("Stardew Valley / เล่นด้วยกัน", "Stardew Valley / Play Together"),
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ReviewBanner(compact: Boolean) {
    val shape = RoundedCornerShape(18.dp)
    val plum = Color(0xFF22162F)
    Surface(
        Modifier.fillMaxWidth(), shape = shape, color = plum,
        border = BorderStroke(1.dp, Color(0xFF533575)),
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = if (compact) 92.dp else 119.dp)) {
            Image(painterResource(R.drawable.lobby_banner), null, Modifier.matchParentSize(),
                contentScale = ContentScale.Crop, alignment = Alignment.CenterEnd)
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                0f to plum, .40f to Color(0xF322162F), .62f to Color(0xAF22162F), .87f to Color(0x1222162F))))
            Column(
                Modifier.fillMaxWidth(.73f).align(Alignment.CenterStart).padding(start = 13.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                ReviewPill(tr("ตรวจสอบมอดก่อนเข้า", "Required mods check"), Color(0xFFF0DCFF), Color(0xC35C338E), Icons.Rounded.Extension)
                Text(tr("ห้องนี้ต้องใช้มอดต่อไปนี้", "This room requires these mods"),
                    color = Color(0xFFFFF7FF), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(tr("ตรวจให้ครบก่อนเข้าฟาร์มของเพื่อน", "Get your mods ready before joining the farm."),
                    color = Color(0xFFE6D3F3), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun RoomSummary(room: CoopRoom) {
    val colors = MaterialTheme.colorScheme
    RoomPanel(borderColor = colors.primary.copy(alpha = .36f)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Image(painterResource(roomCover(room.code)), null, Modifier.size(41.dp).clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop)
                Column(Modifier.weight(1f)) {
                    Text(room.roomName ?: "#${room.code}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    room.hostName?.let { host ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.PersonOutline, null, Modifier.size(13.dp), tint = colors.primary)
                            Text(tr("โดย $host", "Hosted by $host"), color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            ReviewPill("${room.players} / ${room.maxPlayers}", colors.onSecondaryContainer,
                colors.secondaryContainer, Icons.Rounded.PeopleOutline)
        }
    }
}

@Composable
private fun RuntimeStatus(check: RoomModCheck) {
    val colors = MaterialTheme.colorScheme
    RoomPanel(container = colors.surfaceContainerLow) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 7.dp)) {
            val columns = maxWidth >= 270.dp && LocalDensity.current.fontScale <= 1.2f
            val game: @Composable () -> Unit = {
                RuntimeVersion(Icons.Rounded.SportsEsports, "Stardew Valley", check.installedGame, check.requiredGame, check.gameOk)
            }
            val smapi: @Composable () -> Unit = {
                RuntimeVersion(Icons.Rounded.Settings, "SMAPI", check.installedSmapi, check.requiredSmapi, check.smapiOk)
            }
            if (columns) {
                Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { game() }
                    VerticalDivider(Modifier.fillMaxHeight().padding(vertical = 3.dp), color = colors.outlineVariant)
                    Box(Modifier.weight(1f)) { smapi() }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { game(); smapi() }
            }
        }
    }
}

@Composable
private fun RuntimeVersion(icon: ImageVector, title: String, installed: String?, required: String?, okay: Boolean) {
    val colors = MaterialTheme.colorScheme
    val ext = LocalKpziColors.current
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(28.dp).background(colors.secondaryContainer, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(16.dp), tint = colors.onSecondaryContainer)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text(
                if (okay) "v${installed.orEmpty()}" else tr("ต้องใช้ ${required ?: "—"} · มี ${installed ?: "—"}",
                    "Need ${required ?: "—"} · Have ${installed ?: "—"}"),
                style = MaterialTheme.typography.bodySmall, color = if (okay) colors.onSurfaceVariant else ext.warning,
            )
        }
        Icon(if (okay) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
            if (okay) tr("พร้อม", "Ready") else tr("เวอร์ชันไม่ตรง", "Version mismatch"),
            Modifier.size(15.dp), tint = if (okay) ext.success else ext.warning)
    }
}

@Composable
private fun ReviewSection(icon: ImageVector, label: String) {
    Row(Modifier.padding(start = 2.dp, top = 5.dp, bottom = 1.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, Modifier.size(21.dp), tint = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ReviewNotice(icon: ImageVector, label: String, tone: Color = MaterialTheme.colorScheme.primary) {
    val colors = MaterialTheme.colorScheme
    RoomPanel(container = colors.surfaceContainerLow) {
        Row(Modifier.padding(horizontal = 11.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, Modifier.size(17.dp), tint = tone)
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun ReviewPill(label: String, color: Color, container: Color, icon: ImageVector? = null) {
    Row(Modifier.background(container, RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (icon != null) Icon(icon, null, Modifier.size(13.dp), tint = color)
        Text(label, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ReviewFooter(
    check: RoomModCheck?,
    busy: Boolean,
    canImport: Boolean,
    canRecheck: Boolean,
    wide: Boolean,
    onImport: () -> Unit,
    actions: RoomModActions,
) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.widthIn(max = 720.dp).fillMaxWidth(), color = colors.background, shadowElevation = 4.dp) {
        Column {
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = .72f))
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (check != null && check.rows.isNotEmpty()) ReviewProgress(check)
                val canJoin = !busy && check?.canJoin == true
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1.9f)) { ReviewTools(!busy && canImport, !busy && canRecheck, onImport, actions.recheck) }
                        ReviewJoin(canJoin, busy, actions.join, Modifier.weight(1f), showExplanation = false)
                    }
                } else {
                    ReviewTools(!busy && canImport, !busy && canRecheck, onImport, actions.recheck)
                    ReviewJoin(canJoin, busy, actions.join, Modifier.fillMaxWidth(), showExplanation = check != null)
                }
            }
        }
    }
}

@Composable
private fun ReviewProgress(check: RoomModCheck) {
    val colors = MaterialTheme.colorScheme
    val fraction = check.ready.toFloat() / check.rows.size
    RoomPanel(container = colors.surfaceContainerLow) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(29.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().padding(2.dp)) {
                    val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(colors.secondaryContainer, style = stroke)
                    if (fraction > 0) drawArc(colors.primary, -90f, 360f * fraction, useCenter = false, style = stroke)
                }
                Icon(Icons.Rounded.Extension, null, Modifier.size(13.dp), tint = colors.primary)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(tr("พร้อม ${check.ready}/${check.rows.size} มอด", "${check.ready}/${check.rows.size} mods ready"),
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                    color = colors.primary, trackColor = colors.secondaryContainer, gapSize = 0.dp, drawStopIndicator = {})
            }
            Text("${check.ready * 100 / check.rows.size}%", style = MaterialTheme.typography.labelMedium, color = colors.primary)
        }
    }
}

@Composable
private fun ReviewTools(importEnabled: Boolean, recheckEnabled: Boolean, onImport: () -> Unit, onRecheck: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReviewTool(Icons.Rounded.FolderZip, tr("นำเข้า ZIP", "Import ZIP"), importEnabled, onImport,
            Modifier.weight(1f).testTag("required_mods_zip"))
        ReviewTool(Icons.Rounded.Refresh, tr("ตรวจสอบอีกครั้ง", "Check again"), recheckEnabled, onRecheck, Modifier.weight(1f))
    }
}

@Composable
private fun ReviewTool(icon: ImageVector, label: String, enabled: Boolean, action: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    OutlinedButton(action, modifier, enabled = enabled, shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.outlineVariant), contentPadding = PaddingValues(horizontal = 5.dp, vertical = 5.dp)) {
        Icon(icon, null, Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, maxLines = 2, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun ReviewJoin(enabled: Boolean, busy: Boolean, join: () -> Unit, modifier: Modifier, showExplanation: Boolean) {
    val colors = MaterialTheme.colorScheme
    Button(join, modifier.heightIn(min = if (showExplanation) 51.dp else 42.dp).testTag("required_mods_join"),
        enabled = enabled, shape = RoundedCornerShape(15.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        colors = ButtonDefaults.buttonColors(disabledContainerColor = colors.surfaceContainerHighest,
            disabledContentColor = colors.onSurfaceVariant)) {
        if (busy) CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp, color = colors.primary)
        else Icon(if (enabled) Icons.AutoMirrored.Rounded.Login else Icons.Rounded.Lock, null, Modifier.size(17.dp))
        Spacer(Modifier.width(7.dp))
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(tr("เข้าร่วมห้อง", "Join room"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            if (!enabled && !busy && showExplanation) {
                Text(tr("ทำรายการตรวจสอบให้ครบก่อน", "Complete the checks first"), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun ReviewMod(row: RoomModRow, resolve: suspend (RoomMod) -> RoomModSource?, exact: Boolean) {
    val needsLink = row.status == RoomModStatus.MISSING || row.status == RoomModStatus.WRONG_VERSION
    var source by remember(row.mod) { mutableStateOf<RoomModSource?>(null) }
    var done by remember(row.mod) { mutableStateOf(false) }
    var failed by remember(row.mod) { mutableStateOf(false) }
    var openFailed by remember(row.mod) { mutableStateOf(false) }
    val showCover = row.status == RoomModStatus.READY && (row.mod.url != null || row.mod.updateKeys.isNotEmpty())
    LaunchedEffect(row.mod, needsLink, showCover) {
        if ((!needsLink && !showCover) || done) return@LaunchedEffect
        try {
            source = resolve(row.mod)
            done = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
            done = true
        }
    }

    val uris = LocalUriHandler.current
    val colors = MaterialTheme.colorScheme
    val ext = LocalKpziColors.current
    val found = source
    val openWebsite = { if (found != null) openFailed = runCatching { uris.openUri(found.url) }.isFailure }
    val status = when (row.status) {
        RoomModStatus.READY -> tr("ติดตั้งแล้ว", "Installed")
        RoomModStatus.MISSING -> tr("ยังไม่ได้ติดตั้ง", "Not installed")
        RoomModStatus.WRONG_VERSION -> tr("เวอร์ชันไม่ตรง", "Version mismatch")
        RoomModStatus.DISABLED -> tr("มอดถูกปิดใช้งาน", "Mod disabled")
        RoomModStatus.UNAPPROVED -> tr("ห้องไม่อนุญาต", "Not allowed")
        RoomModStatus.DEPENDENCY -> tr("มอดที่ต้องใช้ไม่พร้อม", "Dependency unavailable")
    }
    val (statusColor, statusBackground) = when (row.status) {
        RoomModStatus.READY -> ext.success to ext.successContainer
        RoomModStatus.WRONG_VERSION, RoomModStatus.DEPENDENCY -> ext.warning to ext.warningContainer
        RoomModStatus.UNAPPROVED -> ext.error to ext.errorContainer
        RoomModStatus.MISSING, RoomModStatus.DISABLED -> colors.onSurfaceVariant to colors.surfaceContainerHighest
    }
    val statusIcon = when (row.status) {
        RoomModStatus.READY -> Icons.Rounded.CheckCircle
        RoomModStatus.WRONG_VERSION, RoomModStatus.DEPENDENCY -> Icons.Rounded.Warning
        RoomModStatus.UNAPPROVED -> Icons.Rounded.Block
        RoomModStatus.DISABLED -> Icons.Rounded.PauseCircle
        RoomModStatus.MISSING -> Icons.Rounded.Download
    }

    RoomPanel(borderColor = if (row.status == RoomModStatus.READY) ext.success.copy(alpha = .31f) else colors.outlineVariant) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val sideButton = maxWidth >= 316.dp && LocalDensity.current.fontScale <= 1.15f
            Row(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModCover(row.mod, found?.image)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(row.mod.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val localVersion = row.installedVersion
                    val versionLabel = when {
                        row.status == RoomModStatus.WRONG_VERSION && localVersion != null ->
                            tr("ต้องใช้ v${row.mod.version} · มี v$localVersion", "Need v${row.mod.version} · Have v$localVersion")
                        exact -> "v${row.mod.version}"
                        else -> tr("โฮสต์ใช้ v${row.mod.version}", "Host: v${row.mod.version}")
                    }
                    Text(versionLabel, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    if (!sideButton || row.status != RoomModStatus.READY) {
                        ReviewPill(status, statusColor, statusBackground, statusIcon)
                    }
                    if (row.status == RoomModStatus.DEPENDENCY) row.problem?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    if (needsLink) {
                        val sourceLabel = when {
                            found != null -> buildString {
                                append(found.site)
                                if (found.hostProvided) append(tr(" · โฮสต์ระบุ", " · Provided by host"))
                                if (exact && !found.versionVerified) append(tr(" · ยังยืนยันรุ่นนี้ไม่ได้", " · Release unverified"))
                            }
                            failed -> tr("ค้นหาต้นทางไม่ได้", "Source lookup failed")
                            done -> tr("ไม่พบลิงก์ดาวน์โหลด", "Download link not found")
                            else -> tr("กำลังค้นหาต้นทาง…", "Finding source…")
                        }
                        Text(sourceLabel, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        if (found != null && !sideButton) SourceWebsiteButton(openWebsite)
                        if (openFailed) Text(tr("เปิดเบราว์เซอร์ไม่ได้", "Could not open browser"),
                            color = colors.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (sideButton) {
                    if (row.status == RoomModStatus.READY) ReviewPill(status, statusColor, statusBackground, statusIcon)
                    else if (needsLink && found != null) SourceWebsiteButton(openWebsite)
                }
            }
        }
    }
}

@Composable
private fun ModCover(mod: RoomMod, image: String?) {
    val colors = MaterialTheme.colorScheme
    val ext = LocalKpziColors.current
    val shape = RoundedCornerShape(9.dp)
    val initials = mod.name.split(' ', '-', '_').filter { it.isNotBlank() }.take(2)
        .mapNotNull { word -> word.firstOrNull()?.takeIf(Char::isLetterOrDigit)?.uppercaseChar() }.joinToString("")
    val tones = listOf(colors.primaryContainer to colors.onPrimaryContainer, colors.secondaryContainer to colors.onSecondaryContainer,
        ext.infoContainer to ext.info)
    val (tile, ink) = tones[Math.floorMod(mod.id.hashCode(), tones.size)]
    Surface(Modifier.size(43.dp), shape = shape, color = tile, border = BorderStroke(1.dp, ink.copy(alpha = .25f))) {
        Box(contentAlignment = Alignment.Center) {
            if (initials.isBlank()) Icon(Icons.Rounded.Extension, null, Modifier.size(20.dp), tint = ink)
            else Text(initials, color = ink, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            if (image != null) AsyncImage(image, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
private fun SourceWebsiteButton(open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    OutlinedButton(onClick = open, shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.primary.copy(alpha = .67f)),
        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 4.dp)) {
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(tr("ไปยังเว็บไซต์", "Go to website"), style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}
