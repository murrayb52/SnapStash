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
rename, reorder, re-folder or delete them at any time. A folder can also have a **picture**
(Edit folder → Picture → Choose), shown on the folder, in SnapStash Quick and on its shortcut. No buttons or folders are built in.

**Everyday use:**

1. Tap the **camera circle** on a folder on the app's home screen, use SnapStash Quick, or use a
   home-screen shortcut that opens that camera directly. Tapping the rest of a folder shows the
   photos already in it, in your phone's file manager.
2. Tap the shutter. By default it's **one shot**: the photo is saved, "Saved" shows briefly, and
   SnapStash closes. For several photos, turn on the switch next to the shutter (it shows **1** when
   off and **∞** when on) first; the camera then stays open and every tap saves another photo. It's off again each time
   the camera opens.
   - **Focus:** tap the preview to focus on that spot. Before every shot the camera also focuses
     on the last tapped spot (or the centre), so close-up receipts come out sharp.
   - **Location:** photos are tagged with GPS coordinates in their EXIF data, like the built-in
     camera, so Google Photos or Samsung Gallery can show where each was taken. The pin under
     the saved count turns yellow once there is a location fix. Turn it off in
     **Settings → Camera → Save location**.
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

1. Tap the folder on the home screen, in SnapStash Quick, or its home-screen shortcut. The camera opens as a scanner, with a **Torch**
   button for dark garages.
2. Point at the code. There's no shutter: as soon as SnapStash reads a link, its page opens.
3. Pay, then close the page. SnapStash closes with it and leaves the recent-apps list, so there's
   no camera app or browser tab left to swipe away.

**Where the page opens** is a setting, **Settings → Scanned pages → Open in**:

| | Firefox (default) | SnapStash |
|---|---|---|
| What it is | Firefox's in-app tab (a Custom Tab), on top of SnapStash | SnapStash's own page view (Android's WebView) |
| Your Firefox logins, saved cards | ✅ | ❌ |
| To finish | Tap the tab's **✕** (or Back out of it) | Tap **Done** |
| Fallback | If Firefox isn't installed or won't open, the page opens in SnapStash | |

In SnapStash's own page view, Back steps back through the page, then returns to the scanner, and
**⋮ → Open in browser** hands the page to your browser if something on it needs one. Links to
other apps, such as a banking app confirming a card payment, open that app.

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

### SnapStash Quick (gesture launcher)

SnapStash installs a second launcher entry, **SnapStash Quick**, made to be opened by a
home-screen gesture (in Octopi or Nova, set a gesture's action to open the app *SnapStash Quick*).
It shows a card that floats up from the bottom of the home screen, with the home screen still
visible around it:

- **Tap a folder** in the list to open SnapStash's camera for it.
- **Swipe up anywhere** to go straight to the phone's normal camera app (the hint is at the bottom
  of the card). It fires as soon as the swipe passes a short distance, without waiting for your
  finger to lift.
- **Tap outside the card**, or press back, to go back to the home screen.
- **Open app** in the corner opens the full app.

The card grows taller as you add folders. Once it reaches the top of the screen, the list scrolls.
How it appears is set in **Settings → Quick launcher**: *Slide up* (default), *Pop*, *Fade* or
*None*. Opening a camera is always instant; only closing back to the home screen animates.

The card is built for speed: plain Android views rather than Compose, a see-through window with no
window animation or splash, and nothing left behind in Recents. While it is showing, it warms up
the camera library in the background so a folder's camera opens faster.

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
  app. The runtime permissions are the camera and, optionally, location (to tag photos with where they were taken).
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
- **Scanned pages open in Firefox's Custom Tab, or in an in-app WebView.** Firefox starts its
  Custom Tab activity in the calling app's task (no `FLAG_ACTIVITY_NEW_TASK`), so the tab sits on
  top of SnapStash in SnapStash's own recents entry. When it's closed, `MainActivity` resumes and
  calls `finishAndRemoveTask()`. The WebView is the fallback, and a setting while both are tried
  on the phone: it can't use Firefox's saved cards, but its **Done** is fully under our control.
- **No accounts and no settings screen.** Photo buttons never use the network; only a scan
  button's page does.

## Building and installing

**Easiest (no tools needed):** every push runs the GitHub Actions workflow
[`Build APK`](.github/workflows/build.yml). Open the latest run under the repo's **Actions** tab,
download the `snapstash-<version>` artifact (e.g. `snapstash-0.2.12`), unzip it, and install the
APK inside on the phone (you will need to allow "Install unknown apps" for your browser
or file manager).

Versions are `<major.minor>.<CI run number>`. Major.minor is `snapstash.version` in
`gradle.properties`, and the run number is also the `versionCode`, so each build is newer than the
last. The installed version is shown at the bottom of Settings.

The `snapstash-<version>` APK is the optimised release build (shrunk by R8, not debuggable), which
starts noticeably faster. A `-debug` APK is uploaded alongside it for troubleshooting.

> Every build, release and debug, is signed with the same debug key, `app/signing/debug.keystore`, so a new build
> installs over the previous one and keeps your buttons. It's a debug key, committed to the repo on
> purpose, and not suitable for Play Store releases.

**Screenshots:** CI also renders the main screens (home, settings, edit folder, camera, quick launcher) with
Roborazzi. For builds of `main` they're published to the
[`ci-screenshots`](../../tree/ci-screenshots) branch, so you can review the UI without installing.

**Locally:** install [Android Studio](https://developer.android.com/studio), open this folder,
and press Run with the phone connected over USB. Or, from a terminal with the Android SDK
installed:

```sh
./gradlew assembleRelease      # APK at app/build/outputs/apk/release/app-release.apk (version 0.1-local)
./gradlew assembleDebug        # APK at app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # unit tests
```

## Project layout

```
app/src/main/java/io/github/murrayb52/snapstash/
  MainActivity.kt    Entry point; routes shortcut intents straight to a camera
  QuickLaunchActivity.kt  "SnapStash Quick": swipe up for the system camera, tap a folder
  HomeScreen.kt      The big buttons (or a prompt to add the first one)
  SettingsScreen.kt  Add / rename / choose folder / reorder / delete buttons
  CameraScreen.kt    CameraX viewfinder, shutter, save confirmation and errors
  ScanScreen.kt      Scan buttons: CameraX + ML Kit scanner, torch, unfamiliar-link warning
  ScanLinks.kt       What a scanned code is: a link, a link to an unfamiliar site, or text
  ScanPages.kt       Scanned pages setting; opens a page in Firefox's in-app tab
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
