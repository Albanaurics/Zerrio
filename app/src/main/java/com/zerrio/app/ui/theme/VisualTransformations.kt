package com.zerrio.app.ui.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import coil.size.Size
import coil.transform.Transformation
import com.zerrio.app.data.preferences.AppVisualStyle
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Coil transformation that turns any cover image into crisp retro pixel art
 * using nearest-neighbor downscale/upscale plus subtle color quantization.
 */
class PixelateTransformation(
    private val blockSize: Int = 10
) : Transformation {
    override val cacheKey: String = "zerrio_pixelate_$blockSize"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val w = input.width
        val h = input.height
        if (w <= 4 || h <= 4) return input

        val safeBlock = blockSize.coerceIn(4, 24)
        val smallW = max(1, (w / safeBlock.toFloat()).roundToInt())
        val smallH = max(1, (h / safeBlock.toFloat()).roundToInt())

        val downscaled = Bitmap.createScaledBitmap(input, smallW, smallH, true)

        // Subtle 16-bit palette quantization (6 levels per channel)
        val pixels = IntArray(smallW * smallH)
        downscaled.getPixels(pixels, 0, smallW, 0, 0, smallW, smallH)
        val step = 32
        for (i in pixels.indices) {
            val c = pixels[i]
            val a = (c ushr 24) and 0xFF
            val r = (((c ushr 16) and 0xFF) / step) * step + step / 2
            val g = (((c ushr 8) and 0xFF) / step) * step + step / 2
            val b = ((c and 0xFF) / step) * step + step / 2
            pixels[i] = (a shl 24) or
                (r.coerceIn(0, 255) shl 16) or
                (g.coerceIn(0, 255) shl 8) or
                b.coerceIn(0, 255)
        }
        val quantized = Bitmap.createBitmap(smallW, smallH, Bitmap.Config.ARGB_8888)
        quantized.setPixels(pixels, 0, smallW, 0, 0, smallW, smallH)
        if (downscaled !== input) downscaled.recycle()

        val result = Bitmap.createScaledBitmap(quantized, w, h, false)
        quantized.recycle()
        return result
    }
}

/**
 * Coil transformation that gives covers a warm, sunlit, Studio Ghibli-inspired painterly grade
 * with slightly boosted meadow greens/golds and a soft storybook vignette.
 */
class GhibliPainterlyTransformation(
    private val warmth: Float = 0.65f
) : Transformation {
    private val clamped = warmth.coerceIn(0f, 1f)
    override val cacheKey: String = "zerrio_ghibli_${(clamped * 20).roundToInt()}"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val w = input.width
        val h = input.height
        val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        // Painterly saturation + warm sunlit lift
        val sat = 1.0f + 0.28f * clamped
        val satMatrix = ColorMatrix().apply { setSaturation(sat) }
        val warmMatrix = ColorMatrix(
            floatArrayOf(
                1.0f + 0.08f * clamped, 0f, 0f, 0f, 10f * clamped,
                0f, 1.0f + 0.05f * clamped, 0f, 0f, 8f * clamped,
                0f, 0f, 1.0f - 0.06f * clamped, 0f, 4f * clamped,
                0f, 0f, 0f, 1f, 0f
            )
        )
        satMatrix.postConcat(warmMatrix)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(satMatrix)
        }
        canvas.drawBitmap(input, 0f, 0f, paint)

        // Soft warm sunlit upper glow & gentle painterly edge vignette
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.25f,
                h * 0.15f,
                max(w, h) * 0.9f,
                intArrayOf(
                    android.graphics.Color.argb((42 * clamped).roundToInt(), 255, 236, 179),
                    android.graphics.Color.argb(0, 255, 236, 179)
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), glowPaint)

        val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f,
                h * 0.5f,
                max(w, h) * 0.78f,
                intArrayOf(
                    android.graphics.Color.argb(0, 32, 42, 34),
                    android.graphics.Color.argb((58 * clamped).roundToInt(), 28, 36, 28)
                ),
                floatArrayOf(0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), vignettePaint)

        return output
    }
}

private data class DustMote(
    val xFrac: Float,
    val yFrac: Float,
    val radius: Float,
    val speed: Float,
    val drift: Float,
    val phase: Float,
    val alpha: Float
)

/**
 * Lightweight sunlit floating pollen / spirit motes overlay for Ghibli mode.
 */
