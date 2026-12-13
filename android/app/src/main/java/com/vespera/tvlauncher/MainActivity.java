package com.vespera.tvlauncher;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.LruCache;
import android.view.KeyEvent;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Full-screen hardware-accelerated Android TV Launcher host for the Vespa TV UI.
 */
public class MainActivity extends Activity {

    static volatile boolean inFront;

    private static final String HOST = "vespera.local";
    private WebView webView;
    private final LruCache<String, byte[]> iconCache = new LruCache<>(64);
    private BroadcastReceiver pkgReceiver;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#0a1020"));
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setFocusable(true);
        webView.setFocusableInTouchMode(true);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        webView.addJavascriptInterface(new TvBridge(this), "VesperaNative");
        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new LocalAssetClient());

        setContentView(webView);
        hideSystemUi();

        webView.loadUrl("https://" + HOST + "/www/index.html");
        webView.requestFocus();

        registerPackageWatcher();
    }

    private void registerPackageWatcher() {
        pkgReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                iconCache.evictAll();
                if (webView != null) {
                    webView.post(() -> webView.evaluateJavascript(
                            "window.vesperaRefreshApps && window.vesperaRefreshApps()", null));
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addDataScheme("package");
        registerReceiver(pkgReceiver, filter);
    }

    void evalJs(String js) {
        runOnUiThread(() -> {
            if (webView != null) {
                webView.evaluateJavascript(js, null);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        inFront = true;
        VesperaHomeService.resumeRedirect();
        hideSystemUi();
        if (webView != null) {
            webView.onResume();
            webView.requestFocus();
            webView.evaluateJavascript("window.vesperaOnResume && window.vesperaOnResume()", null);
        }
    }

    @Override
    protected void onPause() {
        inFront = false;
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (pkgReceiver != null) {
            try {
                unregisterReceiver(pkgReceiver);
            } catch (RuntimeException ignored) {
            }
            pkgReceiver = null;
        }
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemUi();
            if (webView != null) webView.requestFocus();
        }
    }

    @SuppressWarnings("deprecation")
    private void hideSystemUi() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        );
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();

        // Back button closes dialogs / All Apps library inside the UI rather than exiting Home
        if (code == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP && webView != null) {
                webView.evaluateJavascript(
                        "document.dispatchEvent(new KeyboardEvent('keydown',{key:'GoBack',bubbles:true}))",
                        null);
            }
            return true;
        }

        // Remote Input / Source button opens Vespera's Inputs dialog
        if (code == KeyEvent.KEYCODE_TV_INPUT) {
            if (event.getAction() == KeyEvent.ACTION_UP && webView != null) {
                webView.evaluateJavascript("window.vesperaOpenInputs && window.vesperaOpenInputs()", null);
            }
            return true;
        }

        // Map DPAD_CENTER to ENTER so WebView's keyboard handlers treat OK identically to Enter
        if (code == KeyEvent.KEYCODE_DPAD_CENTER) {
            KeyEvent mapped = new KeyEvent(
                    event.getDownTime(), event.getEventTime(), event.getAction(),
                    KeyEvent.KEYCODE_ENTER, event.getRepeatCount(), event.getMetaState(),
                    event.getDeviceId(), event.getScanCode(), event.getFlags(), event.getSource());
            return super.dispatchKeyEvent(mapped);
        }

        return super.dispatchKeyEvent(event);
    }

    private final class LocalAssetClient extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            if (uri == null || !HOST.equals(uri.getHost())) {
                return super.shouldInterceptRequest(view, request);
            }

            String path = uri.getPath();
            if (path == null) return null;

            if (path.startsWith("/www/")) {
                String assetPath = path.substring(1); // "www/..."
                try {
                    InputStream is = getAssets().open(assetPath);
                    return corsResponse(mimeType(assetPath), is);
                } catch (IOException e) {
                    return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", null,
                            new ByteArrayInputStream(new byte[0]));
                }
            }

            if (path.startsWith("/icon/")) {
                String pkg = path.substring("/icon/".length());
                byte[] png = loadAppIconPng(pkg);
                if (png != null) {
                    return corsResponse("image/png", new ByteArrayInputStream(png));
                }
                return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", null,
                        new ByteArrayInputStream(new byte[0]));
            }

            if (path.startsWith("/wallpaper/")) {
                String name = Uri.decode(path.substring("/wallpaper/".length()));
                if (!name.isEmpty() && !name.contains("/") && !name.contains("..")) {
                    File f = new File(new File(getFilesDir(), "wallpapers"), name);
                    if (f.isFile()) {
                        try {
                            return corsResponse(mimeType(name), new FileInputStream(f));
                        } catch (IOException ignored) {
                        }
                    }
                }
                return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", null,
                        new ByteArrayInputStream(new byte[0]));
            }

            return super.shouldInterceptRequest(view, request);
        }
    }

    private WebResourceResponse corsResponse(String mime, InputStream stream) {
        Map<String, String> headers = new HashMap<>();
        headers.put("Access-Control-Allow-Origin", "*");
        headers.put("Cache-Control", "max-age=3600");
        return new WebResourceResponse(mime, "UTF-8", 200, "OK", headers, stream);
    }

    private byte[] loadAppIconPng(String pkg) {
        byte[] cached = iconCache.get(pkg);
        if (cached != null) return cached;

        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            Drawable drawable = null;
            boolean isBanner = false;

            if (ai.banner != 0) {
                drawable = pm.getApplicationBanner(ai);
                isBanner = drawable != null;
            }
            if (drawable == null) {
                drawable = pm.getApplicationIcon(ai);
            }
            if (drawable == null) return null;

            int width = isBanner ? 320 : 128;
            int height = isBanner ? 180 : 128;
            Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            drawable.setBounds(0, 0, width, height);
            drawable.draw(canvas);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            bmp.compress(Bitmap.CompressFormat.PNG, 92, out);
            bmp.recycle();

            byte[] bytes = out.toByteArray();
            iconCache.put(pkg, bytes);
            return bytes;
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return null;
        }
    }

    private static String mimeType(String path) {
        if (path.endsWith(".html")) return "text/html";
        if (path.endsWith(".css")) return "text/css";
        if (path.endsWith(".js")) return "application/javascript";
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".jpg") || path.endsWith(".jpeg")) return "image/jpeg";
        if (path.endsWith(".webp")) return "image/webp";
        if (path.endsWith(".svg")) return "image/svg+xml";
        if (path.endsWith(".otf")) return "font/otf";
        if (path.endsWith(".ttf")) return "font/ttf";
        if (path.endsWith(".woff2")) return "font/woff2";
        return "application/octet-stream";
    }
}
