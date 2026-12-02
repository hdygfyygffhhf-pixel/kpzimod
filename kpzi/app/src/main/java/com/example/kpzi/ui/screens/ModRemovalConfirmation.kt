package com.example.kpzi.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.kpzi.domain.model.InstalledMod
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.LocalKpziColors

@Composable
internal fun ConfirmModRemoval(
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