@Composable
fun GhibliMotesBackdrop(
    warmth: Float,
    modifier: Modifier = Modifier,
    darkTheme: Boolean = isSystemInDarkTheme()
) {
    val motes = remember {
        val rng = Random(42)
        List(16) {
            DustMote(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat(),
                radius = 3f + rng.nextFloat() * 7f,
                speed = 0.08f + rng.nextFloat() * 0.14f,
                drift = 0.015f + rng.nextFloat() * 0.025f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.16f + rng.nextFloat() * 0.28f
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "ghibli_motes")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "mote_time"
    )

    val topGlow = if (darkTheme) {
        Color(0xFF284148).copy(alpha = 0.35f * warmth.coerceIn(0.2f, 1f))
    } else {
        Color(0xFFFFEAB5).copy(alpha = 0.42f * warmth.coerceIn(0.2f, 1f))
    }
    val bottomWash = if (darkTheme) {
        Color(0xFF1A2D28).copy(alpha = 0.22f * warmth.coerceIn(0.2f, 1f))
    } else {
        Color(0xFFCDE2CA).copy(alpha = 0.32f * warmth.coerceIn(0.2f, 1f))
    }
    val moteColor = if (darkTheme) Color(0xFFFFDF9B) else Color(0xFFFFF4D2)

    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(topGlow, Color.Transparent, bottomWash)
            )
        )
        motes.forEach { m ->
            val yProgress = (m.yFrac - t * m.speed) % 1f
            val y = (if (yProgress < 0f) yProgress + 1f else yProgress) * size.height
            val x = (m.xFrac + sin(t * 2f * PI.toFloat() + m.phase) * m.drift) * size.width
            val pulse = 0.7f + 0.3f * sin(t * 4f * PI.toFloat() + m.phase)
            drawCircle(
                color = moteColor.copy(alpha = m.alpha * pulse * warmth.coerceIn(0.3f, 1f)),
                radius = m.radius,
                center = Offset(x, y)
            )
        }
    }
}

/**
 * Lightweight Castlevania castle pixel-art backdrop featuring vaulted castle roof arches
 * & hanging flickering candle chains along the top, gothic castle spires along the lower horizon,
 * 2-frame flapping pixel bats, and rising crimson/gold candle embers.
 */
