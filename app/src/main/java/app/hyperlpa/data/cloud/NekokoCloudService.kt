package app.hyperlpa.data.cloud

import android.content.Context
import app.hyperlpa.BuildConfig
import app.hyperlpa.domain.model.ProfileInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.security.MessageDigest
import java.util.LinkedHashMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlin.coroutines.resume

class NekokoCloudService(context: Context) {
    private val cacheRoot = File(context.applicationContext.cacheDir, "nekoko-cloud")
    private val iconResolver = OperatorIconResolver(File(cacheRoot, "operator-icons"))
    private val sizePredictor = ProfileSizePredictor(File(cacheRoot, "reference-sizes.json"))

    suspend fun loadOperatorIcon(profile: ProfileInfo): ByteArray? =
        iconResolver.resolve(profile)

    suspend fun predictProfileSize(profile: ProfileInfo, eid: String?): Long? =
        sizePredictor.predict(profile = profile, eid = eid)

    suspend fun clearOperatorIconCache() {
        iconResolver.clear()
    }

    suspend fun clearAllCaches() {
        iconResolver.clear()
        sizePredictor.clear()
    }
}

internal data class MobileNetworkCode(
    val mcc: String,
    val mnc: String,
)

internal fun decodeMccMnc(encoded: String?): MobileNetworkCode? {
    val hex = encoded?.trim().orEmpty()
    if (hex.length < 6 || hex.length % 2 != 0) return null
    val bytes = runCatching {
        ByteArray(hex.length / 2) { index ->
            hex.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }.getOrNull() ?: return null
    if (bytes.size < 3) return null

    val first = bytes[0].toInt() and 0xff
    val second = bytes[1].toInt() and 0xff
    val third = bytes[2].toInt() and 0xff
    val mcc1 = first and 0x0f
    val mcc2 = first ushr 4
    val mcc3 = second and 0x0f
    val mnc3 = second ushr 4
    val mnc1 = third and 0x0f
    val mnc2 = third ushr 4
    if (listOf(mcc1, mcc2, mcc3, mnc1, mnc2).any { it !in 0..9 }) return null
    if (mnc3 !in 0..9 && mnc3 != 0x0f) return null

    return MobileNetworkCode(
        mcc = "$mcc1$mcc2$mcc3",
        mnc = if (mnc3 == 0x0f) "$mnc1$mnc2" else "$mnc1$mnc2$mnc3",
    )
}

internal class OperatorIconResolver(
    private val cacheDirectory: File,
) {
    private val catalogCache = object : LinkedHashMap<String, OperatorCatalog?>(16, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, OperatorCatalog?>,
        ): Boolean = size > MaxMemoryCatalogs
    }
    private val failedCatalogLoads = ConcurrentHashMap<String, Long>()
    private val missingIconAssets = object : LinkedHashMap<String, Boolean>(64, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, Boolean>,
        ): Boolean = size > MaxNegativeIconEntries
    }
    // Fixed lock stripes bound synchronization memory even when a reader keeps
    // presenting new, attacker-controlled profile metadata across refreshes.
    private val catalogLocks = Array(CacheLockStripes) { Mutex() }
    private val iconLocks = Array(CacheLockStripes) { Mutex() }
    private val memoryIcons = ByteArrayLruCache(
        maxBytes = MaxMemoryIconBytes,
        maxEntries = MaxMemoryIconEntries,
    )
    private val cacheMutationMutex = Mutex()
    private val cacheGeneration = AtomicLong()
    private var trackedDiskFiles = -1
    private var trackedDiskBytes = -1L

    suspend fun resolve(profile: ProfileInfo): ByteArray? = withContext(Dispatchers.IO) {
        val generation = cacheGeneration.get()
        val mcc = profile.mcc?.takeIf(::isNumericCode) ?: return@withContext null
        val mnc = profile.mnc?.takeIf(::isNumericCode) ?: return@withContext null
        val reference = loadCatalog(mcc, generation)?.resolve(
            mnc = mnc,
            gid1 = profile.gid1,
            gid2 = profile.gid2,
            profileName = profile.name,
            providerName = profile.providerName,
        ) ?: return@withContext null
        if (generation != cacheGeneration.get()) return@withContext null

        val assetKey = sha256("${reference.scope}/${reference.name}")
        memoryIcons[assetKey]?.takeIf { generation == cacheGeneration.get() }
            ?.let { return@withContext it }
        synchronized(missingIconAssets) {
            if (missingIconAssets.containsKey(assetKey)) return@withContext null
        }

        iconLocks.forKey(assetKey).withLock {
            if (generation != cacheGeneration.get()) return@withLock null
            memoryIcons[assetKey]?.let { return@withLock it }
            synchronized(missingIconAssets) {
                if (missingIconAssets.containsKey(assetKey)) return@withLock null
            }
            val iconFile = File(File(cacheDirectory, "images"), "$assetKey.png")
            readCached(iconFile)?.let { bytes ->
                val accepted = cacheMutationMutex.withLock {
                    if (generation != cacheGeneration.get()) {
                        false
                    } else {
                        memoryIcons.put(assetKey, bytes)
                        true
                    }
                }
                return@withLock bytes.takeIf { accepted }
            }

            val scope = encodePathSegment(reference.scope)
            val name = encodePathSegment(reference.name)
            val fetchResult = httpFetch("$IconBaseUrl/$scope/$name.png", MaxIconBytes)
            val bytes = when (fetchResult) {
                is HttpFetchResult.Success -> fetchResult.bytes
                HttpFetchResult.NotFound -> {
                    if (generation == cacheGeneration.get()) {
                        synchronized(missingIconAssets) { missingIconAssets[assetKey] = true }
                    }
                    return@withLock null
                }
                HttpFetchResult.Failure -> return@withLock null
            }
            val accepted = cacheMutationMutex.withLock {
                if (generation != cacheGeneration.get()) {
                    false
                } else {
                    writeCachedAndPrune(iconFile, bytes)
                    memoryIcons.put(assetKey, bytes)
                    true
                }
            }
            bytes.takeIf { accepted }
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        cacheGeneration.incrementAndGet()
        cacheMutationMutex.withLock {
            memoryIcons.clear()
            failedCatalogLoads.clear()
            synchronized(catalogCache) { catalogCache.clear() }
            synchronized(missingIconAssets) { missingIconAssets.clear() }
            trackedDiskFiles = 0
            trackedDiskBytes = 0L
            cacheDirectory.deleteRecursively()
        }
    }

    private suspend fun loadCatalog(mcc: String, generation: Long): OperatorCatalog? {
        synchronized(catalogCache) {
            if (catalogCache.containsKey(mcc)) return catalogCache[mcc]
        }
        return catalogLocks.forKey(mcc).withLock {
            synchronized(catalogCache) {
                if (catalogCache.containsKey(mcc)) return@withLock catalogCache[mcc]
            }

            val now = System.currentTimeMillis()
            val cacheFile = File(File(cacheDirectory, "catalog"), "$mcc.toml")
            val freshCache = cacheFile
                .takeIf { it.isFile && now - it.lastModified() < CatalogMaxAgeMillis }
                ?.let { file -> readUtf8FileBounded(file, MaxCatalogBytes) }
            var definitiveMissing = false
            var fetchedSource: String? = null
            val source = if (freshCache != null) {
                freshCache
            } else if (now - (failedCatalogLoads[mcc] ?: 0L) < CatalogFailureCooldownMillis) {
                readUtf8FileBounded(cacheFile, MaxCatalogBytes)
            } else {
                when (val result = httpFetch("$CatalogBaseUrl/$mcc.toml", MaxCatalogBytes)) {
                    is HttpFetchResult.Success -> {
                        failedCatalogLoads.remove(mcc)
                        result.bytes.decodeToString().also { fetchedSource = it }
                    }
                    HttpFetchResult.NotFound -> {
                        failedCatalogLoads.remove(mcc)
                        definitiveMissing = true
                        null
                    }
                    HttpFetchResult.Failure -> {
                        failedCatalogLoads[mcc] = System.currentTimeMillis()
                        readUtf8FileBounded(cacheFile, MaxCatalogBytes)
                    }
                }
            }
            val catalog = source?.let(OperatorCatalog::parse)
            cacheMutationMutex.withLock {
                if (generation == cacheGeneration.get() && (catalog != null || definitiveMissing)) {
                    fetchedSource?.let {
                        writeCachedAndPrune(cacheFile, it.encodeToByteArray())
                    }
                    synchronized(catalogCache) { catalogCache[mcc] = catalog }
                }
            }
            catalog
        }
    }

    private fun writeCachedAndPrune(file: File, bytes: ByteArray) {
        val existed = file.isFile
        val previousLength = if (existed) file.length().coerceAtLeast(0L) else 0L
        writeCached(file, bytes)
        if (trackedDiskFiles < 0 || trackedDiskBytes < 0L) {
            val stats = pruneCacheDirectoryWithStats(cacheDirectory, MaxDiskCacheBytes, MaxDiskCacheFiles)
            trackedDiskFiles = stats.files
            trackedDiskBytes = stats.bytes
            return
        }
        if (!existed) trackedDiskFiles += 1
        trackedDiskBytes = (trackedDiskBytes - previousLength + bytes.size).coerceAtLeast(0L)
        if (trackedDiskFiles > MaxDiskCacheFiles || trackedDiskBytes > MaxDiskCacheBytes) {
            val stats = pruneCacheDirectoryWithStats(cacheDirectory, MaxDiskCacheBytes, MaxDiskCacheFiles)
            trackedDiskFiles = stats.files
            trackedDiskBytes = stats.bytes
        }
    }

    private fun readCached(file: File): ByteArray? =
        readFileBounded(file, MaxIconBytes)

    private fun writeCached(file: File, bytes: ByteArray) {
        runCatching {
            file.parentFile?.mkdirs()
            val temporary = File(file.parentFile, "${file.name}.tmp")
            temporary.writeBytes(bytes)
            if (!temporary.renameTo(file)) {
                file.writeBytes(bytes)
                temporary.delete()
            }
        }
    }

    private companion object {
        const val BaseUrl = "https://operator-icons.pages.dev"
        const val CatalogBaseUrl = "$BaseUrl/catalog"
        const val IconBaseUrl = "$BaseUrl/icons"
        const val MaxCatalogBytes = 512 * 1024
        const val MaxIconBytes = 1024 * 1024
        const val MaxMemoryIconBytes = 8 * 1024 * 1024
        const val MaxMemoryIconEntries = 32
        const val MaxMemoryCatalogs = 16
        const val CacheLockStripes = 32
        const val MaxDiskCacheBytes = 64L * 1024 * 1024
        const val MaxDiskCacheFiles = 256
        const val CatalogMaxAgeMillis = 7L * 24 * 60 * 60 * 1000
        const val CatalogFailureCooldownMillis = 60_000L
        const val MaxNegativeIconEntries = 128
    }
}

