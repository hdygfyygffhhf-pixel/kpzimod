package com.example.kpzi.ui.coop

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kpzi.coop.CoopApi
import com.example.kpzi.coop.CoopApiException
import com.example.kpzi.coop.CoopChatMessage
import com.example.kpzi.coop.CoopTicket
import com.example.kpzi.coop.CoopVoiceService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun CoopCommsSwitch(title: String, subtitle: String, enabled: Boolean, tag: String, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = enabled, onCheckedChange = set, modifier = Modifier.testTag(tag))
    }
}

@Composable
internal fun CoopRoomComms(ticket: CoopTicket, chatEnabled: Boolean, voiceEnabled: Boolean) {
    var chatOpen by remember(ticket.code) { mutableStateOf(false) }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
        modifier = Modifier.fillMaxWidth().testTag("coop_room_comms"),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("เพื่อนร่วมฟาร์ม", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            if (chatEnabled) FilterChip(
                selected = chatOpen,
                onClick = { chatOpen = !chatOpen },
                label = { Text("แชทห้อง") },
                leadingIcon = { Icon(Icons.Rounded.ChatBubbleOutline, null, Modifier.size(18.dp)) },
                modifier = Modifier.testTag("coop_room_chat"),
            )
            if (chatEnabled && chatOpen) CoopChatPanel(ticket)
            if (voiceEnabled) CoopVoiceControls(ticket)
        }
    }
}

@Composable
private fun CoopVoiceControls(ticket: CoopTicket) {
    val context = LocalContext.current
    val voice by CoopVoiceService.status.collectAsStateWithLifecycle()
    val listening = voice.code == ticket.code
    val mic = listening && voice.mic
    var permissionDenied by remember(ticket.code) { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        permissionDenied = !allowed
        if (allowed) CoopVoiceService.open(context, ticket, mic = true)
    }
    Row(
        modifier = Modifier.fillMaxWidth().testTag("coop_room_voice"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = listening,
            onClick = {
                if (listening) CoopVoiceService.stop(ticket.code)
                else CoopVoiceService.open(context, ticket, mic = false)
            },
            label = { Text(if (listening) "ออกจากเสียง" else "เข้าฟัง") },
            leadingIcon = { Icon(Icons.Rounded.Headphones, null, Modifier.size(18.dp)) },
        )
        FilterChip(
            selected = mic,
            enabled = !listening || voice.connected,
            onClick = {
                permissionDenied = false
                if (mic) CoopVoiceService.open(context, ticket, mic = false)
                else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
                    CoopVoiceService.open(context, ticket, mic = true)
                else permission.launch(Manifest.permission.RECORD_AUDIO)
            },
            label = { Text(if (mic) "ปิดไมค์" else "เปิดไมค์") },
            leadingIcon = { Icon(if (mic) Icons.Rounded.Mic else Icons.Rounded.MicOff, null, Modifier.size(18.dp)) },
            modifier = Modifier.testTag("coop_room_mic"),
        )
    }
    val status = when {
        permissionDenied -> "อนุญาตใช้ไมค์ในตั้งค่าเพื่อพูดคุย คุณยังเข้าฟังได้"
        voice.error != null -> voice.error
        listening && !voice.connected -> "กำลังเชื่อมต่อเสียง…"
        mic -> "เปิดไมค์แล้ว · ปิดไมค์ได้จากการแจ้งเตือนขณะเล่น"
        listening -> "กำลังฟัง · ไมค์ปิดอยู่"
        else -> "สมาชิกที่เข้าช่องเสียงจะได้ยินกัน แม้อยู่คนละจังหวัด"
    }
    if (status != null) Text(status, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun CoopChatPanel(ticket: CoopTicket) {
    val api = remember { CoopApi() }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    var messages by remember(ticket.code) { mutableStateOf(emptyList<CoopChatMessage>()) }
    var draft by remember(ticket.code) { mutableStateOf("") }
    var sending by remember(ticket.code) { mutableStateOf(false) }
    var loadError by remember(ticket.code) { mutableStateOf<String?>(null) }
    var sendError by remember(ticket.code) { mutableStateOf<String?>(null) }

    fun merge(entries: List<CoopChatMessage>) {
        if (entries.isNotEmpty()) messages = (messages + entries).distinctBy { it.id }.sortedBy { it.id }.takeLast(80)
    }

    LaunchedEffect(ticket.code, ticket.token) {
        var after = 0L
        while (true) {
            try {
                val entries = api.chat(ticket, after)
                merge(entries)
                after = entries.lastOrNull()?.id ?: after
                loadError = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: CoopApiException) {
                if (e.httpStatus in listOf(401, 403, 404, 410)) {
                    loadError = "ห้องนี้ปิดแล้วหรือปิดแชทอยู่"
                    break
                }
                loadError = "กำลังเชื่อมต่อแชทใหม่…"
            } catch (_: Exception) {
                loadError = "กำลังเชื่อมต่อแชทใหม่…"
            }
            delay(3_500)
        }
    }
    LaunchedEffect(messages.lastOrNull()?.id) {
        if (messages.isNotEmpty()) list.scrollToItem(messages.lastIndex)
    }
    if (messages.isEmpty()) Text("เริ่มคุยกับเพื่อนร่วมฟาร์มได้เลย", fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    else LazyColumn(state = list, modifier = Modifier.fillMaxWidth().heightIn(max = 192.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)) {
        items(messages, key = { it.id }) { message ->
            Column(Modifier.fillMaxWidth()) {
                Text(if (message.senderId == ticket.memberId) "คุณ" else message.senderName,
                    fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(message.text, fontSize = 14.sp)
            }
        }
    }
    val error = sendError ?: loadError
    if (error != null) Text(error, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(value = draft, onValueChange = { draft = it.take(400); sendError = null },
            modifier = Modifier.weight(1f).testTag("coop_chat_input"), placeholder = { Text("พิมพ์ข้อความ…") },
            maxLines = 3, singleLine = false)
        IconButton(enabled = draft.isNotBlank() && !sending, onClick = {
            if (sending) return@IconButton
            val pending = draft
            sending = true
            sendError = null
            scope.launch {
                try {
                    merge(listOf(api.sendChat(ticket, pending.trim())))
                    if (draft == pending) draft = ""
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    sendError = "ส่งข้อความไม่ได้ ลองอีกครั้ง"
                } finally {
                    sending = false
                }
            }
        }) {
            Icon(Icons.Rounded.Send, contentDescription = "ส่งข้อความ", tint = MaterialTheme.colorScheme.primary)
        }
    }
}
