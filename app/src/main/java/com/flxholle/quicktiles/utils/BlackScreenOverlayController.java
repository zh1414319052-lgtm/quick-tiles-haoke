package com.flxholle.quicktiles.utils;

import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.quicksettings.TileService;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.flxholle.quicktiles.R;
import com.flxholle.quicktiles.tiles.BlackScreenTileService;

/**
 * Displays a pure-black AMOLED screen overlay to prevent pocket touches and save power while
 * keeping foreground audio/video running. Double-tap or swipe up to dismiss.
 */
public final class BlackScreenOverlayController {
    private static final String TAG = "BlackScreenOverlay";
    private static final long DOUBLE_TAP_WINDOW_MS = 380L;
    private static final long HINT_HIDE_INITIAL_MS = 1800L;
    private static final long HINT_HIDE_TAP_MS = 1200L;

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static View overlayView = null;
    private static Runnable hideHintRunnable = null;

    private BlackScreenOverlayController() {
    }

    public static synchronized boolean isShowing() {
        return overlayView != null;
    }

    @SuppressLint("ClickableViewAccessibility")
    public static synchronized boolean show(@NonNull Context context) {
        final Context appCtx = context.getApplicationContext();
        if (!Settings.canDrawOverlays(appCtx)) {
            return false;
        }
        if (overlayView != null) {
            return true;
        }
        WindowManager wm = (WindowManager) appCtx.getSystemService(Context.WINDOW_SERVICE);
        if (wm == null) {
            return false;
        }

        Context localized = AppLanguageHelper.wrap(appCtx);
        FrameLayout container = new FrameLayout(appCtx);
        container.setBackgroundColor(Color.BLACK);
        container.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        );

        TextView hint = new TextView(appCtx);
        hint.setText(localized.getString(R.string.black_screen_exit_hint));
        hint.setTextColor(Color.parseColor("#666666"));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        hint.setGravity(Gravity.CENTER);
        int pad = dpToPx(appCtx, 24);
        hint.setPadding(pad, pad, pad, pad);
        FrameLayout.LayoutParams hintParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
        );
        container.addView(hint, hintParams);

        final float maxTapMovePx = dpToPx(appCtx, 24);
        final float minSwipeUpPx = dpToPx(appCtx, 120);
        container.setOnTouchListener(new View.OnTouchListener() {
            private float downX;
            private float downY;
            private long lastTapTime;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_UP:
                        float dx = Math.abs(event.getRawX() - downX);
                        float dy = event.getRawY() - downY;
                        if (downY - event.getRawY() > minSwipeUpPx && dx < minSwipeUpPx) {
                            hide(appCtx);
                            return true;
                        }
                        if (dx < maxTapMovePx && Math.abs(dy) < maxTapMovePx) {
                            long now = System.currentTimeMillis();
                            if (now - lastTapTime <= DOUBLE_TAP_WINDOW_MS) {
                                lastTapTime = 0L;
                                hide(appCtx);
                            } else {
                                lastTapTime = now;
                                revealHintTemporarily(hint, HINT_HIDE_TAP_MS);
                            }
                        }
                        return true;
                    default:
                        return true;
                }
            }
        });

        int windowType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        int flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                windowType,
                flags,
                PixelFormat.OPAQUE
        );
        params.gravity = Gravity.TOP | Gravity.START;
        params.screenBrightness = 0.01f;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        try {
            wm.addView(container, params);
            overlayView = container;
            scheduleHintHide(hint, HINT_HIDE_INITIAL_MS);
            requestTileRefresh(appCtx);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to show black screen overlay", e);
            overlayView = null;
            return false;
        }
    }

    public static synchronized void hide(@NonNull Context context) {
        final Context appCtx = context.getApplicationContext();
        if (hideHintRunnable != null) {
            MAIN_HANDLER.removeCallbacks(hideHintRunnable);
            hideHintRunnable = null;
        }
        View view = overlayView;
        overlayView = null;
        if (view != null) {
            try {
                WindowManager wm = (WindowManager) appCtx.getSystemService(Context.WINDOW_SERVICE);
                if (wm != null) {
                    wm.removeViewImmediate(view);
                }
            } catch (Exception e) {
                Log.w(TAG, "Failed to remove black screen overlay", e);
            }
        }
        requestTileRefresh(appCtx);
    }

    private static void revealHintTemporarily(@NonNull TextView hint, long hideDelayMs) {
        hint.animate().cancel();
        hint.setAlpha(1f);
        scheduleHintHide(hint, hideDelayMs);
    }

    private static void scheduleHintHide(@NonNull TextView hint, long delayMs) {
        if (hideHintRunnable != null) {
            MAIN_HANDLER.removeCallbacks(hideHintRunnable);
        }
        hideHintRunnable = () -> hint.animate().alpha(0f).setDuration(300L).start();
        MAIN_HANDLER.postDelayed(hideHintRunnable, delayMs);
    }

    private static void requestTileRefresh(@NonNull Context appCtx) {
        try {
            TileService.requestListeningState(appCtx, new ComponentName(appCtx, BlackScreenTileService.class));
        } catch (Exception e) {
            Log.w(TAG, "Failed to request BlackScreenTileService refresh", e);
        }
    }

    private static int dpToPx(@NonNull Context context, int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, context.getResources().getDisplayMetrics()
        ));
    }
}
