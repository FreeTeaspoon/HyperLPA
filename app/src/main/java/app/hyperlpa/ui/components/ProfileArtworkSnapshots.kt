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
    private val hexChars = "0123456789abcdef".toCharArray()
    private val diskWriteLock = Any()
    private var trackedFileCount = -1
    private var writesSincePrune = 0
    private data class SnapshotKeyInput(
        val readerId: String,
        val iccid: String,
        val customIconUri: String?,
        val iconBase64: String?,
        val isCustom: Boolean,
    )
    private val keyCache = LruCache<SnapshotKeyInput, String>(512)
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
                val existed = destination.isFile
                if (temporary.renameTo(destination)) {
                    if (trackedFileCount >= 0 && !existed) trackedFileCount += 1
                    writesSincePrune += 1
                    if (trackedFileCount < 0 || trackedFileCount > MaxSnapshotFiles || writesSincePrune >= 32) {
                        prune(directory)
                    }
                }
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
        var retained = 0
        files.forEachIndexed { index, file ->
            bytes += file.length()
            if (index >= MaxSnapshotFiles || bytes > MaxSnapshotDiskBytes) {
                file.delete()
            } else {
                retained += 1
            }
        }
        trackedFileCount = retained
        writesSincePrune = 0
    }

    private fun directory(context: Context) = File(context.cacheDir, "profile-artwork-snapshots")

    private fun key(readerId: String, profile: ProfileInfo, isCustom: Boolean = false): String {
        val cacheInput = SnapshotKeyInput(
            readerId = readerId,
            iccid = profile.iccid,
            customIconUri = profile.customIconUri,
            iconBase64 = if (isCustom) null else profile.iconBase64,
            isCustom = isCustom,
        )
        keyCache.get(cacheInput)?.let { return it }
        val digest = MessageDigest.getInstance("SHA-256")
        // Keep legacy filenames readable. A separate key records verified custom artwork so
        // unrelated cloud updates can reuse it without decoding the original image again.
        fun updateField(value: String) {
            val bytes = value.toByteArray(Charsets.UTF_8)
            digest.update((bytes.size ushr 24).toByte())
            digest.update((bytes.size ushr 16).toByte())
            digest.update((bytes.size ushr 8).toByte())
            digest.update(bytes.size.toByte())
            digest.update(bytes)
        }
        updateField(readerId)
        updateField(profile.iccid)
        updateField(profile.customIconUri.orEmpty())
        updateField(if (isCustom) "" else profile.iconBase64.orEmpty())
        if (isCustom) updateField("custom-artwork-v1")
        val hash = digest.digest()
        val chars = CharArray(hash.size * 2 + 4)
        for (i in hash.indices) {
            val b = hash[i].toInt() and 0xFF
            chars[i * 2] = hexChars[b ushr 4]
            chars[i * 2 + 1] = hexChars[b and 0x0F]
        }
        chars[hash.size * 2] = '.'
        chars[hash.size * 2 + 1] = 'p'
        chars[hash.size * 2 + 2] = 'n'
        chars[hash.size * 2 + 3] = 'g'
        return String(chars).also { keyCache.put(cacheInput, it) }
    }
}

internal fun newestArtworkSnapshots(files: List<File>): List<File> = files
    .map { file -> file to file.lastModified() }
    .sortedByDescending { (_, lastModified) -> lastModified }
    .map { (file, _) -> file }

internal data class ProfileArtworkSnapshot(val bitmap: Bitmap, val isCustom: Boolean)
