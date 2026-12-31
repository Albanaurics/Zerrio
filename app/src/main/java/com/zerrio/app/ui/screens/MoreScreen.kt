package com.zerrio.app.ui.screens

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zerrio.app.data.ZerrioRepository
import com.zerrio.app.data.preferences.AnimationPreset
import com.zerrio.app.data.preferences.AppColorTheme
import com.zerrio.app.data.preferences.AppSettings
import com.zerrio.app.data.preferences.AppVisualStyle
import com.zerrio.app.data.preferences.LibraryDisplayMode
import com.zerrio.app.data.preferences.NavTransitionStyle
import com.zerrio.app.data.preferences.PreferencesRepository
import com.zerrio.app.data.preferences.ReaderFont
import com.zerrio.app.data.preferences.ReaderSettings
import com.zerrio.app.data.preferences.ReaderTheme
import com.zerrio.app.data.preferences.ThemeMode
import com.zerrio.app.ui.theme.CastleHeaderDivider
import com.zerrio.app.ui.theme.ZerrioStyleBackdrop
import com.zerrio.app.ui.theme.zerrioColorSchemeFor
import com.zerrio.app.worker.LibraryUpdateWorker
import kotlinx.coroutines.launch

/**
 * Komikku-style More menu with quick access to Downloads, Categories, Backup & Restore, and Settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    repository: ZerrioRepository,
    preferences: PreferencesRepository,
    appSettings: AppSettings,
    onOpenCategories: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val downloads by repository.observeDownloadedChapters().collectAsState(initial = emptyList())
    val categories by repository.observeCategories().collectAsState(initial = emptyList())

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = repository.exportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray())
                    } ?: error("Could not open output file")
                }.onSuccess {
                    Toast.makeText(context, "Backup saved!", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, "Backup failed: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Could not read file")
                    repository.restoreBackupJson(raw).getOrThrow()
                }.onSuccess { count ->
                    Toast.makeText(context, "Restored $count novels!", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, "Restore failed: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    ZerrioStyleBackdrop { hasBackdrop ->
        Scaffold(
            containerColor = if (hasBackdrop) Color.Transparent else MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = if (hasBackdrop) TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent) else TopAppBarDefaults.topAppBarColors(),
                    title = { Text("More", fontWeight = FontWeight.Bold) }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
            ) {
                CastleHeaderDivider()
            MoreMenuRow(
                icon = Icons.Default.Download,
                title = "Downloads",
                subtitle = if (downloads.isEmpty()) "No chapters cached offline" else "${downloads.size} chapters downloaded",
                onClick = onOpenDownloads
            )
            MoreMenuRow(
                icon = Icons.Default.Category,
                title = "Categories",
                subtitle = "${categories.size} categories • Add, rename, reorder, delete",
                onClick = onOpenCategories
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            MoreMenuRow(
                icon = Icons.Default.Backup,
                title = "Create backup",
                subtitle = "Export library, categories, and progress as JSON",
                onClick = { exportLauncher.launch("zerrio_backup.json") }
            )
            MoreMenuRow(
                icon = Icons.Default.Restore,
                title = "Restore backup",
                subtitle = "Import a previously exported Zerrio JSON backup",
                onClick = { restoreLauncher.launch(arrayOf("application/json", "*/*")) }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            MoreMenuRow(
                icon = Icons.Default.Settings,
                title = "Settings",
                subtitle = "Appearance, library, reader, downloads, storage",
                onClick = onOpenSettings
            )
            MoreMenuRow(
                icon = Icons.Default.Info,
                title = "About Zerrio",
                subtitle = "v0.1.0 • Komikku-inspired light novel reader",
                onClick = {}
            )
        }
        }
    }
}

