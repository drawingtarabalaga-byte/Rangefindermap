package com.example.ai

import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class LocalEnhancePreset(
    val label: String,
    val detailAmount: Float,
    val clarityAmount: Float,
    val contrastStrength: Float,
    val vibranceBoost: Float,
    val denoiseStrength: Float,
) {
    NATURAL(
        label = "Natural",
        detailAmount = 0.75f,
        clarityAmount = 0.30f,
        contrastStrength = 0.28f,
        vibranceBoost = 0.14f,
        denoiseStrength = 0.35f,
    ),
    SHARP(
        label = "Tajam",
        detailAmount = 1.25f,
        clarityAmount = 0.52f,
        contrastStrength = 0.42f,
        vibranceBoost = 0.22f,
        denoiseStrength = 0.45f,
    ),
    EXTRA(
        label = "Ekstra",
        detailAmount = 1.85f,
        clarityAmount = 0.75f,
        contrastStrength = 0.58f,
        vibranceBoost = 0.30f,
        denoiseStrength = 0.50f,
    ),
}

/**
 * Pure on-device computational enhancement for satellite and 3D map screenshots.
 *
 * Preserves 100% of true object geometry and coordinates (never hallucinates buildings or roads)
 * with zero internet dependency, zero quota, and zero API cost.
 */
object LocalMapEnhancer {

