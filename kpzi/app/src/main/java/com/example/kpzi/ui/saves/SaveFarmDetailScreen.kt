package com.example.kpzi.ui.saves

import com.example.kpzi.ui.screens.formatMyModsSize

import com.example.kpzi.ui.screens.kpziPressClickable

import com.example.kpzi.saves.FarmMode as SavePlayMode

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kpzi.ui.i18n.isEnglishLanguage
import com.example.kpzi.ui.i18n.tr

@Composable
internal fun SaveFarmDetailScreen(
    save: SaveCardModel,
    palette: SavesPalette,
    mascotController: SaveMascotAnimationController,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onBackupZip: () -> Unit,
    onExportZip: () -> Unit,
    onShareZip: () -> Unit,
    onDeleteSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val isEnglish = isEnglishLanguage()
    val farmerSprite = rememberCutoutSprite(SavePixelArtCache.farmerSpriteRes(save))
    val favScale by animateFloatAsState(
        targetValue = if (save.isFavorite) 1.15f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "detail_fav_pop",
    )

    val seasonIcon = when (save.season) {
        SaveFarmSeason.SPRING -> Icons.Rounded.Eco
        SaveFarmSeason.SUMMER -> Icons.Rounded.WbSunny
        SaveFarmSeason.FALL -> Icons.Rounded.Park
        SaveFarmSeason.WINTER -> Icons.Rounded.AcUnit
        SaveFarmSeason.UNKNOWN -> Icons.Rounded.CalendarToday
    }
    val seasonColor = when (save.season) {
        SaveFarmSeason.SPRING -> Color(0xFFF472B6)
        SaveFarmSeason.SUMMER -> palette.goldAccent
        SaveFarmSeason.FALL -> Color(0xFFEA580C)
        SaveFarmSeason.WINTER, SaveFarmSeason.UNKNOWN -> Color(0xFF38BDF8)
    }

    val screenBgBrush = remember(palette.isDark) {
        if (palette.isDark) {
            Brush.verticalGradient(listOf(Color(0xFF141024), Color(0xFF1C1630), Color(0xFF24182E)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFFEDE4FE), Color(0xFFF6EEFE), Color(0xFFFDECF7)))
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(screenBgBrush)
            .testTag("save_farm_detail_screen"),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Full-Bleed Seasonal Farm Hero Header + Farmer Mascot
            item(key = "detail_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(236.dp),
                ) {
                    Image(
                        painter = painterResource(id = SavePixelArtCache.farmSceneDrawableRes(save.season)),
                        contentDescription = save.farmName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val s = 1.04f + mascotController.mascotBreathWave * 0.008f
                                scaleX = s
                                scaleY = s
                            },
                    )
                    // Top & Bottom Gradient Scrims for crystal-clear white controls and title
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color(0xAA160C2E),
                                    0.32f to Color(0x28160C2E),
                                    0.64f to Color(0x99160C2E),
                                    1f to Color(0xEE160C2E),
                                ),
                            ),
                    )

                    // Top Navigation Row: Back & Favorite Star
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0x991A1230),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("save_detail_back"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = tr("ย้อนกลับ", "Back"),
                                    tint = Color.White,
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0x881A1230),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = seasonIcon,
                                    contentDescription = null,
                                    tint = seasonColor,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "${save.season.label(isEnglish)} • ${tr("ปี", "Yr")} ${save.year}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color(0x991A1230),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        ) {
                            IconButton(
                                onClick = onToggleFavorite,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("save_detail_fav"),
                            ) {
                                Icon(
                                    imageVector = if (save.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = tr("ปักหมุดเซฟ", "Favorite save"),
                                    tint = if (save.isFavorite) Color(0xFFFACC15) else Color.White,
                                    modifier = Modifier.scale(favScale),
                                )
                            }
                        }
                    }

                    // Bottom Identity Row: Animated Farmer Sprite + Farm Title & Badges
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 74.dp, height = 94.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { mascotController.triggerCuteReaction() },
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 48.dp, height = 10.dp)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent),
                                        ),
                                        RoundedCornerShape(50),
                                    ),
                            )
                            if (farmerSprite != null) Image(
                                bitmap = farmerSprite,
                                contentDescription = tr("ภาพประกอบตัวละคร", "Farmer illustration"),
                                filterQuality = FilterQuality.Medium,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = 3.dp)
                                    .graphicsLayer {
                                        transformOrigin = TransformOrigin(0.5f, 1f)
                                        scaleY = mascotController.mascotBreathScaleY
                                        scaleX = mascotController.mascotBreathScaleX
                                        translationY = mascotController.mascotBreathOffsetY * density
                                    },
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (save.playMode == SavePlayMode.COOP) {
                                        Color(0xFF9333EA)
                                    } else {
                                        Color(0xCC0284C7)
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (save.playMode == SavePlayMode.COOP) {
                                                Icons.Rounded.Group
                                            } else {
                                                Icons.Rounded.Person
                                            },
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(11.dp),
                                        )
                                        Text(
                                            text = if (save.playMode == SavePlayMode.COOP) {
                                                tr("เล่นด้วยกัน", "Co-op")
                                            } else {
                                                tr("เล่นคนเดียว", "Solo Farm")
                                            },
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.White.copy(alpha = 0.20f),
                                ) {
                                    Text(
                                        text = save.folderName,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }

                            Text(
                                text = save.farmName,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                style = TextStyle(
                                    shadow = Shadow(
                                        color = Color(0xCC0E0720),
                                        offset = Offset(0f, 2f),
                                        blurRadius = 6f,
                                    ),
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            Text(
                                text = "${tr("ชาวไร่:", "Farmer:")} ${save.farmerName} • ${displayFarmType(save)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.94f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // 2. 2x2 Highlight Stat Grid
            item(key = "detail_stats_grid") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FarmHighlightStatCard(
                            icon = Icons.Rounded.MonetizationOn,
                            iconTint = palette.amberIcon,
                            iconBg = palette.amberSoftBg,
                            label = tr("เงินในฟาร์ม", "Farm Gold"),
                            value = formatSaveGold(save.money),
                            palette = palette,
                            modifier = Modifier.weight(1f),
                        )
                        FarmHighlightStatCard(
                            icon = Icons.Rounded.Schedule,
                            iconTint = palette.roseIcon,
                            iconBg = palette.roseSoftBg,
                            label = tr("เวลาเล่นสะสม", "Total Playtime"),
                            value = formatPlaytimeHms(save.millisecondsPlayed),
                            palette = palette,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FarmHighlightStatCard(
                            icon = Icons.Rounded.CalendarToday,
                            iconTint = palette.emeraldIcon,
                            iconBg = palette.emeraldSoftBg,
                            label = tr("วันที่ในเกม", "In-Game Date"),
                            value = "${tr("วันที่", "Day")} ${save.dayOfMonth} • ${save.season.label(isEnglish)}",
                            palette = palette,
                            modifier = Modifier.weight(1f),
                        )
                        FarmHighlightStatCard(
                            icon = Icons.Rounded.Storage,
                            iconTint = palette.skyIcon,
                            iconBg = palette.skySoftBg,
                            label = tr("ขนาดไฟล์เซฟ", "Save File Size"),
                            value = formatMyModsSize(save.sizeBytes),
                            palette = palette,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 3. Farmer & Farm Profile Section
            item(key = "detail_farm_profile") {
                FarmDetailSectionCard(
                    title = tr("ข้อมูลฟาร์มและชาวไร่", "Farm & Farmer Profile"),
                    headerIcon = Icons.Rounded.Info,
                    headerTint = palette.skyIcon,
                    palette = palette,
                    modifier = Modifier.padding(horizontal = 14.dp),
                ) {
                    FarmDetailIconRow(
                        icon = Icons.Rounded.Person,
                        iconTint = palette.skyIcon,
                        iconBg = palette.skySoftBg,
                        label = tr("ชื่อผู้เล่นหลัก", "Main Farmer"),
                        value = save.farmerName,
                        palette = palette,
                    )
                    FarmDetailDivider(palette)
                    FarmDetailIconRow(
                        icon = Icons.Rounded.Map,
                        iconTint = palette.emeraldIcon,
                        iconBg = palette.emeraldSoftBg,
                        label = tr("รูปแบบแผนที่ฟาร์ม", "Farm Map Layout"),
                        value = displayFarmType(save),
                        palette = palette,
                    )
                    FarmDetailDivider(palette)
                    FarmDetailIconRow(
                        icon = Icons.Rounded.Group,
                        iconTint = palette.roseIcon,
                        iconBg = palette.roseSoftBg,
                        label = tr("โหมดการเล่น", "Play Mode"),
                        value = displayPlayMode(save),
                        palette = palette,
                    )
                }
            }

            // 4. Save File & Technical Storage Section
            item(key = "detail_file_info") {
                FarmDetailSectionCard(
                    title = tr("ข้อมูลไฟล์และการจัดเก็บ", "File & Storage Details"),
                    headerIcon = Icons.Rounded.SdStorage,
                    headerTint = palette.emeraldIcon,
                    palette = palette,
                    modifier = Modifier.padding(horizontal = 14.dp),
                ) {
                    FarmDetailIconRow(
                        icon = Icons.Rounded.Folder,
                        iconTint = palette.amberIcon,
                        iconBg = palette.amberSoftBg,
                        label = tr("ชื่อโฟลเดอร์เซฟ", "Save Folder"),
                        value = save.folderName,
                        palette = palette,
                    )
                    FarmDetailDivider(palette)
                    FarmDetailIconRow(
                        icon = Icons.Rounded.History,
                        iconTint = palette.skyIcon,
                        iconBg = palette.skySoftBg,
                        label = tr("เล่นครั้งล่าสุด", "Last Played"),
                        value = formatLastPlayedDate(save.lastModifiedMs, isEnglish),
                        palette = palette,
                    )
                    FarmDetailDivider(palette)
                    FarmDetailIconRow(
                        icon = Icons.Rounded.SdStorage,
                        iconTint = palette.emeraldIcon,
                        iconBg = palette.emeraldSoftBg,
                        label = tr("ตำแหน่งจัดเก็บ", "Storage Location"),
                        value = tr("พื้นที่แอป Kpzi", "Kpzi Workspace"),
                        palette = palette,
                    )
                    FarmDetailDivider(palette)
                    FarmDetailIconRow(
                        icon = Icons.Rounded.Verified,
                        iconTint = palette.emeraldIcon,
                        iconBg = palette.emeraldSoftBg,
                        label = tr("ความสมบูรณ์ของไฟล์", "File Integrity"),
                        value = tr("พบไฟล์เซฟหลักและ SaveGameInfo", "Main save and SaveGameInfo found"),
                        palette = palette,
                    )
                    save.gameVersion?.let { ver ->
                        FarmDetailDivider(palette)
                        FarmDetailIconRow(
                            icon = Icons.Rounded.Tag,
                            iconTint = palette.roseIcon,
                            iconBg = palette.roseSoftBg,
                            label = tr("เวอร์ชันเกมในเซฟ", "Game Version"),
                            value = "v$ver",
                            palette = palette,
                        )
                    }
                }
            }

            // 5. Full Action Panel inside Detail Screen
            item(key = "detail_actions") {
                FarmDetailSectionCard(
                    title = tr("จัดการไฟล์เซฟนี้", "Manage This Save"),
                    headerIcon = Icons.Rounded.Archive,
                    headerTint = palette.amberIcon,
                    palette = palette,
                    modifier = Modifier.padding(horizontal = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FarmActionTileButton(
                            icon = Icons.Rounded.Archive,
                            label = tr("สำรอง ZIP", "Backup ZIP"),
                            iconTint = palette.emeraldIcon,
                            bg = palette.emeraldSoftBg,
                            palette = palette,
                            testTag = "save_detail_backup",
                            onClick = onBackupZip,
                            modifier = Modifier.weight(1f),
                        )
                        FarmActionTileButton(
                            icon = Icons.Rounded.UploadFile,
                            label = tr("ส่งออก", "Export"),
                            iconTint = palette.amberIcon,
                            bg = palette.amberSoftBg,
                            palette = palette,
                            testTag = "save_detail_export",
                            onClick = onExportZip,
                            modifier = Modifier.weight(1f),
                        )
                        FarmActionTileButton(
                            icon = Icons.Rounded.Share,
                            label = tr("แชร์", "Share"),
                            iconTint = palette.skyIcon,
                            bg = palette.skySoftBg,
                            palette = palette,
                            testTag = "save_detail_share",
                            onClick = onShareZip,
                            modifier = Modifier.weight(1f),
                        )
                        FarmActionTileButton(
                            icon = Icons.Rounded.DeleteOutline,
                            label = tr("ลบเซฟ", "Delete"),
                            iconTint = if (palette.isDark) Color(0xFFFF9B9B) else palette.dangerRed,
                            bg = palette.dangerSoftBg,
                            palette = palette,
                            testTag = "save_detail_delete",
                            onClick = onDeleteSave,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FarmHighlightStatCard(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    label: String,
    value: String,
    palette: SavesPalette,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = palette.creamSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (palette.isDark) 0.14f else 0.90f)),
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 10.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = value,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FarmDetailSectionCard(
    title: String,
    headerIcon: ImageVector,
    headerTint: Color,
    palette: SavesPalette,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = palette.creamSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (palette.isDark) 0.14f else 0.90f)),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = headerIcon,
                    contentDescription = null,
                    tint = headerTint,
                    modifier = Modifier.size(17.dp),
                )
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                )
            }
            content()
        }
    }
}

@Composable
private fun FarmDetailIconRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    label: String,
    value: String,
    palette: SavesPalette,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(15.dp),
            )
        }
        Text(
            text = label,
            fontSize = 12.sp,
            color = palette.textSecondary,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FarmDetailDivider(palette: SavesPalette) {
    HorizontalDivider(
        color = palette.border.copy(alpha = 0.7f),
        thickness = 0.7.dp,
    )
}

@Composable
private fun FarmActionTileButton(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    bg: Color,
    palette: SavesPalette,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .kpziPressClickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = palette.creamElevated,
        border = BorderStroke(1.dp, palette.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (label == tr("ลบเซฟ", "Delete")) iconTint else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
