package com.herbeck.goldline;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.ads.MobileAds;

/**
 * GoldLine native shell.
 *
 * Loads the bundled GoldLine web app from assets/public/index.html (copied
 * from the web build by android/sync-web.sh) in a full-screen WebView, and
 * initializes the Google Mobile Ads SDK with the AdMob App ID declared in
 * AndroidManifest.xml. The web layer reads its ad unit IDs from its central
 * config (client/src/admob.ts in the source project).
 */
public class MainActivity extends AppCompatActivity {

    private WebView webView;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // AdMob SDK init — App ID comes from the manifest meta-data.
        MobileAds.initialize(this, initializationStatus -> { });

        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        webView.setWebViewClient(new WebViewClient());

        webView.loadUrl("file:///android_asset/public/index.html");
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
