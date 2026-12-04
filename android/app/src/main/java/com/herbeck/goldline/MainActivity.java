package com.herbeck.goldline;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.webkit.WebViewAssetLoader;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;

import java.util.HashMap;
import java.util.Map;

/**
 * GoldLine native shell — v1.5.
 *
 * v1.4 added Stripe checkout returns (v1.5: live Payment Links). The Points shop's Buy
 * buttons open the pack's Stripe Payment Link inside this WebView
 * (buy.stripe.com navigations stay in-app). After a completed payment
 * Stripe redirects to
 *   https://appassets.androidplatform.net/payment-success?pack=<pack>&session=<id>
 * which is NOT a real page — shouldOverrideUrlLoading intercepts it,
 * stores the URL, reloads the app, and hands the URL to the page two
 * ways: the GoldLinePay JavascriptInterface bridge
 * (getPendingPayment(), read-and-clear) and a sessionStorage drop in
 * onPageFinished plus the page's window.__goldlinePaymentReturn hook.
 * The page claims the return through its claimStripePayment action,
 * which grants ONCE per checkout session id. A cancelled checkout
 * never produces this redirect, so nothing is granted. There is no
 * Stripe secret key anywhere in this shell or the web bundle.
 *
 * Loads the bundled GoldLine web app from assets/public/ through
 * WebViewAssetLoader, which serves it from the secure https origin
 * https://appassets.androidplatform.net/assets/public/index.html.
 *
 * Why v1.2 still failed on a real phone (fixed here): the bundled page
 * loads its app bundle as an ES module (<script type="module"
 * crossorigin ...>). Module scripts are fetched in CORS mode, and the
 * responses WebViewAssetLoader produces carry NO CORS headers, so the
 * WebView's CORS check rejects the script and it never executes — the
 * app never starts even though every file is present in the APK. (The
 * same bundle boots fine in a desktop browser/jsdom, which is why
 * earlier checks missed it.) Two independent fixes ship in v1.3:
 *
 *   1. Every asset-loader response gets an
 *      "Access-Control-Allow-Origin: *" header added here before it is
 *      handed to the WebView, so CORS-mode subresource requests
 *      (module scripts, styles) pass.
 *   2. The bundled index.html now has its JS and CSS inlined by
 *      android/sync-web.sh, so the app needs no external script or
 *      stylesheet request at all — there is nothing left for the
 *      WebView to block. The only remaining subresource is an <img>,
 *      which never needed CORS.
 *
 * This class also uses the plain android.webkit.WebViewClient instead
 * of WebViewClientCompat: the onReceivedError override below is the
 * android.webkit.WebResourceError signature (valid since API 23;
 * minSdk is 24). The Compat client's callback uses a different error
 * type, and overriding it with the android.webkit type does not
 * compile — that exact mismatch failed two CI builds and forced a
 * hand edit in the repo that this source never got.
 *
 * Live data: the web layer detects this appassets origin and runs its
 * on-device engine (client/src/localEngine.ts), which fetches games,
 * scores, status, and lines directly from the live ESPN feed and keeps
 * points/bets on the phone in localStorage.
 *
 * Ads (v1.3): REAL AdMob ads, served by the Google Mobile Ads SDK in
 * this shell — not placeholders in the web layer. The web app talks to
 * the SDK through the GoldLineAds JavascriptInterface bridge:
 *   - Banner: a native AdView under the WebView, shown/hidden by the
 *     page (Home/Games/My Bets only, hidden for Ad-Free users).
 *   - Interstitial: preloaded, shown by the page at its existing
 *     moments (every 3rd settled bet, after Pass claims).
 *   - Rewarded: preloaded; the page is told the result through
 *     window.__goldlineRewardedResult(earned) and grants points ONLY
 *     when a real ad played to completion and earned the reward.
 * Unit IDs: DEBUG builds use Google's official test units so the
 * wiring can be verified on any device right now; RELEASE builds use
 * GoldLine's real units (same IDs as client/src/admob.ts). The owner's
 * AdMob account was approved on 2026-12-04, so release builds serve
 * real ads with the IDs already in them.
 */
