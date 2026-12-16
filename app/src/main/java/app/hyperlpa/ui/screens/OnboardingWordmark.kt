package app.hyperlpa.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal class OnboardingWordmarkTextures(
    val logo: ImageBitmap,
    val udf: ImageBitmap,
    val widthDpPhone: Float,
    val widthDpTablet: Float,
)

/**
 * Renders the app wordmark with the device's Medium sans-serif typeface (MiSans on HyperOS)
 * at 3x resolution and computes its inward Euclidean Distance Field matching HyperOS's 26 px
 * UDF normalization for [com.haooz.chedule.ui.activities.oobe.HyperOSWelcomeBackdrop].
 */
internal object OnboardingWordmarkCache {
    private const val REFERENCE_SCALE = 3f
    private const val TEXT_SIZE_PX = 136f
    private const val PADDING_PX = 24
    private const val UDF_RANGE_PX = 26f
    private const val TABLET_SCALE = 380f / 330f

    private var cachedText: String? = null
    private var cachedTextures: OnboardingWordmarkTextures? = null

    fun obtain(text: String): OnboardingWordmarkTextures {
        synchronized(this) {
            if (cachedText == text) cachedTextures?.let { return it }
            val built = buildWordmarkTextures(text)
            cachedText = text
            cachedTextures = built
            return built
        }
    }

    private fun buildWordmarkTextures(text: String): OnboardingWordmarkTextures {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = Color.WHITE
            textSize = TEXT_SIZE_PX
            letterSpacing = -0.02f
            typeface = Typeface.create(Typeface.SANS_SERIF, 500, false)
        }
        val bounds = Rect()
        paint.getTextBounds(text, 0, text.length, bounds)
        val measured = ceil(paint.measureText(text)).toInt()
        val contentWidth = maxOf(bounds.width(), measured).coerceAtLeast(1)
        val contentHeight = bounds.height().coerceAtLeast(1)
        val width = contentWidth + PADDING_PX * 2
        val height = contentHeight + PADDING_PX * 2

        val logoBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(logoBitmap).apply {
            val drawX = PADDING_PX - bounds.left.toFloat()
            val drawY = PADDING_PX - bounds.top.toFloat()
            drawText(text, drawX, drawY, paint)
        }

        val pixels = IntArray(width * height)
        logoBitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val alphas = ByteArray(pixels.size) { i -> ((pixels[i] ushr 24) and 0xFF).toByte() }
        val udfBytes = computeInwardUdf(alphas, width, height, UDF_RANGE_PX)
        val udfPixels = IntArray(pixels.size) { i ->
            val v = udfBytes[i].toInt() and 0xFF
            val a = alphas[i].toInt() and 0xFF
            (a shl 24) or (v shl 16) or (v shl 8) or v
        }
        val udfBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(udfPixels, 0, width, 0, 0, width, height)
        }

        val widthDpPhone = width / REFERENCE_SCALE
        return OnboardingWordmarkTextures(
            logo = logoBitmap.asImageBitmap().apply { prepareToDraw() },
            udf = udfBitmap.asImageBitmap().apply { prepareToDraw() },
            widthDpPhone = widthDpPhone,
            widthDpTablet = widthDpPhone * TABLET_SCALE,
        )
    }
}

/**
 * Exact two-pass Felzenszwalb-Huttenlocher 2D Euclidean Distance Transform computing inward
 * distance from the glyph boundary (alpha < 128), normalized into [0, 255] over [maxDistancePx].
 */
internal fun computeInwardUdf(
    alphaMask: ByteArray,
    width: Int,
    height: Int,
    maxDistancePx: Float = 26f,
): ByteArray {
    val size = width * height
    val result = ByteArray(size)
    if (width <= 0 || height <= 0 || alphaMask.size < size) return result

    val inf = 1e12f
    val colDistSq = FloatArray(size)
    val maxDim = maxOf(width, height)
    val f = FloatArray(maxDim)
    val d = FloatArray(maxDim)
    val v = IntArray(maxDim)
    val z = FloatArray(maxDim + 1)

    // Pass 1: exact 1D squared distance transform along each column.
    for (x in 0 until width) {
        for (y in 0 until height) {
            val a = alphaMask[y * width + x].toInt() and 0xFF
            f[y] = if (a < 128) 0f else inf
        }
        distanceTransform1d(f, d, v, z, height)
        for (y in 0 until height) {
            colDistSq[y * width + x] = d[y]
        }
    }

    // Pass 2: exact 1D squared distance transform along each row.
    val invRange = 255f / maxDistancePx.coerceAtLeast(1f)
    for (y in 0 until height) {
        val rowOffset = y * width
        for (x in 0 until width) {
            f[x] = colDistSq[rowOffset + x]
        }
        distanceTransform1d(f, d, v, z, width)
        for (x in 0 until width) {
            val idx = rowOffset + x
            val distSq = d[x]
            if (distSq <= 0f || distSq >= inf * 0.5f) {
                result[idx] = 0
            } else {
                val dist = sqrt(distSq)
                result[idx] = min(255, (dist * invRange).roundToInt()).coerceAtLeast(0).toByte()
            }
        }
    }
    return result
}

private fun distanceTransform1d(
    f: FloatArray,
    d: FloatArray,
    v: IntArray,
    z: FloatArray,
    n: Int,
) {
    var k = -1
    for (q in 0 until n) {
        val fq = f[q]
        if (fq >= 1e11f) continue
        if (k < 0) {
            k = 0
            v[0] = q
            z[0] = Float.NEGATIVE_INFINITY
            z[1] = Float.POSITIVE_INFINITY
            continue
        }
        var s = intersection(f, q, v[k])
        while (k > 0 && s <= z[k]) {
            k--
            s = intersection(f, q, v[k])
        }
        k++
        v[k] = q
        z[k] = s
        z[k + 1] = Float.POSITIVE_INFINITY
    }
    if (k < 0) {
        for (q in 0 until n) d[q] = 1e12f
        return
    }
    var hull = 0
    for (q in 0 until n) {
        while (z[hull + 1] < q) hull++
        val dx = q - v[hull]
        d[q] = dx * dx + f[v[hull]]
    }
}

private fun intersection(f: FloatArray, q: Int, r: Int): Float =
    ((f[q] + q * q) - (f[r] + r * r)) / (2f * (q - r))
