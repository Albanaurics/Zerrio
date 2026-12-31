package com.zerrio.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zerrio.app.data.ZerrioRepository
import com.zerrio.app.source.RemoteNovel
import com.zerrio.app.ui.components.NovelCover
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private sealed class SourceSearchResult {
    data object Loading : SourceSearchResult()
    data class Success(val novels: List<RemoteNovel>) : SourceSearchResult()
    data class Error(val message: String) : SourceSearchResult()
}

/**
 * Komikku / LNReader-style Global Search across all installed sources in parallel.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchScreen(
    repository: ZerrioRepository,
    onBack: () -> Unit,
    onNovelClick: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    val installedPlugins by repository.observeInstalledPlugins().collectAsState(initial = emptyList())
    val sources = remember(installedPlugins) { repository.sourceRegistry.all() }

    var query by remember { mutableStateOf("") }
    var submittedQuery by remember { mutableStateOf("") }
    val results = remember { mutableStateMapOf<String, SourceSearchResult>() }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    fun runSearch(rawQuery: String) {
        val q = rawQuery.trim()
        if (q.isBlank()) return
        submittedQuery = q
        searchJob?.cancel()
        results.clear()
        sources.forEach { src -> results[src.id] = SourceSearchResult.Loading }
        searchJob = scope.launch {
            sources.forEach { src ->
                launch {
                    val outcome = runCatching { src.fetchSearch(q, 1) }
                    outcome.onSuccess { list ->
                        results[src.id] = SourceSearchResult.Success(list)
                    }.onFailure { err ->
                        if (err is CancellationException) throw err
                        results[src.id] = SourceSearchResult.Error(err.message ?: "Failed")
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search all sources...") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { runSearch(query) }),
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { runSearch(query) }) {
                        Icon(Icons.Default.Search, contentDescription = "Search")
                    }
                }
            )
        }
    ) { padding ->
        if (submittedQuery.isBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Search across ${sources.size} installed source(s).",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(sources, key = { it.id }) { source ->
                    val state = results[source.id] ?: SourceSearchResult.Loading
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = source.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = source.lang,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (state is SourceSearchResult.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else if (state is SourceSearchResult.Success) {
                                Text(
                                    text = "${state.novels.size} found",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        when (state) {
                            is SourceSearchResult.Loading -> {
                                Spacer(Modifier.height(8.dp))
                            }
                            is SourceSearchResult.Error -> {
                                Text(
                                    text = "Error: ${state.message}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }
                            is SourceSearchResult.Success -> {
                                if (state.novels.isEmpty()) {
                                    Text(
                                        text = "No results.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                    )
                                } else {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(state.novels.take(15), key = { "${it.sourceId}:${it.url}" }) { remote ->
                                            Box(
                                                modifier = Modifier
                                                    .width(104.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        scope.launch {
                                                            val novelId = repository.getOrInsertRemoteNovel(remote)
                                                            if (novelId > 0) onNovelClick(novelId)
                                                        }
                                                    }
                                            ) {
                                                NovelCover(
                                                    title = remote.title,
                                                    coverUrl = remote.coverUrl,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomCenter)
                                                        .fillMaxWidth()
                                                        .background(
                                                            Brush.verticalGradient(
                                                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                                                            )
                                                        )
                                                        .padding(horizontal = 6.dp, vertical = 5.dp)
                                                ) {
                                                    Text(
                                                        text = remote.title,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }
}
