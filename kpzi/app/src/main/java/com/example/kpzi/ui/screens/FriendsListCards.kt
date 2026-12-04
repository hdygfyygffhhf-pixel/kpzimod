package com.example.kpzi.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.kpzi.data.remote.FriendRequestEntry
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NotoSansThaiFontFamily
import kotlin.math.abs

@Composable
internal fun PresenceSectionHeader(
    status: PresenceStatus,
    title: String,
    palette: FriendsPalette,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    val accent = palette.presenceColor(status)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when (status) {
                PresenceStatus.IN_GAME -> Icon(
                    imageVector = Icons.Rounded.SportsEsports,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp),
                )
                PresenceStatus.IDLE -> Icon(
                    imageVector = Icons.Rounded.NightlightRound,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(13.dp),
                )
                else -> Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
            }
            Text(
                text = title,
                fontFamily = NotoSansThaiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                color = palette.textPrimary,
            )
        }
        if (actionLabel != null && onActionClick != null) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primarySoftText,
                )
            }
        }
    }
}

@Composable
internal fun GroupedFriendsContainer(
    palette: FriendsPalette,
    highlighted: Boolean = false,
    dimmed: Boolean = false,
    content: @Composable () -> Unit,
) {
    val containerColor = when {
        highlighted -> palette.surfaceElevated
        dimmed -> palette.surface.copy(alpha = 0.84f)
        else -> palette.surface
    }
    val borderColor = when {
        highlighted -> palette.purpleBorder.copy(alpha = 0.78f)
        else -> palette.border
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = if (highlighted) 2.dp else 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
internal fun PlayingFriendRowContent(
    friend: SourceFriendEntry,
    palette: FriendsPalette,
    isEnglish: Boolean,
    localGameVersion: String,
    hasBlockingModIssues: Boolean,
    isBusy: Boolean,
    onRowClick: () -> Unit,
    onJoinOrRequestRoom: () -> Unit,
    onViewDetails: () -> Unit,
    onToggleNotification: () -> Unit,
    onRemoveFriend: () -> Unit,
    onBlockUser: () -> Unit,
) {
    val joinAction = remember(friend, localGameVersion, hasBlockingModIssues) {
        evaluateFriendRoomJoinAction(
            friend = friend,
            localGameVersion = localGameVersion,
            hasBlockingModIssues = hasBlockingModIssues,
        )
    }
    val playDuration = remember(friend.gameSessionStartedAtMs, isEnglish) {
        formatActivePlayDuration(friend.gameSessionStartedAtMs, isEnglish = isEnglish)
    }
    val actionLabel = when (joinAction) {
        FriendRoomJoinAction.JOIN_NOW -> tr("เข้าร่วม", "Join")
        FriendRoomJoinAction.REQUEST_TO_JOIN -> tr("ขอเข้าร่วม", "Request")
        FriendRoomJoinAction.ROOM_FULL -> tr("ห้องเต็ม", "Full")
        FriendRoomJoinAction.VERSION_MISMATCH -> tr("เวอร์ชันไม่ตรง", "Ver. Diff")
        FriendRoomJoinAction.MODS_INCOMPATIBLE -> tr("มอดไม่พร้อม", "Mod Issue")
        FriendRoomJoinAction.SOLO_NO_ROOM -> tr("เล่นเดี่ยว", "Solo")
    }

    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onRowClick)
            .padding(start = 10.dp, top = 7.dp, bottom = 7.dp, end = 2.dp)
            .testTag("friend_row_${friend.friendUid}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FriendAvatarWithPresence(
            displayName = friend.displayName,
            photoUrl = friend.photoUrl,
            presenceStatus = PresenceStatus.IN_GAME,
            palette = palette,
            sizeDp = 36,
            squircle = true,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = friend.displayName,
                    fontFamily = NotoSansThaiFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (friend.isPrivateOrLockedRoom) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = tr("ห้องส่วนตัว", "Private room"),
                        tint = palette.warningAmber,
                        modifier = Modifier.size(12.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = palette.softPurpleContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            tint = palette.primaryPurple,
                            modifier = Modifier.size(10.dp),
                        )
                        Text(
                            text = friend.currentGameName ?: "Stardew Valley",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primarySoftText,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (friend.hasAnyRoom) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    val coverId = remember(friend.currentRoomCode, friend.currentRoomName, friend.friendUid) {
                        abs((friend.currentRoomCode ?: friend.currentRoomName ?: friend.friendUid).hashCode())
                    }
                    val thumb = remember(coverId) { PixelArtRoomCovers.getCoverBitmap(coverId) }
                    Image(
                        bitmap = thumb,
                        contentDescription = tr("ภาพฟาร์ม ${friend.currentRoomName}", "${friend.currentRoomName} farm"),
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier
                            .size(width = 42.dp, height = 30.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.dp, palette.purpleBorder, RoundedCornerShape(6.dp)),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.5.dp),
                    ) {
                        Text(
                            text = tr(
                                "ฟาร์ม: ${friend.currentRoomName ?: "Co-op Farm"}",
                                "Farm: ${friend.currentRoomName ?: "Co-op Farm"}",
                            ),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (friend.currentPlayers != null && friend.maxPlayers != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.People,
                                        contentDescription = null,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(11.dp),
                                    )
                                    Text(
                                        text = "${friend.currentPlayers}/${friend.maxPlayers}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.sp,
                                        color = palette.textSecondary,
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(10.dp),
                                )
                                Text(
                                    text = playDuration,
                                    fontSize = 10.sp,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = tr("เล่นคนเดียว • $playDuration", "Solo play • $playDuration"),
                    fontSize = 10.5.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                )
            }
        }

        // Right Join / Request / Reason Pill (48dp touch area wrapping sleek visual pill)
        when (joinAction) {
            FriendRoomJoinAction.JOIN_NOW -> {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(enabled = !isBusy, onClick = onJoinOrRequestRoom)
                        .testTag("friend_join_${friend.friendUid}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .background(palette.primaryButtonBrush())
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SportsEsports,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = actionLabel,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
            FriendRoomJoinAction.REQUEST_TO_JOIN -> {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(enabled = !isBusy, onClick = onJoinOrRequestRoom)
                        .testTag("friend_join_${friend.friendUid}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = palette.softPurpleContainer,
                        border = BorderStroke(1.dp, palette.primaryPurple),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = palette.primaryPurple,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = actionLabel,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.primarySoftText,
                            )
                        }
                    }
                }
            }
            else -> {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = palette.surfaceSubtle,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.testTag("friend_join_disabled_${friend.friendUid}"),
                ) {
                    Text(
                        text = actionLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.5.dp),
                    )
                }
            }
        }

        FriendRowMoreMenu(
            friend = friend,
            palette = palette,
            expanded = menuExpanded,
            onExpandChange = { menuExpanded = it },
            onViewDetails = onViewDetails,
            onToggleNotification = onToggleNotification,
            onRemoveFriend = onRemoveFriend,
            onBlockUser = onBlockUser,
        )
    }
}

