package com.zerrio.app.data.preferences

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import com.zerrio.app.R
import java.io.File
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "zerrio_prefs")

enum class ReaderTheme(
    val label: String,
    val backgroundColor: Color,
    val textColor: Color,
    val surfaceColor: Color
) {
    APP("App", Color.Unspecified, Color.Unspecified, Color.Unspecified),
    LIGHT("Light", Color(0xFFFFFFFF), Color(0xFF1F1F1F), Color(0xFFF2F2F2)),
    PAPER("Paper", Color(0xFFF5F2EB), Color(0xFF2B2A27), Color(0xFFEBE6DB)),
    SEPIA("Sepia", Color(0xFFF4ECD8), Color(0xFF463928), Color(0xFFE9DFC6)),
    CREAM("Cream", Color(0xFFECE3CE), Color(0xFF3A2E20), Color(0xFFE0D5BC)),
    SAGE("Sage", Color(0xFFDCE8DC), Color(0xFF253326), Color(0xFFCEE0CE)),
    LAVENDER("Lavender", Color(0xFFE7E3F0), Color(0xFF2B2638), Color(0xFFDCD6E8)),
    SLATE("Slate", Color(0xFF292832), Color(0xFFC6C4D4), Color(0xFF353440)),
    NORD("Nord", Color(0xFF2E3440), Color(0xFFD8DEE9), Color(0xFF3B4252)),
    DARK("Dark", Color(0xFF14161E), Color(0xFFDCDFE8), Color(0xFF1E2230)),
    AMOLED("AMOLED", Color(0xFF000000), Color(0xFFB8BCC4), Color(0xFF121212))
}

enum class ReaderTextAlign(val label: String) {
    LEFT("Left"),
    JUSTIFY("Justify");

    fun toComposeAlign(): TextAlign = when (this) {
        LEFT -> TextAlign.Start
        JUSTIFY -> TextAlign.Justify
    }
}

enum class ReaderFont(val label: String) {
    DEFAULT("Default"),
    LITERATA("Literata"),
    LORA("Lora"),
    CRIMSON("Crimson Pro"),
    MERRIWEATHER("Merriweather"),
    INTER("Inter"),
    PATRICK("Casual Hand"),
    JETBRAINS("JetBrains Mono"),
    SERIF("System Serif"),
    SANS("System Sans"),
    MONO("System Mono");

    fun toFontFamily(): FontFamily = when (this) {
        DEFAULT -> FontFamily.Default
        LITERATA -> FontFamily(Font(R.font.font_literata))
        LORA -> FontFamily(Font(R.font.font_lora))
        CRIMSON -> FontFamily(Font(R.font.font_crimson_pro))
        MERRIWEATHER -> FontFamily(Font(R.font.font_merriweather))
        INTER -> FontFamily(Font(R.font.font_inter))
        PATRICK -> FontFamily(Font(R.font.font_patrick_hand))
        JETBRAINS -> FontFamily(Font(R.font.font_jetbrains_mono))
        SERIF -> FontFamily.Serif
        SANS -> FontFamily.SansSerif
        MONO -> FontFamily.Monospace
    }
}

enum class LibraryDisplayMode(val label: String) {
    COMPACT_GRID("Compact"),
    COMFORTABLE_GRID("Comfortable"),
    LIST("List")
}

enum class LibrarySortMode(val label: String) {
    LAST_READ("Last read"),
    TITLE("Title"),
    UNREAD_COUNT("Unread"),
    TOTAL_CHAPTERS("Total"),
    DATE_ADDED("Added")
}

enum class AnimationPreset(val label: String, val tabDurationMs: Int, val navDurationMs: Int) {
    NONE("Off", 0, 0),
    SNAPPY("Snappy", 80, 120),
    BALANCED("Balanced", 120, 190),
    SMOOTH("Smooth", 200, 300)
}

enum class NavTransitionStyle(val label: String) {
    SLIDE("Slide"),
    FADE("Fade"),
    SCALE("Scale")
}

enum class AppVisualStyle(val label: String) {
    DEFAULT("Default"),
    PIXEL_ART("Castlevania"),
    GHIBLI("Ghibli"),
    JASON("Jason")
}

