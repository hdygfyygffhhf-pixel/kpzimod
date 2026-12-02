package com.example.kpzi.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.kpzi.domain.model.InstalledMod
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.LocalKpziColors

private fun InstalledMod.removalKey(): String = "$uniqueId\u0000${manifest.version}\u0000$folderPath"

@Composable
internal fun ModRemovalSelection(
    mods: List<InstalledMod>,
    first: InstalledMod?,
    palette: MyModsPalette,
    initialSelection: List<InstalledMod> = emptyList(),
    onDismiss: () -> Unit,
    onRemove: (List<InstalledMod>) -> Unit,
) {
    val initialKeys = (initialSelection.ifEmpty { listOfNotNull(first) })
        .map(InstalledMod::removalKey).distinct()
    var chosen by rememberSaveable { mutableStateOf(ArrayList(initialKeys)) }
    var query by rememberSaveable { mutableStateOf("") }
    var confirming by rememberSaveable { mutableStateOf(false) }
    val keys = remember(chosen) { chosen.toSet() }
    val selected = remember(mods, keys) { mods.filter { it.removalKey() in keys } }
    val shown = remember(mods, query) {
        val search = query.trim()
        mods.filter {
            it.manifest.name.contains(search, ignoreCase = true) ||
                it.manifest.author.contains(search, ignoreCase = true) || it.uniqueId.contains(search, ignoreCase = true)
        }
    }
    if (confirming) {
        ConfirmModRemoval(selected, mods, palette,
            onBack = { confirming = false },
            onConfirm = { if (selected.isNotEmpty()) onRemove(selected) })
        return
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.padding(horizontal = 16.dp).widthIn(max = 505.dp).fillMaxWidth().fillMaxHeight(.86f),
            shape = RoundedCornerShape(22.dp), color = palette.surface,
            contentColor = palette.textPrimary, border = BorderStroke(1.dp, palette.border),
        ) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(22.dp), tint = palette.deleteRed)
                    Text(tr("เลือกลบหลายมอด", "Remove multiple mods"), style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(140) },
                    modifier = Modifier.fillMaxWidth().testTag("mymods_remove_search"),
                    singleLine = true,
                    placeholder = { Text(tr("ค้นหามอด", "Search mods")) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(18.dp)) },
                    shape = RoundedCornerShape(12.dp),
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("เลือกแล้ว ${selected.size} มอด", "${selected.size} selected"), Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    val visibleKeys = shown.map { it.removalKey() }
                    val allVisibleSelected = shown.isNotEmpty() && visibleKeys.all { it in keys }
                    TextButton(enabled = shown.isNotEmpty(), onClick = {
                        chosen = ArrayList(if (allVisibleSelected) keys - visibleKeys.toSet() else keys + visibleKeys)
                    }, modifier = Modifier.testTag("mymods_remove_select_all")) {
                        Text(when {
                            allVisibleSelected && query.isNotBlank() -> tr("ยกเลิกผลที่เลือก", "Clear results")
                            allVisibleSelected -> tr("ยกเลิกที่เลือก", "Clear selection")
                            query.isNotBlank() -> tr("เลือกผลค้นหาทั้งหมด", "Select all results")
                            else -> tr("เลือกทั้งหมด", "Select all")
                        })
                    }
                }
                if (shown.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(tr("ไม่พบมอด", "No mods found"), color = palette.textSecondary)
                    }
                } else {
                    LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("mymods_remove_list"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(shown, key = InstalledMod::removalKey) { mod ->
                            val key = mod.removalKey()
                            val checked = key in keys
                            Surface(shape = RoundedCornerShape(11.dp),
                                color = if (checked) palette.surfaceSubtle else palette.surface,
                                border = BorderStroke(1.dp, if (checked) palette.primary else palette.border)) {
                                Row(Modifier.fillMaxWidth()
                                    .toggleable(checked, role = Role.Checkbox, onValueChange = {
                                        chosen = ArrayList(if (it) keys + key else keys - key)
                                    })
                                    .testTag("mymods_remove_item_${mod.uniqueId}")
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked, onCheckedChange = null, modifier = Modifier.padding(4.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(mod.manifest.name, style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        val status = if (mod.isEnabled) tr("เปิดใช้งาน", "Enabled") else tr("ปิดใช้งาน", "Disabled")
                                        Text("v${mod.manifest.version} · $status", style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text(tr("ยกเลิก", "Cancel")) }
                    Button(
                        enabled = selected.isNotEmpty(),
                        onClick = { confirming = true },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.deleteRed, contentColor = Color(0xFF2B0E14)),
                        modifier = Modifier.testTag("mymods_remove_review"),
                    ) {
                        Text(tr("ลบ ${selected.size} มอด", "Remove ${selected.size} mods"))
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmModRemoval(
    selected: List<InstalledMod>,
    mods: List<InstalledMod>,
    palette: MyModsPalette,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
) {
    val effects = remember(selected, mods) {
        val ids = selected.mapTo(mutableSetOf()) { it.uniqueId.lowercase() }
        mods.filter { mod ->
            mod.uniqueId.lowercase() !in ids && (
                mod.manifest.contentPackForUniqueId?.lowercase() in ids ||
                    mod.manifest.dependencies.any { it.isRequired && it.uniqueId.lowercase() in ids }
                )
        }
    }
    AlertDialog(
        onDismissRequest = onBack,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        title = { Text(tr("ยืนยันลบ ${selected.size} มอด", "Remove ${selected.size} mods?")) },
        text = {
            Column(Modifier.heightIn(max = 310.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(tr("ตรวจรายการที่จะลบ", "Review the mods to remove"), color = palette.textSecondary)
                selected.forEach { Text("• ${it.manifest.name}") }
                if (effects.isNotEmpty()) {
                    val warning = LocalKpziColors.current.warning
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WarningAmber, null, Modifier.size(17.dp), tint = warning)
                        Text(tr("มอดที่ยังอยู่และต้องใช้มอดในรายการนี้", "Other mods that depend on this selection"),
                            color = warning, style = MaterialTheme.typography.labelLarge)
                    }
                    effects.take(5).forEach { Text("• ${it.manifest.name}", color = palette.textSecondary) }
                    if (effects.size > 5) Text(tr("และอีก ${effects.size - 5} มอด", "And ${effects.size - 5} more"),
                        color = palette.textSecondary)
                }
            }
        },
        dismissButton = { TextButton(onClick = onBack) { Text(tr("กลับไปเลือก", "Back to selection")) } },
        confirmButton = {
            Button(onClick = onConfirm, enabled = selected.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = palette.deleteRed, contentColor = Color(0xFF2B0E14)),
                modifier = Modifier.testTag("mymods_remove_confirm")) {
                Text(tr("ยืนยันลบ", "Confirm removal"))
            }
        },
    )
}