@Composable
fun CozyPixelBackdrop(
    modifier: Modifier = Modifier,
    darkTheme: Boolean = isSystemInDarkTheme()
) {
    val embers = remember {
        val rng = Random(1666)
        List(16) {
            DustMote(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat(),
                radius = if (it % 3 == 0) 5f else 3.5f,
                speed = 0.08f + rng.nextFloat() * 0.14f,
                drift = 0.01f + rng.nextFloat() * 0.018f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.28f + rng.nextFloat() * 0.36f
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "castlevania_backdrop")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "castle_time"
    )
    val flapPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 360, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bat_flap"
    )
    val candleFlicker by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "candle_flicker"
    )

    val topMist = if (darkTheme) Color(0xFF28122E).copy(alpha = 0.45f) else Color(0xFF5A4540).copy(alpha = 0.12f)
    val bottomMist = if (darkTheme) Color(0xFF1F1638).copy(alpha = 0.50f) else Color(0xFF434D66).copy(alpha = 0.12f)
    val roofColor = if (darkTheme) Color(0xFF181124).copy(alpha = 0.94f) else Color(0xFF3A2D28).copy(alpha = 0.18f)
    val roofRim = if (darkTheme) Color(0xFFE0B152).copy(alpha = 0.24f) else Color(0xFF8C6824).copy(alpha = 0.20f)
    val castleColor = if (darkTheme) Color(0xFF1C1429).copy(alpha = 0.90f) else Color(0xFF2B1E2A).copy(alpha = 0.16f)
    val castleRim = if (darkTheme) Color(0xFFC82848).copy(alpha = 0.26f) else Color(0xFF8F1B33).copy(alpha = 0.10f)
    val windowGold = if (darkTheme) Color(0xFFF2C25E).copy(alpha = 0.78f) else Color(0xFF8C6824).copy(alpha = 0.34f)
    val batColor = if (darkTheme) Color(0xFF0A0610).copy(alpha = 0.85f) else Color(0xFF2B1C24).copy(alpha = 0.30f)
    val emberGold = if (darkTheme) Color(0xFFE0B152) else Color(0xFFB58024)
    val emberCrimson = if (darkTheme) Color(0xFFE0385A) else Color(0xFF9E1F3A)

    val batFrameUp = remember {
        listOf("1000001", "1101011", "0111110", "0001000")
    }
    val batFrameDown = remember {
        listOf("0001000", "0111110", "1101011", "1000001")
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(topMist, Color.Transparent, bottomMist)
            )
        )

        // Gothic vaulted castle roof / ceiling rafters along the top
        val roofBase = 56f
        drawRect(roofColor, Offset(0f, 0f), androidx.compose.ui.geometry.Size(w, roofBase))
        // Stepped stone archway brackets framing the upper left & right corners
        drawRect(roofColor, Offset(0f, roofBase), androidx.compose.ui.geometry.Size(96f, 34f))
        drawRect(roofColor, Offset(0f, roofBase + 34f), androidx.compose.ui.geometry.Size(56f, 30f))
        drawRect(roofColor, Offset(0f, roofBase + 64f), androidx.compose.ui.geometry.Size(28f, 34f))
        drawRect(roofColor, Offset(w - 96f, roofBase), androidx.compose.ui.geometry.Size(96f, 34f))
        drawRect(roofColor, Offset(w - 56f, roofBase + 34f), androidx.compose.ui.geometry.Size(56f, 30f))
        drawRect(roofColor, Offset(w - 28f, roofBase + 64f), androidx.compose.ui.geometry.Size(28f, 34f))
        // Inverted crenellated stone teeth hanging under the ceiling beam
        var tx = 0f
        while (tx < w) {
            drawRect(roofColor, Offset(tx, roofBase), androidx.compose.ui.geometry.Size(26f, 12f))
            drawRect(roofRim, Offset(tx, roofBase + 12f), androidx.compose.ui.geometry.Size(26f, 2f))
            tx += 52f
        }
        drawRect(roofRim, Offset(0f, roofBase), androidx.compose.ui.geometry.Size(w, 2f))

        // Two subtle hanging pixel-art sconces/chains with warm flickering candle flames
        val chainColor = if (darkTheme) Color(0xFF3E304A).copy(alpha = 0.85f) else Color(0xFF5A4942).copy(alpha = 0.25f)
        val flameGlowRadius = 38f + 10f * candleFlicker
        listOf(w * 0.26f, w * 0.74f).forEach { cx ->
            val sconceY = roofBase + 74f
            // Hanging chain links
            var cy = roofBase + 12f
            while (cy < sconceY) {
                drawRect(chainColor, Offset(cx - 2f, cy), androidx.compose.ui.geometry.Size(4f, 6f))
                cy += 11f
            }
            // Iron holder bar
            drawRect(chainColor, Offset(cx - 10f, sconceY), androidx.compose.ui.geometry.Size(20f, 5f))
            // Soft candle radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(emberGold.copy(alpha = if (darkTheme) 0.26f else 0.12f), Color.Transparent),
                    center = Offset(cx, sconceY - 6f),
                    radius = flameGlowRadius
                ),
                radius = flameGlowRadius,
                center = Offset(cx, sconceY - 6f)
            )
            // Tiny flickering pixel flame
            val lift = 3f * candleFlicker
            drawRect(emberCrimson.copy(alpha = 0.85f), Offset(cx - 3f, sconceY - 7f), androidx.compose.ui.geometry.Size(6f, 7f))
            drawRect(emberGold.copy(alpha = 0.95f), Offset(cx - 2f, sconceY - 9f - lift), androidx.compose.ui.geometry.Size(4f, 6f + lift))
        }

        // Stepped gothic castle towers & battlements along the lower horizon with crimson rim
        val wallBase = h - 68f
        drawRect(castleRim, Offset(0f, wallBase - 2f), androidx.compose.ui.geometry.Size(w, 2f))
        drawRect(castleColor, Offset(0f, wallBase), androidx.compose.ui.geometry.Size(w, 68f))
        var bx = 0f
        while (bx < w) {
            drawRect(castleColor, Offset(bx, wallBase - 14f), androidx.compose.ui.geometry.Size(22f, 14f))
            drawRect(castleRim, Offset(bx, wallBase - 16f), androidx.compose.ui.geometry.Size(22f, 2f))
            bx += 42f
        }
        // Left keep tower + spire
        drawRect(castleColor, Offset(18f, wallBase - 96f), androidx.compose.ui.geometry.Size(64f, 96f))
        drawRect(castleColor, Offset(32f, wallBase - 128f), androidx.compose.ui.geometry.Size(36f, 32f))
        drawRect(castleColor, Offset(44f, wallBase - 154f), androidx.compose.ui.geometry.Size(12f, 26f))
        drawRect(windowGold, Offset(46f, wallBase - 72f), androidx.compose.ui.geometry.Size(8f, 14f))
        // Right keep tower + spire
        val rx = w - 92f
        drawRect(castleColor, Offset(rx, wallBase - 116f), androidx.compose.ui.geometry.Size(72f, 116f))
        drawRect(castleColor, Offset(rx + 16f, wallBase - 152f), androidx.compose.ui.geometry.Size(40f, 36f))
        drawRect(castleColor, Offset(rx + 30f, wallBase - 182f), androidx.compose.ui.geometry.Size(12f, 30f))
        drawRect(windowGold, Offset(rx + 32f, wallBase - 90f), androidx.compose.ui.geometry.Size(8f, 16f))
        drawRect(windowGold, Offset(rx + 22f, wallBase - 48f), androidx.compose.ui.geometry.Size(8f, 14f))
        drawRect(windowGold, Offset(rx + 44f, wallBase - 48f), androidx.compose.ui.geometry.Size(8f, 14f))

        // Tiny fluttering pixel bats drifting across the moonlit sky
        val batSprite = if (flapPhase < 0.5f) batFrameUp else batFrameDown
        val batConfigs = listOf(
            Triple(0.16f, 0.14f, 5.0f),
            Triple(0.32f, 0.08f, 4.5f),
            Triple(0.68f, 0.22f, 4.0f)
        )
        batConfigs.forEachIndexed { i, (baseY, speedOffset, pxSize) ->
            val progress = ((t * (1f + i * 0.25f) + speedOffset * 4f) % 1.3f) - 0.15f
            val xPos = progress * w
            val yPos = baseY * h + sin(t * 6f * PI.toFloat() + i * 2.1f) * 18f
            batSprite.forEachIndexed { r, row ->
                row.forEachIndexed { c, ch ->
                    if (ch == '1') {
                        drawRect(
                            color = batColor,
                            topLeft = Offset(xPos + c * pxSize, yPos + r * pxSize),
                            size = androidx.compose.ui.geometry.Size(pxSize, pxSize)
                        )
                    }
                }
            }
        }

        // Rising candlelit crimson & antique gold embers
        embers.forEachIndexed { idx, e ->
            val yProgress = (e.yFrac - t * e.speed) % 1f
            val y = (if (yProgress < 0f) yProgress + 1f else yProgress) * h
            val x = (e.xFrac + sin(t * 2f * PI.toFloat() + e.phase) * e.drift) * w
            val flicker = 0.4f + 0.6f * sin(t * 8f * PI.toFloat() + e.phase)
            val color = if (idx % 3 == 0) emberCrimson else emberGold
            drawRect(
                color = color.copy(alpha = e.alpha * flicker),
                topLeft = Offset(x, y),
                size = androidx.compose.ui.geometry.Size(e.radius, e.radius)
            )
        }
    }
}

