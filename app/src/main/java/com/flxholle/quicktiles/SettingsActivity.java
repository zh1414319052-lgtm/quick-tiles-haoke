package com.flxholle.quicktiles;

import android.app.StatusBarManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.service.quicksettings.TileService;
import android.util.ArrayMap;
import android.util.Log;
import android.util.Pair;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.IntentCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.flxholle.quicktiles.ui.QuickTilesDashboardFragment;
import com.flxholle.quicktiles.ui.QuickTilesMotion;
import com.flxholle.quicktiles.updates.HaokeUpdateClient;
import com.flxholle.quicktiles.updates.HaokeUpdateDialog;
import com.flxholle.quicktiles.updates.HaokeUpdateModels;
import com.flxholle.quicktiles.updates.HaokeUpdateRuntime;
import com.flxholle.quicktiles.accessibility_tiles.LockScreenTileService;
import com.flxholle.quicktiles.accessibility_tiles.PowerDialogTileService;
import com.flxholle.quicktiles.accessibility_tiles.ScreenshotTileService;
import com.flxholle.quicktiles.accessibility_tiles.ToggleSplitScreenTileService;
import com.flxholle.quicktiles.intent_tiles.BatteryTileService;
import com.flxholle.quicktiles.intent_tiles.InputMethodPickerTileService;
import com.flxholle.quicktiles.intent_tiles.MakeCallTileService;
import com.flxholle.quicktiles.intent_tiles.NewAlarmTileService;
import com.flxholle.quicktiles.intent_tiles.NewCalendarEventTileService;
import com.flxholle.quicktiles.intent_tiles.NewTimerTileService;
import com.flxholle.quicktiles.intent_tiles.NextSongTileService;
import com.flxholle.quicktiles.intent_tiles.OpenAboutPhoneTileService;
import com.flxholle.quicktiles.intent_tiles.OpenAppEightTileService;
import com.flxholle.quicktiles.intent_tiles.OpenAppFiveTileService;
import com.flxholle.quicktiles.intent_tiles.OpenAppFourTileService;
import com.flxholle.quicktiles.intent_tiles.OpenAppNineTileService;
import com.flxholle.quicktiles.intent_tiles.OpenAppOneTileService;
import com.flxholle.quicktiles.intent_tiles.OpenAppSevenTileService;
import com.flxholle.quicktiles.intent_tiles.OpenAppSixTileService;
import com.flxholle.quicktiles.intent_tiles.OpenAppTenTileService;
import com.flxholle.quicktiles.intent_tiles.OpenAppThreeTileService;
import com.flxholle.quicktiles.intent_tiles.OpenAppTwoTileService;
import com.flxholle.quicktiles.intent_tiles.OpenCalculatorTileService;
import com.flxholle.quicktiles.intent_tiles.OpenCastTileService;
import com.flxholle.quicktiles.intent_tiles.OpenConnectedDevicesTileService;
import com.flxholle.quicktiles.intent_tiles.OpenDataUsageTileService;
import com.flxholle.quicktiles.intent_tiles.OpenDeveloperOptionsTileService;
import com.flxholle.quicktiles.intent_tiles.OpenDisplayTileService;
import com.flxholle.quicktiles.intent_tiles.OpenFilesTileService;
import com.flxholle.quicktiles.intent_tiles.OpenHomeTileService;
import com.flxholle.quicktiles.intent_tiles.OpenLocaleTileService;
import com.flxholle.quicktiles.intent_tiles.OpenNotificationLogTileService;
import com.flxholle.quicktiles.intent_tiles.OpenPrivacyTileService;
import com.flxholle.quicktiles.intent_tiles.OpenSettingsSearchTileService;
import com.flxholle.quicktiles.intent_tiles.OpenUserDictionaryTileService;
import com.flxholle.quicktiles.intent_tiles.OpenVolumePanelTileService;
import com.flxholle.quicktiles.intent_tiles.OpenVpnTileService;
import com.flxholle.quicktiles.intent_tiles.PlayPauseTileService;
import com.flxholle.quicktiles.intent_tiles.PreviousSongTileService;
import com.flxholle.quicktiles.intent_tiles.RecordVideoTileService;
import com.flxholle.quicktiles.intent_tiles.TakePhotoTileService;
import com.flxholle.quicktiles.tiles.AdaptiveBrightnessTileService;
import com.flxholle.quicktiles.tiles.AlwaysOnDisplayTileService;
import com.flxholle.quicktiles.tiles.AnimatorDurationTileService;
import com.flxholle.quicktiles.tiles.BlackScreenTileService;
import com.flxholle.quicktiles.tiles.BrightnessTileService;
import com.flxholle.quicktiles.tiles.ColorInversionTileService;
import com.flxholle.quicktiles.tiles.CounterThreeTileService;
import com.flxholle.quicktiles.tiles.CounterTileService;
import com.flxholle.quicktiles.tiles.CounterTwoTileService;
import com.flxholle.quicktiles.tiles.DemoModeTileService;
import com.flxholle.quicktiles.tiles.DoNotDisturbSwitchTileService;
import com.flxholle.quicktiles.tiles.FinishActivitiesTileService;
import com.flxholle.quicktiles.tiles.FixRotationTileService;
import com.flxholle.quicktiles.tiles.GrayscaleTileService;
import com.flxholle.quicktiles.tiles.HeadsUpTileService;
import com.flxholle.quicktiles.tiles.KeepScreenOnTileService;
import com.flxholle.quicktiles.tiles.MediaVolumeTileService;
import com.flxholle.quicktiles.tiles.RingVibrateTileService;
import com.flxholle.quicktiles.tiles.RingerModeCycleTileService;
import com.flxholle.quicktiles.tiles.RotationSwitchTileService;
import com.flxholle.quicktiles.tiles.ScreenTimeoutTileService;
import com.flxholle.quicktiles.tiles.ShowTapsTileService;
import com.flxholle.quicktiles.tiles.SilenceLoudSwitchTileService;
import com.flxholle.quicktiles.tiles.ToggleAnimationTileService;
import com.flxholle.quicktiles.tiles.UsbDebuggingTileService;
import com.flxholle.quicktiles.tiles.VibrateCallsTileService;
import com.flxholle.quicktiles.tiles.WirelessUsbDebuggingTileService;
import com.flxholle.quicktiles.utils.AppLanguageHelper;
import com.flxholle.quicktiles.utils.SharedPreferencesUtil;

