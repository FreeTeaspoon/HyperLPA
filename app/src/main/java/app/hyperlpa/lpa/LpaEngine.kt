package app.hyperlpa.lpa

import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.domain.model.ReaderInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import net.typeblog.lpac_jni.ApduInterface
import net.typeblog.lpac_jni.EuiccInfo2
import net.typeblog.lpac_jni.LocalProfileAssistant
import net.typeblog.lpac_jni.impl.HttpInterfaceImpl
import net.typeblog.lpac_jni.impl.LocalProfileAssistantImpl

internal data class ReaderEndpoint(
    val info: ReaderInfo,
    val requiresProfileSwitchRefresh: Boolean = true,
    val openApduInterface: suspend () -> ApduInterface,
)

internal interface ReaderProvider {
    suspend fun listReaders(): List<ReaderEndpoint>
    fun close() = Unit
}

internal class LpaSession(
    val reader: ReaderInfo,
    val aid: String,
    val assistant: LocalProfileAssistant,
    val requiresProfileSwitchRefresh: Boolean,
    initialEuiccInfo2: EuiccInfo2?,
    private val apduInterface: ApduInterface,
) : AutoCloseable {
    private var cachedEuiccInfo2 = initialEuiccInfo2
    private var vendorProductNameProbed = false
    private var cachedVendorProductName: String? = null

    /** Probes vendor applets once per session so later refreshes do not open extra channels. */
    fun readVendorProductName(): String? {
        synchronized(this) {
            if (vendorProductNameProbed) return cachedVendorProductName
        }
        val productName = readEstkmeProductName(apduInterface)
        synchronized(this) {
            vendorProductNameProbed = true
            cachedVendorProductName = productName
        }
        return productName
    }

    /** Reuses the ES10c eUICC-info response required while initializing this session. */
    fun readEuiccInfo2(refresh: Boolean = false): EuiccInfo2? {
        if (!refresh) return synchronized(this) { cachedEuiccInfo2 }
        return assistant.euiccInfo2.also { refreshed ->
            synchronized(this) {
                cachedEuiccInfo2 = refreshed
            }
        }
    }

    override fun close() {
        val assistantClosed = runCatching { assistant.close() }.isSuccess
        if (!assistantClosed) runCatching { apduInterface.disconnect() }
    }
}

internal object LpaSessionFactory {
    private val lastSuccessfulAidByReaderId = java.util.concurrent.ConcurrentHashMap<String, String>()

    suspend fun open(
        endpoint: ReaderEndpoint,
        settings: AppSettings,
        verboseLoggingFlow: Flow<Boolean> = flowOf(settings.developerMode && settings.apduLogging),
    ): LpaSession {
        val candidateAids = prioritizedAids(endpoint.info.id, settings.isdrAids)
        var lastFailure: Throwable? = null
        val rawApdu = endpoint.openApduInterface()
        val reusableApdu = ReusableTransportApduInterface(rawApdu)
        val httpInterface = HttpInterfaceImpl(
            verboseLoggingFlow = verboseLoggingFlow,
            httpProxyFlow = flowOf(""),
        )
        var sessionOpened = false
        try {
            for (aid in candidateAids) {
                var assistant: LocalProfileAssistantImpl? = null
                try {
                    val aidBytes = decodeIsdrAid(aid)
                    assistant = LocalProfileAssistantImpl(
                        aidBytes,
                        reusableApdu,
                        httpInterface,
                    )
                    assistant.setEs10xMss(settings.es10xMss.toByte())
                    reusableApdu.allowDisconnect = true
                    lastSuccessfulAidByReaderId[endpoint.info.id] = aid
                    sessionOpened = true
                    return LpaSession(
                        reader = endpoint.info,
                        aid = aid,
                        assistant = assistant,
                        requiresProfileSwitchRefresh = endpoint.requiresProfileSwitchRefresh,
                        initialEuiccInfo2 = assistant.initialEuiccInfo2,
                        apduInterface = rawApdu,
                    )
                } catch (error: Throwable) {
                    lastFailure = error
                    assistant?.let { opened -> runCatching { opened.close() } }
                    // Cancellation can arrive after the transport or native context has
                    // opened. Release those resources before preserving coroutine
                    // cancellation semantics.
                    if (error is CancellationException) throw error
                }
            }
        } finally {
            if (!sessionOpened) {
                reusableApdu.allowDisconnect = true
                runCatching { rawApdu.disconnect() }
            }
        }
        throw IllegalStateException(
            "None of the configured ISD-R AIDs could be opened on ${endpoint.info.name}",
            lastFailure,
        )
    }

    internal fun prioritizedAids(readerId: String, rawAids: List<String>): List<String> {
        val normalized = rawAids.map { it.trim().uppercase() }.distinct()
        val cached = lastSuccessfulAidByReaderId[readerId]
        return if (cached != null && cached in normalized) {
            listOf(cached) + normalized.filterNot { it == cached }
        } else {
            normalized
        }
    }
}

private class ReusableTransportApduInterface(
    private val delegate: ApduInterface,
) : ApduInterface by delegate {
    @Volatile
    var allowDisconnect: Boolean = false

    override fun disconnect() {
        if (allowDisconnect) delegate.disconnect()
    }
}

internal fun decodeIsdrAid(value: String): ByteArray {
    val normalized = value.trim()
    require(normalized.length in 10..32 && normalized.length % 2 == 0) {
        "An ISD-R AID must contain between 5 and 16 bytes"
    }
    require(normalized.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
        "An ISD-R AID must contain only hexadecimal characters"
    }
    return normalized.hexToByteArray()
}
