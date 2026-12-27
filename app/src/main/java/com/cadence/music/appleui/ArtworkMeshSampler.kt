package com.cadence.music.appleui

import android.graphics.Bitmap
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure-Kotlin cover-art mesh backdrop sampler:
 * - Samples cover artwork into a 6x6 grid off-thread
 * - Anchors the bottom seam row and mirrors/rotates below the seam for seamless vertical continuity
 * - Runs a 3-pass box blur into a 96x96 bitmap drawn in a single bilinear pass
 * - Clamps CIE L* lightness so white typography stays legible on snow/bright covers
 * - Generates a one-time 64x64 anti-banding alpha-noise texture
 * - Provides pause-safe phase accumulation (zero jump on pause/resume)
 */
object ArtworkMeshSampler {
    const val GRID_SIZE: Int = 6
    const val OUTPUT_SIZE: Int = 96
    const val BLUR_RADIUS: Int = 9
    const val BLUR_PASSES: Int = 3
    const val NOISE_SIZE: Int = 64
    const val MAX_CIE_L_STAR: Double = 46.0
    const val MIN_CIE_L_STAR: Double = 10.0
    const val COLOR_BOOST: Double = 1.35

    fun rgbToCieLStar(r: Int, g: Int, b: Int): Double {
        val rl = srgbToLinear(r / 255.0)
        val gl = srgbToLinear(g / 255.0)
        val bl = srgbToLinear(b / 255.0)
        val y = 0.2126 * rl + 0.7152 * gl + 0.0722 * bl
        val f = if (y > 0.008856) y.pow(1.0 / 3.0) else (7.787 * y + 16.0 / 116.0)
        return (116.0 * f - 16.0).coerceIn(0.0, 100.0)
    }

    private fun srgbToLinear(c: Double): Double =
        if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

    fun clampPixelLightnessAndBoost(argb: Int): Int {
        val r0 = (argb ushr 16) and 0xFF
        val g0 = (argb ushr 8) and 0xFF
        val b0 = argb and 0xFF

        // Mild saturation boost around luma so covers feel vibrant like Apple Music
        val luma = 0.299 * r0 + 0.587 * g0 + 0.114 * b0
        var r = (luma + (r0 - luma) * COLOR_BOOST).coerceIn(0.0, 255.0)
        var g = (luma + (g0 - luma) * COLOR_BOOST).coerceIn(0.0, 255.0)
        var b = (luma + (b0 - luma) * COLOR_BOOST).coerceIn(0.0, 255.0)

        val lStar = rgbToCieLStar(r.roundToInt(), g.roundToInt(), b.roundToInt())
        val scale = when {
            lStar > MAX_CIE_L_STAR -> (MAX_CIE_L_STAR / max(lStar, 1.0)).pow(1.25)
            lStar < MIN_CIE_L_STAR && lStar > 0.5 -> (MIN_CIE_L_STAR / lStar).coerceAtMost(1.8)
            lStar <= 0.5 -> 1.0
            else -> 1.0
        }
        if (lStar <= 0.5) {
            r = 20.0; g = 22.0; b = 26.0
        } else {
            r = (r * scale).coerceIn(0.0, 255.0)
            g = (g * scale).coerceIn(0.0, 255.0)
            b = (b * scale).coerceIn(0.0, 255.0)
        }
        return (0xFF shl 24) or (r.roundToInt() shl 16) or (g.roundToInt() shl 8) or b.roundToInt()
    }