import java.util.ArrayList;
import java.util.Map;

public class SettingsActivity extends AppCompatActivity {
    private static final String TAG = "SettingsActivity";
    private static final String DASHBOARD_FRAGMENT_TAG = "dashboard_fragment";
    private static final String STATE_FILTER_ENABLED_ONLY = "filter_enabled_only";

    private QuickTilesDashboardFragment dashboardFragment;
    private View statusBarSpacer;
    private View bannerContainer;
    private TextView bannerText;
    private AppCompatButton bannerAction;
    private int lastLeftInset;
    private int lastRightInset;
    private int lastBottomInset;
    private boolean filterEnabledOnly = false;
    private String pendingHighlightKey = null;

    public static ArrayMap<String, Class<?>> getPreferenceService() {
        ArrayMap<String, Class<?>> servicePreferences = new ArrayMap<>();
        servicePreferences.put("play_pause", PlayPauseTileService.class);
        servicePreferences.put("next_song", NextSongTileService.class);
        servicePreferences.put("previous_song", PreviousSongTileService.class);
        servicePreferences.put("media_volume", MediaVolumeTileService.class);
        servicePreferences.put("grayscale", GrayscaleTileService.class);
        servicePreferences.put("color_inversion", ColorInversionTileService.class);
        servicePreferences.put("always_on_display", AlwaysOnDisplayTileService.class);
        servicePreferences.put("black_screen", BlackScreenTileService.class);
        servicePreferences.put("adaptive_brightness", AdaptiveBrightnessTileService.class);
        servicePreferences.put("usb_debugging", UsbDebuggingTileService.class);
        servicePreferences.put("usb_wifi_debugging", WirelessUsbDebuggingTileService.class);
        servicePreferences.put("finish_activities", FinishActivitiesTileService.class);
        servicePreferences.put("keep_screen_on", KeepScreenOnTileService.class);
        servicePreferences.put("demo_mode", DemoModeTileService.class);
        servicePreferences.put("animator_duration", AnimatorDurationTileService.class);
        servicePreferences.put("show_taps", ShowTapsTileService.class);
        servicePreferences.put("disable_all_animations", ToggleAnimationTileService.class);
        servicePreferences.put("new_alarm", NewAlarmTileService.class);
        servicePreferences.put("new_timer", NewTimerTileService.class);
        servicePreferences.put("take_photo", TakePhotoTileService.class);
        servicePreferences.put("record_video", RecordVideoTileService.class);
        servicePreferences.put("open_calculator", OpenCalculatorTileService.class);
        servicePreferences.put("open_volume_panel", OpenVolumePanelTileService.class);
        servicePreferences.put("adjust_brightness", BrightnessTileService.class);
        servicePreferences.put("open_files", OpenFilesTileService.class);
        servicePreferences.put("battery", BatteryTileService.class);
        servicePreferences.put("vpn", OpenVpnTileService.class);
        servicePreferences.put("data_usage", OpenDataUsageTileService.class);
        servicePreferences.put("about_phone", OpenAboutPhoneTileService.class);
        servicePreferences.put("connected_devices", OpenConnectedDevicesTileService.class);
        servicePreferences.put("notification_history", OpenNotificationLogTileService.class);
        servicePreferences.put("search_settings", OpenSettingsSearchTileService.class);
        servicePreferences.put("new_event", NewCalendarEventTileService.class);
        servicePreferences.put("make_call", MakeCallTileService.class);
        servicePreferences.put("counter", CounterTileService.class);
        servicePreferences.put("counter_two", CounterTwoTileService.class);
        servicePreferences.put("counter_three", CounterThreeTileService.class);
        servicePreferences.put("screen_timeout", ScreenTimeoutTileService.class);
        servicePreferences.put("vibrate_calls", VibrateCallsTileService.class);
        servicePreferences.put("ring_vibrate", RingVibrateTileService.class);
        servicePreferences.put("ringer_mode_cycle", RingerModeCycleTileService.class);
        servicePreferences.put("switch_states", DoNotDisturbSwitchTileService.class);
        servicePreferences.put("force_rotation", RotationSwitchTileService.class);
        servicePreferences.put("screen_cast", OpenCastTileService.class);
        servicePreferences.put("developer_options", OpenDeveloperOptionsTileService.class);
        servicePreferences.put("open_language", OpenLocaleTileService.class);
        servicePreferences.put("input_method_picker", InputMethodPickerTileService.class);
        servicePreferences.put("custom_app_one", OpenAppOneTileService.class);
        servicePreferences.put("custom_app_two", OpenAppTwoTileService.class);
        servicePreferences.put("custom_app_three", OpenAppThreeTileService.class);
        servicePreferences.put("custom_app_four", OpenAppFourTileService.class);
        servicePreferences.put("custom_app_five", OpenAppFiveTileService.class);
        servicePreferences.put("custom_app_six", OpenAppSixTileService.class);
        servicePreferences.put("custom_app_seven", OpenAppSevenTileService.class);
        servicePreferences.put("custom_app_eight", OpenAppEightTileService.class);
        servicePreferences.put("custom_app_nine", OpenAppNineTileService.class);
        servicePreferences.put("custom_app_ten", OpenAppTenTileService.class);
        servicePreferences.put("switch_silence_loud", SilenceLoudSwitchTileService.class);
        servicePreferences.put("open_display", OpenDisplayTileService.class);
        servicePreferences.put("open_home", OpenHomeTileService.class);
        servicePreferences.put("open_privacy", OpenPrivacyTileService.class);
        servicePreferences.put("open_user_dictionary", OpenUserDictionaryTileService.class);
        servicePreferences.put("power_dialog", PowerDialogTileService.class);
        servicePreferences.put("take_screenshot", ScreenshotTileService.class);
        servicePreferences.put("lock_screen", LockScreenTileService.class);
        servicePreferences.put("toggle_split_screen", ToggleSplitScreenTileService.class);
        servicePreferences.put("fix_rotation", FixRotationTileService.class);
        servicePreferences.put("heads_up", HeadsUpTileService.class);
        return servicePreferences;
    }

