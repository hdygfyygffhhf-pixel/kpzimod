package com.example.kpzi.ui.saves

import com.example.kpzi.ui.screens.formatMyModsSize

import com.example.kpzi.ui.screens.kpziPressClickable

import com.example.kpzi.saves.FarmMode as SavePlayMode

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kpzi.ui.i18n.isEnglishLanguage
import com.example.kpzi.ui.i18n.tr

@Composable
internal fun SaveGameListCard(
    save: SaveCardModel,
    palette: SavesPalette,
    mascotController: SaveMascotAnimationController,
    onToggleFavorite: () -> Unit,
    onOpenDetails: () -> Unit,
    onOpenActions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isEnglish = isEnglishLanguage()
    val seasonIcon = seasonIcon(save.season)
    val seasonTint = seasonTint(save.season, palette)
    val favScale by animateFloatAsState(
        targetValue = if (save.isFavorite) 1.12f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "fav_pop",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .kpziPressClickable { onOpenDetails() }
            .testTag("save_card_${save.id}"),
        shape = RoundedCornerShape(16.dp),
        color = palette.creamSurface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (palette.isDark) 0.14f else 0.90f)),
        shadowElevation = 2.dp,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Box {
                    SaveCardThumbnailWithFarmer(
                        save = save,
                        palette = palette,
                        mascotController = mascotController,
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(2.dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable { onToggleFavorite() }
                            .testTag("save_fav_${save.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (save.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = tr("ปักหมุดเซฟ", "Favorite save"),
                            tint = if (save.isFavorite) Color(0xFFFACC15) else Color.White,
                            modifier = Modifier
                                .size(12.dp)
                                .scale(favScale),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 32.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = save.folderName,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (save.playMode == SavePlayMode.COOP) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Transparent,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color(0xFFA855F7), palette.coopBadgeBg),
                                            ),
                                        )
                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = null,
                                        tint = palette.coopBadgeText,
                                        modifier = Modifier.size(10.dp),
                                    )
                                    Text(
                                        text = tr("เล่นด้วยกัน", "Co-op"),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.coopBadgeText,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.weight(1f, fill = false),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = palette.skyIcon,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = tr("ผู้เล่น:", "Player:") + " ${save.farmerName}",
                                fontSize = 10.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "• ${tr("ฟาร์ม:", "Farm:")} ${save.farmName}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            tint = palette.emeraldIcon,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = tr("วันที่ ${save.dayOfMonth}", "Day ${save.dayOfMonth}"),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                        )
                        Icon(
                            imageVector = seasonIcon,
                            contentDescription = null,
                            tint = seasonTint,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "${save.season.label(isEnglish)} ${tr("ปี", "Yr")} ${save.year}",
                            fontSize = 10.sp,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MonetizationOn,
                                contentDescription = null,
                                tint = palette.goldAccent,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = formatSaveGold(save.money),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = palette.roseIcon,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = formatPlaytimeHms(save.millisecondsPlayed),
                                fontSize = 10.sp,
                                color = palette.textSecondary,
                            )
                        }
                        Text(
                            text = formatMyModsSize(save.sizeBytes),
                            fontSize = 9.5.sp,
                            color = palette.textSecondary,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = formatLastPlayedDate(save.lastModifiedMs, isEnglish),
                        fontSize = 9.5.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .minimumInteractiveComponentSize()
                    .kpziPressClickable(onClick = onOpenActions)
                    .padding(top = 6.dp, end = 8.dp)
                    .testTag("save_more_${save.id}"),
                contentAlignment = Alignment.TopEnd,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 20.dp)
                        .clip(RoundedCornerShape(50))
                        .background(palette.skySoftBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = tr("ตัวเลือกเซฟ", "Save options"),
                        tint = palette.skyIcon,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun SaveGameGridCard(
    save: SaveCardModel,
    palette: SavesPalette,
    mascotController: SaveMascotAnimationController,
    onToggleFavorite: () -> Unit,
    onOpenDetails: () -> Unit,
    onOpenActions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isEnglish = isEnglishLanguage()
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .kpziPressClickable { onOpenDetails() }
            .testTag("save_grid_${save.id}"),
        shape = RoundedCornerShape(18.dp),
        color = palette.creamSurface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (palette.isDark) 0.14f else 0.90f)),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                SaveCardThumbnailWithFarmer(
                    save = save,
                    palette = palette,
                    mascotController = mascotController,
                )
                Column(horizontalAlignment = Alignment.End) {
                    IconButton(
                        onClick = onOpenActions,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = tr("ตัวเลือกเซฟ", "Save options"),
                            tint = palette.skyIcon,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(26.dp),
                    ) {
                        Icon(
                            imageVector = if (save.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = tr("ปักหมุด", "Favorite"),
                            tint = if (save.isFavorite) Color(0xFFFACC15) else palette.textSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            Text(
                text = save.farmName,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${save.farmerName} • ${displayGameDate(save)}",
                fontSize = 10.sp,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatSaveGold(save.money),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.goldAccent,
                )
                Text(
                    text = formatMyModsSize(save.sizeBytes),
                    fontSize = 9.5.sp,
                    color = palette.textSecondary,
                )
            }
            Text(
                text = formatPlaytimeHms(save.millisecondsPlayed) + " · " +
                    formatLastPlayedDate(save.lastModifiedMs, isEnglish),
                fontSize = 9.5.sp,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun SavesEmptyStateCard(
    palette: SavesPalette,
    mascotController: SaveMascotAnimationController,
    onCreateNewFarm: () -> Unit,
    onImportSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("save_empty"),
        shape = RoundedCornerShape(22.dp),
        color = palette.creamSurface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (palette.isDark) 0.14f else 0.90f)),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            AnimatedSleepingChickIllustration(
                palette = palette,
                mascotController = mascotController,
            )
            Text(
                text = tr("ยังไม่มีเซฟเกม", "No Saved Farms Yet"),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = tr(
                    "สร้างฟาร์มใหม่หรือนำเข้าเซฟเพื่อเริ่มเล่น",
                    "Create a new farm or import a save to begin",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onCreateNewFarm,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("empty_new_farm_btn"),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.lavenderPrimary,
                        contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = tr("สร้างฟาร์มใหม่", "New Farm"),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val emptySecondaryTint = if (palette.isDark) Color.White else palette.lavenderPrimary
                OutlinedButton(
                    onClick = onImportSave,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("empty_import_save_btn"),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, palette.lavenderPrimary.copy(alpha = 0.45f)),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Icon(
                        Icons.Rounded.Download,
                        contentDescription = null,
                        tint = palette.skyIcon,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = tr("นำเข้าเซฟ", "Import Save"),
                        fontSize = 11.sp,
                        color = emptySecondaryTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun seasonIcon(season: SaveFarmSeason): ImageVector = when (season) {
    SaveFarmSeason.SPRING -> Icons.Rounded.Eco
    SaveFarmSeason.SUMMER -> Icons.Rounded.WbSunny
    SaveFarmSeason.FALL -> Icons.Rounded.Park
    SaveFarmSeason.WINTER -> Icons.Rounded.AcUnit
    SaveFarmSeason.UNKNOWN -> Icons.Rounded.CalendarToday
}

private fun seasonTint(season: SaveFarmSeason, palette: SavesPalette): Color = when (season) {
    SaveFarmSeason.SPRING -> Color(0xFFF472B6)
    SaveFarmSeason.SUMMER -> palette.goldAccent
    SaveFarmSeason.FALL -> Color(0xFFEA580C)
    SaveFarmSeason.WINTER, SaveFarmSeason.UNKNOWN -> Color(0xFF38BDF8)
}
