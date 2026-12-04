package com.example.kpzi.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.kpzi.data.remote.FirestoreFriendsRepository
import com.example.kpzi.data.remote.FriendRequestEntry
import com.example.kpzi.coop.CoopRoom
import com.example.kpzi.ui.i18n.isEnglishLanguage
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalKpziColors
import com.example.ui.theme.NotoSansThaiFontFamily

@Composable
internal fun SourceFriendsScreen(
    googleUser: FriendsProfile?,
    myPlayerCard: SourcePlayerCard?,
    friends: List<SourceFriendEntry>,
    incomingRequests: List<FriendRequestEntry>,
    outgoingRequests: List<FriendRequestEntry>,
    blockedUsers: List<BlockedUserEntry>,
    playerSearchResults: List<SourcePlayerCard>,
    isSearchingPlayers: Boolean,
    searchFailed: Boolean,
    incomingInvitations: List<CoopInvitationEntry>,
    outgoingInvitations: List<CoopInvitationEntry>,
    activeHostRoom: CoopRoom?,
    localGameVersion: String,
    hasBlockingModIssues: Boolean,
    allowOfflineInvites: Boolean,
    isBusy: Boolean,
    isFriendsLoading: Boolean,
    friendsError: String?,
    onSearchPlayers: (String) -> Unit,
    onSendFriendRequest: (String) -> Unit,
    onSendFriendRequestToCard: (SourcePlayerCard) -> Unit,
    onAcceptRequest: (String) -> Unit,
    onDeclineOrCancelRequest: (String) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onBlockUser: (SourceFriendEntry) -> Unit,
    onUnblockUser: (BlockedUserEntry) -> Unit,
    onToggleFriendOnlineNotification: (SourceFriendEntry) -> Unit,
    onJoinFriendRoom: (String, String?, CoopInvitationEntry?) -> Unit,
    onInviteFriendToCoop: (SourceFriendEntry) -> Unit,
    onRequestHostToInvite: (SourceFriendEntry) -> Unit,
    onDeclineInvitation: (String) -> Unit,
    onCancelInvitation: (String) -> Unit,
    onToggleAllowOfflineInvites: (Boolean) -> Unit,
    onOpenMultiplayerToHost: () -> Unit,
    onOpenGoogleAuth: () -> Unit,
    onRetrySync: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    inboxSignal: Int = 0,
    onInboxOpened: () -> Unit = {},
    onScanCode: (String) -> Unit = {},
    onToggleMute: (SourceFriendEntry) -> Unit = {},
) {
    val ext = LocalKpziColors.current
    val palette = remember(ext.isDark) { friendsPalette(ext.isDark) }
    val isEnglish = isEnglishLanguage()
    val clipboard = LocalClipboardManager.current

    var mainTab by rememberSaveable { mutableStateOf(FriendsMainTab.FRIENDS) }
    var statusFilter by rememberSaveable { mutableStateOf<PresenceStatus?>(null) }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    var showAddFriendSheet by remember { mutableStateOf(false) }
    var showInvitePickerDialog by remember { mutableStateOf(false) }
    var showInviteHistorySheet by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }
    var lastScanned by remember { mutableStateOf<String?>(null) }
    var qrInitialTab by remember { mutableIntStateOf(0) }
    LaunchedEffect(inboxSignal, googleUser?.uid) {
        if (inboxSignal != 0 && googleUser != null) {
            showInviteHistorySheet = true
            onInboxOpened()
        }
    }
    var selectedFriendForDetail by remember { mutableStateOf<SourceFriendEntry?>(null) }
    var pendingRemoveFriend by remember { mutableStateOf<SourceFriendEntry?>(null) }
    var pendingBlockFriend by remember { mutableStateOf<SourceFriendEntry?>(null) }

    val activeIncomingInvites = remember(incomingInvitations) {
        val nowMs = System.currentTimeMillis()
        incomingInvitations.filter { it.isActivePending(nowMs) }
    }
    val totalRequestsBadgeCount = incomingRequests.size + activeIncomingInvites.count { !it.muted }

    val inGameFriends = remember(friends) { friends.filter { it.presenceStatus == PresenceStatus.IN_GAME } }
    val onlineFriends = remember(friends) { friends.filter { it.presenceStatus == PresenceStatus.ONLINE } }
    val idleFriends = remember(friends) { friends.filter { it.presenceStatus == PresenceStatus.IDLE } }
    val offlineFriends = remember(friends) { friends.filter { it.presenceStatus == PresenceStatus.OFFLINE } }
    val activeRoomsCount = remember(inGameFriends) { inGameFriends.count { it.hasAnyRoom } }

    val displayedFriends = remember(friends, mainTab, statusFilter, searchQuery) {
        filterFriendsForTab(
            friends = friends,
            tab = mainTab,
            statusFilter = statusFilter,
            searchQuery = searchQuery,
        )
    }

    val effectiveCard = myPlayerCard ?: if (googleUser != null) {
        SourcePlayerCard(
            userId = googleUser.uid,
            displayName = googleUser.name?.takeIf { it.isNotBlank() }
                ?: googleUser.email?.substringBefore('@')
                ?: tr("ชาวสวน", "Farmer"),
            photoUrl = googleUser.photo,
            friendCode = FirestoreFriendsRepository.friendCodeForUid(googleUser.uid),
            presenceStatus = PresenceStatus.ONLINE,
        )
    } else {
        SourcePlayerCard(
            userId = "",
            displayName = tr("ยังไม่เข้าสู่ระบบ", "Guest Farmer"),
            photoUrl = null,
            friendCode = "—",
            presenceStatus = PresenceStatus.OFFLINE,
        )
    }

    val handleInviteClick: (SourceFriendEntry) -> Unit = { friend ->
        if (activeHostRoom != null) {
            onInviteFriendToCoop(friend)
        } else {
            onRequestHostToInvite(friend)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        // Bottom Stardew lavender farm & windmill silhouette matching MyModsScreen
        PixelArtFarmSilhouette(
            palette = myModsPalette(palette.isDark),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(110.dp),
        )

        // Top starry Stardew night cottage Pixel Art backdrop softly blended into dark-purple surface
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.friends_source_banner),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (palette.isDark) 0.50f else 0.24f),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to palette.background.copy(alpha = if (palette.isDark) 0.24f else 0.42f),
                                0.55f to palette.background.copy(alpha = if (palette.isDark) 0.72f else 0.80f),
                                1.0f to palette.background,
                            ),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to palette.background.copy(alpha = if (palette.isDark) 0.62f else 0.55f),
                                0.55f to Color.Transparent,
                                1.0f to palette.background.copy(alpha = 0.20f),
                            ),
                        ),
                    ),
            )
            // Subtle crisp pixel stars in the upper twilight sky
            Canvas(modifier = Modifier.fillMaxSize()) {
                val starColor = if (palette.isDark) Color(0xFFE9D5FF) else palette.primaryPurple
                val px = 2.5.dp.toPx()
                val stars = listOf(
                    Triple(0.18f, 0.14f, 0.35f),
                    Triple(0.32f, 0.08f, 0.48f),
                    Triple(0.47f, 0.17f, 0.30f),
                    Triple(0.61f, 0.10f, 0.42f),
                    Triple(0.79f, 0.22f, 0.34f),
                )
                stars.forEach { (fx, fy, a) ->
                    drawRect(
                        color = starColor.copy(alpha = a),
                        topLeft = Offset(size.width * fx, size.height * fy),
                        size = Size(px, px),
                    )
                }
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Header Bar
            FriendsHeaderBar(
                palette = palette,
                notificationBadgeCount = totalRequestsBadgeCount,
                isSearchOpen = isSearchOpen,
                onToggleSearch = {
                    isSearchOpen = !isSearchOpen
                    if (!isSearchOpen) searchQuery = ""
                },
                onOpenInviteNotifications = { showInviteHistorySheet = true },
                onOpenAddFriend = {
                    onSearchPlayers("")
                    showAddFriendSheet = true
                },
            )

            // Expandable Search Bar
            AnimatedVisibility(
                visible = isSearchOpen || searchQuery.isNotEmpty(),
                enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(150)) + fadeOut(tween(150)),
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = tr("ค้นหาชื่อเพื่อน, รหัสเพื่อน, หรือชื่อฟาร์ม...", "Search friend, code, or farm..."),
                            fontFamily = NotoSansThaiFontFamily,
                            fontSize = 12.5.sp,
                            color = palette.textSecondary,
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = tr("ล้างคำค้น", "Clear"), tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    textStyle = TextStyle(fontFamily = NotoSansThaiFontFamily, fontSize = 12.sp, color = palette.textPrimary),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.surface,
                        unfocusedContainerColor = palette.surface,
                        focusedBorderColor = palette.primaryPurple,
                        unfocusedBorderColor = palette.border,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 5.dp)
                        .testTag("friends_search_input"),
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 0.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                // 2. Personal Account Card (Profile, Email, Status, My Friend Code + Copy + QR)
                item(key = "friends_account_card") {
                    FriendsAccountCard(
                        googleUser = googleUser,
                        myCard = effectiveCard,
                        palette = palette,
                        onCopyCode = {
                            clipboard.setText(AnnotatedString(effectiveCard.friendCode))
                            onShowMessage(
                                if (isEnglish) "Copied Friend Code ${effectiveCard.friendCode}"
                                else "คัดลอกรหัสเพื่อน ${effectiveCard.friendCode} แล้ว",
                            )
                        },
                        onOpenQr = {
                            qrInitialTab = 0
                            showQrDialog = true
                        },
                        onSignInClick = onOpenGoogleAuth,
                    )
                }

                // 3. 3 Filter Tabs (เพื่อน, ห้องเล่น, คำขอ)
                item(key = "friends_main_tabs") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MainTabPill(
                            selected = mainTab == FriendsMainTab.FRIENDS,
                            icon = Icons.Rounded.Group,
                            label = tr("เพื่อน (${friends.size})", "Friends (${friends.size})"),
                            showBadgeDot = false,
                            palette = palette,
                            onClick = { mainTab = FriendsMainTab.FRIENDS },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_friends"),
                        )
                        MainTabPill(
                            selected = mainTab == FriendsMainTab.ROOMS,
                            icon = Icons.Rounded.SportsEsports,
                            label = tr("ห้องเล่น ($activeRoomsCount)", "Rooms ($activeRoomsCount)"),
                            showBadgeDot = false,
                            palette = palette,
                            onClick = {
                                statusFilter = null
                                mainTab = FriendsMainTab.ROOMS
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_rooms"),
                        )
                        MainTabPill(
                            selected = mainTab == FriendsMainTab.REQUESTS,
                            icon = Icons.Rounded.PersonAdd,
                            label = tr("คำขอ ($totalRequestsBadgeCount)", "Requests ($totalRequestsBadgeCount)"),
                            showBadgeDot = totalRequestsBadgeCount > 0,
                            palette = palette,
                            onClick = {
                                statusFilter = null
                                mainTab = FriendsMainTab.REQUESTS
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_requests"),
                        )
                    }
                }

                // 4. 4 Status Summary Cards (Online, In-Game, Idle, Offline)
                item(key = "friends_status_summary") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusSummaryCard(
                            status = PresenceStatus.ONLINE,
                            label = tr("ออนไลน์", "Online"),
                            count = onlineFriends.size,
                            selected = mainTab == FriendsMainTab.FRIENDS && statusFilter == PresenceStatus.ONLINE,
                            palette = palette,
                            onClick = {
                                mainTab = FriendsMainTab.FRIENDS
                                statusFilter = if (statusFilter == PresenceStatus.ONLINE) null else PresenceStatus.ONLINE
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("status_card_online"),
                        )
                        StatusSummaryCard(
                            status = PresenceStatus.IN_GAME,
                            label = tr("กำลังเล่น", "Playing"),
                            count = inGameFriends.size,
                            selected = mainTab == FriendsMainTab.FRIENDS && statusFilter == PresenceStatus.IN_GAME,
                            palette = palette,
                            onClick = {
                                mainTab = FriendsMainTab.FRIENDS
                                statusFilter = if (statusFilter == PresenceStatus.IN_GAME) null else PresenceStatus.IN_GAME
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("status_card_in_game"),
                        )
                        StatusSummaryCard(
                            status = PresenceStatus.IDLE,
                            label = tr("ไม่ได้ใช้งาน", "Idle"),
                            count = idleFriends.size,
                            selected = mainTab == FriendsMainTab.FRIENDS && statusFilter == PresenceStatus.IDLE,
                            palette = palette,
                            onClick = {
                                mainTab = FriendsMainTab.FRIENDS
                                statusFilter = if (statusFilter == PresenceStatus.IDLE) null else PresenceStatus.IDLE
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("status_card_idle"),
                        )
                        StatusSummaryCard(
                            status = PresenceStatus.OFFLINE,
                            label = tr("ออฟไลน์", "Offline"),
                            count = offlineFriends.size,
                            selected = mainTab == FriendsMainTab.FRIENDS && statusFilter == PresenceStatus.OFFLINE,
                            palette = palette,
                            onClick = {
                                mainTab = FriendsMainTab.FRIENDS
                                statusFilter = if (statusFilter == PresenceStatus.OFFLINE) null else PresenceStatus.OFFLINE
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("status_card_offline"),
                        )
                    }
                }

                // Error State Card (real Firestore sync issue)
                if (!friendsError.isNullOrBlank()) {
                    item(key = "friends_error_card") {
                        FriendsErrorCard(
                            errorMessage = friendsError,
                            palette = palette,
                            onRetry = onRetrySync,
                        )
                    }
                }

                // Loading State Card
                if (isFriendsLoading && friends.isEmpty() && googleUser != null) {
                    item(key = "friends_loading_card") {
                        FriendsLoadingCard(palette = palette)
                    }
                }

                // Tab-specific content
                when (mainTab) {
                    FriendsMainTab.FRIENDS -> {
                        // Show urgent active Co-op invites inline at top of Friends tab too
                        if (activeIncomingInvites.isNotEmpty() && statusFilter == null) {
                            item(key = "friends_inline_invites_header") {
                                PresenceSectionHeader(
                                    status = PresenceStatus.IN_GAME,
                                    title = tr("คำเชิญเข้าฟาร์ม (${activeIncomingInvites.size})", "Farm Invites (${activeIncomingInvites.size})"),
                                    palette = palette,
                                )
                            }
                            items(activeIncomingInvites, key = { "inline_inv_${it.inviteId}" }) { invite ->
                                IncomingInviteBannerCard(
                                    invite = invite,
                                    palette = palette,
                                    isBusy = isBusy,
                                    isEnglish = isEnglish,
                                    onAccept = { onJoinFriendRoom(invite.roomCode, invite.senderId, invite) },
                                    onDecline = { onDeclineInvitation(invite.inviteId) },
                                )
                            }
                        }

                        if (!isFriendsLoading && displayedFriends.isEmpty()) {
                            item(key = "friends_empty") {
                                FriendsEmptyStateCard(
                                    mainTab = mainTab,
                                    hasSearchQuery = searchQuery.isNotBlank(),
                                    statusFilter = statusFilter,
                                    myCard = effectiveCard,
                                    isSignedIn = googleUser != null,
                                    palette = palette,
                                    onAddFriend = {
                                        onSearchPlayers("")
                                        showAddFriendSheet = true
                                    },
                                    onShowMyQr = {
                                        qrInitialTab = 0
                                        showQrDialog = true
                                    },
                                    onSignInGoogle = onOpenGoogleAuth,
                                )
                            }
                        } else if (displayedFriends.isNotEmpty()) {
                            val groupedInGame = displayedFriends.filter { it.presenceStatus == PresenceStatus.IN_GAME }
                            val groupedOnline = displayedFriends.filter { it.presenceStatus == PresenceStatus.ONLINE }
                            val groupedIdle = displayedFriends.filter { it.presenceStatus == PresenceStatus.IDLE }
                            val groupedOffline = displayedFriends.filter { it.presenceStatus == PresenceStatus.OFFLINE }

                            if (groupedInGame.isNotEmpty()) {
                                item(key = "sec_ingame") {
                                    PresenceSectionHeader(
                                        status = PresenceStatus.IN_GAME,
                                        title = tr("กำลังเล่นอยู่ (${groupedInGame.size})", "Playing Now (${groupedInGame.size})"),
                                        palette = palette,
                                        actionLabel = if (activeRoomsCount > 0) tr("ดูห้องเล่น ›", "View Rooms ›") else null,
                                        onActionClick = if (activeRoomsCount > 0) {
                                            {
                                                statusFilter = null
                                                mainTab = FriendsMainTab.ROOMS
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                }
                                item(key = "group_ingame") {
                                    GroupedFriendsContainer(palette = palette, highlighted = true) {
                                        groupedInGame.forEachIndexed { idx, friend ->
                                            if (idx > 0) {
                                                HorizontalDivider(
                                                    color = palette.border.copy(alpha = 0.6f),
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                )
                                            }
                                            PlayingFriendRowContent(
                                                friend = friend,
                                                palette = palette,
                                                isEnglish = isEnglish,
                                                localGameVersion = localGameVersion,
                                                hasBlockingModIssues = hasBlockingModIssues,
                                                isBusy = isBusy,
                                                onRowClick = { selectedFriendForDetail = friend },
                                                onJoinOrRequestRoom = {
                                                    friend.currentRoomCode?.let { code ->
                                                        onJoinFriendRoom(code, friend.friendUid, null)
                                                    }
                                                },
                                                onViewDetails = { selectedFriendForDetail = friend },
                                                onToggleNotification = { onToggleFriendOnlineNotification(friend) },
                                                onRemoveFriend = { pendingRemoveFriend = friend },
                                                onBlockUser = { pendingBlockFriend = friend },
                                            )
                                        }
                                    }
                                }
                            }

                            if (groupedOnline.isNotEmpty()) {
                                item(key = "sec_online") {
                                    PresenceSectionHeader(
                                        status = PresenceStatus.ONLINE,
                                        title = tr("ออนไลน์ (${groupedOnline.size})", "Online (${groupedOnline.size})"),
                                        palette = palette,
                                    )
                                }
                                item(key = "group_online") {
                                    GroupedFriendsContainer(palette = palette) {
                                        groupedOnline.forEachIndexed { idx, friend ->
                                            if (idx > 0) {
                                                HorizontalDivider(
                                                    color = palette.border.copy(alpha = 0.55f),
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                )
                                            }
                                            StandardFriendRowContent(
                                                friend = friend,
                                                palette = palette,
                                                isEnglish = isEnglish,
                                                hasActiveHostRoom = activeHostRoom != null,
                                                allowOfflineInvites = allowOfflineInvites,
                                                isBusy = isBusy,
                                                onRowClick = { selectedFriendForDetail = friend },
                                                onInviteClick = { handleInviteClick(friend) },
                                                onViewDetails = { selectedFriendForDetail = friend },
                                                onToggleNotification = { onToggleFriendOnlineNotification(friend) },
                                                onRemoveFriend = { pendingRemoveFriend = friend },
                                                onBlockUser = { pendingBlockFriend = friend },
                                            )
                                        }
                                    }
                                }
                            }

                            if (groupedIdle.isNotEmpty()) {
                                item(key = "sec_idle") {
                                    PresenceSectionHeader(
                                        status = PresenceStatus.IDLE,
                                        title = tr("ไม่ได้ใช้งาน (${groupedIdle.size})", "Idle (${groupedIdle.size})"),
                                        palette = palette,
                                    )
                                }
                                item(key = "group_idle") {
                                    GroupedFriendsContainer(palette = palette) {
                                        groupedIdle.forEachIndexed { idx, friend ->
                                            if (idx > 0) {
                                                HorizontalDivider(
                                                    color = palette.border.copy(alpha = 0.55f),
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                )
                                            }
                                            StandardFriendRowContent(
                                                friend = friend,
                                                palette = palette,
                                                isEnglish = isEnglish,
                                                hasActiveHostRoom = activeHostRoom != null,
                                                allowOfflineInvites = allowOfflineInvites,
                                                isBusy = isBusy,
                                                onRowClick = { selectedFriendForDetail = friend },
                                                onInviteClick = { handleInviteClick(friend) },
                                                onViewDetails = { selectedFriendForDetail = friend },
                                                onToggleNotification = { onToggleFriendOnlineNotification(friend) },
                                                onRemoveFriend = { pendingRemoveFriend = friend },
                                                onBlockUser = { pendingBlockFriend = friend },
                                            )
                                        }
                                    }
                                }
                            }

                            if (groupedOffline.isNotEmpty()) {
                                item(key = "sec_offline") {
                                    PresenceSectionHeader(
                                        status = PresenceStatus.OFFLINE,
                                        title = tr("ออฟไลน์ (${groupedOffline.size})", "Offline (${groupedOffline.size})"),
                                        palette = palette,
                                    )
                                }
                                item(key = "group_offline") {
                                    GroupedFriendsContainer(palette = palette, dimmed = true) {
                                        groupedOffline.forEachIndexed { idx, friend ->
                                            if (idx > 0) {
                                                HorizontalDivider(
                                                    color = palette.border.copy(alpha = 0.45f),
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                )
                                            }
                                            StandardFriendRowContent(
                                                friend = friend,
                                                palette = palette,
                                                isEnglish = isEnglish,
                                                hasActiveHostRoom = activeHostRoom != null,
                                                allowOfflineInvites = allowOfflineInvites,
                                                isBusy = isBusy,
                                                onRowClick = { selectedFriendForDetail = friend },
                                                onInviteClick = { handleInviteClick(friend) },
                                                onViewDetails = { selectedFriendForDetail = friend },
                                                onToggleNotification = { onToggleFriendOnlineNotification(friend) },
                                                onRemoveFriend = { pendingRemoveFriend = friend },
                                                onBlockUser = { pendingBlockFriend = friend },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Compact Offline Invites Switch + Subtle Stardew Valley Co-op Pixel Art Strip
                        if (googleUser != null) {
                            item(key = "offline_invite_toggle") {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.surface,
                                    border = BorderStroke(1.dp, palette.border),
                                    modifier = Modifier.padding(top = 2.dp),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(palette.softPurpleContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                                contentDescription = null,
                                                tint = palette.primaryPurple,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tr("เชิญเพื่อนเวลาออฟไลน์", "Invite Friends While Offline"),
                                                fontFamily = NotoSansThaiFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                color = palette.textPrimary,
                                            )
                                            Text(
                                                text = tr(
                                                    "เปิดให้ชวนเพื่อนที่ออฟไลน์ไว้ล่วงหน้าได้",
                                                    "Allow queuing invites while friends are offline",
                                                ),
                                                fontSize = 10.5.sp,
                                                color = palette.textSecondary,
                                                lineHeight = 13.sp,
                                            )
                                        }
                                        Switch(
                                            checked = allowOfflineInvites,
                                            onCheckedChange = onToggleAllowOfflineInvites,
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = palette.primaryPurple,
                                            ),
                                            modifier = Modifier.testTag("friends_offline_invite_switch"),
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "stardew_bottom_accent") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, palette.purpleBorder.copy(alpha = 0.36f), RoundedCornerShape(12.dp)),
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_multiplayer_banner),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .alpha(if (palette.isDark) 0.40f else 0.24f),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    palette.background.copy(alpha = 0.72f),
                                                    palette.background.copy(alpha = 0.16f),
                                                    palette.background.copy(alpha = 0.86f),
                                                ),
                                            ),
                                        ),
                                )
                            }
                        }
                    }

                    FriendsMainTab.ROOMS -> {
                        if (displayedFriends.isEmpty()) {
                            item(key = "rooms_empty") {
                                FriendsEmptyStateCard(
                                    mainTab = mainTab,
                                    hasSearchQuery = searchQuery.isNotBlank(),
                                    statusFilter = null,
                                    myCard = effectiveCard,
                                    isSignedIn = googleUser != null,
                                    palette = palette,
                                    onAddFriend = {
                                        onSearchPlayers("")
                                        showAddFriendSheet = true
                                    },
                                    onShowMyQr = {
                                        qrInitialTab = 0
                                        showQrDialog = true
                                    },
                                    onSignInGoogle = onOpenGoogleAuth,
                                )
                            }
                        } else {
                            item(key = "rooms_header") {
                                PresenceSectionHeader(
                                    status = PresenceStatus.IN_GAME,
                                    title = tr("ฟาร์มที่เปิดเล่นอยู่ (${displayedFriends.size})", "Joinable Farm Rooms (${displayedFriends.size})"),
                                    palette = palette,
                                )
                            }
                            item(key = "rooms_group") {
                                GroupedFriendsContainer(palette = palette, highlighted = true) {
                                    displayedFriends.forEachIndexed { idx, friend ->
                                        if (idx > 0) {
                                            HorizontalDivider(
                                                color = palette.border.copy(alpha = 0.6f),
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                            )
                                        }
                                        PlayingFriendRowContent(
                                            friend = friend,
                                            palette = palette,
                                            isEnglish = isEnglish,
                                            localGameVersion = localGameVersion,
                                            hasBlockingModIssues = hasBlockingModIssues,
                                            isBusy = isBusy,
                                            onRowClick = { selectedFriendForDetail = friend },
                                            onJoinOrRequestRoom = {
                                                friend.currentRoomCode?.let { code ->
                                                    onJoinFriendRoom(code, friend.friendUid, null)
                                                }
                                            },
                                            onViewDetails = { selectedFriendForDetail = friend },
                                            onToggleNotification = { onToggleFriendOnlineNotification(friend) },
                                            onRemoveFriend = { pendingRemoveFriend = friend },
                                            onBlockUser = { pendingBlockFriend = friend },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    FriendsMainTab.REQUESTS -> {
                        val hasAnyRequestItem = activeIncomingInvites.isNotEmpty() ||
                            incomingRequests.isNotEmpty() ||
                            outgoingRequests.isNotEmpty()

                        if (!hasAnyRequestItem) {
                            item(key = "requests_empty") {
                                FriendsEmptyStateCard(
                                    mainTab = mainTab,
                                    hasSearchQuery = false,
                                    statusFilter = null,
                                    myCard = effectiveCard,
                                    isSignedIn = googleUser != null,
                                    palette = palette,
                                    onAddFriend = {
                                        onSearchPlayers("")
                                        showAddFriendSheet = true
                                    },
                                    onShowMyQr = {
                                        qrInitialTab = 0
                                        showQrDialog = true
                                    },
                                    onSignInGoogle = onOpenGoogleAuth,
                                )
                            }
                        } else {
                            if (activeIncomingInvites.isNotEmpty()) {
                                item(key = "req_tab_invites") {
                                    PresenceSectionHeader(
                                        status = PresenceStatus.IN_GAME,
                                        title = tr("คำเชิญเล่น Co-op (${activeIncomingInvites.size})", "Co-op Invitations (${activeIncomingInvites.size})"),
                                        palette = palette,
                                    )
                                }
                                items(activeIncomingInvites, key = { "req_inv_${it.inviteId}" }) { invite ->
                                    IncomingInviteBannerCard(
                                        invite = invite,
                                        palette = palette,
                                        isBusy = isBusy,
                                        isEnglish = isEnglish,
                                        onAccept = { onJoinFriendRoom(invite.roomCode, invite.senderId, invite) },
                                        onDecline = { onDeclineInvitation(invite.inviteId) },
                                    )
                                }
                            }

                            if (incomingRequests.isNotEmpty()) {
                                item(key = "req_tab_incoming") {
                                    PresenceSectionHeader(
                                        status = PresenceStatus.ONLINE,
                                        title = tr("คำขอเป็นเพื่อนที่ได้รับ (${incomingRequests.size})", "Incoming Friend Requests (${incomingRequests.size})"),
                                        palette = palette,
                                    )
                                }
                                items(incomingRequests, key = { "in_req_${it.friendshipId}" }) { req ->
                                    IncomingRequestRow(
                                        request = req,
                                        palette = palette,
                                        isBusy = isBusy,
                                        onAccept = { onAcceptRequest(req.friendshipId) },
                                        onDecline = { onDeclineOrCancelRequest(req.friendshipId) },
                                    )
                                }
                            }

                            if (outgoingRequests.isNotEmpty()) {
                                item(key = "req_tab_outgoing") {
                                    PresenceSectionHeader(
                                        status = PresenceStatus.OFFLINE,
                                        title = tr("คำขอที่ส่งออกไป (${outgoingRequests.size})", "Sent Friend Requests (${outgoingRequests.size})"),
                                        palette = palette,
                                    )
                                }
                                items(outgoingRequests, key = { "out_req_${it.friendshipId}" }) { req ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.surface,
                                        border = BorderStroke(1.dp, palette.border),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            FriendAvatarWithPresence(
                                                displayName = req.displayName,
                                                photoUrl = req.photoUrl,
                                                presenceStatus = PresenceStatus.OFFLINE,
                                                palette = palette,
                                                sizeDp = 32,
                                                showDot = false,
                                                dimOffline = false,
                                                squircle = true,
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = req.displayName,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.5.sp,
                                                    color = palette.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "${req.friendCode} • ${tr("รอการตอบรับ", "Pending")}",
                                                    fontSize = 10.5.sp,
                                                    color = palette.textSecondary,
                                                )
                                            }
                                            TextButton(
                                                onClick = { onDeclineOrCancelRequest(req.friendshipId) },
                                                enabled = !isBusy,
                                                modifier = Modifier.minimumInteractiveComponentSize().testTag("friends_cancel_${req.friendshipId}"),
                                            ) {
                                                Text(tr("ยกเลิก", "Cancel"), color = palette.dangerRed, fontSize = 11.sp)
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

    // Native Friend Detail Bottom Sheet
    selectedFriendForDetail?.let { currentSelection ->
        val liveFriend = friends.firstOrNull { it.friendshipId == currentSelection.friendshipId }
        if (liveFriend == null) {
            selectedFriendForDetail = null
        } else {
            FriendDetailModalBottomSheet(
                friend = liveFriend,
                palette = palette,
                localGameVersion = localGameVersion,
                hasBlockingModIssues = hasBlockingModIssues,
                hasActiveHostRoom = activeHostRoom != null,
                isBusy = isBusy,
                onDismiss = { selectedFriendForDetail = null },
                onJoinGame = { target ->
                    selectedFriendForDetail = null
                    target.currentRoomCode?.let { code ->
                        onJoinFriendRoom(code, target.friendUid, null)
                    }
                },
                onInviteToPlay = { target ->
                    selectedFriendForDetail = null
                    handleInviteClick(target)
                },
                onToggleOnlineNotification = onToggleFriendOnlineNotification,
                onToggleMute = onToggleMute,
                onRemoveFriend = { target ->
                    selectedFriendForDetail = null
                    onRemoveFriend(target.friendshipId)
                },
                onBlockUser = { target ->
                    selectedFriendForDetail = null
                    onBlockUser(target)
                },
                onShowMessage = onShowMessage,
            )
        }
    }

    pendingRemoveFriend?.let { target ->
        RemoveFriendConfirmDialog(
            friend = target,
            palette = palette,
            onConfirm = {
                pendingRemoveFriend = null
                onRemoveFriend(target.friendshipId)
            },
            onDismiss = { pendingRemoveFriend = null },
        )
    }

    pendingBlockFriend?.let { target ->
        BlockUserConfirmDialog(
            friend = target,
            palette = palette,
            onConfirm = {
                pendingBlockFriend = null
                onBlockUser(target)
            },
            onDismiss = { pendingBlockFriend = null },
        )
    }

    if (showAddFriendSheet) {
        AddFriendModalBottomSheet(
            palette = palette,
            myCard = effectiveCard,
            isSignedIn = googleUser != null,
            existingFriends = friends,
            incomingRequests = incomingRequests,
            outgoingRequests = outgoingRequests,
            searchResults = playerSearchResults,
            searchFailed = searchFailed,
            lastScanned = lastScanned,
            blockedUsers = blockedUsers,
            isSearching = isSearchingPlayers,
            isBusy = isBusy,
            onSearchQuery = onSearchPlayers,
            onSendByInput = onSendFriendRequest,
            onSendToCard = onSendFriendRequestToCard,
            onAcceptRequest = onAcceptRequest,
            onCancelRequest = onDeclineOrCancelRequest,
            onUnblockUser = onUnblockUser,
            onOpenQrCenter = { initialTab ->
                qrInitialTab = initialTab
                showQrDialog = true
            },
            onShowMessage = onShowMessage,
            onDismiss = { showAddFriendSheet = false; lastScanned = null },
        )
    }

    if (showInvitePickerDialog) {
        InviteFriendsPickerDialog(
            friends = friends,
            activeHostRoom = activeHostRoom,
            allowOfflineInvites = allowOfflineInvites,
            palette = palette,
            isBusy = isBusy,
            onInviteFriend = onInviteFriendToCoop,
            onOpenMultiplayerToHost = onOpenMultiplayerToHost,
            onDismiss = { showInvitePickerDialog = false },
        )
    }

    if (showInviteHistorySheet) {
        InvitationHistoryModalSheet(
            incomingInvitations = incomingInvitations,
            outgoingInvitations = outgoingInvitations,
            palette = palette,
            isBusy = isBusy,
            onAcceptInvite = { inv -> onJoinFriendRoom(inv.roomCode, inv.senderId, inv) },
            onDeclineInvite = onDeclineInvitation,
            onCancelInvite = onCancelInvitation,
            onDismiss = { showInviteHistorySheet = false },
        )
    }

    if (showQrDialog) {
        FriendQrCenterDialog(
            myCard = effectiveCard,
            palette = palette,
            initialTab = qrInitialTab,
            onQrScanned = { scannedPayload ->
                lastScanned = scannedPayload
                onScanCode(scannedPayload)
                showAddFriendSheet = true
            },
            onShowMessage = onShowMessage,
            onDismiss = { showQrDialog = false },
        )
    }
}

@Composable
private fun FriendsHeaderBar(
    palette: FriendsPalette,
    notificationBadgeCount: Int,
    isSearchOpen: Boolean,
    onToggleSearch: () -> Unit,
    onOpenInviteNotifications: () -> Unit,
    onOpenAddFriend: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 5.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tr("เพื่อน", "Friends"),
                fontFamily = NotoSansThaiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = tr(
                    "จัดการเพื่อน ชวนเล่น และดูสถานะการเล่น",
                    "Manage friends, invite & live status",
                ),
                fontSize = 10.5.sp,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(onClick = onToggleSearch)
                .testTag("friends_search_toggle"),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = CircleShape,
                color = if (isSearchOpen) palette.primaryPurple else palette.glassSurface,
                border = BorderStroke(
                    1.dp,
                    if (isSearchOpen) palette.primaryPurple else palette.purpleBorder.copy(alpha = 0.55f),
                ),
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = tr("ค้นหาเพื่อน", "Search Friends"),
                        tint = if (isSearchOpen) Color.White else palette.textPrimary,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(onClick = onOpenInviteNotifications)
                .testTag("friends_notifications_button"),
            contentAlignment = Alignment.Center,
        ) {
            Box {
                Surface(
                    shape = CircleShape,
                    color = palette.glassSurface,
                    border = BorderStroke(1.dp, palette.purpleBorder.copy(alpha = 0.55f)),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = tr("แจ้งเตือนคำเชิญ", "Invite Notifications"),
                            tint = palette.textPrimary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                if (notificationBadgeCount > 0) {
                    SmallNotificationBadge(
                        count = notificationBadgeCount,
                        color = palette.secondaryPurple,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 3.dp, y = (-3).dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(999.dp))
                .clickable(onClick = onOpenAddFriend)
                .testTag("friends_header_add_button"),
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
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = tr("เพิ่มเพื่อน", "Add"),
                        fontFamily = NotoSansThaiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun FriendsAccountCard(
    googleUser: FriendsProfile?,
    myCard: SourcePlayerCard,
    palette: FriendsPalette,
    onCopyCode: () -> Unit,
    onOpenQr: () -> Unit,
    onSignInClick: () -> Unit,
) {
    val status = if (googleUser == null) PresenceStatus.OFFLINE else myCard.presenceStatus
    val statusColor = palette.presenceColor(status)
    val statusText = when {
        googleUser == null -> tr("ยังไม่ได้เข้าสู่ระบบ", "Signed out")
        status == PresenceStatus.IN_GAME -> tr("กำลังเล่น Stardew Valley", "Playing Stardew Valley")
        status == PresenceStatus.IDLE -> tr("ไม่ได้ใช้งาน", "Idle")
        status == PresenceStatus.ONLINE -> tr("ออนไลน์", "Online")
        else -> tr("ออฟไลน์", "Offline")
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("friends_account_card"),
        shape = RoundedCornerShape(15.dp),
        color = palette.glassSurface,
        border = BorderStroke(1.dp, palette.purpleBorder.copy(alpha = 0.72f)),
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FriendAvatarWithPresence(
                    displayName = myCard.displayName,
                    photoUrl = myCard.photoUrl,
                    presenceStatus = status,
                    palette = palette,
                    sizeDp = 40,
                    dimOffline = false,
                    squircle = true,
                )

                Column(
                    modifier = Modifier.weight(0.92f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = myCard.displayName,
                        fontFamily = NotoSansThaiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val email = googleUser?.email?.takeIf { it.isNotBlank() }
                    if (email != null) {
                        Text(
                            text = email,
                            fontSize = 10.sp,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusColor),
                        )
                        Text(
                            text = statusText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor,
                            maxLines = 1,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(36.dp)
                        .background(palette.border),
                )

                Column(
                    modifier = Modifier.weight(1.18f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(
                        text = tr("รหัสเพื่อนของฉัน", "My Friend Code"),
                        fontFamily = NotoSansThaiFontFamily,
                        fontSize = 10.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = googleUser != null, onClick = onCopyCode)
                                .testTag("my_friend_code_copy_pill"),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = palette.surfaceSubtle,
                                border = BorderStroke(1.dp, palette.purpleBorder),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = myCard.friendCode,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = if (myCard.friendCode.length > 10) 10.sp else 11.sp,
                                        color = palette.textPrimary,
                                        modifier = Modifier.weight(1f, fill = false),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = tr("คัดลอกรหัสเพื่อน", "Copy Friend Code"),
                                        tint = palette.primarySoftText,
                                        modifier = Modifier.size(12.dp).testTag("friend_copy_icon"),
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = googleUser != null, onClick = onOpenQr)
                                .testTag("account_qr_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = palette.softPurpleContainer,
                                border = BorderStroke(1.dp, palette.purpleBorder.copy(alpha = 0.7f)),
                                modifier = Modifier.size(28.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCode2,
                                        contentDescription = tr("QR Code ของฉัน", "My QR Code"),
                                        tint = palette.primarySoftText,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (googleUser == null) {
                HorizontalDivider(color = palette.border)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = tr(
                            "เข้าสู่ระบบ Google เพื่อใช้งานระบบเพื่อนและเชิญเล่น",
                            "Sign in with Google for friends & invites",
                        ),
                        fontSize = 10.5.sp,
                        color = palette.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = onSignInClick,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryPurple),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("friends_login_required_button"),
                    ) {
                        Text(tr("เข้าสู่ระบบ", "Sign In"), fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MainTabPill(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    showBadgeDot: Boolean,
    palette: FriendsPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color.Transparent,
            border = BorderStroke(
                1.dp,
                if (selected) Color.White.copy(alpha = 0.16f) else palette.border,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (selected) palette.primaryButtonBrush()
                        else Brush.verticalGradient(listOf(palette.surface, palette.surface)),
                    )
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.5.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) Color.White else palette.textSecondary,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = label,
                        fontFamily = NotoSansThaiFontFamily,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = if (selected) Color.White else palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (showBadgeDot) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (selected) Color.White else palette.secondaryPurple),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusSummaryCard(
    status: PresenceStatus,
    label: String,
    count: Int,
    selected: Boolean,
    palette: FriendsPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val indicatorColor = palette.presenceColor(status)
    val bgColor by animateColorAsState(
        targetValue = if (selected) palette.softPurpleContainer else palette.surface,
        animationSpec = tween(150),
        label = "status_card_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) indicatorColor.copy(alpha = 0.72f) else palette.border,
        animationSpec = tween(150),
        label = "status_card_border",
    )

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(indicatorColor.copy(alpha = if (palette.isDark) 0.18f else 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    when (status) {
                        PresenceStatus.IN_GAME -> Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            tint = indicatorColor,
                            modifier = Modifier.size(11.dp),
                        )
                        PresenceStatus.IDLE -> Icon(
                            imageVector = Icons.Rounded.NightlightRound,
                            contentDescription = null,
                            tint = indicatorColor,
                            modifier = Modifier.size(10.dp),
                        )
                        else -> Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(indicatorColor),
                        )
                    }
                }

                AnimatedContent(
                    targetState = count,
                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) },
                    label = "status_count_anim",
                ) { targetCount ->
                    Text(
                        text = tr("$targetCount คน", "$targetCount"),
                        fontFamily = NotoSansThaiFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                    )
                }
            }

            Text(
                text = label,
                fontFamily = NotoSansThaiFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                color = if (selected) palette.primarySoftText else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SmallNotificationBadge(
    count: Int,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = color,
    ) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}
