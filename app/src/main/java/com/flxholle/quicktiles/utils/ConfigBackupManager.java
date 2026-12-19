package com.flxholle.quicktiles.utils;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.service.quicksettings.TileService;
import android.util.ArrayMap;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceManager;

import com.flxholle.quicktiles.SettingsActivity;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Local SAF-based JSON configuration backup and restore with strict allowlisting,
 * 1 MB input cap, schema validation, and safe permission gating on restore.
 */
public final class ConfigBackupManager {
    private static final String TAG = "ConfigBackupManager";
    public static final int SCHEMA_VERSION = 1;
    public static final int MAX_BACKUP_BYTES = 1024 * 1024; // 1 MB

    public static final class RestoreResult {
        public final int restoredCount;
        public final int enabledTiles;
        public final int skippedPermissionTiles;
        public final int skippedUnsupportedTiles;

        public RestoreResult(int restoredCount, int enabledTiles, int skippedPermissionTiles, int skippedUnsupportedTiles) {
            this.restoredCount = restoredCount;
            this.enabledTiles = enabledTiles;
            this.skippedPermissionTiles = skippedPermissionTiles;
            this.skippedUnsupportedTiles = skippedUnsupportedTiles;
        }
    }

    private ConfigBackupManager() {
    }

    @NonNull
    public static String exportToJson(@NonNull Context context) throws JSONException {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        Map<String, ?> all = prefs.getAll();
        Set<String> allowlist = buildAllowlist();

        JSONObject entries = new JSONObject();
        for (String key : allowlist) {
            if (!all.containsKey(key)) {
                continue;
            }
            Object value = all.get(key);
            JSONObject typed = encodeValue(value);
            if (typed != null) {
                entries.put(key, typed);
            }
        }

        JSONObject root = new JSONObject();
        root.put("schemaVersion", SCHEMA_VERSION);
        root.put("app", "QuickTiles");
        root.put("exportedAt", System.currentTimeMillis());
        root.put("preferences", entries);
        return root.toString(2);
    }

    public static void writeToUri(@NonNull Context context, @NonNull Uri uri) throws IOException, JSONException {
        String json = exportToJson(context);
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        try (OutputStream os = context.getContentResolver().openOutputStream(uri, "wt")) {
            if (os == null) {
                throw new IOException("Unable to open output stream");
            }
            os.write(bytes);
            os.flush();
        }
    }

    @NonNull
    public static RestoreResult readAndRestoreFromUri(@NonNull Context context, @NonNull Uri uri)
            throws IOException, JSONException {
        String json = readUtf8WithLimit(context, uri, MAX_BACKUP_BYTES);
        return restoreFromJson(context, json);
    }