enum class PixelIntensity(val label: String, val blockSize: Int) {
    FINE("Fine", 6),
    MEDIUM("Medium", 10),
    CHUNKY("Chunky", 16)
}

data class ReaderSettings(
    val theme: ReaderTheme = ReaderTheme.APP,
    val useCustomTheme: Boolean = false,
    val customBgHex: String = "#1B1B2F",
    val customTextHex: String = "#E8E8F0",
    val font: ReaderFont = ReaderFont.DEFAULT,
    val useCustomFont: Boolean = false,
    val customFontPath: String = "",
    val customFontName: String = "",
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.55f,
    val paragraphSpacingMultiplier: Float = 0.75f,
    val textAlign: ReaderTextAlign = ReaderTextAlign.LEFT,
    val horizontalPaddingDp: Int = 20,
    val keepScreenOn: Boolean = true,
    val pagedMode: Boolean = false,
    val ttsRate: Float = 1.0f
) {
    fun resolveFontFamily(): FontFamily {
        if (useCustomFont && customFontPath.isNotBlank()) {
            val file = File(customFontPath)
            if (file.exists()) {
                val tf = runCatching { Typeface.createFromFile(file) }.getOrNull()
                if (tf != null) return FontFamily(tf)
            }
        }
        return font.toFontFamily()
    }
}