/**
 * Crisp pixel-art castle battlement divider strip for Castlevania mode.
 */
@Composable
fun CastleBattlementStrip(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val toothW = 12.dp.toPx()
        val gapW = 10.dp.toPx()
        val step = toothW + gapW
        var x = 0f
        while (x < size.width) {
            drawRect(
                color = color,
                topLeft = Offset(x, 0f),
                size = androidx.compose.ui.geometry.Size(toothW, size.height)
            )
            x += step
        }
    }
}

/**
 * Hand-crafted 9x9 pixel-art gothic icons for Castlevania bottom navigation tabs.
 */
@Composable
fun CastlePixelNavIcon(
    route: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val grid = remember(route) {
        when (route) {
            // Grimoire / Spellbook
            "library" -> listOf(
                "011111110",
                "110000110",
                "110110110",
                "110000110",
                "111111110",
                "110000110",
                "110000110",
                "011111110",
                "000000000"
            )
            // Flickering Torch / Flame (Updates)
            "updates" -> listOf(
                "000010000",
                "000111000",
                "001101100",
                "001111100",
                "000111000",
                "000010000",
                "000111000",
                "000010000",
                "000010000"
            )
            // Hourglass (History)
            "history" -> listOf(
                "011111110",
                "010000010",
                "001111100",
                "000111000",
                "000010000",
                "000101000",
                "001111100",
                "011111110",
                "011111110"
            )
            // Castle Gate / Tower (Browse)
            "browse" -> listOf(
                "101010101",
                "111111111",
                "111111111",
                "011111110",
                "011000110",
                "011000110",
                "011000110",
                "011000110",
                "111111111"
            )
            // Gothic Crown (More)
            else -> listOf(
                "000010000",
                "100010001",
                "110111011",
                "111111111",
                "110111011",
                "111111111",
                "011111110",
                "011111110",
                "000000000"
            )
        }
    }

    Canvas(modifier = modifier) {
        val rows = grid.size
        val cols = grid[0].length
        val cellW = size.width / cols
        val cellH = size.height / rows
        grid.forEachIndexed { r, row ->
            row.forEachIndexed { c, ch ->
                if (ch == '1') {
                    drawRect(
                        color = tint,
                        topLeft = Offset(c * cellW, r * cellH),
                        size = androidx.compose.ui.geometry.Size(cellW + 0.5f, cellH + 0.5f)
                    )
                }
            }
        }
    }
}

