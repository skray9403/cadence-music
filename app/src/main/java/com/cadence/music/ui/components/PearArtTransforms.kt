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

    override val cacheKey: String = "apple-luminous-mesh-v13-$coverAspect-${(clampedBlur * 1000).roundToInt()}-$width-$heightRatio"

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

        // Apple Music-style luminous chromatic mesh:
        // 1) Extract dominant saturated chromatic anchor so dark shadows/coats never muddy into grey-brown
        // 2) Downscale to a silky 5x5 color mesh, boost chroma (1.62x), and lift muddy dark cells toward the dominant hue
        // 3) Smoothly diffuse & bilinearly upscale across the full backdrop height
        var domR = 0f
        var domG = 0f
        var domB = 0f
        var domW = 0f
        for (i in coverPx.indices step 7) {
            val c = coverPx[i]
            val r = ((c shr 16) and 0xFF).toFloat()
            val g = ((c shr 8) and 0xFF).toFloat()
            val b = (c and 0xFF).toFloat()
            val mx = maxOf(r, g, b)
            val mn = minOf(r, g, b)
            val chroma = (mx - mn) / 255f
            val lum = (mx + mn) * 0.5f / 255f
            // Prefer richly saturated mid-tone pixels (skip pure black/white)
            val weight = (chroma * chroma * 3.5f + 0.04f) * (if (lum in 0.14f..0.88f) 1f else 0.2f)
            domR += r * weight
            domG += g * weight
            domB += b * weight
            domW += weight
        }
        val safeW = domW.coerceAtLeast(0.001f)
        val anchorR = (domR / safeW).coerceIn(24f, 220f)
        val anchorG = (domG / safeW).coerceIn(24f, 220f)
        val anchorB = (domB / safeW).coerceIn(24f, 220f)

        val tinyW = 5
        val tinyH = 5
        val tiny = Bitmap.createScaledBitmap(crop, tinyW, tinyH, true)
        val tinyPx = IntArray(tinyW * tinyH)
        tiny.getPixels(tinyPx, 0, tinyW, 0, 0, tinyW, tinyH)
        val tr = IntArray(tinyW * tinyH)
        val tg = IntArray(tinyW * tinyH)
        val tb = IntArray(tinyW * tinyH)
        for (i in tinyPx.indices) {
            val c = tinyPx[i]
            var r0 = ((c shr 16) and 0xFF).toFloat()
            var g0 = ((c shr 8) and 0xFF).toFloat()
            var b0 = (c and 0xFF).toFloat()
            val mx = maxOf(r0, g0, b0)
            val mn = minOf(r0, g0, b0)
            val chroma = (mx - mn) / 255f
            // Pull low-chroma / dark muddy cells toward the dominant vibrant album hue
            val pull = ((0.32f - chroma) * 1.45f).coerceIn(0.18f, 0.62f)
            r0 = r0 * (1f - pull) + anchorR * pull
            g0 = g0 * (1f - pull) + anchorG * pull
            b0 = b0 * (1f - pull) + anchorB * pull

            val avg = (r0 + g0 + b0) / 3f
            val sat = 1.62f
            // Control ceiling luminance for crisp white text without washing out into grey
            val lumScale = when {
                avg > 175f -> 0.62f
                avg > 130f -> 0.74f
                else -> 0.84f
            }
            tr[i] = ((avg + (r0 - avg) * sat) * lumScale).roundToInt().coerceIn(14, 215)
            tg[i] = ((avg + (g0 - avg) * sat) * lumScale).roundToInt().coerceIn(14, 215)
            tb[i] = ((avg + (b0 - avg) * sat) * lumScale).roundToInt().coerceIn(14, 215)
        }
        val tinyRad = IntArray(tinyH) { 1 }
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
        return fieldFull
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
    val data: Any? = artUri?.takeIf { it.isNotBlank() }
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
    val rawDominant: Color = top,
    val vibrant: Color = tint,
    val edgeColor: Color = rawDominant,
)

private val DefaultPearPalette = PearArtworkPalette(
    top = Color(0xFF3A3A3C),
    bottom = Color(0xFF111113),
    tint = Color.White,
)

@Composable
fun rememberPearArtworkPaletteTarget(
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

    return target
}

