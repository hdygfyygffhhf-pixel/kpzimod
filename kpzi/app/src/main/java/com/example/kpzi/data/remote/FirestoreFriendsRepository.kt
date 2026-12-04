package com.example.kpzi.data.remote

import androidx.annotation.Keep
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.Locale

@Keep
@IgnoreExtraProperties
data class CloudPlayerCard(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val friendCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudFriendship(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val requesterId: String = "",
    val recipientId: String = "",
    val requesterName: String = "",
    val requesterPhotoUrl: String? = null,
    val requesterFriendCode: String = "",
    val recipientName: String = "",
    val recipientPhotoUrl: String? = null,
    val recipientFriendCode: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class PlayerFriendCard(
    val userId: String,
    val displayName: String,
    val photoUrl: String?,
    val friendCode: String,
)

data class FriendEntry(
    val friendshipId: String,
    val friendUid: String,
    val displayName: String,
    val photoUrl: String?,
    val friendCode: String,
    val connectedAtMs: Long,
)

data class FriendRequestEntry(
    val friendshipId: String,
    val otherUid: String,
    val displayName: String,
    val photoUrl: String?,
    val friendCode: String,
    val isIncoming: Boolean,
    val createdAtMs: Long,
)

sealed interface SendFriendRequestOutcome {
    data class Sent(val recipientName: String, val friendCode: String) : SendFriendRequestOutcome
    data class AlreadyFriends(val friendName: String) : SendFriendRequestOutcome
    data class AlreadyPendingOutgoing(val recipientName: String) : SendFriendRequestOutcome
    data class IncomingRequestExists(val senderName: String, val friendshipId: String) : SendFriendRequestOutcome
    data class InvalidCode(val reasonTh: String, val reasonEn: String) : SendFriendRequestOutcome
    data class NotFound(val friendCode: String) : SendFriendRequestOutcome
    data class SelfCode(val friendCode: String) : SendFriendRequestOutcome
    data class Failure(val reasonTh: String, val reasonEn: String) : SendFriendRequestOutcome
}

class FirestoreFriendsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireCurrentUser(): FirebaseUser {
        return auth.currentUser
            ?: throw IllegalStateException("Google Sign-In required for Friends.")
    }

    suspend fun ensurePlayerCard(user: FirebaseUser): Result<PlayerFriendCard> {
        val uid = user.uid
        val path = "$COLLECTION_PLAYER_CARDS/$uid"
        return try {
            val signedIn = requireCurrentUser()
            check(signedIn.uid == uid) { "Signed-in user mismatch while ensuring player card." }

            val safeName = resolveSafeDisplayName(user)
            val safePhoto = user.photoUrl?.toString()?.trim()?.takeIf { it.isNotBlank() }?.take(500)
            val deterministicCode = friendCodeForUid(uid)

            val docRef = db.collection(COLLECTION_PLAYER_CARDS).document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "photoUrl" to safePhoto,
                    "friendCode" to deterministicCode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
                Result.success(
                    PlayerFriendCard(
                        userId = uid,
                        displayName = safeName,
                        photoUrl = safePhoto,
                        friendCode = deterministicCode,
                    ),
                )
            } else {
                val existing = snap.toObject(
                    CloudPlayerCard::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
                val existingCode = existing?.friendCode?.takeIf { FRIEND_CODE_REGEX.matches(it) }
                    ?: deterministicCode
                val needsUpdate = existing?.displayName != safeName ||
                    (safePhoto != null && existing?.photoUrl != safePhoto)
                if (needsUpdate) {
                    val updatePayload = mapOf(
                        "displayName" to safeName,
                        "photoUrl" to safePhoto,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    docRef.update(updatePayload).await()
                }
                Result.success(
                    PlayerFriendCard(
                        userId = uid,
                        displayName = safeName,
                        photoUrl = safePhoto ?: existing?.photoUrl,
                        friendCode = existingCode,
                    ),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeFriendships(expectedUid: String): Flow<List<CloudFriendship>> = flow {
        val uid = requireCurrentUser().uid
        check(uid == expectedUid) { "Signed-in user mismatch for friends stream." }
        emitAll(
            db.collection(COLLECTION_FRIENDSHIPS)
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            CloudFriendship::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, COLLECTION_FRIENDSHIPS)
                    }
                    throw error
                },
        )
    }

    suspend fun indexPlayerName(card: PlayerFriendCard) {
        val document = db.collection(COLLECTION_PLAYER_CARDS).document(card.userId)
        val lower = card.displayName.lowercase(Locale.ROOT).take(120)
        if (document.get().await().getString("displayNameLower") != lower) {
            document.update("displayNameLower", lower).await()
        }
    }

    suspend fun searchPlayers(query: String, codeOnly: Boolean): List<PlayerFriendCard> {
        val user = requireCurrentUser()
        val cards = db.collection(COLLECTION_PLAYER_CARDS)
        val code = FriendQrCode.parse(query)
        val exact = code?.let { cards.whereEqualTo("friendCode", it).limit(5).get(Source.SERVER).await().documents }.orEmpty()
        val name = query.trim().take(60)
        val lower = name.lowercase(Locale.ROOT)
        val byName = if (!codeOnly && exact.isEmpty() && lower.length >= 2) {
            cards.orderBy("displayNameLower").startAt(lower).endAt(lower + "\uf8ff").limit(5)
                .get(Source.SERVER).await().documents.ifEmpty {
                    // Cards written by older clients may only have the original name field.
                    cards.orderBy("displayName").startAt(name).endAt(name + "\uf8ff").limit(5)
                        .get(Source.SERVER).await().documents
                }
        } else emptyList()
        return (exact + byName).distinctBy { it.id }.mapNotNull { doc ->
            doc.toObject(CloudPlayerCard::class.java)?.takeIf { doc.id == it.userId && it.userId != user.uid }
                ?.let { PlayerFriendCard(it.userId, it.displayName, it.photoUrl, it.friendCode) }
        }
    }

    suspend fun sendFriendRequestByCode(rawCode: String): SendFriendRequestOutcome {
        val user = auth.currentUser
            ?: return SendFriendRequestOutcome.Failure(
                reasonTh = "กรุณาเข้าสู่ระบบด้วย Google ก่อนเพิ่มเพื่อน",
                reasonEn = "Please sign in with Google before adding friends",
            )
        val normalizedCode = normalizeFriendCodeInput(rawCode)
        if (!FRIEND_CODE_REGEX.matches(normalizedCode)) {
            return SendFriendRequestOutcome.InvalidCode(
                reasonTh = "รหัสเพื่อนไม่ถูกต้อง กรุณากรอกตัวอักษรภาษาอังกฤษหรือตัวเลข 6-12 ตัว (เช่น KPZ12A4B)",
                reasonEn = "Invalid Friend Code. Enter 6-12 letters or digits (e.g. KPZ12A4B).",
            )
        }

        val myCard = ensurePlayerCard(user).getOrNull()
            ?: PlayerFriendCard(
                userId = user.uid,
                displayName = resolveSafeDisplayName(user),
                photoUrl = user.photoUrl?.toString()?.trim()?.takeIf { it.isNotBlank() }?.take(500),
                friendCode = friendCodeForUid(user.uid),
            )

        if (normalizedCode == myCard.friendCode) {
            return SendFriendRequestOutcome.SelfCode(normalizedCode)
        }

        val lookupSnap = try {
            db.collection(COLLECTION_PLAYER_CARDS)
                .whereEqualTo("friendCode", normalizedCode)
                .limit(5)
                .get()
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, COLLECTION_PLAYER_CARDS)
            return SendFriendRequestOutcome.Failure(
                reasonTh = "ค้นหารหัสเพื่อนไม่สำเร็จ กรุณาลองใหม่",
                reasonEn = "Could not look up friend code. Please try again.",
            )
        }

        val targetCard = lookupSnap.documents.firstNotNullOfOrNull { doc ->
            doc.toObject(CloudPlayerCard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } ?: return SendFriendRequestOutcome.NotFound(normalizedCode)

        val targetUid = targetCard.id
        if (targetCard.userId != targetUid) return SendFriendRequestOutcome.NotFound(normalizedCode)
        if (targetUid.isBlank() || targetUid == user.uid) {
            return SendFriendRequestOutcome.SelfCode(normalizedCode)
        }

        val docId = sortedFriendshipId(user.uid, targetUid)
        val docPath = "$COLLECTION_FRIENDSHIPS/$docId"

        val existingRel = try {
            db.collection(COLLECTION_FRIENDSHIPS)
                .whereArrayContains("participantUids", user.uid)
                .get()
                .await()
                .documents
                .mapNotNull { doc ->
                    doc.toObject(CloudFriendship::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .firstOrNull { rel ->
                    rel.id == docId || targetUid in rel.participantUids
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, COLLECTION_FRIENDSHIPS)
            null
        }

        if (existingRel != null) {
            val otherName = if (existingRel.requesterId == user.uid) {
                existingRel.recipientName
            } else {
                existingRel.requesterName
            }.ifBlank { targetCard.displayName }

            return when {
                existingRel.status == STATUS_ACCEPTED ->
                    SendFriendRequestOutcome.AlreadyFriends(otherName)
                existingRel.requesterId == user.uid ->
                    SendFriendRequestOutcome.AlreadyPendingOutgoing(otherName)
                else ->
                    SendFriendRequestOutcome.IncomingRequestExists(otherName, existingRel.id.ifBlank { docId })
            }
        }

        val targetName = targetCard.displayName.trim().ifBlank { "Farmer" }.take(60)
        val targetPhoto = targetCard.photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)
        val payload = mapOf(
            "participantUids" to listOf(user.uid, targetUid).sorted(),
            "requesterId" to user.uid,
            "recipientId" to targetUid,
            "requesterName" to myCard.displayName,
            "requesterPhotoUrl" to myCard.photoUrl,
            "requesterFriendCode" to myCard.friendCode,
            "recipientName" to targetName,
            "recipientPhotoUrl" to targetPhoto,
            "recipientFriendCode" to normalizedCode,
            "status" to STATUS_PENDING,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }

        return try {
            db.collection(COLLECTION_FRIENDSHIPS).document(docId).set(payload).await()
            SendFriendRequestOutcome.Sent(targetName, normalizedCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            SendFriendRequestOutcome.Failure(
                reasonTh = "ส่งคำขอเป็นเพื่อนไม่สำเร็จ",
                reasonEn = "Failed to send friend request",
            )
        }
    }

    suspend fun acceptFriendRequest(friendshipId: String): Result<Unit> {
        val path = "$COLLECTION_FRIENDSHIPS/$friendshipId"
        return try {
            val user = requireCurrentUser()
            val safeName = resolveSafeDisplayName(user)
            val safePhoto = user.photoUrl?.toString()?.trim()?.takeIf { it.isNotBlank() }?.take(500)
            val updatePayload = mapOf(
                "status" to STATUS_ACCEPTED,
                "recipientName" to safeName,
                "recipientPhotoUrl" to safePhoto,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            db.collection(COLLECTION_FRIENDSHIPS).document(friendshipId).update(updatePayload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeOrDeclineFriendship(friendshipId: String): Result<Unit> {
        val path = "$COLLECTION_FRIENDSHIPS/$friendshipId"
        return try {
            requireCurrentUser()
            db.collection(COLLECTION_FRIENDSHIPS).document(friendshipId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val COLLECTION_PLAYER_CARDS = "player_cards"
        const val COLLECTION_FRIENDSHIPS = "friendships"
        const val STATUS_PENDING = "PENDING"
        const val STATUS_ACCEPTED = "ACCEPTED"
        private val FRIEND_CODE_REGEX = Regex("^[A-Z0-9]{6,12}$")

        fun normalizeFriendCodeInput(raw: String): String {
            return raw.trim()
                .replace(" ", "")
                .replace("-", "")
                .uppercase(Locale.ROOT)
        }

        fun friendCodeForUid(uid: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
            val hex = digest.joinToString("") { "%02X".format(it) }
            return "KPZ${hex.take(9)}"
        }

        fun sortedFriendshipId(uidA: String, uidB: String): String {
            val cleanA = uidA.trim()
            val cleanB = uidB.trim()
            return listOf(cleanA, cleanB).sorted().joinToString("_").take(128)
        }

        private fun resolveSafeDisplayName(user: FirebaseUser): String {
            return (
                user.displayName?.trim()?.takeIf { it.isNotBlank() }
                    ?: "Farmer"
                ).take(60)
        }
    }
}

fun partitionFriendshipsForUser(
    friendships: List<CloudFriendship>,
    myUid: String,
): Triple<List<FriendEntry>, List<FriendRequestEntry>, List<FriendRequestEntry>> {
    val accepted = mutableListOf<FriendEntry>()
    val incoming = mutableListOf<FriendRequestEntry>()
    val outgoing = mutableListOf<FriendRequestEntry>()

    friendships.forEach { rel ->
        if (rel.requesterId != myUid && rel.recipientId != myUid) return@forEach
        val isRequester = rel.requesterId == myUid
        val otherUid = if (isRequester) rel.recipientId else rel.requesterId
        if (otherUid.isBlank()) return@forEach

        val otherName = (if (isRequester) rel.recipientName else rel.requesterName).ifBlank { "Farmer" }
        val otherPhoto = if (isRequester) rel.recipientPhotoUrl else rel.requesterPhotoUrl
        val otherCode = if (isRequester) rel.recipientFriendCode else rel.requesterFriendCode
        val timestampMs = (rel.updatedAt ?: rel.createdAt)?.toDate()?.time ?: 0L

        if (rel.status == FirestoreFriendsRepository.STATUS_ACCEPTED) {
            accepted += FriendEntry(
                friendshipId = rel.id,
                friendUid = otherUid,
                displayName = otherName,
                photoUrl = otherPhoto,
                friendCode = otherCode,
                connectedAtMs = timestampMs,
            )
        } else if (rel.status == FirestoreFriendsRepository.STATUS_PENDING) {
            val isIncoming = rel.recipientId == myUid
            val entry = FriendRequestEntry(
                friendshipId = rel.id,
                otherUid = otherUid,
                displayName = otherName,
                photoUrl = otherPhoto,
                friendCode = otherCode,
                isIncoming = isIncoming,
                createdAtMs = timestampMs,
            )
            if (isIncoming) incoming += entry else outgoing += entry
        }
    }

    return Triple(
        accepted.sortedBy { it.displayName.lowercase(Locale.ROOT) },
        incoming.sortedByDescending { it.createdAtMs },
        outgoing.sortedByDescending { it.createdAtMs },
    )
}