    @Nullable
    public static String getPreferenceKeyForClassName(@Nullable String className) {
        if (className == null || className.isEmpty()) {
            return null;
        }
        ArrayMap<String, Class<?>> map = getPreferenceService();
        for (Map.Entry<String, Class<?>> entry : map.entrySet()) {
            if (className.equals(entry.getValue().getName())) {
                return entry.getKey();
            }
        }
        return null;
    }

    public static ArrayMap<Class<?>, String> getCustomAppKeys() {
        ArrayMap<Class<?>, String> servicePreferences = new ArrayMap<>();
        servicePreferences.put(OpenAppOneTileService.class, SharedPreferencesUtil.CUSTOM_PACKAGE_ONE);
        servicePreferences.put(OpenAppTwoTileService.class, SharedPreferencesUtil.CUSTOM_PACKAGE_TWO);
        servicePreferences.put(OpenAppThreeTileService.class, SharedPreferencesUtil.CUSTOM_PACKAGE_THREE);
        servicePreferences.put(OpenAppFourTileService.class, SharedPreferencesUtil.CUSTOM_PACKAGE_FOUR);
        servicePreferences.put(OpenAppFiveTileService.class, SharedPreferencesUtil.CUSTOM_PACKAGE_FIVE);
        servicePreferences.put(OpenAppSixTileService.class, SharedPreferencesUtil.CUSTOM_PACKAGE_SIX);
        servicePreferences.put(OpenAppSevenTileService.class, SharedPreferencesUtil.CUSTOM_PACKAGE_SEVEN);
        servicePreferences.put(OpenAppEightTileService.class, SharedPreferencesUtil.CUSTOM_PACKAGE_EIGHT);
        servicePreferences.put(OpenAppNineTileService.class, SharedPreferencesUtil.CUSTOM_PACKAGE_NINE);
        servicePreferences.put(OpenAppTenTileService.class, SharedPreferencesUtil.CUSTOM_PACKAGE_TEN);
        return servicePreferences;
    }

