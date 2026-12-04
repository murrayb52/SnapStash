# SnapStash

A minimal Android camera with big buttons that you define yourself, for example **Clicks** and
**Vitality**. Each button opens the camera, and each photo is saved straight into that button's own
folder with the date and time in the filename. The app only captures and files photos. All
processing happens later, in one batch. A button can also be a **scanner**: point it at a QR code,
such as a parking meter's, and the link opens inside SnapStash, with one **Done** tap to close it
all. See [docs/PRODUCT_BRIEF.md](docs/PRODUCT_BRIEF.md) for the
original what and why.

## How it works

**One-time setup:** open **⚙ Settings → + Add button**. Give the button a name, then tap
**Choose folder…**. The system folder picker opens at `Pictures/SnapStash`, where you can pick
an existing folder or create a new one (e.g. `Clicks`). Add as many buttons as you like. You can
rename, reorder, re-folder or delete them at any time. No buttons or folders are built in.

**Everyday use:**

1. Tap a button on the app's home screen, or use a home-screen shortcut that opens that camera
   directly.
2. Tap the shutter. Every tap saves one photo, and the camera stays open for the next one.
3. A green "✓ Saved …" message confirms each photo. If a save fails, for example because the
   folder was deleted, a dialog says **Not saved** and gives the reason.

Photos are full-resolution JPEGs named after the button, e.g. `clicks_2026-11-07_121305.jpg`.
Names sort by time. If two shots land in the same second, the later ones get `_2`, `_3` and so
on, so nothing is overwritten.

A folder can be anywhere the system picker can reach. Keeping them under `Pictures/SnapStash/`
makes them easy to find in any file manager, and Google Photos can back them up: in Google Photos,
open **Library → Photos on device** and turn on backup for each folder once. A folder that a sync
app such as Syncthing or Drive watches works too.

### Scan buttons: QR codes that open a web page

A button can scan a code instead of taking photos, e.g. a **Parking** button for the QR codes on
parking meters. In the button's settings, under **What it does**, choose **Scan a code**.

1. Tap the button (or its home-screen shortcut). The camera opens as a scanner, with a **Torch**
   button for dark garages.
2. Point at the code. There's no shutter: as soon as SnapStash reads a link, its page opens inside
   SnapStash, not in a browser.
3. Pay, then tap **Done**. That closes the page *and* takes SnapStash off the recent-apps list, so
   there's no camera app or browser tab left to swipe away.

Back steps back through the page, then returns to the scanner. **⋮ → Open in browser** hands the
page to your browser if something on it needs one (Google Pay, for example, only works in a
browser). Links to other apps, such as a banking app confirming a card payment, open that app.
Sign-ins and cookies are kept between visits, like a browser's.

**Fake-sticker check.** A button remembers the site of the first link it opens, e.g.
`parkit.co.za`. If a later code goes anywhere else, SnapStash asks before opening it, because a
fake QR sticker over the real one is a known parking scam. **Forget** in the button's settings
clears the remembered site, and the next code you scan sets it again. A code that isn't a link,
such as a product barcode, is shown as text with a **Copy** button.

### Home-screen shortcuts

Every button automatically gets a shortcut:

- **Long-press the SnapStash icon** to see your buttons. Drag one to the home screen.
- Or, in Settings, tap **Add to home screen** on a button.
- Or, from the launcher's widgets/shortcuts list, add **SnapStash camera**. It asks which button
  the shortcut should open, then places it.

Renaming a button renames its shortcut. Deleting a button disables its shortcut.

## Framework choice

| Option | Verdict | Why |
| --- | --- | --- |
| **Kotlin + Jetpack Compose + CameraX** | **Chosen** | Google's own stack for Android. CameraX gives an in-app viewfinder with one-tap repeat shots, and the app picks the folder at the moment of capture. |
| Kotlin + system camera intent (`ACTION_IMAGE_CAPTURE`) | Runner-up | Even less code, but it takes only one photo per launch, so each extra receipt photo means a round trip. Quality and behaviour also depend on whichever camera app is installed. |
| Flutter (`camera` plugin) | Not chosen | Works fine, but adds a second toolchain and a plugin layer between the app and the camera. That buys nothing here, because the app is Android only. |
| React Native / Expo (`expo-camera`) | Not chosen | Same trade-off as Flutter, plus JavaScript dependency churn. Expo is easy to start with but heavier to keep running long-term. |
| MacroDroid / Tasker / Open Camera | Rejected in the brief | Needs file watching, or a global save folder setting. |

