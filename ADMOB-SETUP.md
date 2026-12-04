# AdMob setup — GoldLine (configured)

Real AdMob IDs for GoldLine, under the owner's **herbeckrob@gmail.com**
AdMob account, are plugged in. Ad behavior and caps are unchanged.

## IDs in place

- **Publisher ID:** `ca-app-pub-9091488349828964`
- **App ID (Android):** `ca-app-pub-9091488349828964~7971265338`
- **Banner unit:** `ca-app-pub-9091488349828964/6423601133`
- **Interstitial unit:** `ca-app-pub-9091488349828964/5345101992`
- **Rewarded unit:** `ca-app-pub-9091488349828964/3797437790`

## Where they live

- **Central config:** `client/src/admob.ts` — holds
  `ADMOB_APP_ID_ANDROID`, `ADMOB_PUBLISHER_ID`, and `ADMOB_UNITS`
  (`banner`, `interstitial`, `rewarded`). Slots read their configured
  state from this file; Profile → Settings & ads → "AdMob units — config
  status" shows each unit as "Real ID set — ready for the native build".
- **Android packaging:** the `android/` folder is a complete, compilable
  Gradle project (see `BUILD-APK.md` at the project root for the build
  steps). `android/app/build.gradle` sets the `adMobAppId` manifest
  placeholder to the real App ID and declares the Google Mobile Ads SDK
  dependency (`com.google.android.gms:play-services-ads`);
  `android/app/src/main/AndroidManifest.xml` carries the AdMob
  `APPLICATION_ID` meta-data via that placeholder, and `MainActivity`
  initializes the Mobile Ads SDK at launch.
- **app-ads.txt:** `android/app-ads.txt` carries the publisher line
  `google.com, pub-9091488349828964, DIRECT, f08c47fec0942fa0`. It still
  needs to be hosted at the root of the developer website domain on the
  store listings (`https://your-domain/app-ads.txt`) when the app ships.

## Behavior & caps (unchanged)

- Banners on Home / Games / My Bets only.
- Rewarded capped at 5 per day (server-enforced); rewarded covers
  +250 pts / double daily bonus / revive streak.
- Interstitials only every 3rd settled bet and after Season Pass claims,
  never while placing a bet.
- The Ad-Free upgrade removes banners & interstitials (rewarded stays
  opt-in only).

Points still have no cash value and there is still no real-money
wagering or cash-out.
