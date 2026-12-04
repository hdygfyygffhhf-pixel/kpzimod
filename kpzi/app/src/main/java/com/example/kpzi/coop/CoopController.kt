package com.example.kpzi.coop

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class CoopScreen { HOME, PICK_FARM, LOBBY, ENTER_CODE, CONNECTING, CHECK_MODS }

/** A room this phone created or joined, remembered for the "ห้องล่าสุด" list. */
data class CoopRecent(val code: String, val role: String, val token: String, val roomName: String, val at: Long)

data class CoopUiState(
    val panelOpen: Boolean = false,
    val screen: CoopScreen = CoopScreen.HOME,
    val playerName: String = "",
    val recent: List<CoopRecent> = emptyList(),
    /** live status per recent code, from GET /coop/rooms?codes= */
    val recentLive: Map<String, CoopRoom> = emptyMap(),
    val recentLoading: Boolean = false,
    val farms: List<CoopFarm>? = null,
    val selectedSlot: String? = null,
    val creatingFarm: Boolean = false,
    val maxPlayers: Int = 4,
    val busy: Boolean = false,
    val error: String? = null,
    val lobby: CoopLobby? = null,
    val active: ActiveRoom? = null,
    val connectingStep: String = "",
    val launchFailed: String? = null,
    /** the game activity was started for this room (so coming back to the app must not relaunch it) */
    val launched: Boolean = false,
    /** save folder being deleted right now */
    val deletingSlot: String? = null,
    /** 0..1 progress of the full-screen "กำลังเข้าฟาร์ม…" page */
    val launchProgress: Float = 0f,
    /** a friend's game start is waiting for the app to come to the foreground */
    val launchWaitingForeground: Boolean = false,
    val codeInput: String = "",
    val pinInput: String = "",
    /** the room asked for a PIN (or it has one): show the PIN field */
    val pinNeeded: Boolean = false,
    val createPin: String = "",
    // ---- public room browser ----
    /** null = not loaded yet */
    val publicRooms: List<CoopRoom>? = null,
    val publicLoading: Boolean = false,
    val publicError: String? = null,
    val privateRoomCodes: Set<String> = emptySet(),
    val roomsFirstSeen: Map<String, Long> = emptyMap(),
    val browserRefreshing: Boolean = false,
    val joiningRoomCode: String? = null,
    val query: String = "",
    val searchOpen: Boolean = false,
    val filterOpen: Boolean = false,
    val tagFilter: String? = null,
    val spaceOnly: Boolean = false,
    // ---- create room form ----
    val roomNameInput: String = "",
    val tagInput: String? = null,
    val isPublic: Boolean = true,
    val createChatEnabled: Boolean = false,
    val createVoiceEnabled: Boolean = false,
    val modDraft: ModRoomDraft = ModRoomDraft(),
    val modReview: RoomModReview? = null,
    val modError: String? = null,
    // ---- diagnostics ----
    val diag: CoopDiagnostics? = null,
    val diagOpen: Boolean = false,
    val logSending: Boolean = false,
    val logResult: String? = null,
)

data class ActiveRoom(
    val ticket: CoopTicket,
    val role: String,
    val roomName: String,
    val saveSlot: String?,
    val newFarm: Boolean = false,
)

/**
 * State for the compact "เล่นด้วยกัน" bottom panel. All data is live from the room server and the
 * game's save folder; nothing is mocked.
 */
