package com.example.kpzi.engine.installer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import com.example.kpzi.domain.model.InstalledMod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest

/** The picture shown for one mod in "มอดของฉัน". */
data class ModImage(val file: File, val custom: Boolean, val modifiedAt: Long = file.lastModified())

/**
 * Per-mod pictures. A custom picture is chosen by the user, copied into app-private storage
 * (filesDir/mod-images/<sha1 of the lowercase UniqueID>.webp), centre-cropped to a square and shrunk to 384 px.
 * It is keyed by UniqueID, so it survives restarts and mod updates, and never touches the mod's own folder.
 * Without a custom picture the mod's own icon (icon.png, preview.png … next to its manifest) is shown, if it ships one.
 */
class ModImageStore(
    context: Context,
    private val openStream: ((Uri) -> InputStream?)? = null,
) {
    private val dir = File(context.applicationContext.filesDir, "mod-images")
    private val resolver = context.applicationContext.contentResolver
    private val writes = Mutex()
    private fun open(uri: Uri): InputStream? = if (openStream == null) resolver.openInputStream(uri) else openStream.invoke(uri)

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

    /** Replaces the previous cover only after the new image has been written successfully. */
    suspend fun setFromUri(uniqueId: String, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        writes.withLock {
            runCatching {
                if (!dir.isDirectory && !dir.mkdirs()) return@runCatching false
                val bitmap = readSelectedImage(uri) ?: return@runCatching false
                val target = customFile(uniqueId)
                val previousModifiedAt = target.lastModified()
                try {
                    val pending = File.createTempFile("cover-", ".tmp", dir)
                    try {
                        val encoded = FileOutputStream(pending).use { out ->
                            @Suppress("DEPRECATION")
                            val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
                            bitmap.compress(format, 90, out).also { if (it) out.fd.sync() }
                        }
                        if (!encoded || pending.length() == 0L) return@runCatching false
                        if (pending.lastModified() <= previousModifiedAt &&
                            !pending.setLastModified(previousModifiedAt + 1)
                        ) return@runCatching false
                        pending.renameTo(target)
                    } finally {
                        pending.delete()
                    }
                } finally {
                    bitmap.recycle()
                }
            }.onFailure { android.util.Log.e("ModImageStore", "setFromUri failed", it) }.getOrDefault(false)
        }
    }

    suspend fun reset(uniqueId: String): Boolean = withContext(Dispatchers.IO) {
        writes.withLock {
            val target = customFile(uniqueId)
            !target.exists() || target.delete()
        }
    }

    /** Copies the currently displayed image into a user-selected SAF destination. */
    suspend fun exportToUri(mod: InstalledMod, destination: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val source = resolve(mod)?.file ?: return@runCatching false
            if (!source.isFile || source.length() !in 1..MAX_SHIPPED_BYTES) return@runCatching false
            val output = resolver.openOutputStream(destination, "w") ?: return@runCatching false
            source.inputStream().use { input -> output.use { input.copyTo(it) } }
            true
        }.onFailure { android.util.Log.e("ModImageStore", "exportToUri failed", it) }.getOrDefault(false)
    }

    /** Called when a mod is removed. */
    suspend fun remove(uniqueId: String) {
        reset(uniqueId)
    }

    private fun readSelectedImage(uri: Uri): Bitmap? {
        // Photo providers can return a stream that cannot be reopened. Keep a bounded local
        // copy so that both the bounds check and the sampled decode use the same bytes.
        val source = File.createTempFile("source-", ".tmp", dir)
        return try {
            val copied = (open(uri) ?: return null).use { input ->
                source.outputStream().use { out ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var copiedBytes = 0L
                    var size = input.read(buffer)
                    while (size != -1 && copiedBytes + size <= MAX_INPUT_BYTES) {
                        out.write(buffer, 0, size)
                        copiedBytes += size
                        size = input.read(buffer)
                    }
                    size == -1
                }
            }
            if (copied) decodeSquare(source) else null
        } finally {
            source.delete()
        }
    }

    private fun decodeSquare(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val shortSide = minOf(bounds.outWidth, bounds.outHeight)
        val longSide = maxOf(bounds.outWidth, bounds.outHeight)
        while (shortSide / (sample * 2) >= TARGET || longSide / sample > MAX_DECODE_SIDE) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val src = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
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
        private const val MAX_INPUT_BYTES = 64L * 1024 * 1024
        private const val MAX_DECODE_SIDE = 4096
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
