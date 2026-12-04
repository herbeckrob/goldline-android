# Build the GoldLine APK for free — GitHub Actions, no PC needed

GitHub Actions compiles the Android app on GitHub's own computers, for
free. You never install Android Studio and never pay the $25 Play Store
fee. When the build finishes you download a real, installable
`app-debug.apk` (plus a release `.aab`) straight from the workflow run.

Everything the build needs is already in this project:

- `android/` — the complete GoldLine Android project (app
  `com.herbeck.goldline`, real AdMob App ID already set).
- `.github/workflows/build-apk.yml` — the build recipe: Ubuntu runner,
  JDK 17 (Temurin), Gradle caching, `./gradlew assembleDebug`, and
  `./gradlew bundleRelease`, with both outputs uploaded as artifacts.

**Cost:** $0. A free GitHub account includes free Actions minutes for
public repos (and a monthly free allowance for private ones). One
GoldLine build takes only a few minutes.

---

## Step 0 — Get the project files

In the GoldLine app, open **Profile → "Get the app"** and tap
**Download the Android project (.zip)**. Save `goldline-android.zip` to
your phone or computer and unzip it. You should see:

```
.github/workflows/build-apk.yml
android/            (the Android project)
GITHUB-BUILD.md     (this file)
BUILD-APK.md        (the on-a-PC route, only if you ever want it)
ADMOB-SETUP.md      (AdMob notes — IDs are already plugged in)
```

Keep that folder structure exactly as-is — the workflow lives at
`.github/workflows/` at the top level, next to `android/`.

## Step 1 — Create a free GitHub account (skip if you have one)

1. Go to **github.com** and choose **Sign up**.
2. Use any email, pick a username and password, verify the account.
   The free plan is all you need.

## Step 2 — Create a free repository

1. On github.com, click the **+** menu (top right) → **New repository**.
2. Name it e.g. `goldline`.
3. Choose **Public** (public repos get unlimited free Actions minutes)
   or **Private** (works too, uses your monthly free minutes).
4. Leave "Add a README" **unchecked** — this project already has files.
5. Click **Create repository**.

## Step 3 — Push this project into the repo

**Option A — upload in the browser (no tools to install):**

1. On the new repo's page, click **uploading an existing file**
   (in the "Quick setup" box), or **Add file → Upload files**.
2. Drag in **everything** from the unzipped folder — the `android`
   folder, the docs, and the `.github` folder. The `.github` folder is
   the important one: it holds the workflow. If your file picker hides
   folders starting with a dot, zip the whole unzipped folder back up
   and use Option B instead.
3. Click **Commit changes**.

**Option B — git on any computer:**

```sh
cd goldline-android        # the unzipped folder
git init
git add .
git commit -m "GoldLine Android project"
git branch -M main
git remote add origin https://github.com/<your-username>/goldline.git
git push -u origin main
```

(Use the repo address GitHub shows on your repo's page — it has your
real username in it.)

## Step 4 — Run the build

1. In the repo, open the **Actions** tab.
2. If GitHub asks, click **I understand my workflows, go ahead and
   enable them**.
3. Pick **Build GoldLine APK** in the left list.
4. Click **Run workflow** → **Run workflow** (branch: `main`).
   (Pushing to `main` also starts it automatically.)
5. Wait for the run to go green — usually about 3–6 minutes. It sets up
   JDK 17, generates the Gradle wrapper, runs
   `./gradlew assembleDebug`, then `./gradlew bundleRelease`.

If a run ever fails, open it and read the red step — the log says
exactly which step and why. Nothing is charged either way.

## Step 5 — Download the APK

1. Open the finished run (Actions tab → the green run).
2. Scroll to **Artifacts** at the bottom of the run page.
3. Download **`goldline-debug-apk`** — a zip containing
   `app-debug.apk`.
4. **`goldline-release-aab`** is there too — the release bundle
   (`app-release.aab`) for a store upload later. Note: it is signed
   with the debug keystore, so a real store listing still needs a
   proper upload keystore first (see BUILD-APK.md, step 4).

Artifacts are kept on the run for 90 days. Re-run the workflow any time
to build a fresh one — after a web-app update, re-sync the web build
into the Android project first (`bash android/sync-web.sh`, see
BUILD-APK.md) and push again.

## Step 6 — Install it on your Android phone

1. Copy `app-debug.apk` to the phone (or download the artifact zip
   right on the phone, unzip, and tap the APK).
2. Tap the APK and allow **"Install unknown apps"** for your file
   manager / browser when Android asks — that's the standard prompt
   for any direct APK install.
3. GoldLine installs like any app and opens from the app drawer.

## What this does NOT do

- No Google Play listing and no $25 developer fee — Play stays an
  optional later step.
- No AdMob changes — the App ID and ad unit IDs already in the project
  are the ones the build uses.
- The installed app shows the full GoldLine UI from the bundled web
  build; live games/points use the same GoldLine backend as the web
  version once it is reachable from the app.
