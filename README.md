# LUT Studio — 3D LUT Photo Editor

A cinematic photo editor for **Android** and **desktop** (Windows, macOS, Linux), written in Kotlin with Jetpack Compose and Compose Multiplatform.

Grade your photos with 3D LUT looks and add light, lens and film effects. The interface has aurora lighting, glass panels and neon controls.

![Effects preview](docs/effects_preview.png)

## Download

Every push to `main` builds the app and publishes a new release, versioned `1.0.<build number>`:

**[Latest release →](https://github.com/abdulraheem81/photos-editor-app/releases/latest)**

| Platform | File |
|---|---|
| Android | `LUT-Studio-<version>.apk` (signed release) |
| Google Play | `LUT-Studio-<version>.aab` (App Bundle) |
| Windows | `PhotoEditor3DLut-<version>.exe` |
| macOS | `PhotoEditor3DLut-<version>.dmg` |
| Linux (Debian/Ubuntu) | `photo-editor-3d-lut_<version>-1_amd64.deb` |

> To install the APK, allow installs from unknown sources on your phone.

## Features

### Looks
- **115 built-in 3D LUT looks** in 11 groups, with category filter chips:
  - **Signature (15):** Teal & Orange, Film Portrait, Vintage Film, Golden Hour, Vivid Pop, Nordic Frost, Bleach Bypass, Aurora, Cyberpunk, Desert Sand, Emerald, Pastel Matte, Moody B&W, Noir Cinema and Original
  - **10 photography subjects, 10 looks each:** Portrait · Landscape · Street · Night & City · Food · Wedding · Travel · Nature & Wildlife · Architecture · Black & White
  - Subject looks are built from photographic recipes: tone curve, white balance, split toning, black lift, highlight roll-off, and selective control of skin, foliage and skies. Each one's 3D LUT is generated the first time you use it.
- **Import your own `.cube` LUTs** (Adobe / DaVinci Resolve format)
- **Look strength** slider to blend any look with the original
- **Live thumbnails** of every look on your own photo

### Light
Exposure · Contrast · Highlights · Shadows · Clarity (local contrast)

### Color
Saturation · Vibrance · Temperature · Tint · Matte fade

### Effects
Bloom glow · Film halation · Light leak · Film grain

### Lens
Vignette (dark or white) · Chromatic aberration

### Built-in photo explorer
- Browse all your photos inside the app, grouped by album or folder, with cover thumbnails and photo counts
- Search by file or folder name
- Sort by newest, oldest, name or size, with month sections
- Switch between small and large tiles; large tiles show resolution and file size
- Multi-select with numbered badges for batch mode
- **Android:** reads your photo library (asks for permission, and supports Android 14 "selected photos" access). The system photo picker is still one tap away.
- **Desktop:** scans Pictures, Desktop, Downloads and Documents. Add any folder, refresh, or use the classic file dialog.

### Viewing & comparing
- Pinch or scroll to zoom, drag to pan, double-tap to reset
- Split before/after view with a draggable divider
- Hold a button to see the original
- Live RGB histogram

### Batch mode
- Apply one look and your settings to many photos (up to 50 at a time on Android)
- The batch preview grid updates as you change settings
- Exports in full resolution with a progress bar

### Export
- **Android:** full-resolution JPEG saved to `Pictures/PhotoEditor3DLut` (batch exports go to `Pictures/PhotoEditor3DLut/Batch`)
- **Desktop:** PNG or JPEG, saved wherever you choose

### Ads (Android)
The Android app uses **Unity Ads** (SDK 4.20.1, Game ID `800545271`):
- **Banner** (`BP_Banner_Android`) under the editing dock. It takes no space until an ad loads.
- **Interstitial** (`BP_Interstitial_Android`) after a successful export, at most once every 3 minutes.
- **Rewarded** (`BP_Rewarded_Android`): watching a video unlocks the 100 subject ("Pro") looks for 24 hours. Signature looks and imported `.cube` LUTs are always free. If no ad is available, Pro looks are unlocked anyway.

Debug builds use Unity test ads automatically. You can change the IDs and rules in `app/src/main/java/com/example/photoeditor3dlut/ads/AdsManager.kt` (`AdConfig`). Setting `LOCK_PRO_LOOKS = false` makes every look free.

## How the pipeline works

All editing runs in `ImageEngine`, a pure-Kotlin pipeline that uses every CPU core. Each photo goes through these steps in order:

1. **Lens:** chromatic aberration
2. **Tone:** exposure, white balance, contrast, highlights/shadows, clarity
3. **Color:** saturation, vibrance
4. **Look:** 3D LUT with trilinear interpolation, blended by strength, then matte fade
5. **Light:** bloom and halation from a blurred low-resolution highlight map, then light leak (all screen-blended)
6. **Finish:** vignette, monochrome film grain

The live preview cancels an old render as soon as you move a slider, so it stays responsive.

## Building from source

Requirements: **JDK 17+**, **Android SDK 35**, **Gradle 8.10+**

```bash
# Android debug APK  →  app/build/outputs/apk/debug/
gradle :app:assembleDebug

# Run the desktop app
gradle :desktop:run

# Desktop installers  →  desktop/build/compose/binaries/
gradle :desktop:packageExe   # Windows
gradle :desktop:packageDmg   # macOS
gradle :desktop:packageDeb   # Linux
```

You can also open the project in **Android Studio** and run the `app` configuration.

## Signing

Release builds are signed with the LUT Studio release key.

- **Local builds:** put the key in `signing/` with a `signing/keystore.properties` file, then run `gradle :app:assembleRelease`. The `signing/` folder is git-ignored and must never be committed.

  ```properties
  storeFile=signing/lutstudio-release.jks
  storePassword=…
  keyAlias=lutstudio
  keyPassword=…
  ```
- **GitHub Actions:** add these repository secrets under *Settings → Secrets and variables → Actions*:
  `SIGNING_KEYSTORE_BASE64` (the `.jks` file, base64-encoded), `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`.
  The workflow restores the key, builds the signed APK and App Bundle, and checks the signature. Without the secrets, it signs with a temporary debug key.

> **Back up the key.** If you lose it, you can't ship updates to an app already on Google Play.

## Project structure

```
app/                                   Android app
└─ src/main/java/com/example/photoeditor3dlut/
   ├─ MainActivity.kt                  Main screen (Studio + Batch)
   ├─ filter/
   │  ├─ ImageEngine.kt                Multi-threaded photo pipeline
   │  ├─ Lut3D.kt                      LUT model + all adjustment settings
   │  ├─ Lut3DPresets.kt               Built-in looks + .cube parser
   │  └─ Lut3DProcessor.kt             Bitmap ↔ engine bridge
   ├─ data/PhotoRepository.kt          Loading, saving, batch export
   └─ ui/
      ├─ EditorViewModel.kt            State, previews, jobs
      └─ studio/                       Design system
         ├─ StudioDesign.kt            Aurora background, glass, glow, sliders, viewer, histogram
         └─ StudioControls.kt          Tool dock (Looks / Light / Color / Effects / Lens)

desktop/                               Compose Desktop app (same engine and design)
└─ src/main/kotlin/com/example/photoeditor3dlut/desktop/
   ├─ Main.kt                          Desktop window
   ├─ DesktopLut3D.kt                  BufferedImage ↔ engine bridge
   ├─ ImageEngine.kt, Lut3D.kt, Lut3DPresets.kt
   └─ studio/                          Design system

.github/workflows/build-apk.yml        Builds APK + EXE/DMG/DEB and publishes a release
```

> The engine and design system files are shared as copies: Android and desktop each keep their own, differing only in package name. If you change one, update the other too.

## Tech stack

Kotlin 2.0 · Jetpack Compose (Material 3) · Compose Multiplatform 1.7 · Kotlin Coroutines · Android Photo Picker · MediaStore

Min Android version: **8.0 (API 26)** · Target: **API 35**
