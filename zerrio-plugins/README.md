# Zerrio Plugins Repository

Official native plugin repository for **Zerrio Light Novel Reader**.

## Why Native Zerrio Plugins?
Instead of running heavy JavaScript scraper bundles inside a WebView with dozens of Node/Cheerio shims, Zerrio supports **tiny, declarative JSON plugins** executed **100% natively in Kotlin (OkHttp + Jsoup)**:
- Blazing fast browsing, searching, and chapter loading
- Zero `cheerio` / `htmlparser2` / `dayjs` runtime crashes
- Easy to write, inspect, and host on GitHub in minutes

## How to Host Your Own Repo
1. Push this `zerrio-plugins/` folder to a public GitHub repository (e.g. `https://github.com/<you>/zerrio-plugins`).
2. Replace `YOUR_USERNAME` in `index.json` with your GitHub username.
3. Add this URL in Zerrio under **Browse → Extensions → `+`**:
   ```
   https://raw.githubusercontent.com/<you>/zerrio-plugins/main/index.json
   ```

## Plugin Format
Each `.json` file in `plugins/` defines CSS selectors for:
- `popularUrl` / `latestUrl` / `searchUrl`
- `list` (item, title, url, cover)
- `detail` (title, author, description, genres, status, cover)
- `chapters` (item, title, url)
- `chapterContent` (container, remove)
