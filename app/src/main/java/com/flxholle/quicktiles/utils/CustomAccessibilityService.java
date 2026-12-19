package com.flxholle.quicktiles.utils;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.flxholle.quicktiles.R;

import java.lang.ref.WeakReference;

public class CustomAccessibilityService extends AccessibilityService {
    private static final String TAG = "CustomAccessibilitySvc";

    public static final String POWER_DIALOG = "power_dialog";
    public static final String LOCK_SCREEN = "lock_screen";
    public static final String TAKE_SCREENSHOT = "screenshot";
    public static final String TOGGLE_SPLIT_SCREEN = "toggle_split_screen";

    private static volatile WeakReference<CustomAccessibilityService> instanceRef = new WeakReference<>(null);

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingScreenshot = null;

    private final AppLanguageHelper.LocalizedResourcesCache localizedResourcesCache =
            new AppLanguageHelper.LocalizedResourcesCache();

    @Nullable
    public static CustomAccessibilityService getRunningInstance() {
        return instanceRef.get();
    }

    @Override
    public Resources getResources() {
        Resources baseResources = super.getResources();
        Context base = getBaseContext();
        if (base == null || baseResources == null) {
            return baseResources;
        }
        return localizedResourcesCache.get(base, baseResources);
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instanceRef = new WeakReference<>(this);
    }

    @Override
    public boolean onUnbind(Intent intent) {
        cancelPendingScreenshot();
        clearInstanceIfSelf();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        cancelPendingScreenshot();
        clearInstanceIfSelf();
        super.onDestroy();
    }

    private void cancelPendingScreenshot() {
        if (pendingScreenshot != null) {
            mainHandler.removeCallbacks(pendingScreenshot);
            pendingScreenshot = null;
        }
    }

    private void clearInstanceIfSelf() {
        if (instanceRef.get() == this) {
            instanceRef = new WeakReference<>(null);
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Intentionally unused; this service only triggers user-initiated global actions.
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.getAction() != null) {
            if (!performTileAction(intent.getAction())) {
                Toast.makeText(this, R.string.an_error_occurred, Toast.LENGTH_LONG).show();
            }
        }
        return super.onStartCommand(intent, flags, startId);
    }

    public boolean performTileAction(@NonNull String action) {
        try {
            if (POWER_DIALOG.equals(action)) {
                return showPowerDialog();
            } else if (LOCK_SCREEN.equals(action)) {
                return lockScreen();
            } else if (TAKE_SCREENSHOT.equals(action)) {
                return takeScreenshot();
            } else if (TOGGLE_SPLIT_SCREEN.equals(action)) {
                return toggleSplitScreen();
            }
            return false;
        } catch (Exception e) {
            Log.e(TAG, "Failed to perform global action: " + action, e);
            return false;
        }
    }

    // screenshot, API >= P (optionally collapses shade first and waits configured delay)
    private boolean takeScreenshot() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return false;
        }
        long delayMs = SharedPreferencesUtil.getScreenshotDelayMs(this);
        if (delayMs <= 0L) {
            return performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            performGlobalAction(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE);
        }
        cancelPendingScreenshot();
        pendingScreenshot = () -> {
            pendingScreenshot = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT);
                } catch (Exception e) {
                    Log.e(TAG, "Delayed screenshot failed", e);
                }
            }
        };
        mainHandler.postDelayed(pendingScreenshot, delayMs);
        return true;
    }

    // sleep, API >= P
    private boolean lockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN);
        }
        return false;
    }

    // system power dialog
    private boolean showPowerDialog() {
        return performGlobalAction(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG);
    }

    private boolean toggleSplitScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            return performGlobalAction(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN);
        }
        return false;
    }
}
