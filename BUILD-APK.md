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
for testing and direct-APK distribution. When the keystore environment
variables are set, the same build signs with the real upload keystore
instead. With `GOLDLINE_UNSIGNED_RELEASE=true` it applies no signing
at all and emits `app-release-unsigned.apk`. Those are exactly the
paths the GitHub release job takes; see the next section.

## Signed release APK (real AdMob ads) — GitHub Actions

The workflow's `goldline-debug-apk` artifact is a DEBUG build, and
debug builds only ever serve Google's TEST ads: `MainActivity` picks
the test units whenever `BuildConfig.DEBUG` is true. Real ads need the
RELEASE build. The workflow's second job, **Build signed release
APK**, produces it — `assembleRelease` on JDK 17 / Gradle 8.7 — and it
never fails over signing. It takes one of two paths:

- **Signed path (all four secrets set):** the job signs with the real
  upload keystore and uploads the installable `app-release.apk` as the
  **`goldline-release-apk`** artifact. The keystore and its passwords
  come from four repo secrets — no keystore, password, or base64 value
  is stored anywhere in this project; the keystore is decoded into the
  runner's temp directory at build time and exists only for that run.
- **Unsigned path (any secret missing):** the job still succeeds. It
  builds the same release APK with NO signing config
  (`GOLDLINE_UNSIGNED_RELEASE=true`, so Gradle emits
  `app-release-unsigned.apk` instead of falling back to debug signing)
  and uploads it as the **`goldline-release-unsigned-apk`** artifact.
  An unsigned APK cannot be installed or uploaded to a store as-is:
  sign it locally with the release keystore before distributing it
  (step 1b below). `BuildConfig.DEBUG` is still false, so once signed
  it serves real ads exactly like the signed path.

### 1. Add the four secrets to the repo (one time, signed path only)

Repo → **Settings → Secrets and variables → Actions → New repository
secret**, four times:

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | The upload keystore file (PKCS12, `.p12`), base64-encoded |
| `KEYSTORE_PASSWORD` | The keystore (store) password |
| `KEY_ALIAS` | The key alias inside the keystore |
| `KEY_PASSWORD` | That key's password |

Make the base64 value from the keystore file with
`base64 -w0 goldline-keystore.p12` (macOS:
`base64 -i goldline-keystore.p12`) and paste the output as the
`KEYSTORE_BASE64` secret. Keep the keystore file itself backed up
somewhere safe: every future release must be signed with this same
key, and it cannot be recovered from the repo or from an APK.

The secrets are optional. If any one of them is missing, the release
job does not fail — it names the missing ones in a warning and takes
the unsigned path instead. It never silently falls back to a
debug-signed APK: the signed and unsigned artifacts have different
names so they cannot be confused.

### 1b. Sign the unsigned APK locally (unsigned path only)

If the run produced **`goldline-release-unsigned-apk`**, download and
unzip it, then sign `app-release-unsigned.apk` with the release
keystore on any machine with the Android SDK build-tools (or a JDK)
installed:

```sh
# Align first (required before signing):
zipalign -v -p 4 app-release-unsigned.apk app-release-aligned.apk

# Sign with the release keystore (prompts for the passwords):
apksigner sign --ks goldline-keystore.p12 --out app-release.apk app-release-aligned.apk

# Confirm the signature:
apksigner verify --print-certs app-release.apk
```

(`zipalign` and `apksigner` ship with the Android SDK build-tools;
with only a JDK, `jarsigner` can sign instead, but `apksigner` is the
recommended tool for APKs.) The result, `app-release.apk`, is the
final distributable file — the same signed release build the signed
path uploads, so it serves real AdMob ads and can be sent to testers
or uploaded to Amazon Appstore / Samsung Galaxy Store. Every future
release must be signed with this same keystore: Android and the
stores reject an update signed with a different key.

### 1c. If the repo workflow has no release job (ZIP uploads)

