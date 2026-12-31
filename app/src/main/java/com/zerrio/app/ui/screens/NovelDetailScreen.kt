package com.zerrio.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.zerrio.app.data.ZerrioRepository
import com.zerrio.app.data.epub.EpubExporter
import com.zerrio.app.data.preferences.AppSettings
import com.zerrio.app.source.RemoteNovel
import com.zerrio.app.ui.components.LazyListFastScrollBar
import com.zerrio.app.ui.components.NovelCover
import com.zerrio.app.util.NetworkUtils
import com.zerrio.app.worker.DownloadNotifier
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun NovelDetailScreen(
    novelId: Long,
    repository: ZerrioRepository,
    appSettings: AppSettings,
    onBack: () -> Unit,
    onOpenReader: (novelId: Long, chapterId: Long) -> Unit,
    onSwitchNovel: (Long) -> Unit = {}
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val novel by repository.observeNovel(novelId).collectAsState(initial = null)
    val chapters by repository.observeChapters(novelId).collectAsState(initial = emptyList())
    val categories by repository.observeCategories().collectAsState(initial = emptyList())

    var isRefreshing by remember { mutableStateOf(false) }
    var autoFetched by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showDownloadMenu by remember { mutableStateOf(false) }
    var showCustomDownloadDialog by remember { mutableStateOf(false) }
    var customDownloadCountText by remember { mutableStateOf("20") }
    var reverseOrder by remember { mutableStateOf(false) }
    var downloadingIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    // One-Tap Source Switch / Mirror state
    var showMirrorDialog by remember { mutableStateOf(false) }
    var mirrorLoading by remember { mutableStateOf(false) }
    var mirrorResults by remember { mutableStateOf<List<Pair<String, RemoteNovel>>>(emptyList()) }

    fun searchMirrors() {
        val current = novel ?: return
        showMirrorDialog = true
        mirrorLoading = true
        mirrorResults = emptyList()
        scope.launch {
            val others = repository.sourceRegistry.all().filter { it.id != current.sourceId }
            val found = mutableListOf<Pair<String, RemoteNovel>>()
            for (src in others) {
                val hits = runCatching { src.fetchSearch(current.title, 1) }.getOrDefault(emptyList())
                val best = hits.firstOrNull {
                    it.title.equals(current.title, ignoreCase = true)
                } ?: hits.firstOrNull()
                if (best != null) found.add(src.name to best)
            }
            mirrorResults = found
            mirrorLoading = false
        }
    }

    val exportEpubLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/epub+zip")
    ) { uri ->
        val currentNovel = novel
        if (uri != null && currentNovel != null) {
            scope.launch {
                val res = EpubExporter.exportToUri(context, uri, currentNovel, chapters)
                res.onSuccess { count ->
                    Toast.makeText(context, "Exported $count chapter(s) to EPUB!", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, "Export failed: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {}

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun canDownloadNow(): Boolean {
        if (appSettings.downloadOnWifiOnly && !NetworkUtils.isOnUnmeteredWifi(context)) {
            Toast.makeText(
                context,
                "Wi-Fi only downloads enabled. Connect to Wi-Fi or turn it off in Settings.",
                Toast.LENGTH_LONG
            ).show()
            return false
        }
        return true
    }

    fun startBatchDownload(targets: List<com.zerrio.app.data.model.ChapterEntity>) {
        if (targets.isEmpty()) {
            Toast.makeText(context, "All chapters already downloaded", Toast.LENGTH_SHORT).show()
            return
        }
        if (!canDownloadNow()) return
        ensureNotificationPermission()
        val novelTitle = novel?.title ?: "Novel"
        scope.launch {
            Toast.makeText(context, "Downloading ${targets.size} chapter(s)...", Toast.LENGTH_SHORT).show()
            var ok = 0
            targets.forEachIndexed { idx, ch ->
                DownloadNotifier.showProgress(
                    context = context,
                    novelTitle = novelTitle,
                    chapterTitle = ch.title,
                    completed = idx,
                    total = targets.size
                )
                downloadingIds = downloadingIds + ch.id
                if (repository.downloadChapter(ch.id).isSuccess) ok++
                downloadingIds = downloadingIds - ch.id
            }
            DownloadNotifier.showComplete(
                context = context,
                novelTitle = novelTitle,
                succeeded = ok,
                total = targets.size
            )
            Toast.makeText(context, "Downloaded $ok/${targets.size} chapter(s)", Toast.LENGTH_SHORT).show()
        }
    }

    fun downloadNextChapters(count: Int?) {
        val pending = chapters.filter { !it.isRead && !it.isDownloaded }
            .ifEmpty { chapters.filter { !it.isDownloaded } }
        val targets = if (count != null) pending.take(count) else pending
        startBatchDownload(targets)
    }
    var synopsisExpanded by remember { mutableStateOf(false) }

    // Komikku-style multi-select & range-select state
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var lastAnchorIndex by remember { mutableStateOf<Int?>(null) }
    val inSelectionMode = selectedIds.isNotEmpty()

    // Automatically fetch details & chapters once if the novel has no chapters yet
    LaunchedEffect(novelId) {
        if (!autoFetched && repository.getChaptersForNovel(novelId).isEmpty()) {
            autoFetched = true
            isRefreshing = true
            val res = repository.refreshNovelAndChapters(novelId)
            isRefreshing = false
            res.onFailure { err ->
                Toast.makeText(context, "Could not load chapters: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val displayedChapters = remember(chapters, reverseOrder) {
        if (reverseOrder) chapters.reversed() else chapters
    }

    val selectedChapters = remember(displayedChapters, selectedIds) {
        displayedChapters.filter { selectedIds.contains(it.id) }
    }

    val allSelectedBookmarked = remember(selectedChapters) {
        selectedChapters.isNotEmpty() && selectedChapters.all { it.isBookmarked }
    }

    fun clearSelection() {
        selectedIds = emptySet()
        lastAnchorIndex = null
    }

    val screenBg = MaterialTheme.colorScheme.background
    val currentNovelBackdropUrl = novel?.coverUrl

    Box(modifier = Modifier.fillMaxSize().background(screenBg)) {
        // Full-bleed blurred cover backdrop extending behind status bar & TopAppBar
        if (!currentNovelBackdropUrl.isNullOrBlank() && !inSelectionMode) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
            ) {
                AsyncImage(
                    model = currentNovelBackdropUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.34f,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(26.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to screenBg.copy(alpha = 0.28f),
                                    0.55f to screenBg.copy(alpha = 0.68f),
                                    1.0f to screenBg
                                )
                            )
                        )
                )
            }
        }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            if (inSelectionMode) {
                TopAppBar(
                    title = { Text("${selectedIds.size} selected", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { clearSelection() }) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel selection")
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            selectedIds = displayedChapters.map { it.id }.toSet()
                        }) {
                            Icon(Icons.Default.SelectAll, contentDescription = "Select all")
                        }
                        IconButton(onClick = {
                            val allIds = displayedChapters.map { it.id }.toSet()
                            selectedIds = allIds - selectedIds
                        }) {
                            Icon(Icons.Default.FlipToBack, contentDescription = "Invert selection")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            novel?.title ?: "Novel",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(
                            enabled = !isRefreshing,
                            onClick = {
                                scope.launch {
                                    isRefreshing = true
                                    val res = repository.refreshNovelAndChapters(novelId)
                                    isRefreshing = false
                                    res.onSuccess { count ->
                                        Toast.makeText(
                                            context,
                                            if (count > 0) "Found $count new chapters" else "Up to date",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }.onFailure { err ->
                                        Toast.makeText(context, "Refresh failed: ${err.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.width(20.dp).height(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh chapters")
                            }
                        }
                        Box {
                            IconButton(onClick = { showDownloadMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Download options")
                            }
                            DropdownMenu(
                                expanded = showDownloadMenu,
                                onDismissRequest = { showDownloadMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Download next chapter") },
                                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                                    onClick = {
                                        showDownloadMenu = false
                                        downloadNextChapters(1)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Download next 5 chapters") },
                                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                                    onClick = {
                                        showDownloadMenu = false
                                        downloadNextChapters(5)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Download next 10 chapters") },
                                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                                    onClick = {
                                        showDownloadMenu = false
                                        downloadNextChapters(10)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Download custom...") },
                                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                                    onClick = {
                                        showDownloadMenu = false
                                        showCustomDownloadDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Download all unread") },
                                    leadingIcon = { Icon(Icons.Default.DownloadDone, contentDescription = null) },
                                    onClick = {
                                        showDownloadMenu = false
                                        downloadNextChapters(null)
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Export as EPUB") },
                                    leadingIcon = { Icon(Icons.Default.Bookmark, contentDescription = null) },
                                    onClick = {
                                        showDownloadMenu = false
                                        val safeName = (novel?.title ?: "novel")
                                            .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
                                            .take(60)
                                        exportEpubLauncher.launch("$safeName.epub")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Switch source / Mirror") },
                                    leadingIcon = { Icon(Icons.Default.SwapHoriz, contentDescription = null) },
                                    onClick = {
                                        showDownloadMenu = false
                                        searchMirrors()
                                    }
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = inSelectionMode,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                Surface(
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Bookmark / Unbookmark
                        IconButton(onClick = {
                            val ids = selectedIds.toList()
                            val targetBookmark = !allSelectedBookmarked
                            scope.launch {
                                repository.setChaptersBookmarkedBatch(ids, targetBookmark)
                                Toast.makeText(
                                    context,
                                    if (targetBookmark) "Bookmarked ${ids.size}" else "Removed bookmark",
                                    Toast.LENGTH_SHORT
                                ).show()
                                clearSelection()
                            }
                        }) {
                            Icon(
                                if (allSelectedBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = if (allSelectedBookmarked) "Unbookmark" else "Bookmark"
                            )
                        }

                        // Mark as Read
                        IconButton(onClick = {
                            val ids = selectedIds.toList()
                            scope.launch {
                                repository.setChaptersReadBatch(ids, true)
                                if (appSettings.removeDownloadAfterRead) {
                                    repository.deleteChapterDownloadsBatch(ids)
                                }
                                Toast.makeText(context, "Marked ${ids.size} read", Toast.LENGTH_SHORT).show()
                                clearSelection()
                            }
                        }) {
                            Icon(Icons.Default.DoneAll, contentDescription = "Mark as read")
                        }

                        // Mark as Unread
                        IconButton(onClick = {
                            val ids = selectedIds.toList()
                            scope.launch {
                                repository.setChaptersReadBatch(ids, false)
                                Toast.makeText(context, "Marked ${ids.size} unread", Toast.LENGTH_SHORT).show()
                                clearSelection()
                            }
                        }) {
                            Icon(Icons.Default.RemoveDone, contentDescription = "Mark as unread")
                        }

                        // Download Selected
                        IconButton(onClick = {
                            val targets = selectedChapters
                            clearSelection()
                            startBatchDownload(targets)
                        }) {
                            Icon(Icons.Default.Download, contentDescription = "Download selected")
                        }

                        // Delete Downloads
                        IconButton(onClick = {
                            val ids = selectedIds.toList()
                            scope.launch {
                                repository.deleteChapterDownloadsBatch(ids)
                                Toast.makeText(context, "Deleted downloads", Toast.LENGTH_SHORT).show()
                                clearSelection()
                            }
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete downloads")
                        }
                    }
                }
            }
        }
    ) { padding ->
        val currentNovel = novel
        if (currentNovel == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val listState = rememberLazyListState()
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                if (!isRefreshing) {
                    scope.launch {
                        isRefreshing = true
                        val res = repository.refreshNovelAndChapters(novelId)
                        isRefreshing = false
                        res.onSuccess { count ->
                            Toast.makeText(
                                context,
                                if (count > 0) "Found $count new chapters" else "Up to date",
                                Toast.LENGTH_SHORT
                            ).show()
                        }.onFailure { err ->
                            Toast.makeText(context, "Refresh failed: ${err.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    NovelCover(
                        title = currentNovel.title,
                        coverUrl = currentNovel.coverUrl,
                        cornerRadiusDp = appSettings.coverCornerRadiusDp,
                        modifier = Modifier.width(110.dp)
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentNovel.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (currentNovel.author.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = currentNovel.author,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = currentNovel.status.name.lowercase().replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.combinedClickable(
                                    onClick = {
                                        scope.launch {
                                            repository.toggleInLibrary(novelId, !currentNovel.inLibrary)
                                        }
                                    },
                                    onLongClick = { showCategoryDialog = true }
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (currentNovel.inLibrary) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = null
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (currentNovel.inLibrary) "In Library" else "Add",
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            if (currentNovel.inLibrary && categories.isNotEmpty()) {
                                Box {
                                    OutlinedButton(onClick = { showCategoryMenu = true }) {
                                        Text(
                                            text = categories.firstOrNull { it.id == currentNovel.categoryId }?.name ?: "Category",
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showCategoryMenu,
                                        onDismissRequest = { showCategoryMenu = false }
                                    ) {
                                        categories.forEach { cat ->
                                            DropdownMenuItem(
                                                text = { Text(cat.name) },
                                                onClick = {
                                                    scope.launch {
                                                        repository.setNovelCategory(novelId, cat.id)
                                                    }
                                                    showCategoryMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (currentNovel.description.isNotBlank()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(animationSpec = tween(220, easing = FastOutSlowInEasing))
                            .clickable { synopsisExpanded = !synopsisExpanded }
                            .padding(horizontal = 16.dp)
                    ) {
                        val cleanDesc = remember(currentNovel.description) {
                            org.jsoup.parser.Parser.unescapeEntities(currentNovel.description, false).trim()
                        }
                        Text(
                            text = cleanDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (synopsisExpanded) Int.MAX_VALUE else 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (currentNovel.description.length > 180) {
                            Text(
                                text = if (synopsisExpanded) "Show less" else "Read more",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }

            if (currentNovel.genres.isNotBlank()) {
                val parsedGenres = currentNovel.genres
                    .split(Regex("[,;|]"))
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinctBy { it.lowercase() }
                if (parsedGenres.isNotEmpty()) {
                    item {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            parsedGenres.forEach { tag ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                val nextChapter = chapters.firstOrNull { !it.isRead } ?: chapters.firstOrNull()
                if (nextChapter != null) {
                    Button(
                        onClick = { onOpenReader(novelId, nextChapter.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (nextChapter.isRead) "Read Again" else "Continue: ${nextChapter.title}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${chapters.size} chapters",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row {
                        TextButton(onClick = {
                            clearSelection()
                            reverseOrder = !reverseOrder
                        }) {
                            Text(if (reverseOrder) "Newest" else "Oldest")
                        }
                        TextButton(onClick = {
                            scope.launch {
                                repository.markAllChaptersRead(novelId)
                                Toast.makeText(context, "Marked all as read", Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("All read")
                        }
                    }
                }
                HorizontalDivider()
            }

            itemsIndexed(displayedChapters, key = { _, ch -> ch.id }) { index, chapter ->
                val isSelected = selectedIds.contains(chapter.id)
                val rowBg = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                } else {
                    Color.Transparent
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rowBg)
                        .combinedClickable(
                            onClick = {
                                if (inSelectionMode) {
                                    selectedIds = if (isSelected) {
                                        selectedIds - chapter.id
                                    } else {
                                        selectedIds + chapter.id
                                    }
                                    lastAnchorIndex = index
                                } else {
                                    onOpenReader(novelId, chapter.id)
                                }
                            },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                val anchor = lastAnchorIndex
                                if (!inSelectionMode || anchor == null) {
                                    selectedIds = selectedIds + chapter.id
                                    lastAnchorIndex = index
                                } else {
                                    // Range select inclusive between anchor and current long-pressed index
                                    val start = min(anchor, index)
                                    val end = max(anchor, index)
                                    val rangeIds = displayedChapters.subList(start, end + 1).map { it.id }
                                    selectedIds = selectedIds + rangeIds
                                    lastAnchorIndex = index
                                }
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = chapter.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (chapter.isRead) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            fontWeight = if (chapter.isRead) FontWeight.Normal else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = {
                        scope.launch {
                            repository.setChapterBookmarked(chapter.id, !chapter.isBookmarked)
                        }
                    }) {
                        Icon(
                            if (chapter.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = if (chapter.isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val isDownloading = downloadingIds.contains(chapter.id)
                    IconButton(
                        enabled = !isDownloading,
                        onClick = {
                            scope.launch {
                                if (chapter.isDownloaded) {
                                    repository.deleteChapterDownload(chapter.id)
                                } else {
                                    if (!canDownloadNow()) return@launch
                                    downloadingIds = downloadingIds + chapter.id
                                    val res = repository.downloadChapter(chapter.id)
                                    downloadingIds = downloadingIds - chapter.id
                                    res.onSuccess {
                                        Toast.makeText(context, "Downloaded", Toast.LENGTH_SHORT).show()
                                    }.onFailure { err ->
                                        Toast.makeText(context, "Failed: ${err.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                    ) {
                        AnimatedContent(
                            targetState = when {
                                isDownloading -> 1
                                chapter.isDownloaded -> 2
                                else -> 0
                            },
                            transitionSpec = {
                                (fadeIn(tween(150)) + scaleIn(initialScale = 0.7f, animationSpec = tween(150)))
                                    .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.7f, animationSpec = tween(120)))
                            },
                            label = "download_icon_anim"
                        ) { dlState ->
                            when (dlState) {
                                1 -> CircularProgressIndicator(
                                    modifier = Modifier.width(20.dp).height(20.dp),
                                    strokeWidth = 2.2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                2 -> Icon(
                                    Icons.Default.DownloadDone,
                                    contentDescription = "Downloaded",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                else -> Icon(
                                    Icons.Default.Download,
                                    contentDescription = "Download",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
            LazyListFastScrollBar(
                listState = listState,
                headerItemCount = 3,
                labelProvider = { idx ->
                    val ch = displayedChapters.getOrNull(idx)
                    ch?.let { "Ch. ${it.chapterNumber.toInt()}" }
                },
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }
    } // Close full-bleed backdrop Box

    if (showCategoryDialog && novel != null) {
        val currentNovel = novel!!
        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            title = { Text(if (currentNovel.inLibrary) "Set category" else "Add to category") },
            text = {
                Column {
                    categories.forEach { cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        if (!currentNovel.inLibrary) {
                                            repository.toggleInLibrary(novelId, true)
                                        }
                                        repository.setNovelCategory(novelId, cat.id)
                                        showCategoryDialog = false
                                        Toast.makeText(
                                            context,
                                            if (currentNovel.inLibrary) "Moved to ${cat.name}" else "Added to ${cat.name}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = currentNovel.inLibrary && currentNovel.categoryId == cat.id,
                                onClick = null
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(cat.name, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCategoryDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showCustomDownloadDialog) {
        AlertDialog(
            onDismissRequest = { showCustomDownloadDialog = false },
            title = { Text("Download chapters") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = customDownloadCountText,
                    onValueChange = { value ->
                        customDownloadCountText = value.filter { it.isDigit() }
                    },
                    label = { Text("Number of chapters") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val count = customDownloadCountText.toIntOrNull()
                    if (count != null && count > 0) {
                        showCustomDownloadDialog = false
                        downloadNextChapters(count)
                    } else {
                        Toast.makeText(context, "Enter a valid number", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("Download")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDownloadDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showMirrorDialog) {
        AlertDialog(
            onDismissRequest = { showMirrorDialog = false },
            title = { Text("Switch source") },
            text = {
                when {
                    mirrorLoading -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.width(24.dp).height(24.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(12.dp))
                            Text("Searching other sources...")
                        }
                    }
                    mirrorResults.isEmpty() -> {
                        Text(
                            "No matching novel found on the other built-in sources.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            mirrorResults.forEach { (sourceName, remote) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showMirrorDialog = false
                                            scope.launch {
                                                val newId = repository.getOrInsertRemoteNovel(remote)
                                                if (newId > 0) onSwitchNovel(newId)
                                            }
                                        }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NovelCover(
                                        title = remote.title,
                                        coverUrl = remote.coverUrl,
                                        showFallbackTitle = false,
                                        modifier = Modifier.width(42.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = remote.title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = sourceName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Icon(Icons.Default.SwapHoriz, contentDescription = null)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMirrorDialog = false }) { Text("Close") }
            }
        )
    }
}
