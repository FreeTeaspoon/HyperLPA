package app.hyperlpa.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import app.hyperlpa.domain.model.ProfileInfo
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** Small, disposable render snapshots. The eUICC and icon sources remain authoritative. */
internal object ProfileArtworkSnapshots {
    private const val MaxSnapshotMemoryBytes = 24 * 1024 * 1024
    private const val MaxSnapshotDiskBytes = 48L * 1024 * 1024
    private const val MaxSnapshotFiles = 512
    private const val MaxWarmupFiles = 256
    private const val WarmupReadyFiles = 32
    private const val MaxThumbnailDimension = 128
    private val filename = Regex("[a-f0-9]{64}\\.png")
    private val diskWriteLock = Any()
    private val warmed = object : LruCache<String, Bitmap>(MaxSnapshotMemoryBytes) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount.coerceAtLeast(1)
    }
    private val mutableReady = MutableStateFlow(false)
    val ready = mutableReady.asStateFlow()

    suspend fun prewarm(context: Context) = withContext(Dispatchers.IO) {
        val files = recentFiles(directory(context)).take(MaxWarmupFiles)
        // Make the most recently saved thumbnails available first. The page can then leave its
        // initial loading state without waiting for every reader's artwork to be decoded.
        try {
            if (files.isEmpty()) mutableReady.value = true
            files.forEachIndexed { index, file ->
                decode(file)?.let { bitmap -> warmed.put(file.name, bitmap) }
                if (index + 1 >= WarmupReadyFiles) mutableReady.value = true
            }
        } finally {
            mutableReady.value = true
        }
    }

    internal fun clearMemoryForTesting() = warmed.evictAll()

    fun get(readerId: String?, profile: ProfileInfo): ProfileArtworkSnapshot? {
        if (readerId == null) return null
        if (profile.customIconUri != null) {
            warmed.get(key(readerId, profile, isCustom = true))?.let { return ProfileArtworkSnapshot(it, isCustom = true) }
        }
        return warmed.get(key(readerId, profile))?.let { ProfileArtworkSnapshot(it, isCustom = false) }
    }

    fun load(context: Context, readerId: String?, profile: ProfileInfo): ProfileArtworkSnapshot? {
        if (readerId == null) return null
        val kinds = if (profile.customIconUri != null) listOf(true, false) else listOf(false)
        for (isCustom in kinds) {
            val name = key(readerId, profile, isCustom)
            val bitmap = warmed.get(name) ?: decode(File(directory(context), name))
                ?.also { warmed.put(name, it) }
            if (bitmap != null) return ProfileArtworkSnapshot(bitmap, isCustom)
        }
        return null
    }

    fun put(context: Context, readerId: String?, profile: ProfileInfo, bitmap: Bitmap, isCustom: Boolean = false) {
        if (readerId == null) return
        val name = key(readerId, profile, isCustom)
        warmed.put(name, bitmap)
        val directory = directory(context)
        if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) return
        val destination = File(directory, name)
        val temporary = runCatching { File.createTempFile("artwork-", ".tmp", directory) }.getOrNull()
            ?: return
        try {
            temporary.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 90, it) }
            if (temporary.length() == 0L) return
            synchronized(diskWriteLock) {
                if (temporary.renameTo(destination)) prune(directory)
            }
        } finally {
            temporary.delete()
        }
    }

    private fun decode(file: File): Bitmap? {
        if (!file.isFile || file.length() !in 1..1_000_000) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth !in 1..MaxThumbnailDimension ||
            bounds.outHeight !in 1..MaxThumbnailDimension
        ) return null
        return BitmapFactory.decodeFile(file.path)
    }

    private fun recentFiles(directory: File): List<File> =
        newestArtworkSnapshots(directory.listFiles().orEmpty()
            .filter { it.isFile && filename.matches(it.name) }
        )

    private fun prune(directory: File) {
        val files = recentFiles(directory)
        var bytes = 0L
        files.forEachIndexed { index, file ->
            bytes += file.length()
            if (index >= MaxSnapshotFiles || bytes > MaxSnapshotDiskBytes) file.delete()
        }
    }

    private fun directory(context: Context) = File(context.cacheDir, "profile-artwork-snapshots")

    private fun key(readerId: String, profile: ProfileInfo, isCustom: Boolean = false): String {
        val digest = MessageDigest.getInstance("SHA-256")
        // Keep legacy filenames readable. A separate key records verified custom artwork so
        // unrelated cloud updates can reuse it without decoding the original image again.
        val parts = listOf(
            readerId, profile.iccid, profile.customIconUri.orEmpty(),
            if (isCustom) "" else profile.iconBase64.orEmpty(),
        )
        (if (isCustom) parts + "custom-artwork-v1" else parts)
            .forEach { value ->
                val bytes = value.toByteArray(Charsets.UTF_8)
                digest.update(byteArrayOf(
                    (bytes.size ushr 24).toByte(), (bytes.size ushr 16).toByte(),
                    (bytes.size ushr 8).toByte(), bytes.size.toByte(),
                ))
                digest.update(bytes)
            }
        return digest.digest().joinToString("") { "%02x".format(it) } + ".png"
    }
}

internal fun newestArtworkSnapshots(files: List<File>): List<File> = files
    .map { file -> file to file.lastModified() }
    .sortedByDescending { (_, lastModified) -> lastModified }
    .map { (file, _) -> file }

internal data class ProfileArtworkSnapshot(val bitmap: Bitmap, val isCustom: Boolean)