/**
 * Crystal Lake vintage-poster backdrop:
 * stormy indigo-blue thunderclouds with a crackling electric lightning bolt in the upper-right,
 * weathered vertical/horizontal poster fold creases, heavy vintage film grain,
 * distant mountain ridge & pine silhouettes with a small lakeside cabin below, and falling rain.
 */
@Composable
fun JasonCrystalLakeBackdrop(
    modifier: Modifier = Modifier,
    darkTheme: Boolean = isSystemInDarkTheme()
) {
    val specks = remember {
        val rng = Random(13)
        List(30) {
            DustMote(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat(),
                radius = 1.8f + rng.nextFloat() * 3.5f,
                speed = 0.08f + rng.nextFloat() * 0.14f,
                drift = 0.01f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.12f + rng.nextFloat() * 0.22f
            )
        }
    }
    val grainDots = remember {
        val rng = Random(1980)
        List(110) {
            Triple(rng.nextFloat(), rng.nextFloat(), 0.025f + rng.nextFloat() * 0.055f)
        }
    }

    val transition = rememberInfiniteTransition(label = "crystal_lake_storm")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 11000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "storm_time"
    )
    // Subtle occasional lightning pulse (stays calm most of the cycle, flashes briefly)
    val flashPhase = ((t * 1.0f) % 1f)
    val flashAlpha = when {
        flashPhase in 0.18f..0.21f -> 0.90f
        flashPhase in 0.22f..0.24f -> 0.55f
        flashPhase in 0.72f..0.74f -> 0.75f
        else -> 0.26f
    }

    val stormSky = if (darkTheme) Color(0xFF1C1C22).copy(alpha = 0.55f) else Color(0xFF3A3A40).copy(alpha = 0.12f)
    val redWash = if (darkTheme) Color(0xFF9E1418).copy(alpha = 0.34f) else Color(0xFF9C2420).copy(alpha = 0.14f)
    val bloodSplash = if (darkTheme) Color(0xFFAD161C).copy(alpha = 0.46f) else Color(0xFF9C181C).copy(alpha = 0.24f)
    val bloodDark = if (darkTheme) Color(0xFF5C0A0E).copy(alpha = 0.56f) else Color(0xFF6B1014).copy(alpha = 0.22f)
    val scrapeRed = if (darkTheme) Color(0xFFD6242C).copy(alpha = 0.55f) else Color(0xFF9C181C).copy(alpha = 0.34f)
    val scrapeEdge = if (darkTheme) Color(0xFFE8DCE0).copy(alpha = 0.22f) else Color(0xFF3A1214).copy(alpha = 0.16f)
    val mountainColor = if (darkTheme) Color(0xFF141418).copy(alpha = 0.88f) else Color(0xFF4A4A4F).copy(alpha = 0.14f)
    val treeColor = if (darkTheme) Color(0xFF040405).copy(alpha = 0.96f) else Color(0xFF141416).copy(alpha = 0.20f)
    val boltGlow = if (darkTheme) Color(0xFFB8C4D0) else Color(0xFF3A3F47)
    val boltCore = if (darkTheme) Color(0xFFF2F5F8) else Color(0xFF68707A)
    val creaseColor = if (darkTheme) Color(0xFFD6CFC2).copy(alpha = 0.08f) else Color(0xFF5A5248).copy(alpha = 0.12f)
    val grainColor = if (darkTheme) Color(0xFFE8E2D8) else Color(0xFF3A342C)
    val windowGold = if (darkTheme) Color(0xFFE8C87A).copy(alpha = 0.65f) else Color(0xFF9C2420).copy(alpha = 0.25f)

    val splashClusters = remember {
        val rng = Random(1984)
        List(26) {
            // Cluster splashes around upper-left, mid-right, and lower-left edges
            val cluster = it % 3
            val bx = when (cluster) {
                0 -> 0.05f + rng.nextFloat() * 0.32f
                1 -> 0.68f + rng.nextFloat() * 0.30f
                else -> 0.04f + rng.nextFloat() * 0.26f
            }
            val by = when (cluster) {
                0 -> 0.04f + rng.nextFloat() * 0.24f
                1 -> 0.34f + rng.nextFloat() * 0.28f
                else -> 0.64f + rng.nextFloat() * 0.20f
            }
            Triple(bx, by, 4f + rng.nextFloat() * 14f)
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Stormy upper-right thundercloud glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(stormSky.copy(alpha = stormSky.alpha * (0.75f + 0.5f * flashAlpha)), Color.Transparent),
                center = Offset(w * 0.82f, h * 0.10f),
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.82f, h * 0.10f)
        )
        // Rich crimson redness wash echoing the blood-red Crystal Lake poster title
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(redWash, Color.Transparent),
                center = Offset(w * 0.20f, h * 0.10f),
                radius = w * 0.82f
            ),
            radius = w * 0.82f,
            center = Offset(w * 0.20f, h * 0.10f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(bloodDark.copy(alpha = if (darkTheme) 0.34f else 0.12f), Color.Transparent),
                center = Offset(w * 0.82f, h * 0.56f),
                radius = w * 0.68f
            ),
            radius = w * 0.68f,
            center = Offset(w * 0.82f, h * 0.56f)
        )

        // Organic blood splash droplets & small trails
        splashClusters.forEachIndexed { idx, (sx, sy, sr) ->
            val cx = sx * w
            val cy = sy * h
            drawCircle(
                color = if (idx % 2 == 0) bloodSplash else bloodDark,
                radius = sr,
                center = Offset(cx, cy)
            )
            if (idx % 4 == 0) {
                drawLine(
                    color = bloodSplash.copy(alpha = bloodSplash.alpha * 0.78f),
                    start = Offset(cx, cy),
                    end = Offset(cx + 2f, cy + sr * 2.6f),
                    strokeWidth = sr * 0.45f,
                    cap = StrokeCap.Round
                )
            }
        }

        // Smooth organic flowing blood curtain & dripping rivulets along the top edge
        val bloodCurtain = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.045f)
            cubicTo(w * 0.94f, h * 0.06f, w * 0.92f, h * 0.14f, w * 0.89f, h * 0.14f)
            cubicTo(w * 0.86f, h * 0.14f, w * 0.85f, h * 0.055f, w * 0.80f, h * 0.055f)
            cubicTo(w * 0.76f, h * 0.055f, w * 0.75f, h * 0.19f, w * 0.72f, h * 0.19f)
            cubicTo(w * 0.69f, h * 0.19f, w * 0.68f, h * 0.06f, w * 0.62f, h * 0.05f)
            cubicTo(w * 0.56f, h * 0.04f, w * 0.55f, h * 0.11f, w * 0.52f, h * 0.11f)
            cubicTo(w * 0.49f, h * 0.11f, w * 0.48f, h * 0.045f, w * 0.41f, h * 0.045f)
            cubicTo(w * 0.35f, h * 0.045f, w * 0.33f, h * 0.16f, w * 0.29f, h * 0.16f)
            cubicTo(w * 0.25f, h * 0.16f, w * 0.24f, h * 0.06f, w * 0.18f, h * 0.055f)
            cubicTo(w * 0.13f, h * 0.05f, w * 0.12f, h * 0.13f, w * 0.085f, h * 0.13f)
            cubicTo(w * 0.05f, h * 0.13f, w * 0.04f, h * 0.05f, 0f, h * 0.06f)
            close()
        }
        drawPath(
            path = bloodCurtain,
            brush = Brush.verticalGradient(
                colors = listOf(bloodDark.copy(alpha = bloodDark.alpha * 1.15f), bloodSplash),
                startY = 0f,
                endY = h * 0.19f
            )
        )

        // Subtle slowly descending organic blood droplets from the longest drips
        listOf(
            Triple(0.29f, 0.16f, 0.0f),
            Triple(0.72f, 0.19f, 0.42f),
            Triple(0.89f, 0.14f, 0.71f)
        ).forEach { (dxFrac, startYFrac, phase) ->
            val fall = ((t * 1.6f + phase) % 1f)
            val dy = (startYFrac + fall * 0.34f) * h
            val dropAlpha = (1f - fall) * bloodSplash.alpha
            val dx = dxFrac * w
            val dropPath = Path().apply {
                moveTo(dx, dy - 10f)
                cubicTo(dx + 6f, dy, dx + 6f, dy + 8f, dx, dy + 10f)
                cubicTo(dx - 6f, dy + 8f, dx - 6f, dy, dx, dy - 10f)
                close()
            }
            drawPath(dropPath, color = bloodSplash.copy(alpha = dropAlpha))
        }

        // Electric lightning bolt branching down from the upper-right sky
        val mainBolt = Path().apply {
            moveTo(w * 0.90f, 0f)
            lineTo(w * 0.80f, h * 0.07f)
            lineTo(w * 0.85f, h * 0.09f)
            lineTo(w * 0.72f, h * 0.19f)
            lineTo(w * 0.76f, h * 0.20f)
            lineTo(w * 0.64f, h * 0.28f)
        }
        val branchBolt = Path().apply {
            moveTo(w * 0.80f, h * 0.07f)
            lineTo(w * 0.74f, h * 0.12f)
            lineTo(w * 0.77f, h * 0.14f)
        }
        drawPath(mainBolt, color = boltGlow.copy(alpha = flashAlpha * 0.45f), style = Stroke(width = 7f, cap = StrokeCap.Round))
        drawPath(mainBolt, color = boltCore.copy(alpha = flashAlpha), style = Stroke(width = 2.2f, cap = StrokeCap.Round))
        drawPath(branchBolt, color = boltCore.copy(alpha = flashAlpha * 0.7f), style = Stroke(width = 1.5f, cap = StrokeCap.Round))

        // Distant mountain ridge behind the pine forest
        val mtnBase = h - 42f
        val mountains = Path().apply {
            moveTo(0f, mtnBase)
            lineTo(w * 0.18f, mtnBase - 148f)
            lineTo(w * 0.36f, mtnBase - 84f)
            lineTo(w * 0.56f, mtnBase - 168f)
            lineTo(w * 0.76f, mtnBase - 96f)
            lineTo(w * 0.92f, mtnBase - 134f)
            lineTo(w, mtnBase - 78f)
            lineTo(w, mtnBase)
            close()
        }
        drawPath(mountains, color = mountainColor)

        // Pointed pine-forest silhouettes & tiny lakeside cabin silhouette
        val baseY = h - 18f
        drawRect(treeColor, Offset(0f, baseY), androidx.compose.ui.geometry.Size(w, 18f))
        var tx = 14f
        var idx = 0
        while (tx < w + 40f) {
            if (tx < w * 0.40f || tx > w * 0.62f) {
                val th = 62f + ((idx * 29) % 58)
                val tw = 30f + ((idx * 17) % 16)
                val pine = Path().apply {
                    moveTo(tx, baseY - th)
                    lineTo(tx - tw, baseY)
                    lineTo(tx + tw, baseY)
                    close()
                }
                drawPath(pine, color = treeColor)
            }
            tx += 54f + ((idx * 19) % 24)
            idx++
        }
        // Small lakeside cabin silhouette centered between the pines
        val cx = w * 0.51f
        val cabinRoof = Path().apply {
            moveTo(cx, baseY - 58f)
            lineTo(cx - 46f, baseY - 30f)
            lineTo(cx + 46f, baseY - 30f)
            close()
        }
        drawPath(cabinRoof, color = treeColor)
        drawRect(treeColor, Offset(cx - 34f, baseY - 30f), androidx.compose.ui.geometry.Size(68f, 30f))
        drawRect(windowGold, Offset(cx - 18f, baseY - 22f), androidx.compose.ui.geometry.Size(11f, 9f))
        drawRect(windowGold, Offset(cx + 8f, baseY - 22f), androidx.compose.ui.geometry.Size(11f, 9f))

        // Vintage folded-poster vertical & horizontal crease lines
        drawLine(creaseColor, Offset(w * 0.34f, 0f), Offset(w * 0.34f, h), strokeWidth = 1.5f)
        drawLine(creaseColor, Offset(w * 0.66f, 0f), Offset(w * 0.66f, h), strokeWidth = 1.5f)
        drawLine(creaseColor, Offset(0f, h * 0.50f), Offset(w, h * 0.50f), strokeWidth = 1.2f)

        // Vintage poster film grain & soft floating dust/mist specks
        grainDots.forEach { (gx, gy, ga) ->
            drawCircle(
                color = grainColor.copy(alpha = ga),
                radius = 1.4f,
                center = Offset(gx * w, gy * h)
            )
        }
        specks.forEach { s ->
            val y = ((s.yFrac + t * s.speed) % 1f) * h
            val x = (s.xFrac + sin(t * 2f * PI.toFloat() + s.phase) * s.drift) * w
            drawCircle(
                color = grainColor.copy(alpha = s.alpha),
                radius = s.radius,
                center = Offset(x, y)
            )
        }
    }
}