private fun Array<Mutex>.forKey(key: String): Mutex =
    this[(key.hashCode() and Int.MAX_VALUE) % size]

internal class ByteArrayLruCache(
    private val maxBytes: Int,
    private val maxEntries: Int,
) {
    init {
        require(maxBytes > 0 && maxEntries > 0)
    }

    private val entries = LinkedHashMap<String, ByteArray>(16, 0.75f, true)
    private var retainedBytes = 0L

    @Synchronized
    operator fun get(key: String): ByteArray? = entries[key]

    @Synchronized
    fun put(key: String, value: ByteArray) {
        entries.remove(key)?.let { previous -> retainedBytes -= previous.size }
        if (value.size > maxBytes) return
        entries[key] = value
        retainedBytes += value.size
        val iterator = entries.entries.iterator()
        while ((retainedBytes > maxBytes || entries.size > maxEntries) && iterator.hasNext()) {
            val removed = iterator.next()
            retainedBytes -= removed.value.size
            iterator.remove()
        }
    }

    @Synchronized
    fun clear() {
        entries.clear()
        retainedBytes = 0
    }

    @get:Synchronized
    internal val size: Int
        get() = entries.size

    @get:Synchronized
    internal val byteSize: Long
        get() = retainedBytes
}

internal data class OperatorIconReference(
    val name: String,
    val scope: String,
)

