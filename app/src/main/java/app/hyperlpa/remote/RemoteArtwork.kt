package app.hyperlpa.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File

internal object RemoteArtwork {
    private data class CacheKey(val uri: String, val size: Int, val lastModified: Long, val fileLength: Long)
    private data class CachedArtwork(val bytes: ByteArray, val encoded: String, val key: String)
    private val normalizedCache = object : LinkedHashMap<CacheKey, CachedArtwork>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CacheKey, CachedArtwork>) = size > 64
    }

    fun read(context: Context, uri: String, size: Int = 384): ByteArray = readEntry(context, uri, size).bytes

    fun readEncoded(context: Context, uri: String, size: Int = 256): Pair<String, String> {
        val entry = readEntry(context, uri, size)
        return entry.key to entry.encoded
    }

    private fun readEntry(context: Context, uri: String, size: Int): CachedArtwork {
        val parsed = Uri.parse(uri)
        val cacheKey = if (parsed.scheme == "file") {
            parsed.path?.let { path ->
                val file = File(path)
                if (file.isFile) CacheKey(uri, size, file.lastModified(), file.length()) else null
            }
        } else {
            null
        }
        if (cacheKey != null) {
            synchronized(normalizedCache) {
                normalizedCache[cacheKey]?.let { return it }
            }
        }
        val bytes = context.contentResolver.openInputStream(parsed)?.use { input ->
            val output = ByteArrayOutputStream(cacheKey?.fileLength?.toInt()?.coerceIn(256, 8 * 1024 * 1024) ?: 8192)
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= 8 * 1024 * 1024) { "The image is too large" }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: error("The image could not be opened")
        val normalized = normalize(bytes, size)
        val encoded = DeviceCrypto.encode(normalized)
        val entry = CachedArtwork(normalized, encoded, DeviceCrypto.fingerprint(encoded))
        if (cacheKey != null) {
            synchronized(normalizedCache) {
                normalizedCache[cacheKey] = entry
            }
        }
        return entry
    }

    fun normalize(bytes: ByteArray, size: Int = 384): ByteArray {
        require(bytes.size <= 1024 * 1024 * 8)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth in 1..16384 && bounds.outHeight in 1..16384) { "Invalid image" }
        val options = BitmapFactory.Options().apply {
            inSampleSize = 1
            while (bounds.outWidth / inSampleSize > size * 2 || bounds.outHeight / inSampleSize > size * 2) inSampleSize *= 2
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: error("Invalid image")
        try {
            val scale = minOf(1f, size.toFloat() / maxOf(decoded.width, decoded.height))
            val bitmap = if (scale < 1f) Bitmap.createScaledBitmap(decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1), (decoded.height * scale).toInt().coerceAtLeast(1), true) else decoded
            try {
                val output = ByteArrayOutputStream()
                @Suppress("DEPRECATION")
                check(bitmap.compress(Bitmap.CompressFormat.WEBP, 90, output))
                return output.toByteArray().also { require(it.size <= 256_000) }
            } finally { if (bitmap !== decoded) bitmap.recycle() }
        } finally { decoded.recycle() }
    }
}
