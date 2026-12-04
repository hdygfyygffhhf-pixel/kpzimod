package com.example.kpzi.ui.screens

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.kpzi.data.remote.FriendRequestEntry
import com.example.kpzi.coop.CoopRoom
import com.example.kpzi.ui.i18n.isEnglishLanguage
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NotoSansThaiFontFamily
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FriendDetailModalBottomSheet(
    friend: SourceFriendEntry,
    palette: FriendsPalette,
    localGameVersion: String,
    hasBlockingModIssues: Boolean,
    hasActiveHostRoom: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onJoinGame: (SourceFriendEntry) -> Unit,
    onInviteToPlay: (SourceFriendEntry) -> Unit,
    onToggleOnlineNotification: (SourceFriendEntry) -> Unit,
    onToggleMute: (SourceFriendEntry) -> Unit,
    onRemoveFriend: (SourceFriendEntry) -> Unit,
    onBlockUser: (SourceFriendEntry) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEnglish = isEnglishLanguage()
    val clipboard = LocalClipboardManager.current
    var showRemoveConfirm by remember { mutableStateOf(false) }
    var showBlockConfirm by remember { mutableStateOf(false) }

    val joinAction = remember(friend, localGameVersion, hasBlockingModIssues) {
        evaluateFriendRoomJoinAction(
            friend = friend,
            localGameVersion = localGameVersion,
            hasBlockingModIssues = hasBlockingModIssues,
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Profile Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                FriendAvatarWithPresence(
                    displayName = friend.displayName,
                    photoUrl = friend.photoUrl,
                    presenceStatus = friend.presenceStatus,
                    palette = palette,
                    sizeDp = 56,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = friend.displayName,
                        fontFamily = NotoSansThaiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val statusColor = palette.presenceColor(friend.presenceStatus)
                    val statusText = when (friend.presenceStatus) {
                        PresenceStatus.IN_GAME -> tr(
                            "กำลังเล่น ${friend.currentGameName ?: "Stardew Valley"}",
                            "Playing ${friend.currentGameName ?: "Stardew Valley"}",
                        )
                        PresenceStatus.ONLINE -> tr("ออนไลน์", "Online")
                        PresenceStatus.IDLE -> formatIdleDurationRelative(friend.lastSeenAtMs, isEnglish = isEnglish)
                        PresenceStatus.OFFLINE -> formatLastSeenRelative(friend.lastSeenAtMs, isEnglish = isEnglish)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(statusColor),
                        )
                        Text(
                            text = statusText,
                            fontFamily = NotoSansThaiFontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${tr("รหัสเพื่อน", "Code")}: ${friend.friendCode}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.5.sp,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(friend.friendCode))
                                onShowMessage(
                                    if (isEnglish) "Copied Friend Code ${friend.friendCode}" else "คัดลอกรหัสเพื่อน ${friend.friendCode} แล้ว",
                                )
                            },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = tr("คัดลอกรหัสเพื่อน", "Copy Friend Code"),
                                tint = palette.textSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            // 2. Active Game & Room Details (only when IN_GAME)
            if (friend.presenceStatus == PresenceStatus.IN_GAME) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.softPurpleContainer,
                    border = BorderStroke(1.dp, palette.purpleBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (friend.hasAnyRoom) {
                                val coverId = remember(friend.currentRoomCode, friend.currentRoomName, friend.friendUid) {
                                    abs((friend.currentRoomCode ?: friend.currentRoomName ?: friend.friendUid).hashCode())
                                }
                                val thumb = remember(coverId) { PixelArtRoomCovers.getCoverBitmap(coverId) }
                                Image(
                                    bitmap = thumb,
                                    contentDescription = tr("ภาพฟาร์มของเพื่อน", "Friend's farm thumbnail"),
                                    contentScale = ContentScale.Crop,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier
                                        .size(width = 56.dp, height = 42.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, palette.purpleBorder, RoundedCornerShape(8.dp)),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = friend.currentGameName ?: "Stardew Valley",
                                    fontFamily = NotoSansThaiFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = palette.primarySoftText,
                                )
                                Text(
                                    text = formatActivePlayDuration(friend.gameSessionStartedAtMs, isEnglish = isEnglish),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.5.sp,
                                    color = palette.textPrimary,
                                )
                            }
                        }
                        if (!friend.currentRoomName.isNullOrBlank()) {
                            DetailMetadataRow(
                                label = tr("ชื่อฟาร์ม", "Farm"),
                                value = friend.currentRoomName.orEmpty(),
                                palette = palette,
                            )
                            if (friend.currentPlayers != null && friend.maxPlayers != null) {
                                DetailMetadataRow(
                                    label = tr("ผู้เล่นในห้อง", "Players"),
                                    value = "${friend.currentPlayers}/${friend.maxPlayers}",
                                    palette = palette,
                                )
                            }
                            if (!friend.gameVersion.isNullOrBlank()) {
                                DetailMetadataRow(
                                    label = tr("เวอร์ชันเกม", "Game Version"),
                                    value = friend.gameVersion.orEmpty(),
                                    palette = palette,
                                )
                            }
                            if (friend.isPrivateOrLockedRoom) {
                                DetailMetadataRow(
                                    label = tr("การเข้าห้อง", "Access"),
                                    value = tr("ห้องส่วนตัว (ต้องกรอกรหัสหรือคำขอ)", "Private room"),
                                    palette = palette,
                                )
                            }
                        } else {
                            Text(
                                text = tr(
                                    "กำลังเล่น Stardew Valley แบบเดี่ยว (ยังไม่ได้เปิดห้อง Co-op)",
                                    "Playing Stardew Valley solo (no Co-op room open)",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )
                        }
                    }
                }
            }

            // 3. Co-play & History Metadata
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surfaceSubtle,
                border = BorderStroke(1.dp, palette.border),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DetailMetadataRow(
                        label = tr("เวลาเล่นด้วยกัน", "Co-op Playtime"),
                        value = tr("ยังไม่มีข้อมูล", "No data"),
                        palette = palette,
                    )
                    DetailMetadataRow(
                        label = tr("จำนวนครั้งที่เล่นด้วยกัน", "Co-op Sessions"),
                        value = tr("ยังไม่มีข้อมูล", "No data"),
                        palette = palette,
                    )
                    DetailMetadataRow(
                        label = tr("เป็นเพื่อนตั้งแต่", "Friends Since"),
                        value = formatConnectedDate(friend.connectedAtMs, isEnglish),
                        palette = palette,
                    )
                    DetailMetadataRow(
                        label = tr("สถานะล่าสุด", "Status"),
                        value = when (friend.presenceStatus) {
                            PresenceStatus.ONLINE, PresenceStatus.IN_GAME -> tr("ใช้งานอยู่ตอนนี้", "Active now")
                            PresenceStatus.IDLE -> formatIdleDurationRelative(friend.lastSeenAtMs, isEnglish = isEnglish)
                            PresenceStatus.OFFLINE -> formatLastSeenRelative(friend.lastSeenAtMs, isEnglish = isEnglish)
                        },
                        palette = palette,
                    )
                }
            }

            // 4. Online Alert Toggle
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.surfaceSubtle,
                border = BorderStroke(1.dp, palette.border),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = palette.primaryPurple,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text(
                                text = tr("แจ้งเตือนจากเพื่อนคนนี้", "Friend Notifications"),
                                fontFamily = NotoSansThaiFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = palette.textPrimary,
                            )
                            Text(
                                text = tr("แจ้งเตือนเมื่อเพื่อนออนไลน์หรือเปิดฟาร์ม", "Alert when online or hosting a farm"),
                                fontSize = 11.sp,
                                color = palette.textSecondary,
                            )
                        }
                    }
                    Switch(
                        checked = friend.notifyWhenOnline,
                        onCheckedChange = { onToggleOnlineNotification(friend) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = palette.primaryPurple,
                        ),
                        modifier = Modifier.testTag("friend_detail_notify_switch"),
                    )
                }
            }

            TextButton(onClick = { onToggleMute(friend) }, enabled = !isBusy) {
                Text(if (friend.muted) tr("เปิดเสียงแจ้งเตือนจากเพื่อน", "Unmute friend alerts")
                    else tr("ปิดเสียงแจ้งเตือนจากเพื่อน", "Mute friend alerts"))
            }

            // 5. Primary Actions: Join Game / Request to Join / Invite
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val canJoin = joinAction == FriendRoomJoinAction.JOIN_NOW ||
                    joinAction == FriendRoomJoinAction.REQUEST_TO_JOIN
                val joinText = when (joinAction) {
                    FriendRoomJoinAction.JOIN_NOW -> tr("เข้าร่วม", "Join")
                    FriendRoomJoinAction.REQUEST_TO_JOIN -> tr("ขอเข้าร่วม", "Request")
                    FriendRoomJoinAction.ROOM_FULL -> tr("ห้องเต็ม", "Room Full")
                    FriendRoomJoinAction.VERSION_MISMATCH -> tr("เวอร์ชันไม่ตรง", "Ver. Mismatch")
                    FriendRoomJoinAction.MODS_INCOMPATIBLE -> tr("มอดไม่พร้อม", "Mods Issue")
                    FriendRoomJoinAction.SOLO_NO_ROOM -> tr("ยังไม่เปิดห้อง", "No Room")
                }

                Button(
                    onClick = { onJoinGame(friend) },
                    enabled = canJoin && !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryPurple,
                        disabledContainerColor = palette.surfaceSubtle,
                    ),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("friend_detail_join_button"),
                ) {
                    Icon(
                        imageVector = if (joinAction == FriendRoomJoinAction.REQUEST_TO_JOIN) {
                            Icons.Rounded.Lock
                        } else {
                            Icons.Rounded.SportsEsports
                        },
                        contentDescription = null,
                        tint = if (canJoin) Color.White else palette.textSecondary,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = joinText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (canJoin) Color.White else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                OutlinedButton(
                    onClick = { onInviteToPlay(friend) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (hasActiveHostRoom) palette.primaryPurple else palette.border,
                    ),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("friend_detail_invite_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = null,
                        tint = palette.primaryPurple,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = tr("ชวนเล่น", "Invite"),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = palette.textPrimary,
                    )
                }
            }

            HorizontalDivider(color = palette.border)

            // 6. Destructive Actions: Remove & Block
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { showRemoveConfirm = true },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("friend_detail_remove_button"),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = palette.warningAmber, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("ลบเพื่อน", "Remove"), color = palette.warningAmber, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = { showBlockConfirm = true },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.dangerRed.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("friend_detail_block_button"),
                ) {
                    Icon(Icons.Rounded.Block, contentDescription = null, tint = palette.dangerRed, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("บล็อกผู้ใช้", "Block"), color = palette.dangerRed, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showRemoveConfirm) {
        RemoveFriendConfirmDialog(
            friend = friend,
            palette = palette,
            onConfirm = {
                showRemoveConfirm = false
                onRemoveFriend(friend)
            },
            onDismiss = { showRemoveConfirm = false },
        )
    }

    if (showBlockConfirm) {
        BlockUserConfirmDialog(
            friend = friend,
            palette = palette,
            onConfirm = {
                showBlockConfirm = false
                onBlockUser(friend)
            },
            onDismiss = { showBlockConfirm = false },
        )
    }
}