class CoopController(
    private val context: Context,
    private val scope: CoroutineScope,
    /** Game version of the installed Stardew Valley (must match between host and friends). */
    private val gameVersion: suspend () -> String?,
    /** Opens the game through the embedded SMAPI (KpziViewModel.launchGame PLAY_SMAPI). */
    private val launchGame: () -> Unit,
    /** Heads-up notification that opens the game when Android blocks starting it from the background. */
    private val notifyGameReady: (roomName: String) -> Unit = {},
    private val cancelGameReady: () -> Unit = {},
    private val api: CoopApi = CoopApi(),
    private val roomMods: suspend () -> RoomModSnapshot = { RoomModSnapshot(null, null, emptyList()) },
) {
    private val prefs = context.getSharedPreferences("kpzi_coop", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(CoopUiState(playerName = loadPlayerName(), recent = loadRecent()))
    val state: StateFlow<CoopUiState> = _state.asStateFlow()
    private var pollJob: Job? = null
    private var recentJob: Job? = null
    @Volatile private var foreground = true
    private var pendingLaunch = false
    private var launchJob: Job? = null
    /** room code whose game start was already triggered automatically for a friend */
    private var autoLaunchedCode: String? = null
    private data class ModJoin(val code: String, val token: String?, val pin: String?, val friendGrant: String? = null)
    private var modJoin: ModJoin? = null
    private var reviewJob: Job? = null

    // ---------- panel ----------
    /** The full-screen "เล่นด้วยกัน" tab became visible. */
    fun open() {
        _state.update { it.copy(panelOpen = true, error = null) }
        // keep the mod installed + co-op unlocked even for normal play, so the title shows the Co-op button
        scope.launch(Dispatchers.Default) { runCatching { CoopLauncher.installMod(context); CoopLauncher.unlockCoopMenu(context) }; refreshDiagnostics() }
        if (_state.value.screen == CoopScreen.CONNECTING && _state.value.launchFailed == null && _state.value.launched) {
            // coming back from the game: show the browser again (the lobby if the room is still ours)
            go(if (_state.value.active != null) CoopScreen.LOBBY else CoopScreen.HOME)
            return
        }
        if (_state.value.screen == CoopScreen.HOME) refreshRecent()
        if (_state.value.screen == CoopScreen.CHECK_MODS) refreshModReview()
        if (_state.value.screen == CoopScreen.LOBBY) startPolling()
    }

    fun close() {
        _state.update { it.copy(panelOpen = false) }
        // a friend keeps listening for the host's start even while on another tab
        if (_state.value.active?.role != "client" || _state.value.screen != CoopScreen.LOBBY) stopPolling()
        recentJob?.cancel()
    }

    fun go(screen: CoopScreen, keepInput: String? = null) {
        if (screen != CoopScreen.CHECK_MODS) {
            reviewJob?.cancel()
            modJoin = null
        }
        _state.update { it.copy(screen = screen, error = null, modReview = if (screen == CoopScreen.CHECK_MODS) it.modReview else null, modError = null) }
        when (screen) {
            CoopScreen.HOME -> { stopPolling(); refreshRecent() }
            CoopScreen.PICK_FARM -> loadFarms()
            CoopScreen.LOBBY -> startPolling()
            CoopScreen.ENTER_CODE -> _state.update { it.copy(codeInput = keepInput ?: "", pinInput = "", pinNeeded = keepInput != null) }
            CoopScreen.CONNECTING, CoopScreen.CHECK_MODS -> stopPolling()
        }
    }

    fun back() {
        if (_state.value.diagOpen) { _state.update { it.copy(diagOpen = false) }; return }
        when (_state.value.screen) {
            CoopScreen.HOME -> close()
            CoopScreen.PICK_FARM, CoopScreen.ENTER_CODE -> go(CoopScreen.HOME)
            CoopScreen.CHECK_MODS -> if (!_state.value.busy) go(if (_state.value.active != null) CoopScreen.LOBBY else CoopScreen.HOME)
            CoopScreen.LOBBY -> go(CoopScreen.HOME) // the room stays open; leaving needs the explicit button
            CoopScreen.CONNECTING -> {
                launchJob?.cancel(); pendingLaunch = false; cancelGameReady()
                go(if (_state.value.active != null) CoopScreen.LOBBY else CoopScreen.HOME)
            }
        }
    }

    fun clearError() = _state.update { it.copy(error = null) }

    // ---------- player name / device ----------
    private fun loadPlayerName(): String {
        prefs.getString("player_name", null)?.let { return it }
        val id = prefs.getString("device_id", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("device_id", it).apply() }
        return "ผู้เล่น " + id.takeLast(4).uppercase()
    }

    fun setPlayerName(raw: String) {
        val clean = CoopApi.sanitizeName(raw, CoopConfig.PLAYER_NAME_MAX)
        if (clean.isBlank()) return
        prefs.edit().putString("player_name", clean).apply()
        _state.update { it.copy(playerName = clean) }
    }

    // ---------- recent rooms ----------
    private fun loadRecent(): List<CoopRecent> = runCatching {
        val arr = JSONArray(prefs.getString("recent", "[]"))
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            CoopRecent(o.getString("code"), o.getString("role"), o.getString("token"), o.optString("roomName"), o.optLong("at"))
        }
    }.getOrDefault(emptyList())

    private fun saveRecent(list: List<CoopRecent>) {
        val arr = JSONArray()
        list.take(8).forEach {
            arr.put(JSONObject().put("code", it.code).put("role", it.role).put("token", it.token).put("roomName", it.roomName).put("at", it.at))
        }
        prefs.edit().putString("recent", arr.toString()).apply()
        _state.update { it.copy(recent = list.take(8)) }
    }

    private fun remember(active: ActiveRoom) {
        val entry = CoopRecent(active.ticket.code, active.role, active.ticket.token, active.roomName, System.currentTimeMillis())
        saveRecent(listOf(entry) + _state.value.recent.filter { it.code != entry.code })
    }

    fun forgetRecent(code: String) = saveRecent(_state.value.recent.filter { it.code != code })

    /** Refresh the existing catalog while this tab is visible. Search and presentation filters stay local. */
    fun refreshBrowser() = refreshRecent(manual = true)

    fun refreshRecent(manual: Boolean = false) {
        recentJob?.cancel()
        _state.update { it.copy(browserRefreshing = manual, publicLoading = true) }
        recentJob = scope.launch(Dispatchers.Default) {
            val access = mutableMapOf<String, PrivateAccess>()
            while (isActive && _state.value.panelOpen && _state.value.screen == CoopScreen.HOME) {
                refreshRoomLists(access)
                delay(5_000)
            }
        }
    }

    private data class PrivateAccess(val token: String, val allowed: Boolean, val checkedAt: Long)

    private suspend fun refreshRoomLists(access: MutableMap<String, PrivateAccess>) = coroutineScope {
        val recent = _state.value.recent
        val publicResult = async { runCatching { net { api.publicRooms() } } }
        val recentResult = async { runCatching { net { api.rooms(recent.map { it.code }) } } }
        if (recent.isNotEmpty()) _state.update { it.copy(recentLoading = it.recentLive.isEmpty()) }
        val publicRooms = publicResult.await()
        val recentRooms = recentResult.await()
        ensureActive()
        val checkedAt = android.os.SystemClock.elapsedRealtime()
        val privateChecks = recentRooms.getOrNull()?.let { rooms ->
            val privateCandidates = rooms.filter { !it.isPublic && !it.isClosed }.associateBy { it.code }
            access.keys.retainAll(privateCandidates.keys)
            recent.filter { it.code in privateCandidates }.map { entry ->
                async {
                    val cached = access[entry.code]
                    if (cached?.token == entry.token && checkedAt - cached.checkedAt < 30_000) return@async entry.code to cached
                    val allowed = runCatching { net { api.lobby(entry.code, entry.token) } }
                        .getOrNull()?.room?.let { !it.isClosed && !it.isPublic } == true
                    entry.code to PrivateAccess(entry.token, allowed, checkedAt)
                }
            }.awaitAll().toMap().also { access.putAll(it) }
        }
        ensureActive()
        _state.update { state ->
            val visible = state.panelOpen && state.screen == CoopScreen.HOME
            if (!visible) return@update state
            val knownRecent = recentRooms.getOrNull()?.associateBy { it.code } ?: state.recentLive
            val authorized = privateChecks?.filter { (code, check) ->
                check.allowed && state.recent.any { it.code == code && it.token == check.token }
            }?.keys ?: state.privateRoomCodes
            val catalog = publicRooms.getOrNull() ?: state.publicRooms
            val codes = catalog.orEmpty().map { it.code } + authorized
            state.copy(
                publicRooms = catalog,
                publicLoading = false,
                publicError = publicRooms.exceptionOrNull()?.let { errorText(it) },
                recentLive = knownRecent,
                recentLoading = false,
                privateRoomCodes = authorized,
                roomsFirstSeen = codes.associateWith { state.roomsFirstSeen[it] ?: checkedAt },
                browserRefreshing = false,
            )
        }
    }

    fun toggleSearch() = _state.update { it.copy(searchOpen = !it.searchOpen, filterOpen = false) }
    fun toggleFilter() = _state.update { it.copy(filterOpen = !it.filterOpen) }
    fun setQuery(raw: String) = _state.update { it.copy(query = raw.take(80)) }
    fun setTagFilter(tag: String?) = _state.update { it.copy(tagFilter = if (it.tagFilter == tag) null else tag) }
    fun setSpaceOnly(on: Boolean) = _state.update { it.copy(spaceOnly = on) }
    fun clearFilters() = _state.update { it.copy(tagFilter = null, spaceOnly = false, query = "") }

    /** Join button on a public room card. */
    fun joinPublic(room: CoopRoom) {
        if (room.isClosed || _state.value.busy) return
        val mine = _state.value.recent.firstOrNull { it.code == room.code }
        if (room.isFull && mine?.role != "host") return
        if (mine != null) openRecent(mine, room)
        else if (room.hasPin) go(CoopScreen.ENTER_CODE, keepInput = room.code)
        else join(room.code)
    }

    /** Tap on a recent row: host re-opens its lobby, friend re-joins with its saved seat token. */
    fun openRecent(recent: CoopRecent) = openRecent(recent, _state.value.recentLive[recent.code])

    private fun openRecent(recent: CoopRecent, live: CoopRoom?) {
        if (live == null || live.isClosed || _state.value.busy) return
        if (live.isFull && recent.role != "host") return
        if (recent.role == "host") {
            scope.launch(Dispatchers.Default) {
                _state.update { it.copy(busy = true, error = null, joiningRoomCode = recent.code) }
                runCatching { net { api.lobby(recent.code, recent.token) } }
                    .onSuccess { lobby ->
                        val relay = runCatching { net { api.joinRoomRelayInfo() } }.getOrNull()
                        if (relay == null) { _state.update { it.copy(busy = false, joiningRoomCode = null, error = "เชื่อมต่อเซิร์ฟเวอร์ไม่ได้ ลองใหม่อีกครั้ง") }; return@launch }
                        val ticket = CoopTicket(recent.code, recent.token, lobby.youId, relay, lobby.room, prefs.getString("pin_${recent.code}", null))
                        _state.value.active?.ticket?.code?.takeIf { it != recent.code }?.let { CoopVoiceService.stop(it) }
                        val slot = readHostSlot(recent.code)
                        val newFarm = slot == null && prefs.getBoolean("new_farm_${recent.code}", false)
                        _state.update { it.copy(busy = false, joiningRoomCode = null, lobby = lobby, active = ActiveRoom(ticket, "host", lobby.room.roomName ?: recent.roomName, slot, newFarm)) }
                        go(CoopScreen.LOBBY)
                    }
                    .onFailure { e ->
                        if (e is CancellationException) return@onFailure
                        _state.update { it.copy(busy = false, joiningRoomCode = null, error = errorText(e)) }
                    }
            }
        } else {
            join(recent.code, rejoinToken = recent.token)
        }
    }

    // ---------- host: pick farm + create ----------
    fun loadFarms() {
        scope.launch(Dispatchers.Default) {
            val farms = runCatching { CoopSaves.list(context) }.getOrDefault(emptyList())
            _state.update { s ->
                val newFarm = s.creatingFarm || farms.isEmpty()
                val selected = if (newFarm) null else s.selectedSlot?.takeIf { slot -> farms.any { it.slot == slot } } ?: farms.firstOrNull()?.slot
                val farm = farms.firstOrNull { it.slot == selected }
                s.copy(
                    farms = farms, selectedSlot = selected, creatingFarm = newFarm, maxPlayers = defaultMax(farm),
                    roomNameInput = farm?.let { CoopApi.sanitizeName(it.farmName, CoopConfig.ROOM_NAME_MAX) } ?: s.roomNameInput,
                )
            }
        }
    }

    internal fun isHostingSave(slot: String): Boolean {
        val active = _state.value.active?.takeIf { it.role == "host" } ?: return false
        return active.saveSlot == slot || readHostSlot(active.ticket.code) == slot
    }

    /** Deletes the farm's save folder (shared with the game). Blocked while a room is open for it or the game is running it. */
    fun deleteFarm(slot: String) {
        if (_state.value.deletingSlot != null) return
        if (isHostingSave(slot)) {
            _state.update { it.copy(error = "ปิดห้องก่อนค่อยลบฟาร์ม") }
            return
        }
        _state.update { it.copy(deletingSlot = slot, error = null) }
        scope.launch(Dispatchers.Default) {
            val busy = withContext(Dispatchers.IO) { CoopLauncher.gameBusyWithFarm(context) }
            if (busy) {
                _state.update { it.copy(deletingSlot = null, error = "ปิดเกมก่อนค่อยลบฟาร์ม") }
                return@launch
            }
            val result = CoopSaves.delete(context, slot)
            val farms = runCatching { CoopSaves.list(context) }.getOrDefault(emptyList())
            _state.update { st ->
                val newFarm = st.creatingFarm || farms.isEmpty()
                val selected = if (newFarm) null else st.selectedSlot?.takeIf { sl -> farms.any { it.slot == sl } } ?: farms.firstOrNull()?.slot
                val farm = farms.firstOrNull { it.slot == selected }
                st.copy(
                    deletingSlot = null, farms = farms, selectedSlot = selected, creatingFarm = newFarm,
                    maxPlayers = defaultMax(farm), roomNameInput = farm?.let { CoopApi.sanitizeName(it.farmName, CoopConfig.ROOM_NAME_MAX) } ?: "",
                    error = when (result) {
                        CoopSaves.DeleteResult.Deleted, CoopSaves.DeleteResult.NotFound -> null
                        CoopSaves.DeleteResult.Unsafe -> "ลบฟาร์มนี้ไม่ได้"
                        is CoopSaves.DeleteResult.Failed -> "ลบฟาร์มไม่สำเร็จ: ${result.reason}"
                    },
                )
            }
            if (result == CoopSaves.DeleteResult.Deleted) withContext(Dispatchers.Main) {
                android.widget.Toast.makeText(context, "ลบฟาร์มแล้ว", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun defaultMax(farm: CoopFarm?): Int = if (farm == null) 4 else (farm.cabins + 1).coerceIn(2, CoopConfig.MAX_PLAYERS)

    fun selectFarm(slot: String) = _state.update { s ->
        val farm = s.farms?.firstOrNull { it.slot == slot }
        s.copy(selectedSlot = slot, creatingFarm = false, maxPlayers = defaultMax(farm), roomNameInput = farm?.let { CoopApi.sanitizeName(it.farmName, CoopConfig.ROOM_NAME_MAX) } ?: s.roomNameInput)
    }

    fun selectNewFarm() = _state.update { state ->
        if (state.creatingFarm) state else state.copy(creatingFarm = true, selectedSlot = null, maxPlayers = 4, roomNameInput = "")
    }

    private fun readHostSlot(code: String): String? {
        val saved = prefs.getString("slot_$code", null)
        if (saved != null) return saved
        return CoopLauncher.readCreatedFarmSlot(context, code)?.also {
            prefs.edit().putString("slot_$code", it).remove("new_farm_$code").apply()
        }
    }

    /** Room name field (emoji allowed); sanitized live with the same rules as the server. */
    fun setRoomName(raw: String) = _state.update {
        // light filtering while typing (keeps Thai IME composition intact); full sanitize happens on create
        val cleaned = raw.replace(Regex("[\\r\\n<>\"'`\\\\]"), "")
        val graphemes = java.text.BreakIterator.getCharacterInstance().let { b -> b.setText(cleaned); var n = 0; while (b.next() != java.text.BreakIterator.DONE) n++; n }
        if (graphemes > CoopConfig.ROOM_NAME_MAX) it else it.copy(roomNameInput = cleaned)
    }
    fun setTagInput(tag: String?) = _state.update { it.copy(tagInput = if (it.tagInput == tag) null else tag) }
    /** Private rooms always get a 6-digit PIN (generated here, host may retype it); public rooms have none. */
    fun setPublic(on: Boolean) = _state.update { it.copy(isPublic = on, createPin = if (on) "" else it.createPin.takeIf { p -> p.length == 6 } ?: randomPin()) }
    fun setCreateChatEnabled(enabled: Boolean) = _state.update { it.copy(createChatEnabled = enabled) }
    fun setCreateVoiceEnabled(enabled: Boolean) = _state.update { it.copy(createVoiceEnabled = enabled) }
    fun regeneratePin() = _state.update { it.copy(createPin = randomPin()) }
    private fun randomPin() = java.security.SecureRandom().nextInt(1_000_000).toString().padStart(6, '0')
    fun setMaxPlayers(n: Int) = _state.update { it.copy(maxPlayers = n.coerceIn(2, CoopConfig.MAX_PLAYERS)) }

    fun setRequiredModsEnabled(enabled: Boolean) {
        _state.update { it.copy(modDraft = it.modDraft.copy(enabled = enabled), modError = null) }
        if (!enabled) return
        _state.update { it.copy(modDraft = it.modDraft.copy(installed = null, failed = false)) }
        scope.launch(Dispatchers.Default) {
            try {
                val mods = roomMods().installed
                _state.update { it.copy(modDraft = it.modDraft.copy(installed = mods, failed = false)) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(modDraft = it.modDraft.copy(failed = true)) }
            }
        }
    }

    fun setExactModVersions(value: Boolean) = _state.update { it.copy(modDraft = it.modDraft.copy(exactVersions = value)) }
    fun setOnlyAllowedMods(value: Boolean) = _state.update { it.copy(modDraft = it.modDraft.copy(onlyAllowed = value)) }
    fun toggleRequiredMod(rawId: String) = _state.update {
        val id = rawId.lowercase()
        val ids = it.modDraft.ids
        it.copy(modDraft = it.modDraft.copy(ids = if (id in ids) ids - id else ids + id), modError = null)
    }

    fun selectAllRequiredMods(value: Boolean) = _state.update {
        val selected = if (!value) emptySet() else it.modDraft.installed.orEmpty().filter { mod -> mod.isEnabled }
            .mapTo(mutableSetOf()) { mod -> mod.uniqueId.lowercase() }
        it.copy(modDraft = it.modDraft.copy(ids = selected), modError = null)
    }

    fun setRequiredModLink(id: String, url: String) = _state.update {
        val key = id.lowercase()
        val links = it.modDraft.urls
        it.copy(modDraft = it.modDraft.copy(urls = if (url.isBlank()) links - key else links + (key to url)))
    }

    fun refreshModReview() {
        val initial = _state.value
        val review = initial.modReview ?: return
        if (initial.busy || reviewJob?.isActive == true) return
        _state.update { it.copy(modReview = review.copy(check = null, failed = false), modError = null) }
        reviewJob = scope.launch(Dispatchers.Default) {
            try {
                val check = checkRoomMods(review.room, roomMods())
                _state.update { if (it.modReview?.room == review.room) it.copy(modReview = review.copy(check = check)) else it }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { if (it.modReview?.room == review.room) it.copy(modReview = review.copy(failed = true)) else it }
            }
        }
    }

    fun confirmReviewedJoin() {
        val request = modJoin ?: return
        val review = _state.value.modReview ?: return
        if (review.check?.canJoin != true) return
        join(request.code, request.token, request.pin, request.friendGrant)
    }

    fun currentModRules(): RoomModRules? = _state.value.modReview?.room?.modRules

    fun createRoom() {
        val s = _state.value
        if (s.busy || s.deletingSlot != null || s.farms == null) return
        if (s.active != null) {
            _state.update { it.copy(error = "ออกจากห้องปัจจุบันก่อนสร้างห้องใหม่") }
            return
        }
        val farm = s.farms.firstOrNull { it.slot == s.selectedSlot }
        if (!s.creatingFarm && farm == null) return
        _state.update { it.copy(busy = true, error = null) }
        scope.launch(Dispatchers.Default) {
            try {
                val version = gameVersion()?.takeIf { it.isNotBlank() } ?: error("ไม่พบเกม Stardew Valley บนเครื่อง")
                val roomName = CoopApi.sanitizeName(s.roomNameInput, CoopConfig.ROOM_NAME_MAX)
                    .ifBlank { CoopApi.sanitizeName(farm?.farmName.orEmpty(), CoopConfig.ROOM_NAME_MAX) }
                    .ifBlank { "ฟาร์มใหม่" }
                val pin = if (s.isPublic) null else s.createPin.takeIf { it.length == 6 } ?: randomPin()
                val rules = if (s.modDraft.enabled) {
                    if (!net { api.supportsRequiredMods() }) throw ModRuleError("server_unsupported")
                    makeRoomModRules(s.modDraft, roomMods())
                } else null
                val ticket = net { api.createRoom(roomName, s.playerName, version, s.maxPlayers, s.tagInput, farm?.farmType, s.isPublic, pin, s.createChatEnabled, s.createVoiceEnabled, rules) }
                val active = ActiveRoom(ticket, "host", ticket.room.roomName ?: roomName, farm?.slot, s.creatingFarm)
                if (s.creatingFarm) withContext(Dispatchers.IO) { CoopLauncher.clearCreatedFarmSlot(context, ticket.code) }
                prefs.edit()
                    .putString("slot_${ticket.code}", farm?.slot)
                    .putString("pin_${ticket.code}", ticket.pin)
                    .putBoolean("new_farm_${ticket.code}", s.creatingFarm)
                    .apply()
                remember(active)
                _state.update { it.copy(busy = false, active = active, lobby = null) }
                go(CoopScreen.LOBBY)
            } catch (e: TimeoutCancellationException) {
                _state.update { it.copy(busy = false, error = errorText(e)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ModRuleError) {
                _state.update { it.copy(busy = false, modError = e.key + (e.detail?.let { detail -> "|$detail" } ?: "")) }
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, error = errorText(e)) }
            }
        }
    }

    // ---------- friend: enter code + join ----------
    fun setCodeInput(raw: String) {
        val digits = raw.filter(Char::isDigit).take(6)
        _state.update { it.copy(codeInput = digits, error = null, pinNeeded = if (digits.length < 6) false else it.pinNeeded) }
        if (digits.length == 6 && !_state.value.busy) join(digits, pin = _state.value.pinInput.ifBlank { null })
    }

    fun setPinInput(raw: String) = _state.update { it.copy(pinInput = raw.filter(Char::isDigit).take(6), error = null) }
    fun setCreatePin(raw: String) = _state.update { it.copy(createPin = raw.filter(Char::isDigit).take(6)) }

    /** "เข้าห้อง" button on the enter-code page (needed once a PIN is asked for). */
    fun submitJoin() {
        val s = _state.value
        if (s.codeInput.length == 6 && !s.busy) join(s.codeInput, pin = s.pinInput.ifBlank { null })
    }

    fun join(code: String, rejoinToken: String? = null, pin: String? = null, friendGrant: String? = null) {
        val previous = _state.value
        if (previous.busy) return
        val request = ModJoin(code, rejoinToken, pin, friendGrant)
        _state.update { it.copy(busy = true, error = null, modError = null, joiningRoomCode = code) }
        scope.launch(Dispatchers.Default) {
            var version: String? = null
            try {
                val playerName = _state.value.playerName
                version = gameVersion()
                val known = previous.modReview?.room?.takeIf { it.code == code }
                if (version.isNullOrBlank() && known == null && !net { api.room(code) }.requiresMods) {
                    error("ไม่พบเกม Stardew Valley บนเครื่อง")
                }
                val ticket = if (known != null) {
                    val check = reviewForJoin(request, known) ?: return@launch
                    net { api.joinRoom(code, playerName, check.installedGame.orEmpty(), rejoinToken, pin, check, friendGrant) }
                } else {
                    try {
                        net { api.joinRoom(code, playerName, version.orEmpty(), rejoinToken, pin, friendGrant = friendGrant) }
                    } catch (e: CoopApiException) {
                        val room = e.room?.takeIf { e.error == "required_mods" && it.modRules != null } ?: throw e
                        val check = reviewForJoin(request, room) ?: return@launch
                        net { api.joinRoom(code, playerName, check.installedGame.orEmpty(), rejoinToken, pin, check, friendGrant) }
                    }
                }
                val active = ActiveRoom(ticket, "client", ticket.room.roomName ?: "ห้อง $code", null)
                _state.value.active?.ticket?.code?.takeIf { it != code }?.let { CoopVoiceService.stop(it) }
                remember(active)
                _state.update { it.copy(busy = false, joiningRoomCode = null, active = active, lobby = null, pinInput = "", pinNeeded = false) }
                go(CoopScreen.LOBBY)
                if (ticket.room.canEnterFarm) startGame()
            } catch (e: Exception) {
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                val needPin = e is CoopApiException && (e.error == "pin_required" || e.error == "bad_pin")
                val newRules = (e as? CoopApiException)?.room?.takeIf { e.error == "required_mods" && it.modRules != null }
                if (newRules != null) {
                    showModReview(request, newRules, null, failed = true)
                } else {
                    if (needPin && _state.value.screen != CoopScreen.ENTER_CODE) go(CoopScreen.ENTER_CODE, keepInput = code)
                    _state.update { it.copy(busy = false, joiningRoomCode = null,
                        error = if (e is CoopApiException && e.error == "pin_required") null else errorText(e, version),
                        pinNeeded = it.pinNeeded || needPin, codeInput = if (needPin) code else it.codeInput) }
                }
            }
        }
    }

    private suspend fun reviewForJoin(request: ModJoin, room: CoopRoom): RoomModCheck? {
        val check = try {
            checkRoomMods(room, roomMods())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            showModReview(request, room, null, failed = true)
            return null
        }
        if (check.canJoin) return check
        showModReview(request, room, check)
        return null
    }

    private fun showModReview(request: ModJoin, room: CoopRoom, check: RoomModCheck?, failed: Boolean = false) {
        stopPolling()
        modJoin = request
        _state.update { it.copy(screen = CoopScreen.CHECK_MODS, modReview = RoomModReview(room, check, failed),
            busy = false, joiningRoomCode = null, error = null, modError = null) }
    }

    // ---------- lobby ----------
    private fun startPolling() {
        pollJob?.cancel()
        val active = _state.value.active ?: return
        pollJob = scope.launch(Dispatchers.Default) {
            while (isActive && _state.value.screen == CoopScreen.LOBBY && (_state.value.panelOpen || active.role == "client")) {
                runCatching { net { api.lobby(active.ticket.code, active.ticket.token) } }
                    .onSuccess { lobby ->
                        _state.update { it.copy(lobby = lobby, error = null) }
                        if (lobby.room.isClosed) { roomEnded("โฮสต์ปิดห้องแล้ว"); return@launch }
                        // friends follow the host into the game automatically
                        if (active.role == "client" && lobby.room.canEnterFarm && autoLaunchedCode != active.ticket.code) { autoLaunchedCode = active.ticket.code; startGame(); return@launch }
                    }
                    .onFailure { e ->
                        if (e is CancellationException) return@onFailure
                        if (e is CoopApiException && (e.httpStatus == 410 || e.httpStatus == 404 || e.httpStatus == 401)) { roomEnded("ห้องนี้ปิดแล้ว"); return@launch }
                        _state.update { it.copy(error = errorText(e)) }
                    }
                delay(2_000)
            }
        }
    }

    private fun stopPolling() { pollJob?.cancel(); pollJob = null }

    private suspend fun roomEnded(message: String) {
        _state.value.active?.let { CoopVoiceService.stop(it.ticket.code) }
        autoLaunchedCode = null; pendingLaunch = false; cancelGameReady()
        withContext(Dispatchers.IO) { CoopLauncher.clearSession(context) }
        _state.update { it.copy(active = null, lobby = null, screen = CoopScreen.HOME, error = message) }
        refreshRecent()
    }

    fun setReady(ready: Boolean) {
        val active = _state.value.active ?: return
        scope.launch(Dispatchers.Default) {
            runCatching { net { api.ready(active.ticket.code, active.ticket.token, ready) } }
                .onSuccess { lobby -> _state.update { it.copy(lobby = lobby) } }
                .onFailure { e ->
                    if (e is CancellationException) return@onFailure
                    _state.update { it.copy(error = errorText(e)) }
                }
        }
    }

    fun leave() {
        val active = _state.value.active ?: return
        CoopVoiceService.stop(active.ticket.code)
        scope.launch(Dispatchers.Default) {
            autoLaunchedCode = null; pendingLaunch = false; cancelGameReady()
            runCatching { net { api.leave(active.ticket.code, active.ticket.token) } }
            if (active.role != "host") forgetRecent(active.ticket.code)
            withContext(Dispatchers.IO) { CoopLauncher.clearSession(context) }
            _state.update { it.copy(active = null, lobby = null) }
            go(CoopScreen.HOME)
        }
    }

    // ---------- start game ----------
    /** The app window is visible (true) or the app is in the background (false). Android only lets a visible app open the game. */
    fun setForeground(visible: Boolean) {
        foreground = visible
        if (!visible) return
        cancelGameReady()
        refreshModReview()
        if (pendingLaunch) {
            pendingLaunch = false
            scope.launch(Dispatchers.Default) {
                // the notification may already have opened the game with this request: do not pull the player back into it
                val active = _state.value.active
                val room = active?.ticket?.room
                if (room?.modRules != null) {
                    withContext(Dispatchers.IO) { CoopLauncher.clearSession(context) }
                    launchJob?.join()
                    startGame()
                } else if (withContext(Dispatchers.IO) { CoopLauncher.sessionPending(context) }) openGameNow()
                else _state.update { it.copy(launchWaitingForeground = false, launched = true, launchProgress = 1f) }
            }
        }
    }

    private suspend fun openGameNow() {
        _state.update { it.copy(launchWaitingForeground = false, launchProgress = 0.9f, connectingStep = "กำลังเปิดเกม… รอสักครู่ (ครั้งแรกอาจใช้เวลา 30–60 วินาที)") }
        withContext(Dispatchers.Main) { launchGame() }
        _state.update { it.copy(launched = true, launchProgress = 1f) }
    }

    /** Host: marks the room started then opens its farm. Friend: called automatically when the host started. */
    fun startGame() {
        val active = _state.value.active ?: return
        if (launchJob?.isActive == true || pendingLaunch) return
        stopPolling()
        pendingLaunch = false
        if (active.role != "host") autoLaunchedCode = active.ticket.code
        _state.update { it.copy(screen = CoopScreen.CONNECTING, connectingStep = if (active.role == "host") "กำลังเริ่มห้อง…" else "โฮสต์เริ่มเกมแล้ว กำลังเข้าฟาร์ม…", launchFailed = null, error = null, launched = false, launchProgress = 0.1f, launchWaitingForeground = false) }
        launchJob?.cancel()
        launchJob = scope.launch(Dispatchers.Default) {
            try {
                val room = active.ticket.room
                if (room.modRules != null) {
                    if (!foreground) {
                        pendingLaunch = true
                        _state.update { it.copy(launchWaitingForeground = true, launchProgress = 0.25f) }
                        return@launch
                    }
                    val snapshot = roomMods()
                    val rules = if (active.role == "host") room.modRules.copy(onlyAllowed = false) else room.modRules
                    val check = checkRoomMods(room.copy(modRules = rules), snapshot)
                    if (!check.canJoin) {
                        if (active.role == "host") throw ModRuleError("changed_mods")
                        showModReview(ModJoin(room.code, active.ticket.token, null), room, check)
                        return@launch
                    }
                }
                val slot = if (active.role == "host") readHostSlot(active.ticket.code) ?: active.saveSlot else null
                val createFarm = active.role == "host" && active.newFarm && slot == null
                if (active.role == "host" && !createFarm && slot.isNullOrBlank()) error("ไม่พบเซฟของห้องนี้ กรุณาสร้างห้องใหม่")
                _state.update { it.copy(connectingStep = "กำลังเตรียมมอด Kpzi Co-op…", launchProgress = 0.3f) }
                CoopLauncher.installMod(context)
                CoopLauncher.unlockCoopMenu(context)
                _state.update { it.copy(connectingStep = "กำลังเตรียมห้อง #${active.ticket.code}…", launchProgress = 0.5f) }
                if (active.role == "host") {
                    val started = net { api.start(active.ticket.code, active.ticket.token) }
                    _state.update { it.copy(lobby = started) }
                }
                CoopLauncher.writeSession(
                    context = context,
                    role = if (active.role == "host") "host" else "client",
                    ticket = active.ticket,
                    roomName = active.roomName,
                    maxPlayers = _state.value.lobby?.room?.maxPlayers ?: active.ticket.room.maxPlayers,
                    saveSlot = slot,
                    newFarm = createFarm,
                    playerName = _state.value.playerName,
                )
                _state.update {
                    it.copy(launchProgress = 0.7f, connectingStep = if (active.role == "host") "กำลังเปิดฟาร์ม ${active.roomName}… เกมจะเปิดห้องให้เอง" else "กำลังเข้าฟาร์มของโฮสต์… เกมจะเข้าห้องให้เอง")
                }
                if (!foreground) {
                    // Android blocks starting an activity from the background: ask the user with a heads-up notification, and open the game as soon as the app is visible again
                    pendingLaunch = true
                    _state.update { it.copy(launchWaitingForeground = true, connectingStep = "โฮสต์เริ่มเกมแล้ว! แตะการแจ้งเตือนหรือเปิดแอปเพื่อเข้าฟาร์ม") }
                    if (room.modRules == null) notifyGameReady(active.roomName)
                    return@launch
                }
                openGameNow()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is CoopApiException && e.error == "not_ready") {
                    _state.update { it.copy(screen = CoopScreen.LOBBY, error = errorText(e), launchProgress = 0f) }
                    startPolling()
                } else {
                    _state.update { it.copy(launchFailed = errorText(e), launchProgress = 0f) }
                }
            }
        }
    }

    suspend fun modStatus(): String? = withContext(Dispatchers.IO) { CoopLauncher.readStatus(context) }

    // ---------- diagnostics ----------
    fun toggleDiagnostics() {
        _state.update { it.copy(diagOpen = !it.diagOpen, logResult = null) }
        refreshDiagnostics()
    }

    fun refreshDiagnostics() {
        scope.launch(Dispatchers.Default) { _state.update { it.copy(diag = CoopDiagnostics.read(context)) } }
    }

    /** Uploads the tail of SMAPI-latest.txt + the mod's status.json to our server; shows the log id. */
    fun sendLog() {
        if (_state.value.logSending) return
        scope.launch(Dispatchers.Default) {
            _state.update { it.copy(logSending = true, logResult = null) }
            val diag = CoopDiagnostics.read(context)
            val text = CoopDiagnostics.buildUpload(context, diag)
            runCatching {
                net { api.uploadLog(
                    log = text,
                    app = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty(),
                    mod = diag.modVersion ?: "not installed",
                    device = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} / Android ${android.os.Build.VERSION.RELEASE}",
                ) }
            }
                .onSuccess { id -> _state.update { it.copy(logSending = false, diag = diag, logResult = "ส่งแล้ว รหัส log: $id") } }
                .onFailure { e ->
                    if (e is CancellationException) return@onFailure
                    _state.update { it.copy(logSending = false, diag = diag, logResult = "ส่งไม่สำเร็จ: " + errorText(e)) }
                }
        }
    }

    /** Every relay call gets a hard ceiling so a stalled connection can never leave the UI stuck on a spinner. */
    private suspend fun <T> net(block: suspend () -> T): T = withTimeout(NET_TIMEOUT_MS) { block() }

    // ---------- errors ----------
    private fun errorText(e: Throwable, myVersion: String? = null): String = when (e) {
        is TimeoutCancellationException -> "เซิร์ฟเวอร์ตอบช้าเกินไป ลองใหม่อีกครั้ง"
        is ModRuleError -> "รายการมอดของห้องเปลี่ยนไป ตรวจมอด เกม และ SMAPI ก่อนเริ่ม"
        is CoopApiException -> when (e.error) {
            "bad_mod_rules" -> "ข้อมูลมอดของห้องไม่ถูกต้อง"
            "required_mods" -> "กรุณาตรวจมอดที่ห้องต้องใช้ก่อนเข้าร่วม"
            "network" -> "เชื่อมต่อเซิร์ฟเวอร์ไม่ได้ ตรวจอินเทอร์เน็ตแล้วลองใหม่"
            "not_found" -> "ไม่พบห้องนี้ ตรวจรหัสอีกครั้ง"
            "closed" -> "ห้องนี้ปิดแล้ว"
            "bad_pin" -> "PIN ไม่ถูกต้อง"
            "pin_required" -> "ห้องนี้ต้องใส่ PIN"
            "pin_locked" -> "ใส่ PIN ผิดหลายครั้ง รอ 1 นาทีแล้วลองใหม่"
            "bad_pin_format" -> "PIN ต้องเป็นตัวเลข 6 หลัก"
            "full" -> e.room?.let { "ห้องเต็มแล้ว (👥 ${it.players}/${it.maxPlayers})" } ?: "ห้องเต็มแล้ว"
            "friend_grant_expired" -> "คำเชิญหมดอายุหรือถูกใช้แล้ว กรุณาขอคำเชิญใหม่"
            "version_mismatch" -> "เวอร์ชันเกมไม่ตรงกับโฮสต์ (โฮสต์ ${e.hostVersion ?: "?"} · คุณ ${myVersion ?: "?"})"
            "not_ready" -> "เพื่อนยังไม่กดพร้อม รอให้เพื่อนกด \"พร้อม\" ก่อน"
            "rate_limited" -> "ลองบ่อยเกินไป รอสักครู่แล้วลองใหม่"
            "too_many_rooms" -> "เปิดห้องค้างไว้หลายห้องแล้ว ปิดห้องเก่าก่อน"
            "server_busy" -> "เซิร์ฟเวอร์ไม่ว่าง ลองใหม่ภายหลัง"
            "unauthorized" -> "สิทธิ์เข้าห้องหมดอายุ ใส่รหัสห้องใหม่อีกครั้ง"
            "relay_unavailable" -> "เซิร์ฟเวอร์เล่นด้วยกันปิดปรับปรุงชั่วคราว"
            else -> "เกิดข้อผิดพลาด (${e.error})"
        }
        else -> e.message ?: "เกิดข้อผิดพลาด"
    }

    private companion object { const val NET_TIMEOUT_MS = 20_000L }
}