/**
 * Clean vector horror icons (not pixel art) for the Jason theme bottom navigation bar.
 */
@Composable
fun JasonNavIcon(
    route: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (route) {
            // Cabin (Library)
            "library" -> {
                val roof = Path().apply {
                    moveTo(w * 0.5f, h * 0.10f)
                    lineTo(w * 0.08f, h * 0.48f)
                    lineTo(w * 0.92f, h * 0.48f)
                    close()
                }
                drawPath(roof, color = tint)
                drawRect(tint, Offset(w * 0.22f, h * 0.48f), androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.42f))
                drawRect(Color.Black.copy(alpha = 0.45f), Offset(w * 0.43f, h * 0.64f), androidx.compose.ui.geometry.Size(w * 0.14f, h * 0.26f))
            }
            // Blood drop (Updates)
            "updates" -> {
                val drop = Path().apply {
                    moveTo(w * 0.5f, h * 0.08f)
                    cubicTo(w * 0.85f, h * 0.52f, w * 0.88f, h * 0.88f, w * 0.5f, h * 0.90f)
                    cubicTo(w * 0.12f, h * 0.88f, w * 0.15f, h * 0.52f, w * 0.5f, h * 0.08f)
                    close()
                }
                drawPath(drop, color = tint)
            }
            // Crescent moon (History)
            "history" -> {
                val moon = Path().apply {
                    moveTo(w * 0.65f, h * 0.12f)
                    cubicTo(w * 0.18f, h * 0.18f, w * 0.18f, h * 0.82f, w * 0.65f, h * 0.88f)
                    cubicTo(w * 0.42f, h * 0.72f, w * 0.42f, h * 0.28f, w * 0.65f, h * 0.12f)
                    close()
                }
                drawPath(moon, color = tint)
            }
            // Sleek machete (Browse)
            "browse" -> {
                val blade = Path().apply {
                    moveTo(w * 0.78f, h * 0.10f)
                    lineTo(w * 0.90f, h * 0.18f)
                    lineTo(w * 0.34f, h * 0.72f)
                    lineTo(w * 0.24f, h * 0.62f)
                    close()
                }
                drawPath(blade, color = tint)
                drawLine(tint, Offset(w * 0.26f, h * 0.70f), Offset(w * 0.12f, h * 0.88f), strokeWidth = w * 0.12f, cap = StrokeCap.Round)
            }
            // Smooth hockey mask (More)
            else -> {
                drawOval(color = tint, topLeft = Offset(w * 0.18f, h * 0.08f), size = androidx.compose.ui.geometry.Size(w * 0.64f, h * 0.84f), style = Stroke(width = w * 0.10f))
                drawCircle(tint, radius = w * 0.075f, center = Offset(w * 0.38f, h * 0.42f))
                drawCircle(tint, radius = w * 0.075f, center = Offset(w * 0.62f, h * 0.42f))
                drawCircle(tint, radius = w * 0.045f, center = Offset(w * 0.50f, h * 0.66f))
            }
        }
    }
}

