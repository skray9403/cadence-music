package com.cadence.music.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.request.transformations
import coil3.size.Size
import coil3.toBitmap
import coil3.transform.Transformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Ported directly from Pear Music: builds the entire Now Playing backdrop as ONE image
 * with a truly progressive blur. The cover (center-cropped to [coverAspect]) continues
 * downward as a mirrored image, and every row gets its own blur radius — sharp near the
 * top, rising smoothly past the title, to heavy at the bottom. Zero visible bands.
 */
class ProgressiveArtTransformation(
    private val coverAspect: Float,
    private val blurFraction: Float = 0.085f,
    private val width: Int = 360,
    private val heightRatio: Float = 2.3f,
) : Transformation() {

    private val clampedBlur = blurFraction.coerceIn(0.015f, 0.24f)

    override val cacheKey: String = "apple-diffused-field-v10-$coverAspect-${(clampedBlur * 1000).roundToInt()}-$width-$heightRatio"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val src = if (input.config == Bitmap.Config.HARDWARE) {
            input.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            input
        }
        val w = width
        val coverH = (w / coverAspect).roundToInt()
        val h = (w * heightRatio).roundToInt()

        val srcAspect = src.width.toFloat() / src.height.coerceAtLeast(1)
        val (cw, ch) = if (srcAspect > coverAspect) {
            (src.height * coverAspect).roundToInt() to src.height
        } else {
            src.width to (src.width / coverAspect).roundToInt()
        }
        val cropW = cw.coerceIn(1, src.width)
        val cropH = ch.coerceIn(1, src.height)
        val crop = Bitmap.createBitmap(
            src,
            ((src.width - cropW) / 2).coerceAtLeast(0),
            ((src.height - cropH) / 2).coerceAtLeast(0),
            cropW,
            cropH,
        )
        val cover = Bitmap.createScaledBitmap(crop, w, coverH, true)
        val coverPx = IntArray(w * coverH)
        cover.getPixels(coverPx, 0, w, 0, 0, w, coverH)

        // Compute muted ambient dark tint from lower artwork for Pixel frosted-matte diffusion
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var count = 0L
        val sampleStart = (coverH * 0.45f).roundToInt()
        for (y in sampleStart until coverH step 3) {
            val o = y * w
            for (x in 0 until w step 3) {
                val c = coverPx[o + x]
                sumR += (c shr 16) and 0xFF
                sumG += (c shr 8) and 0xFF
                sumB += c and 0xFF
                count++
            }
        }
        val n = count.coerceAtLeast(1L)
        // Luminous artwork-matched frosted tint (keeps rich color pockets instead of flat dark grey)
        val matteR = (((sumR / n).toInt() * 0.48f) + 12f).roundToInt().coerceIn(14, 92)
        val matteG = (((sumG / n).toInt() * 0.48f) + 12f).roundToInt().coerceIn(14, 92)
        val matteB = (((sumB / n).toInt() * 0.48f) + 14f).roundToInt().coerceIn(16, 96)

        // True shape-free Apple-style diffused color field:
        // 1) Downscale cover to 24x24 so zero faces/edges survive
        // 2) Diffuse the 24x24 field with 3 box-blur passes
        // 3) Bilinear-upscale across the full backdrop height for creamy luminous color pockets
        val tinyW = 24
        val tinyH = 24
        val tiny = Bitmap.createScaledBitmap(crop, tinyW, tinyH, true)
        val tinyPx = IntArray(tinyW * tinyH)
        tiny.getPixels(tinyPx, 0, tinyW, 0, 0, tinyW, tinyH)
        val tr = IntArray(tinyW * tinyH) { (tinyPx[it] shr 16) and 0xFF }
        val tg = IntArray(tinyW * tinyH) { (tinyPx[it] shr 8) and 0xFF }
        val tb = IntArray(tinyW * tinyH) { tinyPx[it] and 0xFF }
        val tinyRad = IntArray(tinyH) { 4 }
        repeat(3) {
            for (ch2 in arrayOf(tr, tg, tb)) {
                blurRows(ch2, tinyW, tinyH, tinyRad)
                blurColumns(ch2, tinyW, tinyH, tinyRad)
            }
        }
        for (i in tinyPx.indices) {
            tinyPx[i] = (0xFF shl 24) or (tr[i] shl 16) or (tg[i] shl 8) or tb[i]
        }
        val fieldSmall = Bitmap.createBitmap(tinyPx, tinyW, tinyH, Bitmap.Config.ARGB_8888)
        val fieldFull = Bitmap.createScaledBitmap(fieldSmall, w, h, true)
        val fieldPx = IntArray(w * h)
        fieldFull.getPixels(fieldPx, 0, w, 0, 0, w, h)

        val out = IntArray(w * h)
        for (y in 0 until h) {
            val f = y.toFloat() / coverH
            // S-curve transition from crisp cover (above 0.52) into 100% shape-free color field (by 0.84)
            val fieldMix = smooth((f - 0.52f) / 0.32f)
            val veil = smooth((f - 0.54f) / 0.44f) * 0.22f
            val boost = 1f + smooth((f - 0.52f) / 0.42f) * 0.20f
            val o = y * w
            for (x in 0 until w) {
                val i = o + x
                val fc = fieldPx[i]
                val fr = (fc shr 16) and 0xFF
                val fg = (fc shr 8) and 0xFF
                val fb = fc and 0xFF

                val baseR: Float
                val baseG: Float
                val baseB: Float
                if (y < coverH && fieldMix < 0.999f) {
                    val cc = coverPx[i]
                    val cr0 = (cc shr 16) and 0xFF
                    val cg0 = (cc shr 8) and 0xFF
                    val cb0 = cc and 0xFF
                    val invM = 1f - fieldMix
                    baseR = cr0 * invM + fr * fieldMix
                    baseG = cg0 * invM + fg * fieldMix
                    baseB = cb0 * invM + fb * fieldMix
                } else {
                    baseR = fr.toFloat()
                    baseG = fg.toFloat()
                    baseB = fb.toFloat()
                }

                val avg = (baseR + baseG + baseB) / 3f
                val cr = (avg + (baseR - avg) * boost).coerceIn(0f, 255f)
                val cg = (avg + (baseG - avg) * boost).coerceIn(0f, 255f)
                val cb = (avg + (baseB - avg) * boost).coerceIn(0f, 255f)
                val invV = 1f - veil
                val rr = (cr * invV + matteR * veil).roundToInt().coerceIn(0, 255)
                val gg = (cg * invV + matteG * veil).roundToInt().coerceIn(0, 255)
                val bb = (cb * invV + matteB * veil).roundToInt().coerceIn(0, 255)
                out[i] = (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun smooth(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    private fun blurRows(ch: IntArray, w: Int, h: Int, radius: IntArray) {
        val prefix = IntArray(w + 1)
        for (y in 0 until h) {
            val rad = radius[y]
            if (rad <= 0) continue
            val o = y * w
            for (x in 0 until w) prefix[x + 1] = prefix[x] + ch[o + x]
            for (x in 0 until w) {
                val a = max(0, x - rad)
                val z = min(w, x + rad + 1)
                ch[o + x] = (prefix[z] - prefix[a]) / (z - a)
            }
        }
    }

    private fun blurColumns(ch: IntArray, w: Int, h: Int, radius: IntArray) {
        val prefix = IntArray(h + 1)
        val col = IntArray(h)
        for (x in 0 until w) {
            for (y in 0 until h) prefix[y + 1] = prefix[y] + ch[y * w + x]
            for (y in 0 until h) {
                val rad = radius[y]
                col[y] = if (rad <= 0) ch[y * w + x] else {
                    val a = max(0, y - rad)
                    val z = min(h, y + rad + 1)
                    (prefix[z] - prefix[a]) / (z - a)
                }
            }
            for (y in 0 until h) ch[y * w + x] = col[y]
        }
    }
}

/**
 * Ported directly from Pear Music: blurs a tiny copy (64px wide, 3-pass box blur) and
 * caches it. Scaled up with FilterQuality.High it renders like a full-screen gaussian blur
 * at zero per-frame cost.
 */
class SoftBlurTransformation(
    private val width: Int = 64,
    private val radius: Int = 4,
) : Transformation() {

    override val cacheKey: String = "pear-softblur-$width-$radius"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val w = width
        val h = max(1, input.height * w / max(1, input.width))
        val src = if (input.config == Bitmap.Config.HARDWARE) {
            input.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            input
        }
        val small = Bitmap.createScaledBitmap(src, w, h, true)
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        repeat(3) {
            boxBlur(px, w, h, radius, horizontal = true)
            boxBlur(px, w, h, radius, horizontal = false)
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(px, 0, w, 0, 0, w, h)
        return out
    }

    private fun boxBlur(px: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        val line = IntArray(len)
        val div = 2 * r + 1
        for (l in 0 until lines) {
            for (i in 0 until len) line[i] = px[if (horizontal) l * w + i else i * w + l]
            var ra = 0
            var rr = 0
            var rg = 0
            var rb = 0
            for (k in -r..r) {
                val c = line[k.coerceIn(0, len - 1)]
                ra += c ushr 24
                rr += (c shr 16) and 0xFF
                rg += (c shr 8) and 0xFF
                rb += c and 0xFF
            }
            for (i in 0 until len) {
                px[if (horizontal) l * w + i else i * w + l] =
                    ((ra / div) shl 24) or ((rr / div) shl 16) or ((rg / div) shl 8) or (rb / div)
                val out = line[(i - r).coerceIn(0, len - 1)]
                val inn = line[(i + r + 1).coerceIn(0, len - 1)]
                ra += (inn ushr 24) - (out ushr 24)
                rr += ((inn shr 16) and 0xFF) - ((out shr 16) and 0xFF)
                rg += ((inn shr 8) and 0xFF) - ((out shr 8) and 0xFF)
                rb += (inn and 0xFF) - (out and 0xFF)
            }
        }
    }
}

@Composable
fun PearBlurredImage(
    artUri: String?,
    paletteKey: String,
    modifier: Modifier = Modifier,
    layer: GraphicsLayerScope.() -> Unit = {},
) {
    val context = LocalContext.current
    val data: Any = artUri?.takeIf { it.isNotBlank() } ?: editorialCoverRes(paletteKey)
    val request = remember(data) {
        ImageRequest.Builder(context)
            .data(data)
            .size(226)
            .transformations(SoftBlurTransformation())
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        filterQuality = FilterQuality.High,
        modifier = modifier.graphicsLayer(layer),
    )
}

@Immutable
data class PearArtworkPalette(
    val top: Color,
    val bottom: Color,
    val tint: Color = Color.White,
)

private val DefaultPearPalette = PearArtworkPalette(
    top = Color(0xFF3A3A3C),
    bottom = Color(0xFF111113),
    tint = Color.White,
)

@Composable
fun rememberPearArtworkPalette(
    artUri: String?,
    paletteKey: String,
): PearArtworkPalette {
    val context = LocalContext.current
    val data: Any = artUri?.takeIf { it.isNotBlank() } ?: editorialCoverRes(paletteKey)
    var target by remember { mutableStateOf(DefaultPearPalette) }

    LaunchedEffect(data) {
        val bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(data)
                    .size(48)
                    .allowHardware(false)
                    .build()
                (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
            }.getOrNull()
        } ?: return@LaunchedEffect

        val extracted = withContext(Dispatchers.Default) {
            extractPaletteFromBitmap(bitmap)
        }
        target = extracted
    }

    val spec = tween<Color>(900)
    val top by animateColorAsState(target.top, spec, label = "pearTop")
    val bottom by animateColorAsState(target.bottom, spec, label = "pearBottom")
    val tint by animateColorAsState(target.tint, spec, label = "pearTint")
    return PearArtworkPalette(top = top, bottom = bottom, tint = tint)
}

private fun extractPaletteFromBitmap(bitmap: Bitmap): PearArtworkPalette {
    val small = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
    val px = IntArray(24 * 24)
    small.getPixels(px, 0, 24, 0, 0, 24, 24)

    var sumR = 0L
    var sumG = 0L
    var sumB = 0L
    var bestSatScore = -1f
    var vibrantInt = 0xFF3A3A3C.toInt()
    val hsv = FloatArray(3)

    for (c in px) {
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        sumR += r
        sumG += g
        sumB += b
        AndroidColor.RGBToHSV(r, g, b, hsv)
        val score = hsv[1] * (1f - kotlin.math.abs(hsv[2] - 0.55f))
        if (score > bestSatScore && hsv[2] > 0.15f) {
            bestSatScore = score
            vibrantInt = c
        }
    }

    val count = px.size.coerceAtLeast(1)
    val dominant = Color(
        red = (sumR / count).toInt(),
        green = (sumG / count).toInt(),
        blue = (sumB / count).toInt(),
    )
    val vibrant = Color(vibrantInt)

    return PearArtworkPalette(
        top = dominant.darkenTo(0.36f),
        bottom = dominant.darkenTo(0.10f),
        tint = lerp(vibrant, Color.White, 0.6f),
    )
}

private fun Color.darkenTo(maxLuminance: Float): Color {
    var c = this
    var i = 0
    while (c.luminance() > maxLuminance && i < 16) {
        c = lerp(c, Color.Black, 0.12f)
        i++
    }
    return c
}