The repo's extract workflow reverts any `.github/workflows` changes
that arrive inside a ZIP (it runs `git checkout -- .github/workflows`),
so the release job in this project's ZIP never reaches `main` — a run
from a ZIP upload builds the debug job only. Work around it by pasting
the job in through the GitHub web editor, which the extract workflow
cannot revert:

1. In the repo, open `.github/workflows/build-apk.yml` and click the
   pencil icon (**Edit this file**).
2. Scroll to the end of the file and paste the block below, unchanged,
   at the very end. It sits under the workflow's existing top-level
   `jobs:` key, alongside the `build` job — do not add another `jobs:`
   line.
3. Commit the change directly to `main`.

The same block also ships at the project root as `RELEASE-JOB.yml`,
ready to copy:

```yaml
  release:
    name: Build signed release APK
    runs-on: ubuntu-latest

    steps:
      - name: Check out the project
        uses: actions/checkout@v4

      - name: Set up JDK 17 (Temurin)
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "17"

      # Provides a Gradle 8.7 install (used to bootstrap the wrapper
      # below) and turns on Gradle build/dependency caching.
      - name: Set up Gradle 8.7 with caching
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: "8.7"

      # The project ships gradle/wrapper/gradle-wrapper.properties but not
      # the wrapper jar/scripts (they are generated files). Generate them
      # once here so ./gradlew exists for the build steps.
      - name: Generate the Gradle wrapper if missing
        working-directory: android
        run: |
          if [ ! -f gradlew ] || [ ! -f gradle/wrapper/gradle-wrapper.jar ]; then
            gradle wrapper --gradle-version 8.7
          fi
          chmod +x gradlew

      # Detect whether all four signing secrets are set. Missing
      # secrets do NOT fail this job: they switch it to the unsigned
      # path below, so the release build always produces an artifact.
      # (Signing is never silently faked with the debug key — the two
      # paths produce differently named artifacts so they cannot be
      # confused.)
      - name: Check whether the signing secrets are set
        id: signing
        env:
          KEYSTORE_BASE64: ${{ secrets.KEYSTORE_BASE64 }}
          KEYSTORE_PASSWORD: ${{ secrets.KEYSTORE_PASSWORD }}
          KEY_ALIAS: ${{ secrets.KEY_ALIAS }}
          KEY_PASSWORD: ${{ secrets.KEY_PASSWORD }}
        run: |
          missing=""
          [ -z "$KEYSTORE_BASE64" ] && missing="$missing KEYSTORE_BASE64"
          [ -z "$KEYSTORE_PASSWORD" ] && missing="$missing KEYSTORE_PASSWORD"
          [ -z "$KEY_ALIAS" ] && missing="$missing KEY_ALIAS"
          [ -z "$KEY_PASSWORD" ] && missing="$missing KEY_PASSWORD"
          if [ -z "$missing" ]; then
            echo "available=true" >> "$GITHUB_OUTPUT"
            echo "All four signing secrets are set — building the signed release APK (artifact goldline-release-apk)."
          else
            echo "available=false" >> "$GITHUB_OUTPUT"
            echo "::warning::Signing secrets not set (missing:$missing) — building the UNSIGNED release APK instead (artifact goldline-release-unsigned-apk). Sign it with the release keystore locally before installing or distributing it; see BUILD-APK.md, 'Signed release APK'."
          fi

      # Decode the PKCS12 keystore from the KEYSTORE_BASE64 secret into
      # the runner's temp directory. It exists only for this run; the
      # base64 value and the decoded file never touch the repo.
      - name: Decode the signing keystore
        if: steps.signing.outputs.available == 'true'
        env:
          KEYSTORE_BASE64: ${{ secrets.KEYSTORE_BASE64 }}
        run: |
          echo "$KEYSTORE_BASE64" | base64 --decode > "$RUNNER_TEMP/goldline-keystore.p12"
          ls -l "$RUNNER_TEMP/goldline-keystore.p12"

      # assembleRelease with the keystore environment exported:
      # android/app/build.gradle's signingConfigs.release reads
      # GOLDLINE_KEYSTORE_FILE / KEYSTORE_PASSWORD / KEY_ALIAS /
      # KEY_PASSWORD and signs app-release.apk with the real key.
      # BuildConfig.DEBUG is false in this build, so MainActivity
      # serves GoldLine's real AdMob units, not Google's test units.
      - name: Build the signed release APK
        if: steps.signing.outputs.available == 'true'
        working-directory: android
        env:
          GOLDLINE_KEYSTORE_FILE: ${{ runner.temp }}/goldline-keystore.p12
          KEYSTORE_PASSWORD: ${{ secrets.KEYSTORE_PASSWORD }}
          KEY_ALIAS: ${{ secrets.KEY_ALIAS }}
          KEY_PASSWORD: ${{ secrets.KEY_PASSWORD }}
        run: ./gradlew assembleRelease

      - name: Upload the signed release APK
        if: steps.signing.outputs.available == 'true'
        uses: actions/upload-artifact@v4
        with:
          name: goldline-release-apk
          path: android/app/build/outputs/apk/release/app-release.apk
          if-no-files-found: error

      # No-secrets path: assembleRelease with NO signing config.
      # GOLDLINE_UNSIGNED_RELEASE=true tells android/app/build.gradle
      # to apply no signingConfig to the release build type at all
      # (instead of its debug-signing fallback), so Gradle emits
      # app-release-unsigned.apk. BuildConfig.DEBUG is still false,
      # so this is the real release build — it just carries no
      # signature yet. Sign it with the release keystore locally
      # before installing or distributing it (BUILD-APK.md).
      - name: Build the unsigned release APK
        if: steps.signing.outputs.available != 'true'
        working-directory: android
        env:
          GOLDLINE_UNSIGNED_RELEASE: "true"
        run: ./gradlew assembleRelease

      - name: Upload the unsigned release APK
        if: steps.signing.outputs.available != 'true'
        uses: actions/upload-artifact@v4
        with:
          name: goldline-release-unsigned-apk
          path: android/app/build/outputs/apk/release/app-release-unsigned.apk
          if-no-files-found: error
```