@Composable
internal fun StandardFriendRowContent(
    friend: SourceFriendEntry,
    palette: FriendsPalette,
    isEnglish: Boolean,
    hasActiveHostRoom: Boolean,
    allowOfflineInvites: Boolean,
    isBusy: Boolean,
    onRowClick: () -> Unit,
    onInviteClick: () -> Unit,
    onViewDetails: () -> Unit,
    onToggleNotification: () -> Unit,
    onRemoveFriend: () -> Unit,
    onBlockUser: () -> Unit,
) {
    val isOffline = friend.presenceStatus == PresenceStatus.OFFLINE
    val isIdle = friend.presenceStatus == PresenceStatus.IDLE
    val inviteDisabled = (isOffline && !allowOfflineInvites) || isBusy
    var menuExpanded by remember { mutableStateOf(false) }

    val statusText = when (friend.presenceStatus) {
        PresenceStatus.ONLINE -> tr("ออนไลน์", "Online")
        PresenceStatus.IDLE -> formatIdleDurationRelative(friend.lastSeenAtMs, isEnglish = isEnglish)
        PresenceStatus.OFFLINE -> formatLastSeenRelative(friend.lastSeenAtMs, isEnglish = isEnglish)
        PresenceStatus.IN_GAME -> tr("กำลังเล่นเกม", "In Game")
    }
    val statusColor = when (friend.presenceStatus) {
        PresenceStatus.ONLINE -> palette.onlineGreen
        PresenceStatus.IDLE -> palette.idleYellow
        PresenceStatus.OFFLINE -> palette.textSecondary
        PresenceStatus.IN_GAME -> palette.inGamePurple
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onRowClick)
            .padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 2.dp)
            .testTag("friend_row_${friend.friendUid}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FriendAvatarWithPresence(
            displayName = friend.displayName,
            photoUrl = friend.photoUrl,
            presenceStatus = friend.presenceStatus,
            palette = palette,
            sizeDp = 34,
            squircle = true,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .alpha(if (isOffline) 0.78f else 1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = friend.displayName,
                fontFamily = NotoSansThaiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = if (isOffline) palette.textSecondary else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = statusText,
                fontSize = 10.5.sp,
                fontWeight = if (isIdle || !isOffline) FontWeight.Medium else FontWeight.Normal,
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!isOffline) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(enabled = !inviteDisabled, onClick = onInviteClick)
                    .testTag("friend_invite_${friend.friendUid}"),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Transparent,
                    border = BorderStroke(
                        1.dp,
                        if (hasActiveHostRoom) Color.White.copy(alpha = 0.16f) else palette.purpleBorder,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .background(
                                if (hasActiveHostRoom) palette.primaryButtonBrush()
                                else Brush.verticalGradient(listOf(palette.softPurpleContainer, palette.softPurpleContainer)),
                            )
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            tint = if (hasActiveHostRoom) Color.White else palette.primarySoftText,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = tr("ชวนเล่น", "Invite"),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (hasActiveHostRoom) Color.White else palette.primarySoftText,
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(enabled = !inviteDisabled, onClick = onInviteClick)
                    .testTag("friend_invite_${friend.friendUid}"),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Transparent,
                    border = BorderStroke(
                        1.dp,
                        if (inviteDisabled) palette.border.copy(alpha = 0.6f) else palette.border,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            tint = if (inviteDisabled) palette.textSecondary.copy(alpha = 0.45f) else palette.textSecondary,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = tr("ชวนเล่น", "Invite"),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (inviteDisabled) palette.textSecondary.copy(alpha = 0.50f) else palette.textPrimary,
                        )
                    }
                }
            }
        }

        FriendRowMoreMenu(
            friend = friend,
            palette = palette,
            expanded = menuExpanded,
            onExpandChange = { menuExpanded = it },
            onViewDetails = onViewDetails,
            onToggleNotification = onToggleNotification,
            onRemoveFriend = onRemoveFriend,
            onBlockUser = onBlockUser,
        )
    }
}

