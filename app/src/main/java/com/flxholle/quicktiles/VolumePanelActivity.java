package com.flxholle.quicktiles;

import android.app.Activity;
import android.content.Context;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.flxholle.quicktiles.utils.AppLanguageHelper;

/**
 * Short-lived transparent foreground Activity used by OpenVolumePanelTileService.
 * On Android 15–17, AudioManager.adjustStreamVolume(..., FLAG_SHOW_UI) called directly from a
 * background TileService without a visible window is silently ignored by the system.
 */
public class VolumePanelActivity extends Activity {
    private static final String TAG = "VolumePanelActivity";
    private static final long FOCUS_FALLBACK_DELAY_MS = 80L;
    private static final long FINISH_DELAY_MS = 120L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean triggered = false;

    private final Runnable fallbackTrigger = this::showVolumeAndFinish;
    private final Runnable finishRunnable = this::finishSilently;

    @Override
    protected void attachBaseContext(Context newBase) {
        AppLanguageHelper.applyToDefaultLocale();
        super.attachBaseContext(newBase != null ? AppLanguageHelper.wrap(newBase) : null);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0);
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!triggered) {
            handler.postDelayed(fallbackTrigger, FOCUS_FALLBACK_DELAY_MS);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !triggered) {
            showVolumeAndFinish();
        }
    }

    private void showVolumeAndFinish() {
        if (triggered || isFinishing() || isDestroyed()) {
            return;
        }
        triggered = true;
        handler.removeCallbacks(fallbackTrigger);

        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                am.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_SAME,
                        AudioManager.FLAG_SHOW_UI
                );
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to show volume panel", e);
            Toast.makeText(this, R.string.an_error_occurred, Toast.LENGTH_SHORT).show();
        }

        handler.postDelayed(finishRunnable, FINISH_DELAY_MS);
    }

    @SuppressWarnings("deprecation")
    private void finishSilently() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        finish();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overridePendingTransition(0, 0);
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
