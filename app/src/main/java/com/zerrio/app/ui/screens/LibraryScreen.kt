package com.zerrio.app.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zerrio.app.data.ZerrioRepository
import com.zerrio.app.data.preferences.AnimationPreset
import com.zerrio.app.data.preferences.AppSettings
import com.zerrio.app.data.preferences.AppVisualStyle
import com.zerrio.app.data.preferences.LibraryDisplayMode
import com.zerrio.app.data.preferences.LibrarySortMode
import com.zerrio.app.data.preferences.NavTransitionStyle
import com.zerrio.app.data.preferences.PreferencesRepository
import com.zerrio.app.ui.components.NovelCover
import com.zerrio.app.ui.theme.CozyPixelBackdrop
import com.zerrio.app.ui.theme.GhibliMotesBackdrop
import com.zerrio.app.ui.theme.JasonCrystalLakeBackdrop
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    repository: ZerrioRepository,
    preferences: PreferencesRepository,
    appSettings: AppSettings,
    onNovelClick: (Long) -> Unit,
    onBrowseClick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val libraryState by repository.observeLibraryWithProgress().collectAsState(initial = null)
    val categoriesState by repository.observeCategories().collectAsState(initial = null)
    val library = libraryState.orEmpty()
    val categories = categoriesState.orEmpty()
    val isLoaded = libraryState != null && categoriesState != null

    var selectedCategoryId by remember { mutableLongStateOf(appSettings.lastSelectedCategoryId) }
    LaunchedEffect(categoriesState, appSettings.lastSelectedCategoryId) {
        val list = categoriesState ?: return@LaunchedEffect
        val preferred = appSettings.lastSelectedCategoryId
        if (list.isNotEmpty() && list.none { it.id == selectedCategoryId }) {
            selectedCategoryId = if (list.any { it.id == preferred }) preferred else list.first().id
        }
    }
    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }
    var showDisplaySheet by remember { mutableStateOf(false) }
    var displaySheetTab by remember { mutableIntStateOf(0) }

    val epubLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = repository.importEpub(context, uri)
                res.onSuccess { id ->
                    Toast.makeText(context, "EPUB imported!", Toast.LENGTH_SHORT).show()
                    onNovelClick(id)
                }.onFailure { err ->
                    Toast.makeText(context, "Import failed: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val filtered = remember(
        library,
        selectedCategoryId,
        searchQuery,
        appSettings.showCategoryTabs,
        appSettings.libraryFilterUnreadOnly,
        appSettings.librarySortMode,
        appSettings.librarySortAscending
    ) {
        val base = library.filter { item ->
            val matchCategory = !appSettings.showCategoryTabs || item.novel.categoryId == selectedCategoryId
            val matchUnread = !appSettings.libraryFilterUnreadOnly || item.unreadChapters > 0
            val matchQuery = searchQuery.isBlank() ||
                item.novel.title.contains(searchQuery, ignoreCase = true) ||
                item.novel.author.contains(searchQuery, ignoreCase = true)
            matchCategory && matchUnread && matchQuery
        }
        val sorted = when (appSettings.librarySortMode) {
            LibrarySortMode.LAST_READ -> base.sortedWith(
                compareBy<com.zerrio.app.data.model.NovelWithProgress> { it.novel.lastReadAt }
                    .thenBy { it.novel.title.lowercase() }
            )
            LibrarySortMode.TITLE -> base.sortedBy { it.novel.title.lowercase() }
            LibrarySortMode.UNREAD_COUNT -> base.sortedWith(
                compareBy<com.zerrio.app.data.model.NovelWithProgress> { it.unreadChapters }
                    .thenBy { it.novel.title.lowercase() }
            )
            LibrarySortMode.TOTAL_CHAPTERS -> base.sortedWith(
                compareBy<com.zerrio.app.data.model.NovelWithProgress> { it.totalChapters }
                    .thenBy { it.novel.title.lowercase() }
            )
            LibrarySortMode.DATE_ADDED -> base.sortedWith(
                compareBy<com.zerrio.app.data.model.NovelWithProgress> { it.novel.addedAt }
                    .thenBy { it.novel.title.lowercase() }
            )
        }
        if (appSettings.librarySortAscending) sorted else sorted.reversed()
    }

    val crossfadeDuration = if (appSettings.animateLibraryItems) appSettings.animationPreset.navDurationMs else 0
    val hasAmbientBackdrop = (appSettings.visualStyle == AppVisualStyle.GHIBLI && appSettings.ghibliMotesEnabled) ||
        appSettings.visualStyle == AppVisualStyle.PIXEL_ART ||
        appSettings.visualStyle == AppVisualStyle.JASON
    val topBarColors = if (hasAmbientBackdrop) {
        TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
    } else {
        TopAppBarDefaults.topAppBarColors()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (appSettings.visualStyle == AppVisualStyle.GHIBLI && appSettings.ghibliMotesEnabled) {
            GhibliMotesBackdrop(
                warmth = appSettings.ghibliWarmth,
                modifier = Modifier.fillMaxSize()
            )
        } else if (appSettings.visualStyle == AppVisualStyle.PIXEL_ART) {
            CozyPixelBackdrop(
                modifier = Modifier.fillMaxSize()
            )
        } else if (appSettings.visualStyle == AppVisualStyle.JASON) {
            JasonCrystalLakeBackdrop(
                modifier = Modifier.fillMaxSize()
            )
        }

        Scaffold(
            containerColor = if (hasAmbientBackdrop) Color.Transparent else MaterialTheme.colorScheme.background,
            topBar = {
                if (searchActive) {
                    TopAppBar(
                        colors = topBarColors,
                        title = {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Filter library...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        actions = {
                            IconButton(onClick = {
                                searchQuery = ""
                                searchActive = false
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Close search")
                            }
                        }
                    )
                } else {
                    TopAppBar(
                        colors = topBarColors,
                        title = { Text("Library", fontWeight = FontWeight.Bold) },
                        actions = {
                            IconButton(onClick = { searchActive = true }) {
                                Icon(Icons.Default.Search, contentDescription = "Search library")
                            }
                            IconButton(onClick = { showDisplaySheet = true }) {
                                Icon(Icons.Default.Tune, contentDescription = "Display options")
                            }
                            IconButton(onClick = {
                                epubLauncher.launch(arrayOf("application/epub+zip", "*/*"))
                            }) {
                                Icon(Icons.Default.UploadFile, contentDescription = "Import EPUB")
                            }
                        }
                    )
                }
            },
            floatingActionButton = {
                if (appSettings.showLibraryFab) {
                    FloatingActionButton(
                        onClick = { epubLauncher.launch(arrayOf("application/epub+zip", "*/*")) }
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = "Import EPUB")
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (appSettings.visualStyle == AppVisualStyle.PIXEL_ART || appSettings.visualStyle == AppVisualStyle.JASON) {
                    val dividerColor = if (appSettings.visualStyle == AppVisualStyle.JASON) {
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
                                    listOf(Color.Transparent, dividerColor, Color.Transparent)
                                )
                            )
                    )
                    Spacer(Modifier.height(4.dp))
                }
            if (isLoaded && appSettings.showCategoryTabs && categories.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categories, key = { it.id }) { cat ->
                        val count = library.count { it.novel.categoryId == cat.id }
                        val label = if (appSettings.showCategoryCount) "${cat.name} ($count)" else cat.name
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = {
                                selectedCategoryId = cat.id
                                scope.launch {
                                    preferences.updateAppSettings { it.copy(lastSelectedCategoryId = cat.id) }
                                }
                            },
                            label = { Text(label) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showAddCategoryDialog = true },
                            label = { Text("New") },
                            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) }
                        )
                    }
                }
            }

            Crossfade(
                targetState = when {
                    !isLoaded -> 0
                    filtered.isEmpty() -> 1
                    else -> 2
                },
                animationSpec = tween(durationMillis = crossfadeDuration),
                label = "library_content"
            ) { state ->
                when (state) {
                    0 -> {
                        Box(modifier = Modifier.fillMaxSize())
                    }
                    1 -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.Book,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.padding(bottom = 12.dp)
                                )
                                Text(
                                    if (appSettings.libraryFilterUnreadOnly && library.isNotEmpty()) {
                                        "No unread novels here"
                                    } else {
                                        "Your library is empty"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    if (appSettings.libraryFilterUnreadOnly && library.isNotEmpty()) {
                                        "Turn off the unread filter in Display options to see all novels."
                                    } else {
                                        "Import a local .epub file or browse sources to add light novels."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    TextButton(onClick = {
                                        epubLauncher.launch(arrayOf("application/epub+zip", "*/*"))
                                    }) {
                                        Text("Import EPUB")
                                    }
                                    TextButton(onClick = onBrowseClick) {
                                        Text("Browse Sources")
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val cornerDp = when (appSettings.visualStyle) {
                            AppVisualStyle.PIXEL_ART, AppVisualStyle.JASON -> 3
                            AppVisualStyle.GHIBLI -> appSettings.coverCornerRadiusDp.coerceAtLeast(16)
                            AppVisualStyle.DEFAULT -> appSettings.coverCornerRadiusDp
                        }
                        val spacingDp = appSettings.libraryGridSpacingDp.dp
                        val titleLines = appSettings.showTitleLines.coerceIn(1, 3)
                        val showOutline = appSettings.showCoverOutline
                        val coverCrossfade = appSettings.animateCoverCrossfade && appSettings.animationPreset != AnimationPreset.NONE
                        val animateItems = appSettings.animateLibraryItems && appSettings.animationPreset != AnimationPreset.NONE

                        when (appSettings.libraryDisplayMode) {
                            LibraryDisplayMode.LIST -> {
                                LazyColumn(
                                    contentPadding = PaddingValues(vertical = 6.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(filtered, key = { it.novel.id }) { item ->
                                        val itemMod = if (animateItems) Modifier.animateItem() else Modifier
                                        Row(
                                            modifier = itemMod
                                                .fillMaxWidth()
                                                .clickable { onNovelClick(item.novel.id) }
                                                .padding(horizontal = 16.dp, vertical = (spacingDp / 2 + 3.dp)),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            NovelCover(
                                                title = item.novel.title,
                                                coverUrl = item.novel.coverUrl,
                                                cornerRadiusDp = cornerDp,
                                                showFallbackTitle = false,
                                                showOutline = showOutline,
                                                crossfade = coverCrossfade,
                                                modifier = Modifier.height(66.dp)
                                            )
                                            Spacer(Modifier.width(14.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.novel.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = titleLines,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (item.novel.author.isNotBlank()) {
                                                    Text(
                                                        text = item.novel.author,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            LibraryBadges(
                                                unread = item.unreadChapters,
                                                total = item.totalChapters,
                                                showUnread = appSettings.showUnreadBadge,
                                                showTotal = appSettings.showTotalChaptersBadge,
                                                visualStyle = appSettings.visualStyle
                                            )
                                        }
                                    }
                                }
                            }
                            LibraryDisplayMode.COMFORTABLE_GRID -> {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(appSettings.gridColumns.coerceIn(2, 4)),
                                    contentPadding = PaddingValues(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(spacingDp),
                                    verticalArrangement = Arrangement.spacedBy(spacingDp + 4.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(filtered, key = { it.novel.id }) { item ->
                                        val itemMod = if (animateItems) Modifier.animateItem() else Modifier
                                        Column(
                                            modifier = itemMod
                                                .fillMaxWidth()
                                                .clickable { onNovelClick(item.novel.id) }
                                        ) {
                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                NovelCover(
                                                    title = item.novel.title,
                                                    coverUrl = item.novel.coverUrl,
                                                    cornerRadiusDp = cornerDp,
                                                    showOutline = showOutline,
                                                    crossfade = coverCrossfade,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                LibraryBadges(
                                                    unread = item.unreadChapters,
                                                    total = item.totalChapters,
                                                    showUnread = appSettings.showUnreadBadge,
                                                    showTotal = appSettings.showTotalChaptersBadge,
                                                    visualStyle = appSettings.visualStyle,
                                                    modifier = Modifier
                                                        .align(Alignment.TopStart)
                                                        .padding(6.dp)
                                                )
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = item.novel.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = titleLines,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            LibraryDisplayMode.COMPACT_GRID -> {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(appSettings.gridColumns.coerceIn(2, 4)),
                                    contentPadding = PaddingValues(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(spacingDp),
                                    verticalArrangement = Arrangement.spacedBy(spacingDp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(filtered, key = { it.novel.id }) { item ->
                                        val itemMod = if (animateItems) Modifier.animateItem() else Modifier
                                        Box(
                                            modifier = itemMod
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(cornerDp.dp))
                                                .clickable { onNovelClick(item.novel.id) }
                                        ) {
                                            NovelCover(
                                                title = item.novel.title,
                                                coverUrl = item.novel.coverUrl,
                                                cornerRadiusDp = cornerDp,
                                                showOutline = showOutline,
                                                crossfade = coverCrossfade,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            LibraryBadges(
                                                unread = item.unreadChapters,
                                                total = item.totalChapters,
                                                showUnread = appSettings.showUnreadBadge,
                                                showTotal = appSettings.showTotalChaptersBadge,
                                                visualStyle = appSettings.visualStyle,
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(6.dp)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .fillMaxWidth()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                                                        )
                                                    )
                                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = item.novel.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = Color.White,
                                                    maxLines = titleLines,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showAddCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showAddCategoryDialog = false },
            title = { Text("New Category") },
            text = {
                OutlinedTextField(
                    value = newCategoryName,
                    onValueChange = { newCategoryName = it },
                    label = { Text("Category name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        repository.addCategory(newCategoryName)
                        newCategoryName = ""
                        showAddCategoryDialog = false
                    }
                }) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddCategoryDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDisplaySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val sheetTabs = listOf("Display", "Sort", "Badges", "Motion")
        ModalBottomSheet(
            onDismissRequest = { showDisplaySheet = false },
            sheetState = sheetState,
            scrimColor = Color.Transparent
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.46f)
            ) {
                TabRow(selectedTabIndex = displaySheetTab) {
                    sheetTabs.forEachIndexed { index, title ->
                        Tab(
                            selected = displaySheetTab == index,
                            onClick = { displaySheetTab = index },
                            text = { Text(title, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (displaySheetTab) {
                        0 -> {
                            Text("Visual style", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppVisualStyle.entries.forEach { style ->
                                    FilterChip(
                                        selected = appSettings.visualStyle == style,
                                        onClick = {
                                            scope.launch {
                                                preferences.updateAppSettings { it.copy(visualStyle = style) }
                                            }
                                        },
                                        label = { Text(style.label) }
                                    )
                                }
                            }

                            if (appSettings.visualStyle == AppVisualStyle.PIXEL_ART) {
                                SheetSwitchRow(
                                    label = "Gothic pixel frame",
                                    checked = appSettings.pixelBorderEnabled,
                                    onCheckedChange = { c ->
                                        scope.launch {
                                            preferences.updateAppSettings { it.copy(pixelBorderEnabled = c) }
                                        }
                                    }
                                )
                            } else if (appSettings.visualStyle == AppVisualStyle.GHIBLI) {
                                Text(
                                    "Painterly warmth: ${(appSettings.ghibliWarmth * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Slider(
                                    value = appSettings.ghibliWarmth,
                                    onValueChange = { v ->
                                        scope.launch {
                                            preferences.updateAppSettings { it.copy(ghibliWarmth = v) }
                                        }
                                    },
                                    valueRange = 0f..1f
                                )
                                SheetSwitchRow(
                                    label = "Floating sunlit motes",
                                    checked = appSettings.ghibliMotesEnabled,
                                    onCheckedChange = { c ->
                                        scope.launch {
                                            preferences.updateAppSettings { it.copy(ghibliMotesEnabled = c) }
                                        }
                                    }
                                )
                            }

                            Text("Display mode", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LibraryDisplayMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = appSettings.libraryDisplayMode == mode,
                                        onClick = {
                                            scope.launch {
                                                preferences.updateAppSettings { it.copy(libraryDisplayMode = mode) }
                                            }
                                        },
                                        label = { Text(mode.label) }
                                    )
                                }
                            }

                            if (appSettings.libraryDisplayMode != LibraryDisplayMode.LIST) {
                                Text("Grid columns", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(2, 3, 4).forEach { cols ->
                                        FilterChip(
                                            selected = appSettings.gridColumns == cols,
                                            onClick = {
                                                scope.launch {
                                                    preferences.updateAppSettings { it.copy(gridColumns = cols) }
                                                }
                                            },
                                            label = { Text("$cols") }
                                        )
                                    }
                                }

                                Text(
                                    "Grid spacing: ${appSettings.libraryGridSpacingDp} dp",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Slider(
                                    value = appSettings.libraryGridSpacingDp.toFloat(),
                                    onValueChange = { v ->
                                        scope.launch {
                                            preferences.updateAppSettings { it.copy(libraryGridSpacingDp = v.toInt()) }
                                        }
                                    },
                                    valueRange = 4f..20f
                                )
                            }

                            Text(
                                "Cover corner radius: ${appSettings.coverCornerRadiusDp} dp",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Slider(
                                value = appSettings.coverCornerRadiusDp.toFloat(),
                                onValueChange = { v ->
                                    scope.launch {
                                        preferences.updateAppSettings { it.copy(coverCornerRadiusDp = v.toInt()) }
                                    }
                                },
                                valueRange = 0f..20f
                            )

                            Text("Title lines", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1, 2, 3).forEach { lines ->
                                    FilterChip(
                                        selected = appSettings.showTitleLines == lines,
                                        onClick = {
                                            scope.launch {
                                                preferences.updateAppSettings { it.copy(showTitleLines = lines) }
                                            }
                                        },
                                        label = { Text("$lines") }
                                    )
                                }
                            }
                        }

                        1 -> {
                            Text("Sort by", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                LibrarySortMode.entries.forEach { mode ->
                                    val isSelected = appSettings.librarySortMode == mode
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            scope.launch {
                                                preferences.updateAppSettings {
                                                    if (it.librarySortMode == mode) {
                                                        it.copy(librarySortAscending = !it.librarySortAscending)
                                                    } else {
                                                        it.copy(
                                                            librarySortMode = mode,
                                                            librarySortAscending = mode == LibrarySortMode.TITLE
                                                        )
                                                    }
                                                }
                                            }
                                        },
                                        label = { Text(mode.label) },
                                        leadingIcon = if (isSelected) {
                                            {
                                                Icon(
                                                    if (appSettings.librarySortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                                    contentDescription = null
                                                )
                                            }
                                        } else {
                                            null
                                        }
                                    )
                                }
                            }

                            SheetSwitchRow(
                                label = "Ascending order",
                                checked = appSettings.librarySortAscending,
                                onCheckedChange = { c ->
                                    scope.launch {
                                        preferences.updateAppSettings { it.copy(librarySortAscending = c) }
                                    }
                                }
                            )

                            SheetSwitchRow(
                                label = "Unread novels only",
                                checked = appSettings.libraryFilterUnreadOnly,
                                onCheckedChange = { c ->
                                    scope.launch {
                                        preferences.updateAppSettings { it.copy(libraryFilterUnreadOnly = c) }
                                    }
                                }
                            )
                        }

                        2 -> {
                            SheetSwitchRow(
                                label = "Show unread badge",
                                checked = appSettings.showUnreadBadge,
                                onCheckedChange = { c ->
                                    scope.launch {
                                        preferences.updateAppSettings { it.copy(showUnreadBadge = c) }
                                    }
                                }
                            )
                            SheetSwitchRow(
                                label = "Show total chapters badge",
                                checked = appSettings.showTotalChaptersBadge,
                                onCheckedChange = { c ->
                                    scope.launch {
                                        preferences.updateAppSettings { it.copy(showTotalChaptersBadge = c) }
                                    }
                                }
                            )
                            SheetSwitchRow(
                                label = "Show category tabs",
                                checked = appSettings.showCategoryTabs,
                                onCheckedChange = { c ->
                                    scope.launch {
                                        preferences.updateAppSettings { it.copy(showCategoryTabs = c) }
                                    }
                                }
                            )
                            SheetSwitchRow(
                                label = "Show count in tabs",
                                checked = appSettings.showCategoryCount,
                                onCheckedChange = { c ->
                                    scope.launch {
                                        preferences.updateAppSettings { it.copy(showCategoryCount = c) }
                                    }
                                }
                            )
                            SheetSwitchRow(
                                label = "Cover hairline outline",
                                checked = appSettings.showCoverOutline,
                                onCheckedChange = { c ->
                                    scope.launch {
                                        preferences.updateAppSettings { it.copy(showCoverOutline = c) }
                                    }
                                }
                            )
                            SheetSwitchRow(
                                label = "Show Import EPUB button",
                                checked = appSettings.showLibraryFab,
                                onCheckedChange = { c ->
                                    scope.launch {
                                        preferences.updateAppSettings { it.copy(showLibraryFab = c) }
                                    }
                                }
                            )
                        }

                        3 -> {
                            Text("Animation speed", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                AnimationPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = appSettings.animationPreset == preset,
                                        onClick = {
                                            scope.launch {
                                                preferences.updateAppSettings { it.copy(animationPreset = preset) }
                                            }
                                        },
                                        label = { Text(preset.label) }
                                    )
                                }
                            }

                            Text("Screen transition style", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                NavTransitionStyle.entries.forEach { style ->
                                    FilterChip(
                                        selected = appSettings.navTransitionStyle == style,
                                        onClick = {
                                            scope.launch {
                                                preferences.updateAppSettings { it.copy(navTransitionStyle = style) }
                                            }
                                        },
                                        label = { Text(style.label) }
                                    )
                                }
                            }

                            SheetSwitchRow(
                                label = "Animate library items",
                                checked = appSettings.animateLibraryItems,
                                onCheckedChange = { c ->
                                    scope.launch {
                                        preferences.updateAppSettings { it.copy(animateLibraryItems = c) }
                                    }
                                }
                            )
                            SheetSwitchRow(
                                label = "Cover fade-in",
                                checked = appSettings.animateCoverCrossfade,
                                onCheckedChange = { c ->
                                    scope.launch {
                                        preferences.updateAppSettings { it.copy(animateCoverCrossfade = c) }
                                    }
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun LibraryBadges(
    unread: Int,
    total: Int,
    showUnread: Boolean,
    showTotal: Boolean,
    visualStyle: AppVisualStyle = AppVisualStyle.DEFAULT,
    modifier: Modifier = Modifier
) {
    val displayUnread = showUnread && unread > 0
    val displayTotal = showTotal && total > 0
    if (!displayUnread && !displayTotal) return

    val badgeRadius = when (visualStyle) {
        AppVisualStyle.PIXEL_ART, AppVisualStyle.JASON -> 2.dp
        AppVisualStyle.GHIBLI -> 10.dp
        AppVisualStyle.DEFAULT -> 6.dp
    }

    val badgeShape = RoundedCornerShape(badgeRadius)
    val badgeBorder = if (visualStyle == AppVisualStyle.PIXEL_ART || visualStyle == AppVisualStyle.JASON) {
        Modifier.border(1.5.dp, MaterialTheme.colorScheme.outline, badgeShape)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .clip(badgeShape)
            .then(badgeBorder)
    ) {
        if (displayUnread) {
            Box(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "$unread",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (displayTotal) {
            Box(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "$total",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SheetSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