@Composable
private fun MoreMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(18.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    repository: ZerrioRepository,
    preferences: PreferencesRepository,
    appSettings: AppSettings,
    onBack: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val readerSettings by preferences.readerSettings.collectAsState(initial = ReaderSettings())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            SectionHeader("Appearance")
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("Visual style", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Transform covers, shapes, typography, and atmosphere across the app",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AppVisualStyle.entries) { style ->
                        FilterChip(
                            selected = appSettings.visualStyle == style,
                            onClick = { scope.launch { preferences.updateAppSettings { it.copy(visualStyle = style) } } },
                            label = { Text(style.label) }
                        )
                    }
                }
            }
            if (appSettings.visualStyle == AppVisualStyle.PIXEL_ART) {
                SwitchRow(
                    title = "Gothic pixel frame",
                    subtitle = "Add antique-gold Castlevania corner brackets around covers",
                    checked = appSettings.pixelBorderEnabled,
                    onCheckedChange = { c -> scope.launch { preferences.updateAppSettings { it.copy(pixelBorderEnabled = c) } } }
                )
            } else if (appSettings.visualStyle == AppVisualStyle.GHIBLI) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Text(
                        "Painterly warmth: ${(appSettings.ghibliWarmth * 100).toInt()}%",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Slider(
                        value = appSettings.ghibliWarmth,
                        onValueChange = { v -> scope.launch { preferences.updateAppSettings { it.copy(ghibliWarmth = v) } } },
                        valueRange = 0f..1f
                    )
                }
                SwitchRow(
                    title = "Floating sunlit motes",
                    subtitle = "Soft drifting pollen & ambient glow behind the library",
                    checked = appSettings.ghibliMotesEnabled,
                    onCheckedChange = { c -> scope.launch { preferences.updateAppSettings { it.copy(ghibliMotesEnabled = c) } } }
                )
            }
            val isDark = when (appSettings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("Theme mode", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = appSettings.themeMode == mode,
                            onClick = { scope.launch { preferences.updateAppSettings { it.copy(themeMode = mode) } } },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "App theme",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val themes = AppColorTheme.entries.filter {
                    it != AppColorTheme.DYNAMIC || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                }
                items(themes) { theme ->
                    val scheme = if (theme == AppColorTheme.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                    } else {
                        zerrioColorSchemeFor(theme, isDark, appSettings.pureBlackDarkMode)
                    }
                    ThemePreviewCard(
                        label = theme.label,
                        bgColor = scheme.background,
                        surfaceColor = scheme.surfaceVariant,
                        primaryColor = scheme.primary,
                        selected = appSettings.colorTheme == theme,
                        onClick = {
                            scope.launch { preferences.updateAppSettings { it.copy(colorTheme = theme) } }
                        }
                    )
                }
            }
            SwitchRow(
                title = "Pure black dark mode",
                subtitle = "Use true AMOLED black backgrounds in dark mode",
                checked = appSettings.pureBlackDarkMode,
                onCheckedChange = { c -> scope.launch { preferences.updateAppSettings { it.copy(pureBlackDarkMode = c) } } }
            )
            SwitchRow(
                title = "Show unread badge",
                subtitle = "Display unread chapter count on covers",
                checked = appSettings.showUnreadBadge,
                onCheckedChange = { c -> scope.launch { preferences.updateAppSettings { it.copy(showUnreadBadge = c) } } }
            )
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Library layout", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LibraryDisplayMode.entries.forEach { mode ->
                        FilterChip(
                            selected = appSettings.libraryDisplayMode == mode,
                            onClick = { scope.launch { preferences.updateAppSettings { it.copy(libraryDisplayMode = mode) } } },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("Cover corner radius: ${appSettings.coverCornerRadiusDp} dp", style = MaterialTheme.typography.bodyLarge)
                Slider(
                    value = appSettings.coverCornerRadiusDp.toFloat(),
                    onValueChange = { v -> scope.launch { preferences.updateAppSettings { it.copy(coverCornerRadiusDp = v.toInt()) } } },
                    valueRange = 0f..20f
                )
            }
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Library grid columns", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4).forEach { cols ->
                        FilterChip(
                            selected = appSettings.gridColumns == cols,
                            onClick = { scope.launch { preferences.updateAppSettings { it.copy(gridColumns = cols) } } },
                            label = { Text("$cols") }
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("Animations")
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("Animation speed", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnimationPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = appSettings.animationPreset == preset,
                            onClick = { scope.launch { preferences.updateAppSettings { it.copy(animationPreset = preset) } } },
                            label = { Text(preset.label) }
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("Screen transition style", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NavTransitionStyle.entries.forEach { style ->
                        FilterChip(
                            selected = appSettings.navTransitionStyle == style,
                            onClick = { scope.launch { preferences.updateAppSettings { it.copy(navTransitionStyle = style) } } },
                            label = { Text(style.label) }
                        )
                    }
                }
            }
            SwitchRow(
                title = "Animate library items",
                subtitle = "Smoothly reorder and crossfade novels when filtering or sorting",
                checked = appSettings.animateLibraryItems,
                onCheckedChange = { c -> scope.launch { preferences.updateAppSettings { it.copy(animateLibraryItems = c) } } }
            )
            SwitchRow(
                title = "Cover fade-in",
                subtitle = "Crossfade cover images when they finish loading",
                checked = appSettings.animateCoverCrossfade,
                onCheckedChange = { c -> scope.launch { preferences.updateAppSettings { it.copy(animateCoverCrossfade = c) } } }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("Library")
            MoreMenuRow(
                icon = Icons.Default.Category,
                title = "Edit categories",
                subtitle = "Create, rename, reorder, or delete library categories",
                onClick = onOpenCategories
            )
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Automatic update checks", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Check library novels for new chapters in the background",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Off", 6 to "6h", 12 to "12h", 24 to "24h").forEach { (hours, label) ->
                        FilterChip(
                            selected = appSettings.autoUpdateIntervalHours == hours,
                            onClick = {
                                scope.launch {
                                    preferences.updateAppSettings { it.copy(autoUpdateIntervalHours = hours) }
                                    LibraryUpdateWorker.schedule(context, hours, appSettings.autoUpdateWifiOnly)
                                    Toast.makeText(
                                        context,
                                        if (hours == 0) "Auto-updates turned off" else "Checking every ${hours}h",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
            SwitchRow(
                title = "Auto-update only on Wi-Fi",
                subtitle = "Only run scheduled library checks on unmetered Wi-Fi",
                checked = appSettings.autoUpdateWifiOnly,
                onCheckedChange = { c ->
                    scope.launch {
                        preferences.updateAppSettings { it.copy(autoUpdateWifiOnly = c) }
                        if (appSettings.autoUpdateIntervalHours > 0) {
                            LibraryUpdateWorker.schedule(context, appSettings.autoUpdateIntervalHours, c)
                        }
                    }
                }
            )
            MoreMenuRow(
                icon = Icons.Default.Update,
                title = "Check for updates now",
                subtitle = "Run a background update check across your library",
                onClick = {
                    LibraryUpdateWorker.runNow(context)
                    Toast.makeText(context, "Checking library for new chapters...", Toast.LENGTH_SHORT).show()
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("Downloads")
            MoreMenuRow(
                icon = Icons.Default.Download,
                title = "Downloaded chapters",
                subtitle = "Inspect or delete offline chapter caches",
                onClick = onOpenDownloads
            )
            SwitchRow(
                title = "Download only on Wi-Fi",
                subtitle = "Avoid mobile data when fetching chapters",
                checked = appSettings.downloadOnWifiOnly,
                onCheckedChange = { c -> scope.launch { preferences.updateAppSettings { it.copy(downloadOnWifiOnly = c) } } }
            )
            SwitchRow(
                title = "Remove after reading",
                subtitle = "Delete cached chapter text once marked read",
                checked = appSettings.removeDownloadAfterRead,
                onCheckedChange = { c -> scope.launch { preferences.updateAppSettings { it.copy(removeDownloadAfterRead = c) } } }
            )
            MoreMenuRow(
                icon = Icons.Default.DeleteSweep,
                title = "Clear all downloads",
                subtitle = "Remove all cached chapter bodies immediately",
                onClick = {
                    scope.launch {
                        repository.deleteAllDownloads()
                        Toast.makeText(context, "Downloads cleared", Toast.LENGTH_SHORT).show()
                    }
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("Reader Defaults")
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Theme", style = MaterialTheme.typography.bodyLarge)
                ReaderThemeSwatchRow(
                    selected = readerSettings.theme,
                    useCustomTheme = readerSettings.useCustomTheme,
                    customBgHex = readerSettings.customBgHex,
                    customTextHex = readerSettings.customTextHex,
                    onSelect = { t ->
                        scope.launch {
                            preferences.updateReaderSettings {
                                it.copy(theme = t, useCustomTheme = false)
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
                Text("Font", style = MaterialTheme.typography.bodyLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ReaderFont.entries) { f ->
                        FilterChip(
                            selected = readerSettings.font == f,
                            onClick = { scope.launch { preferences.updateReaderSettings { it.copy(font = f) } } },
                            label = { Text(f.label, fontFamily = f.toFontFamily()) }
                        )
                    }
                }
                Text("Font size: ${readerSettings.fontSizeSp.toInt()} sp", style = MaterialTheme.typography.bodyLarge)
                Slider(
                    value = readerSettings.fontSizeSp,
                    onValueChange = { v -> scope.launch { preferences.updateReaderSettings { it.copy(fontSizeSp = v) } } },
                    valueRange = 12f..30f
                )
            }
            SwitchRow(
                title = "Keep screen on",
                subtitle = "Prevent sleep while reading",
                checked = readerSettings.keepScreenOn,
                onCheckedChange = { c -> scope.launch { preferences.updateReaderSettings { it.copy(keepScreenOn = c) } } }
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ThemePreviewCard(
    label: String,
    bgColor: Color,
    surfaceColor: Color,
    primaryColor: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(86.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .width(82.dp)
                .height(114.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(bgColor)
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) primaryColor else Color.Gray.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(14.dp)
                )
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Mini app bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(primaryColor)
                )
                // Mini novel cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(surfaceColor)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(surfaceColor)
                    )
                }
                // Mini bottom nav bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(surfaceColor)
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(primaryColor))
                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(Color.Gray.copy(alpha = 0.45f)))
                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(Color.Gray.copy(alpha = 0.45f)))
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(primaryColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