    fun sampleAndBlurMesh(
        sourcePixels: IntArray,
        srcWidth: Int,
        srcHeight: Int,
        outSize: Int = OUTPUT_SIZE,
    ): IntArray {
        require(srcWidth > 0 && srcHeight > 0 && sourcePixels.size >= srcWidth * srcHeight) {
            "Invalid source dimensions"
        }
        // 1. Sample 6x6 coarse grid
        val grid = IntArray(GRID_SIZE * GRID_SIZE)
        for (gy in 0 until GRID_SIZE) {
            val y0 = (gy * srcHeight) / GRID_SIZE
            val y1 = max(y0 + 1, ((gy + 1) * srcHeight) / GRID_SIZE)
            for (gx in 0 until GRID_SIZE) {
                val x0 = (gx * srcWidth) / GRID_SIZE
                val x1 = max(x0 + 1, ((gx + 1) * srcWidth) / GRID_SIZE)
                var rs = 0L; var gs = 0L; var bs = 0L; var count = 0L
                for (y in y0 until min(y1, srcHeight)) {
                    val row = y * srcWidth
                    for (x in x0 until min(x1, srcWidth)) {
                        val p = sourcePixels[row + x]
                        rs += (p ushr 16) and 0xFF
                        gs += (p ushr 8) and 0xFF
                        bs += p and 0xFF
                        count++
                    }
                }
                val c = max(count, 1L)
                val avg = (0xFF shl 24) or ((rs / c).toInt() shl 16) or ((gs / c).toInt() shl 8) or (bs / c).toInt()
                grid[gy * GRID_SIZE + gx] = clampPixelLightnessAndBoost(avg)
            }
        }

        // 2. Seam-row anchor: mirror & slightly rotate lower half from bottom seam row
        val mesh = IntArray(GRID_SIZE * GRID_SIZE)
        val seamRow = GRID_SIZE - 1
        for (gy in 0 until GRID_SIZE) {
            for (gx in 0 until GRID_SIZE) {
                val srcY = if (gy < GRID_SIZE / 2) gy * 2 else (seamRow - (gy - GRID_SIZE / 2)).coerceIn(0, seamRow)
                val srcX = if (gy >= GRID_SIZE / 2) (GRID_SIZE - 1 - gx) else gx
                mesh[gy * GRID_SIZE + gx] = grid[srcY * GRID_SIZE + srcX]
            }
        }

        // 3. Bilinear upscale to outSize x outSize
        val out = IntArray(outSize * outSize)
        for (y in 0 until outSize) {
            val fy = (y.toFloat() / max(outSize - 1, 1)) * (GRID_SIZE - 1)
            val y0 = fy.toInt().coerceIn(0, GRID_SIZE - 1)
            val y1 = (y0 + 1).coerceIn(0, GRID_SIZE - 1)
            val ty = fy - y0
            for (x in 0 until outSize) {
                val fx = (x.toFloat() / max(outSize - 1, 1)) * (GRID_SIZE - 1)
                val x0 = fx.toInt().coerceIn(0, GRID_SIZE - 1)
                val x1 = (x0 + 1).coerceIn(0, GRID_SIZE - 1)
                val tx = fx - x0
                out[y * outSize + x] = bilerp(
                    mesh[y0 * GRID_SIZE + x0],
                    mesh[y0 * GRID_SIZE + x1],
                    mesh[y1 * GRID_SIZE + x0],
                    mesh[y1 * GRID_SIZE + x1],
                    tx,
                    ty,
                )
            }
        }

        // 4. 3-pass separable box blur
        val temp = IntArray(outSize * outSize)
        repeat(BLUR_PASSES) {
            boxBlurHorizontal(out, temp, outSize, outSize, BLUR_RADIUS)
            boxBlurVertical(temp, out, outSize, outSize, BLUR_RADIUS)
        }
        return out
    }

    fun generateAntiBandingNoise(size: Int = NOISE_SIZE, seed: Long = 42L): IntArray {
        val rng = Random(seed)
        return IntArray(size * size) {
            val lum = rng.nextInt(256)
            val alpha = 7 // subtle ~2.7% alpha dither eliminates 8-bit gradient banding
            (alpha shl 24) or (lum shl 16) or (lum shl 8) or lum
        }
    }

    fun advancePhase(
        currentPhaseRad: Float,
        deltaNanos: Long,
        speedRadPerSec: Float = 0.22f,
        isActive: Boolean = true,
    ): Float {
        if (!isActive || deltaNanos <= 0L) return currentPhaseRad
        val clampedDeltaSec = (deltaNanos / 1_000_000_000.0).coerceIn(0.0, 0.1)
        val twoPi = (2.0 * PI).toFloat()
        val next = currentPhaseRad + (clampedDeltaSec * speedRadPerSec).toFloat()
        return ((next % twoPi) + twoPi) % twoPi
    }


    data class BackdropPalette(
        val topArgb: Int,
        val midArgb: Int,
        val bottomArgb: Int,
        val accentArgb: Int,
    )

    val DEFAULT_BACKDROP_PALETTE = BackdropPalette(
        topArgb = 0xFF2C2634.toInt(),
        midArgb = 0xFF221E28.toInt(),
        bottomArgb = 0xFF1A171F.toInt(),
        accentArgb = 0xFF42354C.toInt(),
    )

