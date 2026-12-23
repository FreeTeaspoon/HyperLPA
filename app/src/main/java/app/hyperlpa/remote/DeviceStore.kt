package app.hyperlpa.remote

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import kotlinx.serialization.Serializable
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

@Serializable
internal data class PendingDeviceRequest(
    val peer: String,
    val id: String,
    val readerId: String,
    val eid: String,
    val started: Long,
)

@Serializable
internal data class StoredDevices(
    val relay: String = "",
    val id: String = newDeviceId(),
    val token: String = DeviceCrypto.secret(),
    val name: String = "",
    val enabled: Boolean = false,
    val peers: List<PairedDevice> = emptyList(),
    val invitation: PairInvitation? = null,
    val operations: List<DeviceOperationRecord> = emptyList(),
    val pending: List<PendingDeviceRequest> = emptyList(),
    val refreshRequired: Set<String> = emptySet(),
    val sharePhoneNotifications: Boolean = false,
    val notificationApps: Set<String> = emptySet(),
    val allowedNotificationApps: Set<String> = emptySet(),
    val notificationPeers: Set<String> = emptySet(),
    val groupOwnerId: String = "",
    val groupRevision: Long = 0,
    val phoneInbox: Map<String, PhoneInboxDevice> = emptyMap(),
    val remoteNotificationAlerts: Boolean = false,
)

@Serializable
private data class StoredDeviceJournal(
    val operations: List<DeviceOperationRecord> = emptyList(),
    val pending: List<PendingDeviceRequest> = emptyList(),
    val refreshRequired: Set<String> = emptySet(),
)

@Serializable
private data class StoredPhoneInbox(
    val phoneInbox: Map<String, PhoneInboxDevice> = emptyMap(),
)

/**
 * Keystore-backed encrypted store split by write frequency: core config/secrets, the small hot
 * command journal, and the notification inbox. A Keystore-wrapped DEK avoids per-write keystore
 * IPC while preserving full AES-256-GCM confidentiality and integrity on disk.
 */
