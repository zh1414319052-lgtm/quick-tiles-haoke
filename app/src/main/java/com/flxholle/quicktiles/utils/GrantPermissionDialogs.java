package com.flxholle.quicktiles.utils;

import android.Manifest;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.Dialog;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.accessibility.AccessibilityManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.view.ContextThemeWrapper;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;

import com.flxholle.quicktiles.R;
import com.flxholle.quicktiles.shizuku.ShizukuHelper;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class GrantPermissionDialogs {
    private static final String TAG = "GrantPermissionDialogs";
    private static final String WRITE_SECURE_SETTINGS = Manifest.permission.WRITE_SECURE_SETTINGS;
    private static final String DUMP = Manifest.permission.DUMP;
    private static final long SU_TIMEOUT_SECONDS = 10L;

    public static final ExecutorService IO_EXECUTOR = Executors.newCachedThreadPool();
    public static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    public interface BooleanCallback {
        void onResult(boolean result);
    }

    public static void runOnIo(@NonNull Runnable task) {
        IO_EXECUTOR.execute(task);
    }

    public static void runAsync(@NonNull Callable<Boolean> task, @NonNull BooleanCallback callback) {
        IO_EXECUTOR.execute(() -> {
            boolean result = false;
            try {
                Boolean value = task.call();
                result = value != null && value;
            } catch (Exception e) {
                Log.e(TAG, "Async task failed", e);
            }
            final boolean finalResult = result;
            MAIN_HANDLER.post(() -> callback.onResult(finalResult));
        });
    }

    public static void checkRootPermissionAsync(@NonNull BooleanCallback callback) {
        runAsync(GrantPermissionDialogs::hasRootPermission, callback);
    }

    private static void startSettingsSafely(@NonNull Context context, @NonNull Intent intent) {
        if (!(context instanceof Activity)) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        try {
            context.startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "Failed to open settings screen", e);
            Toast.makeText(context.getApplicationContext(), R.string.an_error_occurred, Toast.LENGTH_LONG).show();
        }
    }

    private static int dpToPx(@NonNull Context context, int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, context.getResources().getDisplayMetrics()
        ));
    }

    public static Dialog getModifySystemSettingsDialog(final Context context) {
        return new AlertDialog.Builder(new ContextThemeWrapper(context, R.style.myDialog))
                .setCancelable(true)
                .setTitle(R.string.permission_required)
                .setMessage(R.string.permission_modify_system_settings_description)
                .setNegativeButton(R.string.cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.settings, (dialog, which) ->
                        startSettingsSafely(context, new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
                                .setData(Uri.parse("package:" + context.getPackageName()))))
                .create();
    }

    public static boolean hasModifySystemSettingsPermission(Context context) {
        return Settings.System.canWrite(context);
    }

    public static boolean hasOverlayPermission(@NonNull Context context) {
        return Settings.canDrawOverlays(context);
    }

    public static Dialog getOverlayPermissionDialog(final Context context) {
        return new AlertDialog.Builder(new ContextThemeWrapper(context, R.style.myDialog))
                .setCancelable(true)
                .setTitle(R.string.permission_required)
                .setMessage(R.string.permission_overlay_description)
                .setNegativeButton(R.string.cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.settings, (dialog, which) ->
                        startSettingsSafely(context, new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                                .setData(Uri.parse("package:" + context.getPackageName()))))
                .create();
    }

    private static Dialog getSystemPermissionDialog(
            final String adbCommand,
            final String rootCommand,
            final String[] permissions,
            final Context context,
            @Nullable final Runnable onGranted
    ) {
        final Context appContext = context.getApplicationContext();
        final Context themed = new ContextThemeWrapper(context, R.style.myDialog);
        final String rootSuccessMsg = context.getString(R.string.root_success);
        final String rootFailureMsg = context.getString(R.string.root_failure);
        final String shizukuSuccessMsg = context.getString(R.string.shizuku_grant_success);
        final String shizukuFailureMsg = context.getString(R.string.shizuku_grant_failure);
        final String shizukuNotRunningMsg = context.getString(R.string.shizuku_not_running);
        final String copiedMsg = context.getString(R.string.copy_success);

        int padH = dpToPx(themed, 24);
        int padTop = dpToPx(themed, 12);
        int gap = dpToPx(themed, 8);

        ScrollView scrollView = new ScrollView(themed);
        LinearLayout container = new LinearLayout(themed);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(padH, padTop, padH, dpToPx(themed, 4));
        scrollView.addView(container);

        TextView messageView = new TextView(themed);
        messageView.setText(context.getString(R.string.permission_required_description, adbCommand));
        messageView.setTextIsSelectable(true);
        messageView.setTextSize(13.5f);
        messageView.setLineSpacing(dpToPx(themed, 3), 1f);
        messageView.setTextColor(ContextCompat.getColor(themed, R.color.text_secondary));
        messageView.setBackgroundResource(R.drawable.bg_25d_search_trough);
        int boxPad = dpToPx(themed, 12);
        messageView.setPadding(boxPad, boxPad, boxPad, boxPad);
        container.addView(messageView);

        LinearLayout actionRow = new LinearLayout(themed);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        rowParams.topMargin = dpToPx(themed, 12);
        actionRow.setLayoutParams(rowParams);

        AppCompatButton shizukuButton = new AppCompatButton(themed);
        shizukuButton.setText(R.string.shizuku_grant);
        shizukuButton.setAllCaps(false);
        shizukuButton.setStateListAnimator(null);
        shizukuButton.setBackgroundResource(R.drawable.bg_25d_dialog_btn_primary);
        shizukuButton.setTextColor(ContextCompat.getColor(themed, R.color.text_on_cobalt));
        shizukuButton.setTypeface(shizukuButton.getTypeface(), Typeface.BOLD);
        shizukuButton.setTextSize(13f);
        shizukuButton.setMinHeight(0);
        shizukuButton.setMinimumHeight(0);
        LinearLayout.LayoutParams leftBtnParams = new LinearLayout.LayoutParams(
                0, dpToPx(themed, 40), 1f
        );
        leftBtnParams.setMarginEnd(gap / 2);
        shizukuButton.setLayoutParams(leftBtnParams);

        AppCompatButton rootButton = new AppCompatButton(themed);
        rootButton.setText(R.string.root);
        rootButton.setAllCaps(false);
        rootButton.setStateListAnimator(null);
        rootButton.setBackgroundResource(R.drawable.bg_25d_dialog_btn_secondary);
        rootButton.setTextColor(ContextCompat.getColor(themed, R.color.text_primary));
        rootButton.setTypeface(rootButton.getTypeface(), Typeface.BOLD);
        rootButton.setTextSize(13f);
        rootButton.setMinHeight(0);
        rootButton.setMinimumHeight(0);
        LinearLayout.LayoutParams rightBtnParams = new LinearLayout.LayoutParams(
                0, dpToPx(themed, 40), 1f
        );
        rightBtnParams.setMarginStart(gap / 2);
        rootButton.setLayoutParams(rightBtnParams);

        actionRow.addView(shizukuButton);
        actionRow.addView(rootButton);
        container.addView(actionRow);

        final AlertDialog dialog = new AlertDialog.Builder(themed)
                .setCancelable(true)
                .setTitle(R.string.permission_required)
                .setView(scrollView)
                .setNegativeButton(R.string.ok, null)
                .setPositiveButton(R.string.copy_text, (d, which) -> {
                    ClipboardManager manager = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (manager != null) {
                        ClipData clipData = ClipData.newPlainText(adbCommand, adbCommand);
                        manager.setPrimaryClip(clipData);
                        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
                            Toast.makeText(appContext, copiedMsg, Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .create();

        shizukuButton.setOnClickListener(v -> {
            shizukuButton.setEnabled(false);
            rootButton.setEnabled(false);
            ShizukuHelper.grantPermissions(context, permissions, (success, notRunning) -> {
                shizukuButton.setEnabled(true);
                rootButton.setEnabled(true);
                if (success) {
                    Toast.makeText(appContext, shizukuSuccessMsg, Toast.LENGTH_SHORT).show();
                    if (dialog.isShowing()) {
                        dialog.dismiss();
                    }
                    if (onGranted != null) {
                        onGranted.run();
                    }
                } else {
                    Toast.makeText(
                            appContext,
                            notRunning ? shizukuNotRunningMsg : shizukuFailureMsg,
                            Toast.LENGTH_LONG
                    ).show();
                }
            });
        });

        rootButton.setOnClickListener(v -> {
            shizukuButton.setEnabled(false);
            rootButton.setEnabled(false);
            runAsync(() -> executeRootCommand(rootCommand), ok -> {
                shizukuButton.setEnabled(true);
                rootButton.setEnabled(true);
                Toast.makeText(appContext, ok ? rootSuccessMsg : rootFailureMsg, Toast.LENGTH_SHORT).show();
                if (ok) {
                    if (dialog.isShowing()) {
                        dialog.dismiss();
                    }
                    if (onGranted != null) {
                        onGranted.run();
                    }
                }
            });
        });

        return dialog;
    }

    private static Dialog getSystemPermissionDialog(final Context context, @Nullable final Runnable onGranted, final String... permission) {
        String packageName = context.getPackageName();
        StringBuilder adbCommand = new StringBuilder("adb shell pm grant ").append(packageName).append(" ").append(permission[0]);
        StringBuilder rootCommand = new StringBuilder("pm grant ").append(packageName).append(" ").append(permission[0]);
        for (int i = 1; i < permission.length; i++) {
            adbCommand.append("\n")
                    .append("adb shell pm grant ").append(packageName).append(" ").append(permission[i]);
            rootCommand.append("\n")
                    .append("pm grant ").append(packageName).append(" ").append(permission[i]);
        }
        return getSystemPermissionDialog(adbCommand.toString(), rootCommand.toString(), permission, context, onGranted);
    }

    public static boolean waitForProcess(@NonNull Process process, long timeoutSeconds)
            throws InterruptedException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
        }
        long deadlineNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds);
        while (true) {
            try {
                process.exitValue();
                return true;
            } catch (IllegalThreadStateException running) {
                if (System.nanoTime() >= deadlineNanos) {
                    return false;
                }
                Thread.sleep(50L);
            }
        }
    }

    private static boolean executeRootCommand(@NonNull String command) {
        Process su = null;
        try {
            su = Runtime.getRuntime().exec("su");
            try (DataOutputStream os = new DataOutputStream(su.getOutputStream())) {
                os.writeBytes(command + "\n");
                os.writeBytes("exit\n");
                os.flush();
            }
            boolean finished = waitForProcess(su, SU_TIMEOUT_SECONDS);
            return finished && su.exitValue() == 0;
        } catch (Exception e) {
            Log.w(TAG, "Root command failed: " + e.getMessage());
            return false;
        } finally {
            if (su != null) {
                su.destroy();
            }
        }
    }

    private static boolean hasPermission(Context context, String permission) {
        return context.checkCallingOrSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean hasWriteSecureSettingsPermission(Context context) {
        return hasPermission(context, WRITE_SECURE_SETTINGS);
    }

    public static Dialog getWriteSecureSettingsDialog(final Context context) {
        return getWriteSecureSettingsDialog(context, null);
    }

    public static Dialog getWriteSecureSettingsDialog(final Context context, @Nullable final Runnable onGranted) {
        return getSystemPermissionDialog(context, onGranted, WRITE_SECURE_SETTINGS);
    }

    public static boolean hasDumpPermission(Context context) {
        return hasPermission(context, DUMP);
    }

    public static Dialog getDumpDialog(final Context context) {
        return getDumpDialog(context, null);
    }

    public static Dialog getDumpDialog(final Context context, @Nullable final Runnable onGranted) {
        return getSystemPermissionDialog(context, onGranted, DUMP);
    }

    public static Dialog getWriteSecureSettingsAndDumpDialog(final Context context) {
        return getWriteSecureSettingsAndDumpDialog(context, null);
    }

    public static Dialog getWriteSecureSettingsAndDumpDialog(final Context context, @Nullable final Runnable onGranted) {
        return getSystemPermissionDialog(context, onGranted, WRITE_SECURE_SETTINGS, DUMP);
    }

    public static boolean hasNotificationPolicyPermission(Context context) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.isNotificationPolicyAccessGranted();
    }

    public static Dialog getNotificationPolicyDialog(final Context context) {
        return new AlertDialog.Builder(new ContextThemeWrapper(context, R.style.myDialog))
                .setCancelable(true)
                .setTitle(R.string.permission_required)
                .setMessage(R.string.permission_notification_policy_description)
                .setNegativeButton(R.string.cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.settings, (dialog, which) ->
                        startSettingsSafely(context, new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)))
                .create();
    }

    public static boolean hasAccessibilityServicePermission(Context context) {
        return hasAccessibilityServicePermission(context, CustomAccessibilityService.class);
    }

    public static boolean hasAccessibilityServicePermission(Context context, Class<?> accessibilityServiceClass) {
        AccessibilityManager accessibilityManager = (AccessibilityManager) context.getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (accessibilityManager != null) {
            List<AccessibilityServiceInfo> list =
                    accessibilityManager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
            if (list != null) {
                for (AccessibilityServiceInfo enabledService : list) {
                    ResolveInfo resolveInfo = enabledService.getResolveInfo();
                    ServiceInfo enabledServiceInfo = resolveInfo != null ? resolveInfo.serviceInfo : null;
                    if (enabledServiceInfo != null
                            && context.getPackageName().equals(enabledServiceInfo.packageName)
                            && accessibilityServiceClass.getName().equals(enabledServiceInfo.name)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static Dialog getAccessibilityServiceDialog(final Context context) {
        return new AlertDialog.Builder(new ContextThemeWrapper(context, R.style.myDialog))
                .setCancelable(true)
                .setTitle(R.string.permission_required)
                .setMessage(context.getString(R.string.permission_accessibility_service_description, context.getString(R.string.app_name)))
                .setNegativeButton(R.string.cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.settings, (dialog, which) ->
                        startSettingsSafely(context, new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .create();
    }

    public static boolean hasRootPermission() {
        Process suProcess = null;
        try {
            suProcess = Runtime.getRuntime().exec("su");
            DataOutputStream os = new DataOutputStream(suProcess.getOutputStream());
            BufferedReader osBr = new BufferedReader(new InputStreamReader(suProcess.getInputStream()));

            os.writeBytes("id\n");
            os.writeBytes("exit\n");
            os.flush();

            String currUid = osBr.readLine();
            waitForProcess(suProcess, SU_TIMEOUT_SECONDS);
            return currUid != null && currUid.contains("uid=0");
        } catch (Exception e) {
            Log.d(TAG, "Root access unavailable [" + e.getClass().getSimpleName() + "]");
            return false;
        } finally {
            if (suProcess != null) {
                suProcess.destroy();
            }
        }
    }

    public static Dialog getRootPermissionDialog(final Context context) {
        return getRootPermissionDialog(context, null);
    }

    public static Dialog getRootPermissionDialog(final Context context, @Nullable Runnable onGranted) {
        final Context appContext = context.getApplicationContext();
        final String failureMsg = context.getString(R.string.root_failure);
        final String successMsg = context.getString(R.string.root_success);
        return new AlertDialog.Builder(new ContextThemeWrapper(context, R.style.myDialog))
                .setCancelable(true)
                .setTitle(R.string.permission_required)
                .setMessage(context.getString(R.string.permission_root_description))
                .setNegativeButton(R.string.ok, null)
                .setPositiveButton(R.string.root, (dialog, which) ->
                        checkRootPermissionAsync(granted -> {
                            if (granted) {
                                Toast.makeText(appContext, successMsg, Toast.LENGTH_SHORT).show();
                                if (onGranted != null) {
                                    onGranted.run();
                                }
                            } else {
                                Toast.makeText(appContext, failureMsg, Toast.LENGTH_SHORT).show();
                            }
                        }))
                .create();
    }
}
