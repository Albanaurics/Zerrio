package com.zerrio.app.data.preferences

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import com.zerrio.app.R
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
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

data class ReaderSettings(
    val theme: ReaderTheme = ReaderTheme.APP,
    val useCustomTheme: Boolean = false,
    val customBgHex: String = "#1B1B2F",
    val customTextHex: String = "#E8E8F0",
    val font: ReaderFont = ReaderFont.DEFAULT,
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.55f,
    val paragraphSpacingMultiplier: Float = 0.75f,
    val textAlign: ReaderTextAlign = ReaderTextAlign.LEFT,
    val horizontalPaddingDp: Int = 20,
    val keepScreenOn: Boolean = true,
    val pagedMode: Boolean = false,
    val ttsRate: Float = 1.0f
)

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
    val showUnreadBadge: Boolean = true,
    val downloadOnWifiOnly: Boolean = true,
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
        val SHOW_UNREAD_BADGE = booleanPreferencesKey("show_unread_badge")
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

    val appSettings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val dyn = prefs[Keys.DYNAMIC_COLOR] ?: true
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            colorTheme = prefs[Keys.COLOR_THEME]?.let { runCatching { AppColorTheme.valueOf(it) }.getOrNull() }
                ?: if (dyn) AppColorTheme.DYNAMIC else AppColorTheme.DEFAULT,
            pureBlackDarkMode = prefs[Keys.PURE_BLACK] ?: false,
            dynamicColor = dyn,
            gridColumns = prefs[Keys.GRID_COLUMNS] ?: 3,
            showUnreadBadge = prefs[Keys.SHOW_UNREAD_BADGE] ?: true,
            downloadOnWifiOnly = prefs[Keys.DOWNLOAD_WIFI_ONLY] ?: true,
            removeDownloadAfterRead = prefs[Keys.REMOVE_AFTER_READ] ?: false,
            autoUpdateIntervalHours = prefs[Keys.AUTO_UPDATE_HOURS] ?: 0,
            autoUpdateWifiOnly = prefs[Keys.AUTO_UPDATE_WIFI] ?: true
        )
    }

    suspend fun updateReaderSettings(transform: (ReaderSettings) -> ReaderSettings) {
        context.dataStore.edit { prefs ->
            val current = ReaderSettings(
                theme = prefs[Keys.READER_THEME]?.let { runCatching { ReaderTheme.valueOf(it) }.getOrNull() } ?: ReaderTheme.DARK,
                useCustomTheme = prefs[Keys.USE_CUSTOM_THEME] ?: false,
                customBgHex = prefs[Keys.CUSTOM_BG_HEX] ?: "#1B1B2F",
                customTextHex = prefs[Keys.CUSTOM_TEXT_HEX] ?: "#E8E8F0",
                font = prefs[Keys.READER_FONT]?.let { runCatching { ReaderFont.valueOf(it) }.getOrNull() } ?: ReaderFont.SERIF,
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
            val dyn = prefs[Keys.DYNAMIC_COLOR] ?: true
            val current = AppSettings(
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                colorTheme = prefs[Keys.COLOR_THEME]?.let { runCatching { AppColorTheme.valueOf(it) }.getOrNull() }
                    ?: if (dyn) AppColorTheme.DYNAMIC else AppColorTheme.DEFAULT,
                pureBlackDarkMode = prefs[Keys.PURE_BLACK] ?: false,
                dynamicColor = dyn,
                gridColumns = prefs[Keys.GRID_COLUMNS] ?: 3,
                showUnreadBadge = prefs[Keys.SHOW_UNREAD_BADGE] ?: true,
                downloadOnWifiOnly = prefs[Keys.DOWNLOAD_WIFI_ONLY] ?: true,
                removeDownloadAfterRead = prefs[Keys.REMOVE_AFTER_READ] ?: false,
                autoUpdateIntervalHours = prefs[Keys.AUTO_UPDATE_HOURS] ?: 0,
                autoUpdateWifiOnly = prefs[Keys.AUTO_UPDATE_WIFI] ?: true
            )
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.COLOR_THEME] = updated.colorTheme.name
            prefs[Keys.PURE_BLACK] = updated.pureBlackDarkMode
            prefs[Keys.DYNAMIC_COLOR] = updated.colorTheme == AppColorTheme.DYNAMIC
            prefs[Keys.GRID_COLUMNS] = updated.gridColumns.coerceIn(2, 4)
            prefs[Keys.SHOW_UNREAD_BADGE] = updated.showUnreadBadge
            prefs[Keys.DOWNLOAD_WIFI_ONLY] = updated.downloadOnWifiOnly
            prefs[Keys.REMOVE_AFTER_READ] = updated.removeDownloadAfterRead
            prefs[Keys.AUTO_UPDATE_HOURS] = updated.autoUpdateIntervalHours
            prefs[Keys.AUTO_UPDATE_WIFI] = updated.autoUpdateWifiOnly
        }
    }
}