    public static ArrayMap<Class<?>, Pair<Boolean, Integer>> getHigherThanMinAPIKeys() {
        // Pair: true = SDK_INT must be higher or equal; false = SDK_INT must be lower
        ArrayMap<Class<?>, Pair<Boolean, Integer>> services = new ArrayMap<>();
        services.put(GrayscaleTileService.class, new Pair<>(false, Build.VERSION_CODES.R));
        services.put(LockScreenTileService.class, new Pair<>(true, Build.VERSION_CODES.P));
        services.put(ScreenshotTileService.class, new Pair<>(true, Build.VERSION_CODES.P));
        services.put(ToggleSplitScreenTileService.class, new Pair<>(true, Build.VERSION_CODES.N));
        return services;
    }

    public static boolean isServiceSupportedOnCurrentApi(@NonNull Class<?> serviceClass) {
        Pair<Boolean, Integer> apiValue = getHigherThanMinAPIKeys().get(serviceClass);
        if (apiValue == null) {
            return true;
        }
        return Boolean.TRUE.equals(apiValue.first)
                ? Build.VERSION.SDK_INT >= apiValue.second
                : Build.VERSION.SDK_INT < apiValue.second;
    }

    public static ArrayList<Class<?>> getSecureSettingsServices() {
        ArrayList<Class<?>> services = new ArrayList<>();
        services.add(GrayscaleTileService.class);
        services.add(ColorInversionTileService.class);
        services.add(AlwaysOnDisplayTileService.class);
        services.add(UsbDebuggingTileService.class);
        services.add(FinishActivitiesTileService.class);
        services.add(AnimatorDurationTileService.class);
        services.add(ShowTapsTileService.class);
        services.add(ToggleAnimationTileService.class);
        services.add(RotationSwitchTileService.class);
        services.add(FixRotationTileService.class);
        services.add(HeadsUpTileService.class);
        return services;
    }