@Composable
private fun FriendRowMoreMenu(
    friend: SourceFriendEntry,
    palette: FriendsPalette,
    expanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    onViewDetails: () -> Unit,
    onToggleNotification: () -> Unit,
    onRemoveFriend: () -> Unit,
    onBlockUser: () -> Unit,
) {
    Box {
        IconButton(
            onClick = { onExpandChange(true) },
            modifier = Modifier
                .size(30.dp)
                .minimumInteractiveComponentSize()
                .testTag("friend_more_${friend.friendUid}"),
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = tr("เมนูจัดการเพื่อน", "Friend actions"),
                tint = palette.textSecondary,
                modifier = Modifier.size(17.dp),
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandChange(false) },
            containerColor = palette.surfaceElevated,
        ) {
            DropdownMenuItem(
                text = { Text(tr("ดูข้อมูลเพื่อน", "View Details"), color = palette.textPrimary, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null, tint = palette.primaryPurple, modifier = Modifier.size(18.dp)) },
                onClick = {
                    onExpandChange(false)
                    onViewDetails()
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = if (friend.notifyWhenOnline) {
                            tr("ปิดการแจ้งเตือนจากเพื่อนคนนี้", "Mute Friend Notifications")
                        } else {
                            tr("เปิดการแจ้งเตือนจากเพื่อนคนนี้", "Enable Friend Notifications")
                        },
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (friend.notifyWhenOnline) Icons.Rounded.NotificationsOff else Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = {
                    onExpandChange(false)
                    onToggleNotification()
                },
            )
            HorizontalDivider(color = palette.border)
            DropdownMenuItem(
                text = { Text(tr("ลบเพื่อน", "Remove Friend"), color = palette.warningAmber, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = palette.warningAmber, modifier = Modifier.size(18.dp)) },
                onClick = {
                    onExpandChange(false)
                    onRemoveFriend()
                },
            )
            DropdownMenuItem(
                text = { Text(tr("บล็อกผู้ใช้", "Block User"), color = palette.dangerRed, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Block, contentDescription = null, tint = palette.dangerRed, modifier = Modifier.size(18.dp)) },
                onClick = {
                    onExpandChange(false)
                    onBlockUser()
                },
            )
        }
    }
}

