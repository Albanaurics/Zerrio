package com.zerrio.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zerrio.app.R
import com.zerrio.app.data.ZerrioRepository
import com.zerrio.app.ui.theme.CastleHeaderDivider
import com.zerrio.app.ui.theme.ZerrioStyleBackdrop

/**
 * Clean, instant Browse screen showcasing Zerrio's 4 built-in native sources:
 * Free Web Novel, NovelBuddy, AllNovelFull, and ReadNovelFull — plus Global Search.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
    repository: ZerrioRepository,
    onOpenSource: (sourceId: String, latest: Boolean) -> Unit,
    onGlobalSearch: () -> Unit
) {
    val sources = remember { repository.sourceRegistry.all() }

    ZerrioStyleBackdrop { hasBackdrop ->
        Scaffold(
            containerColor = if (hasBackdrop) Color.Transparent else MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = if (hasBackdrop) TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent) else TopAppBarDefaults.topAppBarColors(),
                    title = { Text("Browse", fontWeight = FontWeight.Bold) },
                    actions = {
                        IconButton(onClick = onGlobalSearch) {
                            Icon(Icons.Default.Search, contentDescription = "Global search")
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                CastleHeaderDivider()
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
            item {
                Text(
                    text = "ENGLISH",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
            items(sources, key = { it.id }) { source ->
                val iconRes = when (source.id) {
                    "FWN.com" -> R.drawable.src_freewebnovel
                    "novelbuddy" -> R.drawable.src_novelbuddy
                    "anf.net" -> R.drawable.src_allnovelfull
                    "readnovelfull" -> R.drawable.src_readnovelfull
                    else -> null
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenSource(source.id, false) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (iconRes != null) {
                        Image(
                            painter = painterResource(iconRes),
                            contentDescription = source.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = source.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = source.baseUrl.removePrefix("https://").removePrefix("http://").trimEnd('/'),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = { onOpenSource(source.id, true) }) {
                        Text("Latest")
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(start = 72.dp, end = 16.dp))
            }
        }
            }
        }
    }
}
