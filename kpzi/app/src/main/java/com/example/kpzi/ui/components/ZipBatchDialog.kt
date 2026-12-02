package com.example.kpzi.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.kpzi.engine.installer.BatchItem
import com.example.kpzi.engine.installer.BatchStatus
import com.example.kpzi.engine.installer.PasswordPrompt
import com.example.kpzi.engine.installer.ZipBatchState
import com.example.ui.theme.LocalKpziColors

/** Progress list for "install many ZIPs in one go", with the password prompt layered on top when a file is encrypted. */
@Composable
fun ZipBatchDialog(
    state: ZipBatchState,
    onClose: () -> Unit,
    onSubmitPassword: (String) -> Unit,
    onSkipPassword: () -> Unit,
) {
    ZipBatchCard(state, onClose)
    state.prompt?.let { ZipPasswordDialog(it, onSubmitPassword, onSkipPassword) }
}

@Composable
fun ZipBatchCard(state: ZipBatchState, onClose: () -> Unit) {
    Dialog(onDismissRequest = { if (state.finished) onClose() }, properties = DialogProperties(dismissOnClickOutside = false)) {
        ZipBatchContent(state, onClose)
    }
}

/** The dialog body without its window, so it can also be rendered directly (screenshots). */
@Composable
fun ZipBatchContent(state: ZipBatchState, onClose: () -> Unit) {
    val ext = LocalKpziColors.current
    run {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.8.dp, ext.border),
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.FolderZip, null, tint = ext.accent, modifier = Modifier.size(22.dp))
                    Text(
                        if (state.finished) "ติดตั้งเสร็จแล้ว" else "กำลังติดตั้งมอด",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text("${state.processed}/${state.items.size}", style = MaterialTheme.typography.labelLarge, color = ext.mutedText)
                }
                LinearProgressIndicator(
                    progress = { if (state.items.isEmpty()) 0f else state.processed / state.items.size.toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                    color = ext.accent,
                    trackColor = ext.border,
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).testTag("zip_batch_list"),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(state.items, key = { it.id }) { BatchRow(it) }
                }
                if (state.finished) {
                    Text(
                        "สำเร็จ ${state.okCount} • ข้าม ${state.skippedCount} • ล้มเหลว ${state.failedCount}  — มอดใหม่จะใช้ได้เมื่อเปิดเกมรอบถัดไป",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText,
                    )
                }
                Button(
                    onClick = onClose,
                    modifier = Modifier.fillMaxWidth().testTag("zip_batch_close"),
                ) { Text(if (state.finished) "เสร็จสิ้น" else "ยกเลิกที่เหลือ") }
            }
        }
    }
}

@Composable
private fun BatchRow(item: BatchItem) {
    val ext = LocalKpziColors.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(0.6.dp, ext.border),
    ) {
        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                when (item.status) {
                    BatchStatus.OK -> Icon(Icons.Rounded.CheckCircle, null, tint = ext.success)
                    BatchStatus.FAILED -> Icon(Icons.Rounded.ErrorOutline, null, tint = ext.error)
                    BatchStatus.SKIPPED -> Icon(Icons.Rounded.RemoveCircleOutline, null, tint = ext.warning)
                    BatchStatus.NEEDS_PASSWORD -> Icon(Icons.Rounded.Lock, null, tint = ext.warning)
                    BatchStatus.WORKING -> CircularProgressIndicator(strokeWidth = 2.dp, color = ext.accent, modifier = Modifier.size(18.dp))
                    BatchStatus.WAITING -> Icon(Icons.Rounded.HourglassEmpty, null, tint = ext.mutedText)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val detail = item.detail ?: if (item.status == BatchStatus.WAITING) "รอคิว" else null
                if (detail != null) {
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = when (item.status) {
                            BatchStatus.FAILED -> ext.error
                            BatchStatus.OK -> ext.success
                            else -> ext.mutedText
                        },
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Asks for the password of one encrypted ZIP. The text only lives in this composable until it is handed to the importer. */
@Composable
fun ZipPasswordDialog(prompt: PasswordPrompt, onSubmit: (String) -> Unit, onSkip: () -> Unit) {
    Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
        ZipPasswordContent(prompt, onSubmit, onSkip)
    }
}

@Composable
fun ZipPasswordContent(prompt: PasswordPrompt, onSubmit: (String) -> Unit, onSkip: () -> Unit, initialText: String = "") {
    val ext = LocalKpziColors.current
    var text by remember(prompt) { mutableStateOf(initialText) }
    var visible by remember(prompt) { mutableStateOf(false) }
    run {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.8.dp, ext.border),
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Lock, null, tint = ext.accent, modifier = Modifier.size(22.dp))
                    Text("ไฟล์นี้มีรหัสผ่าน", style = MaterialTheme.typography.titleMedium)
                }
                Text(prompt.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("ใส่รหัสผ่านเพื่อแตกไฟล์และติดตั้งมอด", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("รหัสผ่าน") },
                    isError = prompt.wrong,
                    supportingText = if (prompt.wrong) ({ Text("รหัสผ่านไม่ถูกต้อง ลองใหม่อีกครั้ง", color = ext.error) }) else null,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "แสดง/ซ่อนรหัสผ่าน")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("zip_password_field"),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onSkip, modifier = Modifier.testTag("zip_password_skip")) { Text("ข้ามไฟล์นี้") }
                    Spacer(Modifier.width(6.dp))
                    Button(onClick = { onSubmit(text) }, enabled = text.isNotEmpty(), modifier = Modifier.testTag("zip_password_ok")) { Text("ปลดล็อก") }
                }
            }
        }
    }
}
