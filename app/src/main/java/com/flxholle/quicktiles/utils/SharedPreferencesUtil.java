package com.flxholle.quicktiles.utils;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.PreferenceManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SharedPreferencesUtil {
    public static String COUNTER = "counter_value";
    public static final String COUNTER_TWO = "counter_value_2";
    public static final String COUNTER_THREE = "counter_value_3";

    public static final String COUNTER_NAME_ONE = "counter_name_1";
    public static final String COUNTER_NAME_TWO = "counter_name_2";
    public static final String COUNTER_NAME_THREE = "counter_name_3";

    public static final String COUNTER_STEP_ONE = "counter_step_1";
    public static final String COUNTER_STEP_TWO = "counter_step_2";
    public static final String COUNTER_STEP_THREE = "counter_step_3";

    public static final int MAX_COUNTER_STEP = 100000;

    public static String CUSTOMIZE_KEEP_SCREEN_ON = "keep_screen_on_customize";
    public static String SCREEN_TIMEOUT = "screen_timeout_save";

    public static final String SCREEN_TIMEOUT_PRESETS = "screen_timeout_presets";
    public static final String BRIGHTNESS_PRESETS = "brightness_presets";
    public static final String SCREENSHOT_DELAY_MS = "screenshot_delay_ms";

    public static final long DEFAULT_SCREENSHOT_DELAY_MS = 400L;
    public static final long MAX_SCREENSHOT_DELAY_MS = 5000L;

    public static final List<Integer> DEFAULT_SCREEN_TIMEOUT_VALUES = Collections.unmodifiableList(Arrays.asList(
            15000, 30000, 60000, 120000, 300000, 600000, 1800000, Integer.MAX_VALUE
    ));

    public static final List<Integer> DEFAULT_BRIGHTNESS_VALUES = Collections.unmodifiableList(Arrays.asList(
            0, 64, 128, 192, 255
    ));

    public static String CUSTOM_PACKAGE_ONE = "custom_package_one";
    public static String CUSTOM_PACKAGE_ONE_LABEL = "custom_package_one_label";
    public static String CUSTOM_PACKAGE_TWO = "custom_package_two";
    public static String CUSTOM_PACKAGE_TWO_LABEL = "custom_package_two_label";
    public static String CUSTOM_PACKAGE_THREE = "custom_package_three";
    public static String CUSTOM_PACKAGE_THREE_LABEL = "custom_package_three_label";
    public static String CUSTOM_PACKAGE_FOUR = "custom_package_four";
    public static String CUSTOM_PACKAGE_FOUR_LABEL = "custom_package_four_label";
    public static String CUSTOM_PACKAGE_FIVE = "custom_package_five";
    public static String CUSTOM_PACKAGE_FIVE_LABEL = "custom_package_five_label";
    public static final String CUSTOM_PACKAGE_SIX = "custom_package_six";
    public static final String CUSTOM_PACKAGE_SIX_LABEL = "custom_package_six_label";
    public static final String CUSTOM_PACKAGE_SEVEN = "custom_package_seven";
    public static final String CUSTOM_PACKAGE_SEVEN_LABEL = "custom_package_seven_label";
    public static final String CUSTOM_PACKAGE_EIGHT = "custom_package_eight";
    public static final String CUSTOM_PACKAGE_EIGHT_LABEL = "custom_package_eight_label";
    public static final String CUSTOM_PACKAGE_NINE = "custom_package_nine";
    public static final String CUSTOM_PACKAGE_NINE_LABEL = "custom_package_nine_label";
    public static final String CUSTOM_PACKAGE_TEN = "custom_package_ten";
    public static final String CUSTOM_PACKAGE_TEN_LABEL = "custom_package_ten_label";

    public static final List<String> ALL_CUSTOM_PACKAGE_KEYS = Collections.unmodifiableList(Arrays.asList(
            CUSTOM_PACKAGE_ONE, CUSTOM_PACKAGE_TWO, CUSTOM_PACKAGE_THREE, CUSTOM_PACKAGE_FOUR, CUSTOM_PACKAGE_FIVE,
            CUSTOM_PACKAGE_SIX, CUSTOM_PACKAGE_SEVEN, CUSTOM_PACKAGE_EIGHT, CUSTOM_PACKAGE_NINE, CUSTOM_PACKAGE_TEN
    ));

    private static SharedPreferences prefs(@NonNull Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context);
    }

    public static String getCustomIconKey(@NonNull String packageKey) {
        return packageKey + "_icon";
    }

    // --- Counter helpers (slots 1..3; slot 1 preserves legacy key "counter_value") ---

    public static String getCounterValueKey(int slot) {
        if (slot == 2) return COUNTER_TWO;
        if (slot == 3) return COUNTER_THREE;
        return COUNTER;
    }

    public static String getCounterNameKey(int slot) {
        if (slot == 2) return COUNTER_NAME_TWO;
        if (slot == 3) return COUNTER_NAME_THREE;
        return COUNTER_NAME_ONE;
    }

    public static String getCounterStepKey(int slot) {
        if (slot == 2) return COUNTER_STEP_TWO;
        if (slot == 3) return COUNTER_STEP_THREE;
        return COUNTER_STEP_ONE;
    }

    public static int getCounter(Context context) {
        return getCounter(context, 1);
    }

    public static int getCounter(@NonNull Context context, int slot) {
        return Math.max(0, prefs(context).getInt(getCounterValueKey(slot), 0));
    }

    public static void setCounter(@NonNull Context context, int slot, int value) {
        prefs(context).edit()
                .putInt(getCounterValueKey(slot), Math.max(0, value))
                .apply();
    }

    public static void triggerCounter(Context context) {
        incrementCounter(context, 1);
    }

    public static int incrementCounter(@NonNull Context context, int slot) {
        int current = getCounter(context, slot);
        int step = getCounterStep(context, slot);
        long next = (long) current + (long) step;
        int clamped = next > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) next;
        setCounter(context, slot, clamped);
        return clamped;
    }

    public static int decrementCounter(@NonNull Context context, int slot) {
        int current = getCounter(context, slot);
        int step = getCounterStep(context, slot);
        int clamped = Math.max(0, current - step);
        setCounter(context, slot, clamped);
        return clamped;
    }

    public static void resetCounter(Context context) {
        resetCounter(context, 1);
    }

    public static void resetCounter(@NonNull Context context, int slot) {
        setCounter(context, slot, 0);
    }

    @NonNull
    public static String getCounterName(@NonNull Context context, int slot) {
        String raw = prefs(context).getString(getCounterNameKey(slot), "");
        return raw != null ? raw.trim() : "";
    }

    public static void setCounterName(@NonNull Context context, int slot, @Nullable String name) {
        String trimmed = name != null ? name.trim() : "";
        prefs(context).edit().putString(getCounterNameKey(slot), trimmed).apply();
    }

    public static int getCounterStep(@NonNull Context context, int slot) {
        int step = prefs(context).getInt(getCounterStepKey(slot), 1);
        return Math.max(1, Math.min(MAX_COUNTER_STEP, step));
    }

    public static void setCounterStep(@NonNull Context context, int slot, int step) {
        int clamped = Math.max(1, Math.min(MAX_COUNTER_STEP, step));
        prefs(context).edit().putInt(getCounterStepKey(slot), clamped).apply();
    }

    // --- Keep screen on & screen timeout ---

    public static int getCustomizeKeepScreenOn(Context context) {
        String raw = prefs(context).getString(CUSTOMIZE_KEEP_SCREEN_ON, "3");
        try {
            int val = Integer.parseInt(raw != null ? raw : "3");
            return (val >= 0 && val <= 3) ? val : 3;
        } catch (NumberFormatException e) {
            return 3;
        }
    }

    public static int getScreenTimeout(Context context) {
        return prefs(context).getInt(SCREEN_TIMEOUT, 60000);
    }

    public static void setScreenTimeout(Context context, int value) {
        prefs(context).edit()
                .putInt(SCREEN_TIMEOUT, value)
                .apply();
    }

    @NonNull
    public static List<Integer> getScreenTimeoutPresets(@NonNull Context context) {
        return parsePresetSet(
                prefs(context).getStringSet(SCREEN_TIMEOUT_PRESETS, null),
                DEFAULT_SCREEN_TIMEOUT_VALUES
        );
    }

    @NonNull
    public static List<Integer> getBrightnessPresets(@NonNull Context context) {
        return parsePresetSet(
                prefs(context).getStringSet(BRIGHTNESS_PRESETS, null),
                DEFAULT_BRIGHTNESS_VALUES
        );
    }

    @NonNull
    public static List<Integer> parsePresetSet(@Nullable Set<String> stored, @NonNull List<Integer> defaults) {
        if (stored == null || stored.isEmpty()) {
            return new ArrayList<>(defaults);
        }
        Set<Integer> allowed = new HashSet<>(defaults);
        List<Integer> parsed = new ArrayList<>();
        for (String item : stored) {
            if (item == null) continue;
            try {
                int v = Integer.parseInt(item.trim());
                if (allowed.contains(v) && !parsed.contains(v)) {
                    parsed.add(v);
                }
            } catch (NumberFormatException ignored) {
            }
        }
        if (parsed.size() < 2) {
            return new ArrayList<>(defaults);
        }
        Collections.sort(parsed);
        return parsed;
    }

    @NonNull
    public static Set<String> toStringSet(@NonNull List<Integer> values) {
        Set<String> out = new HashSet<>(values.size());
        for (Integer v : values) {
            out.add(String.valueOf(v));
        }
        return out;
    }

    // --- Screenshot delay ---

    public static long getScreenshotDelayMs(@NonNull Context context) {
        String raw = prefs(context).getString(SCREENSHOT_DELAY_MS, String.valueOf(DEFAULT_SCREENSHOT_DELAY_MS));
        try {
            long val = Long.parseLong(raw != null ? raw.trim() : String.valueOf(DEFAULT_SCREENSHOT_DELAY_MS));
            return Math.max(0L, Math.min(MAX_SCREENSHOT_DELAY_MS, val));
        } catch (NumberFormatException e) {
            return DEFAULT_SCREENSHOT_DELAY_MS;
        }
    }

    // --- Custom app packages ---

    public static String getCustomPackage(Context context, String key) {
        return prefs(context).getString(key, null);
    }

    public static void setCustomPackage(Context context, String key, String value) {
        SharedPreferences.Editor editor = prefs(context).edit();
        if (value == null) {
            editor.remove(key);
        } else {
            editor.putString(key, value);
        }
        editor.apply();
    }
}