internal data class OperatorCatalog(
    val operators: List<OperatorEntry>,
) {
    private val operatorsByMnc: Map<String, List<OperatorEntry>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val grouped = linkedMapOf<String, MutableList<OperatorEntry>>()
        operators.forEach { entry ->
            val key = entry.mnc ?: return@forEach
            grouped.getOrPut(key) { mutableListOf() }.add(entry)
        }
        grouped
    }

    fun resolve(
        mnc: String,
        gid1: String?,
        gid2: String?,
        profileName: String?,
        providerName: String?,
    ): OperatorIconReference? {
        val candidates = buildSet {
            val trimmed = mnc.trim()
            if (trimmed.isNotEmpty()) {
                add(trimmed)
                if (trimmed.length < 2) add(trimmed.padStart(2, '0'))
                if (trimmed.length < 3) add(trimmed.padStart(3, '0'))
            }
        }
        val normalizedGid1 = gid1.normalized()
        val normalizedGid2 = gid2.normalized()
        val normalizedProfileName = profileName.normalized()
        val normalizedProviderName = providerName.normalized()
        var bestEntry: OperatorEntry? = null
        var bestScore = -1
        for (candidate in candidates) {
            val matching = operatorsByMnc[candidate] ?: continue
            for (entry in matching) {
                val score = entry.scoreNormalized(
                    normalizedGid1 = normalizedGid1,
                    normalizedGid2 = normalizedGid2,
                    normalizedProfileName = normalizedProfileName,
                    normalizedProviderName = normalizedProviderName,
                )
                if (score > bestScore) {
                    bestScore = score
                    bestEntry = entry
                }
            }
        }
        return bestEntry?.resolveReferenceNormalized(
            normalizedGid1 = normalizedGid1,
            normalizedGid2 = normalizedGid2,
            normalizedProfileName = normalizedProfileName,
            normalizedProviderName = normalizedProviderName,
        )
    }

    companion object {
        fun parse(source: String): OperatorCatalog {
            val operators = mutableListOf<OperatorEntry>()
            var operator: MutableOperatorEntry? = null
            var gid: MutableOperatorGid? = null

            fun finishOperator() {
                if (operators.size < MaxCatalogOperators) {
                    operator?.freeze()?.let(operators::add)
                }
                operator = null
                gid = null
            }

            source.lineSequence().forEach { rawLine ->
                val line = stripTomlComment(rawLine).trim()
                when {
                    line.isEmpty() -> Unit
                    line == "[[operators]]" -> {
                        finishOperator()
                        operator = MutableOperatorEntry()
                    }
                    line == "[[operators.gids]]" -> {
                        val current = operator ?: return@forEach
                        gid = MutableOperatorGid().also { candidate ->
                            if (current.gids.size < MaxGidsPerOperator) {
                                current.gids.add(candidate)
                            }
                        }
                    }
                    '=' in line -> {
                        val key = line.substringBefore('=').trim()
                        val value = line.substringAfter('=').trim()
                        val currentGid = gid
                        if (currentGid != null) {
                            when (key) {
                                "gid1" -> currentGid.gid1 = parseTomlString(value)
                                "gid2" -> currentGid.gid2 = parseTomlString(value)
                                "profile_names" -> currentGid.profileNames = parseTomlStringList(value)
                                "profile_provider_names" -> currentGid.providerNames = parseTomlStringList(value)
                                "icon" -> currentGid.icon = parseTomlString(value)
                                "icon_scope" -> currentGid.iconScope = parseTomlString(value)
                            }
                        } else {
                            when (key) {
                                "mnc" -> operator?.mnc = parseTomlString(value)
                                "operator" -> operator?.operatorName = parseTomlString(value)
                                "brand" -> operator?.brand = parseTomlString(value)
                                "icon" -> operator?.icon = parseTomlString(value)
                                "icon_scope" -> operator?.iconScope = parseTomlString(value)
                            }
                        }
                    }
                }
            }
            finishOperator()
            return OperatorCatalog(operators)
        }

        private const val MaxCatalogOperators = 2_048
        private const val MaxGidsPerOperator = 128
    }
}