@Composable
internal fun IncomingInviteBannerCard(
    invite: CoopInvitationEntry,
    palette: FriendsPalette,
    isBusy: Boolean,
    isEnglish: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.glassHighlight,
        border = BorderStroke(1.dp, palette.purpleBorder),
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FriendAvatarWithPresence(
                        displayName = invite.senderName,
                        photoUrl = invite.senderPhotoUrl,
                        presenceStatus = PresenceStatus.IN_GAME,
                        palette = palette,
                        sizeDp = 40,
                        squircle = true,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (invite.requiresApproval) {
                                tr("${invite.senderName} ขอเข้าฟาร์ม", "${invite.senderName} requested to join")
                            } else tr("${invite.senderName} ชวนคุณเข้าฟาร์ม", "${invite.senderName} invited you to play"),
                            fontFamily = NotoSansThaiFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${invite.gameName} • ${invite.roomName}",
                            fontSize = 11.5.sp,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = formatInviteExpiryRemaining(invite.expiresAtMs, isEnglish = isEnglish),
                    fontSize = 10.5.sp,
                    color = palette.primarySoftText,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onAccept,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryPurple),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize(),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (invite.requiresApproval) tr("อนุมัติ", "Approve") else tr("เข้าร่วม", "Accept & Join"),
                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
                OutlinedButton(
                    onClick = onDecline,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(tr("ปฏิเสธ", "Decline"), color = palette.dangerRed, fontSize = 12.5.sp)
                }
            }
        }
    }
}

@Composable
internal fun IncomingRequestRow(
    request: FriendRequestEntry,
    palette: FriendsPalette,
    isBusy: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.purpleBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FriendAvatarWithPresence(
                displayName = request.displayName,
                photoUrl = request.photoUrl,
                presenceStatus = PresenceStatus.ONLINE,
                palette = palette,
                sizeDp = 40,
                showDot = false,
                squircle = true,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = request.displayName,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = request.friendCode,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = palette.textSecondary,
                )
            }
            Button(
                onClick = onAccept,
                enabled = !isBusy,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.onlineGreen),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.minimumInteractiveComponentSize().testTag("friends_accept_${request.friendshipId}"),
            ) {
                Text(tr("ยอมรับ", "Accept"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            IconButton(
                onClick = onDecline,
                enabled = !isBusy,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("friends_decline_${request.friendshipId}"),
            ) {
                Icon(Icons.Rounded.Close, contentDescription = tr("ปฏิเสธ", "Decline"), tint = palette.dangerRed)
            }
        }
    }
}

@Composable
internal fun FriendsLoadingCard(palette: FriendsPalette) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        ) {
            CircularProgressIndicator(
                strokeWidth = 2.5.dp,
                color = palette.primaryPurple,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = tr("กำลังโหลดรายชื่อเพื่อน...", "Loading friends..."),
                fontFamily = NotoSansThaiFontFamily,
                fontSize = 13.sp,
                color = palette.textSecondary,
            )
        }
    }
}

