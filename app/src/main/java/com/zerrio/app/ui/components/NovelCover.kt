package com.zerrio.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.zerrio.app.data.preferences.AppVisualStyle
import com.zerrio.app.ui.theme.GhibliPainterlyTransformation
import com.zerrio.app.ui.theme.LocalGhibliWarmth
import com.zerrio.app.ui.theme.LocalPixelBorderEnabled
import com.zerrio.app.ui.theme.LocalVisualStyle
import java.io.File
import kotlin.math.abs

private val CoverPalettes = listOf(
    listOf(Color(0xFF1E2A5A), Color(0xFF4F62B5)),
    listOf(Color(0xFF2B1E4A), Color(0xFF7B4CA0)),
    listOf(Color(0xFF16383E), Color(0xFF2B7A78)),
    listOf(Color(0xFF4A2525), Color(0xFFA04B4B)),
    listOf(Color(0xFF2C3531), Color(0xFF5D7A6E)),
    listOf(Color(0xFF3E2C1E), Color(0xFF9C6B3B))
)

@Composable
fun NovelCover(
    title: String,
    coverUrl: String?,
    modifier: Modifier = Modifier,
    cornerRadiusDp: Int = 10,
    showFallbackTitle: Boolean = true,
    showOutline: Boolean = false,
    crossfade: Boolean = true
) {
    val visualStyle = LocalVisualStyle.current
    val pixelBorderEnabled = LocalPixelBorderEnabled.current
    val ghibliWarmth = LocalGhibliWarmth.current

    val effectiveRadius = when (visualStyle) {
        AppVisualStyle.PIXEL_ART, AppVisualStyle.JASON -> 3
        AppVisualStyle.GHIBLI -> cornerRadiusDp.coerceAtLeast(16)
        AppVisualStyle.DEFAULT -> cornerRadiusDp
    }
    val shape = RoundedCornerShape(effectiveRadius.dp)
    val palette = CoverPalettes[abs(title.hashCode()) % CoverPalettes.size]

    val borderModifier = when {
        visualStyle == AppVisualStyle.PIXEL_ART && pixelBorderEnabled -> Modifier.border(
            width = 2.dp,
            color = MaterialTheme.colorScheme.outline,
            shape = shape
        )
        visualStyle == AppVisualStyle.JASON -> Modifier.border(
            width = 1.5.dp,
            color = MaterialTheme.colorScheme.outline,
            shape = shape
        )
        visualStyle == AppVisualStyle.GHIBLI -> Modifier.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
            shape = shape
        )
        showOutline -> Modifier.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f),
            shape = shape
        )
        else -> Modifier
    }

    Box(
        modifier = modifier
            .aspectRatio(2f / 3f)
            .clip(shape)
            .then(borderModifier)
            .background(Brush.verticalGradient(palette)),
        contentAlignment = Alignment.Center
    ) {
        if (!coverUrl.isNullOrBlank()) {
            val context = LocalContext.current
            val data = if (coverUrl.startsWith("/")) File(coverUrl) else coverUrl
            val model = when (visualStyle) {
                AppVisualStyle.GHIBLI -> ImageRequest.Builder(context)
                    .data(data)
                    .transformations(GhibliPainterlyTransformation(ghibliWarmth))
                    .crossfade(crossfade)
                    .build()
                else -> if (crossfade) {
                    data
                } else {
                    ImageRequest.Builder(context)
                        .data(data)
                        .crossfade(false)
                        .build()
                }
            }
            AsyncImage(
                model = model,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (showFallbackTitle) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White.copy(alpha = 0.92f),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(10.dp)
            )
        }
        if (visualStyle == AppVisualStyle.PIXEL_ART && pixelBorderEnabled) {
            // Castlevania gothic antique-gold pixel corner brackets
            val gold = MaterialTheme.colorScheme.secondary
            Canvas(modifier = Modifier.fillMaxSize()) {
                val px = 4.dp.toPx()
                val arm = 3 * px
                drawRect(gold, Offset(0f, 0f), Size(arm, px))
                drawRect(gold, Offset(0f, 0f), Size(px, arm))
                drawRect(gold, Offset(size.width - arm, 0f), Size(arm, px))
                drawRect(gold, Offset(size.width - px, 0f), Size(px, arm))
                drawRect(gold, Offset(0f, size.height - px), Size(arm, px))
                drawRect(gold, Offset(0f, size.height - arm), Size(px, arm))
                drawRect(gold, Offset(size.width - arm, size.height - px), Size(arm, px))
                drawRect(gold, Offset(size.width - px, size.height - arm), Size(px, arm))
            }
        } else if (visualStyle == AppVisualStyle.JASON) {
            // Sharp fresh-blood slash marks at top-right corner
            val blood = MaterialTheme.colorScheme.primary
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                drawLine(blood.copy(alpha = 0.92f), Offset(w - 19.dp.toPx(), 4.dp.toPx()), Offset(w - 10.dp.toPx(), 17.dp.toPx()), strokeWidth = 2.2.dp.toPx())
                drawLine(blood.copy(alpha = 0.78f), Offset(w - 12.dp.toPx(), 4.dp.toPx()), Offset(w - 4.dp.toPx(), 14.dp.toPx()), strokeWidth = 2.dp.toPx())
            }
        }
    }
}