internal data class OperatorEntry(
    val mnc: String?,
    val operatorName: String?,
    val brand: String?,
    val icon: String?,
    val iconScope: String?,
    val gids: List<OperatorGid>,
) {
    private val hasArtwork: Boolean = (!icon.isNullOrBlank() && !iconScope.isNullOrBlank()) ||
        gids.any { !it.icon.isNullOrBlank() && !it.iconScope.isNullOrBlank() }
    private val normalizedOperatorName: String? = operatorName.normalized()
    private val normalizedBrand: String? = brand.normalized()

    fun scoreNormalized(
        normalizedGid1: String?,
        normalizedGid2: String?,
        normalizedProfileName: String?,
        normalizedProviderName: String?,
    ): Int {
        if (!hasArtwork) return -1
        var score = 100
        if (normalizedNamesMatch(normalizedProfileName, normalizedOperatorName) ||
            normalizedNamesMatch(normalizedProfileName, normalizedBrand) ||
            normalizedNamesMatch(normalizedProviderName, normalizedOperatorName) ||
            normalizedNamesMatch(normalizedProviderName, normalizedBrand) ||
            gids.any { it.matchesNormalizedName(normalizedProfileName, normalizedProviderName) }
        ) {
            score += 20
        }

        var maxGidScore = 0
        for (gid in gids) {
            val gidScore = gid.matchScoreNormalized(
                normalizedGid1,
                normalizedGid2,
                normalizedProfileName,
                normalizedProviderName,
            )
            if (gidScore > maxGidScore) maxGidScore = gidScore
        }
        return score + maxGidScore
    }

    fun resolveReferenceNormalized(
        normalizedGid1: String?,
        normalizedGid2: String?,
        normalizedProfileName: String?,
        normalizedProviderName: String?,
    ): OperatorIconReference? {
        var override: OperatorGid? = null
        var bestOverrideScore = 0
        for (gid in gids) {
            if (gid.icon.isNullOrBlank() && gid.iconScope.isNullOrBlank()) continue
            val gidScore = gid.matchScoreNormalized(
                normalizedGid1,
                normalizedGid2,
                normalizedProfileName,
                normalizedProviderName,
            )
            if (gidScore > bestOverrideScore) {
                bestOverrideScore = gidScore
                override = gid
            }
        }
        val selectedIcon = override?.icon ?: icon
        val selectedScope = override?.iconScope ?: iconScope
        if (selectedIcon.isNullOrBlank() || selectedScope.isNullOrBlank()) return null
        return OperatorIconReference(name = selectedIcon, scope = selectedScope)
    }
}

