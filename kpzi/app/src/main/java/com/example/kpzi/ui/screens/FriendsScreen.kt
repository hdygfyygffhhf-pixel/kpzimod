package com.example.kpzi.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.kpzi.coop.CoopRoom
import com.example.kpzi.data.remote.BlockedFriend
import com.example.kpzi.data.remote.FriendEntry
import com.example.kpzi.data.remote.FriendPresence
import com.example.kpzi.data.remote.FriendQrCode
import com.example.kpzi.data.remote.FriendRequestEntry
import com.example.kpzi.data.remote.FriendRoomAction
import com.example.kpzi.data.remote.FriendStatus
import com.example.kpzi.data.remote.PlayerFriendCard
import com.example.kpzi.data.remote.RoomActionKind
import com.example.kpzi.ui.i18n.tr
import kotlinx.coroutines.delay

internal data class FriendsProfile(
    val uid: String,
    val name: String?,
    val email: String?,
    val photo: String? = null,
)

internal data class FriendsActivity(
    val presences: Map<String, FriendPresence> = emptyMap(),
    val invitations: List<FriendRoomAction> = emptyList(),
    val invitationRooms: Map<String, CoopRoom> = emptyMap(),
    val muted: Set<String> = emptySet(),
    val notifyOnline: Set<String> = emptySet(),
    val blocked: List<BlockedFriend> = emptyList(),
    val allowOfflineInvites: Boolean = false,
    val playingSince: Long? = null,
    val installedVersion: String? = null,
    val supportsPrivate: Boolean = false,
    val hostRoom: CoopRoom? = null,
    val loading: Boolean = false,
)

internal class FriendActionsCallbacks(
    val lookup: (String, Boolean, (List<PlayerFriendCard>, Boolean) -> Unit) -> Unit = { _, _, respond -> respond(emptyList(), false) },
    val invite: (FriendEntry) -> Unit = {},
    val requestEntry: (FriendEntry, CoopRoom) -> Unit = { _, _ -> },
    val respond: (FriendRoomAction, Boolean) -> Unit = { _, _ -> },
    val block: (FriendEntry) -> Unit = {},
    val mute: (FriendEntry, Boolean) -> Unit = { _, _ -> },
    val unblock: (BlockedFriend) -> Unit = {},
    val notifyOnline: (FriendEntry, Boolean) -> Unit = { _, _ -> },
    val allowOfflineInvites: (Boolean) -> Unit = {},
    val retry: () -> Unit = {},
    val host: () -> Unit = {},
)

