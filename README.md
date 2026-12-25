# SwiftFiles

Modern, private, ad-free Android file manager rebuilt with **Kotlin, Jetpack Compose, and Material 3** (`com.swiftfiles.app`, Android 8.0+ / API 26–35).

## Highlights
- **Material 3 & Material You**: Dynamic wallpaper colors on Android 12+, smooth animations, expressive rounded cards, and **Light / Dark / System / True AMOLED** (`#000000`) themes.
- **Optimized for Nothing Phone (3a)**: Edge-to-edge layout with punch-hole insets, true OLED black mode, predictive back gesture support, crisp monospaced metrics, and adaptive + monochrome themed home-screen icon.
- **100% Offline & Private**: Zero `INTERNET` permission, zero ads, zero subscriptions, zero trackers or analytics.

## Features
- **Storage Dashboard**: Animated segmented arc gauge showing used/free space, file & folder counts, volume switcher, favorites shelf, and recent files.
- **Internal, Removable & SAF Storage**: Browse internal storage, auto-detected SD/USB volumes, and user-connected folders via Android's Storage Access Framework (`OPEN_DOCUMENT_TREE`).
- **Categories & Smart Views**: Images, Videos, Audio, Documents, Downloads, APKs, Archives, Recents, and Favorites.
- **Full File Operations**: Search, sort (Name, Date, Size, Type, Folders first, Hidden files), Grid/List views, breadcrumbs, multi-select batch actions, copy, move, rename, share, create folder/file, and paste bar.
- **Recycle Bin (`.SwiftFilesTrash`)**: Backward-compatible soft delete with original path metadata, Restore, Restore All, Delete Permanently (confirmed), and Empty Bin (confirmed).
- **Built-in Utilities**:
  - **Storage Analyzer** with category breakdown bars and largest files list
  - **Large File Finder** (`≥ 5 / 10 / 50 / 100 / 500 MB`)
  - **Duplicate File Finder** (fast 3-phase size → prefix SHA-256 → full SHA-256 verification; moves selected duplicates to Recycle Bin only after confirmation)
  - **ZIP Support**: Create `.zip`, preview contents before extracting, and extract with Zip-Slip protection
  - **APK Inspector**: Displays app name, package ID, version, and SDK targets
- **Built-in Viewers & Players**:
  - Pinch-to-zoom & pan **Image Viewer** (with rotation and next/prev navigation)
  - Native `PdfRenderer` **PDF Viewer**
  - Monospace **Text / Code Viewer** (line numbers toggle & copy)
  - Built-in **Audio Player** (seek, ±10s skip, next/prev, playback speed)
  - Full-screen **Video Player** (seek, ±10s skip, external player fallback)

## Build & Verify
```bash
gradle --no-daemon testDebugUnitTest assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions automatically runs unit tests and uploads **`SwiftFiles-debug-apk`** as a downloadable artifact.

## Seamless In-Place APK Updates (Persistent Signing)
By default, GitHub Actions generates a new debug key per run, which causes Android to show **"App not installed"** when installing over an older build. To enable direct in-place updates:

1. Generate a private keystore locally (back it up safely — never commit it to Git):
   ```bash
   keytool -genkeypair -v -keystore swiftfiles-signing.jks \
     -alias swiftfiles -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Base64-encode the keystore:
   ```bash
   base64 -w 0 swiftfiles-signing.jks
   ```
   *(macOS: `base64 -i swiftfiles-signing.jks | tr -d '\n'`, Windows PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("swiftfiles-signing.jks"))`)*
3. Add these **Repository secrets** in GitHub (**Settings → Secrets and variables → Actions → New repository secret**):
   - `ANDROID_KEYSTORE_BASE64` — Base64 output from step 2
   - `ANDROID_KEYSTORE_PASSWORD` — keystore password
   - `ANDROID_KEY_ALIAS` — key alias (e.g. `swiftfiles`)
   - `ANDROID_KEY_PASSWORD` — key password *(optional if same as keystore password)*
4. Uninstall any old randomly signed build **one last time**, install the new signed APK, and all future builds will update cleanly in place while keeping your favorites, settings, themes, and SAF permissions.