@Composable
internal fun RemoveFriendConfirmDialog(
    friend: SourceFriendEntry,
    palette: FriendsPalette,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text(tr("ลบเพื่อนออกจากรายชื่อ?", "Remove Friend?"), color = palette.textPrimary) },
        text = {
            Text(
                tr(
                    "ต้องการลบ ${friend.displayName} ออกจากรายชื่อเพื่อนหรือไม่?",
                    "Remove ${friend.displayName} from your friends list?",
                ),
                color = palette.textSecondary,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(tr("ลบเพื่อน", "Remove"), color = palette.dangerRed, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("ยกเลิก", "Cancel"), color = palette.textSecondary)
            }
        },
    )
}

@Composable
internal fun BlockUserConfirmDialog(
    friend: SourceFriendEntry,
    palette: FriendsPalette,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text(tr("บล็อกผู้ใช้นี้?", "Block User?"), color = palette.textPrimary) },
        text = {
            Text(
                tr(
                    "เมื่อบล็อก ${friend.displayName} แล้ว จะซ่อนออกจากรายชื่อเพื่อนและไม่สามารถส่งคำขอหรือคำเชิญหากันได้",
                    "Blocking ${friend.displayName} removes them from friends and prevents requests or Co-op invites.",
                ),
                color = palette.textSecondary,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(tr("บล็อก", "Block"), color = palette.dangerRed, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("ยกเลิก", "Cancel"), color = palette.textSecondary)
            }
        },
    )
}

