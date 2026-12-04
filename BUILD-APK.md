# Build the GoldLine Android APK

The Android project under `android/` is complete and ready to compile:
Gradle project files, app module, launcher activity, launcher icons
(generated from the GoldLine gold-coin artwork), the real AdMob App ID,
and the current web build bundled at
`android/app/src/main/assets/public/`.

**The one thing this workspace cannot do:** there is no Java, Gradle, or
Android SDK in the build sandbox, so no compiled `.apk` binary was
produced here.

**No PC? Use the free cloud route instead:** `GITHUB-BUILD.md` walks
through building the APK on GitHub Actions (free) — push this project to
a GitHub repo, run the "Build GoldLine APK" workflow
(`.github/workflows/build-apk.yml`), and download the APK from the run.
The steps below are the on-a-PC alternative, about 10 minutes the first
time with Android Studio (free).

## 1. Install the tools (one time, free)

- Install **Android Studio** from developer.android.com/studio.
- On first launch it installs the Android SDK (API 34) and a JDK for you.

## 2. Open the project

- Android Studio → **Open** → select this project's `android/` folder.
- Let Gradle sync finish (it downloads Gradle 8.7 and the dependencies,
  including the Google Mobile Ads SDK, automatically).

## 3. Build the APK

Command line equivalent, from the `android/` folder:

```sh
# One time only, if gradlew is missing (generates the wrapper scripts):
gradle wrapper --gradle-version 8.7

# After any web-app change, re-bundle the newest web build:
bash sync-web.sh

# Debug APK (installable on any phone):
./gradlew assembleDebug
# -> app/build/outputs/apk/debug/app-debug.apk

# Release APK:
./gradlew assembleRelease
# -> app/build/outputs/apk/release/app-release.apk
```

The release build is signed with the debug keystore by default
(`signingConfig` in `android/app/build.gradle`) so it installs anywhere
for testing and direct-APK distribution.

## 4. For store upload (Amazon / Samsung / Play)

- Create a real upload keystore once:
  `keytool -genkeypair -keystore goldline-upload.jks -alias goldline -keyalg RSA -keysize 2048 -validity 10000`
- Point the release `signingConfig` in `android/app/build.gradle` at it,
  bump `versionCode` / `versionName`, and build an **AAB** for Play:
  `./gradlew bundleRelease`.
- Host `android/app-ads.txt` at the root of the developer website domain
  used on the store listings so AdMob can verify it.

## 5. Put it on a phone

- Copy `app-debug.apk` to the phone and tap it (allow "install unknown
  apps" for the file manager when asked), **or** connect the phone with
  USB debugging on and click **Run** in Android Studio.

## What's inside

- **App:** `com.herbeck.goldline`, label "GoldLine", minSdk 24,
  targetSdk 34, version 1.2 (3).
- **Shell:** `MainActivity` — full-screen WebView that serves the bundled
  web app through `WebViewAssetLoader` from the secure https origin
  `https://appassets.androidplatform.net/assets/public/index.html`, with
  the AdMob SDK initialized from the manifest App ID
  (`ca-app-pub-9091488349828964~7971265338`). Ad unit IDs live in the web
  layer's central config (`client/src/admob.ts`).
- **Black-screen fix (v1.1):** v1.0 loaded the bundled page from
  `file:///android_asset/...`. A file:// page has an opaque origin, so
  the WebView blocked the app's ES-module bundle on CORS grounds — the
  script never ran and the app opened to a black screen (only the dark
  window background showed). v1.1 serves the same files over the
  appassets https origin, where module scripts load normally. The web
  build also ships a branded boot splash, so the app shows the GoldLine
  mark while loading and a plain-words message if startup ever stalls —
  never a silent black void. **Anyone with the v1.0 APK installed must
  rebuild and reinstall: the fix is in the native shell, so no web-side
  update can reach the old APK.**
- **Icons:** `ic_launcher` / `ic_launcher_round` PNGs at all densities in
  `app/src/main/res/mipmap-*`, generated from the gold coin + lightning
  artwork; a 512×512 store icon is at `android/play-store-icon-512.png`.
- **Live data in the app (v1.2):** the GoldLine backend is not bundled
  in the APK, so the web layer detects the appassets origin and switches
  to its on-device engine (`client/src/localEngine.ts`). It fetches
  games, scores, status, and lines directly from the same live ESPN
  feed the server uses (ESPN's API allows cross-origin reads), refreshes
  on the same 90-second cadence, and keeps points, bets, quests, and the
  rest of the game in the phone's localStorage, settling bets from real
  final scores and box scores. The installed app shows the real live
  slate — no server, no account. Points and bets live on the device
  only: uninstalling the app clears them, and they don't sync with the
  web version. **Anyone with a v1.0 or v1.1 APK installed must rebuild
  and reinstall to get live data.**