@Composable
internal fun FriendsErrorCard(
    errorMessage: String,
    palette: FriendsPalette,
    onRetry: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.dangerRed.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = palette.dangerRed,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("เชื่อมต่อข้อมูลเพื่อนไม่สำเร็จ", "Could not sync friends"),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = palette.textPrimary,
                )
                Text(
                    text = errorMessage,
                    fontSize = 11.5.sp,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OutlinedButton(
                onClick = onRetry,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, palette.purpleBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = palette.primaryPurple, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(tr("ลองใหม่", "Retry"), fontSize = 12.sp, color = palette.primarySoftText, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun FriendsEmptyStateCard(
    mainTab: FriendsMainTab,
    hasSearchQuery: Boolean,
    statusFilter: PresenceStatus?,
    myCard: SourcePlayerCard,
    isSignedIn: Boolean,
    palette: FriendsPalette,
    onAddFriend: () -> Unit,
    onShowMyQr: () -> Unit,
    onSignInGoogle: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.friends_source_empty_chick),
                contentDescription = tr("ลูกเจี๊ยบ Pixel Art", "Pixel chick mascot"),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(66.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.5.dp, palette.purpleBorder, RoundedCornerShape(16.dp)),
            )
            Text(
                text = when {
                    hasSearchQuery -> tr("ไม่พบเพื่อนที่ค้นหา", "No Matching Friends")
                    mainTab == FriendsMainTab.ROOMS -> tr("ยังไม่มีห้องฟาร์มที่เปิดอยู่", "No Active Co-op Rooms")
                    mainTab == FriendsMainTab.REQUESTS -> tr("ไม่มีคำขอหรือคำเชิญค้างอยู่", "No Pending Requests or Invites")
                    statusFilter == PresenceStatus.IN_GAME -> tr("ยังไม่มีเพื่อนกำลังเล่นเกม", "No Friends In Game")
                    statusFilter == PresenceStatus.ONLINE -> tr("ยังไม่มีเพื่อนออนไลน์", "No Friends Online")
                    statusFilter == PresenceStatus.IDLE -> tr("ไม่มีเพื่อนที่ไม่ได้ใช้งาน", "No Idle Friends")
                    statusFilter == PresenceStatus.OFFLINE -> tr("ไม่มีเพื่อนที่ออฟไลน์", "No Offline Friends")
                    else -> tr("ยังไม่มีเพื่อนในรายชื่อ", "No Friends Added Yet")
                },
                fontFamily = NotoSansThaiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = palette.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = when {
                    !isSignedIn -> tr(
                        "เข้าสู่ระบบ Google เพื่อใช้รายชื่อเพื่อน สถานะเรียลไทม์ และเชิญเข้าฟาร์ม Co-op",
                        "Sign in with Google to sync friends, real-time presence, and Co-op invites.",
                    )
                    mainTab == FriendsMainTab.ROOMS -> tr(
                        "เมื่อเพื่อนเปิดฟาร์มเล่นแบบ Co-op ห้องจะแสดงที่นี่ให้เข้าร่วมทันที",
                        "When friends host a Stardew Co-op farm, you can join them directly here.",
                    )
                    else -> tr(
                        "รหัสเพื่อนของคุณคือ ${myCard.friendCode} — แตะเพิ่มเพื่อนหรือสแกน QR ได้เลย",
                        "Your Friend Code is ${myCard.friendCode} — tap Add Friend or scan a QR Code.",
                    )
                },
                fontSize = 12.sp,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
            )
            if (!isSignedIn) {
                Button(
                    onClick = onSignInGoogle,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryPurple),
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(tr("เข้าสู่ระบบ Google", "Sign in with Google"), color = Color.White, fontWeight = FontWeight.Bold)
                }
            } else if (mainTab == FriendsMainTab.FRIENDS && statusFilter == null && !hasSearchQuery) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onAddFriend,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryPurple),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text(tr("เพิ่มเพื่อนเลย", "Add Friend"), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onShowMyQr,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.purpleBorder),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text(tr("QR ของฉัน", "My QR"), color = palette.primarySoftText, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