internal data class OperatorGid(
    val gid1: String?,
    val gid2: String?,
    val profileNames: List<String>,
    val providerNames: List<String>,
    val icon: String?,
    val iconScope: String?,
) {
    private val expectedGid1: String? = gid1.normalized()
    private val expectedGid2: String? = gid2.normalized()
    private val hasExpectedGid: Boolean = expectedGid1 != null || expectedGid2 != null
    private val normalizedProfileNames: List<String> = profileNames.mapNotNull(String::normalized)
    private val normalizedProviderNames: List<String> = providerNames.mapNotNull(String::normalized)

    fun matchScoreNormalized(
        requestedGid1: String?,
        requestedGid2: String?,
        normalizedProfileName: String?,
        normalizedProviderName: String?,
    ): Int {
        val gidsMatch = hasExpectedGid &&
            ((expectedGid1 == null || expectedGid1 == requestedGid1) &&
                (expectedGid2 == null || expectedGid2 == requestedGid2))
        return when {
            gidsMatch -> 30
            matchesNormalizedName(normalizedProfileName, normalizedProviderName) -> 20
            else -> 0
        }
    }

    fun matchesNormalizedName(normalizedProfileName: String?, normalizedProviderName: String?): Boolean =
        normalizedProfileNames.any { normalizedNamesMatch(normalizedProfileName, it) } ||
            normalizedProviderNames.any { normalizedNamesMatch(normalizedProviderName, it) }
}

private class MutableOperatorEntry {
    var mnc: String? = null
    var operatorName: String? = null
    var brand: String? = null
    var icon: String? = null
    var iconScope: String? = null
    val gids = mutableListOf<MutableOperatorGid>()

