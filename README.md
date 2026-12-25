# SwiftFiles

Minimalist, fast, and lightweight Android file manager built with **zero external dependencies** (pure Android SDK, Java 17, Android 8.0+ / API 26–35).

## Features
- **Minimalist UI**: Clean List & Grid views (`GridView` ViewHolder recycling for smooth scrolling on large folders)
- **Light & Dark Themes**: Instant theme switching with persistence
- **Breadcrumb Navigation**: Tap any path segment to jump straight back
- **Full Storage Access**: `MANAGE_EXTERNAL_STORAGE` on Android 11+ (with legacy permissions for Android 8–10)
- **Storage Analyzer**: Total/used/free disk bar, category breakdown by size & count, and top largest files
- **Multi-Select Batch Operations**: Long-press to select multiple files/folders for Copy, Move, Compress to ZIP, Share, or Delete
- **Sorting & Filtering**: Sort by Name (A–Z / Z–A), Date (Newest / Oldest), Size (Largest / Smallest), or Type; inline search & category chips (`Images`, `Videos`, `Audio`, `Docs`, `Archives`, `APKs`)
- **Built-in Preview & Details**: Image preview, monospace text/code viewer (up to 200 KB with copy), and async folder size calculation
- **ZIP Support**: Compress single/multiple items to `.zip` and extract archives with Zip-Slip path traversal protection
- **Recycle Bin (Trash)**: Safe delete with original path metadata, Restore, Delete Permanently, and Empty Trash
- **Thumbnails**: Lightweight async LRU cache for image and video thumbnails
- **Private & Offline**: Zero internet permission, zero analytics, zero tracking

## Project Structure
- `MainActivity.java` — Main minimalist UI, navigation, selection mode, clipboard, list/grid adapter
- `AppTheme.java` — Light/Dark palette tokens and drawable helpers
- `FileItem.java` — File metadata, MIME/category detection, size/date formatting
- `FileOps.java` — Safe recursive copy, move, delete, unique naming, folder size calculation
- `TrashManager.java` — Built-in Recycle Bin with JSON index & instant move
- `ZipUtil.java` — ZIP compression & extraction with Zip-Slip protection
- `StorageAnalyzer.java` — `StatFs` disk usage + category breakdown + largest files scan
- `ThumbLoader.java` — Async LRU bitmap thumbnail loader
- `FileDialogs.java` — Details, image/text preview, storage analyzer, and Recycle Bin dialogs
- `AppFileProvider.java` — Zero-dependency `ContentProvider` for opening/sharing files securely on Android 7+

## Build APK
### GitHub Actions (recommended)
Push to `main` → open **Actions > Build SwiftFiles APK** → download **`SwiftFiles-debug-apk`** → unzip and install `app-debug.apk`.

### Local Build
```bash
gradle --no-daemon assembleDebug
```
Output: `app/build/outputs/apk/debug/app-debug.apk`
