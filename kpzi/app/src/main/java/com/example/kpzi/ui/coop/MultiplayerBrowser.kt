package com.example.kpzi.ui.coop

import com.example.kpzi.ui.i18n.tr
import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.kpzi.coop.CoopRoom
import com.example.kpzi.coop.CoopScreen
import com.example.kpzi.coop.CoopTags
import com.example.kpzi.coop.CoopUiState
import com.example.ui.theme.LocalKpziColors
import com.example.ui.theme.NotoSansThaiFontFamily
import kotlinx.coroutines.launch

private enum class RoomScope { ALL, PUBLIC, PRIVATE }
private enum class RoomOrder(val label: String) {
    RECENT("พบล่าสุด"), PLAYERS("จำนวนผู้เล่น"),
}

internal fun visibleLobbyRooms(state: CoopUiState): List<CoopRoom> {
    val knownPrivate = state.recent.filter { it.code in state.privateRoomCodes }.mapNotNull {
        state.recentLive[it.code]?.takeIf { room -> !room.isPublic }
    }
    return (state.publicRooms.orEmpty().filter { it.isPublic } + knownPrivate).filterNot { it.isClosed }.distinctBy { it.code }
}

private data class BrowserColors(
    val background: Color,
    val surface: Color,
    val inset: Color,
    val line: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentTint: Color,
    val gold: Color,
    val rose: Color,
)

@Composable
private fun browserColors(): BrowserColors {
    val theme = MaterialTheme.colorScheme
    val status = LocalKpziColors.current
    return BrowserColors(
        background = theme.background,
        surface = theme.surface,
        inset = theme.surfaceVariant,
        line = status.border,
        ink = theme.onSurface,
        muted = status.mutedText,
        accent = theme.primary,
        onAccent = theme.onPrimary,
        accentTint = theme.primaryContainer,
        gold = status.warning,
        rose = status.error,
    )
}

