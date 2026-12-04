package com.example.kpzi.coop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Kpzi co-op room server (kpzi-coop-relay behind kpzi-api). No secrets on the client: rooms use per-room tokens. */
object CoopConfig {
    const val API_BASE = "https://cyberapi.carwraman.shop/api/coop"
    const val VOICE_WS = "wss://cyberapi.carwraman.shop/api/coop/ws"
    const val JOIN_PAGE = "$API_BASE/j/"
    const val ROOM_NAME_MAX = 24
    const val PLAYER_NAME_MAX = 20
    const val MAX_PLAYERS = 16
}

data class CoopRelay(val host: String, val port: Int, val ws: String)

data class CoopRoom(
    val code: String,
    val roomName: String?,
    val players: Int,
    val maxPlayers: Int,
    /** open | full | closed */
    val state: String,
    val started: Boolean,
    val hostOnline: Boolean,
    val gameVersion: String?,
    val hostName: String?,
    /** one of [CoopTags] keys, or null */
    val tag: String? = null,
    /** one of [CoopFarmTypes] keys, or null */
    val farmType: String? = null,
    val isPublic: Boolean = true,
    val hasPin: Boolean = false,
    val chatEnabled: Boolean = false,
    val voiceEnabled: Boolean = false,
    val requiresMods: Boolean = false,
    val modRules: RoomModRules? = null,
    val createdAtMs: Long = 0L,
) {
    val isClosed get() = state == "closed"
    val isFull get() = state == "full"
    val canEnterFarm get() = started && hostOnline && !isClosed
}

data class CoopPlayer(
    val id: Int,
    val name: String,
    val isHost: Boolean,
    val ready: Boolean,
    val inGame: Boolean,
    val online: Boolean,
    val inVoice: Boolean = false,
    val speaking: Boolean = false,
    val micOn: Boolean = false,
    val serverMuted: Boolean = false,
    val serverDeafened: Boolean = false,
    val selfDeafened: Boolean = false,
    val latencyMs: Int? = null,
) {
    val listening get() = inVoice && !serverDeafened && !selfDeafened
}

data class CoopLobby(val room: CoopRoom, val players: List<CoopPlayer>, val youId: Int, val youIsHost: Boolean)

data class CoopTicket(val code: String, val token: String, val memberId: Int, val relay: CoopRelay, val room: CoopRoom, val pin: String? = null)

data class CoopChatMessage(val id: Long, val senderId: Int, val senderName: String, val text: String, val at: Long = 0)

class CoopApiException(val error: String, val httpStatus: Int, val hostVersion: String? = null, val room: CoopRoom? = null) :
    Exception(error)

