# Zerrio

A clean, customizable **light novel reader for Android** inspired by Komikku and Mihon. Read online from built-in sources, import your own EPUBs, download chapters for offline reading, and tailor every detail of the reading experience to your liking.

---

## Features

### Reading Experience
- **Scroll or Paged Mode** — Switch between continuous vertical scrolling and page-by-page reading
- **11 Reader Themes** — `App`, `Light`, `Paper`, `Sepia`, `Cream`, `Sage`, `Lavender`, `Slate`, `Nord`, `Dark`, and `AMOLED`
- **Custom Colors** — Set your own background and text colors using hex codes
- **11 Fonts** — Includes bundled reading fonts (`Literata`, `Lora`, `Crimson Pro`, `Merriweather`, `Inter`, `Casual Hand`, `JetBrains Mono`) alongside System Serif, Sans, and Mono
- **Fine-Tuned Layout** — Adjust font size, line height, paragraph spacing, side margins, text alignment (Left / Justify), and keep-screen-on
- **Text-to-Speech (TTS)** — Listen to chapters hands-free with adjustable playback speed
- **Auto Progress** — Automatically saves where you left off and marks chapters as read when you finish

### Library & Organization
- **Familiar Layout** — Clean bottom navigation with **Library**, **Updates**, **History**, **Browse**, and **More**
- **Categories & Filters** — Organize novels into custom categories, filter with chips, and view unread badges at a glance
- **Customizable Grid** — Choose your preferred cover grid layout and sort chapters how you like
- **Bookmarks & History** — Bookmark favorite chapters and pick up right where you left off
- **Background Updates** — Schedule automatic library update checks (every 6, 12, or 24 hours) with an optional Wi-Fi-only toggle

### Sources & Extensions
- **Built-In Sources** — Browse and search directly from **Free Web Novel**, **AllNovelFull**, **ReadNovelFull**, and **NovelBuddy**
- **Global Search** — Search across your sources at once from a single screen
- **Offline Showcase** — Includes sample multi-chapter novels so you can try the reader right away
- **Extension Repositories** — Add remote `index.json` catalogs to install community plugins (see [`zerrio-plugins/`](zerrio-plugins/README.md) for fast native JSON plugins)

### Offline Reading & EPUBs
- **Download Chapters** — Save chapters offline with options for Wi-Fi-only downloads and auto-deleting downloads after reading
- **EPUB Import** — Open your local `.epub` files with cover art, metadata, and chapters parsed automatically
- **EPUB 3 Export** — Export any novel's downloaded or cached chapters into a standard EPUB 3 file

### App Appearance & Backup
- **App Themes** — Light, Dark, and System modes, optional Pure Black Dark Mode, and Material You Dynamic Color
- **Color Palettes** — `Default`, `Dynamic`, `Cozy Ember`, `Monochrome`, `Midnight Dusk`, `Strawberry`, `Tako`, `Teal`, `Yotsuba`, `Nord`, and `Lavender`
- **Backup & Restore** — Export and import your library, categories, and reading progress as a JSON file

---

## Requirements

- **Android 8.0 (Oreo)** or newer (API 26+)

---

## Getting Started

1. **Install Zerrio** on your Android device (or build it from source below).
2. Open the **Browse** tab to explore built-in sources, run a **Global Search**, or add an extension repository.
3. Have local books? Import `.epub` files straight into your **Library**.
4. Tap a novel to add it to your library, assign categories, download chapters, or start reading.
5. While reading, tap the screen to open reader settings and customize themes, fonts, spacing, or **Text-to-Speech**.
6. Back up your library anytime from **More** so your progress stays safe.

---

## Adding Extension Repositories

1. Go to **Browse** → **Extensions** → **`+`**.
2. Paste the raw URL to an `index.json` catalog, for example:
   ```text
   https://raw.githubusercontent.com/<username>/zerrio-plugins/main/index.json
   ```
3. Browse and install plugins from the catalog.

For details on creating or hosting your own native Zerrio plugin repository, check out [`zerrio-plugins/README.md`](zerrio-plugins/README.md).

---

## Building from Source

If you'd like to build Zerrio yourself:

1. Clone this repository:
   ```bash
   git clone https://github.com/Albanaurics/Zerrio.git
   ```
2. Open the folder in **Android Studio** (JDK 17 or 21 recommended).
3. Run **Sync Project with Gradle Files** and then **Run (`app`)**.

---

## Tech Stack

Built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **DataStore**, **WorkManager**, **OkHttp**, **Jsoup**, and **Coil**.