private val RoomShape = RoundedCornerShape(12.dp)
private val RoomRowMinHeight = 70.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MultiplayerBrowser(
    state: CoopUiState,
    actions: CoopActions,
    installedGameVersion: String?,
    modifier: Modifier = Modifier,
) {
    val colors = browserColors()
    val context = LocalContext.current
    val favoritesPrefs = remember(context) { context.getSharedPreferences("kpzi_lobby_favorites", Context.MODE_PRIVATE) }
    var favorites by remember { mutableStateOf(favoritesPrefs.getStringSet("rooms", emptySet()).orEmpty().toSet()) }
    var scope by rememberSaveable { mutableStateOf(RoomScope.ALL) }
    var order by rememberSaveable { mutableStateOf(RoomOrder.RECENT) }
    var sameVersion by rememberSaveable { mutableStateOf(false) }
    var starredOnly by rememberSaveable { mutableStateOf(false) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var editName by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()
    val coroutine = rememberCoroutineScope()
    val allRooms = remember(state.publicRooms, state.privateRoomCodes, state.recentLive, state.recent) { visibleLobbyRooms(state) }
    val versionFilter = installedGameVersion?.takeIf { sameVersion }
    val visible = remember(allRooms, state.query, state.tagFilter, state.spaceOnly, scope, versionFilter, starredOnly,
        favorites, order, state.roomsFirstSeen) {
        val query = state.query.trim()
        val matched = allRooms.filter { room ->
            (scope != RoomScope.PUBLIC || room.isPublic) &&
                (scope != RoomScope.PRIVATE || !room.isPublic) &&
                (query.isBlank() || listOfNotNull(room.roomName, room.hostName, room.code).any { it.contains(query, ignoreCase = true) }) &&
                (state.tagFilter == null || room.tag == state.tagFilter) &&
                (!state.spaceOnly || !room.isFull) &&
                (versionFilter == null || room.gameVersion == versionFilter) &&
                (!starredOnly || room.code in favorites)
        }
        when (order) {
            RoomOrder.RECENT -> matched.sortedByDescending { state.roomsFirstSeen[it.code] ?: 0L }
            RoomOrder.PLAYERS -> matched.sortedByDescending { it.players }
        }
    }
    val busyFilters = scope != RoomScope.ALL || state.query.isNotBlank() || state.tagFilter != null ||
        state.spaceOnly || versionFilter != null || starredOnly
    val createRoom = { actions.go(if (state.active == null) CoopScreen.PICK_FARM else CoopScreen.LOBBY) }
    val enterCode = { actions.go(CoopScreen.ENTER_CODE) }
    val showPublic = {
        scope = RoomScope.PUBLIC
        coroutine.launch { list.animateScrollToItem(1) }
        Unit
    }
    val hasCatalog = state.publicRooms != null
    val visibleCount = visible.size.takeIf { hasCatalog || allRooms.isNotEmpty() }
    val playerCount = allRooms.sumOf { it.players }.takeIf { hasCatalog }

    Surface(
        color = colors.background,
        contentColor = colors.ink,
        modifier = modifier.fillMaxSize().testTag("coop_browser"),
    ) {
        ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(fontFamily = NotoSansThaiFontFamily)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.fillMaxHeight().widthIn(max = 740.dp).fillMaxWidth().padding(horizontal = 12.dp),
                ) {
                    BrowserHeading(colors, state, busyFilters, createRoom, enterCode, actions)
                    if (state.searchOpen) {
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = actions.setQuery,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = NotoSansThaiFontFamily),
                            placeholder = { Text("ค้นหาชื่อห้องหรือชื่อเจ้าของ", fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(18.dp)) },
                            trailingIcon = if (state.query.isNotBlank()) ({
                                BrowserIcon(Icons.Rounded.Close, "ล้างคำค้น", colors, colors.inset) { actions.setQuery("") }
                            }) else null,
                            shape = RoomShape,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("coop_search_field"),
                        )
                    }
                    if (state.error != null) ErrorStrip(state.error, actions.clearError)
                    PullToRefreshBox(
                        isRefreshing = state.browserRefreshing,
                        onRefresh = actions.refreshBrowser,
                        modifier = Modifier.weight(1f),
                    ) {
                        LazyColumn(
                            state = list,
                            contentPadding = PaddingValues(top = 1.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            item(key = "hero") {
                                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    FarmBanner(colors, playerCount, state.publicError != null)
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                    ) {
                                        Shortcut(Icons.Rounded.Add, "สร้างห้อง", colors, prominent = true, onClick = createRoom)
                                        Shortcut(Icons.Rounded.Pin, "เข้าร่วมด้วยรหัส", colors, onClick = enterCode)
                                        Shortcut(Icons.Rounded.Public, "หาห้องสาธารณะ", colors, onClick = showPublic)
                                        Shortcut(Icons.Rounded.History, "ประวัติการเล่น", colors, onClick = { showHistory = true })
                                    }
                                }
                            }
                            item(key = "rooms_title") {
                                RoomSection(colors, visibleCount, scope, onScope = { scope = it })
                            }
                            state.active?.let { active ->
                                item(key = "active") {
                                    Row(
                                        Modifier.fillMaxWidth().clip(RoomShape).background(colors.accentTint)
                                            .clickable(role = Role.Button) { actions.go(CoopScreen.LOBBY) }
                                            .padding(horizontal = 12.dp, vertical = 8.dp).testTag("coop_active_banner"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Rounded.SportsEsports, null, Modifier.size(18.dp), tint = colors.accent)
                                        Text(active.roomName, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        Text("กลับห้องรอ", color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            if (state.publicError != null) {
                                item(key = "server_error") {
                                    Row(
                                        Modifier.fillMaxWidth().clip(RoomShape).background(colors.surface)
                                            .padding(start = 12.dp, end = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(if (hasCatalog) "แสดงข้อมูลล่าสุด · เชื่อมต่อไม่ได้" else "โหลดรายการห้องไม่ได้",
                                            color = colors.rose, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                        TextButton(onClick = actions.refreshBrowser) { Text("ลองอีกครั้ง", fontSize = 12.sp, color = colors.accent) }
                                    }
                                }
                            }
                            when {
                                !hasCatalog && state.publicError == null && visible.isEmpty() ->
                                    items(3, key = { "skeleton_$it" }) { SkeletonRoom(colors) }
                                hasCatalog && visible.isEmpty() -> item(key = "empty") {
                                    EmptyRooms(colors, busyFilters, createRoom) {
                                        scope = RoomScope.ALL
                                        sameVersion = false
                                        starredOnly = false
                                        actions.clearFilters()
                                    }
                                }
                                else -> items(visible, key = { it.code }, contentType = { "room" }) { room ->
                                    CompactRoom(
                                        room = room,
                                        colors = colors,
                                        favorite = room.code in favorites,
                                        busy = state.busy,
                                        joining = state.joiningRoomCode == room.code,
                                        onFavorite = {
                                            favorites = if (room.code in favorites) favorites - room.code else favorites + room.code
                                            favoritesPrefs.edit().putStringSet("rooms", favorites.toSet()).apply()
                                        },
                                        onJoin = { actions.joinPublic(room) },
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = tween(170), placementSpec = null, fadeOutSpec = tween(130),
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (state.filterOpen) {
                ModalBottomSheet(onDismissRequest = actions.toggleFilter, containerColor = colors.surface, contentColor = colors.ink) {
                    BrowserFilters(
                        colors, state, scope, { scope = it }, order, { order = it },
                        installedGameVersion, sameVersion, { sameVersion = it }, starredOnly, { starredOnly = it },
                        onEditName = { actions.toggleFilter(); editName = true },
                        onDiagnostics = { actions.toggleFilter(); actions.toggleDiagnostics() },
                        onClear = {
                            scope = RoomScope.ALL
                            order = RoomOrder.RECENT
                            sameVersion = false
                            starredOnly = false
                            actions.clearFilters()
                        },
                        actions = actions,
                    )
                }
            }
            if (showHistory) {
                ModalBottomSheet(onDismissRequest = { showHistory = false }, containerColor = colors.surface, contentColor = colors.ink) {
                    Text("ประวัติการเล่น", fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
                    if (state.recent.isEmpty()) {
                        Text("ยังไม่มีประวัติการเล่นในเครื่องนี้", fontSize = 13.sp, color = colors.muted, modifier = Modifier.padding(16.dp))
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 380.dp),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            items(state.recent, key = { it.code }) { entry ->
                                RecentCard(entry, state.recentLive[entry.code], state.recentLoading, actions)
                            }
                        }
                    }
                }
            }
            if (editName) NameDialog(state.playerName) { name ->
                editName = false
                if (name != null) actions.setPlayerName(name)
            }
        }
    }
}

@Composable
private fun BrowserHeading(
    colors: BrowserColors,
    state: CoopUiState,
    filters: Boolean,
    create: () -> Unit,
    code: () -> Unit,
    actions: CoopActions,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < 350.dp
        val buttonSize = if (compact) 34.dp else 37.dp
        Column(Modifier.padding(top = 6.dp, bottom = 7.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = if (compact) 34.dp else 41.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 5.dp)) {
                    Text("เล่นด้วยกัน", fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.ExtraBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!compact) BrowserSubtitle(colors)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp)) {
                    actions.openFriends?.let { openFriends ->
                        BrowserIcon(Icons.Rounded.Group, tr("เพื่อน", "Friends"), colors, colors.surface,
                            Modifier.testTag("coop_friends"), size = buttonSize, onClick = openFriends)
                    }
                    BrowserIcon(Icons.Rounded.Pin, "เข้าร่วมด้วยรหัส", colors, colors.surface,
                        Modifier.testTag("coop_enter_code"), size = buttonSize, onClick = code)
                    BrowserIcon(Icons.Rounded.Search, "ค้นหาห้อง", colors, if (state.searchOpen) colors.accentTint else colors.surface,
                        Modifier.testTag("coop_search"), size = buttonSize, onClick = actions.toggleSearch)
                    BrowserIcon(Icons.Rounded.Tune, "ตัวกรอง", colors, if (filters) colors.accentTint else colors.surface,
                        Modifier.testTag("coop_filter"), size = buttonSize, onClick = actions.toggleFilter)
                    BrowserIcon(Icons.Rounded.Add, "สร้างห้อง", colors, colors.accent,
                        Modifier.testTag("coop_create"), tint = colors.onAccent, size = buttonSize, onClick = create)
                }
            }
            if (compact) BrowserSubtitle(colors, Modifier.padding(start = 1.dp, top = 3.dp))
        }
    }
}

@Composable
private fun BrowserSubtitle(colors: BrowserColors, modifier: Modifier = Modifier) {
    Text("เชื่อมต่อเล่น Stardew Valley กับเพื่อน", color = colors.muted, fontSize = 11.sp, lineHeight = 14.sp,
        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = modifier)
}

@Composable
private fun FarmBanner(colors: BrowserColors, online: Int?, stale: Boolean) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 88.dp).clip(RoundedCornerShape(13.dp))
            .background(Color(0xFF2B1F38)).testTag("coop_farm_banner"),
    ) {
        Image(painterResource(R.drawable.lobby_banner), contentDescription = null,
            modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop, alignment = Alignment.CenterEnd)
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
            0f to Color(0xE821142F), .49f to Color(0xA927193A), .77f to Color.Transparent,
        )))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth(.72f).padding(start = 10.dp, top = 5.dp, bottom = 8.dp)) {
            Text("Stardew Valley", color = Color(0xFFF4E8FF), fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.background(Color(0xE554317F), CircleShape).padding(horizontal = 7.dp, vertical = 1.dp))
            Text("เล่นด้วยกัน", color = Color.White, fontSize = 19.sp, lineHeight = 23.sp, fontWeight = FontWeight.ExtraBold)
            Text("สร้างหรือเข้าร่วมห้องเพื่อเล่นกับเพื่อน", color = Color(0xFFF8F2FF), fontSize = 11.sp, lineHeight = 13.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (online != null) {
            Row(
                Modifier.align(Alignment.TopEnd).padding(6.dp).background(Color(0xE8261836), CircleShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .semantics { contentDescription = "ผู้เล่นในห้องที่แอปมองเห็น $online คน" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.size(6.dp).background(if (stale) colors.gold else Color(0xFFA9E987), CircleShape))
                Text(if (stale) "ล่าสุด $online คน" else "ในรายการ $online คน",
                    color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, lineHeight = 13.sp)
            }
        }
    }
}

@Composable
private fun RowScope.Shortcut(icon: ImageVector, label: String, colors: BrowserColors, prominent: Boolean = false, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier.weight(1f).fillMaxHeight().pressed(interaction).clip(RoomShape).background(colors.surface)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .heightIn(min = 46.dp).padding(horizontal = 2.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, null, Modifier.size(17.dp), tint = if (prominent) colors.accent else colors.muted)
        Text(label, fontSize = 10.sp, lineHeight = 12.sp, color = colors.ink,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun RoomSection(colors: BrowserColors, count: Int?, scope: RoomScope, onScope: (RoomScope) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        val narrow = maxWidth < 285.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val title: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.SportsEsports, null, Modifier.size(18.dp), tint = colors.accent)
                Text("ห้องที่เปิดอยู่", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                if (count != null) Text("$count", color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.background(colors.accentTint, CircleShape).padding(horizontal = 7.dp, vertical = 2.dp)
                        .testTag("coop_open_count"))
            }
        }
        val tabs: @Composable () -> Unit = {
            Row(
                Modifier.background(colors.surface, CircleShape).padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Segment("ทั้งหมด", scope == RoomScope.ALL, colors) { onScope(RoomScope.ALL) }
                Segment("เพื่อน", false, colors, enabled = false) {}
                Segment("สาธารณะ", scope == RoomScope.PUBLIC, colors) { onScope(RoomScope.PUBLIC) }
            }
        }
        if (narrow) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                title()
                tabs()
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                title()
                Spacer(Modifier.weight(1f))
                tabs()
            }
        }
    }
}

