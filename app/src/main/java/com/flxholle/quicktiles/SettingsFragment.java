package com.flxholle.quicktiles;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.TileService;
import android.text.Html;
import android.text.InputType;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.util.ArrayMap;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.view.ContextThemeWrapper;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.preference.MultiSelectListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;
import androidx.preference.SwitchPreferenceCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bytehamster.lib.preferencesearch.SearchConfiguration;
import com.bytehamster.lib.preferencesearch.SearchPreference;
import com.flxholle.quicktiles.shizuku.ShizukuHelper;
import com.flxholle.quicktiles.tiles.AlwaysOnDisplayTileService;
import com.flxholle.quicktiles.tiles.CounterThreeTileService;
import com.flxholle.quicktiles.tiles.CounterTileService;
import com.flxholle.quicktiles.tiles.CounterTwoTileService;
import com.flxholle.quicktiles.utils.ConfigBackupManager;
import com.flxholle.quicktiles.utils.CustomAppIcons;
import com.flxholle.quicktiles.utils.GrantPermissionDialogs;
import com.flxholle.quicktiles.utils.SelectApp;
import com.flxholle.quicktiles.utils.SharedPreferencesUtil;
import com.mikepenz.aboutlibraries.LibsBuilder;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class SettingsFragment extends PreferenceFragmentCompat {
    private static final String TAG = "SettingsFragment";

    private static final String[] TILE_CATEGORY_KEYS = {
            "cat_media", "cat_apps", "cat_settings", "cat_utilities", "cat_misc", "cat_dev"
    };

    private static final Map<String, String> COMPANION_TO_TILE_KEY = new HashMap<>();
    static {
        COMPANION_TO_TILE_KEY.put("screen_timeout_presets", "screen_timeout");
        COMPANION_TO_TILE_KEY.put("keep_screen_on_customize", "keep_screen_on");
        COMPANION_TO_TILE_KEY.put("brightness_presets", "adjust_brightness");
        COMPANION_TO_TILE_KEY.put("screenshot_delay_ms", "take_screenshot");
        COMPANION_TO_TILE_KEY.put("reset_counter", "counter");
        COMPANION_TO_TILE_KEY.put("manage_counter_2", "counter_two");
        COMPANION_TO_TILE_KEY.put("manage_counter_3", "counter_three");
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Set<String> unsupportedTileKeys = new HashSet<>();

    private Preference shizukuStatusPreference;
    private MultiSelectListPreference timeoutPresetsPref;
    private MultiSelectListPreference brightnessPresetsPref;
    private boolean pendingRootCheck = false;
    private boolean filterEnabledOnly = false;

    private ActivityResultLauncher<String> exportConfigLauncher;
    private ActivityResultLauncher<String[]> importConfigLauncher;

    private static void tintIcons(Preference preference, int color) {
        if (preference instanceof PreferenceGroup) {
            PreferenceGroup group = (PreferenceGroup) preference;
            for (int i = 0; i < group.getPreferenceCount(); i++) {
                tintIcons(group.getPreference(i), color);
            }
        } else {
            Drawable icon = preference.getIcon();
            if (icon != null) {
                Drawable wrapped = DrawableCompat.wrap(icon).mutate();
                DrawableCompat.setTint(wrapped, color);
                preference.setIcon(wrapped);
            }
        }
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        exportConfigLauncher = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/json"),
                this::handleExportUri
        );
        importConfigLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                this::handleImportUri
        );
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.root_preferences, rootKey);

        unsupportedTileKeys.clear();
        tintIcons(getPreferenceScreen(), getThemeColor(android.R.attr.textColorPrimary));

        SearchPreference searchPreference = findPreference("searchPreference");
        SearchConfiguration searchConfig = null;
        if (searchPreference != null && getActivity() instanceof AppCompatActivity) {
            searchConfig = searchPreference.getSearchConfiguration();
            searchConfig.setActivity((AppCompatActivity) getActivity());
            searchConfig.setFragmentContainerViewId(R.id.settings);
            searchConfig.setBreadcrumbsEnabled(true);
            searchConfig.setTextHint(getString(R.string.searchpreference_search));
            searchConfig.setTextNoResults(getString(R.string.searchpreference_no_results));
            searchConfig.setTextClearHistory(getString(R.string.searchpreference_clear_history));
            searchConfig.setTextClearInput(getString(R.string.searchpreference_clear));
            searchConfig.setTextMore(getString(R.string.searchpreference_more));
            searchConfig.ignorePreference("show_taps");
            searchConfig.ignorePreference("empty_enabled_hint");
        }

        Preference screenshotDelayPref = findPreference(SharedPreferencesUtil.SCREENSHOT_DELAY_MS);
        if (screenshotDelayPref != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            screenshotDelayPref.setVisible(false);
            screenshotDelayPref.setEnabled(false);
            if (searchConfig != null) {
                searchConfig.ignorePreference(SharedPreferencesUtil.SCREENSHOT_DELAY_MS);
            }
        }

        setSwitchPreferences(searchConfig);
        setupPresetPreferences();
        setupCounterPreferences();
        setupToolsAndAboutPreferences();

        if (searchConfig != null) {
            searchConfig.index(R.xml.root_preferences);
        }

        refreshPermissionSummaries();

        if (getActivity() instanceof SettingsActivity) {
            filterEnabledOnly = ((SettingsActivity) getActivity()).isFilterEnabledOnly();
        }
        applyEnabledFilter(filterEnabledOnly);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getActivity() instanceof SettingsActivity) {
            String pendingKey = ((SettingsActivity) getActivity()).consumePendingHighlightKey();
            if (pendingKey != null) {
                view.post(() -> focusTileFromLongPress(pendingKey));
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        updateAllCounterSummaries();
        refreshPermissionSummaries();
        applyEnabledFilter(filterEnabledOnly);
    }

    @Override
    public void onDestroy() {
        mainHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    public void setFilterEnabledOnly(boolean enabledOnly) {
        filterEnabledOnly = enabledOnly;
        applyEnabledFilter(filterEnabledOnly);
    }

    private void setupPresetPreferences() {
        timeoutPresetsPref = findPreference(SharedPreferencesUtil.SCREEN_TIMEOUT_PRESETS);
        if (timeoutPresetsPref != null) {
            updatePresetSummary(timeoutPresetsPref, timeoutPresetsPref.getValues());
            timeoutPresetsPref.setOnPreferenceChangeListener((preference, newValue) -> {
                @SuppressWarnings("unchecked")
                Set<String> selected = (Set<String>) newValue;
                if (selected == null || selected.size() < 2) {
                    Toast.makeText(requireContext(), R.string.select_at_least_two, Toast.LENGTH_SHORT).show();
                    return false;
                }
                updatePresetSummary(timeoutPresetsPref, selected);
                return true;
            });
        }

        brightnessPresetsPref = findPreference(SharedPreferencesUtil.BRIGHTNESS_PRESETS);
        if (brightnessPresetsPref != null) {
            updatePresetSummary(brightnessPresetsPref, brightnessPresetsPref.getValues());
            brightnessPresetsPref.setOnPreferenceChangeListener((preference, newValue) -> {
                @SuppressWarnings("unchecked")
                Set<String> selected = (Set<String>) newValue;
                if (selected == null || selected.size() < 2) {
                    Toast.makeText(requireContext(), R.string.select_at_least_two, Toast.LENGTH_SHORT).show();
                    return false;
                }
                updatePresetSummary(brightnessPresetsPref, selected);
                return true;
            });
        }
    }

    private void updatePresetSummary(@NonNull MultiSelectListPreference pref, @Nullable Set<String> values) {
        CharSequence[] entries = pref.getEntries();
        CharSequence[] entryValues = pref.getEntryValues();
        if (entries == null || entryValues == null) {
            return;
        }
        Set<String> effective = values != null && values.size() >= 2
                ? values
                : new HashSet<>();
        if (effective.isEmpty()) {
            for (CharSequence ev : entryValues) {
                effective.add(ev.toString());
            }
        }
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < Math.min(entries.length, entryValues.length); i++) {
            if (effective.contains(entryValues[i].toString())) {
                labels.add(entries[i].toString());
            }
        }
        pref.setSummary(TextUtils.join(" · ", labels));
    }

    private void setupCounterPreferences() {
        bindCounterManager("reset_counter", 1);
        bindCounterManager("manage_counter_2", 2);
        bindCounterManager("manage_counter_3", 3);
        updateAllCounterSummaries();
    }

    private void bindCounterManager(@NonNull String prefKey, int slot) {
        Preference pref = findPreference(prefKey);
        if (pref != null) {
            pref.setOnPreferenceClickListener(p -> {
                showCounterEditorDialog(slot);
                return true;
            });
        }
    }

    private void updateAllCounterSummaries() {
        if (!isAdded()) return;
        updateCounterSummary("reset_counter", 1, R.string.counter);
        updateCounterSummary("manage_counter_2", 2, R.string.counter_two);
        updateCounterSummary("manage_counter_3", 3, R.string.counter_three);
    }

    private void updateCounterSummary(@NonNull String prefKey, int slot, int defaultNameRes) {
        Preference pref = findPreference(prefKey);
        if (pref == null) return;
        Context ctx = requireContext();
        String customName = SharedPreferencesUtil.getCounterName(ctx, slot);
        String displayName = TextUtils.isEmpty(customName) ? getString(defaultNameRes) : customName;
        int count = SharedPreferencesUtil.getCounter(ctx, slot);
        int step = SharedPreferencesUtil.getCounterStep(ctx, slot);
        pref.setSummary(getString(R.string.counter_summary_format, displayName, count, step));
    }

    private Class<?> getCounterServiceClass(int slot) {
        if (slot == 2) return CounterTwoTileService.class;
        if (slot == 3) return CounterThreeTileService.class;
        return CounterTileService.class;
    }

    private int getCounterDefaultNameRes(int slot) {
        if (slot == 2) return R.string.counter_two;
        if (slot == 3) return R.string.counter_three;
        return R.string.counter;
    }

    private void showCounterEditorDialog(int slot) {
        if (!isAdded()) return;
        Context ctx = requireContext();
        Context themed = new ContextThemeWrapper(ctx, R.style.myDialog);
        int padH = dpToPx(themed, 24);
        int padTop = dpToPx(themed, 12);
        int gap = dpToPx(themed, 8);

        final int[] workingCount = {SharedPreferencesUtil.getCounter(ctx, slot)};
        final String currentName = SharedPreferencesUtil.getCounterName(ctx, slot);
        final int currentStep = SharedPreferencesUtil.getCounterStep(ctx, slot);

        ScrollView scrollView = new ScrollView(themed);
        LinearLayout container = new LinearLayout(themed);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(padH, padTop, padH, padTop / 2);
        scrollView.addView(container);

        TextView countDisplay = new TextView(themed);
        countDisplay.setText(String.valueOf(workingCount[0]));
        countDisplay.setTextSize(TypedValue.COMPLEX_UNIT_SP, 36f);
        countDisplay.setGravity(Gravity.CENTER);
        countDisplay.setPadding(0, padTop / 2, 0, padTop);
        container.addView(countDisplay);

        TextView nameLabel = new TextView(themed);
        nameLabel.setText(R.string.counter_name_label);
        nameLabel.setTextSize(13f);
        container.addView(nameLabel);

        EditText nameInput = new EditText(themed);
        nameInput.setSingleLine(true);
        nameInput.setHint(getCounterDefaultNameRes(slot));
        nameInput.setText(currentName);
        container.addView(nameInput);

        TextView stepLabel = new TextView(themed);
        stepLabel.setText(R.string.counter_step_label);
        stepLabel.setTextSize(13f);
        LinearLayout.LayoutParams stepLabelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        stepLabelParams.topMargin = padTop;
        stepLabel.setLayoutParams(stepLabelParams);
        container.addView(stepLabel);

        EditText stepInput = new EditText(themed);
        stepInput.setSingleLine(true);
        stepInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        stepInput.setText(String.valueOf(currentStep));
        container.addView(stepInput);

        LinearLayout adjustRow = new LinearLayout(themed);
        adjustRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        rowParams.topMargin = padTop;
        adjustRow.setLayoutParams(rowParams);

        Button minusBtn = new Button(themed);
        minusBtn.setText("-" + currentStep);
        minusBtn.setAllCaps(false);
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b1.setMarginEnd(gap / 2);
        minusBtn.setLayoutParams(b1);

        Button plusBtn = new Button(themed);
        plusBtn.setText("+" + currentStep);
        plusBtn.setAllCaps(false);
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b2.setMarginStart(gap / 2);
        b2.setMarginEnd(gap / 2);
        plusBtn.setLayoutParams(b2);

        Button resetBtn = new Button(themed);
        resetBtn.setText(R.string.counter_reset);
        resetBtn.setAllCaps(false);
        LinearLayout.LayoutParams b3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b3.setMarginStart(gap / 2);
        resetBtn.setLayoutParams(b3);

        adjustRow.addView(minusBtn);
        adjustRow.addView(plusBtn);
        adjustRow.addView(resetBtn);
        container.addView(adjustRow);

        minusBtn.setOnClickListener(v -> {
            int step = parseStep(stepInput.getText() != null ? stepInput.getText().toString() : "", currentStep);
            minusBtn.setText("-" + step);
            plusBtn.setText("+" + step);
            workingCount[0] = Math.max(0, workingCount[0] - step);
            countDisplay.setText(String.valueOf(workingCount[0]));
        });

        plusBtn.setOnClickListener(v -> {
            int step = parseStep(stepInput.getText() != null ? stepInput.getText().toString() : "", currentStep);
            minusBtn.setText("-" + step);
            plusBtn.setText("+" + step);
            long next = (long) workingCount[0] + (long) step;
            workingCount[0] = next > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) next;
            countDisplay.setText(String.valueOf(workingCount[0]));
        });

        resetBtn.setOnClickListener(v -> {
            workingCount[0] = 0;
            countDisplay.setText("0");
        });

        int titleRes = slot == 2 ? R.string.manage_counter_2
                : (slot == 3 ? R.string.manage_counter_3 : R.string.manage_counter_1);

        new AlertDialog.Builder(themed)
                .setTitle(titleRes)
                .setView(scrollView)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.counter_save, (d, which) -> {
                    String newName = nameInput.getText() != null ? nameInput.getText().toString().trim() : "";
                    int newStep = parseStep(stepInput.getText() != null ? stepInput.getText().toString() : "", 1);
                    SharedPreferencesUtil.setCounterName(ctx, slot, newName);
                    SharedPreferencesUtil.setCounterStep(ctx, slot, newStep);
                    SharedPreferencesUtil.setCounter(ctx, slot, workingCount[0]);
                    requestTileListeningStateSafely(getCounterServiceClass(slot));
                    updateAllCounterSummaries();
                    Toast.makeText(ctx, workingCount[0] == 0 ? R.string.counter_reset_done : R.string.counter_saved,
                            Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private int parseStep(@NonNull String raw, int fallback) {
        try {
            int parsed = Integer.parseInt(raw.trim());
            return Math.max(1, Math.min(SharedPreferencesUtil.MAX_COUNTER_STEP, parsed));
        } catch (NumberFormatException e) {
            return Math.max(1, Math.min(SharedPreferencesUtil.MAX_COUNTER_STEP, fallback));
        }
    }

    private void setupToolsAndAboutPreferences() {
        shizukuStatusPreference = findPreference("shizuku_status");
        if (shizukuStatusPreference != null) {
            shizukuStatusPreference.setOnPreferenceClickListener(pref -> {
                String[] perms = new String[]{
                        Manifest.permission.WRITE_SECURE_SETTINGS,
                        Manifest.permission.DUMP
                };
                ShizukuHelper.grantPermissions(requireContext(), perms, (success, notRunning) -> {
                    if (!isAdded()) return;
                    if (success) {
                        Toast.makeText(requireContext(), R.string.shizuku_grant_success, Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(
                                requireContext(),
                                notRunning ? R.string.shizuku_not_running : R.string.shizuku_grant_failure,
                                Toast.LENGTH_LONG
                        ).show();
                    }
                    refreshPermissionSummaries();
                });
                return true;
            });
        }

        Preference backupConfig = findPreference("backup_config");
        if (backupConfig != null) {
            backupConfig.setOnPreferenceClickListener(pref -> {
                String timestamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date());
                exportConfigLauncher.launch("quicktiles_backup_" + timestamp + ".json");
                return true;
            });
        }

        Preference restoreConfig = findPreference("restore_config");
        if (restoreConfig != null) {
            restoreConfig.setOnPreferenceClickListener(pref -> {
                importConfigLauncher.launch(new String[]{"application/json", "text/plain", "*/*"});
                return true;
            });
        }

        Preference about = findPreference("about");
        if (about != null) {
            about.setSummary(getString(R.string.about_summary, BuildConfig.VERSION_NAME));
            about.setOnPreferenceClickListener(view -> {
                showHtmlDialog(
                        R.string.about,
                        getString(R.string.about_description, BuildConfig.VERSION_NAME)
                );
                return true;
            });
        }

        Preference credits = findPreference("credits");
        if (credits != null) {
            credits.setOnPreferenceClickListener(view -> {
                showHtmlDialog(R.string.credits, getString(R.string.credits_description));
                return true;
            });
        }

        Preference libraries = findPreference("libraries");
        if (libraries != null) {
            libraries.setOnPreferenceClickListener(view -> {
                Intent intent = new LibsBuilder()
                        .withActivityTitle(getString(R.string.open_source_libraries))
                        .withAboutIconShown(true)
                        .withLicenseShown(true)
                        .withAboutAppName(getString(R.string.app_name))
                        .intent(requireContext());
                intent.setClass(requireContext(), LocalizedLibsActivity.class);
                startActivity(intent);
                return true;
            });
        }
    }

    private void handleExportUri(@Nullable Uri uri) {
        if (uri == null || !isAdded()) return;
        Context appCtx = requireContext().getApplicationContext();
        GrantPermissionDialogs.runOnIo(() -> {
            try {
                ConfigBackupManager.writeToUri(appCtx, uri);
                mainHandler.post(() -> {
                    if (isAdded()) {
                        Toast.makeText(requireContext(), R.string.backup_success, Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Backup export failed", e);
                String reason = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                mainHandler.post(() -> {
                    if (isAdded()) {
                        Toast.makeText(requireContext(), getString(R.string.backup_failed, reason), Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void handleImportUri(@Nullable Uri uri) {
        if (uri == null || !isAdded()) return;
        Context appCtx = requireContext().getApplicationContext();
        GrantPermissionDialogs.runOnIo(() -> {
            try {
                ConfigBackupManager.RestoreResult result = ConfigBackupManager.readAndRestoreFromUri(appCtx, uri);
                mainHandler.post(() -> {
                    if (!isAdded()) return;
                    String msg;
                    if (result.skippedPermissionTiles > 0 || result.skippedUnsupportedTiles > 0) {
                        msg = getString(
                                R.string.restore_success_with_skips,
                                result.restoredCount,
                                result.enabledTiles,
                                result.skippedPermissionTiles,
                                result.skippedUnsupportedTiles
                        );
                    } else {
                        msg = getString(R.string.restore_success, result.restoredCount, result.enabledTiles);
                    }
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
                    Activity act = getActivity();
                    if (act != null) {
                        act.recreate();
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Backup import failed", e);
                String reason = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                mainHandler.post(() -> {
                    if (isAdded()) {
                        Toast.makeText(requireContext(), getString(R.string.restore_failed, reason), Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void showHtmlDialog(int titleRes, @NonNull String htmlMessage) {
        Context themed = new ContextThemeWrapper(requireContext(), R.style.myDialog);
        Dialog dialog = new AlertDialog.Builder(themed)
                .setTitle(titleRes)
                .setMessage(Html.fromHtml(htmlMessage, Html.FROM_HTML_MODE_LEGACY))
                .setPositiveButton(R.string.ok, (d, which) -> d.dismiss())
                .show();
        TextView messageView = dialog.findViewById(android.R.id.message);
        if (messageView != null) {
            messageView.setMovementMethod(LinkMovementMethod.getInstance());
        }
    }

    private void setSwitchPreferences(@Nullable SearchConfiguration searchConfig) {
        ArrayMap<String, Class<?>> preferencesServices = SettingsActivity.getPreferenceService();
        ArrayList<Class<?>> secureSettingsServices = SettingsActivity.getSecureSettingsServices();
        ArrayList<Class<?>> modifySystemSettingsServices = SettingsActivity.getModifySystemSettingsServices();
        ArrayList<Class<?>> secureSettingsDumpServices = SettingsActivity.getSecureSettingsAndDumpServices();
        ArrayList<Class<?>> rootServices = SettingsActivity.getRootServices();
        ArrayList<Class<?>> notificationPolicyServices = SettingsActivity.getNotificationPolicyServices();
        ArrayList<Class<?>> secureSettingsModifySystemServices = SettingsActivity.getSecureSettingsModifySystemServices();
        ArrayMap<Class<?>, String> selectApplicationServices = SettingsActivity.getCustomAppKeys();
        ArrayList<Class<?>> accessibilityServiceServices = SettingsActivity.getAccessibilityServiceServices();
        ArrayList<Class<?>> overlayServices = SettingsActivity.getOverlayServices();

        for (Map.Entry<String, Class<?>> entry : preferencesServices.entrySet()) {
            SwitchPreferenceCompat switchPreference = findPreference(entry.getKey());
            if (switchPreference == null) {
                continue;
            }
            final Class<?> serviceClass = entry.getValue();

            if (!SettingsActivity.isServiceSupportedOnCurrentApi(serviceClass)) {
                unsupportedTileKeys.add(entry.getKey());
                setComponentState(Boolean.FALSE, serviceClass);
                switchPreference.setChecked(false);
                switchPreference.setEnabled(false);
                switchPreference.setVisible(false);
                if (searchConfig != null) {
                    searchConfig.ignorePreference(entry.getKey());
                }
                continue;
            }

            if (switchPreference.isChecked()) {
                setComponentState(Boolean.TRUE, serviceClass);
                requestTileListeningStateSafely(serviceClass);
            }

            if (secureSettingsServices.contains(serviceClass)) {
                switchPreference.setOnPreferenceChangeListener(getSecureSettingsListener(switchPreference, serviceClass));
            } else if (modifySystemSettingsServices.contains(serviceClass)) {
                switchPreference.setOnPreferenceChangeListener(getModifySystemSettingsListener(serviceClass));
            } else if (secureSettingsDumpServices.contains(serviceClass)) {
                switchPreference.setOnPreferenceChangeListener(getSecureSettingsDumpListener(switchPreference, serviceClass));
            } else if (rootServices.contains(serviceClass)) {
                switchPreference.setOnPreferenceChangeListener(getRootListener(switchPreference, serviceClass));
            } else if (selectApplicationServices.containsKey(serviceClass)) {
                setSelectApplicationPreferences(switchPreference, serviceClass, selectApplicationServices);
            } else if (notificationPolicyServices.contains(serviceClass)) {
                switchPreference.setOnPreferenceChangeListener(getNotificationPolicyListener(serviceClass));
            } else if (secureSettingsModifySystemServices.contains(serviceClass)) {
                switchPreference.setOnPreferenceChangeListener(getSecureSettingsModifySystemListener(switchPreference, serviceClass));
            } else if (accessibilityServiceServices.contains(serviceClass)) {
                switchPreference.setOnPreferenceChangeListener(getAccessibilityServiceListener(serviceClass));
            } else if (overlayServices.contains(serviceClass)) {
                switchPreference.setOnPreferenceChangeListener(getOverlayListener(serviceClass));
            } else {
                switchPreference.setOnPreferenceChangeListener(getDefaultChangeListener(serviceClass));
            }
        }
    }

    private void refreshPermissionSummaries() {
        if (!isAdded()) return;
        Context ctx = requireContext();
        String granted = getString(R.string.perm_status_granted);
        String missing = getString(R.string.perm_status_missing);

        boolean hasWriteSecure = GrantPermissionDialogs.hasWriteSecureSettingsPermission(ctx);
        boolean hasDump = GrantPermissionDialogs.hasDumpPermission(ctx);
        boolean hasModify = GrantPermissionDialogs.hasModifySystemSettingsPermission(ctx);
        boolean hasDnd = GrantPermissionDialogs.hasNotificationPolicyPermission(ctx);
        boolean hasA11y = GrantPermissionDialogs.hasAccessibilityServicePermission(ctx);
        boolean hasOverlay = GrantPermissionDialogs.hasOverlayPermission(ctx);

        ArrayMap<String, Class<?>> map = SettingsActivity.getPreferenceService();
        ArrayList<Class<?>> secureServices = SettingsActivity.getSecureSettingsServices();
        ArrayList<Class<?>> modifyServices = SettingsActivity.getModifySystemSettingsServices();
        ArrayList<Class<?>> secureDumpServices = SettingsActivity.getSecureSettingsAndDumpServices();
        ArrayList<Class<?>> rootServices = SettingsActivity.getRootServices();
        ArrayList<Class<?>> dndServices = SettingsActivity.getNotificationPolicyServices();
        ArrayList<Class<?>> secureModifyServices = SettingsActivity.getSecureSettingsModifySystemServices();
        ArrayList<Class<?>> a11yServices = SettingsActivity.getAccessibilityServiceServices();
        ArrayList<Class<?>> overlayServices = SettingsActivity.getOverlayServices();

        for (Map.Entry<String, Class<?>> entry : map.entrySet()) {
            String key = entry.getKey();
            if (unsupportedTileKeys.contains(key)) continue;
            Preference pref = findPreference(key);
            if (pref == null) continue;
            Class<?> cls = entry.getValue();

            if (cls == AlwaysOnDisplayTileService.class) {
                pref.setSummary(
                        getString(R.string.perm_summary_secure_settings, hasWriteSecure ? granted : missing)
                                + "\n" + getString(R.string.always_on_display_hint)
                );
            } else if (secureServices.contains(cls)) {
                pref.setSummary(getString(R.string.perm_summary_secure_settings, hasWriteSecure ? granted : missing));
            } else if (modifyServices.contains(cls)) {
                pref.setSummary(getString(R.string.perm_summary_modify_settings, hasModify ? granted : missing));
            } else if (secureDumpServices.contains(cls)) {
                pref.setSummary(getString(R.string.perm_summary_secure_dump,
                        (hasWriteSecure && hasDump) ? granted : missing));
            } else if (rootServices.contains(cls)) {
                pref.setSummary(R.string.perm_summary_root);
            } else if (dndServices.contains(cls)) {
                pref.setSummary(getString(R.string.perm_summary_dnd, hasDnd ? granted : missing));
            } else if (secureModifyServices.contains(cls)) {
                pref.setSummary(getString(R.string.perm_summary_secure_modify,
                        (hasWriteSecure && hasModify) ? granted : missing));
            } else if (a11yServices.contains(cls)) {
                pref.setSummary(getString(R.string.perm_summary_accessibility, hasA11y ? granted : missing));
            } else if (overlayServices.contains(cls)) {
                pref.setSummary(getString(R.string.perm_summary_overlay, hasOverlay ? granted : missing));
            }
        }

        if (shizukuStatusPreference != null) {
            ShizukuHelper.Status status = ShizukuHelper.getStatus();
            String statusText;
            if (status == ShizukuHelper.Status.READY) {
                statusText = getString(R.string.shizuku_status_ready);
            } else if (status == ShizukuHelper.Status.UNAUTHORIZED) {
                statusText = getString(R.string.shizuku_status_unauthorized);
            } else {
                statusText = getString(R.string.shizuku_status_not_running);
            }
            shizukuStatusPreference.setSummary(getString(
                    R.string.shizuku_status_summary,
                    statusText,
                    hasWriteSecure ? granted : missing,
                    hasDump ? granted : missing
            ));
        }
    }

    private void applyEnabledFilter(boolean enabledOnly) {
        if (!isAdded()) return;
        ArrayMap<String, Class<?>> map = SettingsActivity.getPreferenceService();
        int enabledCount = 0;

        for (Map.Entry<String, Class<?>> entry : map.entrySet()) {
            String key = entry.getKey();
            if ("show_taps".equals(key) || unsupportedTileKeys.contains(key)) {
                continue;
            }
            Preference pref = findPreference(key);
            if (!(pref instanceof SwitchPreferenceCompat)) {
                continue;
            }
            boolean checked = ((SwitchPreferenceCompat) pref).isChecked();
            if (checked) {
                enabledCount++;
            }
            pref.setVisible(!enabledOnly || checked);
        }

        for (Map.Entry<String, String> comp : COMPANION_TO_TILE_KEY.entrySet()) {
            Preference companion = findPreference(comp.getKey());
            if (companion == null) continue;
            if (SharedPreferencesUtil.SCREENSHOT_DELAY_MS.equals(comp.getKey())
                    && Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                companion.setVisible(false);
                continue;
            }
            Preference owner = findPreference(comp.getValue());
            boolean ownerVisible = owner != null && owner.isVisible();
            companion.setVisible(!enabledOnly || ownerVisible);
        }

        for (String catKey : TILE_CATEGORY_KEYS) {
            PreferenceCategory category = findPreference(catKey);
            if (category == null) continue;
            boolean anyVisible = false;
            for (int i = 0; i < category.getPreferenceCount(); i++) {
                if (category.getPreference(i).isVisible()) {
                    anyVisible = true;
                    break;
                }
            }
            category.setVisible(anyVisible);
        }

        PreferenceCategory toolsCat = findPreference("cat_tools");
        if (toolsCat != null) toolsCat.setVisible(!enabledOnly);
        PreferenceCategory aboutCat = findPreference("cat_about");
        if (aboutCat != null) aboutCat.setVisible(!enabledOnly);

        Preference emptyHint = findPreference("empty_enabled_hint");
        if (emptyHint != null) {
            emptyHint.setVisible(enabledOnly && enabledCount == 0);
        }

        if (getActivity() instanceof SettingsActivity) {
            ((SettingsActivity) getActivity()).updateFilterButton(enabledCount);
        }
    }

    public void focusTileFromLongPress(@NonNull String prefKey) {
        if (!isAdded()) return;
        if (filterEnabledOnly) {
            filterEnabledOnly = false;
            if (getActivity() instanceof SettingsActivity) {
                ((SettingsActivity) getActivity()).setFilterEnabledOnly(false);
            }
            applyEnabledFilter(false);
        }

        Preference target = findPreference(prefKey);
        if (target == null) return;

        scrollToAndHighlight(target);

        if ("counter".equals(prefKey)) {
            showCounterEditorDialog(1);
        } else if ("counter_two".equals(prefKey)) {
            showCounterEditorDialog(2);
        } else if ("counter_three".equals(prefKey)) {
            showCounterEditorDialog(3);
        } else if (isConfiguredCustomAppPrefKey(prefKey)) {
            openCustomAppConfigurator(prefKey);
        }
    }

    private boolean isConfiguredCustomAppPrefKey(@NonNull String prefKey) {
        ArrayMap<String, Class<?>> prefServices = SettingsActivity.getPreferenceService();
        Class<?> cls = prefServices.get(prefKey);
        if (cls == null) return false;
        String pkgKey = SettingsActivity.getCustomAppKeys().get(cls);
        return pkgKey != null && SharedPreferencesUtil.getCustomPackage(requireContext(), pkgKey) != null;
    }

    private void scrollToAndHighlight(@NonNull Preference target) {
        RecyclerView rv = getListView();
        if (rv == null || !(rv.getAdapter() instanceof PreferenceGroup.PreferencePositionCallback)) {
            scrollToPreference(target);
            return;
        }
        int position = ((PreferenceGroup.PreferencePositionCallback) rv.getAdapter())
                .getPreferenceAdapterPosition(target);
        if (position == RecyclerView.NO_POSITION) {
            scrollToPreference(target);
            return;
        }
        rv.scrollToPosition(position);
        rv.postDelayed(() -> {
            if (!isAdded()) return;
            RecyclerView.ViewHolder holder = rv.findViewHolderForAdapterPosition(position);
            if (holder != null) {
                Drawable oldBg = holder.itemView.getBackground();
                int tint = getThemeColor(android.R.attr.textColorPrimary);
                holder.itemView.setBackgroundColor((tint & 0x00FFFFFF) | 0x26000000);
                mainHandler.postDelayed(() -> holder.itemView.setBackground(oldBg), 1100L);
            }
        }, 200L);
    }

    private void onTileToggleApplied(@NonNull Preference preference, Object newValue, @NonNull Class<?> serviceClass) {
        boolean enabled = Boolean.TRUE.equals(newValue);
        setComponentState(enabled, serviceClass);
        if (enabled) {
            requestTileListeningStateSafely(serviceClass);
            CharSequence title = preference.getTitle();
            if (!TextUtils.isEmpty(title)) {
                notifyTileEnabled(title, serviceClass);
            }
        } else {
            hideTileBanner();
        }
        mainHandler.post(() -> {
            if (isAdded()) {
                applyEnabledFilter(filterEnabledOnly);
            }
        });
    }

    private void notifyTileEnabled(@NonNull CharSequence label, @NonNull Class<?> serviceClass) {
        Activity activity = getActivity();
        if (activity instanceof SettingsActivity) {
            ((SettingsActivity) activity).showAddTileBanner(label, serviceClass);
        }
    }

    private void hideTileBanner() {
        Activity activity = getActivity();
        if (activity instanceof SettingsActivity) {
            ((SettingsActivity) activity).hideAddTileBanner();
        }
    }

    private Preference.OnPreferenceChangeListener getDefaultChangeListener(Class<?> serviceClass) {
        return (preference, newValue) -> {
            onTileToggleApplied(preference, newValue, serviceClass);
            return true;
        };
    }

    private void applyCustomAppIcon(@NonNull Preference pref, @Nullable String iconKey) {
        Drawable drawable = ContextCompat.getDrawable(requireContext(), CustomAppIcons.resolveDrawable(iconKey));
        if (drawable != null) {
            Drawable wrapped = DrawableCompat.wrap(drawable).mutate();
            DrawableCompat.setTint(wrapped, getThemeColor(android.R.attr.textColorPrimary));
            pref.setIcon(wrapped);
        }
    }

    private void openCustomAppConfigurator(@NonNull String prefKey) {
        Class<?> serviceClass = SettingsActivity.getPreferenceService().get(prefKey);
        if (serviceClass == null) return;
        String pkgKey = SettingsActivity.getCustomAppKeys().get(serviceClass);
        if (pkgKey == null) return;
        String labelKey = pkgKey + "_label";
        String iconKey = SharedPreferencesUtil.getCustomIconKey(pkgKey);
        SwitchPreferenceCompat pref = findPreference(prefKey);
        if (pref == null) return;

        String currentLabel = SharedPreferencesUtil.getCustomPackage(requireContext(), labelKey);
        String initialName = !TextUtils.isEmpty(currentLabel) ? currentLabel : getString(R.string.custom_app);
        String currentIcon = SharedPreferencesUtil.getCustomPackage(requireContext(), iconKey);

        SelectApp.configureCustomAppTile(
                requireContext(),
                initialName,
                currentIcon,
                true,
                new SelectApp.OnCustomAppConfiguredListener() {
                    @Override
                    public void onConfigured(@NonNull String name, @NonNull String chosenIconKey) {
                        if (!isAdded()) return;
                        SharedPreferencesUtil.setCustomPackage(requireContext(), labelKey, name);
                        SharedPreferencesUtil.setCustomPackage(requireContext(), iconKey, chosenIconKey);
                        pref.setTitle(name);
                        pref.setSummary(R.string.custom_app_configured_summary);
                        applyCustomAppIcon(pref, chosenIconKey);
                        requestTileListeningStateSafely(serviceClass);
                    }

                    @Override
                    public void onChangeAppRequested() {
                        if (!isAdded()) return;
                        SelectApp.selectApps(requireContext(), pkgKey, labelKey, (selectedPackage, defaultLabel) -> {
                            if (!isAdded()) return;
                            String existingIcon = SharedPreferencesUtil.getCustomPackage(requireContext(), iconKey);
                            SelectApp.configureCustomAppTile(
                                    requireContext(),
                                    defaultLabel,
                                    existingIcon,
                                    false,
                                    new SelectApp.OnCustomAppConfiguredListener() {
                                        @Override
                                        public void onConfigured(@NonNull String name, @NonNull String chosenIconKey) {
                                            if (!isAdded()) return;
                                            SharedPreferencesUtil.setCustomPackage(requireContext(), pkgKey, selectedPackage);
                                            SharedPreferencesUtil.setCustomPackage(requireContext(), labelKey, name);
                                            SharedPreferencesUtil.setCustomPackage(requireContext(), iconKey, chosenIconKey);
                                            pref.setChecked(true);
                                            pref.setTitle(name);
                                            pref.setSummary(R.string.custom_app_configured_summary);
                                            applyCustomAppIcon(pref, chosenIconKey);
                                            onTileToggleApplied(pref, Boolean.TRUE, serviceClass);
                                        }

                                        @Override
                                        public void onChangeAppRequested() {
                                        }
                                    }
                            ).show();
                        }).show();
                    }
                }
        ).show();
    }

    private void setSelectApplicationPreferences(
            SwitchPreferenceCompat switchPreference,
            Class<?> serviceClass,
            ArrayMap<Class<?>, String> customAppKeys
    ) {
        final String key = customAppKeys.get(serviceClass);
        if (key == null) {
            return;
        }
        final String labelKey = key + "_label";
        final String iconKey = SharedPreferencesUtil.getCustomIconKey(key);

        String customPackageAtStart = SharedPreferencesUtil.getCustomPackage(requireContext(), key);
        if (customPackageAtStart != null) {
            String savedLabel = SharedPreferencesUtil.getCustomPackage(requireContext(), labelKey);
            if (!TextUtils.isEmpty(savedLabel)) {
                switchPreference.setTitle(savedLabel);
            }
            String savedIcon = SharedPreferencesUtil.getCustomPackage(requireContext(), iconKey);
            applyCustomAppIcon(switchPreference, savedIcon);
            switchPreference.setSummary(R.string.custom_app_configured_summary);
        } else if (switchPreference.isChecked()) {
            switchPreference.setChecked(false);
            setComponentState(Boolean.FALSE, serviceClass);
        }

        switchPreference.setOnPreferenceChangeListener((preference, newValue) -> {
            if (Boolean.TRUE.equals(newValue)) {
                String existingPackage = SharedPreferencesUtil.getCustomPackage(requireContext(), key);
                if (existingPackage != null) {
                    onTileToggleApplied(preference, Boolean.TRUE, serviceClass);
                    return true;
                }
                SelectApp.selectApps(requireContext(), key, labelKey, (selectedPackage, defaultLabel) -> {
                    if (!isAdded()) return;
                    SelectApp.configureCustomAppTile(
                            requireContext(),
                            defaultLabel,
                            CustomAppIcons.KEY_DEFAULT,
                            false,
                            new SelectApp.OnCustomAppConfiguredListener() {
                                @Override
                                public void onConfigured(@NonNull String name, @NonNull String chosenIconKey) {
                                    if (!isAdded()) return;
                                    SharedPreferencesUtil.setCustomPackage(requireContext(), key, selectedPackage);
                                    SharedPreferencesUtil.setCustomPackage(requireContext(), labelKey, name);
                                    SharedPreferencesUtil.setCustomPackage(requireContext(), iconKey, chosenIconKey);
                                    ((SwitchPreferenceCompat) preference).setChecked(true);
                                    preference.setTitle(name);
                                    preference.setSummary(R.string.custom_app_configured_summary);
                                    applyCustomAppIcon(preference, chosenIconKey);
                                    onTileToggleApplied(preference, Boolean.TRUE, serviceClass);
                                }

                                @Override
                                public void onChangeAppRequested() {
                                }
                            }
                    ).show();
                }).show();
                return false;
            } else {
                SharedPreferencesUtil.setCustomPackage(requireContext(), key, null);
                SharedPreferencesUtil.setCustomPackage(requireContext(), labelKey, null);
                SharedPreferencesUtil.setCustomPackage(requireContext(), iconKey, null);
                switchPreference.setTitle(R.string.custom_app);
                switchPreference.setSummary(null);
                applyCustomAppIcon(switchPreference, CustomAppIcons.KEY_DEFAULT);
                onTileToggleApplied(preference, Boolean.FALSE, serviceClass);
                return true;
            }
        });
    }

    private Preference.OnPreferenceChangeListener getSecureSettingsListener(
            SwitchPreferenceCompat switchPreference,
            Class<?> serviceClass
    ) {
        return (preference, newValue) -> {
            if (GrantPermissionDialogs.hasWriteSecureSettingsPermission(requireContext())
                    || Boolean.FALSE.equals(newValue)) {
                onTileToggleApplied(preference, newValue, serviceClass);
                return true;
            }
            setComponentState(Boolean.FALSE, serviceClass);
            GrantPermissionDialogs.getWriteSecureSettingsDialog(requireContext(), () -> {
                if (!isAdded()) return;
                switchPreference.setChecked(true);
                refreshPermissionSummaries();
                onTileToggleApplied(switchPreference, Boolean.TRUE, serviceClass);
            }).show();
            return false;
        };
    }

    private Preference.OnPreferenceChangeListener getModifySystemSettingsListener(Class<?> serviceClass) {
        return (preference, newValue) -> {
            if (GrantPermissionDialogs.hasModifySystemSettingsPermission(requireContext())
                    || Boolean.FALSE.equals(newValue)) {
                onTileToggleApplied(preference, newValue, serviceClass);
                return true;
            }
            setComponentState(Boolean.FALSE, serviceClass);
            GrantPermissionDialogs.getModifySystemSettingsDialog(requireContext()).show();
            return false;
        };
    }

    private Preference.OnPreferenceChangeListener getNotificationPolicyListener(Class<?> serviceClass) {
        return (preference, newValue) -> {
            if (GrantPermissionDialogs.hasNotificationPolicyPermission(requireContext())
                    || Boolean.FALSE.equals(newValue)) {
                onTileToggleApplied(preference, newValue, serviceClass);
                return true;
            }
            setComponentState(Boolean.FALSE, serviceClass);
            GrantPermissionDialogs.getNotificationPolicyDialog(requireContext()).show();
            return false;
        };
    }

    private Preference.OnPreferenceChangeListener getOverlayListener(Class<?> serviceClass) {
        return (preference, newValue) -> {
            if (GrantPermissionDialogs.hasOverlayPermission(requireContext())
                    || Boolean.FALSE.equals(newValue)) {
                onTileToggleApplied(preference, newValue, serviceClass);
                return true;
            }
            setComponentState(Boolean.FALSE, serviceClass);
            GrantPermissionDialogs.getOverlayPermissionDialog(requireContext()).show();
            return false;
        };
    }

    private Preference.OnPreferenceChangeListener getSecureSettingsDumpListener(
            SwitchPreferenceCompat switchPreference,
            Class<?> serviceClass
    ) {
        return (preference, newValue) -> {
            if (Boolean.FALSE.equals(newValue)) {
                onTileToggleApplied(preference, newValue, serviceClass);
                return true;
            }
            boolean hasWriteSecure = GrantPermissionDialogs.hasWriteSecureSettingsPermission(requireContext());
            boolean hasDump = GrantPermissionDialogs.hasDumpPermission(requireContext());
            if (hasWriteSecure && hasDump) {
                onTileToggleApplied(preference, newValue, serviceClass);
                return true;
            }
            setComponentState(Boolean.FALSE, serviceClass);
            Runnable onGranted = () -> {
                if (!isAdded()) return;
                switchPreference.setChecked(true);
                refreshPermissionSummaries();
                onTileToggleApplied(switchPreference, Boolean.TRUE, serviceClass);
            };
            if (!hasWriteSecure && !hasDump) {
                GrantPermissionDialogs.getWriteSecureSettingsAndDumpDialog(requireContext(), onGranted).show();
            } else if (!hasDump) {
                GrantPermissionDialogs.getDumpDialog(requireContext(), onGranted).show();
            } else {
                GrantPermissionDialogs.getWriteSecureSettingsDialog(requireContext(), onGranted).show();
            }
            return false;
        };
    }

    private Preference.OnPreferenceChangeListener getRootListener(
            SwitchPreferenceCompat switchPreference,
            Class<?> serviceClass
    ) {
        return (preference, newValue) -> {
            if (Boolean.FALSE.equals(newValue)) {
                onTileToggleApplied(preference, newValue, serviceClass);
                return true;
            }
            if (pendingRootCheck) {
                return false;
            }
            pendingRootCheck = true;
            switchPreference.setEnabled(false);
            Toast.makeText(requireContext(), R.string.checking_root, Toast.LENGTH_SHORT).show();
            GrantPermissionDialogs.checkRootPermissionAsync(granted -> {
                pendingRootCheck = false;
                if (!isAdded()) {
                    return;
                }
                switchPreference.setEnabled(true);
                if (granted) {
                    switchPreference.setChecked(true);
                    onTileToggleApplied(preference, Boolean.TRUE, serviceClass);
                } else {
                    setComponentState(Boolean.FALSE, serviceClass);
                    GrantPermissionDialogs.getRootPermissionDialog(requireContext(), () -> {
                        if (!isAdded()) {
                            return;
                        }
                        switchPreference.setChecked(true);
                        onTileToggleApplied(preference, Boolean.TRUE, serviceClass);
                    }).show();
                }
            });
            return false;
        };
    }

    private Preference.OnPreferenceChangeListener getSecureSettingsModifySystemListener(
            SwitchPreferenceCompat switchPreference,
            Class<?> serviceClass
    ) {
        return (preference, newValue) -> {
            if (Boolean.FALSE.equals(newValue)) {
                onTileToggleApplied(preference, newValue, serviceClass);
                return true;
            }
            boolean hasModify = GrantPermissionDialogs.hasModifySystemSettingsPermission(requireContext());
            boolean hasWriteSecure = GrantPermissionDialogs.hasWriteSecureSettingsPermission(requireContext());
            if (hasModify && hasWriteSecure) {
                onTileToggleApplied(preference, newValue, serviceClass);
                return true;
            }
            setComponentState(Boolean.FALSE, serviceClass);
            if (!hasModify) {
                GrantPermissionDialogs.getModifySystemSettingsDialog(requireContext()).show();
            } else {
                GrantPermissionDialogs.getWriteSecureSettingsDialog(requireContext(), () -> {
                    if (!isAdded()) return;
                    switchPreference.setChecked(true);
                    refreshPermissionSummaries();
                    onTileToggleApplied(switchPreference, Boolean.TRUE, serviceClass);
                }).show();
            }
            return false;
        };
    }

    private Preference.OnPreferenceChangeListener getAccessibilityServiceListener(Class<?> serviceClass) {
        return (preference, newValue) -> {
            if (GrantPermissionDialogs.hasAccessibilityServicePermission(requireContext())
                    || Boolean.FALSE.equals(newValue)) {
                onTileToggleApplied(preference, newValue, serviceClass);
                return true;
            }
            setComponentState(Boolean.FALSE, serviceClass);
            GrantPermissionDialogs.getAccessibilityServiceDialog(requireContext()).show();
            return false;
        };
    }

    private void setComponentState(Object newValue, Class<?> serviceClass) {
        if (Boolean.TRUE.equals(newValue)) {
            enableComponent(serviceClass);
        } else {
            disableComponent(serviceClass);
        }
    }

    private void requestTileListeningStateSafely(@NonNull Class<?> serviceClass) {
        try {
            TileService.requestListeningState(requireContext(), new ComponentName(requireContext(), serviceClass));
        } catch (Exception e) {
            Log.w(TAG, "requestListeningState failed for " + serviceClass.getSimpleName(), e);
        }
    }

    private void disableComponent(Class<?> serviceClass) {
        PackageManager pm = requireActivity().getPackageManager();
        pm.setComponentEnabledSetting(
                new ComponentName(requireActivity(), serviceClass),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
        );
    }

    private void enableComponent(Class<?> serviceClass) {
        PackageManager pm = requireActivity().getPackageManager();
        pm.setComponentEnabledSetting(
                new ComponentName(requireActivity(), serviceClass),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
        );
    }

    private int getThemeColor(int themeAttributeId) {
        try {
            TypedValue outValue = new TypedValue();
            Resources.Theme theme = requireContext().getTheme();
            boolean wasResolved = theme.resolveAttribute(themeAttributeId, outValue, true);
            if (wasResolved) {
                return outValue.resourceId != 0
                        ? ContextCompat.getColor(requireContext(), outValue.resourceId)
                        : outValue.data;
            }
            return Color.BLACK;
        } catch (Exception e) {
            return Color.BLACK;
        }
    }

    private static int dpToPx(@NonNull Context context, int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, context.getResources().getDisplayMetrics()
        ));
    }
}