internal class DeviceStore(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "remote-devices.v1"))
    private val journalFile = AtomicFile(File(context.noBackupFilesDir, "remote-journal.v1"))
    private val inboxFile = AtomicFile(File(context.noBackupFilesDir, "remote-inbox.v1"))
    private val dekFile = AtomicFile(File(context.noBackupFilesDir, "remote-devices.dek.v1"))
    private val alias = "${context.packageName}.remote-devices.v1"
    private val coreAad = "HyperLPA remote device journal v1".toByteArray(Charsets.UTF_8)
    private val journalAad = "HyperLPA remote device op-journal v2".toByteArray(Charsets.UTF_8)
    private val inboxAad = "HyperLPA remote device inbox v2".toByteArray(Charsets.UTF_8)
    private val dekAad = "HyperLPA remote device dek v1".toByteArray(Charsets.UTF_8)
    private val random = SecureRandom()
    @Volatile private var cachedKey: SecretKey? = null
    @Volatile private var cachedDataKey: SecretKeySpec? = null
    private var lastWrittenCore: StoredDevices? = null
    private var lastWrittenJournal: StoredDeviceJournal? = null
    private var lastWrittenInbox: StoredPhoneInbox? = null

    private fun key(): SecretKey {
        cachedKey?.let { return it }
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val resolved = (store.getKey(alias, null) as? SecretKey)
            ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
                init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).build())
                generateKey()
            }
        cachedKey = resolved
        return resolved
    }

    private fun dataKey(): SecretKeySpec {
        cachedDataKey?.let { return it }
        val resolved = if (dekFile.baseFile.exists()) {
            val wrapped = readRaw(dekFile, 256)
            require(wrapped.size == 12 + 32 + 16) { "Device DEK is invalid" }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, wrapped.copyOfRange(0, 12)))
            cipher.updateAAD(dekAad)
            val raw = cipher.doFinal(wrapped.copyOfRange(12, wrapped.size))
            require(raw.size == 32) { "Device DEK length is invalid" }
            SecretKeySpec(raw, "AES")
        } else {
            val raw = ByteArray(32).also(random::nextBytes)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            cipher.updateAAD(dekAad)
            writeRaw(dekFile, cipher.iv + cipher.doFinal(raw))
            SecretKeySpec(raw, "AES")
        }
        cachedDataKey = resolved
        return resolved
    }

    private fun readRaw(target: AtomicFile, maxBytes: Int): ByteArray {
        val initialCapacity = target.baseFile.length().toInt().coerceIn(256, maxBytes)
        return target.openRead().use { input ->
            val output = java.io.ByteArrayOutputStream(initialCapacity)
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= maxBytes) { "Device journal is invalid" }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
    }

    private fun writeRaw(target: AtomicFile, bytes: ByteArray) {
        val output = target.startWrite()
        try { output.write(bytes); target.finishWrite(output) }
        catch (error: Throwable) { target.failWrite(output); throw error }
    }

    private fun decryptPayload(bytes: ByteArray, aad: ByteArray, allowLegacyKeystore: Boolean): String {
        val isEnvelope = bytes.size >= EnvelopeHeader.size + 29 &&
            bytes[0] == EnvelopeHeader[0] && bytes[1] == EnvelopeHeader[1] &&
            bytes[2] == EnvelopeHeader[2] && bytes[3] == EnvelopeHeader[3]
        return if (isEnvelope) {
            val ivStart = EnvelopeHeader.size
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, dataKey(), GCMParameterSpec(128, bytes.copyOfRange(ivStart, ivStart + 12)))
            cipher.updateAAD(aad)
            String(cipher.doFinal(bytes.copyOfRange(ivStart + 12, bytes.size)), Charsets.UTF_8)
        } else {
            require(allowLegacyKeystore && bytes.size >= 29) { "Device journal is invalid" }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
            cipher.updateAAD(aad)
            String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8)
        }
    }

    private fun encryptPayload(plaintext: ByteArray, aad: ByteArray): ByteArray {
        require(plaintext.size <= MaxJournalBytes - 28 - EnvelopeHeader.size)
        val iv = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, dataKey(), GCMParameterSpec(128, iv))
        cipher.updateAAD(aad)
        val encrypted = cipher.doFinal(plaintext)
        return ByteArray(EnvelopeHeader.size + iv.size + encrypted.size).apply {
            System.arraycopy(EnvelopeHeader, 0, this, 0, EnvelopeHeader.size)
            System.arraycopy(iv, 0, this, EnvelopeHeader.size, iv.size)
            System.arraycopy(encrypted, 0, this, EnvelopeHeader.size + iv.size, encrypted.size)
        }
    }

    @Synchronized
    fun read(): StoredDevices {
        if (!file.baseFile.exists()) return StoredDevices()
        val coreBytes = readRaw(file, MaxJournalBytes)
        val base = DeviceJson.decodeFromString(
            StoredDevices.serializer(),
            decryptPayload(coreBytes, coreAad, allowLegacyKeystore = true),
        )
        val hasSplitJournal = journalFile.baseFile.exists()
        val hasSplitInbox = inboxFile.baseFile.exists()
        val journal = if (hasSplitJournal) {
            DeviceJson.decodeFromString(
                StoredDeviceJournal.serializer(),
                decryptPayload(readRaw(journalFile, MaxJournalBytes), journalAad, allowLegacyKeystore = false),
            )
        } else {
            StoredDeviceJournal(base.operations, base.pending, base.refreshRequired)
        }
        val inbox = if (hasSplitInbox) {
            DeviceJson.decodeFromString(
                StoredPhoneInbox.serializer(),
                decryptPayload(readRaw(inboxFile, MaxJournalBytes), inboxAad, allowLegacyKeystore = false),
            )
        } else {
            StoredPhoneInbox(base.phoneInbox)
        }
        val resolved = base.copy(
            operations = journal.operations,
            pending = journal.pending,
            refreshRequired = journal.refreshRequired,
            phoneInbox = inbox.phoneInbox,
        )
        val coreOnly = resolved.copy(
            operations = emptyList(),
            pending = emptyList(),
            refreshRequired = emptySet(),
            phoneInbox = emptyMap(),
        )
        // Only cache the baseline if already on the split format so the next write migrates cleanly.
        val isMigrated = coreBytes.size >= EnvelopeHeader.size &&
            coreBytes[0] == EnvelopeHeader[0] && coreBytes[1] == EnvelopeHeader[1] &&
            coreBytes[2] == EnvelopeHeader[2] && coreBytes[3] == EnvelopeHeader[3] &&
            hasSplitJournal && hasSplitInbox
        if (isMigrated) {
            lastWrittenCore = coreOnly
            lastWrittenJournal = journal
            lastWrittenInbox = inbox
        }
        return resolved
    }

    @Synchronized
    fun write(value: StoredDevices) {
        val core = value.copy(
            operations = emptyList(),
            pending = emptyList(),
            refreshRequired = emptySet(),
            phoneInbox = emptyMap(),
        )
        val journal = StoredDeviceJournal(value.operations, value.pending, value.refreshRequired)
        val inbox = StoredPhoneInbox(value.phoneInbox)
        if (lastWrittenCore != core || !file.baseFile.exists()) {
            val plaintext = DeviceJson.encodeToString(StoredDevices.serializer(), core).toByteArray(Charsets.UTF_8)
            writeRaw(file, encryptPayload(plaintext, coreAad))
            lastWrittenCore = core
        }
        if (lastWrittenJournal != journal || !journalFile.baseFile.exists()) {
            val plaintext = DeviceJson.encodeToString(StoredDeviceJournal.serializer(), journal).toByteArray(Charsets.UTF_8)
            writeRaw(journalFile, encryptPayload(plaintext, journalAad))
            lastWrittenJournal = journal
        }
        if (lastWrittenInbox != inbox || !inboxFile.baseFile.exists()) {
            val plaintext = DeviceJson.encodeToString(StoredPhoneInbox.serializer(), inbox).toByteArray(Charsets.UTF_8)
            writeRaw(inboxFile, encryptPayload(plaintext, inboxAad))
            lastWrittenInbox = inbox
        }
    }

    companion object {
        private const val MaxJournalBytes = 8 * 1024 * 1024
        private val EnvelopeHeader = byteArrayOf('H'.code.toByte(), 'L'.code.toByte(), 'D'.code.toByte(), '2'.code.toByte())
    }
}
