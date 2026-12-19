package com.flxholle.quicktiles.utils;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.view.ContextThemeWrapper;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import com.flxholle.quicktiles.R;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class SelectApp {
    private static final ExecutorService APP_LOADER = Executors.newSingleThreadExecutor();
    private static final ExecutorService ICON_LOADER = Executors.newFixedThreadPool(2);
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Drawable> ICON_CACHE = new LruCache<>(64);

    public interface OnAppSelectedListener {
        void onAppSelected(@NonNull String packageName, @NonNull String label);
    }

    public static final class AppEntry {
        final String packageName;
        final String label;
        final String lowerLabel;

        AppEntry(String packageName, String label) {
            this.packageName = packageName;
            this.label = label;
            this.lowerLabel = label.toLowerCase(Locale.ROOT);
        }
    }

    private static List<AppEntry> loadLaunchableApps(@NonNull Context context) {
        PackageManager pm = context.getPackageManager();
        Intent launcherIntent = new Intent(Intent.ACTION_MAIN);
        launcherIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(launcherIntent, 0);

        Set<String> seenPackages = new HashSet<>();
        List<AppEntry> entries = new ArrayList<>(resolved.size());
        for (ResolveInfo info : resolved) {
            ActivityInfo ai = info.activityInfo;
            if (ai == null || ai.packageName == null || !seenPackages.add(ai.packageName)) {
                continue;
            }
            CharSequence rawLabel = info.loadLabel(pm);
            String label = !TextUtils.isEmpty(rawLabel) ? rawLabel.toString().trim() : ai.packageName;
            entries.add(new AppEntry(ai.packageName, label));
        }

        Collator collator = Collator.getInstance(Locale.getDefault());
        collator.setStrength(Collator.PRIMARY);
        entries.sort((a, b) -> {
            int cmp = collator.compare(a.label, b.label);
            return cmp != 0 ? cmp : a.packageName.compareToIgnoreCase(b.packageName);
        });
        return entries;
    }

    public static Dialog selectApps(
            @NonNull Context context,
            @NonNull String ignoredSaveKey,
            @NonNull String ignoredLabelKey,
            @NonNull OnAppSelectedListener listener
    ) {
        Context themedContext = new ContextThemeWrapper(context, R.style.myDialog);
        int padH = (int) context.getResources().getDimension(R.dimen.custom_app_padding);
        int padTop = (int) context.getResources().getDimension(R.dimen.custom_app_top);

        LinearLayout customView = new LinearLayout(themedContext);
        customView.setOrientation(LinearLayout.VERTICAL);
        customView.setPadding(padH, padTop / 2, padH, 0);

        TextView description = new TextView(themedContext);
        description.setText(context.getString(R.string.system_apps_are_excluded));
        description.setTextSize(13f);

        EditText searchInput = new EditText(themedContext);
        searchInput.setHint(context.getString(R.string.search_apps_hint));
        searchInput.setSingleLine(true);
        searchInput.setTextColor(ContextCompat.getColor(themedContext, R.color.text_primary));
        searchInput.setHintTextColor(ContextCompat.getColor(themedContext, R.color.text_secondary));
        searchInput.setBackgroundResource(R.drawable.bg_25d_search_trough);
        int inputPadH = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 14, context.getResources().getDisplayMetrics()
        ));
        searchInput.setPadding(inputPadH, 0, inputPadH, 0);
        int inputH = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 44, context.getResources().getDisplayMetrics()
        ));
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                inputH
        );
        searchParams.topMargin = padTop / 2;
        searchInput.setLayoutParams(searchParams);

        LinearLayout loadingRow = new LinearLayout(themedContext);
        loadingRow.setOrientation(LinearLayout.HORIZONTAL);
        loadingRow.setGravity(Gravity.CENTER_VERTICAL);
        loadingRow.setPadding(0, padTop, 0, padTop);
        ProgressBar progressBar = new ProgressBar(themedContext, null, android.R.attr.progressBarStyleSmall);
        TextView loadingText = new TextView(themedContext);
        loadingText.setText(context.getString(R.string.loading_apps));
        loadingText.setPadding(padTop, 0, 0, 0);
        loadingRow.addView(progressBar);
        loadingRow.addView(loadingText);

        TextView emptyView = new TextView(themedContext);
        emptyView.setText(context.getString(R.string.no_apps_matching));
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setPadding(0, padTop * 2, 0, padTop * 2);
        emptyView.setVisibility(View.GONE);

        ListView applicationsList = new ListView(themedContext);
        applicationsList.setPadding(0, padTop / 2, 0, 0);
        applicationsList.setClipToPadding(false);
        applicationsList.setDividerHeight(0);
        applicationsList.setVisibility(View.GONE);
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
        );
        applicationsList.setLayoutParams(listParams);

        customView.addView(description);
        customView.addView(searchInput);
        customView.addView(loadingRow);
        customView.addView(emptyView);
        customView.addView(applicationsList);

        AlertDialog dialog = new AlertDialog.Builder(themedContext)
                .setTitle(context.getString(R.string.select_an_app))
                .setView(customView)
                .setNegativeButton(context.getString(R.string.cancel), null)
                .create();

        final AtomicBoolean dismissed = new AtomicBoolean(false);
        dialog.setOnDismissListener(d -> dismissed.set(true));

        final List<AppEntry> allApps = new ArrayList<>();
        final List<AppEntry> visibleApps = new ArrayList<>();
        final ApplicationAdapter adapter = new ApplicationAdapter(themedContext, visibleApps, entry -> {
            dialog.dismiss();
            listener.onAppSelected(entry.packageName, entry.label);
        });
        applicationsList.setAdapter(adapter);

        Runnable applyFilter = () -> {
            String query = searchInput.getText() != null
                    ? searchInput.getText().toString().trim().toLowerCase(Locale.ROOT)
                    : "";
            visibleApps.clear();
            if (query.isEmpty()) {
                visibleApps.addAll(allApps);
            } else {
                for (AppEntry entry : allApps) {
                    if (entry.lowerLabel.contains(query)
                            || entry.packageName.toLowerCase(Locale.ROOT).contains(query)) {
                        visibleApps.add(entry);
                    }
                }
            }
            adapter.notifyDataSetChanged();
            boolean empty = visibleApps.isEmpty();
            emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
            applicationsList.setVisibility(empty ? View.GONE : View.VISIBLE);
        };

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (loadingRow.getVisibility() == View.GONE) {
                    applyFilter.run();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        final Context appContext = context.getApplicationContext();
        APP_LOADER.execute(() -> {
            List<AppEntry> loaded = loadLaunchableApps(appContext);
            MAIN_HANDLER.post(() -> {
                if (dismissed.get() || !dialog.isShowing()) {
                    return;
                }
                allApps.clear();
                allApps.addAll(loaded);
                loadingRow.setVisibility(View.GONE);
                applyFilter.run();
            });
        });

        return dialog;
    }

    public static Dialog insertCustomAppName(
            @NonNull Context context,
            @NonNull String preselection,
            @NonNull OnNameConfirmedListener listener
    ) {
        Context themedContext = new ContextThemeWrapper(context, R.style.myDialog);
        int padH = (int) context.getResources().getDimension(R.dimen.custom_app_padding);
        int padTop = (int) context.getResources().getDimension(R.dimen.custom_app_top);

        LinearLayout layout = new LinearLayout(themedContext);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(padH, padTop, padH, 0);

        EditText input = new EditText(themedContext);
        input.setSingleLine(true);
        input.setText(preselection);
        input.setSelection(input.getText().length());
        layout.addView(input);

        return new AlertDialog.Builder(themedContext)
                .setTitle(context.getString(R.string.set_custom_app_name))
                .setView(layout)
                .setNegativeButton(context.getString(R.string.cancel), null)
                .setPositiveButton(context.getString(R.string.ok), (d, which) -> {
                    String raw = input.getText() != null ? input.getText().toString().trim() : "";
                    String finalName = raw.isEmpty() ? preselection : raw;
                    listener.onNameConfirmed(finalName);
                })
                .create();
    }

    public interface OnNameConfirmedListener {
        void onNameConfirmed(@NonNull String name);
    }

    public interface OnCustomAppConfiguredListener {
        void onConfigured(@NonNull String name, @NonNull String iconKey);
        void onChangeAppRequested();
    }

    public static Dialog configureCustomAppTile(
            @NonNull Context context,
            @NonNull String initialName,
            @Nullable String initialIconKey,
            boolean showChangeAppButton,
            @NonNull OnCustomAppConfiguredListener listener
    ) {
        Context themedContext = new ContextThemeWrapper(context, R.style.myDialog);
        int padH = (int) context.getResources().getDimension(R.dimen.custom_app_padding);
        int padTop = (int) context.getResources().getDimension(R.dimen.custom_app_top);
        int cellHeight = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 48, context.getResources().getDisplayMetrics()
        ));
        int cellMargin = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 4, context.getResources().getDisplayMetrics()
        ));

        ScrollView scrollView = new ScrollView(themedContext);
        LinearLayout layout = new LinearLayout(themedContext);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(padH, padTop, padH, padTop / 2);
        scrollView.addView(layout);

        EditText input = new EditText(themedContext);
        input.setSingleLine(true);
        input.setText(initialName);
        input.setTextColor(ContextCompat.getColor(themedContext, R.color.text_primary));
        input.setBackgroundResource(R.drawable.bg_25d_input_well);
        int padIn = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 12, context.getResources().getDisplayMetrics()
        ));
        input.setPadding(padIn, 0, padIn, 0);
        input.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 44, context.getResources().getDisplayMetrics()))
        ));
        input.setSelection(input.getText().length());
        layout.addView(input);

        TextView iconLabel = new TextView(themedContext);
        iconLabel.setText(context.getString(R.string.select_tile_icon));
        iconLabel.setTextSize(13f);
        LinearLayout.LayoutParams iconLabelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        iconLabelParams.topMargin = padTop;
        iconLabelParams.bottomMargin = padTop / 2;
        iconLabel.setLayoutParams(iconLabelParams);
        layout.addView(iconLabel);

        int tintColor = resolveTextColorPrimary(themedContext);
        List<CustomAppIcons.IconOption> options = CustomAppIcons.getOptions();
        final String[] selectedKey = {
                CustomAppIcons.isValidKey(initialIconKey) ? initialIconKey : CustomAppIcons.KEY_DEFAULT
        };
        final List<ImageButton> buttons = new ArrayList<>(options.size());

        int columns = 4;
        for (int i = 0; i < options.size(); i += columns) {
            LinearLayout row = new LinearLayout(themedContext);
            row.setOrientation(LinearLayout.HORIZONTAL);
            int end = Math.min(i + columns, options.size());
            for (int j = i; j < end; j++) {
                final CustomAppIcons.IconOption opt = options.get(j);
                ImageButton btn = new ImageButton(themedContext);
                btn.setBackgroundResource(R.drawable.bg_icon_picker_item);
                btn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                btn.setContentDescription(context.getString(opt.labelRes));
                Drawable icon = ContextCompat.getDrawable(themedContext, opt.drawableRes);
                if (icon != null) {
                    Drawable wrapped = DrawableCompat.wrap(icon).mutate();
                    DrawableCompat.setTint(wrapped, tintColor);
                    btn.setImageDrawable(wrapped);
                }
                btn.setSelected(opt.key.equals(selectedKey[0]));
                btn.setOnClickListener(v -> {
                    selectedKey[0] = opt.key;
                    for (int k = 0; k < buttons.size(); k++) {
                        buttons.get(k).setSelected(options.get(k).key.equals(opt.key));
                    }
                });
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, cellHeight, 1f);
                bp.setMargins(cellMargin, cellMargin, cellMargin, cellMargin);
                btn.setLayoutParams(bp);
                buttons.add(btn);
                row.addView(btn);
            }
            for (int j = end; j < i + columns; j++) {
                View spacer = new View(themedContext);
                spacer.setLayoutParams(new LinearLayout.LayoutParams(0, cellHeight, 1f));
                row.addView(spacer);
            }
            layout.addView(row);
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(themedContext)
                .setTitle(context.getString(R.string.set_custom_app_name))
                .setView(scrollView)
                .setNegativeButton(context.getString(R.string.cancel), null)
                .setPositiveButton(context.getString(R.string.ok), (d, which) -> {
                    String raw = input.getText() != null ? input.getText().toString().trim() : "";
                    String finalName = raw.isEmpty() ? initialName : raw;
                    listener.onConfigured(finalName, selectedKey[0]);
                });
        if (showChangeAppButton) {
            builder.setNeutralButton(context.getString(R.string.change_app), (d, which) ->
                    listener.onChangeAppRequested());
        }
        return builder.create();
    }

    private static int resolveTextColorPrimary(@NonNull Context context) {
        try {
            TypedValue tv = new TypedValue();
            if (context.getTheme().resolveAttribute(android.R.attr.textColorPrimary, tv, true)) {
                return tv.resourceId != 0 ? ContextCompat.getColor(context, tv.resourceId) : tv.data;
            }
        } catch (Exception ignored) {
        }
        return Color.BLACK;
    }

    private interface OnEntryClickListener {
        void onClick(@NonNull AppEntry entry);
    }

    private static final class ViewHolder {
        final ImageView icon;
        final TextView label;

        ViewHolder(View root) {
            icon = root.findViewById(R.id.app_icon);
            label = root.findViewById(R.id.app_name);
        }
    }

    private static final class ApplicationAdapter extends ArrayAdapter<AppEntry> {
        private final LayoutInflater inflater;
        private final PackageManager packageManager;
        private final OnEntryClickListener clickListener;

        ApplicationAdapter(
                @NonNull Context context,
                @NonNull List<AppEntry> appsList,
                @NonNull OnEntryClickListener clickListener
        ) {
            super(context, 0, appsList);
            this.inflater = LayoutInflater.from(context);
            this.packageManager = context.getPackageManager();
            this.clickListener = clickListener;
        }

        @NonNull
        @Override
        public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
            View view = convertView;
            ViewHolder holder;
            if (view == null) {
                view = inflater.inflate(R.layout.app_listview, parent, false);
                holder = new ViewHolder(view);
                view.setTag(holder);
            } else {
                holder = (ViewHolder) view.getTag();
            }

            final AppEntry data = getItem(position);
            if (data != null) {
                holder.label.setText(data.label);
                holder.icon.setTag(data.packageName);
                Drawable cached = ICON_CACHE.get(data.packageName);
                if (cached != null) {
                    holder.icon.setImageDrawable(cached);
                } else {
                    holder.icon.setImageDrawable(null);
                    final String pkg = data.packageName;
                    ICON_LOADER.execute(() -> {
                        Drawable loaded = null;
                        try {
                            loaded = packageManager.getApplicationIcon(pkg);
                        } catch (Exception ignored) {
                        }
                        if (loaded != null) {
                            ICON_CACHE.put(pkg, loaded);
                            final Drawable finalDrawable = loaded;
                            MAIN_HANDLER.post(() -> {
                                if (pkg.equals(holder.icon.getTag())) {
                                    holder.icon.setImageDrawable(finalDrawable);
                                }
                            });
                        }
                    });
                }
                view.setOnClickListener(v -> clickListener.onClick(data));
            }
            return view;
        }
    }
}