    fun freeze() = OperatorEntry(
        mnc = mnc,
        operatorName = operatorName,
        brand = brand,
        icon = icon,
        iconScope = iconScope,
        gids = gids.map(MutableOperatorGid::freeze),
    )
}

private class MutableOperatorGid {
    var gid1: String? = null
    var gid2: String? = null
    var profileNames: List<String> = emptyList()
    var providerNames: List<String> = emptyList()
    var icon: String? = null
    var iconScope: String? = null

    fun freeze() = OperatorGid(gid1, gid2, profileNames, providerNames, icon, iconScope)
}

private fun String?.normalized(): String? =
    this?.trim()?.lowercase()?.takeIf(String::isNotEmpty)

private fun normalizedNamesMatch(left: String?, right: String?): Boolean {
    if (left == null || right == null) return false
    return left == right || left.contains(right) || right.contains(left)
}

private fun parseTomlString(value: String): String? {
    val trimmed = value.trim()
    if (trimmed.length < 2 || !trimmed.startsWith('"')) return null
    val result = StringBuilder()
    var escaped = false
    for (index in 1 until trimmed.length) {
        val character = trimmed[index]
        if (escaped) {
            val decoded = when (character) {
                'n' -> '\n'
                'r' -> '\r'
                't' -> '\t'
                else -> character
            }
            if (decoded.isISOControl() || result.length >= MaxCatalogStringCharacters) return null
            result.append(decoded)
            escaped = false
        } else if (character == '\\') {
            escaped = true
        } else if (character == '"') {
            return result.toString()
        } else {
            if (character.isISOControl() || result.length >= MaxCatalogStringCharacters) return null
            result.append(character)
        }
    }
    return null
}

private fun parseTomlStringList(value: String): List<String> {
    val values = mutableListOf<String>()
    var index = 0
    while (index < value.length && values.size < MaxCatalogListItems) {
        val start = value.indexOf('"', index)
        if (start < 0) break
        var end = start + 1
        var escaped = false
        while (end < value.length) {
            val character = value[end]
            if (!escaped && character == '"') break
            escaped = !escaped && character == '\\'
            if (character != '\\') escaped = false
            end++
        }
        if (end >= value.length) break
        parseTomlString(value.substring(start, end + 1))?.let(values::add)
        index = end + 1
    }
    return values
}

private const val MaxCatalogStringCharacters = 256
private const val MaxCatalogListItems = 128

private fun stripTomlComment(line: String): String {
    var inString = false
    var escaped = false
    line.forEachIndexed { index, character ->
        when {
            escaped -> escaped = false
            character == '\\' -> escaped = true
            character == '"' -> inString = !inString
            character == '#' && !inString -> return line.substring(0, index)
        }
    }
    return line
}

private fun isNumericCode(value: String): Boolean =
    value.isNotEmpty() && value.all(Char::isDigit)

private val LowerHexChars = "0123456789abcdef".toCharArray()

private fun sha256(value: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(value.encodeToByteArray())
    val chars = CharArray(digest.size * 2)
    for (index in digest.indices) {
        val byte = digest[index].toInt() and 0xFF
        chars[index * 2] = LowerHexChars[byte ushr 4]
        chars[index * 2 + 1] = LowerHexChars[byte and 0x0F]
    }
    return String(chars)
}

private fun encodePathSegment(value: String): String =
    java.net.URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

/** A cache file can be replaced or enlarged between stat and read; cap the read itself too. */
internal fun readUtf8FileBounded(file: File, maxBytes: Int): String? {
    return readFileBounded(file, maxBytes)?.decodeToString()
}

internal fun readFileBounded(file: File, maxBytes: Int): ByteArray? {
    if (maxBytes <= 0 || !file.isFile || file.length() !in 1..maxBytes.toLong()) return null
    return runCatching {
        file.inputStream().buffered().use { input ->
            val output = ByteArrayOutputStream(minOf(file.length().toInt(), maxBytes))
            val buffer = ByteArray(minOf(8 * 1024, maxBytes))
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count == 0) continue
                if (total > maxBytes - count) return@use null
                output.write(buffer, 0, count)
                total += count
            }
            output.toByteArray()
        }
    }.getOrNull()
}

