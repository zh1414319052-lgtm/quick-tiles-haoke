package com.flxholle.quicktiles.intent_tiles;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import androidx.annotation.Nullable;

import com.flxholle.quicktiles.abstract_tiles.IntentTileService;

import java.util.List;
import java.util.Locale;

public class OpenCalculatorTileService extends IntentTileService {
    private static final String[] KNOWN_CALCULATOR_PACKAGES = {
            "com.google.android.calculator",
            "com.android.calculator2",
            "com.coloros.calculator",
            "com.oneplus.calculator",
            "com.miui.calculator",
            "com.sec.android.app.popupcalculator",
            "com.huawei.calculator",
            "com.hihonor.calculator",
            "com.vivo.calculator",
            "com.bbk.calculator",
            "com.asus.calculator",
            "com.transsion.calculator",
            "com.meizu.flyme.calculator",
            "com.darkempire78.opencalculator",
            "com.simplemobiletools.calculator",
            "org.fossify.calculator"
    };

    @Nullable
    @Override
    public Intent createIntent() {
        PackageManager pm = getPackageManager();
        Intent standard = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR);
        if (standard.resolveActivity(pm) != null) {
            return standard;
        }

        for (String pkg : KNOWN_CALCULATOR_PACKAGES) {
            Intent launch = pm.getLaunchIntentForPackage(pkg);
            if (launch != null) {
                return launch;
            }
        }

        Intent launcher = new Intent(Intent.ACTION_MAIN);
        launcher.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(launcher, 0);
        for (ResolveInfo info : apps) {
            if (info.activityInfo == null || info.activityInfo.packageName == null) {
                continue;
            }
            String pkg = info.activityInfo.packageName.toLowerCase(Locale.ROOT);
            if (pkg.endsWith(".calculator") || pkg.endsWith(".calculator2") || pkg.contains("calculator")) {
                Intent launch = pm.getLaunchIntentForPackage(info.activityInfo.packageName);
                if (launch != null) {
                    return launch;
                }
            }
        }
        return standard;
    }
}