    public static ArrayList<Class<?>> getModifySystemSettingsServices() {
        ArrayList<Class<?>> services = new ArrayList<>();
        services.add(AdaptiveBrightnessTileService.class);
        services.add(BrightnessTileService.class);
        services.add(ScreenTimeoutTileService.class);
        services.add(VibrateCallsTileService.class);
        return services;
    }

    public static ArrayList<Class<?>> getNotificationPolicyServices() {
        ArrayList<Class<?>> services = new ArrayList<>();
        services.add(DoNotDisturbSwitchTileService.class);
        services.add(SilenceLoudSwitchTileService.class);
        services.add(RingerModeCycleTileService.class);
        return services;
    }

    public static ArrayList<Class<?>> getSecureSettingsAndDumpServices() {
        ArrayList<Class<?>> services = new ArrayList<>();
        services.add(DemoModeTileService.class);
        return services;
    }

    public static ArrayList<Class<?>> getRootServices() {
        ArrayList<Class<?>> services = new ArrayList<>();
        services.add(WirelessUsbDebuggingTileService.class);
        return services;
    }

    public static ArrayList<Class<?>> getSecureSettingsModifySystemServices() {
        ArrayList<Class<?>> services = new ArrayList<>();
        services.add(KeepScreenOnTileService.class);
        return services;
    }

    public static ArrayList<Class<?>> getAccessibilityServiceServices() {
        ArrayList<Class<?>> services = new ArrayList<>();
        services.add(PowerDialogTileService.class);
        services.add(ScreenshotTileService.class);
        services.add(LockScreenTileService.class);
        services.add(ToggleSplitScreenTileService.class);
        return services;
    }

    public static ArrayList<Class<?>> getOverlayServices() {
        ArrayList<Class<?>> services = new ArrayList<>();
        services.add(BlackScreenTileService.class);
        return services;
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        AppLanguageHelper.applyToDefaultLocale();
        super.attachBaseContext(newBase != null ? AppLanguageHelper.wrap(newBase) : null);
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onCreate(Bundle savedInstanceState) {
        AppLanguageHelper.applyToDefaultLocale();
        super.onCreate(savedInstanceState);

        if (savedInstanceState != null) {
            filterEnabledOnly = savedInstanceState.getBoolean(STATE_FILTER_ENABLED_ONLY, false);
        }

        Window window = getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        }

        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(window, window.getDecorView());
        boolean isNight = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        if (controller != null) {
            controller.setAppearanceLightStatusBars(!isNight);
            controller.setAppearanceLightNavigationBars(!isNight);
        }

        setContentView(R.layout.settings_activity);
        setTitle(R.string.app_name);

        View rootContainer = findViewById(R.id.root_container);
        statusBarSpacer = findViewById(R.id.status_bar_spacer);
        bannerContainer = findViewById(R.id.add_tile_banner_container);
        bannerText = findViewById(R.id.add_tile_banner_text);
        bannerAction = findViewById(R.id.add_tile_banner_action);
        ImageButton bannerDismiss = findViewById(R.id.add_tile_banner_dismiss);
        QuickTilesMotion.INSTANCE.attachPressFeedback(bannerAction, 0.95f, 1.0f);
        bannerDismiss.setOnClickListener(v -> hideAddTileBanner());

        ViewCompat.setOnApplyWindowInsetsListener(rootContainer, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            if (statusBarSpacer != null) {
                ViewGroup.LayoutParams lp = statusBarSpacer.getLayoutParams();
                if (lp.height != bars.top) {
                    lp.height = bars.top;
                    statusBarSpacer.setLayoutParams(lp);
                }
            }
            lastLeftInset = bars.left;
            lastRightInset = bars.right;
            lastBottomInset = Math.max(bars.bottom, ime.bottom);
            updateContentInsets();
            return insets;
        });

