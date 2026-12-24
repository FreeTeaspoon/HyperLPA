package app.hyperlpa.remote

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import kotlinx.serialization.Serializable
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
data class PhoneNotificationEntry(
    val id: String,
    val packageName: String,
    val title: String,
    val text: String,
    val timestamp: Long,
    val notificationKey: String = "",
    val appLabel: String = "",
) {
    @kotlinx.serialization.Transient
    internal val cachedInboxVersion: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        computeInboxVersion(this)
    }
}

@Serializable
private data class PhoneNotificationDocument(val entries: List<PhoneNotificationEntry> = emptyList())

internal class PhoneNotificationStore(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "phone-notifications.v1"))
    private val alias = "${context.packageName}.phone-notifications.v1"
    private val aad = "HyperLPA phone notification history v1".toByteArray()
    @Volatile private var cachedKey: SecretKey? = null
    private var cachedCiphertext: ByteArray? = null
    private var cachedEntries: List<PhoneNotificationEntry>? = null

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

    fun messages() = list().filterNot { it.isBackgroundNotice() }

    @Synchronized
    fun list(): List<PhoneNotificationEntry> {
        val now = System.currentTimeMillis()
        val stored = loadEntries()
        val current = stored.filter {
            it.timestamp > now - RetentionMillis &&
                (it.title.isNotBlank() || it.text.isNotBlank())
        }.takeLast(MaxEntries)
        if (stored.size != current.size) {
            write(current)
        }
        return current
    }

    private fun readRawBytes(): ByteArray? {
        if (!file.baseFile.exists() && !File("${file.baseFile.path}.bak").exists()) return null
        val initialCapacity = file.baseFile.length().toInt().coerceIn(256, MaxBytes)
        val bytes = file.openRead().use { input ->
            val output = java.io.ByteArrayOutputStream(initialCapacity)
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= MaxBytes) { "Invalid phone notification history" }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
        require(bytes.size in 29..MaxBytes) { "Invalid phone notification history" }
        return bytes
    }

    private fun loadEntries(): List<PhoneNotificationEntry> {
        val bytes = readRawBytes() ?: run {
            cachedCiphertext = null
            cachedEntries = null
            return emptyList()
        }
        val cachedBytes = cachedCiphertext
        val cachedList = cachedEntries
        if (cachedBytes != null && cachedList != null && bytes.contentEquals(cachedBytes)) {
            return cachedList
        }
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
            cipher.updateAAD(aad)
            val decoded = DeviceJson.decodeFromString(
                PhoneNotificationDocument.serializer(),
                cipher.doFinal(bytes.copyOfRange(12, bytes.size)).decodeToString(),
            ).entries
            cachedCiphertext = bytes
            cachedEntries = decoded
            decoded
        } catch (error: Throwable) {
            cachedCiphertext = null
            cachedEntries = null
            throw error
        }
    }

    @Synchronized
    fun record(packageName: String, notificationKey: String, title: String, text: String, timestamp: Long, appLabel: String = "") {
        if (title.isBlank() && text.isBlank()) return
        val entries = list().toMutableList()
        val existing = entries.indexOfFirst { it.notificationKey == notificationKey }
        val id = if (existing >= 0) entries.removeAt(existing).id else UUID.randomUUID().toString()
        entries += PhoneNotificationEntry(id, packageName.take(255), title.take(256), text.take(2048),
            timestamp, notificationKey.take(512), appLabel.take(80))
        write(entries.takeLast(MaxEntries))
    }

    @Synchronized
    fun delete(id: String) { write(list().filterNot { it.id == id }) }

    @Synchronized
    fun clear() { write(emptyList()) }

    private fun write(entries: List<PhoneNotificationEntry>) {
        val plaintext = DeviceJson.encodeToString(PhoneNotificationDocument.serializer(), PhoneNotificationDocument(entries)).encodeToByteArray()
        require(plaintext.size <= MaxBytes - 28) { "Phone notification history is too large" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(aad)
        val ciphertext = cipher.iv + cipher.doFinal(plaintext)
        val output = file.startWrite()
        try { output.write(ciphertext); file.finishWrite(output) }
        catch (error: Throwable) { file.failWrite(output); throw error }
        cachedCiphertext = ciphertext
        cachedEntries = entries
    }

    private companion object {
        const val MaxEntries = 150
        const val MaxBytes = 1024 * 1024
        const val RetentionMillis = 7 * 24 * 60 * 60 * 1000L
    }
}
