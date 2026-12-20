package com.flxholle.quicktiles.ui

import com.flxholle.quicktiles.R
import com.flxholle.quicktiles.accessibility_tiles.LockScreenTileService
import com.flxholle.quicktiles.accessibility_tiles.PowerDialogTileService
import com.flxholle.quicktiles.accessibility_tiles.ScreenshotTileService
import com.flxholle.quicktiles.accessibility_tiles.ToggleSplitScreenTileService
import com.flxholle.quicktiles.intent_tiles.BatteryTileService
import com.flxholle.quicktiles.intent_tiles.InputMethodPickerTileService
import com.flxholle.quicktiles.intent_tiles.MakeCallTileService
import com.flxholle.quicktiles.intent_tiles.NewAlarmTileService
import com.flxholle.quicktiles.intent_tiles.NewCalendarEventTileService
import com.flxholle.quicktiles.intent_tiles.NewTimerTileService
import com.flxholle.quicktiles.intent_tiles.NextSongTileService
import com.flxholle.quicktiles.intent_tiles.OpenAboutPhoneTileService
import com.flxholle.quicktiles.intent_tiles.OpenAppEightTileService
import com.flxholle.quicktiles.intent_tiles.OpenAppFiveTileService
import com.flxholle.quicktiles.intent_tiles.OpenAppFourTileService
import com.flxholle.quicktiles.intent_tiles.OpenAppNineTileService
import com.flxholle.quicktiles.intent_tiles.OpenAppOneTileService
import com.flxholle.quicktiles.intent_tiles.OpenAppSevenTileService
import com.flxholle.quicktiles.intent_tiles.OpenAppSixTileService
import com.flxholle.quicktiles.intent_tiles.OpenAppTenTileService
import com.flxholle.quicktiles.intent_tiles.OpenAppThreeTileService
import com.flxholle.quicktiles.intent_tiles.OpenAppTwoTileService
import com.flxholle.quicktiles.intent_tiles.OpenCalculatorTileService
import com.flxholle.quicktiles.intent_tiles.OpenCastTileService
import com.flxholle.quicktiles.intent_tiles.OpenConnectedDevicesTileService
import com.flxholle.quicktiles.intent_tiles.OpenDataUsageTileService
import com.flxholle.quicktiles.intent_tiles.OpenDeveloperOptionsTileService
import com.flxholle.quicktiles.intent_tiles.OpenDisplayTileService
import com.flxholle.quicktiles.intent_tiles.OpenFilesTileService
import com.flxholle.quicktiles.intent_tiles.OpenHomeTileService
import com.flxholle.quicktiles.intent_tiles.OpenLocaleTileService
import com.flxholle.quicktiles.intent_tiles.OpenNotificationLogTileService
import com.flxholle.quicktiles.intent_tiles.OpenPrivacyTileService
import com.flxholle.quicktiles.intent_tiles.OpenSettingsSearchTileService
import com.flxholle.quicktiles.intent_tiles.OpenUserDictionaryTileService
import com.flxholle.quicktiles.intent_tiles.OpenVolumePanelTileService
import com.flxholle.quicktiles.intent_tiles.OpenVpnTileService
import com.flxholle.quicktiles.intent_tiles.PlayPauseTileService
import com.flxholle.quicktiles.intent_tiles.PreviousSongTileService
import com.flxholle.quicktiles.intent_tiles.RecordVideoTileService
import com.flxholle.quicktiles.intent_tiles.TakePhotoTileService
import com.flxholle.quicktiles.tiles.AdaptiveBrightnessTileService
import com.flxholle.quicktiles.tiles.AlwaysOnDisplayTileService
import com.flxholle.quicktiles.tiles.AnimatorDurationTileService
import com.flxholle.quicktiles.tiles.BlackScreenTileService
import com.flxholle.quicktiles.tiles.BrightnessTileService
import com.flxholle.quicktiles.tiles.ColorInversionTileService
import com.flxholle.quicktiles.tiles.CounterThreeTileService
import com.flxholle.quicktiles.tiles.CounterTileService
import com.flxholle.quicktiles.tiles.CounterTwoTileService
import com.flxholle.quicktiles.tiles.DemoModeTileService
import com.flxholle.quicktiles.tiles.DoNotDisturbSwitchTileService
import com.flxholle.quicktiles.tiles.FinishActivitiesTileService
import com.flxholle.quicktiles.tiles.FixRotationTileService
import com.flxholle.quicktiles.tiles.GrayscaleTileService
import com.flxholle.quicktiles.tiles.HeadsUpTileService
import com.flxholle.quicktiles.tiles.KeepScreenOnTileService
import com.flxholle.quicktiles.tiles.MediaVolumeTileService
import com.flxholle.quicktiles.tiles.RingVibrateTileService
import com.flxholle.quicktiles.tiles.RingerModeCycleTileService
import com.flxholle.quicktiles.tiles.RotationSwitchTileService
import com.flxholle.quicktiles.tiles.ScreenTimeoutTileService
import com.flxholle.quicktiles.tiles.ShowTapsTileService
import com.flxholle.quicktiles.tiles.SilenceLoudSwitchTileService
import com.flxholle.quicktiles.tiles.ToggleAnimationTileService
import com.flxholle.quicktiles.tiles.UsbDebuggingTileService
import com.flxholle.quicktiles.tiles.VibrateCallsTileService
import com.flxholle.quicktiles.tiles.WirelessUsbDebuggingTileService
import com.flxholle.quicktiles.utils.SharedPreferencesUtil

