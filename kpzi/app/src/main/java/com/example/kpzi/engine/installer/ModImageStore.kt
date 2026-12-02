package com.example.kpzi.engine.installer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import com.example.kpzi.domain.model.InstalledMod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/** The picture shown for one mod in "มอดของฉัน". */
data class ModImage(val file: File, val custom: Boolean)

/**
 * Per-mod pictures. A custom picture is chosen by the user, copied into app-private storage
 * (filesDir/mod-images/<sha1 of the lowercase UniqueID>.webp), centre-cropped to a square and shrunk to 384 px.
 * It is keyed by UniqueID, so it survives restarts and mod updates, and never touches the mod's own folder.
 * Without a custom picture the mod's own icon (icon.png, preview.png … next to its manifest) is shown, if it ships one.
 */
class ModImageStore(
    context: Context,
    private val openStream: ((Uri) -> java.io.InputStream?)? = null,
) {
    private val dir = File(context.applicationContext.filesDir, "mod-images")
    private val resolver = context.applicationContext.contentResolver
    private fun open(uri: Uri): java.io.InputStream? = openStream?.invoke(uri) ?: resolver.openInputStream(uri)

    private fun key(uniqueId: String): String =
        MessageDigest.getInstance("SHA-1").digest(uniqueId.trim().lowercase().toByteArray()).joinToString("") { "%02x".format(it) }

    fun customFile(uniqueId: String): File = File(dir, key(uniqueId) + ".webp")

    /** Custom picture first, then the icon the mod ships, else null (the default artwork). Does file IO: call off the main thread. */
    fun resolve(mod: InstalledMod): ModImage? {
        val custom = customFile(mod.uniqueId)
        if (custom.isFile && custom.length() > 0) return ModImage(custom, custom = true)
        return shippedIcon(File(mod.folderPath))?.let { ModImage(it, custom = false) }
    }

    suspend fun resolveAll(mods: List<InstalledMod>): Map<String, ModImage> = withContext(Dispatchers.IO) {
        buildMap { mods.forEach { m -> resolve(m)?.let { put(m.uniqueId, it) } } }
    }

    /** Returns false when the file is not a readable image. */
    suspend fun setFromUri(uniqueId: String, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeSquare(uri) ?: return@runCatching false
            dir.mkdirs()
            val tmp = File(dir, key(uniqueId) + ".tmp")
            tmp.outputStream().use { out ->
                @Suppress("DEPRECATION")
                val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
                bitmap.compress(format, 90, out)
            }
            bitmap.recycle()
            val target = customFile(uniqueId)
            if (!tmp.renameTo(target)) { target.delete(); tmp.renameTo(target) }
            true
        }.onFailure { android.util.Log.e("ModImageStore", "setFromUri failed", it) }.getOrDefault(false)
    }

    suspend fun reset(uniqueId: String) = withContext(Dispatchers.IO) { customFile(uniqueId).delete(); Unit }

    /** Called when a mod is removed. */
    suspend fun remove(uniqueId: String) = reset(uniqueId)

    private fun decodeSquare(uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // decodeStream returns null when only reading bounds, so check the stream itself, not the result
        (open(uri) ?: return null).use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val shortSide = minOf(bounds.outWidth, bounds.outHeight)
        while (shortSide / (sample * 2) >= TARGET) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val src = open(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val side = minOf(src.width, src.height)
        val cropped = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        if (cropped !== src) src.recycle()
        if (side <= TARGET) return cropped
        val scaled = Bitmap.createScaledBitmap(cropped, TARGET, TARGET, true)
        if (scaled !== cropped) cropped.recycle()
        return scaled
    }

    companion object {
        const val TARGET = 384
        private const val MAX_SHIPPED_BYTES = 8L * 1024 * 1024
        private val NAMES = listOf("icon", "preview", "thumbnail", "logo", "cover")
        private val EXTS = listOf("png", "jpg", "jpeg", "webp")

        /** An image the mod ships next to its manifest (or in assets/), never anything outside the mod folder. */
        internal fun shippedIcon(modDir: File): File? {
            if (!modDir.isDirectory) return null
            for (base in listOf(modDir, File(modDir, "assets"))) {
                val names = base.list() ?: continue
                for (n in NAMES) for (e in EXTS) {
                    val hit = names.firstOrNull { it.equals("$n.$e", ignoreCase = true) } ?: continue
                    val f = File(base, hit)
                    if (f.isFile && f.length() in 1..MAX_SHIPPED_BYTES) return f
                }
            }
            return null
        }
    }
}