private data class DiskCacheStats(val files: Int, val bytes: Long)
private data class CachedDiskFile(val file: File, val lastModified: Long, val length: Long)

/** Keeps this best-effort cache bounded by deleting the least-recently-written files first. */
internal fun pruneCacheDirectory(root: File, maxBytes: Long, maxFiles: Int) {
    pruneCacheDirectoryWithStats(root, maxBytes, maxFiles)
}

private fun pruneCacheDirectoryWithStats(root: File, maxBytes: Long, maxFiles: Int): DiskCacheStats {
    if (maxBytes <= 0L || maxFiles <= 0 || !root.isDirectory) return DiskCacheStats(0, 0L)
    val files = root.walkTopDown()
        .filter(File::isFile)
        .map { file -> CachedDiskFile(file, file.lastModified(), file.length().coerceAtLeast(0L)) }
        .toList()
    var retainedBytes = files.sumOf(CachedDiskFile::length)
    var retainedFiles = files.size
    if (retainedBytes <= maxBytes && retainedFiles <= maxFiles) {
        return DiskCacheStats(retainedFiles, retainedBytes)
    }
    for (entry in files.sortedBy(CachedDiskFile::lastModified)) {
        if (retainedBytes <= maxBytes && retainedFiles <= maxFiles) break
        if (entry.file.delete()) {
            retainedBytes = (retainedBytes - entry.length).coerceAtLeast(0L)
            retainedFiles--
        }
    }
    return DiskCacheStats(retainedFiles, retainedBytes)
}

private sealed interface HttpFetchResult {
    data class Success(val bytes: ByteArray) : HttpFetchResult
    data object NotFound : HttpFetchResult
    data object Failure : HttpFetchResult
}

private val SharedCloudHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        // These endpoints are fixed app resources. Reject redirects so
        // HTTPS cannot be downgraded or silently moved to another host.
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
}

internal suspend fun httpGet(url: String, maxBytes: Int): ByteArray? =
    (httpFetch(url, maxBytes) as? HttpFetchResult.Success)?.bytes

private suspend fun httpFetch(url: String, maxBytes: Int): HttpFetchResult = coroutineScope {
    require(maxBytes > 0) { "The download size limit must be positive" }
    if (!url.startsWith("https://", ignoreCase = true)) return@coroutineScope HttpFetchResult.Failure
    suspendCancellableCoroutine<HttpFetchResult> { continuation ->
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "*/*")
            .header("User-Agent", "HyperLPA/${BuildConfig.VERSION_NAME} (Android)")
            .build()
        val call = SharedCloudHttpClient.newCall(request)
        val worker = launch(Dispatchers.IO) {
            val result = try {
                call.execute().use { response ->
                    when (response.code) {
                        HttpURLConnection.HTTP_NOT_FOUND -> HttpFetchResult.NotFound
                        HttpURLConnection.HTTP_OK -> {
                            val body = response.body
                            val declaredLength = body?.contentLength() ?: -1L
                            if (body == null || declaredLength > maxBytes) {
                                HttpFetchResult.Failure
                            } else {
                                val initialCapacity = if (declaredLength in 1..maxBytes) {
                                    declaredLength.toInt()
                                } else {
                                    8 * 1024
                                }
                                body.byteStream().use { input ->
                                    val output = ByteArrayOutputStream(initialCapacity)
                                    val buffer = ByteArray(8 * 1024)
                                    var total = 0
                                    var exceededLimit = false
                                    while (!exceededLimit) {
                                        val read = input.read(buffer)
                                        if (read < 0) break
                                        total += read
                                        if (total > maxBytes) {
                                            exceededLimit = true
                                        } else {
                                            output.write(buffer, 0, read)
                                        }
                                    }
                                    if (exceededLimit) {
                                        HttpFetchResult.Failure
                                    } else {
                                        HttpFetchResult.Success(output.toByteArray())
                                    }
                                }
                            }
                        }
                        else -> HttpFetchResult.Failure
                    }
                }
            } catch (_: Exception) {
                HttpFetchResult.Failure
            }
            if (continuation.isActive) continuation.resume(result)
        }
        continuation.invokeOnCancellation {
            call.cancel()
            worker.cancel()
        }
    }
}