fun parseHexColor(hex: String, fallback: Color): Color {
    return runCatching {
        val cleaned = hex.trim().removePrefix("#")
        val full = when (cleaned.length) {
            6 -> "FF$cleaned"
            8 -> cleaned
            else -> return fallback
        }
        Color(full.toLong(16).toInt())
    }.getOrDefault(fallback)
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class AppColorTheme(val label: String) {
    DEFAULT("Default"),
    DYNAMIC("Dynamic"),
    COZY_EMBER("Cozy Ember"),
    MONOCHROME("Monochrome"),
    MIDNIGHT_DUSK("Midnight Dusk"),
    STRAWBERRY("Strawberry"),
    TAKO("Tako"),
    TEAL("Teal"),
    YOTSUBA("Yotsuba"),
    NORD("Nord"),
    LAVENDER("Lavender")
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorTheme: AppColorTheme = AppColorTheme.DYNAMIC,
    val pureBlackDarkMode: Boolean = false,
    val dynamicColor: Boolean = true,
    val gridColumns: Int = 3,
    val libraryDisplayMode: LibraryDisplayMode = LibraryDisplayMode.COMPACT_GRID,
    val coverCornerRadiusDp: Int = 10,
    val libraryGridSpacingDp: Int = 10,
    val showTitleLines: Int = 2,
    val showUnreadBadge: Boolean = true,
    val showTotalChaptersBadge: Boolean = false,
    val showCategoryTabs: Boolean = true,
    val showCategoryCount: Boolean = true,
    val showCoverOutline: Boolean = false,
    val showLibraryFab: Boolean = true,
    val lastSelectedCategoryId: Long = 1L,
    val libraryFilterUnreadOnly: Boolean = false,
    val librarySortMode: LibrarySortMode = LibrarySortMode.LAST_READ,
    val librarySortAscending: Boolean = false,
    val animationPreset: AnimationPreset = AnimationPreset.BALANCED,
    val navTransitionStyle: NavTransitionStyle = NavTransitionStyle.SLIDE,
    val animateLibraryItems: Boolean = true,
    val animateCoverCrossfade: Boolean = true,
    val visualStyle: AppVisualStyle = AppVisualStyle.DEFAULT,
    val pixelIntensity: PixelIntensity = PixelIntensity.MEDIUM,
    val pixelBorderEnabled: Boolean = true,
    val ghibliWarmth: Float = 0.65f,
    val ghibliMotesEnabled: Boolean = true,
    val downloadOnWifiOnly: Boolean = false,
    val removeDownloadAfterRead: Boolean = false,
    val autoUpdateIntervalHours: Int = 0, // 0 = Off, 6 / 12 / 24
    val autoUpdateWifiOnly: Boolean = true
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val READER_THEME = stringPreferencesKey("reader_theme")
        val USE_CUSTOM_THEME = booleanPreferencesKey("use_custom_reader_theme")
        val CUSTOM_BG_HEX = stringPreferencesKey("custom_reader_bg_hex")
        val CUSTOM_TEXT_HEX = stringPreferencesKey("custom_reader_text_hex")
        val READER_FONT = stringPreferencesKey("reader_font")
        val USE_CUSTOM_FONT = booleanPreferencesKey("use_custom_font")
        val CUSTOM_FONT_PATH = stringPreferencesKey("custom_font_path")
        val CUSTOM_FONT_NAME = stringPreferencesKey("custom_font_name")
        val FONT_SIZE = floatPreferencesKey("font_size")
        val LINE_HEIGHT = floatPreferencesKey("line_height")
        val PARAGRAPH_SPACING = floatPreferencesKey("paragraph_spacing")
        val TEXT_ALIGN = stringPreferencesKey("text_align")
        val PADDING_DP = intPreferencesKey("padding_dp")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val PAGED_MODE = booleanPreferencesKey("paged_mode")
        val TTS_RATE = floatPreferencesKey("tts_rate")

        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_THEME = stringPreferencesKey("color_theme")
        val PURE_BLACK = booleanPreferencesKey("pure_black_dark_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val LIBRARY_DISPLAY_MODE = stringPreferencesKey("library_display_mode")
        val COVER_CORNER_RADIUS = intPreferencesKey("cover_corner_radius")
        val LIBRARY_GRID_SPACING = intPreferencesKey("library_grid_spacing")
        val SHOW_TITLE_LINES = intPreferencesKey("show_title_lines")
        val SHOW_UNREAD_BADGE = booleanPreferencesKey("show_unread_badge")
        val SHOW_TOTAL_CHAPTERS_BADGE = booleanPreferencesKey("show_total_chapters_badge")
        val SHOW_CATEGORY_TABS = booleanPreferencesKey("show_category_tabs")
        val SHOW_CATEGORY_COUNT = booleanPreferencesKey("show_category_count")
        val SHOW_COVER_OUTLINE = booleanPreferencesKey("show_cover_outline")
        val SHOW_LIBRARY_FAB = booleanPreferencesKey("show_library_fab")
        val LAST_SELECTED_CATEGORY_ID = longPreferencesKey("last_selected_category_id")
        val LIBRARY_FILTER_UNREAD_ONLY = booleanPreferencesKey("library_filter_unread_only")
        val LIBRARY_SORT_MODE = stringPreferencesKey("library_sort_mode")
        val LIBRARY_SORT_ASCENDING = booleanPreferencesKey("library_sort_ascending")
        val ANIMATION_PRESET = stringPreferencesKey("animation_preset")
        val NAV_TRANSITION_STYLE = stringPreferencesKey("nav_transition_style")
        val ANIMATE_LIBRARY_ITEMS = booleanPreferencesKey("animate_library_items")
        val ANIMATE_COVER_CROSSFADE = booleanPreferencesKey("animate_cover_crossfade")
        val VISUAL_STYLE = stringPreferencesKey("visual_style")
        val PIXEL_INTENSITY = stringPreferencesKey("pixel_intensity")
        val PIXEL_BORDER_ENABLED = booleanPreferencesKey("pixel_border_enabled")
        val GHIBLI_WARMTH = floatPreferencesKey("ghibli_warmth")
        val GHIBLI_MOTES_ENABLED = booleanPreferencesKey("ghibli_motes_enabled")
        val DOWNLOAD_WIFI_ONLY = booleanPreferencesKey("download_wifi_only")
        val REMOVE_AFTER_READ = booleanPreferencesKey("remove_after_read")
        val AUTO_UPDATE_HOURS = intPreferencesKey("auto_update_hours")
        val AUTO_UPDATE_WIFI = booleanPreferencesKey("auto_update_wifi_only")
    }

    val readerSettings: Flow<ReaderSettings> = context.dataStore.data.map { prefs ->
        ReaderSettings(
            theme = prefs[Keys.READER_THEME]?.let { runCatching { ReaderTheme.valueOf(it) }.getOrNull() } ?: ReaderTheme.APP,
            useCustomTheme = prefs[Keys.USE_CUSTOM_THEME] ?: false,
            customBgHex = prefs[Keys.CUSTOM_BG_HEX] ?: "#1B1B2F",
            customTextHex = prefs[Keys.CUSTOM_TEXT_HEX] ?: "#E8E8F0",
            font = prefs[Keys.READER_FONT]?.let { runCatching { ReaderFont.valueOf(it) }.getOrNull() } ?: ReaderFont.DEFAULT,
            useCustomFont = prefs[Keys.USE_CUSTOM_FONT] ?: false,
            customFontPath = prefs[Keys.CUSTOM_FONT_PATH] ?: "",
            customFontName = prefs[Keys.CUSTOM_FONT_NAME] ?: "",
            fontSizeSp = prefs[Keys.FONT_SIZE] ?: 18f,
            lineHeightMultiplier = prefs[Keys.LINE_HEIGHT] ?: 1.55f,
            paragraphSpacingMultiplier = prefs[Keys.PARAGRAPH_SPACING] ?: 0.75f,
            textAlign = prefs[Keys.TEXT_ALIGN]?.let { runCatching { ReaderTextAlign.valueOf(it) }.getOrNull() } ?: ReaderTextAlign.LEFT,
            horizontalPaddingDp = prefs[Keys.PADDING_DP] ?: 20,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            pagedMode = prefs[Keys.PAGED_MODE] ?: false,
            ttsRate = prefs[Keys.TTS_RATE] ?: 1.0f
        )
    }

    private fun readAppSettings(prefs: Preferences): AppSettings {
        val dyn = prefs[Keys.DYNAMIC_COLOR] ?: true
        return AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            colorTheme = prefs[Keys.COLOR_THEME]?.let { runCatching { AppColorTheme.valueOf(it) }.getOrNull() }
                ?: if (dyn) AppColorTheme.DYNAMIC else AppColorTheme.DEFAULT,
            pureBlackDarkMode = prefs[Keys.PURE_BLACK] ?: false,
            dynamicColor = dyn,
            gridColumns = prefs[Keys.GRID_COLUMNS] ?: 3,
            libraryDisplayMode = prefs[Keys.LIBRARY_DISPLAY_MODE]?.let { runCatching { LibraryDisplayMode.valueOf(it) }.getOrNull() }
                ?: LibraryDisplayMode.COMPACT_GRID,
            coverCornerRadiusDp = prefs[Keys.COVER_CORNER_RADIUS] ?: 10,
            libraryGridSpacingDp = prefs[Keys.LIBRARY_GRID_SPACING] ?: 10,
            showTitleLines = prefs[Keys.SHOW_TITLE_LINES] ?: 2,
            showUnreadBadge = prefs[Keys.SHOW_UNREAD_BADGE] ?: true,
            showTotalChaptersBadge = prefs[Keys.SHOW_TOTAL_CHAPTERS_BADGE] ?: false,
            showCategoryTabs = prefs[Keys.SHOW_CATEGORY_TABS] ?: true,
            showCategoryCount = prefs[Keys.SHOW_CATEGORY_COUNT] ?: true,
            showCoverOutline = prefs[Keys.SHOW_COVER_OUTLINE] ?: false,
            showLibraryFab = prefs[Keys.SHOW_LIBRARY_FAB] ?: true,
            lastSelectedCategoryId = prefs[Keys.LAST_SELECTED_CATEGORY_ID] ?: 1L,
            libraryFilterUnreadOnly = prefs[Keys.LIBRARY_FILTER_UNREAD_ONLY] ?: false,
            librarySortMode = prefs[Keys.LIBRARY_SORT_MODE]?.let { runCatching { LibrarySortMode.valueOf(it) }.getOrNull() }
                ?: LibrarySortMode.LAST_READ,
            librarySortAscending = prefs[Keys.LIBRARY_SORT_ASCENDING] ?: false,
            animationPreset = prefs[Keys.ANIMATION_PRESET]?.let { runCatching { AnimationPreset.valueOf(it) }.getOrNull() }
                ?: AnimationPreset.BALANCED,
            navTransitionStyle = prefs[Keys.NAV_TRANSITION_STYLE]?.let { runCatching { NavTransitionStyle.valueOf(it) }.getOrNull() }
                ?: NavTransitionStyle.SLIDE,
            animateLibraryItems = prefs[Keys.ANIMATE_LIBRARY_ITEMS] ?: true,
            animateCoverCrossfade = prefs[Keys.ANIMATE_COVER_CROSSFADE] ?: true,
            visualStyle = prefs[Keys.VISUAL_STYLE]?.let { runCatching { AppVisualStyle.valueOf(it) }.getOrNull() }
                ?: AppVisualStyle.DEFAULT,
            pixelIntensity = prefs[Keys.PIXEL_INTENSITY]?.let { runCatching { PixelIntensity.valueOf(it) }.getOrNull() }
                ?: PixelIntensity.MEDIUM,
            pixelBorderEnabled = prefs[Keys.PIXEL_BORDER_ENABLED] ?: true,
            ghibliWarmth = prefs[Keys.GHIBLI_WARMTH] ?: 0.65f,
            ghibliMotesEnabled = prefs[Keys.GHIBLI_MOTES_ENABLED] ?: true,
            downloadOnWifiOnly = prefs[Keys.DOWNLOAD_WIFI_ONLY] ?: false,
            removeDownloadAfterRead = prefs[Keys.REMOVE_AFTER_READ] ?: false,
            autoUpdateIntervalHours = prefs[Keys.AUTO_UPDATE_HOURS] ?: 0,
            autoUpdateWifiOnly = prefs[Keys.AUTO_UPDATE_WIFI] ?: true
        )
    }

    val appSettings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        readAppSettings(prefs)
    }

    suspend fun updateReaderSettings(transform: (ReaderSettings) -> ReaderSettings) {
        context.dataStore.edit { prefs ->
            val current = ReaderSettings(
                theme = prefs[Keys.READER_THEME]?.let { runCatching { ReaderTheme.valueOf(it) }.getOrNull() } ?: ReaderTheme.APP,
                useCustomTheme = prefs[Keys.USE_CUSTOM_THEME] ?: false,
                customBgHex = prefs[Keys.CUSTOM_BG_HEX] ?: "#1B1B2F",
                customTextHex = prefs[Keys.CUSTOM_TEXT_HEX] ?: "#E8E8F0",
                font = prefs[Keys.READER_FONT]?.let { runCatching { ReaderFont.valueOf(it) }.getOrNull() } ?: ReaderFont.DEFAULT,
                useCustomFont = prefs[Keys.USE_CUSTOM_FONT] ?: false,
                customFontPath = prefs[Keys.CUSTOM_FONT_PATH] ?: "",
                customFontName = prefs[Keys.CUSTOM_FONT_NAME] ?: "",
                fontSizeSp = prefs[Keys.FONT_SIZE] ?: 18f,
                lineHeightMultiplier = prefs[Keys.LINE_HEIGHT] ?: 1.55f,
                paragraphSpacingMultiplier = prefs[Keys.PARAGRAPH_SPACING] ?: 0.75f,
                textAlign = prefs[Keys.TEXT_ALIGN]?.let { runCatching { ReaderTextAlign.valueOf(it) }.getOrNull() } ?: ReaderTextAlign.LEFT,
                horizontalPaddingDp = prefs[Keys.PADDING_DP] ?: 20,
                keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
                pagedMode = prefs[Keys.PAGED_MODE] ?: false,
                ttsRate = prefs[Keys.TTS_RATE] ?: 1.0f
            )
            val updated = transform(current)
            prefs[Keys.READER_THEME] = updated.theme.name
            prefs[Keys.USE_CUSTOM_THEME] = updated.useCustomTheme
            prefs[Keys.CUSTOM_BG_HEX] = updated.customBgHex.trim()
            prefs[Keys.CUSTOM_TEXT_HEX] = updated.customTextHex.trim()
            prefs[Keys.READER_FONT] = updated.font.name
            prefs[Keys.USE_CUSTOM_FONT] = updated.useCustomFont
            prefs[Keys.CUSTOM_FONT_PATH] = updated.customFontPath
            prefs[Keys.CUSTOM_FONT_NAME] = updated.customFontName
            prefs[Keys.FONT_SIZE] = updated.fontSizeSp.coerceIn(12f, 32f)
            prefs[Keys.LINE_HEIGHT] = updated.lineHeightMultiplier.coerceIn(1.1f, 2.4f)
            prefs[Keys.PARAGRAPH_SPACING] = updated.paragraphSpacingMultiplier.coerceIn(0.25f, 1.8f)
            prefs[Keys.TEXT_ALIGN] = updated.textAlign.name
            prefs[Keys.PADDING_DP] = updated.horizontalPaddingDp.coerceIn(8, 48)
            prefs[Keys.KEEP_SCREEN_ON] = updated.keepScreenOn
            prefs[Keys.PAGED_MODE] = updated.pagedMode
            prefs[Keys.TTS_RATE] = updated.ttsRate.coerceIn(0.5f, 2.5f)
        }
    }

    suspend fun updateAppSettings(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = readAppSettings(prefs)
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.COLOR_THEME] = updated.colorTheme.name
            prefs[Keys.PURE_BLACK] = updated.pureBlackDarkMode
            prefs[Keys.DYNAMIC_COLOR] = updated.colorTheme == AppColorTheme.DYNAMIC
            prefs[Keys.GRID_COLUMNS] = updated.gridColumns.coerceIn(2, 4)
            prefs[Keys.LIBRARY_DISPLAY_MODE] = updated.libraryDisplayMode.name
            prefs[Keys.COVER_CORNER_RADIUS] = updated.coverCornerRadiusDp.coerceIn(0, 20)
            prefs[Keys.LIBRARY_GRID_SPACING] = updated.libraryGridSpacingDp.coerceIn(4, 20)
            prefs[Keys.SHOW_TITLE_LINES] = updated.showTitleLines.coerceIn(1, 3)
            prefs[Keys.SHOW_UNREAD_BADGE] = updated.showUnreadBadge
            prefs[Keys.SHOW_TOTAL_CHAPTERS_BADGE] = updated.showTotalChaptersBadge
            prefs[Keys.SHOW_CATEGORY_TABS] = updated.showCategoryTabs
            prefs[Keys.SHOW_CATEGORY_COUNT] = updated.showCategoryCount
            prefs[Keys.SHOW_COVER_OUTLINE] = updated.showCoverOutline
            prefs[Keys.SHOW_LIBRARY_FAB] = updated.showLibraryFab
            prefs[Keys.LAST_SELECTED_CATEGORY_ID] = updated.lastSelectedCategoryId
            prefs[Keys.LIBRARY_FILTER_UNREAD_ONLY] = updated.libraryFilterUnreadOnly
            prefs[Keys.LIBRARY_SORT_MODE] = updated.librarySortMode.name
            prefs[Keys.LIBRARY_SORT_ASCENDING] = updated.librarySortAscending
            prefs[Keys.ANIMATION_PRESET] = updated.animationPreset.name
            prefs[Keys.NAV_TRANSITION_STYLE] = updated.navTransitionStyle.name
            prefs[Keys.ANIMATE_LIBRARY_ITEMS] = updated.animateLibraryItems
            prefs[Keys.ANIMATE_COVER_CROSSFADE] = updated.animateCoverCrossfade
            prefs[Keys.VISUAL_STYLE] = updated.visualStyle.name
            prefs[Keys.PIXEL_INTENSITY] = updated.pixelIntensity.name
            prefs[Keys.PIXEL_BORDER_ENABLED] = updated.pixelBorderEnabled
            prefs[Keys.GHIBLI_WARMTH] = updated.ghibliWarmth.coerceIn(0f, 1f)
            prefs[Keys.GHIBLI_MOTES_ENABLED] = updated.ghibliMotesEnabled
            prefs[Keys.DOWNLOAD_WIFI_ONLY] = updated.downloadOnWifiOnly
            prefs[Keys.REMOVE_AFTER_READ] = updated.removeDownloadAfterRead
            prefs[Keys.AUTO_UPDATE_HOURS] = updated.autoUpdateIntervalHours
            prefs[Keys.AUTO_UPDATE_WIFI] = updated.autoUpdateWifiOnly
        }
    }
}
