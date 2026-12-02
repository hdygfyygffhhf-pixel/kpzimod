package com.example.kpzi.coop

import org.json.JSONArray
import org.json.JSONObject

/** The Android HUD writes on its UI thread. The SMAPI game thread only reads snapshots. */
internal object GamePlayerTagState {
    private data class Room(val code: String, val member: Int, val createdAt: Long)
    private data class Status(val enabled: Boolean, val microphones: Map<Int, Int>)
    private data class Snapshot(
        val owner: Any,
        val room: Room,
        val status: Status,
        val revision: Long,
        val json: String,
    )

    @Volatile private var snapshot: Snapshot? = null
    private var revision = 0L

    fun publish(owner: Any, session: GameCommsSession, enabled: Boolean, players: List<CoopPlayer>?, realtime: Boolean) {
        val room = Room(session.code, session.memberId, session.createdAt)
        val microphones = buildMap {
            if (enabled && session.voice) {
                players.orEmpty().take(CoopConfig.MAX_PLAYERS).forEach { player ->
                    if (player.id > 0 && player.id != session.memberId && player.isMicActive) {
                        put(player.id, if (realtime && player.isSpeaking) 3 else 1)
                    }
                }
            }
        }
        val status = Status(enabled, microphones)
        val current = snapshot
        if (current != null && current.owner === owner && current.room == room && current.status == status) return
        val rows = JSONArray()
        status.microphones.forEach { (member, flags) -> rows.put(JSONArray().put(member).put(flags)) }
        val nextRevision = ++revision
        val json = JSONObject().put("revision", nextRevision).put("enabled", enabled).put("voices", rows).toString()
        snapshot = Snapshot(owner, room, status, nextRevision, json)
    }

    fun clear(owner: Any) {
        if (snapshot?.owner === owner) snapshot = null
    }

    /** Empty means no current session. Null means the caller already has this revision. */
    fun read(code: String, member: Int, createdAt: Long, revision: Long): String? {
        val current = snapshot ?: return ""
        val room = current.room
        if (room.code != code || room.member != member || room.createdAt != createdAt) return ""
        return current.json.takeIf { current.revision != revision }
    }
}
