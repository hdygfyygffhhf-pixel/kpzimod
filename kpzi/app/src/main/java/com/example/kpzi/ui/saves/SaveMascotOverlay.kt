package com.example.kpzi.ui.saves

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.max
import kotlin.math.min

/**
 * Loads Imagen-generated pixel-art mascot sprites from drawable resources, removes the flat
 * exterior white background via corner flood-fill (preserving interior white/cream fur and shirts
 * protected by dark pixel outlines), tight-crops to sprite bounds, and caches the ImageBitmap.
 */
internal object MascotSpriteCache {
    private val cache = LruCache<Int, ImageBitmap>(16)

    fun getCutoutSprite(context: Context, @DrawableRes resId: Int): ImageBitmap? {
        cache.get(resId)?.let { return it }
        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
        val raw = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return null
        val w = raw.width
        val h = raw.height
        val pixels = IntArray(w * h)
        raw.getPixels(pixels, 0, w, 0, 0, w, h)
        if (raw.isRecycled.not()) raw.recycle()

        val visited = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0

        fun isExteriorWhite(pixel: Int): Boolean {
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            val hi = max(r, max(g, b))
            val lo = min(r, min(g, b))
            return lo >= 208 && (hi - lo) <= 38
        }

        fun enqueueIfWhite(x: Int, y: Int) {
            if (x < 0 || x >= w || y < 0 || y >= h) return
            val idx = y * w + x
            if (!visited[idx] && isExteriorWhite(pixels[idx])) {
                visited[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until w) {
            enqueueIfWhite(x, 0)
            enqueueIfWhite(x, h - 1)
        }
        for (y in 0 until h) {
            enqueueIfWhite(0, y)
            enqueueIfWhite(w - 1, y)
        }

        while (head < tail) {
            val idx = queue[head++]
            pixels[idx] = 0x00000000
            val x = idx % w
            val y = idx / w
            enqueueIfWhite(x - 1, y)
            enqueueIfWhite(x + 1, y)
            enqueueIfWhite(x, y - 1)
            enqueueIfWhite(x, y + 1)
        }

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                if ((pixels[row + x] ushr 24) != 0) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (maxX < minX || maxY < minY) return null
        val cropW = maxX - minX + 1
        val cropH = maxY - minY + 1
        val cropped = IntArray(cropW * cropH)
        for (cy in 0 until cropH) {
            System.arraycopy(pixels, (minY + cy) * w + minX, cropped, cy * cropW, cropW)
        }

        val outBmp = Bitmap.createBitmap(cropped, cropW, cropH, Bitmap.Config.ARGB_8888)
        val imageBmp = outBmp.asImageBitmap()
        cache.put(resId, imageBmp)
        return imageBmp
    }
}