public class MainActivity extends AppCompatActivity {

    private static final String TAG = "GoldLine";
    private static final String APP_URL =
            "https://appassets.androidplatform.net/assets/public/index.html";
    private static final int BG_COLOR = Color.parseColor("#04161d");

    // Google's official test ad units (debug builds only — these always
    // fill, so ad wiring can be verified before AdMob account approval).
    private static final String TEST_BANNER = "ca-app-pub-3940256099942544/6300978111";
    private static final String TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712";
    private static final String TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917";
    // GoldLine's real ad units (release builds) — keep in sync with
    // ADMOB_UNITS in client/src/admob.ts.
    private static final String REAL_BANNER = "ca-app-pub-9091488349828964/6423601133";
    private static final String REAL_INTERSTITIAL = "ca-app-pub-9091488349828964/5345101992";
    private static final String REAL_REWARDED = "ca-app-pub-9091488349828964/3797437790";

    private String bannerUnit() { return BuildConfig.DEBUG ? TEST_BANNER : REAL_BANNER; }
    private String interstitialUnit() { return BuildConfig.DEBUG ? TEST_INTERSTITIAL : REAL_INTERSTITIAL; }
    private String rewardedUnit() { return BuildConfig.DEBUG ? TEST_REWARDED : REAL_REWARDED; }

    private WebView webView;
    private FrameLayout bannerSlot;
    private AdView bannerAd;
    private InterstitialAd interstitialAd;
    private RewardedAd rewardedAd;
    private boolean rewardedEarned = false;
    // Stripe payment-success URL waiting to be handed to the page
    // (see the v1.4 note in the class docs). Empty when none pending.
    private String pendingPaymentUrl = "";

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // AdMob SDK init — App ID comes from the manifest meta-data.
        MobileAds.initialize(this, initializationStatus -> {
            // Preload the full-screen formats once the SDK is ready.
            runOnUiThread(() -> { loadInterstitial(); loadRewarded(); });
        });

        webView = new WebView(this);
        // Match the app background so any pre-load moment reads as the
        // app's dark teal, not a black or white flash.
        webView.setBackgroundColor(BG_COLOR);

