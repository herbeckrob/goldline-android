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
  targetSdk 34, version 1.5 (6).
- **Shell:** `MainActivity` — full-screen WebView that serves the bundled
  web app through `WebViewAssetLoader` from the secure https origin
  `https://appassets.androidplatform.net/assets/public/index.html`, with
  the AdMob SDK initialized from the manifest App ID
  (`ca-app-pub-9091488349828964~7971265338`) and AdMob ads wired
  through the `GoldLineAds` JS bridge (native banner under the WebView,
  preloaded interstitial + rewarded; release builds use GoldLine's
  real units — see ADMOB-SETUP.md). The web bundle itself contains NO
  ads at all: every simulated in-page ad slot (fake banner, fake
  rewarded card, fake interstitial) was removed in v1.5 — the native
  SDK units are the only ads that exist.
- **⚠️ Debug builds can NEVER show real ads:** the GitHub workflow's
  installable artifact is the DEBUG APK (`assembleDebug`), and
  `MainActivity` selects Google's official TEST ad units whenever
  `BuildConfig.DEBUG` is true. So the debug APK only ever serves
  Google's test ads — that is expected, not a bug. Real ads require
  the signed RELEASE build (`assembleRelease` / `bundleRelease`),
  which uses GoldLine's real AdMob units.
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
- **Still-broken-on-device fix (v1.3):** v1.2's APK contained every file
  and the same bundle booted fine in desktop tests, yet the installed
  app still never started on a real phone. Two device-level causes were
  found and both are fixed. (1) The bundled page loads its app bundle as
  an ES module in CORS mode, and `WebViewAssetLoader` responses carry
  no CORS headers, so the WebView could refuse the script. v1.3 removes
  the request entirely — `android/sync-web.sh` now inlines the JS bundle
  and CSS into the bundled `index.html` (`android/inline-web.mjs`), so
  the app needs no external script or stylesheet at all — and
  `MainActivity` additionally adds `Access-Control-Allow-Origin: *` to
  every asset-loader response as a second layer. (2) The shell used
  `WebViewClientCompat` with an `android.webkit.WebResourceError`
  override — a signature that does not compile against the Compat
  client (it failed two CI builds and was hand-patched only in the
  GitHub repo, never in this source). The shell now uses the plain
  `WebViewClient` (minSdk 24 covers the API-23 callback), so this
  source compiles exactly as shipped. The shell also logs the page's
  console messages to logcat (`GoldLine` tag) so a failed boot is
  diagnosable. The on-device engine also got faster: league boards and
  prop summaries are fetched in parallel and a cached slate renders
  instantly on reopen while the feed refreshes in the background.
  **Anyone with an older APK must rebuild and reinstall — the fixes are
  in the native shell and the bundled page.**
- **Stripe LIVE checkout (v1.5):** the Points shop's Buy buttons open
  the pack's live Stripe Payment Link inside the WebView (Starter
  $2.99 / 1,000 pts, Pro $6.99 / 3,000, GOAT $14.99 / 8,000, Ad-Free
  $4.99 — live account "Goldline", charges enabled). After a completed
  payment Stripe redirects to
  `https://appassets.androidplatform.net/payment-success?pack=<pack>&session=<id>`;
  `MainActivity` intercepts that navigation (it is not a real page),
  reloads the app, and hands the URL to the page through the
  `GoldLinePay` bridge / sessionStorage. The page claims it through its
  `claimStripePayment` action, which grants ONCE per checkout session
  id (starter +1,000 pts, pro +3,000, goat +8,000, ad_free turns
  Ad-Free on). Cancelling or closing checkout produces no redirect, so
  nothing is granted and nothing is charged. There is no payment
  backend, so the grant happens on the redirect return inside the app
  and cannot be server-verified; no Stripe secret key exists anywhere
  in the app or project — only the public Payment Link URLs. AdMob is
  approved (2026-12-04), so the release build's real ad units serve
  real ads; rewarded points still land only when a real rewarded ad
  plays to completion.