Other technical decisions:

- **Storage: the system folder picker (Storage Access Framework).** Each button holds a lasting
  permission to the one folder the user picked for it, so folders are fully user-configurable
  without broad storage permissions. The photos are ordinary files that survive uninstalling the
  app. The only runtime permission is the camera.
- **The file is created in the button's folder before the shutter fires.** A missing or
  disconnected folder is reported at once, and a failed capture deletes its empty file.
- **Buttons are stored as a small JSON list** in the app's preferences.
- **minSdk 29 (Android 10)**, which covers effectively every phone still in use.
- **`CAPTURE_MODE_MAXIMIZE_QUALITY`** at the camera's default (highest) resolution keeps receipt
  text legible.
- **Portrait-locked UI, rotation-aware photos.** The screen stays still, but a landscape shot of a
  board is still saved the right way up.
- **Scanning: ML Kit's bundled barcode model**, fed frames by CameraX's `ImageAnalysis`. It reads
  QR codes and barcodes offline, without Google Play services.
- **Scanned pages open in a WebView inside the app, not a Custom Tab or the browser.** A Custom
  Tab belongs to the browser, so the browser stays in the recent-apps list. Inside the app,
  **Done** can call `finishAndRemoveTask()` and nothing is left behind. The trade-off is that the
  browser's saved cards and Google Pay aren't there, hence **Open in browser**.
- **No accounts and no settings screen.** Photo buttons never use the network; only a scan
  button's page does.

## Building and installing

**Easiest (no tools needed):** every push runs the GitHub Actions workflow
[`Build APK`](.github/workflows/build.yml). Open the latest run under the repo's **Actions** tab,
download the `snapstash-<version>-debug` artifact (e.g. `snapstash-0.2.12-debug`), unzip it, and
install the APK inside on the phone (you will need to allow "Install unknown apps" for your browser
or file manager).

Versions are `<major.minor>.<CI run number>`. Major.minor is `snapstash.version` in
`gradle.properties`, and the run number is also the `versionCode`, so each build is newer than the
last. The installed version is shown at the bottom of Settings.

> Every build is signed with the same debug key, `app/signing/debug.keystore`, so a new build
> installs over the previous one and keeps your buttons. It's a debug key, committed to the repo on
> purpose, and not suitable for Play Store releases.

**Screenshots:** CI also renders the main screens (home, settings, edit folder, camera) with
Roborazzi. For builds of `main` they're published to the
[`ci-screenshots`](../../tree/ci-screenshots) branch, so you can review the UI without installing.

**Locally:** install [Android Studio](https://developer.android.com/studio), open this folder,
and press Run with the phone connected over USB. Or, from a terminal with the Android SDK
installed:

```sh
./gradlew assembleDebug        # APK at app/build/outputs/apk/debug/app-debug.apk (version 0.1-local)
./gradlew testDebugUnitTest    # unit tests
```

## Project layout

```
app/src/main/java/io/github/murrayb52/snapstash/
  MainActivity.kt    Entry point; routes shortcut intents straight to a camera
  HomeScreen.kt      The big buttons (or a prompt to add the first one)
  SettingsScreen.kt  Add / rename / choose folder / reorder / delete buttons
  CameraScreen.kt    CameraX viewfinder, shutter, save confirmation and errors
  ScanScreen.kt      Scan buttons: CameraX + ML Kit scanner, torch, unfamiliar-link warning
  ScanLinks.kt       What a scanned code is: a link, a link to an unfamiliar site, or text
  WebPageScreen.kt   A scanned link's page in a WebView, with Done (close and leave recents)
  CaptureButton.kt   A button: name, photo folder or scan, colour, filename prefix
  ButtonStore.kt     Persists the buttons
  FolderAccess.kt    Folder picker start location, folder permissions, writing files
  PhotoNamer.kt      Filename scheme
  Shortcuts.kt       Launcher shortcuts kept in sync with the buttons
  ShortcutPickerActivity.kt  "SnapStash camera" shortcut from the launcher: pick which button
```

## Open question

From the brief: is a Vitality capture a camera photo of a physical board, or a screenshot on the
phone? For now every button uses the camera. If it's a screenshot, a button could get a
"move latest screenshot here" mode instead.
