package com.flxholle.quicktiles.utils;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.flxholle.quicktiles.R;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class CustomAppIcons {
    public static final String KEY_DEFAULT = "default";

    public static final class IconOption {
        public final String key;
        @DrawableRes
        public final int drawableRes;
        @StringRes
        public final int labelRes;

        public IconOption(@NonNull String key, @DrawableRes int drawableRes, @StringRes int labelRes) {
            this.key = key;
            this.drawableRes = drawableRes;
            this.labelRes = labelRes;
        }
    }

    private static final List<IconOption> OPTIONS = Collections.unmodifiableList(Arrays.asList(
            new IconOption(KEY_DEFAULT, R.drawable.ic_open_in_new, R.string.icon_default),
            new IconOption("scan", R.drawable.ic_custom_scan, R.string.icon_scan),
            new IconOption("pay", R.drawable.ic_custom_wallet, R.string.icon_pay),
            new IconOption("chat", R.drawable.ic_custom_chat, R.string.icon_chat),
            new IconOption("music", R.drawable.ic_music_video, R.string.icon_music),
            new IconOption("camera", R.drawable.ic_photo_camera, R.string.icon_camera),
            new IconOption("note", R.drawable.ic_custom_note, R.string.icon_note),
            new IconOption("browser", R.drawable.ic_language, R.string.icon_browser),
            new IconOption("map", R.drawable.ic_custom_map, R.string.icon_map),
            new IconOption("star", R.drawable.ic_custom_star, R.string.icon_star),
            new IconOption("ai", R.drawable.ic_custom_sparkle, R.string.icon_ai),
            new IconOption("app", R.drawable.ic_custom_apps, R.string.icon_app)
    ));

    private CustomAppIcons() {
    }

    @NonNull
    public static List<IconOption> getOptions() {
        return OPTIONS;
    }

    public static boolean isValidKey(@Nullable String key) {
        if (key == null) return false;
        for (IconOption opt : OPTIONS) {
            if (opt.key.equals(key)) {
                return true;
            }
        }
        return false;
    }

    @DrawableRes
    public static int resolveDrawable(@Nullable String key) {
        if (key != null) {
            for (IconOption opt : OPTIONS) {
                if (opt.key.equals(key)) {
                    return opt.drawableRes;
                }
            }
        }
        return R.drawable.ic_open_in_new;
    }
}