    suspend fun enhance(
        source: Bitmap,
        preset: LocalEnhancePreset,
        isCartoonMode: Boolean,
        isSatellite3dMode: Boolean,
    ): Bitmap = withContext(Dispatchers.Default) {
        val working = if (source.config == Bitmap.Config.ARGB_8888) {
            source
        } else {
            source.copy(Bitmap.Config.ARGB_8888, false)
        }

        val w = working.width
        val h = working.height
        if (w < 4 || h < 4) return@withContext working

        val count = w * h
        val pixels = IntArray(count)
        working.getPixels(pixels, 0, w, 0, 0, w, h)
        if (working !== source) {
            working.recycle()
        }

        val rArr = FloatArray(count)
        val gArr = FloatArray(count)
        val bArr = FloatArray(count)
        val lum = FloatArray(count)

        for (i in 0 until count) {
            val c = pixels[i]
            val r = ((c ushr 16) and 0xFF).toFloat()
            val g = ((c ushr 8) and 0xFF).toFloat()
            val b = (c and 0xFF).toFloat()
            rArr[i] = r
            gArr[i] = g
            bArr[i] = b
            lum[i] = 0.299f * r + 0.587f * g + 0.114f * b
        }

        // 1. Auto-dehaze / robust percentile stretch (1%–99% luminance) so hazy satellite views pop
        val histogram = IntArray(256)
        for (i in 0 until count) {
            histogram[lum[i].roundToInt().coerceIn(0, 255)]++
        }
        val lowTarget = (count * if (isCartoonMode) 0.004f else 0.012f).roundToInt()
        val highTarget = (count * if (isCartoonMode) 0.996f else 0.990f).roundToInt()
        var acc = 0
        var pLow = 0f
        var pHigh = 255f
        for (v in 0..255) {
            acc += histogram[v]
            if (acc >= lowTarget) {
                pLow = v.toFloat()
                break
            }
        }
        acc = 0
        for (v in 0..255) {
            acc += histogram[v]
            if (acc >= highTarget) {
                pHigh = v.toFloat()
                break
            }
        }
        val stretchRange = (pHigh - pLow).coerceAtLeast(36f)
        val dehazeMix = when {
            isCartoonMode -> preset.contrastStrength * 0.45f
            isSatellite3dMode -> preset.contrastStrength * 0.85f
            else -> preset.contrastStrength
        }

        // 2. Mild edge-preserving luminance denoise (fast 3x3 range-weighted filter)
        val denoisedLum = FloatArray(count)
        val rangeSigmaInv = 1f / (2f * 20f * 20f)
        val denoiseMix = preset.denoiseStrength * if (isCartoonMode) 1.0f else 0.7f
        for (y in 0 until h) {
            val yOff = y * w
            val yUp = max(0, y - 1) * w
            val yDn = min(h - 1, y + 1) * w
            for (x in 0 until w) {
                val idx = yOff + x
                val center = lum[idx]
                val xL = max(0, x - 1)
                val xR = min(w - 1, x + 1)

                var wSum = 2.0f
                var vSum = center * 2.0f

                val n0 = lum[yOff + xL]
                val n1 = lum[yOff + xR]
                val n2 = lum[yUp + x]
                val n3 = lum[yDn + x]

                val d0 = n0 - center; val wt0 = exp(-(d0 * d0) * rangeSigmaInv)
                val d1 = n1 - center; val wt1 = exp(-(d1 * d1) * rangeSigmaInv)
                val d2 = n2 - center; val wt2 = exp(-(d2 * d2) * rangeSigmaInv)
                val d3 = n3 - center; val wt3 = exp(-(d3 * d3) * rangeSigmaInv)

                wSum += wt0 + wt1 + wt2 + wt3
                vSum += n0 * wt0 + n1 * wt1 + n2 * wt2 + n3 * wt3

                val smooth = vSum / wSum
                denoisedLum[idx] = center + (smooth - center) * denoiseMix
            }
        }

        // 3. Multi-scale box blurs on luminance for fine sharpening + mid-scale clarity
        val fineBlur = boxBlurSeparable(denoisedLum, w, h, radius = 1)
        val midBlur = boxBlurSeparable(denoisedLum, w, h, radius = 5)

        // 4. Local shadow lift & S-curve contrast LUT blended with percentile dehaze
        val toneLut = FloatArray(256)
        val gamma = when {
            isCartoonMode -> 0.96f
            isSatellite3dMode -> 0.90f
            else -> 0.88f
        }
        val contrastGain = 1.0f + preset.contrastStrength * if (isCartoonMode) 0.16f else 0.24f
        for (i in 0..255) {
            val raw = i.toFloat()
            val stretched = ((raw - pLow) / stretchRange * 255f).coerceIn(0f, 255f)
            val dehazed = raw + (stretched - raw) * dehazeMix
            // Gentle shadow lift so dark trees & shaded alleys stay legible
            val lifted = (dehazed / 255f).coerceIn(0f, 1f)
            val gammaVal = Math.pow(lifted.toDouble(), gamma.toDouble()).toFloat() * 255f
            // Subtle midtone S-curve contrast around 128
            val curved = ((gammaVal - 128f) * contrastGain + 128f).coerceIn(0f, 255f)
            toneLut[i] = curved
        }

        // 5. Recombine luminance detail, halo-suppressed sharpening, clarity & adaptive vibrance
        val detailAmt = preset.detailAmount * if (isCartoonMode) 0.90f else 1.05f
        val clarityAmt = preset.clarityAmount * if (isCartoonMode) 0.72f else 1.0f
        val maxHalo = when (preset) {
            LocalEnhancePreset.NATURAL -> 26f
            LocalEnhancePreset.SHARP -> 38f
            LocalEnhancePreset.EXTRA -> 52f
        }
        val vibranceAmt = preset.vibranceBoost * when {
            isCartoonMode -> 0.85f
            isSatellite3dMode -> 1.05f
            else -> 1.0f
        }

        val outPixels = IntArray(count)
        for (i in 0 until count) {
            val origL = lum[i]
            val smoothL = denoisedLum[i]

            // Tone-mapped target luminance
            val baseTone = toneLut[smoothL.roundToInt().coerceIn(0, 255)]

            // Fine-scale edge detail (unsharp mask with soft halo clamp)
            val rawFine = (origL - fineBlur[i]) * detailAmt
            val fine = rawFine.coerceIn(-maxHalo, maxHalo)

            // Mid-scale local clarity (architectural micro-contrast)
            val rawClarity = (smoothL - midBlur[i]) * clarityAmt
            val clarity = rawClarity.coerceIn(-maxHalo * 0.7f, maxHalo * 0.7f)

            val targetL = (baseTone + fine + clarity).coerceIn(0f, 255f)
            val lDelta = targetL - origL

            // Preserve original hue while applying crisp luminance delta
            var r = rArr[i] + lDelta
            var g = gArr[i] + lDelta
            var b = bArr[i] + lDelta

            // Adaptive vibrance: boosts muted satellite greens/blues more than already-saturated pixels
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val sat = if (maxC > 1f) (maxC - minC) / maxC else 0f
            val avg = (r + g + b) / 3f
            val vibScale = 1f + vibranceAmt * (1f - sat.coerceIn(0f, 1f))
            r = avg + (r - avg) * vibScale
            g = avg + (g - avg) * vibScale
            b = avg + (b - avg) * vibScale

            // Mild chroma noise cleanup on very flat low-detail pixels (prevents color speckles)
            val edgeMag = abs(origL - fineBlur[i])
            if (edgeMag < 4f && denoiseMix > 0.1f) {
                val desat = 0.04f * denoiseMix
                val lNow = 0.299f * r + 0.587f * g + 0.114f * b
                r += (lNow - r) * desat
                g += (lNow - g) * desat
                b += (lNow - b) * desat
            }

            val ri = r.roundToInt().coerceIn(0, 255)
            val gi = g.roundToInt().coerceIn(0, 255)
            val bi = b.roundToInt().coerceIn(0, 255)
            outPixels[i] = (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
        }

        Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * Fast O(N) sliding-window separable box blur (two-pass horizontal + vertical).
     */
    private fun boxBlurSeparable(
        src: FloatArray,
        w: Int,
        h: Int,
        radius: Int,
    ): FloatArray {
        val temp = FloatArray(w * h)
        val dst = FloatArray(w * h)
        val div = (radius * 2 + 1).toFloat()

        // Horizontal pass
        for (y in 0 until h) {
            val rowOff = y * w
            var sum = 0f
            for (dx in -radius..radius) {
                sum += src[rowOff + dx.coerceIn(0, w - 1)]
            }
            for (x in 0 until w) {
                temp[rowOff + x] = sum / div
                val removeX = (x - radius).coerceIn(0, w - 1)
                val addX = (x + radius + 1).coerceIn(0, w - 1)
                sum += src[rowOff + addX] - src[rowOff + removeX]
            }
        }

        // Vertical pass
        for (x in 0 until w) {
            var sum = 0f
            for (dy in -radius..radius) {
                sum += temp[dy.coerceIn(0, h - 1) * w + x]
            }
            for (y in 0 until h) {
                dst[y * w + x] = sum / div
                val removeY = (y - radius).coerceIn(0, h - 1)
                val addY = (y + radius + 1).coerceIn(0, h - 1)
                sum += temp[addY * w + x] - temp[removeY * w + x]
            }
        }

        return dst
    }
}
