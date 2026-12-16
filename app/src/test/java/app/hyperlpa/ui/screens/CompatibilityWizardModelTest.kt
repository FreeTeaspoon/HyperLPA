package app.hyperlpa.ui.screens

import app.hyperlpa.data.LpaRepositoryState
import app.hyperlpa.domain.model.EuiccInfo
import app.hyperlpa.domain.model.ReaderInfo
import app.hyperlpa.domain.model.ReaderKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatibilityWizardModelTest {
    @Test
    fun buildsReadyVerdictAndSortsEuiccReadersFirst() {
        val unavailable = ReaderInfo(
            id = "sim2",
            name = "SIM2",
            kind = ReaderKind.OMAPI,
            available = false,
            detail = "No SIM card detected",
        )
        val usb = ReaderInfo(
            id = "usb",
            name = "USB reader",
            kind = ReaderKind.USB_CCID,
            available = true,
        )
        val sim1 = ReaderInfo(
            id = "sim1",
            name = "SIM1",
            kind = ReaderKind.OMAPI,
            available = true,
        )
        val snapshot = buildCompatibilitySnapshot(
            LpaRepositoryState(
                initialized = true,
                readers = listOf(unavailable, usb, sim1),
                selectedReaderId = sim1.id,
                euiccInfo = EuiccInfo(eid = "89049032000000000000000000000000"),
            ),
        )

        assertEquals(CompatibilityVerdict.READY, snapshot.verdict)
        assertEquals(2, snapshot.availableCount)
        assertEquals(1, snapshot.euiccCount)
        assertEquals(listOf("SIM1", "USB reader", "SIM2"), snapshot.readers.map { it.name })
        assertTrue(snapshot.readers[0].hasEuicc)
        assertFalse(snapshot.readers[1].hasEuicc)
        assertFalse(snapshot.readers[2].available)
    }

    @Test
    fun buildsPartialAndNoneVerdictsAccurately() {
        val usbOnly = buildCompatibilitySnapshot(
            LpaRepositoryState(
                initialized = true,
                readers = listOf(ReaderInfo(id = "usb", name = "USB reader", kind = ReaderKind.USB_CCID)),
            ),
        )
        assertEquals(CompatibilityVerdict.NO_EUICC, usbOnly.verdict)
        assertEquals(1, usbOnly.availableCount)
        assertEquals(0, usbOnly.euiccCount)

        val unavailableSlotOnly = buildCompatibilitySnapshot(
            LpaRepositoryState(
                initialized = true,
                readers = listOf(
                    ReaderInfo(
                        id = "sim1",
                        name = "SIM1",
                        kind = ReaderKind.OMAPI,
                        available = false,
                    ),
                ),
            ),
        )
        assertEquals(CompatibilityVerdict.NONE, unavailableSlotOnly.verdict)
        assertEquals(0, unavailableSlotOnly.availableCount)
        assertEquals(0, unavailableSlotOnly.euiccCount)
    }

    @Test
    fun formatsDeviceModelWithoutDuplicateBrandPrefix() {
        assertEquals("Xiaomi 2510DRK44C", formatDeviceModel("xiaomi", "2510DRK44C"))
        assertEquals("Google Pixel 9", formatDeviceModel("google", "Pixel 9"))
        assertEquals("OnePlus CPH2581", formatDeviceModel("OnePlus", "CPH2581"))
        assertEquals("REDMI K90", formatDeviceModel("REDMI", "REDMI K90"))
        assertEquals("Pixel 9", formatDeviceModel("google", "Google Pixel 9").removePrefix("Google "))
        assertEquals("Google Pixel 9", formatDeviceModel("google", "Google Pixel 9"))
        assertEquals("Xiaomi", formatDeviceModel("xiaomi", ""))
        assertEquals("2510DRK44C", formatDeviceModel("", "2510DRK44C"))
    }

    @Test
    fun buildsPlainRedactedCompatibilityReport() {
        val report = buildCompatibilityReport(
            verdictLabel = "Ready for eSIM profiles",
            readerSummaries = listOf("SIM1 (Secure Element (OMAPI), eUICC ready)"),
            hardwareEntries = listOf(
                CompatibilityHardwareEntry(
                    title = "Secure Element (OMAPI)",
                    summary = "Supported",
                    tone = CompatibilityCheckTone.READY,
                    statusDescription = "Supported",
                ),
            ),
            device = CompatibilityDeviceInfo(
                model = "Xiaomi 2510DRK44C",
                device = "k90",
                androidVersion = "16 (API 36)",
                appVersion = "0.1.7 (8)",
            ),
        )

        assertTrue(report.contains("HyperLPA 0.1.7 (8)"))
        assertTrue(report.contains("Status: Ready for eSIM profiles"))
        assertTrue(report.contains("Model: Xiaomi 2510DRK44C"))
        assertTrue(report.contains("Device: k90"))
        assertTrue(report.contains("Android: 16 (API 36)"))
        assertTrue(report.contains("- SIM1 (Secure Element (OMAPI), eUICC ready)"))
        assertTrue(report.contains("- Secure Element (OMAPI): Supported"))
        assertFalse(report.contains("·"))
    }
}
