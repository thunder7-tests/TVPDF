# TVPDF: PDF viewer for Android TV

Native Android TV app (Kotlin, Jetpack Compose for TV). Built for a remote: D-pad navigation, large UI, dark theme.

## Build the APK

**Option A: Android Studio (easiest)**
1. Install Android Studio (Ladybug or newer).
2. File > Open > select this `TVPDF` folder and let Gradle sync (it downloads everything).
3. Build > Build Bundle(s) / APK(s) > Build APK(s).
4. APK is at `app/build/outputs/apk/debug/app-debug.apk`.

**Option B: GitHub Actions (no local setup)**
1. Push this folder to a GitHub repo (branch `main`).
2. Open the Actions tab > "Build TVPDF APK" > Run workflow.
3. Download the `TVPDF-apk` artifact (contains `app-release.apk`, ready to sideload).

## Install on your Android TV
1. On the TV: Settings > Device Preferences > About > tap "Build" 7 times, then enable
   Developer options > USB/Network debugging. Also allow installs from unknown sources.
2. Easiest: put the APK on a USB stick and open it with a file manager app on the TV, or use the
   "Send Files to TV" app. Or with adb:
   `adb connect <tv-ip>:5555` then `adb install -r app-release.apk`.
3. Launch "TVPDF" from the TV home screen.

## Remote control map
| Key | Viewer | Lists |
|---|---|---|
| Left / Right | Previous / next page (pans when zoomed) | Move focus |
| Up / Down | Scroll page (flips page at the edge) | Move focus |
| OK | Show / hide controls | Open item |
| Back | Close panel, then exit viewer | Go back |
| Hold Left / Right | Fast page skip | n/a |
| Play/Pause | Toggle fit width / fit page | n/a |
| Menu | Show controls | n/a |

## Project layout
- `pdf/PdfSession.kt`: renders pages (Android PdfRenderer) with a bitmap cache
- `pdf/PdfSearch.kt`: in-document text search with highlight rectangles (PdfBox-Android)
- `data/`: Room database (recent files, last page) and settings
- `ui/Viewer.kt`: reader, overlay, search bar, go-to-page, page grid
- `ui/Browser.kt`, `ui/Home.kt`, `ui/Settings.kt`: other screens
- `res/drawable/`: logo, adaptive icon, TV banner, splash

## Known limits (v1)
- Password-protected PDFs show an error. Scanned PDFs have no searchable text (no OCR).
- File browsing needs "All files access" (Android 11+). If your TV has no such settings screen,
  use "System picker" instead.
- Search highlights are approximate for PDFs with unusual fonts or ligatures; the match page is
  always found.
- Recent-file cards show a PDF tile, not a real page thumbnail.
