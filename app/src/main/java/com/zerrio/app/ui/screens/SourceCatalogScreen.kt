package com.zerrio.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zerrio.app.data.ZerrioRepository
import com.zerrio.app.source.PluginFilterDef
import com.zerrio.app.source.PluginFilterType
import com.zerrio.app.source.RemoteNovel
import com.zerrio.app.ui.components.LnReaderFilterBottomSheet
import com.zerrio.app.ui.components.NovelCover
import com.zerrio.app.ui.components.XCheckboxState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Komikku / LNReader-style dedicated catalog screen for a single source.
 * Displays a 3-column cover grid with Popular / Latest / Search, dynamic plugin Filters, and pagination.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SourceCatalogScreen(
    sourceId: String,
    startWithLatest: Boolean,
    repository: ZerrioRepository,
    onBack: () -> Unit,
    onNovelClick: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    val source = remember(sourceId) { repository.sourceRegistry.get(sourceId) }

    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showLatest by remember { mutableStateOf(startWithLatest) }
    var page by remember { mutableIntStateOf(1) }
    var novels by remember { mutableStateOf<List<RemoteNovel>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Dynamic plugin filter state
    var filterDefs by remember { mutableStateOf<List<PluginFilterDef>>(emptyList()) }
    val activeFilters = remember { mutableStateMapOf<String, Any>() }
    val draftFilters = remember { mutableStateMapOf<String, Any>() }
    var showFilterSheet by remember { mutableStateOf(false) }
    var filtersAppliedVersion by remember { mutableIntStateOf(0) }

    // Load filter definitions from the plugin
    LaunchedEffect(sourceId) {
        if (source != null) {
            val defs = runCatching { source.fetchFilters() }.getOrDefault(emptyList())
            filterDefs = defs
            activeFilters.clear()
            defs.forEach { def ->
                when (def.type) {
                    PluginFilterType.SWITCH -> activeFilters[def.key] = def.defaultValue.equals("true", true)
                    PluginFilterType.CHECKBOX -> activeFilters[def.key] = emptyList<String>()
                    PluginFilterType.XCHECKBOX -> activeFilters[def.key] = XCheckboxState()
                    else -> activeFilters[def.key] = def.defaultValue
                }
            }
        }
    }

    val hasActiveFilterSelection = remember(filterDefs, activeFilters.toMap(), filtersAppliedVersion) {
        filterDefs.any { def ->
            val v = activeFilters[def.key]
            when (def.type) {
                PluginFilterType.SWITCH -> v == true && !def.defaultValue.equals("true", true)
                PluginFilterType.CHECKBOX -> (v as? Collection<*>)?.isNotEmpty() == true
                PluginFilterType.XCHECKBOX -> {
                    val x = v as? XCheckboxState
                    x != null && (x.include.isNotEmpty() || x.exclude.isNotEmpty())
                }
                else -> v != null && v.toString() != def.defaultValue
            }
        }
    }

    suspend fun loadPage(targetPage: Int, append: Boolean) {
        if (source == null) {
            errorMsg = "Source not found: $sourceId"
            return
        }
        isLoading = true
        errorMsg = null
        val res = runCatching {
            when {
                searchQuery.isNotBlank() -> source.fetchSearch(searchQuery.trim(), targetPage)
                filtersAppliedVersion > 0 && filterDefs.isNotEmpty() && !showLatest -> {
                    val serialized = activeFilters.mapValues { (_, v) ->
                        if (v is XCheckboxState) {
                            mapOf("include" to v.include, "exclude" to v.exclude)
                        } else v
                    }
                    source.fetchPopular(targetPage, serialized)
                }
                showLatest -> source.fetchLatest(targetPage)
                else -> source.fetchPopular(targetPage)
            }
        }
        res.onSuccess { items ->
            novels = if (append) {
                (novels + items).distinctBy { it.url }
            } else {
                items
            }
            page = targetPage
        }.onFailure { err ->
            if (err is CancellationException) throw err
            errorMsg = err.message ?: "Failed to load novels"
            if (!append) novels = emptyList()
        }
        isLoading = false
    }

    LaunchedEffect(sourceId, showLatest, searchQuery, filtersAppliedVersion) {
        if (searchQuery.isNotBlank()) {
            delay(350)
        }
        loadPage(targetPage = 1, append = false)
    }

    Scaffold(
        topBar = {
            if (searchActive) {
                TopAppBar(
                    title = {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search ${source?.name ?: "source"}...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            searchQuery = ""
                            searchActive = false
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close search")
                        }
                    },
                    actions = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    }
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = source?.name ?: "Source",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (source != null) {
                                Text(
                                    text = source.lang,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (filterDefs.isNotEmpty()) {
                            IconButton(onClick = {
                                draftFilters.clear()
                                draftFilters.putAll(activeFilters)
                                showFilterSheet = true
                            }) {
                                Icon(
                                    Icons.Default.FilterList,
                                    contentDescription = "Filters",
                                    tint = if (hasActiveFilterSelection) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                        IconButton(onClick = { searchActive = true }) {
                            Icon(Icons.Default.Search, contentDescription = "Search source")
                        }
                    }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (searchQuery.isBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !showLatest,
                        onClick = { showLatest = false },
                        label = { Text("Popular") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null) }
                    )
                    FilterChip(
                        selected = showLatest,
                        onClick = { showLatest = true },
                        label = { Text("Latest") },
                        leadingIcon = { Icon(Icons.Default.Update, contentDescription = null) }
                    )
                    if (filterDefs.isNotEmpty()) {
                        FilterChip(
                            selected = hasActiveFilterSelection,
                            onClick = {
                                draftFilters.clear()
                                draftFilters.putAll(activeFilters)
                                showFilterSheet = true
                            },
                            label = { Text("Filter") },
                            leadingIcon = { Icon(Icons.Default.FilterList, contentDescription = null) }
                        )
                    }
                }
            }

            when {
                isLoading && novels.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                errorMsg != null && novels.isEmpty() -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Failed to load ${source?.name ?: "source"}", fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                errorMsg ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = { scope.launch { loadPage(1, false) } }) {
                                Text("Retry")
                            }
                        }
                    }
                }
                novels.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No novels found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(novels, key = { "${it.sourceId}:${it.url}" }) { remote ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        scope.launch {
                                            val novelId = repository.getOrInsertRemoteNovel(remote)
                                            if (novelId > 0) {
                                                // Open immediately (LNReader/Komikku style); NovelDetailScreen loads details/chapters in background
                                                onNovelClick(novelId)
                                            }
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
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = remote.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        item(span = { GridItemSpan(3) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator()
                                } else {
                                    OutlinedButton(onClick = { scope.launch { loadPage(page + 1, true) } }) {
                                        Text("Load more")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        LnReaderFilterBottomSheet(
            sourceName = source?.name ?: "Source",
            filterDefs = filterDefs,
            draftFilters = draftFilters,
            onReset = {
                draftFilters.clear()
                filterDefs.forEach { def ->
                    when (def.type) {
                        PluginFilterType.SWITCH -> draftFilters[def.key] = def.defaultValue.equals("true", true)
                        PluginFilterType.CHECKBOX -> draftFilters[def.key] = emptyList<String>()
                        PluginFilterType.XCHECKBOX -> draftFilters[def.key] = XCheckboxState()
                        else -> draftFilters[def.key] = def.defaultValue
                    }
                }
            },
            onApply = {
                activeFilters.clear()
                activeFilters.putAll(draftFilters)
                showLatest = false
                searchQuery = ""
                filtersAppliedVersion++
                showFilterSheet = false
            },
            onDismiss = { showFilterSheet = false }
        )
    }
}