@Composable
private fun DetailMetadataRow(
    label: String,
    value: String,
    palette: FriendsPalette,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontFamily = NotoSansThaiFontFamily,
            fontSize = 12.5.sp,
            color = palette.textSecondary,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = value,
            fontFamily = NotoSansThaiFontFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddFriendModalBottomSheet(
    palette: FriendsPalette,
    myCard: SourcePlayerCard,
    isSignedIn: Boolean,
    existingFriends: List<SourceFriendEntry>,
    incomingRequests: List<FriendRequestEntry>,
    outgoingRequests: List<FriendRequestEntry>,
    searchResults: List<SourcePlayerCard>,
    searchFailed: Boolean,
    lastScanned: String?,
    blockedUsers: List<BlockedUserEntry>,
    isSearching: Boolean,
    isBusy: Boolean,
    onSearchQuery: (String) -> Unit,
    onSendByInput: (String) -> Unit,
    onSendToCard: (SourcePlayerCard) -> Unit,
    onAcceptRequest: (String) -> Unit,
    onCancelRequest: (String) -> Unit,
    onUnblockUser: (BlockedUserEntry) -> Unit,
    onOpenQrCenter: (Int) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEnglish = isEnglishLanguage()
    val clipboard = LocalClipboardManager.current

    var input by remember { mutableStateOf("") }
    var hasSearched by remember { mutableStateOf(false) }
    var showBlockedList by remember { mutableStateOf(false) }
    LaunchedEffect(lastScanned) {
        if (lastScanned != null) {
            input = lastScanned
            hasSearched = true
        }
    }

    val existingUids = remember(existingFriends) { existingFriends.map { it.friendUid }.toSet() }
    val incomingByUid = remember(incomingRequests) { incomingRequests.associateBy { it.otherUid } }
    val outgoingByUid = remember(outgoingRequests) { outgoingRequests.associateBy { it.otherUid } }
    val blockedUids = remember(blockedUsers) { blockedUsers.map { it.blockedUid }.toSet() }

    val normalizedInputCode = remember(input) { normalizeFriendCodeInput(input) }
    val matchesMySelfInput = remember(input, normalizedInputCode, myCard) {
        input.isNotBlank() && (
            input.trim() == myCard.userId ||
                normalizedInputCode == normalizeFriendCodeInput(myCard.friendCode)
            )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Sheet Title
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = palette.primaryPurple)
                    Text(
                        text = tr("เพิ่มเพื่อน", "Add Friend"),
                        fontFamily = NotoSansThaiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = palette.textPrimary,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Rounded.Close, contentDescription = tr("ปิด", "Close"), tint = palette.textSecondary)
                }
            }

            // My Friend Code Box + Copy + QR
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.surfaceSubtle,
                border = BorderStroke(1.dp, palette.border),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("รหัสเพื่อนของฉัน", "My Friend Code"),
                            fontFamily = NotoSansThaiFontFamily,
                            fontSize = 11.5.sp,
                            color = palette.textSecondary,
                        )
                        Text(
                            text = myCard.friendCode,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = palette.primarySoftText,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(myCard.friendCode))
                                onShowMessage(
                                    if (isEnglish) "Copied Friend Code ${myCard.friendCode}"
                                    else "คัดลอกรหัสเพื่อน ${myCard.friendCode} แล้ว",
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, palette.border),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("add_friend_copy_my_code"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = palette.primaryPurple)
                            Spacer(Modifier.width(4.dp))
                            Text(tr("คัดลอก", "Copy"), fontSize = 12.sp, color = palette.textPrimary)
                        }
                        IconButton(
                            onClick = {
                                onDismiss()
                                onOpenQrCenter(1)
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.softPurpleContainer)
                                .minimumInteractiveComponentSize()
                                .testTag("add_friend_qr_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = tr("สแกน QR Code", "Scan QR Code"),
                                tint = palette.primaryPurple,
                            )
                        }
                    }
                }
            }

            // Friend Code / Username Search Bar + Search Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it.take(60)
                        hasSearched = false
                        onSearchQuery("")
                    },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = tr("กรอกรหัสเพื่อน (เช่น KPZ7A9D3F) หรือชื่อ", "Friend code (e.g. KPZ7A9D3F) or name"),
                            fontSize = 12.sp,
                            color = palette.textSecondary,
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                    },
                    textStyle = TextStyle(fontSize = 13.sp, color = palette.textPrimary),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.background,
                        unfocusedContainerColor = palette.background,
                        focusedBorderColor = palette.primaryPurple,
                        unfocusedBorderColor = palette.border,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_friend_input"),
                )

                Button(
                    onClick = {
                        val trimmed = input.trim()
                        if (trimmed.isNotEmpty()) {
                            hasSearched = true
                            onSearchQuery(trimmed)
                        }
                    },
                    enabled = isSignedIn && input.isNotBlank() && !isSearching,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryPurple),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("add_friend_search_button"),
                ) {
                    Text(tr("ค้นหา", "Search"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            if (matchesMySelfInput) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.warningAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.4f)),
                ) {
                    Text(
                        text = tr(
                            "นี่คือรหัสเพื่อนของคุณเอง ไม่สามารถส่งคำขอหาตัวเองได้",
                            "This is your own Friend Code. You cannot add yourself.",
                        ),
                        fontSize = 12.sp,
                        color = palette.warningAmber,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            // Discovered Account Preview BEFORE Sending Request
            if (isSearching) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = palette.primaryPurple, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr("กำลังค้นหาบัญชีผู้ใช้...", "Searching accounts..."), fontSize = 12.5.sp, color = palette.textSecondary)
                }
            } else if (hasSearched && searchResults.isNotEmpty()) {
                Text(
                    text = tr("บัญชีที่พบ (${searchResults.size})", "Discovered Accounts (${searchResults.size})"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary,
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(searchResults, key = { it.userId }) { card ->
                        val isSelf = card.userId == myCard.userId
                        val isAlreadyFriend = card.userId in existingUids
                        val incomingReq = incomingByUid[card.userId]
                        val outgoingReq = outgoingByUid[card.userId]
                        val isBlocked = card.userId in blockedUids

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.surfaceSubtle,
                            border = BorderStroke(1.dp, palette.border),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                FriendAvatarWithPresence(
                                    displayName = card.displayName,
                                    photoUrl = card.photoUrl,
                                    presenceStatus = card.presenceStatus,
                                    palette = palette,
                                    sizeDp = 40,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = card.displayName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = card.friendCode,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = palette.textSecondary,
                                    )
                                }
                                when {
                                    isSelf -> {
                                        RelationshipStatusChip(tr("ของคุณ", "You"), palette.textSecondary, palette)
                                    }
                                    isBlocked -> {
                                        RelationshipStatusChip(tr("ถูกบล็อก", "Blocked"), palette.dangerRed, palette)
                                    }
                                    isAlreadyFriend -> {
                                        RelationshipStatusChip(tr("เพื่อนแล้ว", "Friends"), palette.onlineGreen, palette)
                                    }
                                    incomingReq != null -> {
                                        Button(
                                            onClick = { onAcceptRequest(incomingReq.friendshipId) },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = palette.onlineGreen),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Text(tr("ยอมรับ", "Accept"), fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    outgoingReq != null -> {
                                        OutlinedButton(
                                            onClick = { onCancelRequest(outgoingReq.friendshipId) },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, palette.border),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Text(tr("ยกเลิกคำขอ", "Cancel"), fontSize = 11.5.sp, color = palette.dangerRed)
                                        }
                                    }
                                    else -> {
                                        Button(
                                            onClick = { onSendToCard(card) },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = palette.primaryPurple),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Text(tr("ส่งคำขอ", "Add"), fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (hasSearched && searchFailed) {
                Text(tr("ค้นหาเพื่อนไม่สำเร็จ", "Could not search for friends"), color = palette.dangerRed)
            } else if (hasSearched && input.isNotBlank() && !matchesMySelfInput) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.surfaceSubtle,
                    border = BorderStroke(1.dp, palette.border),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = tr(
                                "ไม่พบรายชื่อจากการค้นหาด่วน — สามารถส่งคำขอด้วยรหัสที่กรอกโดยตรงได้",
                                "No quick match found — you can still look up & send directly by exact code.",
                            ),
                            fontSize = 11.5.sp,
                            color = palette.textSecondary,
                        )
                        Button(
                            onClick = { onSendByInput(input.trim()) },
                            enabled = isSignedIn && !isBusy && com.example.kpzi.data.remote.FriendQrCode.parse(input) != null,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primaryPurple),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("add_friend_submit_button"),
                        ) {
                            Text(tr("ส่งคำขอด้วยรหัสนี้", "Send Request by Code"), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Expandable Blocked Users Unblock List
            if (blockedUsers.isNotEmpty()) {
                HorizontalDivider(color = palette.border)
                TextButton(
                    onClick = { showBlockedList = !showBlockedList },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = tr(
                            "ผู้ใช้ที่ถูกบล็อก (${blockedUsers.size}) — แตะเพื่อปลดบล็อก",
                            "Blocked Users (${blockedUsers.size}) — Tap to manage",
                        ),
                        fontSize = 12.sp,
                        color = palette.textSecondary,
                    )
                }
                if (showBlockedList) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 130.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(blockedUsers, key = { it.friendshipId }) { blocked ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.surfaceSubtle,
                                border = BorderStroke(1.dp, palette.border),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = blocked.displayName,
                                        fontSize = 12.5.sp,
                                        color = palette.textPrimary,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    TextButton(onClick = { onUnblockUser(blocked) }) {
                                        Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(14.dp), tint = palette.primaryPurple)
                                        Spacer(Modifier.width(4.dp))
                                        Text(tr("ปลดบล็อก", "Unblock"), fontSize = 12.sp, color = palette.primaryPurple)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RelationshipStatusChip(
    label: String,
    color: Color,
    palette: FriendsPalette,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = palette.background,
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
internal fun InviteFriendsPickerDialog(
    friends: List<SourceFriendEntry>,
    activeHostRoom: CoopRoom?,
    allowOfflineInvites: Boolean,
    palette: FriendsPalette,
    isBusy: Boolean,
    onInviteFriend: (SourceFriendEntry) -> Unit,
    onOpenMultiplayerToHost: () -> Unit,
    onDismiss: () -> Unit,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    sentUids: Set<String> = emptySet(),
    feedback: String? = null,
    onRetry: (() -> Unit)? = null,
    onAddFriends: (() -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 560.dp),
            shape = RoundedCornerShape(22.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = palette.primaryPurple)
                        Text(
                            text = tr("ชวนเพื่อนเล่น Co-op", "Invite Friends to Co-op"),
                            fontFamily = NotoSansThaiFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = palette.textPrimary,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Rounded.Close, contentDescription = tr("ปิด", "Close"), tint = palette.textSecondary)
                    }
                }

                if (activeHostRoom == null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.surfaceSubtle,
                        border = BorderStroke(1.dp, palette.border),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = tr(
                                    "คุณยังไม่ได้เปิดห้อง Co-op อยู่ตอนนี้",
                                    "You are not hosting an active Co-op room yet",
                                ),
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                            )
                            Text(
                                text = tr(
                                    "เปิดห้องฟาร์มในเมนูเล่นด้วยกันก่อน แล้วระบบจะส่งคำเชิญเข้าห้องให้ทันที",
                                    "Create a Co-op farm room first and your invite will send automatically.",
                                ),
                                fontSize = 12.sp,
                                color = palette.textSecondary,
                            )
                            Button(
                                onClick = {
                                    onDismiss()
                                    onOpenMultiplayerToHost()
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primaryPurple),
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Text(tr("ไปหน้าสร้างห้อง Co-op", "Go to Host Co-op Room"), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.softPurpleContainer,
                        border = BorderStroke(1.dp, palette.purpleBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeHostRoom.roomName.orEmpty(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = palette.textPrimary,
                                )
                                Text(
                                    text = "${activeHostRoom.code} • ${activeHostRoom.players}/${activeHostRoom.maxPlayers}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.5.sp,
                                    color = palette.primarySoftText,
                                )
                            }
                        }
                    }

                    feedback?.let { Text(it, color = palette.textPrimary, fontSize = 12.sp) }
                    if (errorMessage != null) {
                        Text(errorMessage, color = palette.textSecondary)
                        if (onRetry != null) TextButton(onClick = onRetry) { Text(tr("ลองใหม่", "Retry")) }
                    } else if (isLoading) {
                        Text(tr("กำลังโหลดรายชื่อเพื่อน…", "Loading friends…"), color = palette.textSecondary)
                    } else if (friends.isEmpty()) {
                        Text(
                            text = tr("ยังไม่มีเพื่อนในรายชื่อ", "No friends added yet"),
                            color = palette.textSecondary,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                        if (onAddFriends != null) TextButton(onClick = onAddFriends) { Text(tr("ไปหน้าเพื่อน", "Open Friends")) }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 300.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(friends, key = { it.friendUid }) { friend ->
                                val sent = friend.friendUid in sentUids
                                val offlineBlocked = friend.presenceStatus == PresenceStatus.OFFLINE && !allowOfflineInvites
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.surfaceSubtle,
                                    border = BorderStroke(1.dp, palette.border),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        FriendAvatarWithPresence(
                                            displayName = friend.displayName,
                                            photoUrl = friend.photoUrl,
                                            presenceStatus = friend.presenceStatus,
                                            palette = palette,
                                            sizeDp = 40,
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = friend.displayName,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.5.sp,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = when (friend.presenceStatus) {
                                                    PresenceStatus.IN_GAME -> tr("กำลังเล่นเกม", "In Game")
                                                    PresenceStatus.ONLINE -> tr("ออนไลน์", "Online")
                                                    PresenceStatus.IDLE -> tr("ไม่ได้ใช้งาน", "Idle")
                                                    PresenceStatus.OFFLINE -> if (allowOfflineInvites) {
                                                        tr("ออฟไลน์ (เชิญล่วงหน้าได้)", "Offline (queued invite)")
                                                    } else {
                                                        tr("ออฟไลน์", "Offline")
                                                    }
                                                },
                                                fontSize = 11.5.sp,
                                                color = palette.presenceColor(friend.presenceStatus),
                                            )
                                        }
                                        Button(
                                            onClick = { onInviteFriend(friend) },
                                            enabled = !offlineBlocked && !isBusy && !sent && !activeHostRoom.isFull,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = palette.primaryPurple),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Text(
                                                text = if (sent) tr("ส่งแล้ว", "Sent") else tr("เชิญ", "Invite"),
                                                fontSize = 12.sp,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InvitationHistoryModalSheet(
    incomingInvitations: List<CoopInvitationEntry>,
    outgoingInvitations: List<CoopInvitationEntry>,
    palette: FriendsPalette,
    isBusy: Boolean,
    onAcceptInvite: (CoopInvitationEntry) -> Unit,
    onDeclineInvite: (String) -> Unit,
    onCancelInvite: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEnglish = isEnglishLanguage()
    var selectedTab by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = palette.primaryPurple)
                Text(
                    text = tr("แจ้งเตือน & ประวัติคำเชิญ", "Invite Notifications & History"),
                    fontFamily = NotoSansThaiFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.5.sp,
                    color = palette.textPrimary,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceSubtle)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HistoryTabPill(
                    selected = selectedTab == 0,
                    label = tr("ได้รับ (${incomingInvitations.size})", "Received (${incomingInvitations.size})"),
                    palette = palette,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f),
                )
                HistoryTabPill(
                    selected = selectedTab == 1,
                    label = tr("ส่งไป (${outgoingInvitations.size})", "Sent (${outgoingInvitations.size})"),
                    palette = palette,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f),
                )
            }

            val listToShow = if (selectedTab == 0) incomingInvitations else outgoingInvitations
            if (listToShow.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (selectedTab == 0) {
                            tr("ยังไม่มีคำเชิญที่ได้รับ", "No received invitations")
                        } else {
                            tr("ยังไม่มีคำเชิญที่ส่งไป", "No sent invitations")
                        },
                        color = palette.textSecondary,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(listToShow, key = { it.inviteId }) { inv ->
                        val activePending = inv.isActivePending()
                        val effectiveStatus = if (inv.status == CoopInvitationStatus.PENDING && inv.isExpired()) {
                            CoopInvitationStatus.EXPIRED
                        } else {
                            inv.status
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.surfaceSubtle,
                            border = BorderStroke(
                                1.dp,
                                if (activePending) palette.purpleBorder else palette.border,
                            ),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (selectedTab == 0) {
                                                tr("จาก ${inv.senderName}", "From ${inv.senderName}")
                                            } else {
                                                tr("ถึง ${inv.recipientName}", "To ${inv.recipientName}")
                                            },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = palette.textPrimary,
                                        )
                                        Text(
                                            text = "${inv.gameName} • ${inv.roomName} (${inv.roomCode})",
                                            fontSize = 12.sp,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    val badgeText = when (effectiveStatus) {
                                        CoopInvitationStatus.PENDING -> formatInviteExpiryRemaining(inv.expiresAtMs, isEnglish = isEnglish)
                                        CoopInvitationStatus.ACCEPTED -> tr("ตอบรับแล้ว", "Accepted")
                                        CoopInvitationStatus.CLOSED -> tr("ปิดแล้ว", "Closed")
                                        CoopInvitationStatus.EXPIRED -> tr("หมดอายุ", "Expired")
                                        CoopInvitationStatus.CANCELLED -> tr("ยกเลิกแล้ว", "Cancelled")
                                    }
                                    Text(
                                        text = badgeText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (activePending) palette.primarySoftText else palette.textSecondary,
                                    )
                                }

                                if (activePending && selectedTab == 0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Button(
                                            onClick = {
                                                onAcceptInvite(inv)
                                                onDismiss()
                                            },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = palette.primaryPurple),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize(),
                                        ) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (inv.requiresApproval) tr("อนุมัติ", "Approve") else tr("เข้าร่วม", "Accept & Join"), color = Color.White, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = { onDeclineInvite(inv.inviteId) },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, palette.border),
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Text(tr("ปฏิเสธ", "Decline"), color = palette.dangerRed)
                                        }
                                    }
                                } else if (activePending && selectedTab == 1) {
                                    OutlinedButton(
                                        onClick = { onCancelInvite(inv.inviteId) },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, palette.border),
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Text(tr("ยกเลิกคำเชิญ", "Cancel Invite"), color = palette.dangerRed, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTabPill(
    selected: Boolean,
    label: String,
    palette: FriendsPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(9.dp),
        color = if (selected) palette.primaryPurple else Color.Transparent,
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontFamily = NotoSansThaiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                color = if (selected) Color.White else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
