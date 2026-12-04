package com.example.kpzi.ui.screens

import android.net.Uri
import com.example.kpzi.coop.CoopRoom
import com.example.kpzi.data.remote.BlockedFriend
import com.example.kpzi.data.remote.FirestoreFriendsRepository
import com.example.kpzi.data.remote.FriendEntry
import com.example.kpzi.data.remote.FriendRoomAction

internal enum class PresenceStatus { IN_GAME, ONLINE, IDLE, OFFLINE }
internal enum class FriendsMainTab { FRIENDS, ROOMS, REQUESTS }
internal enum class FriendRoomJoinAction { JOIN_NOW, REQUEST_TO_JOIN, ROOM_FULL, VERSION_MISMATCH, MODS_INCOMPATIBLE, SOLO_NO_ROOM }
internal enum class CoopInvitationStatus { PENDING, ACCEPTED, EXPIRED, CANCELLED, CLOSED }

internal data class SourcePlayerCard(
    val userId: String,
    val displayName: String,
    val photoUrl: String?,
    val friendCode: String,
    val presenceStatus: PresenceStatus,
)

internal data class BlockedUserEntry(val entry: BlockedFriend, val displayName: String) {
    val blockedUid get() = entry.uid
    val friendshipId get() = entry.uid
}

internal data class SourceFriendEntry(
    val friend: FriendEntry,
    val room: CoopRoom?,
    val presenceStatus: PresenceStatus,
    val gameSessionStartedAtMs: Long?,
    val lastSeenAtMs: Long?,
    val notifyWhenOnline: Boolean,
    val muted: Boolean,
    val roomUnavailable: Boolean,
) {
    val friendUid get() = friend.friendUid
    val friendshipId get() = friend.friendshipId
    val displayName get() = friend.displayName
    val photoUrl get() = friend.photoUrl
    val friendCode get() = friend.friendCode
    val connectedAtMs get() = friend.connectedAtMs
    val currentRoomCode get() = room?.code
    val currentRoomName get() = room?.roomName
    val currentPlayers get() = room?.players
    val maxPlayers get() = room?.maxPlayers
    val gameVersion get() = room?.gameVersion
    val currentGameName get() = "Stardew Valley".takeIf { presenceStatus == PresenceStatus.IN_GAME }
    val hasAnyRoom get() = room != null
    val isPrivateOrLockedRoom get() = room?.let { it.hasPin || !it.isPublic } == true
}

internal data class CoopInvitationEntry(
    val action: FriendRoomAction,
    val senderId: String,
    val senderName: String,
    val senderPhotoUrl: String?,
    val recipientName: String,
    val roomName: String,
    val status: CoopInvitationStatus,
    val requiresApproval: Boolean,
    val muted: Boolean,
) {
    val inviteId get() = action.id
    val roomCode get() = action.code
    val expiresAtMs get() = action.expiresAtMs
    val gameName get() = "Stardew Valley"

    fun isExpired(nowMs: Long = System.currentTimeMillis()) = expiresAtMs <= nowMs
    fun isActivePending(nowMs: Long = System.currentTimeMillis()) = status == CoopInvitationStatus.PENDING && !isExpired(nowMs)
}

internal fun normalizeFriendCodeInput(input: String) = FirestoreFriendsRepository.normalizeFriendCodeInput(input)

internal fun evaluateFriendRoomJoinAction(friend: SourceFriendEntry, localGameVersion: String?, hasBlockingModIssues: Boolean) = when {
    friend.room == null || friend.roomUnavailable -> FriendRoomJoinAction.SOLO_NO_ROOM
    friend.room.isFull -> FriendRoomJoinAction.ROOM_FULL
    !localGameVersion.isNullOrBlank() && !friend.gameVersion.isNullOrBlank() && localGameVersion != friend.gameVersion ->
        FriendRoomJoinAction.VERSION_MISMATCH
    hasBlockingModIssues -> FriendRoomJoinAction.MODS_INCOMPATIBLE
    friend.isPrivateOrLockedRoom -> FriendRoomJoinAction.REQUEST_TO_JOIN
    else -> FriendRoomJoinAction.JOIN_NOW
}

internal fun filterFriendsForTab(friends: List<SourceFriendEntry>, tab: FriendsMainTab, statusFilter: PresenceStatus?,
                                searchQuery: String): List<SourceFriendEntry> {
    val query = searchQuery.trim()
    return friends.filter { entry ->
        val matchesTab = when (tab) {
            FriendsMainTab.ROOMS -> entry.hasAnyRoom
            FriendsMainTab.FRIENDS -> statusFilter == null || entry.presenceStatus == statusFilter
            FriendsMainTab.REQUESTS -> false
        }
        matchesTab && (query.isEmpty() || listOf(entry.displayName, entry.friendCode, entry.currentRoomName, entry.currentGameName)
            .any { it?.contains(query, ignoreCase = true) == true })
    }
}

internal fun safeFriendAvatar(url: String?): String? {
    val uri = url?.let(Uri::parse) ?: return null
    val host = uri.host ?: return null
    return url.takeIf { uri.scheme == "https" && (host == "googleusercontent.com" || host.endsWith(".googleusercontent.com")) }
}