        FragmentManager fm = getSupportFragmentManager();
        if (savedInstanceState == null) {
            dashboardFragment = new QuickTilesDashboardFragment();
            fm.beginTransaction()
                    .replace(R.id.settings, dashboardFragment, DASHBOARD_FRAGMENT_TAG)
                    .commit();
            handleTilePreferencesIntent(getIntent());
        } else {
            Fragment existing = fm.findFragmentByTag(DASHBOARD_FRAGMENT_TAG);
            if (existing instanceof QuickTilesDashboardFragment) {
                dashboardFragment = (QuickTilesDashboardFragment) existing;
            } else {
                dashboardFragment = new QuickTilesDashboardFragment();
                fm.beginTransaction()
                        .replace(R.id.settings, dashboardFragment, DASHBOARD_FRAGMENT_TAG)
                        .commit();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        HaokeUpdateClient client = HaokeUpdateRuntime.INSTANCE.getClient(this);
        if (client != null) {
            client.setLifecycle(true, true);
            if (client.isEligibleForAutomatic()) {
                HaokeUpdateRuntime.INSTANCE.checkAsync(this, false, result -> {
                    if (isFinishing() || isDestroyed()) {
                        return kotlin.Unit.INSTANCE;
                    }
                    if (dashboardFragment != null && dashboardFragment.hasOpenDialog()) {
                        return kotlin.Unit.INSTANCE;
                    }
                    if (result.getKind() == HaokeUpdateModels.ResultKind.UPDATE_AVAILABLE
                            && result.getRelease() != null) {
                        HaokeUpdateDialog.INSTANCE.show(this, client, result.getRelease(), false);
                    }
                    return kotlin.Unit.INSTANCE;
                });
            }
        }
    }

    @Override
    protected void onPause() {
        HaokeUpdateClient client = HaokeUpdateRuntime.INSTANCE.getClient(this);
        if (client != null) {
            client.setLifecycle(false, false);
        }
        super.onPause();
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleTilePreferencesIntent(intent);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putBoolean(STATE_FILTER_ENABLED_ONLY, filterEnabledOnly);
        super.onSaveInstanceState(outState);
    }

    public boolean isFilterEnabledOnly() {
        return filterEnabledOnly;
    }

    public void setFilterEnabledOnly(boolean enabledOnly) {
        filterEnabledOnly = enabledOnly;
    }

    public void updateFilterButton(int enabledCount) {
        // Handled by QuickTilesDashboardFragment header chip
    }

    @Nullable
    public String consumePendingHighlightKey() {
        String key = pendingHighlightKey;
        pendingHighlightKey = null;
        return key;
    }

    private void handleTilePreferencesIntent(@Nullable Intent intent) {
        if (intent == null || !TileService.ACTION_QS_TILE_PREFERENCES.equals(intent.getAction())) {
            return;
        }
        ComponentName componentName = IntentCompat.getParcelableExtra(
                intent, Intent.EXTRA_COMPONENT_NAME, ComponentName.class
        );
        if (componentName == null || !getPackageName().equals(componentName.getPackageName())) {
            return;
        }
        String prefKey = getPreferenceKeyForClassName(componentName.getClassName());
        if (prefKey == null) {
            return;
        }

        if (dashboardFragment != null && dashboardFragment.isAdded() && dashboardFragment.getView() != null) {
            dashboardFragment.focusTileFromLongPress(prefKey);
        } else {
            pendingHighlightKey = prefKey;
        }
    }

    private void updateContentInsets() {
        if (bannerContainer != null) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) bannerContainer.getLayoutParams();
            int baseMargin = Math.round(12 * getResources().getDisplayMetrics().density);
            lp.leftMargin = baseMargin + lastLeftInset;
            lp.rightMargin = baseMargin + lastRightInset;
            lp.bottomMargin = baseMargin + lastBottomInset;
            bannerContainer.setLayoutParams(lp);
        }
        if (dashboardFragment != null && dashboardFragment.isAdded()) {
            dashboardFragment.applyBottomPadding(lastBottomInset);
        }
    }

    public void showAddTileBanner(@NonNull CharSequence tileLabel, @NonNull Class<?> serviceClass) {
        if (bannerContainer == null || bannerText == null || bannerAction == null) {
            return;
        }
        final String label = tileLabel.toString();
        bannerText.setText(getString(R.string.tile_enabled_hint, label));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            bannerAction.setVisibility(View.VISIBLE);
            bannerAction.setOnClickListener(v -> requestAddTile(label, serviceClass));
        } else {
            bannerAction.setVisibility(View.GONE);
            bannerText.setText(getString(R.string.tile_add_manual_hint, label));
        }
        updateContentInsets();
        QuickTilesMotion.INSTANCE.showBanner(bannerContainer);
    }

    public void hideAddTileBanner() {
        if (bannerContainer != null && bannerContainer.getVisibility() == View.VISIBLE) {
            QuickTilesMotion.INSTANCE.hideBanner(bannerContainer, () -> {
                updateContentInsets();
                return kotlin.Unit.INSTANCE;
            });
        }
    }

    private void requestAddTile(@NonNull String tileLabel, @NonNull Class<?> serviceClass) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(this, getString(R.string.tile_add_manual_hint, tileLabel), Toast.LENGTH_LONG).show();
            hideAddTileBanner();
            return;
        }
        StatusBarManager statusBarManager = getSystemService(StatusBarManager.class);
        if (statusBarManager == null) {
            Toast.makeText(this, getString(R.string.tile_add_manual_hint, tileLabel), Toast.LENGTH_LONG).show();
            hideAddTileBanner();
            return;
        }
        ComponentName componentName = new ComponentName(this, serviceClass);
        int iconRes = resolveServiceIcon(componentName);
        try {
            statusBarManager.requestAddTileService(
                    componentName,
                    tileLabel,
                    Icon.createWithResource(this, iconRes),
                    getMainExecutor(),
                    resultCode -> {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (resultCode == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED) {
                            Toast.makeText(this, R.string.tile_added_success, Toast.LENGTH_SHORT).show();
                        } else if (resultCode == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                            Toast.makeText(this, R.string.tile_already_added, Toast.LENGTH_SHORT).show();
                        } else if (resultCode != StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED) {
                            Toast.makeText(this, getString(R.string.tile_add_manual_hint, tileLabel), Toast.LENGTH_LONG).show();
                        }
                        hideAddTileBanner();
                    }
            );
        } catch (Exception e) {
            Log.w(TAG, "requestAddTileService failed for " + serviceClass.getSimpleName(), e);
            Toast.makeText(this, getString(R.string.tile_add_manual_hint, tileLabel), Toast.LENGTH_LONG).show();
            hideAddTileBanner();
        }
    }

    private int resolveServiceIcon(@NonNull ComponentName componentName) {
        try {
            ServiceInfo info = getPackageManager().getServiceInfo(componentName, 0);
            if (info != null && info.icon != 0) {
                return info.icon;
            }
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        return R.mipmap.ic_launcher;
    }
}
