# Zerrio — Light Novel Reader for Android

A Komikku/Mihon-inspired **light novel** reader built with **Kotlin, Jetpack Compose, Material 3, Room, OkHttp, Jsoup, and Coil**.

## What's Included (v0.1.0)
- **Bottom Navigation (Komikku layout):** Library, Updates, History, Browse, More
- **Library & Categories:** Filter chips, unread badges, customizable grid columns (2–4), search/filter, and category creation
- **Local EPUB Importer:** Parses `META-INF/container.xml`, OPF metadata/cover image, and XHTML spine chapters for offline reading
- **Source & Extension Architecture:**
  - `NovelSource` interface (`fetchPopular`, `fetchSearch`, `fetchNovelDetails`, `fetchChapters`, `fetchChapterContent`)
  - Built-in **Zerrio Showcase** offline catalog (3 multi-chapter sample novels) so the app works immediately out of the box
  - **Extension Repositories** tab supporting remote `index.json` catalogs
- **Novel Detail Screen:** Cover, author, status, genres, synopsis, Add/Remove from Library, Category assignment, Refresh chapters, Bookmarking, Offline Download/Delete, Sort order, Mark All Read
- **Customizable Light Novel Reader:**
  - Themes: **Light, Sepia, Dark, AMOLED**
  - Fonts: **Serif, Sans, Mono**
  - Adjustable font size, line spacing, side margins, and keep-screen-on
  - Built-in **Text-to-Speech (TTS)** with speed slider
  - Auto progress saving & mark-as-read at end of chapter
- **Backup & Restore:** Export/import library, categories, and reading progress as JSON

## Extension Repository Format (`index.json`)
```json
{
  "name": "Community Light Novels",
  "version": 1,
  "plugins": [
    {
      "id": "example_source",
      "name": "Example Novel Site",
      "lang": "en",
      "version": "1.0.0",
      "baseUrl": "https://example.com",
      "scriptUrl": "https://example.com/plugins/example_source.js",
      "description": "Sample plugin manifest"
    }
  ]
}
```

## Project Structure
```text
app/src/main/java/com/zerrio/app/
├── ZerrioApp.kt
├── MainActivity.kt
├── data/
│   ├── ZerrioRepository.kt
│   ├── epub/EpubParser.kt
│   ├── local/
│   │   ├── Daos.kt
│   │   └── ZerrioDatabase.kt
│   ├── model/Entities.kt
│   └── preferences/PreferencesRepository.kt
├── source/
│   ├── NovelSource.kt
│   ├── SampleNovelSource.kt
│   └── ExtensionRepoManager.kt
└── ui/
    ├── components/NovelCover.kt
    ├── theme/ZerrioTheme.kt
    └── screens/
        ├── LibraryScreen.kt
        ├── UpdatesAndHistoryScreens.kt
        ├── BrowseScreen.kt
        ├── NovelDetailScreen.kt
        ├── ReaderScreen.kt
        └── MoreScreen.kt
```

## Building
Open the folder in **Android Studio** (JDK 17 or 21 recommended) and run **Sync Project with Gradle Files** → **Run (`app`)**.
