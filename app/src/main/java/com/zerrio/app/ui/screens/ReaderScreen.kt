package com.zerrio.app.ui.screens

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerrio.app.data.ZerrioRepository
import com.zerrio.app.data.model.ChapterEntity
import com.zerrio.app.data.preferences.AppSettings
import com.zerrio.app.data.preferences.PreferencesRepository
import com.zerrio.app.data.preferences.ReaderFont
import com.zerrio.app.data.preferences.ReaderSettings
import com.zerrio.app.data.preferences.ReaderTextAlign
import com.zerrio.app.data.preferences.ReaderTheme
import com.zerrio.app.data.preferences.parseHexColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    novelId: Long,
    initialChapterId: Long,
    repository: ZerrioRepository,
    preferences: PreferencesRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by preferences.readerSettings.collectAsState(initial = ReaderSettings())
    val appSettings by preferences.appSettings.collectAsState(initial = AppSettings())
    val scrollState = rememberScrollState()

    var chapters by remember { mutableStateOf<List<ChapterEntity>>(emptyList()) }
    var currentChapterId by remember { mutableStateOf(initialChapterId) }
    var chapterText by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var pendingRestoreOffset by remember { mutableIntStateOf(0) }
    var showBars by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    // Text-to-Speech (Audiobook mode: auto-advance + sleep timer + notification)
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var autoContinueTts by remember { mutableStateOf(false) }
    var sleepTimerMinutes by remember { mutableIntStateOf(0) } // 0 = off
    var sleepRemainingSec by remember { mutableIntStateOf(0) }
    var activeParagraphIndex by remember { mutableIntStateOf(-1) }
    val paragraphOffsets = remember(currentChapterId) { mutableStateMapOf<Int, Int>() }
    val paragraphs = remember(chapterText) {
        chapterText.orEmpty().split("\n\n").map { it.trim() }.filter { it.isNotBlank() }
    }

    fun clearTtsNotification() {
        runCatching { NotificationManagerCompat.from(context).cancel(3001) }
    }

    fun showTtsNotification(title: String) {
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.createNotificationChannel(
                    NotificationChannel("zerrio_tts", "Read Aloud (TTS)", NotificationManager.IMPORTANCE_LOW).apply {
                        setShowBadge(false)
                    }
                )
            }
            val n = NotificationCompat.Builder(context, "zerrio_tts")
                .setSmallIcon(com.zerrio.app.R.drawable.ic_launcher_foreground)
                .setContentTitle("Zerrio Audiobook")
                .setContentText("Reading: $title")
                .setOngoing(true)
                .setSilent(true)
                .build()
            NotificationManagerCompat.from(context).notify(3001, n)
        }
    }

    // Sleep timer countdown
    LaunchedEffect(sleepTimerMinutes, isSpeaking) {
        if (sleepTimerMinutes <= 0 || !isSpeaking) {
            sleepRemainingSec = if (sleepTimerMinutes > 0) sleepTimerMinutes * 60 else 0
            return@LaunchedEffect
        }
        sleepRemainingSec = sleepTimerMinutes * 60
        while (sleepRemainingSec > 0 && isSpeaking) {
            delay(1000)
            sleepRemainingSec--
        }
        if (sleepRemainingSec <= 0 && isSpeaking) {
            tts?.stop()
            isSpeaking = false
            autoContinueTts = false
            activeParagraphIndex = -1
            sleepTimerMinutes = 0
            clearTtsNotification()
            Toast.makeText(context, "Sleep timer finished — paused playback.", Toast.LENGTH_SHORT).show()
        }
    }

    // Smoothly auto-scroll to keep the currently spoken paragraph comfortably in view
    LaunchedEffect(activeParagraphIndex) {
        if (activeParagraphIndex >= 0) {
            val targetY = paragraphOffsets[activeParagraphIndex]
            if (targetY != null) {
                val desired = (targetY - 260).coerceAtLeast(0).coerceAtMost(scrollState.maxValue)
                scrollState.animateScrollTo(desired)
            }
        }
    }

    DisposableEffect(Unit) {
        var engineRef: TextToSpeech? = null
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val langRes = engineRef?.setLanguage(Locale.getDefault())
                if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engineRef?.language = Locale.US
                }
                ttsReady = true
            } else {
                ttsReady = false
            }
        }
        engineRef = engine
        tts = engine
        onDispose {
            engine.stop()
            engine.shutdown()
            clearTtsNotification()
        }
    }

    // Keep screen on toggle
    DisposableEffect(settings.keepScreenOn) {
        val window = (context as? Activity)?.window
        if (settings.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Immersive fullscreen reading mode: hide system status bar while reading,
    // show it when reader overlay bars are toggled on, and restore on exit.
    LaunchedEffect(showBars) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (showBars) {
            controller.show(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.statusBars())
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            val window = (context as? Activity)?.window ?: return@onDispose
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
    }

    // Load chapter list
    LaunchedEffect(novelId) {
        chapters = repository.getChaptersForNovel(novelId)
    }

    val currentIndex = chapters.indexOfFirst { it.id == currentChapterId }
    val currentChapter = chapters.getOrNull(currentIndex)
    val prevChapter = if (currentIndex > 0) chapters.getOrNull(currentIndex - 1) else null
    val nextChapter = if (currentIndex in 0 until chapters.lastIndex) chapters.getOrNull(currentIndex + 1) else null

    // Load active chapter content and restore last saved scroll position
    LaunchedEffect(currentChapterId) {
        tts?.stop()
        isSpeaking = false
        activeParagraphIndex = -1
        isLoading = true
        errorMessage = null
        val savedOffset = repository.getChapterById(currentChapterId)?.lastScrollOffset ?: 0
        val res = repository.loadChapterContent(currentChapterId)
        res.onSuccess { text ->
            chapterText = text
            pendingRestoreOffset = savedOffset
            repository.saveReadingProgress(novelId, currentChapterId, savedOffset)
        }.onFailure { err ->
            errorMessage = err.message ?: "Failed to load chapter"
        }
        isLoading = false
    }

    fun startTtsForCurrentChapter() {
        val engine = tts ?: return
        if (!ttsReady || paragraphs.isEmpty()) return
        engine.setSpeechRate(settings.ttsRate)
        val prefix = "ch_${currentChapterId}_p_"
        val lastUtteranceId = "$prefix${paragraphs.lastIndex}"
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val idx = utteranceId?.removePrefix(prefix)?.toIntOrNull()
                if (idx != null) activeParagraphIndex = idx
            }
            override fun onDone(utteranceId: String?) {
                if (utteranceId == lastUtteranceId) {
                    val next = nextChapter
                    if (next != null) {
                        autoContinueTts = true
                        scope.launch {
                            repository.setChapterRead(currentChapterId, true)
                            if (appSettings.removeDownloadAfterRead) {
                                repository.deleteChapterDownload(currentChapterId)
                            }
                            currentChapterId = next.id
                        }
                    } else {
                        isSpeaking = false
                        autoContinueTts = false
                        activeParagraphIndex = -1
                        clearTtsNotification()
                    }
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                isSpeaking = false
                activeParagraphIndex = -1
                clearTtsNotification()
            }
        })
        var startedAny = false
        paragraphs.forEachIndexed { idx, para ->
            val chunk = if (para.length > 3500) para.take(3500) else para
            val mode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val res = engine.speak(chunk, mode, null, "$prefix$idx")
            if (res == TextToSpeech.SUCCESS) startedAny = true
        }
        if (startedAny) {
            isSpeaking = true
            activeParagraphIndex = 0
            showTtsNotification(currentChapter?.title ?: "Chapter")
        }
    }

    // Auto-resume TTS when advancing to next chapter
    LaunchedEffect(isLoading, chapterText, currentChapterId) {
        if (!isLoading && autoContinueTts && !chapterText.isNullOrBlank() && ttsReady) {
            autoContinueTts = false
            delay(150)
            startTtsForCurrentChapter()
        }
    }

    // Restore scroll position AFTER the chapter text is composed and measured
    LaunchedEffect(isLoading, currentChapterId) {
        if (!isLoading && chapterText != null && pendingRestoreOffset > 0) {
            delay(60)
            scrollState.scrollTo(pendingRestoreOffset.coerceIn(0, scrollState.maxValue))
            pendingRestoreOffset = 0
        } else if (!isLoading && chapterText != null && pendingRestoreOffset == 0) {
            scrollState.scrollTo(0)
        }
    }

    // Mark read, auto-delete download if enabled, & save progress as user scrolls
    LaunchedEffect(scrollState.value, scrollState.maxValue, currentChapterId) {
        if (!isLoading && chapterText != null && scrollState.maxValue > 0) {
            val progress = scrollState.value.toFloat() / scrollState.maxValue.toFloat()
            if (progress >= 0.92f) {
                repository.setChapterRead(currentChapterId, true)
                if (appSettings.removeDownloadAfterRead) {
                    repository.deleteChapterDownload(currentChapterId)
                }
            }
            delay(600)
            repository.saveReadingProgress(novelId, currentChapterId, scrollState.value)
        }
    }

    val appScheme = MaterialTheme.colorScheme
    val bgColor = when {
        settings.useCustomTheme -> parseHexColor(settings.customBgHex, appScheme.background)
        settings.theme == ReaderTheme.APP -> appScheme.background
        else -> settings.theme.backgroundColor
    }
    val fgColor = when {
        settings.useCustomTheme -> parseHexColor(settings.customTextHex, appScheme.onBackground)
        settings.theme == ReaderTheme.APP -> appScheme.onBackground
        else -> settings.theme.textColor
    }
    val surfaceColor = when {
        settings.useCustomTheme -> bgColor.copy(alpha = 0.94f)
        settings.theme == ReaderTheme.APP -> appScheme.surfaceVariant
        else -> settings.theme.surfaceColor
    }

    val fontFamily = settings.resolveFontFamily()
    val textAlign = settings.textAlign.toComposeAlign()

    val fontImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val fontsDir = java.io.File(context.filesDir, "custom_fonts").apply { mkdirs() }
                    val fileName = "custom_${System.currentTimeMillis()}.ttf"
                    val outFile = java.io.File(fontsDir, fileName)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        outFile.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Could not read font file")
                    // Validate it loads as a Typeface
                    android.graphics.Typeface.createFromFile(outFile)
                    val displayName = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Custom"
                    preferences.updateReaderSettings {
                        it.copy(
                            useCustomFont = true,
                            customFontPath = outFile.absolutePath,
                            customFontName = displayName.take(18)
                        )
                    }
                    displayName
                }.onSuccess { name ->
                    Toast.makeText(context, "Imported font: $name", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, "Invalid font file: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val scrollProgress = if (scrollState.maxValue > 0) {
        (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            errorMessage != null -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(errorMessage!!, color = fgColor)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onBack) { Text("Back") }
                    }
                }
            }
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { showBars = !showBars }
                        .verticalScroll(scrollState)
                        .padding(
                            horizontal = settings.horizontalPaddingDp.dp,
                            vertical = 84.dp
                        )
                ) {
                    Text(
                        text = currentChapter?.title ?: "Chapter",
                        color = fgColor,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (settings.fontSizeSp + 5f).sp,
                        lineHeight = ((settings.fontSizeSp + 5f) * 1.3f).sp
                    )
                    Spacer(Modifier.height(24.dp))

                    val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    paragraphs.forEachIndexed { idx, para ->
                        val isActivePara = isSpeaking && activeParagraphIndex == idx
                        Text(
                            text = para,
                            color = fgColor,
                            fontFamily = fontFamily,
                            textAlign = textAlign,
                            fontSize = settings.fontSizeSp.sp,
                            lineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coords ->
                                    paragraphOffsets[idx] = coords.positionInParent().y.toInt()
                                }
                                .padding(bottom = (settings.fontSizeSp * settings.paragraphSpacingMultiplier).dp)
                                .then(
                                    if (isActivePara) {
                                        Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(highlightColor)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    } else {
                                        Modifier
                                    }
                                )
                        )
                    }

                    Spacer(Modifier.height(28.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            enabled = prevChapter != null,
                            onClick = { prevChapter?.let { currentChapterId = it.id } },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Previous")
                        }
                        Button(
                            enabled = nextChapter != null,
                            onClick = {
                                scope.launch {
                                    repository.setChapterRead(currentChapterId, true)
                                    nextChapter?.let { currentChapterId = it.id }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Next Chapter")
                        }
                    }
                }
            }
        }

        // Top Overlay Bar
        AnimatedVisibility(
            visible = showBars,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            TopAppBar(
                title = {
                    Text(
                        text = currentChapter?.title ?: "Reader",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = fgColor
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = fgColor)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = surfaceColor.copy(alpha = 0.96f))
            )
        }

        // Bottom Overlay Bar
        AnimatedVisibility(
            visible = showBars,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(color = surfaceColor.copy(alpha = 0.96f), modifier = Modifier.fillMaxWidth()) {
                Column {
                    LinearProgressIndicator(
                        progress = { scrollProgress },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isSpeaking && paragraphs.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Audiobook • Paragraph ${(activeParagraphIndex + 1).coerceAtLeast(1)}/${paragraphs.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (sleepRemainingSec > 0) {
                                val mins = sleepRemainingSec / 60
                                val secs = sleepRemainingSec % 60
                                Text(
                                    text = "Sleep %d:%02d".format(mins, secs),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = fgColor.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            enabled = prevChapter != null,
                            onClick = { prevChapter?.let { currentChapterId = it.id } }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous chapter",
                                tint = fgColor
                            )
                        }

                        IconButton(onClick = {
                            val engine = tts
                            val body = chapterText
                            if (engine == null || !ttsReady) {
                                Toast.makeText(
                                    context,
                                    "TTS engine is still loading or unavailable on this device.",
                                    Toast.LENGTH_SHORT
                                ).show()
                                return@IconButton
                            }
                            if (body.isNullOrBlank()) return@IconButton
                            if (isSpeaking) {
                                engine.stop()
                                isSpeaking = false
                                autoContinueTts = false
                                activeParagraphIndex = -1
                                clearTtsNotification()
                            } else {
                                startTtsForCurrentChapter()
                                Toast.makeText(context, "Audiobook mode started", Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(
                                if (isSpeaking) Icons.Default.Stop else Icons.Default.RecordVoiceOver,
                                contentDescription = if (isSpeaking) "Stop TTS" else "Read aloud",
                                tint = if (isSpeaking) MaterialTheme.colorScheme.primary else fgColor
                            )
                        }

                        IconButton(onClick = { showSettingsSheet = true }) {
                            Icon(Icons.Default.Tune, contentDescription = "Reader settings", tint = fgColor)
                        }

                        IconButton(
                            enabled = nextChapter != null,
                            onClick = {
                                scope.launch {
                                    repository.setChapterRead(currentChapterId, true)
                                    nextChapter?.let { currentChapterId = it.id }
                                }
                            }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next chapter",
                                tint = fgColor
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = sheetState,
            scrimColor = Color.Transparent,
            containerColor = surfaceColor.copy(alpha = 0.98f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.45f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Reader Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                // Estimated reading time remaining (~220 words/min)
                val wordCount = remember(chapterText) {
                    chapterText.orEmpty().split(Regex("\\s+")).count { it.isNotBlank() }
                }
                if (wordCount > 0) {
                    val totalMins = (wordCount / 220f).coerceAtLeast(1f)
                    val leftMins = (totalMins * (1f - scrollProgress)).toInt().coerceAtLeast(1)
                    Text(
                        text = "$wordCount words • ~$leftMins min left in chapter",
                        style = MaterialTheme.typography.labelSmall,
                        color = fgColor.copy(alpha = 0.7f)
                    )
                }

                Text("Quick presets", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = false,
                            onClick = {
                                scope.launch {
                                    preferences.updateReaderSettings {
                                        it.copy(
                                            theme = ReaderTheme.AMOLED,
                                            useCustomTheme = false,
                                            font = ReaderFont.LITERATA,
                                            useCustomFont = false,
                                            fontSizeSp = 18f,
                                            lineHeightMultiplier = 1.65f,
                                            textAlign = ReaderTextAlign.JUSTIFY
                                        )
                                    }
                                }
                            },
                            label = { Text("Night Owl") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = {
                                scope.launch {
                                    preferences.updateReaderSettings {
                                        it.copy(
                                            theme = ReaderTheme.PAPER,
                                            useCustomTheme = false,
                                            font = ReaderFont.LORA,
                                            useCustomFont = false,
                                            fontSizeSp = 19f,
                                            lineHeightMultiplier = 1.6f,
                                            textAlign = ReaderTextAlign.LEFT
                                        )
                                    }
                                }
                            },
                            label = { Text("Paper") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = {
                                scope.launch {
                                    preferences.updateReaderSettings {
                                        it.copy(
                                            theme = ReaderTheme.LIGHT,
                                            useCustomTheme = false,
                                            font = ReaderFont.CRIMSON,
                                            useCustomFont = false,
                                            fontSizeSp = 19f,
                                            lineHeightMultiplier = 1.5f,
                                            textAlign = ReaderTextAlign.JUSTIFY
                                        )
                                    }
                                }
                            },
                            label = { Text("E-Ink Crisp") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = {
                                scope.launch {
                                    preferences.updateReaderSettings {
                                        it.copy(
                                            theme = ReaderTheme.APP,
                                            useCustomTheme = false,
                                            font = ReaderFont.JETBRAINS,
                                            useCustomFont = false,
                                            fontSizeSp = 16f,
                                            lineHeightMultiplier = 1.6f,
                                            textAlign = ReaderTextAlign.LEFT
                                        )
                                    }
                                }
                            },
                            label = { Text("Focus Mono") }
                        )
                    }
                }

                Text("Theme", style = MaterialTheme.typography.labelLarge)
                ReaderThemeSwatchRow(
                    selected = settings.theme,
                    useCustomTheme = settings.useCustomTheme,
                    customBgHex = settings.customBgHex,
                    customTextHex = settings.customTextHex,
                    onSelect = { theme ->
                        scope.launch {
                            preferences.updateReaderSettings {
                                it.copy(theme = theme, useCustomTheme = false)
                            }
                        }
                    },
                    onSaveCustom = { bgHex, textHex ->
                        scope.launch {
                            preferences.updateReaderSettings {
                                it.copy(
                                    useCustomTheme = true,
                                    customBgHex = bgHex,
                                    customTextHex = textHex
                                )
                            }
                        }
                    }
                )

                Text("Font", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = settings.useCustomFont,
                            onClick = { fontImportLauncher.launch(arrayOf("*/*")) },
                            label = {
                                Text(
                                    if (settings.customFontName.isNotBlank()) "+ ${settings.customFontName}"
                                    else "+ Import .ttf"
                                )
                            }
                        )
                    }
                    items(ReaderFont.entries) { font ->
                        FilterChip(
                            selected = !settings.useCustomFont && settings.font == font,
                            onClick = {
                                scope.launch {
                                    preferences.updateReaderSettings {
                                        it.copy(font = font, useCustomFont = false)
                                    }
                                }
                            },
                            label = { Text(font.label, fontFamily = font.toFontFamily()) }
                        )
                    }
                }

                Text("Text align", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReaderTextAlign.entries.forEach { align ->
                        FilterChip(
                            selected = settings.textAlign == align,
                            onClick = { scope.launch { preferences.updateReaderSettings { it.copy(textAlign = align) } } },
                            label = { Text(align.label) }
                        )
                    }
                }

                Text("Font size: ${settings.fontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = settings.fontSizeSp,
                    onValueChange = { v -> scope.launch { preferences.updateReaderSettings { it.copy(fontSizeSp = v) } } },
                    valueRange = 12f..30f
                )

                Text("Line spacing: ${"%.2f".format(settings.lineHeightMultiplier)}x", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = settings.lineHeightMultiplier,
                    onValueChange = { v -> scope.launch { preferences.updateReaderSettings { it.copy(lineHeightMultiplier = v) } } },
                    valueRange = 1.15f..2.2f
                )

                Text("Paragraph spacing: ${"%.2f".format(settings.paragraphSpacingMultiplier)}x", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = settings.paragraphSpacingMultiplier,
                    onValueChange = { v -> scope.launch { preferences.updateReaderSettings { it.copy(paragraphSpacingMultiplier = v) } } },
                    valueRange = 0.25f..1.8f
                )

                Text("Side margins: ${settings.horizontalPaddingDp} dp", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = settings.horizontalPaddingDp.toFloat(),
                    onValueChange = { v -> scope.launch { preferences.updateReaderSettings { it.copy(horizontalPaddingDp = v.toInt()) } } },
                    valueRange = 8f..40f
                )

                Text("TTS speed: ${"%.1f".format(settings.ttsRate)}x", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = settings.ttsRate,
                    onValueChange = { v ->
                        tts?.setSpeechRate(v)
                        scope.launch { preferences.updateReaderSettings { it.copy(ttsRate = v) } }
                    },
                    valueRange = 0.6f..2.0f
                )

                Text("Audiobook sleep timer", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Off", 15 to "15m", 30 to "30m", 60 to "60m").forEach { (mins, label) ->
                        FilterChip(
                            selected = sleepTimerMinutes == mins,
                            onClick = {
                                sleepTimerMinutes = mins
                                Toast.makeText(
                                    context,
                                    if (mins == 0) "Sleep timer off" else "Sleep timer set for $label",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            label = { Text(label) },
                            leadingIcon = if (mins > 0 && sleepTimerMinutes == mins) {
                                { Icon(Icons.Default.Timer, contentDescription = null) }
                            } else null
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Keep screen on")
                    Switch(
                        checked = settings.keepScreenOn,
                        onCheckedChange = { checked ->
                            scope.launch { preferences.updateReaderSettings { it.copy(keepScreenOn = checked) } }
                        }
                    )
                }
            }
        }
    }
}

/**
 * LNReader-style circular `Aa` swatch row for selecting reader color themes,
 * plus an editable Custom theme swatch at the end.
 */
@Composable
fun ReaderThemeSwatchRow(
    selected: ReaderTheme,
    useCustomTheme: Boolean = false,
    customBgHex: String = "#1B1B2F",
    customTextHex: String = "#E8E8F0",
    onSelect: (ReaderTheme) -> Unit,
    onSaveCustom: ((bgHex: String, textHex: String) -> Unit)? = null
) {
    var showCustomDialog by remember { mutableStateOf(false) }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onSaveCustom != null) {
            item {
                val cBg = parseHexColor(customBgHex, Color(0xFF1B1B2F))
                val cFg = parseHexColor(customTextHex, Color(0xFFE8E8F0))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { showCustomDialog = true }
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(cBg)
                            .border(
                                width = if (useCustomTheme) 3.dp else 1.dp,
                                color = if (useCustomTheme) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.Gray.copy(alpha = 0.5f)
                                },
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Custom theme",
                            tint = cFg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Custom",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (useCustomTheme) FontWeight.Bold else FontWeight.Normal,
                        color = if (useCustomTheme) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }

        items(ReaderTheme.entries) { theme ->
            val isSelected = !useCustomTheme && selected == theme
            val swatchBg = if (theme == ReaderTheme.APP) MaterialTheme.colorScheme.background else theme.backgroundColor
            val swatchFg = if (theme == ReaderTheme.APP) MaterialTheme.colorScheme.onBackground else theme.textColor
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onSelect(theme) }
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(swatchBg)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Gray.copy(alpha = 0.4f)
                            },
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Aa",
                        color = swatchFg,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 15.sp
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = theme.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }

    if (showCustomDialog && onSaveCustom != null) {
        CustomReaderThemeDialog(
            initialBgHex = customBgHex,
            initialTextHex = customTextHex,
            onDismiss = { showCustomDialog = false },
            onSave = { bg, fg ->
                onSaveCustom(bg, fg)
                showCustomDialog = false
            }
        )
    }
}

private val QuickBgColors = listOf("#000000", "#14161E", "#1B1B2F", "#2B2420", "#FAF9F6", "#F4ECD8", "#DCE8DC", "#E7E3F0")
private val QuickTextColors = listOf("#FFFFFF", "#DCDFE8", "#B8BCC4", "#FFE4C4", "#1F1F1F", "#3E3224", "#253326", "#2B2638")

/**
 * Splits long chapter text into chunks safely below Android TTS's ~4,000-character utterance limit.
 */
private fun splitForTts(text: String, maxChunkSize: Int = 3000): List<String> {
    val paragraphs = text.split(Regex("\n+")).map { it.trim() }.filter { it.isNotBlank() }
    val chunks = mutableListOf<String>()
    val current = StringBuilder()
    for (p in paragraphs) {
        if (p.length > maxChunkSize) {
            if (current.isNotEmpty()) {
                chunks.add(current.toString())
                current.clear()
            }
            var start = 0
            while (start < p.length) {
                val end = (start + maxChunkSize).coerceAtMost(p.length)
                chunks.add(p.substring(start, end))
                start = end
            }
        } else if (current.length + p.length + 1 > maxChunkSize) {
            chunks.add(current.toString())
            current.clear()
            current.append(p)
        } else {
            if (current.isNotEmpty()) current.append(' ')
            current.append(p)
        }
    }
    if (current.isNotEmpty()) chunks.add(current.toString())
    return chunks
}

@Composable
private fun CustomReaderThemeDialog(
    initialBgHex: String,
    initialTextHex: String,
    onDismiss: () -> Unit,
    onSave: (bgHex: String, textHex: String) -> Unit
) {
    var bgHex by remember { mutableStateOf(initialBgHex) }
    var textHex by remember { mutableStateOf(initialTextHex) }
    val previewBg = parseHexColor(bgHex, Color(0xFF1B1B2F))
    val previewFg = parseHexColor(textHex, Color(0xFFE8E8F0))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Reader Theme") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Live Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(previewBg)
                        .border(1.dp, Color.Gray.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "The brass bells of Aethelgard echoed softly across the moonlit archive.",
                        color = previewFg,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Text("Background color", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(QuickBgColors) { hex ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex, Color.Black))
                                .border(
                                    width = if (bgHex.equals(hex, ignoreCase = true)) 2.5.dp else 1.dp,
                                    color = if (bgHex.equals(hex, ignoreCase = true)) MaterialTheme.colorScheme.primary else Color.Gray,
                                    shape = CircleShape
                                )
                                .clickable { bgHex = hex }
                        )
                    }
                }
                OutlinedTextField(
                    value = bgHex,
                    onValueChange = { bgHex = it },
                    label = { Text("Background hex") },
                    placeholder = { Text("#1B1B2F") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Text color", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(QuickTextColors) { hex ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex, Color.White))
                                .border(
                                    width = if (textHex.equals(hex, ignoreCase = true)) 2.5.dp else 1.dp,
                                    color = if (textHex.equals(hex, ignoreCase = true)) MaterialTheme.colorScheme.primary else Color.Gray,
                                    shape = CircleShape
                                )
                                .clickable { textHex = hex }
                        )
                    }
                }
                OutlinedTextField(
                    value = textHex,
                    onValueChange = { textHex = it },
                    label = { Text("Text hex") },
                    placeholder = { Text("#E8E8F0") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(bgHex, textHex) }) {
                Text("Save & Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
