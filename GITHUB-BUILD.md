# GoldLine APK — Free Cloud Build Setup (GitHub Actions, $0)

## The route
GitHub Actions builds the APK in the cloud for free. No PC needed, no
payment, no Play Store $25 fee.
- Public GitHub repo: unlimited free Actions minutes.
- Private GitHub repo: 2,000 Linux minutes/month free. One GoldLine debug
  build takes ~5–10 minutes, so ~200+ builds/month fit in the free tier.
- The workflow file is at `.github/workflows/build-apk.yml` (already prepared
  in this folder and being added to the GoldLine project by the builder).
- Output: a debug APK (`app-debug.apk`) you can sideload on any Android
  phone — install it straight from a download, no store needed.

## What is already done
- GoldLine Android project is complete: package `com.herbeck.goldline`,
  SDK 34, v1.0, Gradle 8.7 / AGP 8.5.2, MainActivity WebView shell, real
  AdMob App ID `ca-app-pub-9091488349828964~7971265338`, launcher icons from
  the gold coin + lightning artwork, 512px store icon, web build synced
  into `android/app/src/main/assets/public`.
- GitHub Actions workflow written and validated (see `build-apk.yml`).
- The builder was asked to add the same workflow + a `GITHUB-BUILD.md`
  into the project itself.

## The ONE step only the user can do
A GitHub account + repo cannot be created by an agent alone — it needs the
owner's login/email verification. One step:
1. Create a free GitHub account (github.com/signup) if Robert doesn't have
   one, then create a new repo (e.g. `goldline-android`) and push the
   GoldLine project files into it (or hand the project ZIP to Dross to push
   with `gh` once logged in).
2. The workflow runs automatically on push. Download the APK from the run:
   Actions tab > latest run > Artifacts > `goldline-debug-apk`.
3. Send the APK file to the phone (or download it on the phone from the
   GitHub run page) and tap it to install. Allow "Install unknown apps"
   for the browser/files app once, if Android asks.

## What the APK is / is not
- It IS a real, installable debug APK: GoldLine, live ESPN feed, parlays,
  sliders, live bet trackers, points, leagues, Season Pass, AdMob units
  with the real IDs plugged in.
- It is NOT store-signed: a debug APK installs fine by sideloading, but
  Amazon Appstore / Samsung Galaxy Store / Google Play want a
  release-signed APK/AAB. That needs a release keystore — generate once
  (free, `keytool -genkeypair`), store it as GitHub secrets, and uncomment
  the signed-release job in the workflow. That is a later step, not needed
  to install and test the app.
- AdMob: the account is created and the IDs are in the app, but AdMob is
  still under review (24h–2 weeks) and the payment profile must stay
  complete before payouts start. Ads will show as test/placeholder until
  review passes.

## Fallback if GitHub is not an option
- Codemagic free tier: 500 macOS minutes/month for individuals — also
  needs the code in a GitHub/Bitbucket/GitLab repo, so it has the same
  one-step repo requirement.
- Local build: install free Android Studio on any PC and open the project
  (steps in the project's `BUILD-APK.md`). This VM has no Java/Android SDK,
  so a local compile here would first need the SDK (~2 GB download) plus
  the project source files.

## Files in this folder
- `.github/workflows/build-apk.yml` — the exact workflow to drop into the
  repo root (same file the builder is adding to the project).
