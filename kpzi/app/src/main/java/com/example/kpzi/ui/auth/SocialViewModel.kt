package com.example.kpzi.ui.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.kpzi.coop.CoopApi
import com.example.kpzi.coop.CoopRoom
import com.example.kpzi.coop.CoopTicket
import com.example.kpzi.data.remote.BlockedFriend
import com.example.kpzi.data.remote.FriendActivityRepository
import com.example.kpzi.data.remote.FriendPresence
import com.example.kpzi.data.remote.FriendRoomAction
import com.example.kpzi.data.remote.RoomActionKind
import com.example.kpzi.data.remote.FirestoreFriendsRepository
import com.example.kpzi.data.remote.FriendEntry
import com.example.kpzi.data.remote.FriendRequestEntry
import com.example.kpzi.data.remote.PlayerFriendCard
import com.example.kpzi.data.remote.SendFriendRequestOutcome
import com.example.kpzi.data.remote.UserProfileRepository
import com.example.kpzi.data.remote.partitionFriendshipsForUser
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import com.example.kpzi.notifications.FriendsPush
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

private const val RELAY_PRESENCE = "kpzi_relay_presence"
private const val PRESENCE_LIFETIME_MS = 120_000L

internal data class SocialState(
    val user: FirebaseUser? = null,
    val playerCard: PlayerFriendCard? = null,
    val profile: CloudProfileUiState = CloudProfileUiState.Loading,
    val friends: List<FriendEntry> = emptyList(),
    val incoming: List<FriendRequestEntry> = emptyList(),
    val outgoing: List<FriendRequestEntry> = emptyList(),
    val friendRooms: Map<String, CoopRoom> = emptyMap(),
    val presences: Map<String, FriendPresence> = emptyMap(),
    val roomActions: List<FriendRoomAction> = emptyList(),
    val actionRooms: Map<String, CoopRoom> = emptyMap(),
    val muted: Set<String> = emptySet(),
    val notifyOnline: Set<String> = emptySet(),
    val blocked: List<BlockedFriend> = emptyList(),
    val myPlayingSince: Long? = null,
    val loading: Boolean = false,
    val privateAccessSupported: Boolean = false,
    val busy: Boolean = false,
    val cloudError: Boolean = false,
)

private data class SharedRoom(val code: String, val updatedAt: Timestamp)

internal class SocialViewModel(application: Application) : AndroidViewModel(application) {
    val configured = isGoogleSignInConfigured(application)
    private val auth = if (configured) FirebaseAuth.getInstance() else null
    private val db = auth?.let {
        val app = FirebaseApp.getInstance()
        val databaseId = if (app.options.projectId == "kpzi-24870") {
            "ai-studio-android-kpzimodm-2699e7f8-c329-4dff-a8d5-c0511217344a"
        } else {
            "(default)"
        }
        FirebaseFirestore.getInstance(app, databaseId)
    }
    private val friendsRepo = db?.let { FirestoreFriendsRepository(it, requireNotNull(auth)) }
    private val profileRepo = db?.let { UserProfileRepository(it, requireNotNull(auth)) }
    private val relayApi by lazy { CoopApi() }
    private val people = db?.let(::FriendActivityRepository)
    private val activeRoom = MutableStateFlow<CoopRoom?>(null)
    private var hostTicket: CoopTicket? = null
    private val foreground = MutableStateFlow(false)
    private val playingSince = MutableStateFlow<Long?>(null)
    private val retry = MutableStateFlow(0)
    private var lastInteraction = System.currentTimeMillis()
    private var registeredUid: String? = null
    private var pendingJoin: FriendRoomAction? = null
    private val friendsVisible = MutableStateFlow(false)
    private val lobbyInviteVisible = MutableStateFlow(false)
    private val language = MutableStateFlow("th")
    private val _state = MutableStateFlow(SocialState())
    val state = _state.asStateFlow()

