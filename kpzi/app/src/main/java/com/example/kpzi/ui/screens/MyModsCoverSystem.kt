package com.example.kpzi.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.request.ImageRequest
import com.example.kpzi.domain.model.InstalledMod
import com.example.kpzi.engine.installer.ModImage
import com.example.kpzi.ui.components.ModCoverThumb
import com.example.kpzi.ui.i18n.tr
import java.util.Locale

internal fun computeCoverAssignmentMap(mods: List<InstalledMod>): Map<String, Int> {
    val totalCovers = PixelArtModCovers.totalCount
    if (mods.isEmpty() || totalCovers <= 0) return emptyMap()

    val canonical = mods.sortedWith(
        compareBy<InstalledMod> { it.uniqueId.lowercase(Locale.ROOT) }
            .thenBy { it.folderName.lowercase(Locale.ROOT) },
    )
    val usedIds = HashSet<Int>(canonical.size)
    val result = HashMap<String, Int>(canonical.size)

    for (mod in canonical) {
        val key = mod.uniqueId.lowercase(Locale.ROOT)
        if (result.containsKey(key)) continue

        val category = detectModCategory(mod)
        val catPool = PixelArtModCovers.idsForCategory(category)
        val seed = (key.hashCode() and Int.MAX_VALUE)

        var chosenId: Int? = null
        if (catPool.isNotEmpty()) {
            val startIdx = seed % catPool.size
            for (offset in catPool.indices) {
                val candidate = catPool[(startIdx + offset) % catPool.size]
                if (candidate !in usedIds) {
                    chosenId = candidate
                    break
                }
            }
        }

        if (chosenId == null) {
            val startGlobal = seed % totalCovers
            for (offset in 0 until totalCovers) {
                val candidate = (startGlobal + offset) % totalCovers
                if (candidate !in usedIds) {
                    chosenId = candidate
                    break
                }
            }
        }

        val finalId = chosenId ?: (if (catPool.isNotEmpty()) catPool[seed % catPool.size] else seed % totalCovers)
        usedIds.add(finalId)
        result[key] = finalId
    }
    return result
}

@Composable
internal fun MyModCoverThumbnail(
    mod: InstalledMod,
    assignedCoverId: Int,
    image: ModImage?,
    palette: MyModsPalette,
    size: Dp,
    onPickCover: () -> Unit,
    onPreview: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    badgeSize: Dp = 20.dp,
) {
    val previewDescription = tr("ดูรูปมอด ${mod.manifest.name}", "Preview image for ${mod.manifest.name}")
    Box(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = previewDescription
            }
            .clickable(
                role = Role.Button, onClick = onPreview,
            )
            .testTag("mod_image_${mod.uniqueId}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius))
                .background(palette.surfaceSubtle)
                .border(0.8.dp, palette.border, RoundedCornerShape(cornerRadius)),
        ) {
            ModCoverImage(mod, assignedCoverId, image, Modifier.fillMaxSize())
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(2.dp)
                .size(badgeSize)
                .clip(CircleShape)
                .background(palette.primary)
                .border(1.5.dp, palette.surface, CircleShape)
                .clickable(role = Role.Button, onClick = onPickCover)
                .testTag("mod_image_change_${mod.uniqueId}"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoCamera,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(badgeSize * 0.56f),
            )
        }
    }
}

@Composable
internal fun ModCoverImage(
    mod: InstalledMod,
    assignedCoverId: Int,
    image: ModImage?,
    modifier: Modifier = Modifier,
) {
    val fallback = remember(assignedCoverId) { PixelArtModCovers.getCoverBitmap(assignedCoverId) }
    if (image == null) {
        Image(fallback, mod.manifest.name, modifier,
            contentScale = ContentScale.Crop, filterQuality = FilterQuality.None)
    } else {
        val context = LocalContext.current
        val request = remember(context, image) {
            ImageRequest.Builder(context)
                .data(image.file)
                .memoryCacheKey("${image.file.absolutePath}:${image.modifiedAt}")
                .build()
        }
        ModCoverThumb(pictureUrl = null, contentDescription = mod.manifest.name,
            modifier = modifier, imageModel = request)
    }
}
