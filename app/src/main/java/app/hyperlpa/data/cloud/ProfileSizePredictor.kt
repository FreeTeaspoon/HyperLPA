package app.hyperlpa.data.cloud

import app.hyperlpa.domain.model.ProfileInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

internal class ProfileSizePredictor(
    private val cacheFile: File,
) {
    private val loadMutex = Mutex()
    @Volatile private var catalog: ProfileSizeCatalog? = null
    @Volatile private var lastFailedFetchMillis: Long = 0L

    suspend fun clear() = withContext(Dispatchers.IO) {
        loadMutex.withLock {
            catalog = null
            lastFailedFetchMillis = 0L
            runCatching { cacheFile.delete() }
        }
    }

    suspend fun predict(profile: ProfileInfo, eid: String?): Long? {
        val loaded = catalog ?: withContext(Dispatchers.IO) { loadCatalog() }
        return loaded?.predict(
            eid = eid,
            smdpAddress = profile.smdpAddress,
            plmn = profile.mcc?.let { mcc -> profile.mnc?.let { mnc -> mcc + mnc } },
            providerName = profile.providerName,
        )
    }

    private suspend fun loadCatalog(): ProfileSizeCatalog? {
        catalog?.let { return it }
        return loadMutex.withLock {
            catalog?.let { return@withLock it }
            val now = System.currentTimeMillis()
            val freshCache = cacheFile
                .takeIf { it.isFile && now - it.lastModified() < DatasetMaxAgeMillis }
                ?.let { file -> readUtf8FileBounded(file, MaxDatasetBytes) }
            val source = if (freshCache != null) {
                freshCache
            } else if (now - lastFailedFetchMillis < FailedFetchCooldownMillis) {
                readUtf8FileBounded(cacheFile, MaxDatasetBytes)
            } else {
                val downloaded = httpGet(DatasetUrl, MaxDatasetBytes)?.decodeToString()
                if (downloaded != null) {
                    writeCache(downloaded)
                    downloaded
                } else {
                    lastFailedFetchMillis = System.currentTimeMillis()
                    readUtf8FileBounded(cacheFile, MaxDatasetBytes)
                }
            }
            source?.let(ProfileSizeCatalog::parse)?.also { catalog = it }
        }
    }

    private fun writeCache(source: String) {
        runCatching {
            val encoded = source.encodeToByteArray()
            require(encoded.size <= MaxDatasetBytes)
            cacheFile.parentFile?.mkdirs()
            val temporary = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
            temporary.writeBytes(encoded)
            if (!temporary.renameTo(cacheFile)) {
                cacheFile.writeBytes(encoded)
                temporary.delete()
            }
        }
    }

    private companion object {
        const val DatasetUrl =
            "https://raw.githubusercontent.com/iebb/NekokoLPA2/7d5a426d8d836caf5e7d98d9428e58c036f03a6d/data/reference_sizes_simple.json"
        const val MaxDatasetBytes = 2 * 1024 * 1024
        const val DatasetMaxAgeMillis = 7L * 24 * 60 * 60 * 1000
        const val FailedFetchCooldownMillis = 60_000L
    }
}

@Serializable
private data class ProfileSizeDatasetDto(
    @SerialName("reference_eum")
    val referenceEum: String? = null,
    val results: List<ProfileSizeItemDto> = emptyList(),
)

@Serializable
private data class ProfileSizeItemDto(
    val rsp: String? = null,
    val plmn: String? = null,
    val serviceProviderName: String? = null,
    @SerialName("reference_size")
    val referenceSize: Long? = null,
    @SerialName("eum_sizes")
    val eumSizes: Map<String, Long> = emptyMap(),
)

internal data class ProfileSizeCatalog(
    val referenceEum: String?,
    val entries: List<ProfileSizeEntry>,
) {
    private val entriesByRsp: Map<String, List<ProfileSizeEntry>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        entries.groupBy { it.rsp }
    }

    fun predict(
        eid: String?,
        smdpAddress: String?,
        plmn: String?,
        providerName: String?,
    ): Long? {
        val normalizedSmdp = smdpAddress.normalizedValue()
        val normalizedProvider = providerName.normalizedValue()
        val candidates = if (normalizedSmdp != null) {
            entriesByRsp[normalizedSmdp].orEmpty()
        } else {
            entries
        }
        var bestMatch: ProfileSizeEntry? = null
        var bestScore = 0

        for (entry in candidates) {
            var score = if (normalizedSmdp != null) 1 else 0
            if (plmn != null && entry.plmn == plmn) score += 2
            score += providerMatchScore(normalizedProvider, entry.normalizedProviderName)
            if (normalizedSmdp == null && score == 0) continue
            if (score > bestScore) {
                bestScore = score
                bestMatch = entry
            }
        }

        val match = bestMatch ?: return null
        val eumPrefix = eid?.takeIf { it.length >= 8 }?.take(8)
        return eumPrefix?.let(match.eumSizes::get)
            ?: match.referenceSize.takeIf { it > 0 }
    }

    companion object {
        private val datasetJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        fun parse(source: String): ProfileSizeCatalog? = runCatching {
            val document = datasetJson.decodeFromString(ProfileSizeDatasetDto.serializer(), source)
            val entries = document.results.mapNotNull { item ->
                val rsp = item.rsp?.normalizedValue() ?: return@mapNotNull null
                val referenceSize = item.referenceSize ?: return@mapNotNull null
                val eumSizes = if (item.eumSizes.isEmpty()) {
                    emptyMap()
                } else {
                    item.eumSizes.filterValues { it > 0L }
                }
                ProfileSizeEntry(
                    rsp = rsp,
                    plmn = item.plmn,
                    providerName = item.serviceProviderName,
                    referenceSize = referenceSize,
                    eumSizes = eumSizes,
                )
            }
            ProfileSizeCatalog(referenceEum = document.referenceEum, entries = entries)
        }.getOrNull()
    }
}

internal data class ProfileSizeEntry(
    val rsp: String,
    val plmn: String?,
    val providerName: String?,
    val referenceSize: Long,
    val eumSizes: Map<String, Long>,
) {
    val normalizedProviderName: String? = providerName.normalizedValue()
}

private fun String?.normalizedValue(): String? =
    this?.trim()?.lowercase()?.takeIf(String::isNotEmpty)

private fun providerMatchScore(candidateValue: String?, expectedValue: String?): Int {
    if (candidateValue == null || expectedValue == null) return 0
    return when {
        candidateValue == expectedValue -> 3
        expectedValue.length >= 4 && candidateValue.contains(expectedValue) -> 1
        else -> 0
    }
}
