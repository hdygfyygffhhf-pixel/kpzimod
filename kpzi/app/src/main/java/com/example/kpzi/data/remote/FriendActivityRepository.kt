package com.example.kpzi.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

internal enum class FriendStatus { PLAYING, ONLINE, AWAY, OFFLINE }

internal data class FriendPresence(
    val lastSeenMs: Long,
    val lastActiveMs: Long,
    val playingSinceMs: Long?,
    val roomCode: String?,
    val roomCreatedAtMs: Long,
) {
    fun status(now: Long): FriendStatus = when {
        now - lastSeenMs >= 150_000L -> FriendStatus.OFFLINE
        playingSinceMs != null -> FriendStatus.PLAYING
        now - lastActiveMs >= 300_000L -> FriendStatus.AWAY
        else -> FriendStatus.ONLINE
    }
}

internal enum class RoomActionKind { INVITE, REQUEST }

internal data class FriendRoomAction(
    val id: String,
    val from: String,
    val to: String,
    val kind: RoomActionKind,
    val code: String,
    val roomCreatedAtMs: Long,
    val expiresAtMs: Long,
    val status: String,
    val grant: String?,
) {
    val host get() = if (kind == RoomActionKind.INVITE) from else to
    val guest get() = if (kind == RoomActionKind.INVITE) to else from
}

internal data class BlockedFriend(val uid: String, val name: String?)
internal data class FriendOptions(val muted: Set<String>, val notifyOnline: Set<String>)

internal class FriendActivityRepository(private val db: FirebaseFirestore) {
    private val presence = db.collection("kpzi_friend_presence")
    private val actions = db.collection("kpzi_friend_room_actions")
    private fun blocked(uid: String) = db.collection("users").document(uid).collection("blocked_friends")
    private fun prefs(uid: String) = db.collection("users").document(uid).collection("friend_options")

    suspend fun heartbeat(uid: String, lastActive: Long, playingSince: Long?, roomCode: String?, roomCreatedAt: Long) {
        val payload = mapOf(
            "updatedAt" to FieldValue.serverTimestamp(),
            "lastActive" to Timestamp(Date(lastActive)),
            "playingSince" to playingSince?.let { Timestamp(Date(it)) },
            "roomCode" to roomCode,
            "roomCreatedAt" to roomCreatedAt,
        )
        db.runTransaction { it.set(presence.document(uid), payload) }.await()
    }

    fun observePresence(ids: Set<String>): Flow<Map<String, FriendPresence>> {
        if (ids.isEmpty()) return flowOf(emptyMap())
        return combine(ids.map { uid ->
            presence.document(uid).snapshots().map { snap ->
                val seen = snap.getTimestamp("updatedAt")?.toDate()?.time
                uid to seen?.let {
                    FriendPresence(
                        it, snap.getTimestamp("lastActive")?.toDate()?.time ?: it,
                        snap.getTimestamp("playingSince")?.toDate()?.time, snap.getString("roomCode"),
                        snap.getLong("roomCreatedAt") ?: 0L,
                    )
                }
            }
        }) { pairs -> pairs.mapNotNull { (uid, value) -> value?.let { uid to it } }.toMap() }
    }

    fun observeActions(uid: String): Flow<List<FriendRoomAction>> =
        combine(listOf("from", "to").map { side ->
            actions.whereEqualTo(side, uid).snapshots().map { snapshot ->
                snapshot.documents.mapNotNull { it.toRoomAction() }
            }
        }) { lists -> lists.flatMap { it }.distinctBy { it.id } }

    fun observeOptions(uid: String): Flow<FriendOptions> = prefs(uid).snapshots().map { snap ->
        FriendOptions(
            snap.documents.filter { it.getBoolean("muted") == true }.mapTo(mutableSetOf()) { it.id },
            snap.documents.filter { it.getBoolean("notifyOnline") == true }.mapTo(mutableSetOf()) { it.id },
        )
    }

    fun observeBlocked(uid: String): Flow<List<BlockedFriend>> = blocked(uid).snapshots().map { snap ->
        snap.documents.map { BlockedFriend(it.id, it.getString("displayName")) }.sortedBy { it.name.orEmpty() }
    }

    suspend fun setOption(uid: String, target: String, field: String, value: Boolean) {
        prefs(uid).document(target).set(mapOf(field to value), SetOptions.merge()).await()
    }

    suspend fun block(uid: String, friend: FriendEntry) {
        db.batch().set(blocked(uid).document(friend.friendUid),
            mapOf("createdAt" to FieldValue.serverTimestamp(), "displayName" to friend.displayName))
            .delete(db.collection(FirestoreFriendsRepository.COLLECTION_FRIENDSHIPS).document(friend.friendshipId))
            .commit().await()
    }

    suspend fun unblock(uid: String, target: String) {
        blocked(uid).document(target).delete().await()
    }

    suspend fun createAction(from: String, to: String, kind: RoomActionKind, code: String, createdAt: Long, grant: String?) {
        val id = "${code}_${from}_${to}_${kind.name}"
        actions.document(id).set(mapOf(
            "from" to from, "to" to to, "kind" to kind.name, "code" to code,
            "roomCreatedAt" to createdAt, "status" to "PENDING", "grant" to grant,
            "createdAt" to FieldValue.serverTimestamp(),
            "expiresAt" to Timestamp(Date(System.currentTimeMillis() + 540_000L)),
        )).await()
    }

    suspend fun respond(id: String, status: String, grant: String? = null) {
        val changes = if (grant == null && status != "CANCELLED") mapOf("status" to status) else mapOf("status" to status, "grant" to grant)
        actions.document(id).update(changes).await()
    }

    private fun DocumentSnapshot.toRoomAction(): FriendRoomAction? {
        val expiry = getTimestamp("expiresAt")?.toDate()?.time ?: return null
        val kind = getString("kind")?.let { runCatching { RoomActionKind.valueOf(it) }.getOrNull() } ?: return null
        return FriendRoomAction(
            id, getString("from") ?: return null, getString("to") ?: return null, kind,
            getString("code") ?: return null, getLong("roomCreatedAt") ?: 0L, expiry,
            getString("status") ?: return null, getString("grant"),
        )
    }
}
