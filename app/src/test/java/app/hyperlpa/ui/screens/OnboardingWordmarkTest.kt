package app.hyperlpa.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt
import kotlin.math.sqrt

class OnboardingWordmarkTest {

    @Test
    fun inwardUdfMatchesEuclideanDistanceNormalizedOver26Px() {
        val width = 40
        val height = 40
        val alpha = ByteArray(width * height)
        // Filled 20x20 square at [10..29, 10..29].
        for (y in 10..29) {
            for (x in 10..29) {
                alpha[y * width + x] = 0xFF.toByte()
            }
        }

        val udf = computeInwardUdf(alpha, width, height, maxDistancePx = 26f)
        fun at(x: Int, y: Int): Int = udf[y * width + x].toInt() and 0xFF

        // Exterior pixels stay 0.
        assertEquals(0, at(9, 15))
        assertEquals(0, at(0, 0))
        // Pixels 1 px inside the border have Euclidean distance 1 -> round(255 / 26) = 10.
        assertEquals((1f * 255f / 26f).roundToInt(), at(10, 20))
        assertEquals((1f * 255f / 26f).roundToInt(), at(29, 20))
        // Corner pixel (10, 10) is 1 px from (9, 10) and (10, 9), so distance is 1.
        assertEquals((1f * 255f / 26f).roundToInt(), at(10, 10))
        // Diagonal interior pixel (13, 13) is 4 px from nearest edge (x=9 or y=9), so distance is 4.
        assertEquals((4f * 255f / 26f).roundToInt(), at(13, 13))
        // Deepest center pixel (19, 19) is 10 px from nearest edge -> round(10 * 255 / 26) = 98.
        assertEquals((10f * 255f / 26f).roundToInt(), at(19, 19))
    }

    @Test
    fun inwardUdfMeasuresTrueDiagonalDistanceToConcaveNotch() {
        val width = 30
        val height = 30
        val alpha = ByteArray(width * height) { 0xFF.toByte() }
        // Single exterior hole at (15, 15).
        alpha[15 * width + 15] = 0

        val udf = computeInwardUdf(alpha, width, height, maxDistancePx = 26f)
        fun at(x: Int, y: Int): Int = udf[y * width + x].toInt() and 0xFF

        assertEquals(0, at(15, 15))
        // (18, 19) is at offset (3, 4) -> exact Euclidean distance = 5.
        val expected = (sqrt(3f * 3f + 4f * 4f) * 255f / 26f).roundToInt()
        assertEquals(expected, at(18, 19))
        // Monotonically increases moving away from the hole.
        assertTrue(at(16, 15) < at(17, 15))
        assertTrue(at(17, 15) < at(18, 15))
    }
}