    @NonNull
    public static RestoreResult restoreFromJson(@NonNull Context context, @NonNull String json)
            throws JSONException {
        JSONObject root = new JSONObject(json);
        int schema = root.optInt("schemaVersion", -1);
        if (schema != SCHEMA_VERSION) {
            throw new JSONException("Unsupported schemaVersion: " + schema);
        }
        JSONObject prefsObj = root.getJSONObject("preferences");

        ArrayMap<String, Class<?>> tileMap = SettingsActivity.getPreferenceService();
        Set<String> allowlist = buildAllowlist();
        Set<String> customPkgKeys = new HashSet<>(SharedPreferencesUtil.ALL_CUSTOM_PACKAGE_KEYS);
        Set<String> customIconKeys = new HashSet<>();
        for (String pkgKey : SharedPreferencesUtil.ALL_CUSTOM_PACKAGE_KEYS) {
            customIconKeys.add(SharedPreferencesUtil.getCustomIconKey(pkgKey));
        }

        // Phase 1: parse & validate everything before writing anything
        Map<String, Object> validated = new HashMap<>();
        Iterator<String> it = prefsObj.keys();
        while (it.hasNext()) {
            String key = it.next();
            if (!allowlist.contains(key)) {
                continue;
            }
            JSONObject typed = prefsObj.optJSONObject(key);
            if (typed == null) {
                continue;
            }
            String type = typed.optString("t", "");
            if ("b".equals(type) && tileMap.containsKey(key)) {
                Object raw = typed.opt("v");
                if (raw instanceof Boolean) {
                    validated.put(key, raw);
                }
            } else if ("i".equals(type)) {
                if (!typed.has("v") || !(typed.opt("v") instanceof Number)) {
                    continue;
                }
                int val = typed.getInt("v");
                if (key.equals(SharedPreferencesUtil.COUNTER)
                        || key.equals(SharedPreferencesUtil.COUNTER_TWO)
                        || key.equals(SharedPreferencesUtil.COUNTER_THREE)) {
                    validated.put(key, Math.max(0, val));
                } else if (key.equals(SharedPreferencesUtil.COUNTER_STEP_ONE)
                        || key.equals(SharedPreferencesUtil.COUNTER_STEP_TWO)
                        || key.equals(SharedPreferencesUtil.COUNTER_STEP_THREE)) {
                    validated.put(key, Math.max(1, Math.min(SharedPreferencesUtil.MAX_COUNTER_STEP, val)));
                }
            } else if ("s".equals(type)) {
                Object raw = typed.opt("v");
                if (!(raw instanceof String)) {
                    continue;
                }
                String str = (String) raw;
                if (key.equals(SharedPreferencesUtil.CUSTOMIZE_KEEP_SCREEN_ON)) {
                    if ("0".equals(str) || "1".equals(str) || "2".equals(str) || "3".equals(str)) {
                        validated.put(key, str);
                    }
                } else if (key.equals(SharedPreferencesUtil.SCREENSHOT_DELAY_MS)) {
                    try {
                        long ms = Long.parseLong(str.trim());
                        long clamped = Math.max(0L, Math.min(SharedPreferencesUtil.MAX_SCREENSHOT_DELAY_MS, ms));
                        validated.put(key, String.valueOf(clamped));
                    } catch (NumberFormatException ignored) {
                    }
                } else if (customIconKeys.contains(key)) {
                    if (CustomAppIcons.isValidKey(str)) {
                        validated.put(key, str);
                    }
                } else if (customPkgKeys.contains(key)) {
                    if (!str.trim().isEmpty() && str.length() <= 255) {
                        validated.put(key, str.trim());
                    }
                } else {
                    // custom app labels & counter names
                    validated.put(key, str.length() <= 120 ? str : str.substring(0, 120));
                }
            } else if ("ss".equals(type)) {
                JSONArray arr = typed.optJSONArray("v");
                if (arr == null) {
                    continue;
                }
                Set<String> rawSet = new HashSet<>();
                for (int i = 0; i < arr.length(); i++) {
                    String item = arr.optString(i, null);
                    if (item != null) {
                        rawSet.add(item);
                    }
                }
                if (key.equals(SharedPreferencesUtil.SCREEN_TIMEOUT_PRESETS)) {
                    List<Integer> parsed = SharedPreferencesUtil.parsePresetSet(
                            rawSet, SharedPreferencesUtil.DEFAULT_SCREEN_TIMEOUT_VALUES
                    );
                    if (parsed.size() >= 2) {
                        validated.put(key, SharedPreferencesUtil.toStringSet(parsed));
                    }
                } else if (key.equals(SharedPreferencesUtil.BRIGHTNESS_PRESETS)) {
                    List<Integer> parsed = SharedPreferencesUtil.parsePresetSet(
                            rawSet, SharedPreferencesUtil.DEFAULT_BRIGHTNESS_VALUES
                    );
                    if (parsed.size() >= 2) {
                        validated.put(key, SharedPreferencesUtil.toStringSet(parsed));
                    }
                }
            }
        }

        // Phase 2: commit atomically via SharedPreferences editor
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor editor = prefs.edit();
        PackageManager pm = context.getPackageManager();

        int restoredCount = 0;
        int enabledTiles = 0;
        int skippedPermissionTiles = 0;
        int skippedUnsupportedTiles = 0;

        for (Map.Entry<String, Object> entry : validated.entrySet()) {
            String key = entry.getKey();
            Object val = entry.getValue();

            if (tileMap.containsKey(key) && val instanceof Boolean) {
                Class<?> serviceClass = tileMap.get(key);
                boolean wantEnabled = (Boolean) val;
                if (wantEnabled) {
                    if (!SettingsActivity.isServiceSupportedOnCurrentApi(serviceClass)) {
                        editor.putBoolean(key, false);
                        setComponentSafe(context, pm, serviceClass, false);
                        skippedUnsupportedTiles++;
                    } else if (!hasRequiredPermissionForRestore(context, serviceClass)) {
                        editor.putBoolean(key, false);
                        setComponentSafe(context, pm, serviceClass, false);
                        skippedPermissionTiles++;
                    } else {
                        editor.putBoolean(key, true);
                        setComponentSafe(context, pm, serviceClass, true);
                        requestListeningSafe(context, serviceClass);
                        enabledTiles++;
                    }
                } else {
                    editor.putBoolean(key, false);
                    setComponentSafe(context, pm, serviceClass, false);
                }
                restoredCount++;
            } else if (val instanceof Integer) {
                editor.putInt(key, (Integer) val);
                restoredCount++;
            } else if (val instanceof String) {
                editor.putString(key, (String) val);
                restoredCount++;
            } else if (val instanceof Set) {
                @SuppressWarnings("unchecked")
                Set<String> set = (Set<String>) val;
                editor.putStringSet(key, new HashSet<>(set));
                restoredCount++;
            }
        }

        editor.apply();
        return new RestoreResult(restoredCount, enabledTiles, skippedPermissionTiles, skippedUnsupportedTiles);
    }