/**
 * Single source of truth for all 68 QuickTiles entries displayed in the 2.5D dashboard.
 */
object TileCatalog {
    enum class Category(val labelRes: Int) {
        ALL(R.string.cat_all),
        UTILITIES(R.string.system_utilities),
        MEDIA(R.string.media_control),
        APPS(R.string.open_apps),
        SETTINGS(R.string.open_settings),
        MISC(R.string.miscellaneous),
        DEV(R.string.development),
    }

    enum class PermissionKind {
        NONE,
        MODIFY_SYSTEM_SETTINGS,
        NOTIFICATION_POLICY,
        ACCESSIBILITY,
        OVERLAY,
        SECURE_SETTINGS,
        SECURE_SETTINGS_AND_DUMP,
        SECURE_SETTINGS_AND_MODIFY,
        ROOT,
    }

    enum class CompanionKind {
        NONE,
        TIMEOUT_PRESETS,
        BRIGHTNESS_PRESETS,
        KEEP_SCREEN_ON_MODE,
        SCREENSHOT_DELAY,
        CUSTOM_APP,
        COUNTER,
    }

    data class TileEntry(
        val key: String,
        val serviceClass: Class<*>,
        val category: Category,
        val titleRes: Int,
        val iconRes: Int,
        val permission: PermissionKind = PermissionKind.NONE,
        val companion: CompanionKind = CompanionKind.NONE,
        val customAppPrefKey: String? = null,
        val customAppSlot: Int = 0,
        val counterSlot: Int = 0,
        val featuredRank: Int = Int.MAX_VALUE,
    )

