package app.hyperlpa.remote

import app.hyperlpa.data.LpaRepositoryState
import app.hyperlpa.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class DeviceProtocolTest {
    @Test fun `notification sharing defaults to denied when reading an older device journal`() {
        val stored = DeviceJson.decodeFromString(StoredDevices.serializer(), "{}")
        assertFalse(stored.sharePhoneNotifications)
        assertTrue(stored.allowedNotificationApps.isEmpty())
        assertTrue(stored.notificationPeers.isEmpty())
    }

    @Test fun `notification history stays inside encrypted peer payload`() {
        val secret = DeviceCrypto.secret()
        val message = DeviceMessage("phone_notifications", phoneNotificationsAvailable = true,
            phoneNotifications = listOf(PhoneNotificationEntry(newDeviceId(), "org.example.sms", "New message", "Private text", 1_700_000_000_000L)))
        val sender = newDeviceId()
        val recipient = newDeviceId()
        val pair = newDeviceId()
        val serialized = DeviceJson.encodeToString(DeviceMessage.serializer(), message)
        val encrypted = DeviceCrypto.encrypt(secret, sender, recipient, pair, serialized, 1_700_000_000_000L)
        assertFalse(encrypted.body.contains("Private text"))
        val restored = DeviceJson.decodeFromString(DeviceMessage.serializer(),
            DeviceCrypto.decrypt(secret, encrypted, recipient, 1_700_000_000_000L))
        assertEquals(message, restored)
    }

    @Test fun `download preview and progress survive a wire round trip`() {
        val request = DownloadRequest("smdp.example", "matching", confirmationCode = "confirmation")
        val profile = ProfileInfo("123", ProfileState.DISABLED, "Travel", "", "Carrier", "A000", ProfileClass.OPERATIONAL, reminderAt = Instant.ofEpochMilli(1000))
        val message = DeviceMessage("result", requestId = newDeviceId(), snapshot = DeviceSnapshot(lpa = LpaRepositoryState(
            profiles = listOf(profile), operation = LpaOperation.Downloading(DownloadStage.CONFIRMING),
            pendingProfileDownload = ProfileDownloadPreview(profile, request),
        )))
        assertEquals(message, DeviceJson.decodeFromString(DeviceMessage.serializer(), DeviceJson.encodeToString(DeviceMessage.serializer(), message)))
    }

    @Test fun `operation results preserve unverified outcomes without retaining activation data`() {
        val result = DeviceMessage("result", done = true,
            outcome = OperationOutcome.Unverified(OperationFailure("Connection", "Read the card again")))
        val encoded = DeviceJson.encodeToString(DeviceMessage.serializer(), result)
        assertEquals(result, DeviceJson.decodeFromString(DeviceMessage.serializer(), encoded))
        assertFalse(encoded.contains("matchingId"))
    }

    @Test fun `delta command and snapshot flags decode safely from older wire peers`() {
        val legacyCommand = DeviceJson.decodeFromString(DeviceCommand.serializer(), """{"action":"TAGS","iccid":"123"}""")
        assertTrue(legacyCommand.knownImages.isEmpty())
        assertFalse(legacyCommand.omitHistory)
        assertFalse(legacyCommand.omitProfileIcons)

        val legacySnapshot = DeviceJson.decodeFromString(DeviceSnapshot.serializer(), "{}")
        assertTrue(legacySnapshot.artworkIncluded)
        assertTrue(legacySnapshot.historyIncluded)
        assertTrue(legacySnapshot.profileIconsIncluded)

        val legacyFrame = DeviceJson.decodeFromString(RelayFrame.serializer(), """{"type":"message"}""")
        assertFalse(legacyFrame.ephemeral)

        val deltaCommand = DeviceCommand(
            action = DeviceAction.PIN,
            readerId = "omapi:SIM1",
            eid = "89049032000000000000000000000001",
            iccid = "89010000000000000001",
            enabled = true,
            knownImages = setOf("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"),
            omitHistory = true,
            omitProfileIcons = true,
        )
        assertEquals(deltaCommand, DeviceJson.decodeFromString(DeviceCommand.serializer(),
            DeviceJson.encodeToString(DeviceCommand.serializer(), deltaCommand)))
    }

    @Test fun `lan endpoint sanitization allows only private RFC1918 IPv4 endpoints`() {
        val sanitized = LanPeerTransport.sanitizeEndpoints(listOf(
            "192.168.50.91:43210",
            "10.0.0.5:12345",
            "172.16.4.2:8080",
            "127.0.0.1:43210",
            "169.254.169.254:8080",
            "8.8.8.8:43210",
            "192.168.50.91:80",
            "192.168.50.91:43210",
            "not-an-ip:43210",
        ))
        assertEquals(listOf("192.168.50.91:43210", "10.0.0.5:12345", "172.16.4.2:8080"), sanitized)
    }
}