    init {
        val account = auth
        if (account != null) {
            viewModelScope.launch {
                combine(account.authStateFlow().distinctUntilChanged { before, after -> before?.uid == after?.uid }, retry) { user, _ -> user }
                    .collectLatest { user ->
                        if (_state.value.user?.uid != user?.uid) pendingJoin = null
                        _state.value = SocialState(user = user, loading = user != null)
                        if (user == null) return@collectLatest
                        coroutineScope {
                            val friendsRepository = requireNotNull(friendsRepo)
                            val userRepository = requireNotNull(profileRepo)
                            launch {
                                val card = withTimeoutOrNull(12_000L) { friendsRepository.ensurePlayerCard(user) }
                                _state.update { it.copy(playerCard = card?.getOrNull(), cloudError = card?.isSuccess != true, loading = false) }
                                card?.getOrNull()?.let {
                                    try { withTimeoutOrNull(6_000) { friendsRepository.indexPlayerName(it) } }
                                    catch (e: CancellationException) { throw e }
                                    catch (_: Exception) { /* Older rules still support exact code lookup. */ }
                                }
                            }
                            launch {
                                language.collectLatest {
                                    userRepository.syncSignedInUser(user, it)
                                }
                            }
                            launch {
                                requireNotNull(people).observeActions(user.uid)
                                    .retryWhen { _, _ -> delay(8_000); true }
                                    .collect { items -> _state.update { it.copy(roomActions = items) } }
                            }
                            launch {
                                requireNotNull(people).observeOptions(user.uid)
                                    .retryWhen { _, _ -> delay(8_000); true }
                                    .collect { options -> _state.update { it.copy(muted = options.muted, notifyOnline = options.notifyOnline) } }
                            }
                            launch {
                                requireNotNull(people).observeBlocked(user.uid)
                                    .retryWhen { _, _ -> delay(8_000); true }
                                    .collect { entries -> _state.update { it.copy(blocked = entries) } }
                            }
                            launch {
                                userRepository.observeProfile(user.uid)
                                    .catch { emit(null) }
                                    .collect { profile ->
                                        _state.update { it.copy(profile = CloudProfileUiState.Success(profile)) }
                                    }
                            }
                            launch {
                                friendsRepository.observeFriendships(user.uid)
                                    .retryWhen { _, _ ->
                                        _state.update { it.copy(cloudError = true, loading = false) }
                                        delay(5_000)
                                        true
                                    }
                                    .collect { relationships ->
                                        val (friends, incoming, outgoing) = partitionFriendshipsForUser(relationships, user.uid)
                                        _state.update { it.copy(friends = friends, incoming = incoming, outgoing = outgoing,
                                            cloudError = it.playerCard == null) }
                                    }
                            }
                        }
                    }
            }
            viewModelScope.launch {
                combine(account.authStateFlow(), activeRoom) { user, room -> user?.uid to room?.takeIf { it.isPublic }?.code }
                    .distinctUntilChanged()
                    .collectLatest { (userId, code) ->
                        if (userId == null) return@collectLatest
                        val doc = requireNotNull(db).collection(RELAY_PRESENCE).document(userId)
                        if (code == null) {
                            try {
                                withTimeoutOrNull(8_000) { doc.delete().await() }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                // Existing announcements expire when the host is offline.
                            }
                            return@collectLatest
                        }
                        while (true) {
                            try {
                                withTimeoutOrNull(8_000) {
                                    doc.set(mapOf("code" to code, "updatedAt" to FieldValue.serverTimestamp())).await()
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                // Retry with the next heartbeat.
                            }
                            delay(40_000)
                        }
                    }
            }
            viewModelScope.launch {
                combine(account.authStateFlow(), foreground, playingSince, activeRoom) { user, visible, playing, room ->
                    ActivitySession(user?.uid, visible, playing, room?.code, room?.createdAtMs ?: 0)
                }.distinctUntilChanged().collectLatest { session ->
                    val uid = session.uid ?: return@collectLatest
                    if (!session.visible && session.playing == null) return@collectLatest
                    while (true) {
                        try {
                            withTimeout(8_000) {
                                requireNotNull(people).heartbeat(uid, lastInteraction, session.playing, session.code, session.createdAt)
                            }
                        } catch (e: CancellationException) {
                            if (e !is TimeoutCancellationException) throw e
                        } catch (_: Exception) {
                            // Retry on the next heartbeat. Other devices independently expire this lease.
                        }
                        delay(50_000)
                    }
                }
            }
            viewModelScope.launch {
                combine(_state.map { it.friends.map(FriendEntry::friendUid).toSet() }.distinctUntilChanged(),
                    friendsVisible, lobbyInviteVisible, foreground, retry) { ids, visible, pickerVisible, foregroundNow, generation ->
                    (if ((visible || pickerVisible) && foregroundNow) ids else emptySet()) to generation
                }.distinctUntilChanged().collectLatest { (ids, _) ->
                    if (ids.isEmpty()) {
                        _state.update { it.copy(presences = emptyMap(), friendRooms = emptyMap(), actionRooms = emptyMap()) }
                        return@collectLatest
                    }
                    coroutineScope {
                        launch {
                            requireNotNull(people).observePresence(ids)
                                .retryWhen { _, _ -> delay(7_000); true }
                                .collect { states -> _state.update { it.copy(presences = states) } }
                        }
                        launch {
                            requireNotNull(db).let { firestore ->
                                // Old APKs publish public room announcements in the original collection.
                                val legacy = combine(ids.map { owner ->
                                    firestore.collection(RELAY_PRESENCE).document(owner).snapshots().map { snap ->
                                        val code = snap.getString("code")
                                        val time = snap.getTimestamp("updatedAt")
                                        owner to if (code != null && time != null) SharedRoom(code, time) else null
                                    }.catch { emit(owner to null) }
                                }) { it.toMap() }
                                combine(
                                    legacy,
                                    _state.map { it.presences }.distinctUntilChanged(),
                                    _state.map { it.roomActions }.distinctUntilChanged(),
                                ) { old, presence, actions -> Triple(old, presence, actions) }.collectLatest { (old, presence, actions) ->
                                    while (true) {
                                        val now = System.currentTimeMillis()
                                        val current = presence.filterValues { now - it.lastSeenMs < 150_000L }
                                        val modernCodes = current.mapNotNull { (uid, entry) -> entry.roomCode?.let { uid to it } }.toMap()
                                        val legacyCodes = old.mapNotNull { (uid, room) ->
                                            if (uid !in current && room != null && now - room.updatedAt.toDate().time in -30_000L..PRESENCE_LIFETIME_MS) uid to room.code else null
                                        }.toMap()
                                        val relevantActions = actions.filter { it.expiresAtMs > now && it.status in setOf("PENDING", "APPROVED") }
                                        val codes = (legacyCodes.values + modernCodes.values + relevantActions.map { it.code }).distinct()
                                        val byCode = try {
                                            codes.chunked(64).flatMap { relayApi.rooms(it) }.filterNot { it.isClosed }.associateBy(CoopRoom::code)
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (_: Exception) {
                                            emptyMap()
                                        }
                                        val found = (legacyCodes + modernCodes).mapNotNull { (uid, code) ->
                                            byCode[code]?.takeIf { room ->
                                                if (uid in modernCodes) {
                                                    val created = current[uid]?.roomCreatedAtMs
                                                    created == null || created == 0L || room.createdAtMs == created
                                                } else room.isPublic && room.hostOnline
                                            }?.let { uid to it }
                                        }.toMap()
                                        _state.update { it.copy(
                                            friendRooms = found,
                                            actionRooms = relevantActions.mapNotNull { action ->
                                                byCode[action.code]?.takeIf { sameRoom(action, it) }?.let { action.id to it }
                                            }.toMap(),
                                        ) }
                                        delay(12_000)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            viewModelScope.launch {
                combine(account.authStateFlow(), foreground) { user, visible -> user?.uid to visible }
                    .distinctUntilChanged().collectLatest { (uid, visible) ->
                        if (uid == null || !visible) return@collectLatest
                        registerNotifications()
                        val supported = try { relayApi.supportsFriendGrants() } catch (e: CancellationException) { throw e } catch (_: Exception) { false }
                        _state.update { it.copy(privateAccessSupported = supported) }
                    }
            }
        }
    }

    private data class ActivitySession(val uid: String?, val visible: Boolean, val playing: Long?, val code: String?, val createdAt: Long)

    fun updateHostRoom(room: CoopRoom?, ticket: CoopTicket?) {
        hostTicket = ticket
        activeRoom.value = room?.takeUnless { it.isClosed }
    }

    fun setForeground(visible: Boolean) {
        if (visible) recordInteraction()
        foreground.value = visible
    }

    fun recordInteraction() { lastInteraction = System.currentTimeMillis() }

    fun updatePlaying(start: Long?) {
        playingSince.value = start
        _state.update { it.copy(myPlayingSince = start) }
    }

    fun setLobbyInviteVisible(visible: Boolean) {
        lobbyInviteVisible.value = visible
    }

    fun setFriendsVisible(visible: Boolean) {
        friendsVisible.value = visible
    }

    fun retrySync() { retry.update { it + 1 } }

    fun registerNotifications() {
        val uid = auth?.currentUser?.uid ?: return
        if (uid == registeredUid) return
        viewModelScope.launch {
            if (FriendsPush.register(getApplication(), requireNotNull(db), uid)) registeredUid = uid
        }
    }

    fun noteJoined(code: String?) {
        val action = pendingJoin?.takeIf { it.code == code } ?: return
        pendingJoin = null
        viewModelScope.launch {
            try {
                requireNotNull(people).respond(action.id, "DISMISSED")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The relay still invalidates a redeemed one-time grant.
            }
        }
    }

    fun lookup(query: String, codeOnly: Boolean, onResult: (List<PlayerFriendCard>, Boolean) -> Unit) = operate { repository ->
        try {
            val cards = withTimeoutOrNull(10_000) { repository.searchPlayers(query, codeOnly) }
            val blocked = state.value.blocked.mapTo(hashSetOf(), BlockedFriend::uid)
            onResult(cards.orEmpty().filterNot { it.userId in blocked }, cards == null)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onResult(emptyList(), true)
        }
    }

    fun block(friend: FriendEntry, result: (String, String) -> Unit) = friendOperation(result) { uid ->
        requireNotNull(people).block(uid, friend)
        "บล็อกผู้ใช้แล้ว" to "Player blocked."
    }

    fun mute(friend: FriendEntry, value: Boolean, result: (String, String) -> Unit) = friendOperation(result) { uid ->
        requireNotNull(people).setOption(uid, friend.friendUid, "muted", value)
        if (value) "ปิดการแจ้งเตือนแล้ว" to "Notifications muted." else "เปิดการแจ้งเตือนแล้ว" to "Notifications unmuted."
    }

    fun unblock(friend: BlockedFriend, result: (String, String) -> Unit) = friendOperation(result) { uid ->
        requireNotNull(people).unblock(uid, friend.uid)
        "เลิกบล็อกแล้ว" to "Player unblocked."
    }

    fun notifyWhenOnline(friend: FriendEntry, enabled: Boolean, result: (String, String) -> Unit) = friendOperation(result) { uid ->
        requireNotNull(people).setOption(uid, friend.friendUid, "notifyOnline", enabled)
        if (enabled) "เปิดแจ้งเตือนเมื่อเพื่อนออนไลน์แล้ว" to "Online alerts enabled."
        else "ปิดแจ้งเตือนเมื่อเพื่อนออนไลน์แล้ว" to "Online alerts disabled."
    }

    fun invite(friend: FriendEntry, result: (String, String) -> Unit) = friendOperation(result) { uid ->
        val ticket = requireNotNull(hostTicket)
        val room = relayApi.room(ticket.code).also { check(!it.isClosed && !it.isFull) }
        requireNotNull(people).heartbeat(uid, lastInteraction, playingSince.value, room.code, room.createdAtMs)
        val grant = if (room.hasPin) relayApi.friendGrant(ticket) else null
        requireNotNull(people).createAction(uid, friend.friendUid, RoomActionKind.INVITE, room.code, room.createdAtMs, grant)
        "ส่งคำเชิญแล้ว" to "Invitation sent."
    }

    fun requestEntry(friend: FriendEntry, visible: CoopRoom, result: (String, String) -> Unit) = friendOperation(result) { uid ->
        val room = relayApi.room(visible.code)
        check(!room.isClosed && !room.isFull && room.hasPin && room.createdAtMs == visible.createdAtMs)
        requireNotNull(people).createAction(uid, friend.friendUid, RoomActionKind.REQUEST, room.code, room.createdAtMs, null)
        "ส่งคำขอเข้าฟาร์มแล้ว" to "Request to join sent."
    }

    fun respondToRoom(action: FriendRoomAction, accept: Boolean, join: (CoopRoom, String?) -> Unit,
                      result: (String, String) -> Unit) = friendOperation(result) { uid ->
        if (!accept) {
            val cancelled = action.from == uid && action.status == "PENDING"
            if (cancelled && action.kind == RoomActionKind.INVITE && action.grant != null) {
                val ticket = requireNotNull(hostTicket?.takeIf { it.code == action.code })
                relayApi.revokeFriendGrant(ticket, action.grant)
            }
            requireNotNull(people).respond(action.id, if (cancelled) "CANCELLED" else "DISMISSED")
            return@friendOperation if (cancelled) "ยกเลิกรายการแล้ว" to "Cancelled." else "ปิดคำเชิญแล้ว" to "Invitation dismissed."
        }
        val room = relayApi.room(action.code)
        check(sameRoom(action, room) && !room.isClosed && !room.isFull && action.expiresAtMs > System.currentTimeMillis())
        if (action.kind == RoomActionKind.REQUEST && action.status == "PENDING") {
            val ticket = requireNotNull(hostTicket)
            check(ticket.code == room.code && action.host == uid)
            requireNotNull(people).respond(action.id, "APPROVED", relayApi.friendGrant(ticket))
            "อนุญาตให้เพื่อนเข้าฟาร์มแล้ว" to "Join request approved."
        } else {
            check(action.guest == uid && (!room.hasPin || action.grant != null))
            pendingJoin = action
            join(room, action.grant)
            null
        }
    }

    private fun sameRoom(action: FriendRoomAction, room: CoopRoom): Boolean =
        room.code == action.code && room.createdAtMs == action.roomCreatedAtMs

    private fun friendOperation(result: (String, String) -> Unit, block: suspend (String) -> Pair<String, String>?) =
        operate {
            try {
                val uid = requireNotNull(auth?.currentUser?.uid)
                withTimeout(18_000) { block(uid) }?.let { result(it.first, it.second) }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                result("หมดเวลาการเชื่อมต่อ กรุณาลองใหม่", "Connection timed out. Try again.")
            } catch (_: Exception) {
                result("ทำรายการไม่สำเร็จ ห้องหรือคำเชิญอาจหมดอายุแล้ว", "Could not complete the action. The room or invitation may have expired.")
            }
        }

    fun setLanguage(code: String) {
        language.value = code
        FriendsPush.setLanguage(getApplication(), code)
    }

    fun sendFriendRequest(code: String, onResult: (String, String) -> Unit, onSent: () -> Unit = {}) = operate { repository ->
        val message = when (val outcome = repository.sendFriendRequestByCode(code)) {
            is SendFriendRequestOutcome.Sent -> {
                onSent()
                "ส่งคำขอถึง ${outcome.recipientName} แล้ว" to "Request sent to ${outcome.recipientName}."
            }
            is SendFriendRequestOutcome.AlreadyFriends ->
                "คุณเป็นเพื่อนกับ ${outcome.friendName} แล้ว" to "You are already friends with ${outcome.friendName}."
            is SendFriendRequestOutcome.AlreadyPendingOutgoing ->
                "ส่งคำขอถึง ${outcome.recipientName} ไปแล้ว" to "You already sent ${outcome.recipientName} a request."
            is SendFriendRequestOutcome.IncomingRequestExists ->
                "${outcome.senderName} ส่งคำขอมาแล้ว ดูในคำขอที่ได้รับ" to
                    "${outcome.senderName} sent you a request. Check received requests."
            is SendFriendRequestOutcome.InvalidCode -> outcome.reasonTh to outcome.reasonEn
            is SendFriendRequestOutcome.NotFound -> "ไม่พบรหัสเพื่อน ${outcome.friendCode}" to "Friend code ${outcome.friendCode} not found."
            is SendFriendRequestOutcome.SelfCode -> "นี่คือรหัสของคุณ" to "This is your own code."
            is SendFriendRequestOutcome.Failure -> outcome.reasonTh to outcome.reasonEn
        }
        onResult(message.first, message.second)
    }

    fun acceptRequest(id: String, onResult: (String, String) -> Unit) = operate { repository ->
        if (repository.acceptFriendRequest(id).isSuccess) onResult("รับคำขอแล้ว", "Request accepted.")
        else onResult("รับคำขอไม่สำเร็จ", "Could not accept the request.")
    }

    fun removeFriendOrRequest(id: String, onResult: (String, String) -> Unit) = operate { repository ->
        if (repository.removeOrDeclineFriendship(id).isSuccess) onResult("นำออกแล้ว", "Removed.")
        else onResult("นำออกไม่สำเร็จ", "Could not remove this item.")
    }

    private fun operate(block: suspend (FirestoreFriendsRepository) -> Unit) {
        val repository = friendsRepo ?: return
        val userId = state.value.user?.uid ?: return
        if (state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                withTimeout(24_000) { block(repository) }
            } finally {
                _state.update { if (it.user?.uid == userId) it.copy(busy = false) else it }
            }
        }
    }
}
