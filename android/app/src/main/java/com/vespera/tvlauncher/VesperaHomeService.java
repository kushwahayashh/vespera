package com.vespera.tvlauncher;

import android.accessibilityservice.AccessibilityService;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Redirects the remote's Home button and stock launcher home screen to Vespa TV
 * without needing ADB or Developer options. Modeled on CleanYourTV's HomeKeyService.
 */
public class VesperaHomeService extends AccessibilityService {

    private static final String[] HOME_CATEGORIES = {
            Intent.CATEGORY_HOME,
            "android.intent.category.HOME.CC",
            "android.intent.category.HOME.CC_MAIN",
    };

    private static final String ASSISTANT_PACKAGE = "com.google.android.katniss";
    private static final long STOCK_HOME_DELAY_MS = 150L;
    private static final long DEEP_LINK_WINDOW_MS = 5_000L;
    private static final long DEEP_LINK_BURST_MS = 1_500L;
    private static final long REDIRECT_RECHECK_MS = 1_200L;
    private static final int REDIRECT_RECHECKS = 2;

    private static volatile VesperaHomeService running;
    private static volatile boolean pausedForStockExit;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Set<String> stockHomeActivities = new HashSet<>();
    private final Set<String> stockHomePackages = new HashSet<>();

    private long stockDeepLinkUntil;
    private boolean otherWindowSinceRedirect;
    private int rechecksLeft;

    private final Runnable stockHomeBack = this::redirectFromStockHome;
    private final Runnable recheckRedirect = this::recheckRedirectNow;

    public static boolean isRunning() {
        return running != null;
    }

    /** Temporarily pause redirect so the user can intentionally visit stock Android TV. */
    public static void pauseForStockExit() {
        pausedForStockExit = true;
        VesperaHomeService s = running;
        if (s != null) {
            s.handler.removeCallbacks(s.stockHomeBack);
            s.handler.removeCallbacks(s.recheckRedirect);
        }
    }

    /** Resume redirect once the user returns to Vespa TV. */
    public static void resumeRedirect() {
        pausedForStockExit = false;
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        running = this;
        discoverStockHome();
        probeAtBoot();
    }

    @Override
    public void onDestroy() {
        if (running == this) running = null;
        handler.removeCallbacks(stockHomeBack);
        handler.removeCallbacks(recheckRedirect);
        super.onDestroy();
    }

    private void discoverStockHome() {
        stockHomeActivities.clear();
        stockHomePackages.clear();
        PackageManager pm = getPackageManager();
        String ownPkg = getPackageName();
        for (String cat : HOME_CATEGORIES) {
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(cat);
            List<ResolveInfo> matches = pm.queryIntentActivities(query, PackageManager.MATCH_DEFAULT_ONLY);
            for (ResolveInfo ri : matches) {
                if (ri.activityInfo == null) continue;
                String pkg = ri.activityInfo.packageName;
                if (ownPkg.equals(pkg)) continue;
                stockHomePackages.add(pkg);
                stockHomeActivities.add(ri.activityInfo.name);
            }
        }
    }

    private void probeAtBoot() {
        if (MainActivity.inFront || pausedForStockExit) return;
        try {
            Intent probe = new Intent(this, ProbeActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            startActivity(probe);
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        if (code == KeyEvent.KEYCODE_HOME || code == KeyEvent.KEYCODE_ALL_APPS) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                pausedForStockExit = false;
                openHome();
            }
            return true;
        }
        return false;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        if (pausedForStockExit) return;

        CharSequence pkgSeq = event.getPackageName();
        CharSequence clsSeq = event.getClassName();
        if (pkgSeq == null || clsSeq == null) return;

        String pkg = pkgSeq.toString();
        String cls = clsSeq.toString();

        if (stockHomeActivities.isEmpty()) discoverStockHome();
        if (stockHomeActivities.isEmpty()) return;

        long now = SystemClock.elapsedRealtime();

        if (stockHomeActivities.contains(cls) && stockHomePackages.contains(pkg)) {
            boolean onPurpose = now < stockDeepLinkUntil;
            if (onPurpose) {
                stockDeepLinkUntil = Math.min(stockDeepLinkUntil, now + DEEP_LINK_BURST_MS);
            }
            handler.removeCallbacks(stockHomeBack);
            if (onPurpose) {
                otherWindowSinceRedirect = true;
            } else {
                handler.postDelayed(stockHomeBack, STOCK_HOME_DELAY_MS);
            }
        } else if (ASSISTANT_PACKAGE.equals(pkg) || (stockHomePackages.contains(pkg) && isActivity(pkg, cls))) {
            stockDeepLinkUntil = now + DEEP_LINK_WINDOW_MS;
            handler.removeCallbacks(stockHomeBack);
            otherWindowSinceRedirect = true;
        } else if (!isOwnHome(pkg, cls) && !isStockPanel(pkg, cls)) {
            otherWindowSinceRedirect = true;
            if (!stockHomePackages.contains(pkg) && isActivity(pkg, cls)) {
                handler.removeCallbacks(stockHomeBack);
            }
        }
    }

    @Override
    public void onInterrupt() {
    }

    private boolean isActivity(String pkg, String cls) {
        try {
            getPackageManager().getActivityInfo(new ComponentName(pkg, cls), 0);
            return true;
        } catch (PackageManager.NameNotFoundException ignored) {
            return false;
        }
    }

    private boolean isStockPanel(String pkg, String cls) {
        return stockHomePackages.contains(pkg) && !isActivity(pkg, cls);
    }

    private boolean isOwnHome(String pkg, String cls) {
        return getPackageName().equals(pkg) && MainActivity.class.getName().equals(cls);
    }

    private void redirectFromStockHome() {
        if (running != this || pausedForStockExit) return;
        otherWindowSinceRedirect = false;
        rechecksLeft = REDIRECT_RECHECKS;
        openHome();
        handler.removeCallbacks(recheckRedirect);
        handler.postDelayed(recheckRedirect, REDIRECT_RECHECK_MS);
    }

    private void recheckRedirectNow() {
        if (pausedForStockExit || MainActivity.inFront || otherWindowSinceRedirect || rechecksLeft <= 0) {
            return;
        }
        rechecksLeft--;
        openHome();
        handler.postDelayed(recheckRedirect, REDIRECT_RECHECK_MS);
    }

    private void openHome() {
        Intent home = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        try {
            startActivity(home);
        } catch (ActivityNotFoundException | SecurityException ignored) {
        }
    }
}