    /**
     * Pure-Kotlin port of Cadence Beta's ProgressiveArtTransformation chroma-weighted anchor math:
     * - Weights saturated mid-tone pixels heavily (chroma^2 * 3.5 + 0.04) so white/grey studio
     *   backgrounds and dark shadows never muddy the palette into grey-brown.
     * - Pulls low-chroma bands toward the dominant vibrant hue and applies 1.62x chroma boost
     *   with ceiling luminance control for crisp white typography.
     */
    fun extractChromaWeightedPalette(
        sourcePixels: IntArray,
        srcWidth: Int,
        srcHeight: Int,
    ): BackdropPalette {
        if (srcWidth <= 0 || srcHeight <= 0 || sourcePixels.size < srcWidth * srcHeight) {
            return DEFAULT_BACKDROP_PALETTE
        }

        var domR = 0f
        var domG = 0f
        var domB = 0f
        var domW = 0f

        var accentR = 0f
        var accentG = 0f
        var accentB = 0f
        var bestAccentScore = -1f

        val total = srcWidth * srcHeight
        val step = if (total > 1024) 3 else 1
        var i = 0
        while (i < total) {
            val c = sourcePixels[i]
            val r = ((c ushr 16) and 0xFF).toFloat()
            val g = ((c ushr 8) and 0xFF).toFloat()
            val b = (c and 0xFF).toFloat()
            val mx = maxOf(r, g, b)
            val mn = minOf(r, g, b)
            val chroma = (mx - mn) / 255f
            val lum = (mx + mn) * 0.5f / 255f
            val lumGate = if (lum in 0.14f..0.88f) 1f else 0.2f
            val weight = (chroma * chroma * 3.5f + 0.04f) * lumGate
            domR += r * weight
            domG += g * weight
            domB += b * weight
            domW += weight

            val accentScore = chroma * chroma * (if (lum in 0.20f..0.80f) 1.2f else 0.4f)
            if (accentScore > bestAccentScore) {
                bestAccentScore = accentScore
                accentR = r
                accentG = g
                accentB = b
            }
            i += step
        }

        val safeW = domW.coerceAtLeast(0.001f)
        val anchorR = (domR / safeW).coerceIn(24f, 220f)
        val anchorG = (domG / safeW).coerceIn(24f, 220f)
        val anchorB = (domB / safeW).coerceIn(24f, 220f)

        fun sampleBand(yStartFrac: Float, yEndFrac: Float, extraDarkScale: Float): Int {
            val y0 = (srcHeight * yStartFrac).toInt().coerceIn(0, srcHeight - 1)
            val y1 = (srcHeight * yEndFrac).toInt().coerceIn(y0 + 1, srcHeight)
            var br = 0f
            var bg = 0f
            var bb = 0f
            var bw = 0f
            for (y in y0 until y1) {
                val row = y * srcWidth
                for (x in 0 until srcWidth) {
                    val c = sourcePixels[row + x]
                    val r = ((c ushr 16) and 0xFF).toFloat()
                    val g = ((c ushr 8) and 0xFF).toFloat()
                    val b = (c and 0xFF).toFloat()
                    val mx = maxOf(r, g, b)
                    val mn = minOf(r, g, b)
                    val chroma = (mx - mn) / 255f
                    val lum = (mx + mn) * 0.5f / 255f
                    val w = (chroma * chroma * 2.4f + 0.08f) * (if (lum in 0.10f..0.90f) 1f else 0.25f)
                    br += r * w
                    bg += g * w
                    bb += b * w
                    bw += w
                }
            }
            val sw = bw.coerceAtLeast(0.001f)
            var r0 = br / sw
            var g0 = bg / sw
            var b0 = bb / sw
            val mx = maxOf(r0, g0, b0)
            val mn = minOf(r0, g0, b0)
            val chroma = (mx - mn) / 255f
            val pull = ((0.32f - chroma) * 1.45f).coerceIn(0.18f, 0.62f)
            r0 = r0 * (1f - pull) + anchorR * pull
            g0 = g0 * (1f - pull) + anchorG * pull
            b0 = b0 * (1f - pull) + anchorB * pull

            val avg = (r0 + g0 + b0) / 3f
            val sat = 1.62f
            val lumScale = when {
                avg > 175f -> 0.56f
                avg > 130f -> 0.72f
                else -> 0.84f
            } * extraDarkScale
            val nr = ((avg + (r0 - avg) * sat) * lumScale).roundToInt().coerceIn(18, 210)
            val ng = ((avg + (g0 - avg) * sat) * lumScale).roundToInt().coerceIn(18, 210)
            val nb = ((avg + (b0 - avg) * sat) * lumScale).roundToInt().coerceIn(18, 210)
            return (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
        }

        val topArgb = sampleBand(0.00f, 0.38f, 1.00f)
        val midArgb = sampleBand(0.30f, 0.72f, 0.96f)
        val bottomArgb = sampleBand(0.62f, 1.00f, 0.88f)

        val aAvg = (accentR + accentG + accentB) / 3f
        val aLumScale = if (aAvg > 170f) 0.68f else 0.90f
        val ar = ((aAvg + (accentR - aAvg) * 1.45f) * aLumScale).roundToInt().coerceIn(28, 224)
        val ag = ((aAvg + (accentG - aAvg) * 1.45f) * aLumScale).roundToInt().coerceIn(28, 224)
        val ab = ((aAvg + (accentB - aAvg) * 1.45f) * aLumScale).roundToInt().coerceIn(28, 224)
        val accentArgb = if (bestAccentScore > 0.02f) {
            (0xFF shl 24) or (ar shl 16) or (ag shl 8) or ab
        } else {
            midArgb
        }

        return BackdropPalette(
            topArgb = topArgb,
            midArgb = midArgb,
            bottomArgb = bottomArgb,
            accentArgb = accentArgb,
        )
    }

    fun extractChromaWeightedPalette(source: Bitmap): BackdropPalette {
        val safeSrc = if (source.config == Bitmap.Config.HARDWARE) {
            source.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            source
        }
        val small = Bitmap.createScaledBitmap(safeSrc, 48, 48, true)
        val pixels = IntArray(48 * 48)
        small.getPixels(pixels, 0, 48, 0, 0, 48, 48)
        if (small !== safeSrc) small.recycle()
        if (safeSrc !== source) safeSrc.recycle()
        return extractChromaWeightedPalette(pixels, 48, 48)
    }

    fun buildBlurredMeshBitmap(source: Bitmap): Bitmap {
        val small = Bitmap.createScaledBitmap(source, 48, 48, true)
        val pixels = IntArray(48 * 48)
        small.getPixels(pixels, 0, 48, 0, 0, 48, 48)
        if (small !== source) small.recycle()
        val blurred = sampleAndBlurMesh(pixels, 48, 48, OUTPUT_SIZE)
        return Bitmap.createBitmap(blurred, OUTPUT_SIZE, OUTPUT_SIZE, Bitmap.Config.ARGB_8888)
    }

    fun buildNoiseBitmap(): Bitmap {
        val noise = generateAntiBandingNoise(NOISE_SIZE)
        return Bitmap.createBitmap(noise, NOISE_SIZE, NOISE_SIZE, Bitmap.Config.ARGB_8888)
    }

    private fun bilerp(c00: Int, c10: Int, c01: Int, c11: Int, tx: Float, ty: Float): Int {
        fun ch(shift: Int): Int {
            val a = ((c00 ushr shift) and 0xFF) * (1f - tx) + ((c10 ushr shift) and 0xFF) * tx
            val b = ((c01 ushr shift) and 0xFF) * (1f - tx) + ((c11 ushr shift) and 0xFF) * tx
            return (a * (1f - ty) + b * ty).roundToInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun boxBlurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val diam = 2 * r + 1
        for (y in 0 until h) {
            val row = y * w
            var rs = 0; var gs = 0; var bs = 0
            for (k in -r..r) {
                val p = src[row + k.coerceIn(0, w - 1)]
                rs += (p ushr 16) and 0xFF
                gs += (p ushr 8) and 0xFF
                bs += p and 0xFF
            }
            for (x in 0 until w) {
                dst[row + x] = (0xFF shl 24) or ((rs / diam) shl 16) or ((gs / diam) shl 8) or (bs / diam)
                val pOut = src[row + (x - r).coerceIn(0, w - 1)]
                val pIn = src[row + (x + r + 1).coerceIn(0, w - 1)]
                rs += ((pIn ushr 16) and 0xFF) - ((pOut ushr 16) and 0xFF)
                gs += ((pIn ushr 8) and 0xFF) - ((pOut ushr 8) and 0xFF)
                bs += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val diam = 2 * r + 1
        for (x in 0 until w) {
            var rs = 0; var gs = 0; var bs = 0
            for (k in -r..r) {
                val p = src[k.coerceIn(0, h - 1) * w + x]
                rs += (p ushr 16) and 0xFF
                gs += (p ushr 8) and 0xFF
                bs += p and 0xFF
            }
            for (y in 0 until h) {
                dst[y * w + x] = (0xFF shl 24) or ((rs / diam) shl 16) or ((gs / diam) shl 8) or (bs / diam)
                val pOut = src[(y - r).coerceIn(0, h - 1) * w + x]
                val pIn = src[(y + r + 1).coerceIn(0, h - 1) * w + x]
                rs += ((pIn ushr 16) and 0xFF) - ((pOut ushr 16) and 0xFF)
                gs += ((pIn ushr 8) and 0xFF) - ((pOut ushr 8) and 0xFF)
                bs += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }
    }
}
