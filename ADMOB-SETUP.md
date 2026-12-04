# AdMob setup — GoldLine (wired, real ads)

Real AdMob ads are wired into the Android shell with the Google Mobile
Ads SDK — the installed app shows REAL ads served by AdMob, not
in-page placeholder boxes. IDs are under the owner's
**herbeckrob@gmail.com** AdMob account.

## IDs in place

- **Publisher ID:** `ca-app-pub-9091488349828964`
- **App ID (Android):** `ca-app-pub-9091488349828964~7971265338`
- **Banner unit:** `ca-app-pub-9091488349828964/6423601133`
- **Interstitial unit:** `ca-app-pub-9091488349828964/5345101992`
- **Rewarded unit:** `ca-app-pub-9091488349828964/3797437790`

## How the ads actually run (v1.3)

- `MainActivity` initializes the Mobile Ads SDK and exposes a
  `GoldLineAds` JavascriptInterface bridge to the web layer:
  - **Banner** — a native `AdView` in the activity layout, below the
    WebView (it never covers the app's bottom navigation). The page
    shows/hides it with the same rules as before: Home / Games / My
    Bets only, never for Ad-Free users. If an ad fails to load, the
    slot collapses — no empty box.
  - **Interstitial** — preloaded in the shell; the page asks for it at
    the existing moments only (every 3rd settled bet, after Season Pass
    claims), then the shell preloads the next one.
  - **Rewarded** — preloaded in the shell; the page gets the result via
    `window.__goldlineRewardedResult(earned)` and grants points ONLY
    when the SDK reports the reward was earned. If no ad is ready or
    the viewer closes it early, no points are granted and the page says
    so. There is no fake ad box in the installed app.
- **Debug builds use Google's official test ad units**
  (`ca-app-pub-3940256099942544/...`), which always fill — that's how
  the wiring is verified on a device right now. **Release builds use
  the real units above.** The switch is `BuildConfig.DEBUG` in
  `MainActivity`; nothing else changes.
- The web layer's central config is still `client/src/admob.ts`
  (`ADMOB_APP_ID_ANDROID`, `ADMOB_PUBLISHER_ID`, `ADMOB_UNITS`, plus
  the bridge helpers) — keep its unit IDs in sync with the real-unit
  constants in `MainActivity.java`. On the open web (no native bridge)
  the app keeps its in-page ad flow; the native path is APK-only.

## Account approval — what happens when it lands

The AdMob account is currently **under review** (payment profile
complete). Nothing about approval requires a code change or a new APK
build:

- Debug (test-unit) builds keep showing test ads regardless.
- Release builds already carry the real App ID + unit IDs, so the
  moment AdMob approves the account and the ad units are active, the
  same installed release APK starts receiving real ads automatically.
- While the account is under review, real units may return "no fill" —
  the app treats that honestly: banner slot collapses, rewarded taps
  report that the ad didn't play and grant nothing.

## app-ads.txt

`android/app-ads.txt` carries the correct line
`google.com, pub-9091488349828964, DIRECT, f08c47fec0942fa0`. It takes
effect only when hosted at the root of the developer website domain on
the store listings (`https://your-domain/app-ads.txt`); there is no
domain yet, so it is prepared but not yet verifiable by AdMob's
crawler. It does not block ads from serving in the app.

## Behavior & caps (unchanged)

- Banners on Home / Games / My Bets only.
- Rewarded capped at 5 per day; rewarded covers +250 pts / double
  daily bonus / revive streak — and in the app, only after a real ad
  completes.
- Interstitials only every 3rd settled bet and after Season Pass
  claims, never while placing a bet.
- The Ad-Free upgrade removes banners & interstitials (rewarded stays
  opt-in only).

Points still have no cash value and there is still no real-money
wagering or cash-out.