@Composable
fun rememberPearArtworkPalette(
    artUri: String?,
    paletteKey: String,
): PearArtworkPalette {
    val target = rememberPearArtworkPaletteTarget(artUri, paletteKey)
    val spec = tween<Color>(900)
    val top by animateColorAsState(target.top, spec, label = "pearTop")
    val bottom by animateColorAsState(target.bottom, spec, label = "pearBottom")
    val tint by animateColorAsState(target.tint, spec, label = "pearTint")
    val rawDominant by animateColorAsState(target.rawDominant, spec, label = "pearRawDom")
    val vibrant by animateColorAsState(target.vibrant, spec, label = "pearVibrant")
    val edgeColor by animateColorAsState(target.edgeColor, spec, label = "pearEdge")
    return PearArtworkPalette(top = top, bottom = bottom, tint = tint, rawDominant = rawDominant, vibrant = vibrant, edgeColor = edgeColor)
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

    // Sample the outer sky/perimeter strip (bottom 22% + side edges) so the hero dissolve
    // matches the actual background hue & luminance instead of being skewed by a bright center subject.
    var edgeR = 0L
    var edgeG = 0L
    var edgeB = 0L
    var edgeCount = 0
    for (y in 0 until 24) {
        for (x in 0 until 24) {
            if (y >= 19 || x <= 2 || x >= 21) {
                val c = px[y * 24 + x]
                edgeR += (c shr 16) and 0xFF
                edgeG += (c shr 8) and 0xFF
                edgeB += c and 0xFF
                edgeCount++
            }
        }
    }
    val edgeAvg = if (edgeCount > 0) {
        Color(
            red = (edgeR / edgeCount).toInt(),
            green = (edgeG / edgeCount).toInt(),
            blue = (edgeB / edgeCount).toInt(),
        )
    } else dominant

    return PearArtworkPalette(
        top = dominant.darkenTo(0.36f),
        bottom = dominant.darkenTo(0.10f),
        tint = lerp(vibrant, Color.White, 0.6f),
        rawDominant = dominant,
        vibrant = vibrant,
        edgeColor = edgeAvg,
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


/**
 * Strips baked-in black pillarbox (left/right) or letterbox (top/bottom) bars from YouTube
 * video thumbnails so ContentScale.Crop displays clean edge-to-edge album art with zero stretching.
 */
class TrimBlackBarsTransformation : Transformation() {
    override val cacheKey: String = "TrimBlackBarsTransformation:v1"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val w = input.width
        val h = input.height
        if (w < 64 || h < 64) return input

        fun isDarkPixel(px: Int): Boolean {
            val r = AndroidColor.red(px)
            val g = AndroidColor.green(px)
            val b = AndroidColor.blue(px)
            return r < 22 && g < 22 && b < 22
        }

        val sampleYs = IntArray(8) { i -> ((i + 1) * h) / 9 }
        val sampleXs = IntArray(8) { i -> ((i + 1) * w) / 9 }

        fun isDarkCol(x: Int): Boolean = sampleYs.all { y -> isDarkPixel(input.getPixel(x, y)) }
        fun isDarkRow(y: Int): Boolean = sampleXs.all { x -> isDarkPixel(input.getPixel(x, y)) }

        var left = 0
        val maxTrimX = (w * 0.28f).toInt()
        while (left < maxTrimX && isDarkCol(left)) left++

        var right = w - 1
        while (right > w - 1 - maxTrimX && isDarkCol(right)) right--

        var top = 0
        val maxTrimY = (h * 0.24f).toInt()
        while (top < maxTrimY && isDarkRow(top)) top++

        var bottom = h - 1
        while (bottom > h - 1 - maxTrimY && isDarkRow(bottom)) bottom--

        // Only crop if meaningful symmetric/edge black bars were found
        val newW = right - left + 1
        val newH = bottom - top + 1
        val trimmedEnough = (left > 8 || (w - 1 - right) > 8 || top > 8 || (h - 1 - bottom) > 8)
        if (!trimmedEnough || newW < w * 0.45f || newH < h * 0.45f) return input

        return runCatching {
            Bitmap.createBitmap(input, left, top, newW, newH)
        }.getOrDefault(input)
    }
}