class CoopApi(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build(),
    private val base: String = CoopConfig.API_BASE,
) {
    private val json = "application/json; charset=utf-8".toMediaType()

    private suspend fun call(method: String, path: String, body: JSONObject? = null, token: String? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder().url(base + path).header("accept", "application/json")
            if (token != null) builder.header("authorization", "Bearer $token")
            when (method) {
                "GET" -> builder.get()
                else -> builder.method(method, (body ?: JSONObject()).toString().toRequestBody(json))
            }
            val response = try {
                http.newCall(builder.build()).execute()
            } catch (e: IOException) {
                throw CoopApiException("network", 0)
            }
            response.use { res ->
                val text = res.body?.string().orEmpty()
                val obj = runCatching { JSONObject(text.ifBlank { "{}" }) }.getOrElse { JSONObject() }
                if (!res.isSuccessful) {
                    throw CoopApiException(
                        error = obj.optString("error", "http_${res.code}"),
                        httpStatus = res.code,
                        hostVersion = obj.optString("hostVersion").ifBlank { null },
                        room = obj.optJSONObject("room")?.let(::parseRoom),
                    )
                }
                obj
            }
        }

    suspend fun createRoom(
        roomName: String, hostName: String, gameVersion: String, maxPlayers: Int,
        tag: String? = null, farmType: String? = null, isPublic: Boolean = true, pin: String? = null,
        chatEnabled: Boolean = false, voiceEnabled: Boolean = false, modRules: RoomModRules? = null,
    ): CoopTicket =
        parseTicket(
            call(
                "POST", "/rooms",
                JSONObject().put("roomName", roomName).put("hostName", hostName)
                    .put("gameVersion", gameVersion).put("maxPlayers", maxPlayers)
                    .put("tag", tag ?: JSONObject.NULL).put("farmType", farmType ?: JSONObject.NULL)
                    .put("isPublic", isPublic).put("chatEnabled", chatEnabled).put("voiceEnabled", voiceEnabled).apply {
                        if (!pin.isNullOrBlank()) put("pin", pin)
                        if (modRules != null) put("modRules", modRules.json())
                    },
            ),
        )

    /** Public room browser: rooms whose host is online, open first. */
    suspend fun publicRooms(query: String = "", tag: String? = null, spaceOnly: Boolean = false): List<CoopRoom> {
        val q = java.net.URLEncoder.encode(query.trim(), "UTF-8")
        val path = buildString {
            append("/rooms/public?q=").append(q)
            if (tag != null) append("&tag=").append(tag)
            if (spaceOnly) append("&space=1")
        }
        val arr = call("GET", path).optJSONArray("rooms") ?: JSONArray()
        return (0 until arr.length()).map { parseRoom(arr.getJSONObject(it)) }
    }

    /** Uploads a SMAPI log for debugging; returns the short log id to tell support. */
    suspend fun uploadLog(log: String, app: String, mod: String, device: String): String =
        call("POST", "/logs", JSONObject().put("log", log).put("app", app).put("mod", mod).put("device", device)).getString("id")

    suspend fun joinRoom(
        code: String, name: String, gameVersion: String, rejoinToken: String? = null,
        pin: String? = null, check: RoomModCheck? = null, friendGrant: String? = null,
    ): CoopTicket = parseTicket(call("POST", "/rooms/$code/join",
        JSONObject().put("name", name).put("gameVersion", gameVersion).apply {
            if (!pin.isNullOrBlank()) put("pin", pin)
            if (check != null) put("modCheck", check.proof())
            if (friendGrant != null) put("friendGrant", friendGrant)
        }, rejoinToken))

    suspend fun room(code: String): CoopRoom = parseRoom(call("GET", "/rooms/$code").getJSONObject("room"))

    suspend fun friendGrant(ticket: CoopTicket): String =
        call("POST", "/rooms/${ticket.code}/friend-grant", token = ticket.token).getString("grant")

    suspend fun revokeFriendGrant(ticket: CoopTicket, grant: String) {
        call("POST", "/rooms/${ticket.code}/friend-revoke", JSONObject().put("grant", grant), token = ticket.token)
    }

    suspend fun supportsFriendGrants(): Boolean = call("GET", "/health").optBoolean("friendGrants")

    suspend fun supportsRequiredMods(): Boolean = call("GET", "/health").optBoolean("requiredMods")

    /** Relay address for a room we already hold a token for (host re-opening its lobby). */
    suspend fun joinRoomRelayInfo(): CoopRelay {
        val r = call("GET", "/health").getJSONObject("relay")
        return CoopRelay(r.getString("host"), r.getInt("port"), r.optString("ws"))
    }

    suspend fun rooms(codes: List<String>): List<CoopRoom> {
        if (codes.isEmpty()) return emptyList()
        val arr = call("GET", "/rooms?codes=" + codes.joinToString(",")).optJSONArray("rooms") ?: JSONArray()
        return (0 until arr.length()).map { parseRoom(arr.getJSONObject(it)) }
    }

    suspend fun chat(ticket: CoopTicket, after: Long) = chat(ticket.code, ticket.token, after)

    internal suspend fun chat(code: String, token: String, after: Long): List<CoopChatMessage> {
        val entries = call("GET", "/rooms/$code/chat?after=$after", token = token).getJSONArray("messages")
        return List(entries.length()) { parseChat(entries.getJSONObject(it)) }
    }

    suspend fun sendChat(ticket: CoopTicket, text: String) = sendChat(ticket.code, ticket.token, text)

    internal suspend fun sendChat(code: String, token: String, text: String): CoopChatMessage =
        parseChat(call("POST", "/rooms/$code/chat", JSONObject().put("text", text), token).getJSONObject("message"))

    suspend fun lobby(code: String, token: String): CoopLobby = parseLobby(call("GET", "/rooms/$code/lobby", token = token))
    suspend fun ready(code: String, token: String, ready: Boolean): CoopLobby =
        parseLobby(call("POST", "/rooms/$code/ready", JSONObject().put("ready", ready), token))
    suspend fun start(code: String, token: String): CoopLobby = parseLobby(call("POST", "/rooms/$code/start", token = token))
    suspend fun leave(code: String, token: String) { call("POST", "/rooms/$code/leave", token = token) }
    /** Tell the relay whether this member's mic is on, so the room list can show it. */
    suspend fun setMic(code: String, token: String, micOn: Boolean, revision: Long = 0) {
        call("POST", "/rooms/$code/mic", JSONObject().put("mic", micOn).put("revision", revision), token)
    }

    internal suspend fun setListening(code: String, token: String, enabled: Boolean) {
        call("POST", "/rooms/$code/sound", JSONObject().put("enabled", enabled), token)
    }

    internal suspend fun moderate(code: String, token: String, player: Int, action: String) {
        call("POST", "/rooms/$code/moderate", JSONObject().put("memberId", player).put("action", action), token)
    }

    companion object {
        private fun parseChat(o: JSONObject) = CoopChatMessage(
            o.getLong("id"), o.getInt("senderId"), o.getString("senderName"), o.getString("text"), o.optLong("at"),
        )

        fun parseRoom(o: JSONObject) = CoopRoom(
            code = o.optString("code"),
            roomName = o.optString("roomName").takeIf { it.isNotBlank() && it != "null" },
            players = o.optInt("players"),
            maxPlayers = o.optInt("maxPlayers"),
            state = o.optString("state", "closed"),
            started = o.optBoolean("started"),
            hostOnline = o.optBoolean("hostOnline"),
            createdAtMs = o.optLong("createdAt"),
            gameVersion = o.optString("gameVersion").takeIf { it.isNotBlank() && it != "null" },
            hostName = o.optString("hostName").takeIf { it.isNotBlank() && it != "null" },
            tag = o.optString("tag").takeIf { it in CoopTags.keys },
            farmType = o.optString("farmType").takeIf { it in CoopFarmTypes.keys },
            isPublic = o.optBoolean("isPublic", true),
            hasPin = o.optBoolean("hasPin", false),
            chatEnabled = o.optBoolean("chatEnabled"),
            voiceEnabled = o.optBoolean("voiceEnabled"),
            requiresMods = o.optBoolean("requiresMods"),
            modRules = o.optJSONObject("modRules")?.let(RoomModRules::parse),
        )

        fun parseTicket(o: JSONObject): CoopTicket {
            val r = o.getJSONObject("relay")
            return CoopTicket(
                code = o.getString("code"),
                token = o.getString("token"),
                memberId = o.optInt("memberId"),
                relay = CoopRelay(r.getString("host"), r.getInt("port"), r.optString("ws")),
                room = parseRoom(o.getJSONObject("room")),
                pin = o.optString("pin").takeIf { it.length == 6 },
            )
        }

        fun parseLobby(o: JSONObject): CoopLobby {
            val arr = o.optJSONArray("players") ?: JSONArray()
            val you = o.optJSONObject("you") ?: JSONObject()
            return CoopLobby(
                room = parseRoom(o.getJSONObject("room")),
                players = (0 until arr.length()).map {
                    val p = arr.getJSONObject(it)
                    CoopPlayer(p.optInt("id"), p.optString("name"), p.optBoolean("isHost"), p.optBoolean("ready"), p.optBoolean("inGame"), p.optBoolean("online"), p.optBoolean("inVoice"), p.optBoolean("speaking"), p.optBoolean("micOn"),
                        p.optBoolean("serverMuted"), p.optBoolean("serverDeafened"), p.optBoolean("selfDeafened"),
                        p.optInt("latencyMs", -1).takeIf { it >= 0 })
                },
                youId = you.optInt("id"),
                youIsHost = you.optBoolean("isHost"),
            )
        }

        /**
         * Same rules as the relay's sanitizeText: no control/zero-width/bidi chars (the emoji joiner U+200D and
         * variation selectors are kept so emoji like 👨‍👩‍👧 survive), no markup, trimmed, max [max] graphemes.
         */
        fun sanitizeName(raw: String, max: Int): String {
            val cleaned = java.text.Normalizer.normalize(raw, java.text.Normalizer.Form.NFC)
                .replace(Regex("[\\u0000-\\u001f\\u007f-\\u009f\\u200b\\u200c\\u200e\\u200f\\u202a-\\u202e\\u2060-\\u2069\\ufeff\\ufff9-\\ufffb]"), "")
                .replace(Regex("[<>\"'`\\\\]"), "").replace(Regex("\\s+"), " ").trim()
            val it = java.text.BreakIterator.getCharacterInstance()
            it.setText(cleaned)
            var end = 0; var count = 0
            while (count < max) { val next = it.next(); if (next == java.text.BreakIterator.DONE) break; end = next; count++ }
            return cleaned.substring(0, end).trimEnd('\u200d').trim()
        }
    }
}

/** Fixed room tags (server keys -> Thai labels); colours live in the UI. */
object CoopTags {
    val labels = linkedMapOf(
        "coop" to "โหมดร่วมมือ",
        "chill" to "สายชิล",
        "coop_en" to "Co-op",
        "decor" to "แต่งฟาร์ม",
        "chat" to "พูดคุยได้",
        "quest" to "เน้นเควส",
    )
    val keys get() = labels.keys
}

/** Farm map types from the save's <whichFarm> (0..7). */
object CoopFarmTypes {
    val labels = linkedMapOf(
        "standard" to "ฟาร์มมาตรฐาน",
        "riverland" to "ฟาร์มริมน้ำ",
        "forest" to "ฟาร์มป่า",
        "hilltop" to "ฟาร์มเนินเขา",
        "wilderness" to "ฟาร์มป่าเถื่อน",
        "four_corners" to "ฟาร์มสี่มุม",
        "beach" to "ฟาร์มชายหาด",
        "meadowlands" to "ฟาร์มทุ่งหญ้า",
    )
    val keys get() = labels.keys
    fun fromWhichFarm(n: Int?): String = labels.keys.elementAtOrNull(n ?: 0) ?: "standard"
}