        // Layout: WebView fills the screen; the native banner slot sits
        // below it and only takes space while a banner is visible, so
        // the app's own bottom navigation is never covered by an ad.
        LinearLayout rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackgroundColor(BG_COLOR);
        rootLayout.addView(webView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        bannerSlot = new FrameLayout(this);
        bannerSlot.setVisibility(View.GONE);
        bannerSlot.setBackgroundColor(BG_COLOR);
        rootLayout.addView(bannerSlot, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(rootLayout);

        // The bridge the web layer uses for real ads (see class docs).
        webView.addJavascriptInterface(new AdsBridge(), "GoldLineAds");
        // The bridge the web layer uses to claim Stripe checkout
        // returns (see the v1.4 note in the class docs).
        webView.addJavascriptInterface(new PayBridge(), "GoldLinePay");

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        // The app is served from the appassets https origin, so the
        // WebView never needs file-URL access — keep it off.
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);

        final WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        // Surface the page's console messages in logcat so a failed
        // boot is diagnosable from a connected device instead of silent.
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage message) {
                Log.d(TAG, "web: " + message.message() + " @ " + message.sourceId()
                        + ":" + message.lineNumber());
                return true;
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                WebResourceResponse response = assetLoader.shouldInterceptRequest(request.getUrl());
                if (response != null) {
                    // THE v1.3 FIX: WebViewAssetLoader responses carry no
                    // CORS headers, and ES-module scripts are fetched in
                    // CORS mode — without an allow-origin header the
                    // WebView refuses to run the app bundle. Add it to
                    // every bundled-asset response.
                    Map<String, String> headers = new HashMap<>();
                    Map<String, String> existing = response.getResponseHeaders();
                    if (existing != null) {
                        headers.putAll(existing);
                    }
                    headers.put("Access-Control-Allow-Origin", "*");
                    headers.put("Access-Control-Allow-Methods", "GET, HEAD, OPTIONS");
                    response.setResponseHeaders(headers);
                    return response;
                }
                // Anything the asset loader doesn't own (the live ESPN
                // feed, ad requests) goes to the network as-is.
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                String host = url.getHost();
                if (host != null && host.equals("appassets.androidplatform.net")) {
                    String path = url.getPath();
                    if (path != null && path.startsWith("/payment-success")) {
                        // Stripe checkout finished and redirected
                        // back. This URL is not a page — never load it
                        // (it would 404 to a blank screen). Stash it,
                        // reload the app, and hand it to the page,
                        // which credits the purchase once per session.
                        pendingPaymentUrl = url.toString();
                        Log.d(TAG, "stripe payment return intercepted");
                        view.loadUrl(APP_URL);
                        return true;
                    }
                    // Keep in-app navigation on the appassets origin
                    // inside the WebView.
                    return false;
                }
                // Everything else (buy.stripe.com checkout included)
                // loads inside this WebView by default.
                return super.shouldOverrideUrlLoading(view, request);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                // Second handoff path for a pending Stripe return: drop
                // it where the page looks on startup. The page clears
                // it when claimed, and the claim itself is once-only
                // per session, so a duplicate drop is harmless.
                if (!pendingPaymentUrl.isEmpty() && url != null && url.startsWith(APP_URL)) {
                    String jsUrl = pendingPaymentUrl.replace("\\", "\\\\").replace("'", "\\'");
                    view.evaluateJavascript(
                            "try{sessionStorage.setItem('goldline.pendingPayment','" + jsUrl + "');"
                                    + "if(window.__goldlinePaymentReturn)window.__goldlinePaymentReturn('" + jsUrl + "');}catch(e){}",
                            null);
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
                // Only the main frame matters: if the app page itself
                // cannot load, show a branded message instead of the
                // WebView's blank/error page.
                if (request.isForMainFrame()) {
                    Log.e(TAG, "main frame load error: " + error.getDescription());
                    showLoadError();
                }
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse errorResponse) {
                super.onReceivedHttpError(view, request, errorResponse);
                if (request.isForMainFrame() && errorResponse.getStatusCode() >= 400) {
                    Log.e(TAG, "main frame HTTP " + errorResponse.getStatusCode());
                    showLoadError();
                }
            }
        });

        webView.loadUrl(APP_URL);
    }

    // ---------- Stripe: checkout return handoff ----------

    /** The web layer's way to claim a Stripe payment return. Reading
     *  clears the stored URL, so the return is handed over once; the
     *  page's claim is additionally once-only per checkout session. */
    public class PayBridge {
        @JavascriptInterface
        public String getPendingPayment() {
            String url = pendingPaymentUrl;
            pendingPaymentUrl = "";
            return url;
        }
    }

    // ---------- AdMob: banner / interstitial / rewarded ----------

    /** The web layer's window into the real AdMob SDK. All methods are
     *  called from the page's JS; ad work itself runs on the UI thread. */
    public class AdsBridge {
        @JavascriptInterface
        public void setBannerVisible(boolean visible) {
            runOnUiThread(() -> {
                if (visible) { ensureBanner(); bannerSlot.setVisibility(View.VISIBLE); }
                else { bannerSlot.setVisibility(View.GONE); }
            });
        }

        @JavascriptInterface
        public void showInterstitial() {
            runOnUiThread(() -> {
                if (interstitialAd != null) {
                    interstitialAd.setFullScreenContentCallback(new FullScreenContentCallback() {
                        @Override public void onAdDismissedFullScreenContent() { interstitialAd = null; loadInterstitial(); }
                        @Override public void onAdFailedToShowFullScreenContent(@NonNull AdError error) { interstitialAd = null; loadInterstitial(); }
                    });
                    interstitialAd.show(MainActivity.this);
                } else {
                    loadInterstitial();
                }
            });
        }

        @JavascriptInterface
        public void showRewarded() {
            runOnUiThread(() -> {
                if (rewardedAd == null) {
                    // Nothing loaded (still loading, or no fill).
                    // Tell the page honestly: no reward without an ad.
                    sendRewardResult(false);
                    loadRewarded();
                    return;
                }
                rewardedEarned = false;
                rewardedAd.setFullScreenContentCallback(new FullScreenContentCallback() {
                    @Override public void onAdDismissedFullScreenContent() {
                        if (!rewardedEarned) sendRewardResult(false);
                        rewardedAd = null; loadRewarded();
                    }
                    @Override public void onAdFailedToShowFullScreenContent(@NonNull AdError error) {
                        if (!rewardedEarned) sendRewardResult(false);
                        rewardedAd = null; loadRewarded();
                    }
                });
                rewardedAd.show(MainActivity.this, rewardItem -> {
                    rewardedEarned = true;
                    sendRewardResult(true);
                });
            });
        }
    }

    private void sendRewardResult(boolean earned) {
        if (webView != null) {
            webView.evaluateJavascript(
                    "window.__goldlineRewardedResult&&window.__goldlineRewardedResult(" + earned + ")", null);
        }
    }

    private void ensureBanner() {
        if (bannerAd != null) return;
        bannerAd = new AdView(this);
        bannerAd.setAdUnitId(bannerUnit());
        bannerAd.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this, AdSize.FULL_WIDTH));
        bannerAd.setAdListener(new AdListener() {
            @Override public void onAdFailedToLoad(@NonNull LoadAdError error) {
                // No fill: collapse the slot instead of leaving an
                // empty box on screen.
                Log.d(TAG, "banner failed to load: " + error.getMessage());
                bannerSlot.setVisibility(View.GONE);
            }
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        bannerSlot.addView(bannerAd, lp);
        bannerAd.loadAd(new AdRequest.Builder().build());
    }

    private void loadInterstitial() {
        InterstitialAd.load(this, interstitialUnit(), new AdRequest.Builder().build(),
                new InterstitialAdLoadCallback() {
                    @Override public void onAdLoaded(@NonNull InterstitialAd ad) { interstitialAd = ad; }
                    @Override public void onAdFailedToLoad(@NonNull LoadAdError error) {
                        Log.d(TAG, "interstitial failed to load: " + error.getMessage());
                        interstitialAd = null;
                    }
                });
    }

    private void loadRewarded() {
        RewardedAd.load(this, rewardedUnit(), new AdRequest.Builder().build(),
                new RewardedAdLoadCallback() {
                    @Override public void onAdLoaded(@NonNull RewardedAd ad) { rewardedAd = ad; }
                    @Override public void onAdFailedToLoad(@NonNull LoadAdError error) {
                        Log.d(TAG, "rewarded failed to load: " + error.getMessage());
                        rewardedAd = null;
                    }
                });
    }

    @Override
    protected void onDestroy() {
        if (bannerAd != null) bannerAd.destroy();
        super.onDestroy();
    }

    private void showLoadError() {
        String html = "<!doctype html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width, initial-scale=1'>"
                + "<style>html,body{background:#04161d;margin:0}"
                + "body{color:#e9f5f1;font-family:sans-serif;display:grid;place-items:center;min-height:100vh}"
                + ".box{text-align:center;padding:24px;max-width:340px}"
                + ".mark{width:72px;height:72px;margin:0 auto;border-radius:999px;border:2px solid #f2b33d;"
                + "background:radial-gradient(circle at 35% 30%,#ffe9a8,#f2b33d 55%,#b97e14);"
                + "display:grid;place-items:center;font-size:34px}"
                + "h1{font-size:20px;margin:16px 0 8px}p{font-size:13px;line-height:1.5;color:#8fb3ab}"
                + "a{display:inline-block;margin-top:16px;background:#f2b33d;color:#2a1a02;font-weight:700;"
                + "border-radius:999px;padding:10px 22px;text-decoration:none}</style></head>"
                + "<body><div class='box'><div class='mark'>&#9889;</div>"
                + "<h1>GoldLine couldn't start</h1>"
                + "<p>The app couldn't load. Check your connection, then try again. "
                + "If it keeps happening, close GoldLine fully and open it again.</p>"
                + "<a href='" + APP_URL + "'>Retry</a></div></body></html>";
        webView.loadDataWithBaseURL(APP_URL, html, "text/html", "UTF-8", null);
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
