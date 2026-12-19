package com.flxholle.quicktiles;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.flxholle.quicktiles.utils.AppLanguageHelper;

/**
 * Short-lived transparent foreground Activity that invokes the system input method picker.
 */
public class InputMethodPickerActivity extends Activity {
    private static final String TAG = "InputMethodPickerAct";
    private static final long FALLBACK_REQUEST_DELAY_MS = 150L;
    private static final long SAFETY_FINISH_DELAY_MS = 1500L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean pickerRequested = false;
    private boolean pickerTookFocus = false;

    private final Runnable requestPickerRunnable = this::requestPicker;
    private final Runnable safetyFinishRunnable = this::finishSilently;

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
        View root = new View(this);
        root.setBackgroundColor(Color.TRANSPARENT);
        root.setOnClickListener(v -> finishSilently());
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!pickerRequested) {
            handler.postDelayed(requestPickerRunnable, FALLBACK_REQUEST_DELAY_MS);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            if (!pickerRequested) {
                requestPicker();
            } else if (pickerTookFocus) {
                finishSilently();
            }
        } else if (pickerRequested) {
            pickerTookFocus = true;
            handler.removeCallbacks(safetyFinishRunnable);
        }
    }

    private void requestPicker() {
        if (pickerRequested || isFinishing() || isDestroyed()) {
            return;
        }
        pickerRequested = true;
        handler.removeCallbacks(requestPickerRunnable);
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                handler.post(imm::showInputMethodPicker);
                handler.postDelayed(safetyFinishRunnable, SAFETY_FINISH_DELAY_MS);
            } else {
                finishSilently();
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to show input method picker", e);
            Toast.makeText(this, R.string.an_error_occurred, Toast.LENGTH_SHORT).show();
            finishSilently();
        }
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
