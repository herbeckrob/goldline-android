package com.herbeck.goldline;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import androidx.webkit.WebResourceErrorCompat;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewClientCompat;

import com.google.android.gms.ads.MobileAds;

/**
 * GoldLine native shell.
 *
 * Loads the bundled GoldLine web app from assets/public/ through
 * WebViewAssetLoader, which serves it from the secure https origin
 * https://appassets.androidplatform.net/assets/public/index.html.
 *
 * Why not file:///android_asset/... (the old shell)? A file:// page has
 * an opaque origin, and Android WebView blocks its ES-module script
 * (the app bundle is loaded with <script type="module">) on CORS
 * grounds — the script never runs, the root element stays empty, and
 * the user sees only the window background: a black screen. Serving
 * the same files over the appassets https origin gives the page a real
 * origin, so module scripts, styles, and images load normally.
 *
 * The web layer reads its ad unit IDs from its central config
 * (client/src/admob.ts in the source project); the AdMob SDK is
 * initialized here with the App ID declared in AndroidManifest.xml.
 *
 * Live data: since v1.2 the web layer detects this appassets origin
 * and runs its on-device engine (client/src/localEngine.ts), which
 * fetches games, scores, status, and lines directly from the live ESPN
 * feed — ESPN's API sends Access-Control-Allow-Origin: *, so the
 * WebView may call it — and keeps points/bets on the phone in
 * localStorage, settling them from real finals. The installed app
 * therefore shows the same real live slate as the web version with no
 * GoldLine server involved.
 */
public class MainActivity extends AppCompatActivity {

    private static final String APP_URL =
            "https://appassets.androidplatform.net/assets/public/index.html";
    private static final int BG_COLOR = Color.parseColor("#04161d");

    private WebView webView;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // AdMob SDK init — App ID comes from the manifest meta-data.
        MobileAds.initialize(this, initializationStatus -> { });

        webView = new WebView(this);
        // Match the app background so any pre-load moment reads as the
        // app's dark teal, not a black or white flash.
        webView.setBackgroundColor(BG_COLOR);
        setContentView(webView);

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

        webView.setWebViewClient(new WebViewClientCompat() {
            @Nullable
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                WebResourceResponse response = assetLoader.shouldInterceptRequest(request.getUrl());
                if (response != null) {
                    return response;
                }
                // Anything the asset loader doesn't own (backend calls,
                // ad requests, the live feed) goes to the network as-is.
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                String host = url.getHost();
                // Keep in-app navigation on the appassets origin inside
                // the WebView; everything else follows the default.
                if (host != null && host.equals("appassets.androidplatform.net")) {
                    return false;
                }
                return super.shouldOverrideUrlLoading(view, request);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceErrorCompat error) {
                super.onReceivedError(view, request, error);
                // Only the main frame matters: if the app page itself
                // cannot load, show a branded message instead of the
                // WebView's blank/error page.
                if (request.isForMainFrame()) {
                    showLoadError();
                }
            }
        });

        webView.loadUrl(APP_URL);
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
                + "<p>The app files on this device couldn't be loaded. Reinstall GoldLine "
                + "with the latest APK build, then open it again.</p>"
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
