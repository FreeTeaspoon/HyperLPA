package app.hyperlpa.lpa.usb

import java.nio.ByteBuffer
import java.nio.ByteOrder

@Suppress("unused")
data class UsbCcidDescription(
    private val bMaxSlotIndex: Byte,
    private val bVoltageSupport: Byte,
    private val dwProtocols: Int,
    private val dwFeatures: Int,
    val dwDefaultClockKHz: Int = 0,
    val dwMaxDataRateBps: Int = 0,
) {
    companion object {
        private const val DESCRIPTOR_LENGTH = 0x36
        private const val DESCRIPTOR_TYPE = 0x21

        // dwFeatures Masks
        private const val FEATURE_AUTOMATIC_VOLTAGE = 0x00008
        private const val FEATURE_AUTOMATIC_PPS = 0x00080

        private const val FEATURE_EXCHANGE_LEVEL_TPDU = 0x10000
        private const val FEATURE_EXCHANGE_LEVEL_SHORT_APDU = 0x20000
        private const val FEATURE_EXCHANGE_LEVEL_EXTENDED_APDU = 0x40000

        // bVoltageSupport Masks
        private const val VOLTAGE_5V0: Byte = 1
        private const val VOLTAGE_3V0: Byte = 2
        private const val VOLTAGE_1V8: Byte = 4

        private const val SLOT_OFFSET = 4
        private const val DEFAULT_CLOCK_OFFSET = 10
        private const val MAX_DATA_RATE_OFFSET = 23
        private const val FEATURES_OFFSET = 40
        private const val MASK_T0_PROTO = 1
        private const val MASK_T1_PROTO = 2

        private val FI_TABLE = intArrayOf(
            372, 372, 558, 744, 1116, 1488, 1860, 0,
            0, 512, 768, 1024, 1536, 2048, 0, 0,
        )
        private val DI_TABLE = intArrayOf(
            0, 1, 2, 4, 8, 16, 32, 64,
            12, 20, 0, 0, 0, 0, 0, 0,
        )

        fun fromRawDescriptors(desc: ByteArray): UsbCcidDescription? {
            var offset = 0
            val buffer = ByteBuffer.wrap(desc).order(ByteOrder.LITTLE_ENDIAN)
            while (offset + 2 <= desc.size) {
                val length = desc[offset].toUByte().toInt()
                val type = desc[offset + 1].toUByte().toInt()
                if (length < 2 || offset + length > desc.size) return null
                if (type == DESCRIPTOR_TYPE && length >= DESCRIPTOR_LENGTH) {
                    return UsbCcidDescription(
                        bMaxSlotIndex = desc[offset + SLOT_OFFSET],
                        bVoltageSupport = desc[offset + SLOT_OFFSET + 1],
                        dwProtocols = buffer.getInt(offset + SLOT_OFFSET + 2),
                        dwFeatures = buffer.getInt(offset + FEATURES_OFFSET),
                        dwDefaultClockKHz = buffer.getInt(offset + DEFAULT_CLOCK_OFFSET),
                        dwMaxDataRateBps = buffer.getInt(offset + MAX_DATA_RATE_OFFSET),
                    )
                }
                offset += length
            }
            return null
        }

        internal fun selectPts1(
            atrTa1: Byte?,
            defaultClockKHz: Int,
            maxDataRateBps: Int,
        ): Byte {
            val ta1 = atrTa1?.toUByte()?.toInt() ?: return 0x11
            val fiIndex = (ta1 ushr 4) and 0x0F
            val diIndex = ta1 and 0x0F
            val fi = FI_TABLE[fiIndex]
            val di = DI_TABLE[diIndex]
            if (fi <= 0 || di <= 0) return 0x11
            if (defaultClockKHz <= 0 || maxDataRateBps <= 0) return ta1.toByte()

            val clockHz = defaultClockKHz.toLong() * 1000L
            val maxRate = maxDataRateBps.toLong()
            if (clockHz * di / fi <= maxRate) return ta1.toByte()

            // Step Di down to the fastest standard rate within the reader's ceiling.
            val fallbackDiOrder = intArrayOf(7, 6, 9, 5, 8, 4, 3, 2, 1)
            for (candidateDiIndex in fallbackDiOrder) {
                val candidateDi = DI_TABLE[candidateDiIndex]
                if (candidateDi < di && clockHz * candidateDi / fi <= maxRate) {
                    return ((fiIndex shl 4) or candidateDiIndex).toByte()
                }
            }
            return 0x11
        }
    }

    enum class Voltage(powerOnValue: Int, mask: Int) {
        // @formatter:off
        AUTO(0, 0),
        V50(1, VOLTAGE_5V0.toInt()),
        V30(2, VOLTAGE_3V0.toInt()),
        V18(3, VOLTAGE_1V8.toInt());
        // @formatter:on

        val powerOnValue = powerOnValue.toByte()
        val mask = mask.toByte()
    }

    private fun hasFeature(feature: Int) = (dwFeatures and feature) != 0

    val voltages: List<Voltage>
        get() {
            if (hasFeature(FEATURE_AUTOMATIC_VOLTAGE)) return listOf(Voltage.AUTO)
            return Voltage.entries.filter { (it.mask.toInt() and bVoltageSupport.toInt()) != 0 }
        }

    val hasAutomaticPps: Boolean
        get() = hasFeature(FEATURE_AUTOMATIC_PPS)

    val isTpduExchangeLevel: Boolean
        get() = hasFeature(FEATURE_EXCHANGE_LEVEL_TPDU) &&
            !hasFeature(FEATURE_EXCHANGE_LEVEL_SHORT_APDU) &&
            !hasFeature(FEATURE_EXCHANGE_LEVEL_EXTENDED_APDU)

    val hasT0Protocol: Boolean
        get() = (dwProtocols and MASK_T0_PROTO) != 0

    fun selectOptimalPts1(atrTa1: Byte?): Byte =
        selectPts1(atrTa1, dwDefaultClockKHz, dwMaxDataRateBps)
}