@Composable
private fun Segment(label: String, active: Boolean, colors: BrowserColors, enabled: Boolean = true, tap: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).background(if (active) colors.accentTint else Color.Transparent)
            .clickable(enabled = enabled, role = Role.Button, onClick = tap)
            .heightIn(min = 28.dp).padding(horizontal = 7.dp)
            .then(if (enabled) Modifier else Modifier.semantics { contentDescription = "$label · ยังไม่มีข้อมูลจากเซิร์ฟเวอร์" }),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 11.sp, color = if (active) colors.accent else colors.muted.copy(alpha = if (enabled) 1f else .58f),
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun CompactRoom(
    room: CoopRoom,
    colors: BrowserColors,
    favorite: Boolean,
    busy: Boolean,
    joining: Boolean,
    onFavorite: () -> Unit,
    onJoin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().testTag("coop_room_${room.code}"),
        color = colors.surface, shape = RoomShape, border = BorderStroke(1.dp, colors.line),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = RoomRowMinHeight).padding(horizontal = 7.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Image(painterResource(roomCover(room.code)), null,
                modifier = Modifier.size(width = 54.dp, height = 51.dp).clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(room.roomName ?: "ห้อง ${room.code}", fontSize = 13.sp, lineHeight = 16.sp,
                    color = colors.ink, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Crown(colors.gold)
                    Text(room.hostName ?: "—", color = colors.muted, fontSize = 11.sp, lineHeight = 14.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (room.gameVersion != null) Text("v${room.gameVersion}", color = colors.muted, fontSize = 10.sp,
                        lineHeight = 13.sp, maxLines = 1, softWrap = false)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RoomStat(Icons.Rounded.Groups, "${room.players}/${room.maxPlayers}", colors.muted)
                    RoomStat(if (room.isPublic) Icons.Rounded.Public else Icons.Rounded.Lock,
                        if (room.isPublic) "สาธารณะ" else "ส่วนตัว", if (room.isPublic) colors.accent else colors.rose)
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BrowserIcon(if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    if (favorite) "นำออกจากห้องโปรด" else "บันทึกห้องโปรด", colors, Color.Transparent,
                    modifier = Modifier.testTag("coop_favorite_${room.code}"),
                    tint = if (favorite) colors.gold else colors.muted, size = 25.dp, iconSize = 15.dp, onClick = onFavorite)
                val canJoin = !busy && !room.isFull
                val interaction = remember { MutableInteractionSource() }
                Row(
                    Modifier.heightIn(min = 28.dp).width(65.dp).pressed(interaction).clip(CircleShape)
                        .background(if (canJoin || joining) colors.accent else colors.inset)
                        .clickable(interactionSource = interaction, indication = null, enabled = canJoin, role = Role.Button, onClick = onJoin)
                        .testTag("coop_join_${room.code}")
                        .then(if (joining) Modifier.semantics { contentDescription = "กำลังเชื่อมต่อ" } else Modifier)
                        .padding(horizontal = 5.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (joining) CircularProgressIndicator(Modifier.size(11.dp), color = colors.onAccent, strokeWidth = 1.5.dp)
                    Text(
                        when {
                            joining -> "กำลังเข้า"
                            room.isFull -> "เต็ม"
                            else -> "เข้าร่วม"
                        },
                        fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        color = if (canJoin || joining) colors.onAccent else colors.muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun Crown(color: Color) {
    Canvas(Modifier.size(13.dp).semantics { contentDescription = "เจ้าของห้อง" }) {
        val w = size.width
        val h = size.height
        drawPath(Path().apply {
            moveTo(0.07f * w, 0.28f * h)
            lineTo(0.33f * w, 0.48f * h)
            lineTo(0.50f * w, 0.15f * h)
            lineTo(0.67f * w, 0.48f * h)
            lineTo(0.93f * w, 0.28f * h)
            lineTo(0.80f * w, 0.82f * h)
            lineTo(0.20f * w, 0.82f * h)
            close()
        }, color)
    }
}

@Composable
private fun RoomStat(icon: ImageVector, label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(icon, null, Modifier.size(12.dp), tint = color)
        Text(label, color = color, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun BrowserIcon(
    icon: ImageVector, label: String, colors: BrowserColors, fill: Color, modifier: Modifier = Modifier,
    tint: Color = colors.ink, size: androidx.compose.ui.unit.Dp = 42.dp,
    iconSize: androidx.compose.ui.unit.Dp = 19.dp, onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier.size(size).pressed(interaction).clip(CircleShape).background(fill)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(iconSize), tint = tint) }
}

@Composable
private fun Modifier.pressed(interaction: MutableInteractionSource): Modifier {
    val down by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (down) .95f else 1f, animationSpec = tween(140), label = "lobbyPress")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

@Composable
private fun SkeletonRoom(colors: BrowserColors) {
    Surface(color = colors.surface, shape = RoomShape, border = BorderStroke(1.dp, colors.line)) {
        Row(Modifier.fillMaxWidth().height(RoomRowMinHeight).padding(7.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(width = 54.dp, height = 51.dp).background(colors.inset, RoundedCornerShape(8.dp)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth(.68f).height(12.dp).background(colors.inset, CircleShape))
                Box(Modifier.fillMaxWidth(.43f).height(8.dp).background(colors.inset, CircleShape))
                Box(Modifier.fillMaxWidth(.56f).height(9.dp).background(colors.inset, CircleShape))
            }
            Box(Modifier.size(60.dp, 25.dp).background(colors.inset, CircleShape))
        }
    }
}

@Composable
private fun EmptyRooms(colors: BrowserColors, filtered: Boolean, create: () -> Unit, clear: () -> Unit) {
    Surface(color = colors.surface, shape = RoomShape, border = BorderStroke(1.dp, colors.line), modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(R.drawable.lobby_cover_00), null, Modifier.size(43.dp).clip(RoundedCornerShape(7.dp)),
                contentScale = ContentScale.Crop)
            Column(Modifier.weight(1f)) {
                Text(if (filtered) "ไม่พบห้องที่ตรงกับการค้นหา" else "ยังไม่มีห้องที่เปิดอยู่ตอนนี้",
                    fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = if (filtered) clear else create, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 3.dp)) {
                    Icon(if (filtered) Icons.Rounded.Close else Icons.Rounded.Add, null, Modifier.size(15.dp), tint = colors.accent)
                    Spacer(Modifier.width(4.dp))
                    Text(if (filtered) "ล้างตัวกรอง" else "สร้างห้องใหม่",
                        color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun BrowserFilters(
    colors: BrowserColors,
    state: CoopUiState,
    scope: RoomScope,
    onScope: (RoomScope) -> Unit,
    order: RoomOrder,
    onOrder: (RoomOrder) -> Unit,
    gameVersion: String?,
    sameVersion: Boolean,
    onSameVersion: (Boolean) -> Unit,
    favorites: Boolean,
    onFavorites: (Boolean) -> Unit,
    onEditName: () -> Unit,
    onDiagnostics: () -> Unit,
    onClear: () -> Unit,
    actions: CoopActions,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier.fillMaxWidth().testTag("coop_filter_card"),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("ตัวกรองห้อง", fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onClear) { Text("ล้าง", color = colors.accent) }
            }
        }
        item {
            FilterLabel("การเข้าถึง", colors)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Segment("ทั้งหมด", scope == RoomScope.ALL, colors) { onScope(RoomScope.ALL) }
                Segment("สาธารณะ", scope == RoomScope.PUBLIC, colors) { onScope(RoomScope.PUBLIC) }
                Segment("ส่วนตัวที่เข้าถึงได้", scope == RoomScope.PRIVATE, colors) { onScope(RoomScope.PRIVATE) }
            }
        }
        item {
            Column {
                FilterOption("ห้องที่ยังไม่เต็ม", state.spaceOnly, colors, modifier = Modifier.testTag("coop_space_only")) {
                    actions.setSpaceOnly(!state.spaceOnly)
                }
                FilterOption("เวอร์ชันเกมตรงกัน", sameVersion && gameVersion != null, colors, enabled = gameVersion != null) {
                    onSameVersion(!sameVersion)
                }
                FilterOption("ห้องที่บันทึกเป็นรายการโปรด", favorites, colors) { onFavorites(!favorites) }
            }
        }
        item {
            FilterLabel("เรียงตาม", colors)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                RoomOrder.entries.forEach { option -> Segment(option.label, order == option, colors) { onOrder(option) } }
                Segment("Ping", false, colors, enabled = false) {}
            }
            Text("เซิร์ฟเวอร์ยังไม่มี Ping รายห้อง", fontSize = 11.sp, color = colors.muted)
        }
        item {
            FilterLabel("ประเภทห้อง", colors)
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CoopTags.keys.toList()) { tag ->
                    FilterChip(
                        selected = state.tagFilter == tag, onClick = { actions.setTagFilter(tag) },
                        label = { Text(CoopTags.labels.getValue(tag), fontSize = 11.sp) },
                    )
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onEditName, modifier = Modifier.testTag("coop_name_chip")) {
                    Icon(Icons.Rounded.Edit, null, Modifier.size(15.dp), tint = colors.muted)
                    Spacer(Modifier.width(5.dp))
                    Text("แก้ชื่อผู้เล่น", fontSize = 12.sp, color = colors.ink)
                }
                TextButton(onClick = onDiagnostics, modifier = Modifier.testTag("coop_diag_button")) {
                    Icon(Icons.Rounded.VerifiedUser, null, Modifier.size(15.dp), tint = colors.muted)
                    Spacer(Modifier.width(5.dp))
                    Text("ตรวจสอบมอด", fontSize = 12.sp, color = colors.ink)
                }
            }
        }
    }
}

@Composable
private fun FilterLabel(label: String, colors: BrowserColors) {
    Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.muted, modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
private fun FilterOption(
    label: String, checked: Boolean, colors: BrowserColors, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().clip(RoomShape)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = { onClick() })
            .heightIn(min = 39.dp).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = if (enabled) colors.ink else colors.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Box(
            Modifier.size(18.dp).clip(RoundedCornerShape(4.dp))
                .background(if (checked) colors.accent else colors.inset),
            contentAlignment = Alignment.Center,
        ) { if (checked) Icon(Icons.Rounded.Check, null, Modifier.size(13.dp), tint = colors.onAccent) }
    }
}