/**
 * Shared full-bleed backdrop container so every tab blends seamlessly into the active
 * Castlevania, Jason, or Ghibli visual style (including behind transparent top bars).
 */
@Composable
fun ZerrioStyleBackdrop(
    content: @Composable (hasBackdrop: Boolean) -> Unit
) {
    val visualStyle = LocalVisualStyle.current
    val ghibliWarmth = LocalGhibliWarmth.current
    val ghibliMotesEnabled = LocalGhibliMotesEnabled.current
    val hasBackdrop = (visualStyle == AppVisualStyle.GHIBLI && ghibliMotesEnabled) ||
        visualStyle == AppVisualStyle.PIXEL_ART ||
        visualStyle == AppVisualStyle.JASON

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when {
            visualStyle == AppVisualStyle.GHIBLI && ghibliMotesEnabled -> GhibliMotesBackdrop(
                warmth = ghibliWarmth,
                modifier = Modifier.fillMaxSize()
            )
            visualStyle == AppVisualStyle.PIXEL_ART -> CozyPixelBackdrop(
                modifier = Modifier.fillMaxSize()
            )
            visualStyle == AppVisualStyle.JASON -> JasonCrystalLakeBackdrop(
                modifier = Modifier.fillMaxSize()
            )
        }
        content(hasBackdrop)
    }
}

/**
 * Subtle faded divider rendered under headers in Castlevania and Jason modes.
 */
@Composable
fun CastleHeaderDivider() {
    val style = LocalVisualStyle.current
    if (style != AppVisualStyle.PIXEL_ART && style != AppVisualStyle.JASON) return
    val color = if (style == AppVisualStyle.JASON) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.48f)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, color, Color.Transparent)
                )
            )
    )
}
