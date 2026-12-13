package com.vespera.tvlauncher;

import android.app.ActivityManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.webkit.JavascriptInterface;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * JavaScript bridge exposed to the Vespa TV WebView as window.VesperaNative.
 * Handles real Android TV app discovery, launching, HDMI/Live TV inputs,
 * system settings, and Accessibility Home-redirect status.
 */
public class TvBridge {

    private final MainActivity activity;

    public TvBridge(MainActivity activity) {
        this.activity = activity;
    }

    @JavascriptInterface
    public String getAppsJson() {
        PackageManager pm = activity.getPackageManager();
        String ownPkg = activity.getPackageName();

        Map<String, AppEntry> found = new LinkedHashMap<>();

        // 1. Android TV Leanback apps first
        Intent leanbackIntent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(leanbackIntent, 0)) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (ownPkg.equals(pkg) || found.containsKey(pkg)) continue;
            String label = String.valueOf(ri.loadLabel(pm)).trim();
            if (label.isEmpty()) label = pkg;
            boolean hasBanner = ri.activityInfo.banner != 0
                    || (ri.activityInfo.applicationInfo != null && ri.activityInfo.applicationInfo.banner != 0);
            found.put(pkg, new AppEntry(pkg, label, true, hasBanner));
        }

        // 2. Standard / sideloaded apps (CATEGORY_LAUNCHER)
        Intent launcherIntent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(launcherIntent, 0)) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (ownPkg.equals(pkg) || found.containsKey(pkg)) continue;
            String label = String.valueOf(ri.loadLabel(pm)).trim();
            if (label.isEmpty()) label = pkg;
            boolean hasBanner = ri.activityInfo.banner != 0
                    || (ri.activityInfo.applicationInfo != null && ri.activityInfo.applicationInfo.banner != 0);
            found.put(pkg, new AppEntry(pkg, label, false, hasBanner));
        }

        List<AppEntry> list = new ArrayList<>(found.values());
        Collections.sort(list, (a, b) -> {
            if (a.isTv != b.isTv) return a.isTv ? -1 : 1;
            return a.name.compareToIgnoreCase(b.name);
        });

        JSONArray arr = new JSONArray();
        for (AppEntry e : list) {
            try {
                JSONObject o = new JSONObject();
                o.put("pkg", e.pkg);
                o.put("name", e.name);
                o.put("isTv", e.isTv);
                o.put("hasBanner", e.hasBanner);
                arr.put(o);
            } catch (JSONException ignored) {
            }
        }
        return arr.toString();
    }

    @JavascriptInterface
    public boolean launchApp(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        PackageManager pm = activity.getPackageManager();
        Intent launch = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (launch == null) launch = pm.getLaunchIntentForPackage(pkg);
        if (launch == null) return false;
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            activity.startActivity(launch);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    @JavascriptInterface
    public boolean closeApp(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        try {
            ActivityManager am = (ActivityManager) activity.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                am.killBackgroundProcesses(pkg);
                return true;
            }
        } catch (SecurityException ignored) {
        }
        return false;
    }

    @JavascriptInterface
    public void openAppInfo(String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        safeStart(intent);
    }

    @JavascriptInterface
    public String getInputsJson() {
        JSONArray arr = new JSONArray();
        TvInputManager tim = (TvInputManager) activity.getSystemService(Context.TV_INPUT_SERVICE);
        if (tim != null) {
            try {
                List<TvInputInfo> inputs = new ArrayList<>(tim.getTvInputList());
                Collections.sort(inputs, (a, b) -> {
                    boolean ha = a.getType() == TvInputInfo.TYPE_HDMI;
                    boolean hb = b.getType() == TvInputInfo.TYPE_HDMI;
                    if (ha != hb) return ha ? -1 : 1;
                    return String.valueOf(a.loadLabel(activity))
                            .compareToIgnoreCase(String.valueOf(b.loadLabel(activity)));
                });

                Set<String> ids = new HashSet<>();
                for (TvInputInfo info : inputs) ids.add(info.getId());

                Map<String, List<TvInputInfo>> cecChildren = new HashMap<>();
                for (TvInputInfo info : inputs) {
                    String parent = info.getParentId();
                    if (parent == null || !ids.contains(parent)) continue;
                    if (!info.isPassthroughInput() || info.isHidden(activity)) continue;
                    cecChildren.computeIfAbsent(parent, k -> new ArrayList<>()).add(info);
                }

                boolean addedTuner = false;
                for (TvInputInfo info : inputs) {
                    if (info.isHidden(activity)) continue;
                    if (info.getParentId() != null && ids.contains(info.getParentId())) continue;

                    if (info.isPassthroughInput()) {
                        List<TvInputInfo> children = cecChildren.get(info.getId());
                        if (children != null && !children.isEmpty()) {
                            for (TvInputInfo child : children) {
                                addInputJson(arr, child.getId(), labelOf(child), "cec",
                                        tim.getInputState(child.getId()) == TvInputManager.INPUT_STATE_CONNECTED);
                            }
                        } else {
                            String type = info.getType() == TvInputInfo.TYPE_HDMI ? "hdmi" : "av";
                            addInputJson(arr, info.getId(), labelOf(info), type,
                                    tim.getInputState(info.getId()) == TvInputManager.INPUT_STATE_CONNECTED);
                        }
                    } else if (info.getType() == TvInputInfo.TYPE_TUNER && !addedTuner) {
                        addedTuner = true;
                        addInputJson(arr, "__livetv__", "Live TV", "tuner", true);
                    }
                }
            } catch (RuntimeException ignored) {
            }
        }

        // Always offer the TV's native input picker if available or if TvInputManager returned none
        Intent picker = new Intent("com.android.tv.action.VIEW_INPUTS");
        if (arr.length() == 0 || activity.getPackageManager().resolveActivity(picker, 0) != null) {
            addInputJson(arr, "__picker__", "System Input Switcher", "picker", false);
        }

        return arr.toString();
    }

    private String labelOf(TvInputInfo info) {
        CharSequence custom = info.loadCustomLabel(activity);
        if (custom != null && custom.length() > 0) return custom.toString();
        CharSequence label = info.loadLabel(activity);
        return (label != null && label.length() > 0) ? label.toString() : "Input";
    }

    private void addInputJson(JSONArray arr, String id, String name, String type, boolean connected) {
        try {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("name", name);
            o.put("type", type);
            o.put("connected", connected);
            arr.put(o);
        } catch (JSONException ignored) {
        }
    }

    @JavascriptInterface
    public boolean openInput(String inputId) {
        if (inputId == null || inputId.isEmpty()) return false;
        if ("__picker__".equals(inputId)) {
            return safeStart(new Intent("com.android.tv.action.VIEW_INPUTS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        if ("__livetv__".equals(inputId)) {
            Intent live = new Intent(Intent.ACTION_VIEW, TvContract.Channels.CONTENT_URI)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (safeStart(live)) return true;
            return safeStart(new Intent("com.android.tv.action.VIEW_INPUTS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }

        Uri uri = TvContract.buildChannelUriForPassthroughInput(inputId);
        Intent view = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "vnd.android.cursor.item/channel")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (safeStart(view)) return true;

        // Fallback to system input switcher
        return safeStart(new Intent("com.android.tv.action.VIEW_INPUTS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    @JavascriptInterface
    public void openSystemSettings() {
        safeStart(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    @JavascriptInterface
    public void openWifiSettings() {
        if (!safeStart(new Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))) {
            openSystemSettings();
        }
    }

    @JavascriptInterface
    public void openAccessibilitySettings() {
        if (!safeStart(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))) {
            openSystemSettings();
        }
    }

    @JavascriptInterface
    public boolean isHomeRedirectEnabled() {
        return VesperaHomeService.isRunning();
    }

    @JavascriptInterface
    public void exitToAndroidTv() {
        VesperaHomeService.pauseForStockExit();
        PackageManager pm = activity.getPackageManager();
        String ownPkg = activity.getPackageName();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        List<ResolveInfo> matches = pm.queryIntentActivities(query, PackageManager.MATCH_DEFAULT_ONLY);
        for (ResolveInfo ri : matches) {
            if (ri.activityInfo == null) continue;
            if (ownPkg.equals(ri.activityInfo.packageName)) continue;
            Intent stock = new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .setClassName(ri.activityInfo.packageName, ri.activityInfo.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (safeStart(stock)) return;
        }
        activity.runOnUiThread(() -> activity.moveTaskToBack(true));
    }

    private static final String VERSION_JSON_URL =
            "https://github.com/kushwahayashh/vespera/releases/latest/download/version.json";
    private static final String LATEST_APK_URL =
            "https://github.com/kushwahayashh/vespera/releases/latest/download/vespa-tv-latest.apk";
    private static final String WALLPAPERS_API_URL =
            "https://api.github.com/repos/kushwahayashh/vespera/contents/wallpapers";
    private static final long WALLPAPER_SYNC_INTERVAL_MS = 5 * 60 * 1000L;

    private volatile long lastWallpaperSyncMs = 0L;
    private volatile boolean syncingWallpapers = false;

    private File wallpaperDir() {
        File dir = new File(activity.getFilesDir(), "wallpapers");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    @JavascriptInterface
    public String getWallpapersJson() {
        JSONArray arr = new JSONArray();
        File[] files = wallpaperDir().listFiles();
        if (files != null) {
            List<File> list = new ArrayList<>();
            for (File f : files) {
                if (f.isFile() && isImageFile(f.getName())) list.add(f);
            }
            Collections.sort(list, Comparator.comparing(File::getName));
            for (File f : list) {
                arr.put("https://vespera.local/wallpaper/" + Uri.encode(f.getName()));
            }
        }
        return arr.toString();
    }

    @JavascriptInterface
    public void syncWallpapers(boolean force) {
        long now = System.currentTimeMillis();
        if (syncingWallpapers) return;
        if (!force && now - lastWallpaperSyncMs < WALLPAPER_SYNC_INTERVAL_MS) return;
        syncingWallpapers = true;
        new Thread(() -> {
            boolean changed = false;
            try {
                HttpURLConnection conn = openWithRedirects(WALLPAPERS_API_URL, 12000);
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                int code = conn.getResponseCode();
                if (code != 200) throw new RuntimeException("HTTP " + code);
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                try (InputStream in = new BufferedInputStream(conn.getInputStream())) {
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) > 0) baos.write(buf, 0, n);
                }
                conn.disconnect();

                JSONArray items = new JSONArray(new String(baos.toByteArray(), StandardCharsets.UTF_8));
                File dir = wallpaperDir();
                Set<String> expectedNames = new HashSet<>();

                for (int i = 0; i < items.length(); i++) {
                    JSONObject item = items.optJSONObject(i);
                    if (item == null || !"file".equals(item.optString("type"))) continue;
                    String name = item.optString("name", "");
                    String sha = item.optString("sha", "");
                    String dlUrl = item.optString("download_url", "");
                    if (!isImageFile(name) || dlUrl.isEmpty()) continue;

                    String safeName = name.replaceAll("[^a-zA-Z0-9._-]", "_");
                    String shortSha = sha.length() >= 8 ? sha.substring(0, 8) : sha;
                    String cachedName = shortSha + "_" + safeName;
                    expectedNames.add(cachedName);

                    File target = new File(dir, cachedName);
                    if (!target.exists() || target.length() == 0) {
                        downloadFile(dlUrl, target);
                        changed = true;
                    }
                }

                // Remove wallpapers that were deleted or replaced in the GitHub repo
                File[] existing = dir.listFiles();
                if (existing != null && !expectedNames.isEmpty()) {
                    for (File f : existing) {
                        if (!expectedNames.contains(f.getName())) {
                            if (f.delete()) changed = true;
                        }
                    }
                }
                lastWallpaperSyncMs = System.currentTimeMillis();
            } catch (Exception ignored) {
            } finally {
                syncingWallpapers = false;
                String json = JSONObject.quote(getWallpapersJson());
                activity.evalJs("window.vesperaWallpapersUpdated && window.vesperaWallpapersUpdated(" + json + "," + changed + "," + force + ")");
            }
        }).start();
    }

    private void downloadFile(String urlStr, File dest) throws Exception {
        File tmp = new File(dest.getParentFile(), dest.getName() + ".tmp");
        HttpURLConnection conn = openWithRedirects(urlStr, 20000);
        int code = conn.getResponseCode();
        if (code != 200) {
            conn.disconnect();
            throw new RuntimeException("HTTP " + code);
        }
        try (InputStream in = new BufferedInputStream(conn.getInputStream());
             FileOutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
        conn.disconnect();
        if (dest.exists()) dest.delete();
        tmp.renameTo(dest);
    }

    private static boolean isImageFile(String name) {
        String lower = name.toLowerCase();
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                || lower.endsWith(".png") || lower.endsWith(".webp");
    }

    @JavascriptInterface
    public String getVersion() {
        try {
            PackageInfo pi = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "1.0";
        } catch (PackageManager.NameNotFoundException e) {
            return "1.0";
        }
    }

    @JavascriptInterface
    public long getVersionCode() {
        try {
            PackageInfo pi = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            return 1L;
        }
    }

    @JavascriptInterface
    public void checkForUpdate() {
        new Thread(() -> {
            JSONObject res = new JSONObject();
            try {
                HttpURLConnection conn = openWithRedirects(VERSION_JSON_URL, 10000);
                int code = conn.getResponseCode();
                if (code != 200) throw new RuntimeException("HTTP " + code);
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                try (InputStream in = new BufferedInputStream(conn.getInputStream())) {
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) > 0) baos.write(buf, 0, n);
                }
                conn.disconnect();
                JSONObject remote = new JSONObject(new String(baos.toByteArray(), StandardCharsets.UTF_8));
                long remoteCode = remote.optLong("versionCode", 0);
                String remoteName = remote.optString("versionName", "latest");
                String apkUrl = remote.optString("apkUrl", LATEST_APK_URL);
                long currentCode = getVersionCode();
                res.put("ok", true);
                res.put("available", remoteCode > currentCode);
                res.put("versionCode", remoteCode);
                res.put("versionName", remoteName);
                res.put("apkUrl", apkUrl);
            } catch (Exception e) {
                try {
                    res.put("ok", false);
                    res.put("error", e.getMessage() != null ? e.getMessage() : "Network error");
                } catch (JSONException ignored) {
                }
            }
            String payload = JSONObject.quote(res.toString());
            activity.evalJs("window.vesperaUpdateCheckResult && window.vesperaUpdateCheckResult(" + payload + ")");
        }).start();
    }

    @JavascriptInterface
    public void downloadAndInstallUpdate(String apkUrl) {
        final String targetUrl = (apkUrl != null && !apkUrl.isEmpty()) ? apkUrl : LATEST_APK_URL;
        new Thread(() -> {
            try {
                HttpURLConnection conn = openWithRedirects(targetUrl, 20000);
                int code = conn.getResponseCode();
                if (code != 200) throw new RuntimeException("HTTP " + code);
                long total = conn.getContentLengthLong();
                File outFile = new File(activity.getCacheDir(), ApkUpdateProvider.APK_FILENAME);
                long downloaded = 0;
                int lastPct = -1;
                try (InputStream in = new BufferedInputStream(conn.getInputStream());
                     FileOutputStream out = new FileOutputStream(outFile)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        downloaded += n;
                        if (total > 0) {
                            int pct = (int) ((downloaded * 100L) / total);
                            if (pct != lastPct && (pct == 100 || pct - lastPct >= 5)) {
                                lastPct = pct;
                                activity.evalJs("window.vesperaUpdateProgress && window.vesperaUpdateProgress(" + pct + ")");
                            }
                        }
                    }
                }
                conn.disconnect();
                activity.evalJs("window.vesperaUpdateReady && window.vesperaUpdateReady()");

                Intent install = new Intent(Intent.ACTION_VIEW)
                        .setDataAndType(ApkUpdateProvider.APK_URI, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                if (!safeStart(install)) {
                    activity.evalJs("window.vesperaUpdateError && window.vesperaUpdateError('Installer unavailable')");
                }
            } catch (Exception e) {
                String msg = JSONObject.quote(e.getMessage() != null ? e.getMessage() : "Download failed");
                activity.evalJs("window.vesperaUpdateError && window.vesperaUpdateError(" + msg + ")");
            }
        }).start();
    }

    private HttpURLConnection openWithRedirects(String urlStr, int timeoutMs) throws Exception {
        String current = urlStr;
        for (int hops = 0; hops < 6; hops++) {
            HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setRequestProperty("User-Agent", "VespaTV/" + getVersion());
            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty()) throw new RuntimeException("Bad redirect");
                current = new URL(new URL(current), loc).toString();
                continue;
            }
            return conn;
        }
        throw new RuntimeException("Too many redirects");
    }

    private boolean safeStart(Intent intent) {
        try {
            activity.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    private static final class AppEntry {
        final String pkg;
        final String name;
        final boolean isTv;
        final boolean hasBanner;

        AppEntry(String pkg, String name, boolean isTv, boolean hasBanner) {
            this.pkg = pkg;
            this.name = name;
            this.isTv = isTv;
            this.hasBanner = hasBanner;
        }
    }
}