### 2. Run the release workflow

Repo → **Actions** → **Build GoldLine APK** → **Run workflow**. Both
jobs run; the one you want is **Build signed release APK**. It goes
green either way. Download the artifact from the run's Artifacts
section: **`goldline-release-apk`** (the signed `app-release.apk`) on
the signed path, or **`goldline-release-unsigned-apk`** (the
`app-release-unsigned.apk` from step 1b) on the unsigned path.

### 3. Install the signed APK

**Uninstall the debug APK first.** The release APK is signed with a
different key, so Android refuses to install it over the debug build
("App not installed"). Uninstall GoldLine, then tap `app-release.apk`
and allow "install unknown apps" as usual. This is the same for the
locally signed APK from step 1b — what matters is the release key, not
where the signing happened. Note: uninstalling clears the app's
on-device data — points and bets live on the phone — so the release
install starts fresh.

Because `BuildConfig.DEBUG` is false in this build, `MainActivity`
serves GoldLine's real AdMob units — real ads, not Google's test ads.

## 4. For store upload (Amazon / Samsung / Play)

- Create a real upload keystore once:
  `keytool -genkeypair -keystore goldline-upload.jks -alias goldline -keyalg RSA -keysize 2048 -validity 10000`
  (GoldLine's keystore already exists — it is the one behind the repo
  secrets in "Signed release APK" above; never create a second one.)
- The release `signingConfig` in `android/app/build.gradle` already
  reads the keystore from the `GOLDLINE_KEYSTORE_FILE` /
  `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD` environment
  variables — export them locally (or let the GitHub release job do
  it), bump `versionCode` / `versionName`, and build an **AAB** for
  Play: `./gradlew bundleRelease`.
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