@Composable
internal fun FriendsScreen(
    profile: FriendsProfile?,
    myPlayerCard: PlayerFriendCard?,
    friends: List<FriendEntry>,
    incomingRequests: List<FriendRequestEntry>,
    outgoingRequests: List<FriendRequestEntry>,
    openRooms: Map<String, CoopRoom>,
    isBusy: Boolean,
    onSendFriendRequest: (String) -> Unit,
    onAcceptRequest: (String) -> Unit,
    onDeclineOrCancelRequest: (String) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onJoinFriendRoom: (CoopRoom) -> Unit,
    onOpenGoogleAuth: () -> Unit,
    onShowMessage: (String) -> Unit,
    cloudError: Boolean = false,
    modifier: Modifier = Modifier,
    activity: FriendsActivity = FriendsActivity(),
    actions: FriendActionsCallbacks = FriendActionsCallbacks(),
    inboxSignal: Int = 0,
    onInboxOpened: () -> Unit = {},
) {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(10_000)
            value = System.currentTimeMillis()
        }
    }
    key(profile?.uid) {
        var searchResults by remember { mutableStateOf(emptyList<SourcePlayerCard>()) }
        var searchError by remember { mutableStateOf(false) }
        var searching by remember { mutableStateOf(false) }
        var lookupId by remember { mutableStateOf(0) }
        val latestMessage by rememberUpdatedState(onShowMessage)
        val searchFailed = tr("ค้นหาเพื่อนไม่สำเร็จ", "Could not search for friends")
        val lookup: (String, Boolean) -> Unit = { query, exact ->
            val request = ++lookupId
            searchError = false
            if (query.isBlank()) {
                searchResults = emptyList()
                searching = false
            } else {
                searching = !isBusy
                if (isBusy) latestMessage(searchFailed)
                else actions.lookup(query, exact) { cards, error ->
                    if (lookupId == request) {
                        searchResults = cards.map { it.toSourceCard() }
                        searchError = error
                        searching = false
                        if (error) latestMessage(searchFailed)
                    }
                }
            }
        }
        val friendByUid = friends.associateBy(FriendEntry::friendUid)
        val sourceFriends = friends.map { friend ->
            val room = openRooms[friend.friendUid]?.takeIf { !it.isClosed }
            val presence = activity.presences[friend.friendUid]
            SourceFriendEntry(
                friend = friend,
                room = room,
                presenceStatus = if (room != null) PresenceStatus.IN_GAME else presence?.status(now).toSourceStatus(),
                gameSessionStartedAtMs = presence?.playingSinceMs,
                lastSeenAtMs = presence?.lastSeenMs,
                notifyWhenOnline = friend.friendUid in activity.notifyOnline,
                muted = friend.friendUid in activity.muted,
                roomUnavailable = room != null &&
                    ((room.started && !room.hostOnline) || (room.hasPin && !activity.supportsPrivate)),
            )
        }
        val sourceCard = myPlayerCard?.toSourceCard(
            if (activity.playingSince != null) PresenceStatus.IN_GAME else PresenceStatus.ONLINE
        )
        val incoming = mutableListOf<CoopInvitationEntry>()
        val outgoing = mutableListOf<CoopInvitationEntry>()
        for (action in activity.invitations) {
            val uid = profile?.uid ?: continue
            if (action.from != uid && action.to != uid) continue
            val approved = action.kind == RoomActionKind.REQUEST && action.status == "APPROVED"
            val other = friendByUid[if (uid == action.from) action.to else action.from]
            if (other == null) continue
            val room = activity.invitationRooms[action.id]
            val status = when {
                action.status == "CANCELLED" -> CoopInvitationStatus.CANCELLED
                action.status == "DISMISSED" -> CoopInvitationStatus.CLOSED
                action.expiresAtMs <= now || room == null || room.isClosed -> CoopInvitationStatus.EXPIRED
                action.status == "APPROVED" && uid == action.to -> CoopInvitationStatus.ACCEPTED
                else -> CoopInvitationStatus.PENDING
            }
            val received = (action.to == uid && !approved) || (action.from == uid && approved)
            val item = CoopInvitationEntry(
                action = action,
                senderId = other.friendUid,
                senderName = other.displayName,
                senderPhotoUrl = other.photoUrl,
                recipientName = other.displayName,
                roomName = room?.roomName ?: tr("ฟาร์ม Co-op", "Co-op farm"),
                status = status,
                requiresApproval = received && action.kind == RoomActionKind.REQUEST && !approved,
                muted = other.friendUid in activity.muted,
            )
            (if (received) incoming else outgoing).add(item)
        }
        val roomActionById = activity.invitations.associateBy(FriendRoomAction::id)
        val unavailable = tr("ห้องนี้ยังเข้าไม่ได้", "This room is unavailable")
        SourceFriendsScreen(
            googleUser = profile,
            myPlayerCard = sourceCard,
            friends = sourceFriends,
            incomingRequests = incomingRequests,
            outgoingRequests = outgoingRequests,
            blockedUsers = activity.blocked.map { BlockedUserEntry(it, it.name ?: tr("ผู้เล่นที่บล็อก", "Blocked player")) },
            playerSearchResults = searchResults,
            isSearchingPlayers = searching,
            searchFailed = searchError,
            incomingInvitations = incoming.sortedByDescending { it.expiresAtMs },
            outgoingInvitations = outgoing.sortedByDescending { it.expiresAtMs },
            activeHostRoom = activity.hostRoom,
            localGameVersion = activity.installedVersion.orEmpty(),
            hasBlockingModIssues = false, // Co-op checks installed mods using the target room's requirements.
            allowOfflineInvites = activity.allowOfflineInvites,
            isBusy = isBusy,
            isFriendsLoading = activity.loading,
            friendsError = if (cloudError) tr("ซิงก์รายชื่อเพื่อนไม่สำเร็จ", "Could not sync friends") else null,
            onSearchPlayers = { lookup(it, false) },
            onSendFriendRequest = { query -> FriendQrCode.parse(query)?.let(onSendFriendRequest) },
            onSendFriendRequestToCard = { onSendFriendRequest(it.friendCode) },
            onAcceptRequest = onAcceptRequest,
            onDeclineOrCancelRequest = onDeclineOrCancelRequest,
            onRemoveFriend = onRemoveFriend,
            onBlockUser = { actions.block(it.friend) },
            onUnblockUser = { actions.unblock(it.entry) },
            onToggleFriendOnlineNotification = { actions.notifyOnline(it.friend, !it.notifyWhenOnline) },
            onJoinFriendRoom = { code, friendUid, invite ->
                if (invite != null) {
                    actions.respond(invite.action, true)
                } else {
                    val player = sourceFriends.firstOrNull { it.friendUid == friendUid }
                    val room = player?.room?.takeIf { it.code == code }
                    if (player == null || room == null || player.roomUnavailable || room.isFull) {
                        onShowMessage(unavailable)
                    } else if (room.hasPin || !room.isPublic) {
                        actions.requestEntry(player.friend, room)
                    } else {
                        onJoinFriendRoom(room)
                    }
                }
            },
            onInviteFriendToCoop = { actions.invite(it.friend) },
            onRequestHostToInvite = { actions.invite(it.friend) },
            onDeclineInvitation = { id -> roomActionById[id]?.let { actions.respond(it, false) } },
            onCancelInvitation = { id -> roomActionById[id]?.let { actions.respond(it, false) } },
            onToggleAllowOfflineInvites = actions.allowOfflineInvites,
            onOpenMultiplayerToHost = actions.host,
            onOpenGoogleAuth = onOpenGoogleAuth,
            onRetrySync = actions.retry,
            onShowMessage = onShowMessage,
            modifier = modifier,
            inboxSignal = inboxSignal,
            onInboxOpened = onInboxOpened,
            onScanCode = { lookup(it, true) },
            onToggleMute = { actions.mute(it.friend, !it.muted) },
        )
    }
}

private fun PlayerFriendCard.toSourceCard(status: PresenceStatus = PresenceStatus.OFFLINE) =
    SourcePlayerCard(userId, displayName, photoUrl, friendCode, status)

internal fun FriendStatus?.toSourceStatus() = when (this) {
    FriendStatus.PLAYING -> PresenceStatus.IN_GAME
    FriendStatus.ONLINE -> PresenceStatus.ONLINE
    FriendStatus.AWAY -> PresenceStatus.IDLE
    else -> PresenceStatus.OFFLINE
}