    val allTiles: List<TileEntry> = listOf(
        // Featured 8 matching Style A (2.5D) flagship homepage grid order
        TileEntry("screen_timeout", ScreenTimeoutTileService::class.java, Category.UTILITIES, R.string.screen_timeout, R.drawable.ic_screen_infinity, PermissionKind.MODIFY_SYSTEM_SETTINGS, CompanionKind.TIMEOUT_PRESETS, featuredRank = 1),
        TileEntry("take_screenshot", ScreenshotTileService::class.java, Category.UTILITIES, R.string.screenshot, R.drawable.ic_screenshot, PermissionKind.ACCESSIBILITY, CompanionKind.SCREENSHOT_DELAY, featuredRank = 2),
        TileEntry("black_screen", BlackScreenTileService::class.java, Category.UTILITIES, R.string.black_screen, R.drawable.ic_black_screen, PermissionKind.OVERLAY, featuredRank = 3),
        TileEntry("open_volume_panel", OpenVolumePanelTileService::class.java, Category.MEDIA, R.string.open_volume_panel, R.drawable.ic_volume_up, featuredRank = 4),
        TileEntry("ringer_mode_cycle", RingerModeCycleTileService::class.java, Category.UTILITIES, R.string.ringer_mode_cycle, R.drawable.ic_ring_volume, PermissionKind.NOTIFICATION_POLICY, featuredRank = 5),
        TileEntry("input_method_picker", InputMethodPickerTileService::class.java, Category.SETTINGS, R.string.input_method_picker, R.drawable.ic_keyboard, featuredRank = 6),
        TileEntry("color_inversion", ColorInversionTileService::class.java, Category.UTILITIES, R.string.color_inversion, R.drawable.ic_invert_colors, PermissionKind.SECURE_SETTINGS, featuredRank = 7),
        TileEntry("counter", CounterTileService::class.java, Category.MISC, R.string.counter, R.drawable.ic_exposure_plus_1, companion = CompanionKind.COUNTER, counterSlot = 1, featuredRank = 8),

        // Media
        TileEntry("play_pause", PlayPauseTileService::class.java, Category.MEDIA, R.string.play_pause, R.drawable.ic_play_pause),
        TileEntry("next_song", NextSongTileService::class.java, Category.MEDIA, R.string.next_song, R.drawable.ic_skip_next),
        TileEntry("previous_song", PreviousSongTileService::class.java, Category.MEDIA, R.string.previous_song, R.drawable.ic_skip_previous),
        TileEntry("media_volume", MediaVolumeTileService::class.java, Category.MEDIA, R.string.media_volume, R.drawable.ic_music_video),

        // Utilities
        TileEntry("keep_screen_on", KeepScreenOnTileService::class.java, Category.UTILITIES, R.string.keep_screen_on, R.drawable.ic_keep_screen_on_enabled, PermissionKind.SECURE_SETTINGS_AND_MODIFY, CompanionKind.KEEP_SCREEN_ON_MODE),
        TileEntry("ring_vibrate", RingVibrateTileService::class.java, Category.UTILITIES, R.string.ring_vibrate, R.drawable.ic_ring_volume),
        TileEntry("switch_states", DoNotDisturbSwitchTileService::class.java, Category.UTILITIES, R.string.switch_volume_modes, R.drawable.ic_ring_volume, PermissionKind.NOTIFICATION_POLICY),
        TileEntry("switch_silence_loud", SilenceLoudSwitchTileService::class.java, Category.UTILITIES, R.string.switch_silence_loud, R.drawable.ic_ring_volume, PermissionKind.NOTIFICATION_POLICY),
        TileEntry("adjust_brightness", BrightnessTileService::class.java, Category.UTILITIES, R.string.adjust_brightness, R.drawable.ic_brightness_high, PermissionKind.MODIFY_SYSTEM_SETTINGS, CompanionKind.BRIGHTNESS_PRESETS),
        TileEntry("adaptive_brightness", AdaptiveBrightnessTileService::class.java, Category.UTILITIES, R.string.adaptive_brightness, R.drawable.ic_brightness_auto, PermissionKind.MODIFY_SYSTEM_SETTINGS),
        TileEntry("grayscale", GrayscaleTileService::class.java, Category.UTILITIES, R.string.grayscale, R.drawable.ic_grayscale, PermissionKind.SECURE_SETTINGS),
        TileEntry("always_on_display", AlwaysOnDisplayTileService::class.java, Category.UTILITIES, R.string.always_on_display, R.drawable.ic_aod, PermissionKind.SECURE_SETTINGS),
        TileEntry("force_rotation", RotationSwitchTileService::class.java, Category.UTILITIES, R.string.force_rotation, R.drawable.ic_screen_lock_rotation, PermissionKind.SECURE_SETTINGS),
        TileEntry("fix_rotation", FixRotationTileService::class.java, Category.UTILITIES, R.string.fix_rotation, R.drawable.ic_screen_lock_rotation, PermissionKind.SECURE_SETTINGS),
        TileEntry("lock_screen", LockScreenTileService::class.java, Category.UTILITIES, R.string.lock_screen, R.drawable.ic_lock_screen, PermissionKind.ACCESSIBILITY),
        TileEntry("toggle_split_screen", ToggleSplitScreenTileService::class.java, Category.UTILITIES, R.string.split_screen, R.drawable.ic_split_screen, PermissionKind.ACCESSIBILITY),
        TileEntry("vibrate_calls", VibrateCallsTileService::class.java, Category.UTILITIES, R.string.vibrate_on_calls, R.drawable.ic_vibration, PermissionKind.MODIFY_SYSTEM_SETTINGS),
        TileEntry("power_dialog", PowerDialogTileService::class.java, Category.UTILITIES, R.string.power_menu, R.drawable.ic_power_dialog, PermissionKind.ACCESSIBILITY),
        TileEntry("battery", BatteryTileService::class.java, Category.UTILITIES, R.string.battery, R.drawable.ic_battery_full),
        TileEntry("heads_up", HeadsUpTileService::class.java, Category.UTILITIES, R.string.heads_up, R.drawable.ic_heads_up, PermissionKind.SECURE_SETTINGS),

        // Open Apps (including 10 customizable slots)
        TileEntry("new_alarm", NewAlarmTileService::class.java, Category.APPS, R.string.new_alarm, R.drawable.ic_alarm_add),
        TileEntry("new_timer", NewTimerTileService::class.java, Category.APPS, R.string.new_timer, R.drawable.ic_timer),
        TileEntry("new_event", NewCalendarEventTileService::class.java, Category.APPS, R.string.new_event, R.drawable.ic_event),
        TileEntry("make_call", MakeCallTileService::class.java, Category.APPS, R.string.make_call, R.drawable.ic_call),
        TileEntry("take_photo", TakePhotoTileService::class.java, Category.APPS, R.string.take_photo, R.drawable.ic_photo_camera),
        TileEntry("record_video", RecordVideoTileService::class.java, Category.APPS, R.string.record_video, R.drawable.ic_videocam),
        TileEntry("open_calculator", OpenCalculatorTileService::class.java, Category.APPS, R.string.open_calculator, R.drawable.ic_grid_on),
        TileEntry("open_files", OpenFilesTileService::class.java, Category.APPS, R.string.open_files, R.drawable.ic_folder),
        TileEntry("custom_app_one", OpenAppOneTileService::class.java, Category.APPS, R.string.custom_app, R.drawable.ic_open_in_new, companion = CompanionKind.CUSTOM_APP, customAppPrefKey = SharedPreferencesUtil.CUSTOM_PACKAGE_ONE, customAppSlot = 1),
        TileEntry("custom_app_two", OpenAppTwoTileService::class.java, Category.APPS, R.string.custom_app, R.drawable.ic_open_in_new, companion = CompanionKind.CUSTOM_APP, customAppPrefKey = SharedPreferencesUtil.CUSTOM_PACKAGE_TWO, customAppSlot = 2),
        TileEntry("custom_app_three", OpenAppThreeTileService::class.java, Category.APPS, R.string.custom_app, R.drawable.ic_open_in_new, companion = CompanionKind.CUSTOM_APP, customAppPrefKey = SharedPreferencesUtil.CUSTOM_PACKAGE_THREE, customAppSlot = 3),
        TileEntry("custom_app_four", OpenAppFourTileService::class.java, Category.APPS, R.string.custom_app, R.drawable.ic_open_in_new, companion = CompanionKind.CUSTOM_APP, customAppPrefKey = SharedPreferencesUtil.CUSTOM_PACKAGE_FOUR, customAppSlot = 4),
        TileEntry("custom_app_five", OpenAppFiveTileService::class.java, Category.APPS, R.string.custom_app, R.drawable.ic_open_in_new, companion = CompanionKind.CUSTOM_APP, customAppPrefKey = SharedPreferencesUtil.CUSTOM_PACKAGE_FIVE, customAppSlot = 5),
        TileEntry("custom_app_six", OpenAppSixTileService::class.java, Category.APPS, R.string.custom_app, R.drawable.ic_open_in_new, companion = CompanionKind.CUSTOM_APP, customAppPrefKey = SharedPreferencesUtil.CUSTOM_PACKAGE_SIX, customAppSlot = 6),
        TileEntry("custom_app_seven", OpenAppSevenTileService::class.java, Category.APPS, R.string.custom_app, R.drawable.ic_open_in_new, companion = CompanionKind.CUSTOM_APP, customAppPrefKey = SharedPreferencesUtil.CUSTOM_PACKAGE_SEVEN, customAppSlot = 7),
        TileEntry("custom_app_eight", OpenAppEightTileService::class.java, Category.APPS, R.string.custom_app, R.drawable.ic_open_in_new, companion = CompanionKind.CUSTOM_APP, customAppPrefKey = SharedPreferencesUtil.CUSTOM_PACKAGE_EIGHT, customAppSlot = 8),
        TileEntry("custom_app_nine", OpenAppNineTileService::class.java, Category.APPS, R.string.custom_app, R.drawable.ic_open_in_new, companion = CompanionKind.CUSTOM_APP, customAppPrefKey = SharedPreferencesUtil.CUSTOM_PACKAGE_NINE, customAppSlot = 9),
        TileEntry("custom_app_ten", OpenAppTenTileService::class.java, Category.APPS, R.string.custom_app, R.drawable.ic_open_in_new, companion = CompanionKind.CUSTOM_APP, customAppPrefKey = SharedPreferencesUtil.CUSTOM_PACKAGE_TEN, customAppSlot = 10),

        // Open Settings
        TileEntry("search_settings", OpenSettingsSearchTileService::class.java, Category.SETTINGS, R.string.search_settings, R.drawable.ic_search),
        TileEntry("open_language", OpenLocaleTileService::class.java, Category.SETTINGS, R.string.languages, R.drawable.ic_language),
        TileEntry("open_user_dictionary", OpenUserDictionaryTileService::class.java, Category.SETTINGS, R.string.personal_dictionary, R.drawable.ic_dictionary),
        TileEntry("open_privacy", OpenPrivacyTileService::class.java, Category.SETTINGS, R.string.privacy, R.drawable.ic_privacy),
        TileEntry("open_display", OpenDisplayTileService::class.java, Category.SETTINGS, R.string.display, R.drawable.ic_phonelink_setup),
        TileEntry("open_home", OpenHomeTileService::class.java, Category.SETTINGS, R.string.home_app, R.drawable.ic_home),
        TileEntry("notification_history", OpenNotificationLogTileService::class.java, Category.SETTINGS, R.string.notification_history, R.drawable.ic_history),
        TileEntry("vpn", OpenVpnTileService::class.java, Category.SETTINGS, R.string.vpn, R.drawable.ic_vpn_key),
        TileEntry("data_usage", OpenDataUsageTileService::class.java, Category.SETTINGS, R.string.data_usage, R.drawable.ic_data_usage),
        TileEntry("screen_cast", OpenCastTileService::class.java, Category.SETTINGS, R.string.screen_cast, R.drawable.ic_cast),
        TileEntry("connected_devices", OpenConnectedDevicesTileService::class.java, Category.SETTINGS, R.string.connected_devices, R.drawable.ic_devices_other),
        TileEntry("about_phone", OpenAboutPhoneTileService::class.java, Category.SETTINGS, R.string.about_phone, R.drawable.ic_perm_device_information),

        // Miscellaneous (counters 2 & 3)
        TileEntry("counter_two", CounterTwoTileService::class.java, Category.MISC, R.string.counter_two, R.drawable.ic_exposure_plus_1, companion = CompanionKind.COUNTER, counterSlot = 2),
        TileEntry("counter_three", CounterThreeTileService::class.java, Category.MISC, R.string.counter_three, R.drawable.ic_exposure_plus_1, companion = CompanionKind.COUNTER, counterSlot = 3),

        // Developer Tools
        TileEntry("usb_debugging", UsbDebuggingTileService::class.java, Category.DEV, R.string.usb_debugging, R.drawable.ic_usb_debugging_enabled, PermissionKind.SECURE_SETTINGS),
        TileEntry("usb_wifi_debugging", WirelessUsbDebuggingTileService::class.java, Category.DEV, R.string.wireless_usb_debugging, R.drawable.ic_usb_debugging_enabled, PermissionKind.ROOT),
        TileEntry("demo_mode", DemoModeTileService::class.java, Category.DEV, R.string.demo_mode, R.drawable.ic_demo_mode_enabled, PermissionKind.SECURE_SETTINGS_AND_DUMP),
        TileEntry("developer_options", OpenDeveloperOptionsTileService::class.java, Category.DEV, R.string.developer_options, R.drawable.ic_developer_mode),
        TileEntry("show_taps", ShowTapsTileService::class.java, Category.DEV, R.string.show_taps, R.drawable.ic_show_taps_enabled, PermissionKind.SECURE_SETTINGS),
        TileEntry("animator_duration", AnimatorDurationTileService::class.java, Category.DEV, R.string.animator_duration, R.drawable.ic_animator_duration_enabled, PermissionKind.SECURE_SETTINGS),
        TileEntry("disable_all_animations", ToggleAnimationTileService::class.java, Category.DEV, R.string.disable_all_animations, R.drawable.ic_animation_on, PermissionKind.SECURE_SETTINGS),
        TileEntry("finish_activities", FinishActivitiesTileService::class.java, Category.DEV, R.string.finish_activities, R.drawable.ic_finish_activities_enabled, PermissionKind.SECURE_SETTINGS),
    )

    val byKey: Map<String, TileEntry> = allTiles.associateBy { it.key }
}
