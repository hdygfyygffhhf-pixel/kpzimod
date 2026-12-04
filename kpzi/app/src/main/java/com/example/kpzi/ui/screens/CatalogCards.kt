package com.example.kpzi.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kpzi.core.network.ModTranslator
import com.example.kpzi.domain.model.NexusModSummary
import com.example.kpzi.ui.components.CompatibilityBadge
import com.example.kpzi.ui.components.ModCoverThumb
import com.example.kpzi.ui.components.StatusPill
import com.example.kpzi.ui.components.formatCompactCount
import com.example.kpzi.ui.components.formatFileSize
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NotoSansThaiFontFamily

@Composable
internal fun DiscoverSpotlightCard(
    mod: NexusModSummary,
    palette: CatalogPalette,
    isFavorite: Boolean,
    isThaiTranslated: Boolean,
    isEnglish: Boolean,
    onToggleFavorite: () -> Unit,
    onModClick: () -> Unit,
    onDownloadClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val translation = remember(mod.summary, isThaiTranslated) {
        if (isThaiTranslated) ModTranslator.translateModSummary(mod.summary) else null
    }
    val displaySummary = when {
        translation != null -> translation.translatedText
        mod.summary.isNotBlank() -> mod.summary
        else -> tr("มอดสำหรับ Stardew Valley โดย ${mod.author}", "Stardew Valley mod by ${mod.author}")
    }
    val categoryLabel = ModTranslator.translateCategoryName(
        mod.categoryName,
        isThai = !isEnglish || isThaiTranslated,
    )
    val cardBorderColor by animateColorAsState(
        targetValue = if (isFavorite) palette.rose.copy(alpha = 0.55f) else palette.border,
        animationSpec = tween(200),
        label = "spot_border",
    )

    Surface(
        modifier = modifier
            .width(282.dp)
            .testTag("spotlight_mod_${mod.modId}")
            .clickable(onClick = onModClick),
        shape = RoundedCornerShape(22.dp),
        color = palette.surface,
        border = BorderStroke(if (isFavorite) 1.3.dp else 1.dp, cardBorderColor),
        shadowElevation = 3.dp,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp),
            ) {
                ModCoverThumb(
                    pictureUrl = mod.pictureUrl,
                    contentDescription = mod.name,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x700F172A),
                                    Color.Transparent,
                                    Color(0xD60B1220),
                                ),
                            ),
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPill(
                            text = categoryLabel,
                            containerColor = Color(0xCC0F172A),
                            contentColor = Color.White,
                        )
                        StatusPill(
                            text = "v${mod.version}",
                            containerColor = palette.primary.copy(alpha = 0.92f),
                            contentColor = Color.White,
                        )
                    }

                    DiscoverHeartOverlayButton(
                        modId = mod.modId,
                        isFavorite = isFavorite,
                        palette = palette,
                        onToggle = onToggleFavorite,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                        .align(Alignment.BottomStart),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "#${mod.modId}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFE2E8F0),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = Color(0xFF6EE7B7),
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = formatCompactCount(mod.downloads),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ThumbUp,
                                contentDescription = null,
                                tint = Color(0xFFFDA4AF),
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = formatCompactCount(mod.endorsements),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = mod.name,
                    fontFamily = NotoSansThaiFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = displaySummary,
                    fontFamily = NotoSansThaiFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = mod.author,
                            fontSize = 11.5.sp,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onDownloadClick),
                        shape = RoundedCornerShape(10.dp),
                        color = palette.primarySoft,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = tr("โหลดมอด ${mod.name}", "Download ${mod.name}"),
                                tint = palette.primarySoftText,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = tr("เปิด/โหลด", "Get"),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primarySoftText,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DiscoverModCard(
    mod: NexusModSummary,
    palette: CatalogPalette,
    isFavorite: Boolean,
    isThaiTranslated: Boolean,
    isEnglish: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleCardTranslate: () -> Unit,
    onModClick: () -> Unit,
    onDownloadClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isExpanded by rememberSaveable(mod.modId) { mutableStateOf(false) }
    var showOriginalInline by rememberSaveable(mod.modId) { mutableStateOf(false) }

    val translation = remember(mod.summary, isThaiTranslated) {
        if (isThaiTranslated) ModTranslator.translateModSummary(mod.summary) else null
    }
    val translateBg by animateColorAsState(
        targetValue = if (isThaiTranslated) palette.tealSoft else palette.surface,
        animationSpec = tween(180),
        label = "card_tr_bg",
    )
    val translateFg by animateColorAsState(
        targetValue = if (isThaiTranslated) palette.teal else palette.primary,
        animationSpec = tween(180),
        label = "card_tr_fg",
    )
    val cardBorder by animateColorAsState(
        targetValue = if (isFavorite) palette.rose.copy(alpha = 0.52f) else palette.border,
        animationSpec = tween(200),
        label = "card_fav_border",
    )

    val categoryDisplay = ModTranslator.translateCategoryName(
        mod.categoryName,
        isThai = !isEnglish || isThaiTranslated,
    )
    val summaryText = when {
        translation != null -> translation.translatedText
        mod.summary.isNotBlank() -> mod.summary
        else -> tr(
            "ยังไม่มีคำอธิบายสั้นจากผู้พัฒนา กด 'รายละเอียดครบ' เพื่อดูข้อมูลเต็มจาก Nexus Mods",
            "No short summary provided. Tap 'Full Details' to inspect the Nexus Mods page.",
        )
    }
    val canExpandSummary = summaryText.length > 135 || summaryText.count { it == '\n' } >= 3

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("mod_row_${mod.modId}")
            .clickable(onClick = onModClick),
        shape = RoundedCornerShape(22.dp),
        color = palette.surface,
        border = BorderStroke(if (isFavorite) 1.3.dp else 1.dp, cardBorder),
        shadowElevation = if (isFavorite) 3.dp else 1.5.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            // 1. Cover + Identity + Heart Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(modifier = Modifier.size(86.dp)) {
                    ModCoverThumb(
                        pictureUrl = mod.pictureUrl,
                        contentDescription = mod.name,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(17.dp)),
                    )
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(4.dp),
                        shape = RoundedCornerShape(7.dp),
                        color = Color(0xD10F172A),
                    ) {
                        Text(
                            text = "#${mod.modId}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = mod.name,
                            fontFamily = NotoSansThaiFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            lineHeight = 21.sp,
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp),
                        )

                        DiscoverHeartPillButton(
                            modId = mod.modId,
                            isFavorite = isFavorite,
                            palette = palette,
                            onToggle = onToggleFavorite,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = tr("โดย ${mod.author}", "By ${mod.author}"),
                            fontFamily = NotoSansThaiFontFamily,
                            fontSize = 12.5.sp,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        StatusPill(
                            text = "v${mod.version}",
                            containerColor = palette.primarySoft,
                            contentColor = palette.primarySoftText,
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        StatusPill(
                            text = categoryDisplay,
                            containerColor = palette.violetSoft,
                            contentColor = palette.violet,
                        )
                        CompatibilityBadge(level = mod.compatibility)
                        if (isFavorite) {
                            StatusPill(
                                text = tr("รายการโปรด", "Favorite"),
                                containerColor = palette.roseSoft,
                                contentColor = palette.rose,
                                icon = Icons.Rounded.Favorite,
                            )
                        }
                    }
                }
            }

            // 2. Summary Box + Thai Translation Toggle
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(15.dp),
                color = palette.surfaceSubtle,
                border = BorderStroke(
                    width = 0.9.dp,
                    color = if (isThaiTranslated) palette.teal.copy(alpha = 0.48f) else palette.border,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isThaiTranslated) palette.teal else palette.primary),
                            )
                            Text(
                                text = when {
                                    isThaiTranslated && translation?.isAlreadyThai == true ->
                                        tr("ข้อความภาษาไทยอยู่แล้ว", "Already in Thai")
                                    isThaiTranslated ->
                                        tr("คำแปลภาษาไทย", "Thai Translation")
                                    else ->
                                        tr("รายละเอียดมอด", "Mod Summary")
                                },
                                fontFamily = NotoSansThaiFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                color = if (isThaiTranslated) palette.teal else palette.textSecondary,
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .defaultMinSize(minHeight = 36.dp)
                                .testTag("catalog_translate_btn_${mod.modId}")
                                .clickable(onClick = onToggleCardTranslate),
                            shape = RoundedCornerShape(50),
                            color = translateBg,
                            border = BorderStroke(
                                0.8.dp,
                                if (isThaiTranslated) palette.teal.copy(alpha = 0.55f) else palette.border,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = tr("แปลเป็นภาษาไทย", "Translate to Thai"),
                                    tint = translateFg,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (isThaiTranslated) {
                                        tr("แสดงต้นฉบับ", "Original")
                                    } else {
                                        tr("แปลเป็นไทย", "แปลไทย")
                                    },
                                    fontFamily = NotoSansThaiFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    color = translateFg,
                                )
                            }
                        }
                    }

                    Text(
                        text = summaryText,
                        fontFamily = NotoSansThaiFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = palette.textPrimary,
                        maxLines = if (isExpanded) Int.MAX_VALUE else 4,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (isThaiTranslated && translation != null && !translation.isAlreadyThai && mod.summary.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (showOriginalInline) {
                                    tr("ซ่อนข้อความต้นฉบับ (EN)", "Hide original English")
                                } else {
                                    tr("เทียบข้อความต้นฉบับ (EN)", "Compare original English")
                                },
                                fontFamily = NotoSansThaiFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.5.sp,
                                color = palette.primary,
                                modifier = Modifier
                                    .clickable { showOriginalInline = !showOriginalInline }
                                    .padding(vertical = 2.dp),
                            )
                            if (showOriginalInline) {
                                Text(
                                    text = mod.summary,
                                    fontFamily = NotoSansThaiFontFamily,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = palette.textSecondary,
                                )
                            }
                        }
                    }

                    if (canExpandSummary) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { isExpanded = !isExpanded }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = if (isExpanded) tr("ย่อข้อความ", "Show less") else tr("อ่านต่อทั้งหมด", "Read full summary"),
                                fontFamily = NotoSansThaiFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = palette.primary,
                            )
                            Icon(
                                imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // 3. Complete Metadata Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DiscoverMetaStatTile(
                    icon = Icons.Rounded.Download,
                    iconTint = palette.emerald,
                    iconBg = palette.emeraldSoft,
                    label = tr("ดาวน์โหลด", "Downloads"),
                    value = formatCompactCount(mod.downloads),
                    palette = palette,
                    modifier = Modifier.weight(1f),
                )
                DiscoverMetaStatTile(
                    icon = Icons.Rounded.ThumbUp,
                    iconTint = palette.rose,
                    iconBg = palette.roseSoft,
                    label = tr("ถูกใจ", "Endorse"),
                    value = formatCompactCount(mod.endorsements),
                    palette = palette,
                    modifier = Modifier.weight(1f),
                )
                DiscoverMetaStatTile(
                    icon = Icons.Rounded.Schedule,
                    iconTint = palette.sky,
                    iconBg = palette.skySoft,
                    label = tr("อัปเดต", "Updated"),
                    value = formatCatalogDate(mod.updatedEpochSec, isEnglish),
                    palette = palette,
                    modifier = Modifier.weight(1f),
                )
                val sizeBytes = mod.fileSizeBytes
                val hasSize = sizeBytes != null && sizeBytes > 0L
                DiscoverMetaStatTile(
                    icon = if (hasSize) Icons.Rounded.Storage else Icons.Rounded.Tag,
                    iconTint = palette.amber,
                    iconBg = palette.amberSoft,
                    label = if (hasSize) tr("ขนาด", "Size") else "Mod ID",
                    value = if (sizeBytes != null && sizeBytes > 0L) formatFileSize(sizeBytes) else "#${mod.modId}",
                    palette = palette,
                    modifier = Modifier.weight(1f),
                )
            }

            // 4. Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onModClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("catalog_detail_btn_${mod.modId}"),
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, palette.border),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = tr("รายละเอียดครบ", "Full Details"),
                        fontFamily = NotoSansThaiFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Button(
                    onClick = onDownloadClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("download_btn_${mod.modId}"),
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowDownward,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = tr("ดาวน์โหลด", "Download"),
                        fontFamily = NotoSansThaiFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverMetaStatTile(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    label: String,
    value: String,
    palette: CatalogPalette,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = palette.surfaceElevated,
        border = BorderStroke(0.7.dp, palette.border),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = value,
                fontFamily = NotoSansThaiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                fontFamily = NotoSansThaiFontFamily,
                fontSize = 9.5.sp,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
