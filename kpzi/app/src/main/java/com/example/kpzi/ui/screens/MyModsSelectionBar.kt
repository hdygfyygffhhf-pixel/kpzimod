package com.example.kpzi.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.ToggleOff
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.kpzi.ui.i18n.tr

@Composable
internal fun MyModsSelectionBar(
    selectedCount: Int,
    allVisibleSelected: Boolean,
    busy: Boolean,
    palette: MyModsPalette,
    onSelectVisible: () -> Unit,
    onEnable: () -> Unit,
    onDisable: () -> Unit,
    onDelete: (() -> Unit)?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        contentColor = palette.textPrimary,
        border = BorderStroke(1.dp, palette.border),
        shadowElevation = 8.dp,
    ) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Checklist, null, Modifier.size(20.dp), tint = palette.primary)
                Spacer(Modifier.size(6.dp))
                Text(
                    tr("$selectedCount รายการที่เลือก", "$selectedCount selected"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("mymods_selection_count"),
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    enabled = !busy,
                    onClick = onSelectVisible,
                    modifier = Modifier.testTag("mymods_select_visible"),
                    contentPadding = PaddingValues(horizontal = 7.dp),
                ) {
                    ActionLabel(
                        if (allVisibleSelected) Icons.Rounded.Deselect else Icons.Rounded.SelectAll,
                        if (allVisibleSelected) tr("ยกเลิกเลือกทั้งหมด", "Clear visible")
                        else tr("เลือกที่แสดง", "Select shown"),
                    )
                }
                IconButton(onClick = onClose, enabled = !busy, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = tr("ออกจากโหมดเลือก", "Exit selection mode"),
                        tint = palette.textSecondary)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                val buttonPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                OutlinedButton(
                    onClick = onEnable,
                    enabled = selectedCount > 0 && !busy,
                    modifier = Modifier.weight(1f).testTag("mymods_bulk_enable"),
                    shape = RoundedCornerShape(13.dp),
                    contentPadding = buttonPadding,
                ) { ActionLabel(Icons.Rounded.ToggleOn, tr("เปิดใช้", "Enable")) }
                OutlinedButton(
                    onClick = onDisable,
                    enabled = selectedCount > 0 && !busy,
                    modifier = Modifier.weight(1f).testTag("mymods_bulk_disable"),
                    shape = RoundedCornerShape(13.dp),
                    contentPadding = buttonPadding,
                ) { ActionLabel(Icons.Rounded.ToggleOff, tr("ปิดใช้", "Disable")) }
                if (onDelete != null) {
                    Button(
                        onClick = onDelete,
                        enabled = selectedCount > 0 && !busy,
                        modifier = Modifier.weight(1f).testTag("mymods_bulk_delete"),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.deleteRed),
                        contentPadding = buttonPadding,
                    ) { ActionLabel(Icons.Rounded.DeleteOutline, tr("ลบ", "Remove")) }
                }
            }
        }
    }
}

@Composable
private fun ActionLabel(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(16.dp))
        Text(text, maxLines = 1)
    }
}