    /**
     * Checks runtime-verifiable permissions without spawning `su`.
     * Root tiles always return false on restore so the user re-verifies Root explicitly.
     */
    private static boolean hasRequiredPermissionForRestore(@NonNull Context context, @NonNull Class<?> serviceClass) {
        if (SettingsActivity.getRootServices().contains(serviceClass)) {
            return false;
        }
        if (SettingsActivity.getSecureSettingsServices().contains(serviceClass)) {
            return GrantPermissionDialogs.hasWriteSecureSettingsPermission(context);
        }
        if (SettingsActivity.getSecureSettingsAndDumpServices().contains(serviceClass)) {
            return GrantPermissionDialogs.hasWriteSecureSettingsPermission(context)
                    && GrantPermissionDialogs.hasDumpPermission(context);
        }
        if (SettingsActivity.getSecureSettingsModifySystemServices().contains(serviceClass)) {
            return GrantPermissionDialogs.hasWriteSecureSettingsPermission(context)
                    && GrantPermissionDialogs.hasModifySystemSettingsPermission(context);
        }
        if (SettingsActivity.getModifySystemSettingsServices().contains(serviceClass)) {
            return GrantPermissionDialogs.hasModifySystemSettingsPermission(context);
        }
        if (SettingsActivity.getNotificationPolicyServices().contains(serviceClass)) {
            return GrantPermissionDialogs.hasNotificationPolicyPermission(context);
        }
        if (SettingsActivity.getAccessibilityServiceServices().contains(serviceClass)) {
            return GrantPermissionDialogs.hasAccessibilityServicePermission(context);
        }
        if (SettingsActivity.getOverlayServices().contains(serviceClass)) {
            return GrantPermissionDialogs.hasOverlayPermission(context);
        }
        return true;
    }

    private static void setComponentSafe(Context context, PackageManager pm, Class<?> serviceClass, boolean enabled) {
        try {
            pm.setComponentEnabledSetting(
                    new ComponentName(context, serviceClass),
                    enabled ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
            );
        } catch (Exception e) {
            Log.w(TAG, "Failed to update component state for " + serviceClass.getSimpleName(), e);
        }
    }

    private static void requestListeningSafe(Context context, Class<?> serviceClass) {
        try {
            TileService.requestListeningState(context, new ComponentName(context, serviceClass));
        } catch (Exception e) {
            Log.w(TAG, "requestListeningState failed for " + serviceClass.getSimpleName(), e);
        }
    }

    private static Set<String> buildAllowlist() {
        Set<String> keys = new HashSet<>(SettingsActivity.getPreferenceService().keySet());
        keys.add(SharedPreferencesUtil.CUSTOMIZE_KEEP_SCREEN_ON);
        keys.add(SharedPreferencesUtil.SCREENSHOT_DELAY_MS);
        keys.add(SharedPreferencesUtil.SCREEN_TIMEOUT_PRESETS);
        keys.add(SharedPreferencesUtil.BRIGHTNESS_PRESETS);

        for (String pkgKey : SharedPreferencesUtil.ALL_CUSTOM_PACKAGE_KEYS) {
            keys.add(pkgKey);
            keys.add(pkgKey + "_label");
            keys.add(SharedPreferencesUtil.getCustomIconKey(pkgKey));
        }

        keys.add(SharedPreferencesUtil.COUNTER);
        keys.add(SharedPreferencesUtil.COUNTER_TWO);
        keys.add(SharedPreferencesUtil.COUNTER_THREE);
        keys.add(SharedPreferencesUtil.COUNTER_NAME_ONE);
        keys.add(SharedPreferencesUtil.COUNTER_NAME_TWO);
        keys.add(SharedPreferencesUtil.COUNTER_NAME_THREE);
        keys.add(SharedPreferencesUtil.COUNTER_STEP_ONE);
        keys.add(SharedPreferencesUtil.COUNTER_STEP_TWO);
        keys.add(SharedPreferencesUtil.COUNTER_STEP_THREE);
        return keys;
    }

    private static JSONObject encodeValue(Object value) throws JSONException {
        JSONObject obj = new JSONObject();
        if (value instanceof Boolean) {
            obj.put("t", "b");
            obj.put("v", value);
            return obj;
        }
        if (value instanceof Integer) {
            obj.put("t", "i");
            obj.put("v", value);
            return obj;
        }
        if (value instanceof String) {
            obj.put("t", "s");
            obj.put("v", value);
            return obj;
        }
        if (value instanceof Set) {
            JSONArray arr = new JSONArray();
            for (Object item : (Set<?>) value) {
                if (item instanceof String) {
                    arr.put(item);
                }
            }
            obj.put("t", "ss");
            obj.put("v", arr);
            return obj;
        }
        return null;
    }

    private static String readUtf8WithLimit(@NonNull Context context, @NonNull Uri uri, int maxBytes)
            throws IOException {
        try (InputStream is = context.getContentResolver().openInputStream(uri)) {
            if (is == null) {
                throw new IOException("Unable to open input stream");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int total = 0;
            int read;
            while ((read = is.read(buf)) != -1) {
                total += read;
                if (total > maxBytes) {
                    throw new IOException("Backup file exceeds maximum allowed size (1 MB)");
                }
                out.write(buf, 0, read);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
