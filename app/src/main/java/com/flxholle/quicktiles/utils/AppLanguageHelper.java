package com.flxholle.quicktiles.utils;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.LocaleList;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Resolves the app display language strictly from the FIRST item in the system preferred
 * language list:
 * - language subtag == "zh" (including zh-CN, zh-SG, zh-Hans, zh-Hant, zh-TW, zh-HK, zh-MO) -> Simplified Chinese
 * - "en" or any non-"zh" language, or empty/unavailable -> English
 *
 * Secondary fallback entries in the system locale list are never consulted.
 * Configuration overrides leave uiMode/fontScale/densityDpi untouched (0) so Android DayNight
 * dark/light theme and display scaling inherit dynamically from the system.
 */
public final class AppLanguageHelper {

    private AppLanguageHelper() {
    }

    @Nullable
    public static Locale getSystemPrimaryLocale() {
        Resources sysRes = Resources.getSystem();
        if (sysRes == null) {
            return null;
        }
        Configuration sysConfig = sysRes.getConfiguration();
        if (sysConfig == null) {
            return null;
        }
        LocaleList list = sysConfig.getLocales();
        if (list != null && !list.isEmpty()) {
            return list.get(0);
        }
        return null;
    }

    @NonNull
    public static Locale resolveTargetLocale(@Nullable List<Locale> preferredLocales) {
        if (preferredLocales == null || preferredLocales.isEmpty()) {
            return Locale.ENGLISH;
        }
        return resolveTargetLocale(preferredLocales.get(0));
    }

    @NonNull
    public static Locale resolveTargetLocale(@Nullable Locale primaryLocale) {
        if (primaryLocale == null) {
            return Locale.ENGLISH;
        }
        String languageTag = primaryLocale.toLanguageTag();
        String lang = primaryLocale.getLanguage();
        String candidate = (lang != null && !lang.trim().isEmpty()) ? lang : languageTag;
        if (candidate == null) {
            return Locale.ENGLISH;
        }
        String normalized = candidate.trim().toLowerCase(Locale.ROOT).replace('_', '-');
        int sep = normalized.indexOf('-');
        if (sep > 0) {
            normalized = normalized.substring(0, sep);
        }
        if ("zh".equals(normalized)) {
            return Locale.SIMPLIFIED_CHINESE;
        }
        return Locale.ENGLISH;
    }

    @NonNull
    public static Locale resolveSystemTargetLocale() {
        Locale primary = getSystemPrimaryLocale();
        return resolveTargetLocale(primary != null ? Collections.singletonList(primary) : Collections.emptyList());
    }

    public static boolean isChinesePrimary() {
        return "zh".equals(resolveSystemTargetLocale().getLanguage());
    }

    @NonNull
    public static Context wrap(@NonNull Context base) {
        Locale target = resolveSystemTargetLocale();
        Configuration override = new Configuration();
        override.setLocales(new LocaleList(target));
        override.setLayoutDirection(target);
        return base.createConfigurationContext(override);
    }

    public static void applyToDefaultLocale() {
        Locale target = resolveSystemTargetLocale();
        if (!target.equals(Locale.getDefault())) {
            Locale.setDefault(target);
        }
    }

    /**
     * Lightweight per-service cache for localized Resources, avoiding modifying a Service's
     * base Context token/display while still tracking live locale, uiMode, fontScale, and DPI changes.
     */
    public static final class LocalizedResourcesCache {
        private String lastKey;
        private Resources cachedResources;

        @NonNull
        public synchronized Resources get(@NonNull Context baseContext, @NonNull Resources fallbackResources) {
            Locale target = resolveSystemTargetLocale();
            Configuration baseCfg = fallbackResources.getConfiguration();
            String key = target.toLanguageTag()
                    + "|" + (baseCfg.uiMode & Configuration.UI_MODE_NIGHT_MASK)
                    + "|" + baseCfg.densityDpi
                    + "|" + baseCfg.fontScale;
            if (cachedResources != null && key.equals(lastKey)) {
                return cachedResources;
            }
            Configuration override = new Configuration(baseCfg);
            override.setLocales(new LocaleList(target));
            override.setLayoutDirection(target);
            Context localized = baseContext.createConfigurationContext(override);
            cachedResources = localized.getResources();
            lastKey = key;
            return cachedResources;
        }
    }
}
