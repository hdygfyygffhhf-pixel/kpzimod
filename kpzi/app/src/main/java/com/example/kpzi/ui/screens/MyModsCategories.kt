package com.example.kpzi.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.kpzi.data.local.ModCategorySettings
import com.example.kpzi.data.local.modCategoryName
import com.example.kpzi.data.local.validModCategoryName
import com.example.kpzi.ui.i18n.isEnglishLanguage
import com.example.kpzi.ui.i18n.tr

internal data class ModCategoryOption(val id: String, val builtIn: MyModsCategory? = null, val customLabel: String? = null) {
    val icon get() = builtIn?.icon ?: Icons.Rounded.Category
    fun label(english: Boolean) = customLabel ?: builtIn?.label(english).orEmpty()
    fun matches(text: String): Boolean = label(false).contains(text, ignoreCase = true) || label(true).contains(text, ignoreCase = true)
}

internal fun MyModsCategory.option() = ModCategoryOption("built-in:$name", builtIn = this)

internal fun modCategoryOptions(settings: ModCategorySettings): List<ModCategoryOption> =
    settings.custom.map { (id, name) -> ModCategoryOption(id, customLabel = name) } + MyModsCategory.entries.map { it.option() }

@Composable
internal fun ModCategoryFilterButton(selected: ModCategoryOption?, palette: MyModsPalette, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick, modifier.testTag("mymods_category_filter")) {
        Icon(Icons.Rounded.FilterList, null, Modifier.size(16.dp), tint = palette.primary)
        Text(selected?.label(isEnglishLanguage()) ?: tr("ทุกหมวด", "All categories"),
            modifier = Modifier.padding(start = 6.dp), color = palette.primary,
            style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun ModCategoryChooser(
    options: List<ModCategoryOption>,
    selected: String?,
    palette: MyModsPalette,
    onClose: () -> Unit,
    onSelect: (String?) -> Unit,
    modName: String? = null,
    onCreate: ((String) -> Unit)? = null,
) {
    var creating by rememberSaveable { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    val english = isEnglishLanguage()
    val showingForm = creating && onCreate != null
    val label = modCategoryName(input)
    val duplicate = options.any { it.label(false).equals(label, true) || it.label(true).equals(label, true) }
    val valid = validModCategoryName(label) && !duplicate
    val backOrClose: () -> Unit = { if (showingForm) creating = false else onClose() }

    AlertDialog(
        onDismissRequest = backOrClose,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        title = {
            Text(when {
                showingForm -> tr("สร้างหมวดใหม่", "Create category")
                modName != null -> tr("เปลี่ยนหมวดมอด", "Change mod category")
                else -> tr("กรองตามหมวด", "Filter by category")
            })
        },
        text = {
            if (showingForm) {
                OutlinedTextField(
                    input, { input = it.take(144) }, singleLine = true,
                    label = { Text(tr("ชื่อหมวด", "Category name")) },
                    isError = label.isNotEmpty() && !valid,
                    supportingText = {
                        Text(when {
                            duplicate -> tr("มีหมวดชื่อนี้แล้ว", "A category with this name already exists")
                            else -> tr("ใช้ชื่อได้สูงสุด 36 ตัวอักษร", "Up to 36 characters")
                        })
                    },
                    modifier = Modifier.fillMaxWidth().testTag("mymods_category_name"),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (modName != null) Text(modName, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    LazyColumn(Modifier.heightIn(max = 310.dp).testTag("mymods_categories")) {
                        item {
                            CategoryChoice(
                                label = if (modName != null) tr("จัดหมวดอัตโนมัติ", "Automatic category") else tr("ทุกหมวด", "All categories"),
                                option = null,
                                selected = selected == null,
                                palette = palette,
                                onSelect = { onSelect(null) },
                            )
                        }
                        items(options, key = { it.id }) { option ->
                            CategoryChoice(option.label(english), option, selected == option.id, palette, { onSelect(option.id) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (showingForm && onCreate != null) {
                TextButton(enabled = valid, onClick = { onCreate(label) },
                    modifier = Modifier.testTag("mymods_category_create_confirm")) { Text(tr("สร้าง", "Create")) }
            } else if (onCreate != null) {
                TextButton(onClick = { input = ""; creating = true }, modifier = Modifier.testTag("mymods_category_create")) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(17.dp))
                    Text(tr("สร้างหมวดใหม่", "Create category"), Modifier.padding(start = 4.dp))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = backOrClose) {
                Text(if (showingForm) tr("กลับ", "Back") else tr("ปิด", "Close"))
            }
        },
    )
}

@Composable
private fun CategoryChoice(
    label: String,
    option: ModCategoryOption?,
    selected: Boolean,
    palette: MyModsPalette,
    onSelect: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .testTag("mymods_category_option_${option?.id ?: "default"}")
            .padding(vertical = 3.dp).heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        RadioButton(selected, onClick = null)
        Icon(option?.icon ?: Icons.Rounded.AutoAwesome, null, Modifier.size(17.dp),
            tint = option?.builtIn?.fgColor(palette.isDark) ?: palette.primary)
        Text(label, color = palette.textPrimary, style = MaterialTheme.typography.bodyMedium,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
