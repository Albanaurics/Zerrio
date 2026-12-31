package com.zerrio.app.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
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
    showFallbackTitle: Boolean = true
) {
    val shape = RoundedCornerShape(10.dp)
    val palette = CoverPalettes[abs(title.hashCode()) % CoverPalettes.size]

    Box(
        modifier = modifier
            .aspectRatio(2f / 3f)
            .clip(shape)
            .background(Brush.verticalGradient(palette)),
        contentAlignment = Alignment.Center
    ) {
        if (!coverUrl.isNullOrBlank()) {
            val model = if (coverUrl.startsWith("/")) File(coverUrl) else coverUrl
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
    }
}
