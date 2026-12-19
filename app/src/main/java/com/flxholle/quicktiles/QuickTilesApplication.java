package com.flxholle.quicktiles;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;

import androidx.annotation.NonNull;

import com.flxholle.quicktiles.utils.AppLanguageHelper;

public class QuickTilesApplication extends Application {

    @Override
    protected void attachBaseContext(Context base) {
        AppLanguageHelper.applyToDefaultLocale();
        super.attachBaseContext(base != null ? AppLanguageHelper.wrap(base) : null);
    }

    @Override
    public void onCreate() {
        AppLanguageHelper.applyToDefaultLocale();
        super.onCreate();
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        AppLanguageHelper.applyToDefaultLocale();
        super.onConfigurationChanged(newConfig);
    }
}
