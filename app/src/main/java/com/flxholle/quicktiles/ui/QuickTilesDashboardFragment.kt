package com.flxholle.quicktiles.ui

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.TileService
import android.text.Editable
import android.text.Html
import android.text.TextUtils
import android.text.TextWatcher
import android.text.method.LinkMovementMethod
import android.util.Log
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.view.ContextThemeWrapper
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.flxholle.quicktiles.BuildConfig
import com.flxholle.quicktiles.LocalizedLibsActivity
import com.flxholle.quicktiles.R
import com.flxholle.quicktiles.SettingsActivity
import com.flxholle.quicktiles.shizuku.ShizukuHelper
import com.flxholle.quicktiles.tiles.AlwaysOnDisplayTileService
import com.flxholle.quicktiles.tiles.CounterThreeTileService
import com.flxholle.quicktiles.tiles.CounterTileService
import com.flxholle.quicktiles.tiles.CounterTwoTileService
import com.flxholle.quicktiles.updates.HaokeUpdateDialog
import com.flxholle.quicktiles.updates.HaokeUpdateModels
import com.flxholle.quicktiles.updates.HaokeUpdateRuntime
import com.flxholle.quicktiles.utils.ConfigBackupManager
import com.flxholle.quicktiles.utils.CustomAppIcons
import com.flxholle.quicktiles.utils.GrantPermissionDialogs
import com.flxholle.quicktiles.utils.SelectApp
import com.flxholle.quicktiles.utils.SharedPreferencesUtil
import com.mikepenz.aboutlibraries.LibsBuilder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class QuickTilesDashboardFragment : Fragment(), TileGridAdapter.Listener {
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var prefs: SharedPreferences
    private lateinit var adapter: TileGridAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var gridLayoutManager: GridLayoutManager
    private lateinit var countBadge: TextView
    private lateinit var filterBtn: AppCompatButton
    private lateinit var searchInput: EditText
    private lateinit var searchClear: ImageButton
    private lateinit var chipRow: LinearLayout

    private lateinit var exportConfigLauncher: ActivityResultLauncher<String>
    private lateinit var importConfigLauncher: ActivityResultLauncher<Array<String>>

    private var selectedCategory: TileCatalog.Category = TileCatalog.Category.ALL
    private var filterEnabledOnly: Boolean = false
    private var searchQuery: String = ""
    private var pendingRootCheck: Boolean = false
    private var openDialogsCount: Int = 0
    private val chipViews = LinkedHashMap<TileCatalog.Category, AppCompatButton>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            filterEnabledOnly = savedInstanceState.getBoolean(STATE_FILTER_ENABLED, false)
            val catName = savedInstanceState.getString(STATE_CATEGORY)
            selectedCategory = TileCatalog.Category.values().firstOrNull { it.name == catName }
                ?: TileCatalog.Category.ALL
            searchQuery = savedInstanceState.getString(STATE_QUERY, "")
        }
        exportConfigLauncher = registerForActivityResult(
            ActivityResultContracts.CreateDocument("application/json"),
            this::handleExportUri,
        )
        importConfigLauncher = registerForActivityResult(
            ActivityResultContracts.OpenDocument(),
            this::handleImportUri,
        )
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = inflater.inflate(R.layout.fragment_dashboard, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())

        countBadge = view.findViewById(R.id.dashboard_count_badge)
        filterBtn = view.findViewById(R.id.btn_filter_enabled)
        val toolsBtn: ImageButton = view.findViewById(R.id.btn_tools_hub)
        searchInput = view.findViewById(R.id.search_input)
        searchClear = view.findViewById(R.id.search_clear)
        chipRow = view.findViewById(R.id.chip_row)
        recyclerView = view.findViewById(R.id.tile_recycler)

        QuickTilesMotion.attachPressFeedback(filterBtn, 0.95f, 1.0f)
        QuickTilesMotion.attachPressFeedback(toolsBtn, 0.92f, 1.0f)

        filterBtn.setOnClickListener {
            filterEnabledOnly = !filterEnabledOnly
            (activity as? SettingsActivity)?.setFilterEnabledOnly(filterEnabledOnly)
            QuickTilesMotion.playChipBounce(filterBtn)
            refreshList(scrollToTop = true)
        }

        toolsBtn.setOnClickListener { showToolsHubDialog() }

        searchInput.setText(searchQuery)
        searchClear.visibility = if (searchQuery.isNotEmpty()) View.VISIBLE else View.GONE
        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchQuery = s?.toString()?.trim().orEmpty()
                searchClear.visibility = if (searchQuery.isNotEmpty()) View.VISIBLE else View.GONE
                refreshList(scrollToTop = true)
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        searchInput.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard(v)
                true
            } else {
                false
            }
        }
        searchClear.setOnClickListener {
            searchInput.setText("")
            hideKeyboard(searchInput)
        }

        buildCategoryChips()

        adapter = TileGridAdapter(this)
        gridLayoutManager = GridLayoutManager(requireContext(), 2)
        gridLayoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                return when (adapter.getItemViewType(position)) {
                    TileGridAdapter.TYPE_TILE -> 1
                    else -> 2
                }
            }
        }
        recyclerView.layoutManager = gridLayoutManager
        recyclerView.adapter = adapter
        recyclerView.itemAnimator = null

        syncAllEnabledComponents()
        refreshList(scrollToTop = false)

        (activity as? SettingsActivity)?.consumePendingHighlightKey()?.let { key ->
            view.post { focusTileFromLongPress(key) }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(STATE_FILTER_ENABLED, filterEnabledOnly)
        outState.putString(STATE_CATEGORY, selectedCategory.name)
        outState.putString(STATE_QUERY, searchQuery)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        refreshList(scrollToTop = false)
    }

    override fun onDestroyView() {
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroyView()
    }

    fun hasOpenDialog(): Boolean = openDialogsCount > 0

    fun setFilterEnabledOnly(enabledOnly: Boolean) {
        filterEnabledOnly = enabledOnly
        if (view != null) {
            refreshList(scrollToTop = true)
        }
    }

    fun applyBottomPadding(extraBottomPx: Int) {
        if (!::recyclerView.isInitialized) return
        val base = dpToPx(24)
        recyclerView.setPadding(
            recyclerView.paddingLeft,
            recyclerView.paddingTop,
            recyclerView.paddingRight,
            base + extraBottomPx,
        )
    }

    fun focusTileFromLongPress(key: String) {
        if (!isAdded) return
        val entry = TileCatalog.byKey[key] ?: return
        selectedCategory = TileCatalog.Category.ALL
        filterEnabledOnly = false
        searchQuery = ""
        searchInput.setText("")
        updateChipStyles()
        refreshList(scrollToTop = false)

        val pos = adapter.findPositionByKey(key)
        if (pos >= 0) {
            gridLayoutManager.scrollToPositionWithOffset(pos, dpToPx(16))
            adapter.requestHighlight(key)
        }
        if (entry.companion != TileCatalog.CompanionKind.NONE) {
            mainHandler.postDelayed({
                if (isAdded) {
                    openCompanionConfig(entry)
                }
            }, 220L)
        }
    }

    private fun buildCategoryChips() {
        chipRow.removeAllViews()
        chipViews.clear()
        val ctx = requireContext()
        val hPad = dpToPx(14)
        val height = resources.getDimensionPixelSize(R.dimen.qt_chip_height)
        val gap = dpToPx(7)
        for (cat in TileCatalog.Category.values()) {
            val btn = AppCompatButton(ctx).apply {
                text = getString(cat.labelRes)
                isAllCaps = false
                stateListAnimator = null
                textSize = 12.5f
                minWidth = 0
                minimumWidth = 0
                minHeight = 0
                minimumHeight = 0
                setPadding(hPad, 0, hPad, dpToPx(2))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    height,
                ).apply {
                    marginEnd = gap
                }
                setOnClickListener {
                    if (selectedCategory != cat) {
                        selectedCategory = cat
                        updateChipStyles()
                        QuickTilesMotion.playChipBounce(this)
                        refreshList(scrollToTop = true)
                    }
                }
            }
            QuickTilesMotion.attachPressFeedback(btn, 0.95f, 1.0f)
            chipRow.addView(btn)
            chipViews[cat] = btn
        }
        updateChipStyles()
    }

    private fun updateChipStyles() {
        val ctx = requireContext()
        for ((cat, btn) in chipViews) {
            val selected = cat == selectedCategory
            btn.setBackgroundResource(
                if (selected) R.drawable.bg_25d_chip_selected else R.drawable.bg_25d_chip_unselected,
            )
            btn.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    if (selected) R.color.chip_active_text else R.color.text_primary,
                ),
            )
            btn.setTypeface(android.graphics.Typeface.SANS_SERIF, if (selected) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        }
    }

    private fun supportedTiles(): List<TileCatalog.TileEntry> {
        return TileCatalog.allTiles.filter { entry ->
            if (!SettingsActivity.isServiceSupportedOnCurrentApi(entry.serviceClass)) {
                false
            } else if (entry.key == "show_taps" && !isTileEnabled(entry.key)) {
                false
            } else {
                true
            }
        }
    }

    private fun syncAllEnabledComponents() {
        for (entry in TileCatalog.allTiles) {
            if (!SettingsActivity.isServiceSupportedOnCurrentApi(entry.serviceClass)) {
                setComponentState(false, entry.serviceClass)
                if (isTileEnabled(entry.key)) {
                    prefs.edit().putBoolean(entry.key, false).apply()
                }
            } else if (isTileEnabled(entry.key)) {
                setComponentState(true, entry.serviceClass)
                requestTileListeningStateSafely(entry.serviceClass)
            }
        }
    }

    private fun refreshList(scrollToTop: Boolean) {
        if (!isAdded || !::adapter.isInitialized) return
        val ctx = requireContext()
        val available = supportedTiles()
        val enabledCount = available.count { isTileEnabled(it.key) }

        countBadge.text = "$enabledCount/${available.size}"
        searchInput.hint = getString(R.string.search_tiles_count, available.size)
        filterBtn.isSelected = filterEnabledOnly
        filterBtn.setTextColor(
            ContextCompat.getColor(
                ctx,
                if (filterEnabledOnly) R.color.text_on_cobalt else R.color.text_primary,
            ),
        )
        filterBtn.text = getString(
            if (filterEnabledOnly) R.string.filter_enabled_on else R.string.filter_enabled_off,
            enabledCount,
        )

        val q = searchQuery.lowercase(Locale.ROOT)
        val filtered = available.filter { entry ->
            if (selectedCategory != TileCatalog.Category.ALL && entry.category != selectedCategory) {
                return@filter false
            }
            if (filterEnabledOnly && !isTileEnabled(entry.key)) {
                return@filter false
            }
            if (q.isNotEmpty()) {
                val title = resolveTileTitle(entry).lowercase(Locale.ROOT)
                val catLabel = getString(entry.category.labelRes).lowercase(Locale.ROOT)
                val sub = resolveTileSubtitle(entry).lowercase(Locale.ROOT)
                if (!title.contains(q) && !catLabel.contains(q) && !sub.contains(q) && !entry.key.contains(q)) {
                    return@filter false
                }
            }
            true
        }

        val out = ArrayList<DashboardItem>()
        if (q.isEmpty() && !filterEnabledOnly && selectedCategory == TileCatalog.Category.ALL) {
            out.add(buildShizukuPlaque())
        }

        if (filtered.isEmpty()) {
            val isSearch = q.isNotEmpty()
            out.add(
                DashboardItem.EmptyState(
                    title = getString(if (isSearch) R.string.empty_search_tiles else R.string.empty_enabled_tiles),
                    summary = getString(
                        if (isSearch) R.string.empty_search_tiles_summary else R.string.empty_enabled_tiles_summary,
                    ),
                ),
            )
        } else if (selectedCategory == TileCatalog.Category.ALL && q.isEmpty() && !filterEnabledOnly) {
            val featured = filtered.filter { it.featuredRank < Int.MAX_VALUE }.sortedBy { it.featuredRank }
            featured.forEach { out.add(toTileItem(it)) }

            val rest = filtered.filter { it.featuredRank == Int.MAX_VALUE }
            val sectionOrder = listOf(
                TileCatalog.Category.UTILITIES,
                TileCatalog.Category.MEDIA,
                TileCatalog.Category.APPS,
                TileCatalog.Category.SETTINGS,
                TileCatalog.Category.MISC,
                TileCatalog.Category.DEV,
            )
            for (cat in sectionOrder) {
                val group = rest.filter { it.category == cat }
                if (group.isNotEmpty()) {
                    out.add(DashboardItem.SectionHeader(getString(cat.labelRes)))
                    group.forEach { out.add(toTileItem(it)) }
                }
            }
        } else {
            filtered.sortedBy { it.featuredRank }.forEach { out.add(toTileItem(it)) }
        }

        adapter.submitList(out)
        if (scrollToTop) {
            recyclerView.scrollToPosition(0)
        }
    }

    private fun buildShizukuPlaque(): DashboardItem.ShizukuPlaque {
        val ctx = requireContext()
        val hasSecure = GrantPermissionDialogs.hasWriteSecureSettingsPermission(ctx)
        val hasDump = GrantPermissionDialogs.hasDumpPermission(ctx)
        val status = ShizukuHelper.getStatus()
        val (text, ready) = when (status) {
            ShizukuHelper.Status.READY -> {
                if (hasSecure && hasDump) {
                    getString(R.string.shizuku_banner_ready) to true
                } else {
                    getString(R.string.shizuku_banner_ready_partial) to true
                }
            }
            ShizukuHelper.Status.UNAUTHORIZED -> getString(R.string.shizuku_banner_unauthorized) to false
            ShizukuHelper.Status.NOT_RUNNING -> getString(R.string.shizuku_banner_not_running) to false
        }
        return DashboardItem.ShizukuPlaque(text, ready)
    }

    private fun toTileItem(entry: TileCatalog.TileEntry): DashboardItem.TileItem {
        val enabled = isTileEnabled(entry.key)
        val permGranted = isPermissionGranted(entry.permission)
        val showWarnDot = entry.permission != TileCatalog.PermissionKind.NONE &&
            entry.permission != TileCatalog.PermissionKind.ROOT && !permGranted
        val showGear = entry.companion != TileCatalog.CompanionKind.NONE &&
            (entry.companion != TileCatalog.CompanionKind.SCREENSHOT_DELAY || Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
        return DashboardItem.TileItem(
            entry = entry,
            title = resolveTileTitle(entry),
            subtitle = resolveTileSubtitle(entry),
            iconRes = resolveTileIcon(entry),
            enabled = enabled,
            showWarningDot = showWarnDot,
            showGear = showGear,
        )
    }

    private fun resolveTileTitle(entry: TileCatalog.TileEntry): String {
        val ctx = requireContext()
        if (entry.customAppPrefKey != null) {
            val savedPkg = SharedPreferencesUtil.getCustomPackage(ctx, entry.customAppPrefKey)
            val savedLabel = prefs.getString(entry.customAppPrefKey + "_label", null)
            if (!savedPkg.isNullOrEmpty() && !savedLabel.isNullOrEmpty()) {
                return savedLabel
            }
            if (entry.customAppSlot > 0) {
                return getString(R.string.custom_app_numbered, entry.customAppSlot)
            }
        }
        return getString(entry.titleRes)
    }

    private fun resolveTileIcon(entry: TileCatalog.TileEntry): Int {
        if (entry.customAppPrefKey != null) {
            val iconKey = prefs.getString(SharedPreferencesUtil.getCustomIconKey(entry.customAppPrefKey), CustomAppIcons.KEY_DEFAULT)
            return CustomAppIcons.resolveDrawable(iconKey)
        }
        return entry.iconRes
    }

    private fun resolveTileSubtitle(entry: TileCatalog.TileEntry): String {
        val ctx = requireContext()
        // Companion concise readouts matching flagship Style A (2.5D) visual rhythm
        when (entry.key) {
            "screen_timeout" -> {
                if (isPermissionGranted(entry.permission)) {
                    return getString(R.string.subtitle_presets_count, SharedPreferencesUtil.getScreenTimeoutPresets(ctx).size)
                }
            }
            "adjust_brightness" -> {
                if (isPermissionGranted(entry.permission)) {
                    return getString(R.string.subtitle_presets_count, SharedPreferencesUtil.getBrightnessPresets(ctx).size)
                }
            }
            "take_screenshot" -> {
                if (isPermissionGranted(entry.permission)) {
                    return getString(R.string.subtitle_delay_ms, SharedPreferencesUtil.getScreenshotDelayMs(ctx))
                }
            }
            "counter", "counter_two", "counter_three" -> {
                val customName = SharedPreferencesUtil.getCounterName(ctx, entry.counterSlot)
                val label = if (customName.isNotEmpty()) customName else getString(entry.titleRes)
                return getString(R.string.subtitle_counter_short, label, SharedPreferencesUtil.getCounter(ctx, entry.counterSlot))
            }
        }

        if (entry.permission != TileCatalog.PermissionKind.NONE) {
            if (entry.permission == TileCatalog.PermissionKind.ROOT) {
                return getString(R.string.subtitle_perm_root_short)
            }
            val permShort = when (entry.permission) {
                TileCatalog.PermissionKind.MODIFY_SYSTEM_SETTINGS -> getString(R.string.subtitle_perm_modify_short)
                TileCatalog.PermissionKind.NOTIFICATION_POLICY -> getString(R.string.subtitle_perm_dnd_short)
                TileCatalog.PermissionKind.ACCESSIBILITY -> getString(R.string.subtitle_perm_acc_short)
                TileCatalog.PermissionKind.OVERLAY -> getString(R.string.subtitle_perm_overlay_short)
                TileCatalog.PermissionKind.SECURE_SETTINGS,
                TileCatalog.PermissionKind.SECURE_SETTINGS_AND_DUMP,
                TileCatalog.PermissionKind.SECURE_SETTINGS_AND_MODIFY -> getString(R.string.subtitle_perm_secure_short)
                else -> ""
            }
            return if (isPermissionGranted(entry.permission)) {
                getString(R.string.subtitle_perm_granted_short, permShort)
            } else {
                getString(R.string.subtitle_perm_missing_short, permShort)
            }
        }

        return getString(entry.category.labelRes)
    }

    private fun isTileEnabled(key: String): Boolean = prefs.getBoolean(key, false)

    private fun isPermissionGranted(kind: TileCatalog.PermissionKind): Boolean {
        val ctx = requireContext()
        return when (kind) {
            TileCatalog.PermissionKind.NONE -> true
            TileCatalog.PermissionKind.MODIFY_SYSTEM_SETTINGS -> GrantPermissionDialogs.hasModifySystemSettingsPermission(ctx)
            TileCatalog.PermissionKind.NOTIFICATION_POLICY -> GrantPermissionDialogs.hasNotificationPolicyPermission(ctx)
            TileCatalog.PermissionKind.ACCESSIBILITY -> GrantPermissionDialogs.hasAccessibilityServicePermission(ctx)
            TileCatalog.PermissionKind.OVERLAY -> GrantPermissionDialogs.hasOverlayPermission(ctx)
            TileCatalog.PermissionKind.SECURE_SETTINGS -> GrantPermissionDialogs.hasWriteSecureSettingsPermission(ctx)
            TileCatalog.PermissionKind.SECURE_SETTINGS_AND_DUMP ->
                GrantPermissionDialogs.hasWriteSecureSettingsPermission(ctx) && GrantPermissionDialogs.hasDumpPermission(ctx)
            TileCatalog.PermissionKind.SECURE_SETTINGS_AND_MODIFY ->
                GrantPermissionDialogs.hasWriteSecureSettingsPermission(ctx) && GrantPermissionDialogs.hasModifySystemSettingsPermission(ctx)
            TileCatalog.PermissionKind.ROOT -> false
        }
    }

    // --- TileGridAdapter.Listener ---

    override fun onShizukuClicked() {
        val ctx = requireContext()
        val perms = arrayOf(Manifest.permission.WRITE_SECURE_SETTINGS, Manifest.permission.DUMP)
        ShizukuHelper.grantPermissions(
            ctx,
            perms,
            object : ShizukuHelper.GrantCallback {
                override fun onResult(success: Boolean, notRunning: Boolean) {
                    if (!isAdded) return
                    if (success) {
                        Toast.makeText(ctx, R.string.shizuku_grant_success, Toast.LENGTH_SHORT).show()
                    } else if (notRunning) {
                        showSimple25dDialog(
                            getString(R.string.shizuku_authorization),
                            getString(R.string.shizuku_not_running),
                        )
                    } else {
                        Toast.makeText(ctx, R.string.shizuku_grant_failure, Toast.LENGTH_LONG).show()
                    }
                    refreshList(scrollToTop = false)
                }
            },
        )
    }

    override fun onBackupClicked() {
        showToolsHubDialog()
    }

    override fun onTileClicked(entry: TileCatalog.TileEntry, cardView: View, iconView: View) {
        val currentlyEnabled = isTileEnabled(entry.key)
        if (currentlyEnabled) {
            if (entry.customAppPrefKey != null) {
                SharedPreferencesUtil.setCustomPackage(requireContext(), entry.customAppPrefKey, null)
                prefs.edit()
                    .remove(entry.customAppPrefKey + "_label")
                    .remove(SharedPreferencesUtil.getCustomIconKey(entry.customAppPrefKey))
                    .apply()
            }
            applyTileEnabled(entry, false, iconView)
            return
        }

        // Enabling a tile: handle custom app selection first, otherwise verify permissions
        if (entry.customAppPrefKey != null) {
            promptSelectAndConfigureCustomApp(entry)
            return
        }

        when (entry.permission) {
            TileCatalog.PermissionKind.NONE -> applyTileEnabled(entry, true, iconView)
            TileCatalog.PermissionKind.MODIFY_SYSTEM_SETTINGS -> {
                if (GrantPermissionDialogs.hasModifySystemSettingsPermission(requireContext())) {
                    applyTileEnabled(entry, true, iconView)
                } else {
                    trackDialog(GrantPermissionDialogs.getModifySystemSettingsDialog(requireContext())).show()
                }
            }
            TileCatalog.PermissionKind.NOTIFICATION_POLICY -> {
                if (GrantPermissionDialogs.hasNotificationPolicyPermission(requireContext())) {
                    applyTileEnabled(entry, true, iconView)
                } else {
                    trackDialog(GrantPermissionDialogs.getNotificationPolicyDialog(requireContext())).show()
                }
            }
            TileCatalog.PermissionKind.OVERLAY -> {
                if (GrantPermissionDialogs.hasOverlayPermission(requireContext())) {
                    applyTileEnabled(entry, true, iconView)
                } else {
                    trackDialog(GrantPermissionDialogs.getOverlayPermissionDialog(requireContext())).show()
                }
            }
            TileCatalog.PermissionKind.ACCESSIBILITY -> {
                if (GrantPermissionDialogs.hasAccessibilityServicePermission(requireContext())) {
                    applyTileEnabled(entry, true, iconView)
                } else {
                    trackDialog(GrantPermissionDialogs.getAccessibilityServiceDialog(requireContext())).show()
                }
            }
            TileCatalog.PermissionKind.SECURE_SETTINGS -> {
                if (GrantPermissionDialogs.hasWriteSecureSettingsPermission(requireContext())) {
                    applyTileEnabled(entry, true, iconView)
                } else {
                    trackDialog(
                        GrantPermissionDialogs.getWriteSecureSettingsDialog(requireContext()) {
                            if (isAdded) applyTileEnabled(entry, true, null)
                        },
                    ).show()
                }
            }
            TileCatalog.PermissionKind.SECURE_SETTINGS_AND_DUMP -> {
                val hasW = GrantPermissionDialogs.hasWriteSecureSettingsPermission(requireContext())
                val hasD = GrantPermissionDialogs.hasDumpPermission(requireContext())
                if (hasW && hasD) {
                    applyTileEnabled(entry, true, iconView)
                } else {
                    val onGranted = Runnable {
                        if (isAdded) applyTileEnabled(entry, true, null)
                    }
                    val dlg = when {
                        !hasW && !hasD -> GrantPermissionDialogs.getWriteSecureSettingsAndDumpDialog(requireContext(), onGranted)
                        !hasD -> GrantPermissionDialogs.getDumpDialog(requireContext(), onGranted)
                        else -> GrantPermissionDialogs.getWriteSecureSettingsDialog(requireContext(), onGranted)
                    }
                    trackDialog(dlg).show()
                }
            }
            TileCatalog.PermissionKind.SECURE_SETTINGS_AND_MODIFY -> {
                val hasM = GrantPermissionDialogs.hasModifySystemSettingsPermission(requireContext())
                val hasW = GrantPermissionDialogs.hasWriteSecureSettingsPermission(requireContext())
                if (hasM && hasW) {
                    applyTileEnabled(entry, true, iconView)
                } else if (!hasM) {
                    trackDialog(GrantPermissionDialogs.getModifySystemSettingsDialog(requireContext())).show()
                } else {
                    trackDialog(
                        GrantPermissionDialogs.getWriteSecureSettingsDialog(requireContext()) {
                            if (isAdded) applyTileEnabled(entry, true, null)
                        },
                    ).show()
                }
            }
            TileCatalog.PermissionKind.ROOT -> {
                if (pendingRootCheck) return
                pendingRootCheck = true
                Toast.makeText(requireContext(), R.string.checking_root, Toast.LENGTH_SHORT).show()
                GrantPermissionDialogs.checkRootPermissionAsync { granted ->
                    pendingRootCheck = false
                    if (!isAdded) return@checkRootPermissionAsync
                    if (granted) {
                        applyTileEnabled(entry, true, null)
                    } else {
                        trackDialog(
                            GrantPermissionDialogs.getRootPermissionDialog(requireContext()) {
                                if (isAdded) applyTileEnabled(entry, true, null)
                            },
                        ).show()
                    }
                }
            }
        }
    }

    override fun onTileLongClicked(entry: TileCatalog.TileEntry) {
        if (entry.companion != TileCatalog.CompanionKind.NONE) {
            openCompanionConfig(entry)
        } else if (entry.key == "always_on_display") {
            showSimple25dDialog(getString(entry.titleRes), getString(R.string.always_on_display_hint))
        } else {
            showSimple25dDialog(resolveTileTitle(entry), resolveTileSubtitle(entry))
        }
    }

    override fun onTileGearClicked(entry: TileCatalog.TileEntry) {
        openCompanionConfig(entry)
    }

    private fun applyTileEnabled(entry: TileCatalog.TileEntry, enabled: Boolean, iconView: View?) {
        prefs.edit().putBoolean(entry.key, enabled).apply()
        setComponentState(enabled, entry.serviceClass)
        if (enabled) {
            requestTileListeningStateSafely(entry.serviceClass)
            (activity as? SettingsActivity)?.showAddTileBanner(resolveTileTitle(entry), entry.serviceClass)
        }
        if (iconView != null) {
            QuickTilesMotion.playTogglePop(iconView)
        }
        refreshList(scrollToTop = false)
    }

    private fun openCompanionConfig(entry: TileCatalog.TileEntry) {
        when (entry.companion) {
            TileCatalog.CompanionKind.TIMEOUT_PRESETS -> showMultiPresetDialog(
                titleRes = R.string.screen_timeout_presets,
                entriesRes = R.array.screen_timeout_entries,
                valuesRes = R.array.screen_timeout_values,
                current = SharedPreferencesUtil.getScreenTimeoutPresets(requireContext()).map { it.toString() }.toSet(),
                prefKey = SharedPreferencesUtil.SCREEN_TIMEOUT_PRESETS,
            )
            TileCatalog.CompanionKind.BRIGHTNESS_PRESETS -> showMultiPresetDialog(
                titleRes = R.string.brightness_presets,
                entriesRes = R.array.brightness_entries,
                valuesRes = R.array.brightness_values,
                current = SharedPreferencesUtil.getBrightnessPresets(requireContext()).map { it.toString() }.toSet(),
                prefKey = SharedPreferencesUtil.BRIGHTNESS_PRESETS,
            )
            TileCatalog.CompanionKind.KEEP_SCREEN_ON_MODE -> showSingleChoiceDialog(
                titleRes = R.string.on_which_connection,
                entriesRes = R.array.keep_screen_on_customize_values,
                valuesRes = R.array.keep_screen_on_customize,
                current = SharedPreferencesUtil.getCustomizeKeepScreenOn(requireContext()).toString(),
                prefKey = SharedPreferencesUtil.CUSTOMIZE_KEEP_SCREEN_ON,
            )
            TileCatalog.CompanionKind.SCREENSHOT_DELAY -> showSingleChoiceDialog(
                titleRes = R.string.screenshot_delay_title,
                entriesRes = R.array.screenshot_delay_entries,
                valuesRes = R.array.screenshot_delay_values,
                current = SharedPreferencesUtil.getScreenshotDelayMs(requireContext()).toString(),
                prefKey = SharedPreferencesUtil.SCREENSHOT_DELAY_MS,
            )
            TileCatalog.CompanionKind.CUSTOM_APP -> {
                val pkgKey = entry.customAppPrefKey ?: return
                val savedPkg = SharedPreferencesUtil.getCustomPackage(requireContext(), pkgKey)
                if (savedPkg.isNullOrEmpty()) {
                    promptSelectAndConfigureCustomApp(entry)
                } else {
                    val savedLabel = prefs.getString(pkgKey + "_label", savedPkg) ?: savedPkg
                    val savedIcon = prefs.getString(SharedPreferencesUtil.getCustomIconKey(pkgKey), CustomAppIcons.KEY_DEFAULT)
                    trackDialog(
                        SelectApp.configureCustomAppTile(
                            requireContext(),
                            savedLabel,
                            savedIcon,
                            true,
                            object : SelectApp.OnCustomAppConfiguredListener {
                                override fun onConfigured(name: String, iconKey: String) {
                                    prefs.edit()
                                        .putString(pkgKey + "_label", name)
                                        .putString(SharedPreferencesUtil.getCustomIconKey(pkgKey), iconKey)
                                        .apply()
                                    requestTileListeningStateSafely(entry.serviceClass)
                                    refreshList(scrollToTop = false)
                                }

                                override fun onChangeAppRequested() {
                                    promptSelectAndConfigureCustomApp(entry)
                                }
                            },
                        ),
                    ).show()
                }
            }
            TileCatalog.CompanionKind.COUNTER -> showCounterEditorDialog(entry.counterSlot)
            TileCatalog.CompanionKind.NONE -> Unit
        }
    }

    private fun promptSelectAndConfigureCustomApp(entry: TileCatalog.TileEntry) {
        val pkgKey = entry.customAppPrefKey ?: return
        val iconKeyPref = SharedPreferencesUtil.getCustomIconKey(pkgKey)
        trackDialog(
            SelectApp.selectApps(requireContext(), pkgKey, pkgKey + "_label") { pkg, label ->
                if (!isAdded) return@selectApps
                val existingIcon = prefs.getString(iconKeyPref, CustomAppIcons.KEY_DEFAULT)
                trackDialog(
                    SelectApp.configureCustomAppTile(
                        requireContext(),
                        label,
                        existingIcon,
                        false,
                        object : SelectApp.OnCustomAppConfiguredListener {
                            override fun onConfigured(name: String, iconKey: String) {
                                if (!isAdded) return
                                SharedPreferencesUtil.setCustomPackage(requireContext(), pkgKey, pkg)
                                prefs.edit()
                                    .putString(pkgKey + "_label", name)
                                    .putString(iconKeyPref, iconKey)
                                    .apply()
                                applyTileEnabled(entry, true, null)
                            }

                            override fun onChangeAppRequested() {
                                promptSelectAndConfigureCustomApp(entry)
                            }
                        },
                    ),
                ).show()
            },
        ).show()
    }

    // --- 2.5D Dialogs & Tools Hub ---

    private fun showToolsHubDialog() {
        if (!isAdded) return
        val ctx = requireContext()
        val themed = ContextThemeWrapper(ctx, R.style.myDialog)
        val view = LayoutInflater.from(themed).inflate(R.layout.dialog_tools_hub, null, false)
        val container: LinearLayout = view.findViewById(R.id.tools_menu_container)
        val closeBtn: AppCompatButton = view.findViewById(R.id.tools_close_btn)

        val dialog = AlertDialog.Builder(themed).setView(view).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setDimAmount(0.55f)
        trackDialog(dialog)

        val hasSecure = GrantPermissionDialogs.hasWriteSecureSettingsPermission(ctx)
        val hasDump = GrantPermissionDialogs.hasDumpPermission(ctx)
        val shizukuStatusText = when (ShizukuHelper.getStatus()) {
            ShizukuHelper.Status.READY -> getString(R.string.shizuku_status_ready)
            ShizukuHelper.Status.UNAUTHORIZED -> getString(R.string.shizuku_status_unauthorized)
            ShizukuHelper.Status.NOT_RUNNING -> getString(R.string.shizuku_status_not_running)
        }
        val grantedStr = getString(R.string.perm_status_granted)
        val missingStr = getString(R.string.perm_status_missing)
        val shizukuSummary = getString(
            R.string.shizuku_status_summary,
            shizukuStatusText,
            if (hasSecure) grantedStr else missingStr,
            if (hasDump) grantedStr else missingStr,
        )

        addHubRow(container, R.drawable.ic_shizuku_shield_25d, R.string.shizuku_authorization, shizukuSummary, false) {
            dialog.dismiss()
            onShizukuClicked()
        }
        addHubRow(container, R.drawable.ic_folder, R.string.backup_config, getString(R.string.backup_config_summary), true) {
            dialog.dismiss()
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            runCatching { exportConfigLauncher.launch("quicktiles_backup_$timestamp.json") }
                .onFailure { Toast.makeText(ctx, R.string.an_error_occurred, Toast.LENGTH_SHORT).show() }
        }
        addHubRow(container, R.drawable.ic_history, R.string.restore_config, getString(R.string.restore_config_summary), true) {
            dialog.dismiss()
            runCatching { importConfigLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                .onFailure { Toast.makeText(ctx, R.string.an_error_occurred, Toast.LENGTH_SHORT).show() }
        }
        addHubRow(
            container,
            R.drawable.ic_update_arrow,
            R.string.check_haoke_updates,
            getString(R.string.check_haoke_updates_summary, BuildConfig.VERSION_NAME),
            false,
        ) {
            dialog.dismiss()
            triggerManualUpdateCheck()
        }
        addHubRow(container, R.drawable.ic_site_globe, R.string.haoke_tools_site, getString(R.string.haoke_tools_site_summary), false) {
            dialog.dismiss()
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://haoke.org"))) }
                .onFailure { Toast.makeText(ctx, R.string.error_open_browser, Toast.LENGTH_SHORT).show() }
        }
        addHubRow(container, R.drawable.ic_info, R.string.about, getString(R.string.about_summary, BuildConfig.VERSION_NAME), true) {
            dialog.dismiss()
            showHtml25dDialog(R.string.about, getString(R.string.about_description, BuildConfig.VERSION_NAME))
        }
        addHubRow(container, R.drawable.ic_info, R.string.credits, getString(R.string.open_source_libraries), true) {
            dialog.dismiss()
            showCreditsWithLibsDialog()
        }

        closeBtn.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun addHubRow(
        container: LinearLayout,
        iconRes: Int,
        titleRes: Int,
        summary: String,
        tintPrimary: Boolean,
        onClick: () -> Unit,
    ) {
        val ctx = container.context
        val row = LayoutInflater.from(ctx).inflate(R.layout.item_tools_hub_row, container, false)
        val icon: ImageView = row.findViewById(R.id.hub_row_icon)
        val title: TextView = row.findViewById(R.id.hub_row_title)
        val sub: TextView = row.findViewById(R.id.hub_row_summary)
        icon.setImageResource(iconRes)
        if (tintPrimary) {
            icon.setColorFilter(ContextCompat.getColor(ctx, R.color.colorPrimary))
        }
        title.setText(titleRes)
        sub.text = summary
        QuickTilesMotion.attachPressFeedback(row, 0.975f, 1.0f)
        row.setOnClickListener { onClick() }
        container.addView(row)
    }

    private fun showCounterEditorDialog(slot: Int) {
        if (!isAdded) return
        val ctx = requireContext()
        val themed = ContextThemeWrapper(ctx, R.style.myDialog)
        val view = LayoutInflater.from(themed).inflate(R.layout.dialog_counter_25d, null, false)

        val workingCount = intArrayOf(SharedPreferencesUtil.getCounter(ctx, slot))
        val currentStep = SharedPreferencesUtil.getCounterStep(ctx, slot)
        val defaultNameRes = when (slot) {
            2 -> R.string.counter_two
            3 -> R.string.counter_three
            else -> R.string.counter
        }
        val titleRes = when (slot) {
            2 -> R.string.manage_counter_2
            3 -> R.string.manage_counter_3
            else -> R.string.manage_counter_1
        }

        val titleTv: TextView = view.findViewById(R.id.counter_dlg_title)
        val valueTv: TextView = view.findViewById(R.id.counter_dlg_value)
        val nameEt: EditText = view.findViewById(R.id.counter_dlg_name)
        val stepEt: EditText = view.findViewById(R.id.counter_dlg_step)
        val minusBtn: AppCompatButton = view.findViewById(R.id.counter_btn_minus)
        val plusBtn: AppCompatButton = view.findViewById(R.id.counter_btn_plus)
        val resetBtn: AppCompatButton = view.findViewById(R.id.counter_btn_reset)
        val cancelBtn: AppCompatButton = view.findViewById(R.id.counter_btn_cancel)
        val saveBtn: AppCompatButton = view.findViewById(R.id.counter_btn_save)

        titleTv.setText(titleRes)
        valueTv.text = workingCount[0].toString()
        nameEt.setHint(defaultNameRes)
        nameEt.setText(SharedPreferencesUtil.getCounterName(ctx, slot))
        stepEt.setText(currentStep.toString())
        minusBtn.text = "-$currentStep"
        plusBtn.text = "+$currentStep"

        val dialog = AlertDialog.Builder(themed).setView(view).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setDimAmount(0.55f)
        trackDialog(dialog)

        minusBtn.setOnClickListener {
            val step = parseStep(stepEt.text?.toString().orEmpty(), currentStep)
            minusBtn.text = "-$step"
            plusBtn.text = "+$step"
            workingCount[0] = (workingCount[0] - step).coerceAtLeast(0)
            valueTv.text = workingCount[0].toString()
        }
        plusBtn.setOnClickListener {
            val step = parseStep(stepEt.text?.toString().orEmpty(), currentStep)
            minusBtn.text = "-$step"
            plusBtn.text = "+$step"
            val next = workingCount[0].toLong() + step.toLong()
            workingCount[0] = if (next > Int.MAX_VALUE) Int.MAX_VALUE else next.toInt()
            valueTv.text = workingCount[0].toString()
        }
        resetBtn.setOnClickListener {
            workingCount[0] = 0
            valueTv.text = "0"
        }
        cancelBtn.setOnClickListener { dialog.dismiss() }
        saveBtn.setOnClickListener {
            val newName = nameEt.text?.toString()?.trim().orEmpty()
            val newStep = parseStep(stepEt.text?.toString().orEmpty(), 1)
            SharedPreferencesUtil.setCounterName(ctx, slot, newName)
            SharedPreferencesUtil.setCounterStep(ctx, slot, newStep)
            SharedPreferencesUtil.setCounter(ctx, slot, workingCount[0])
            val cls = when (slot) {
                2 -> CounterTwoTileService::class.java
                3 -> CounterThreeTileService::class.java
                else -> CounterTileService::class.java
            }
            requestTileListeningStateSafely(cls)
            refreshList(scrollToTop = false)
            Toast.makeText(
                ctx,
                if (workingCount[0] == 0) R.string.counter_reset_done else R.string.counter_saved,
                Toast.LENGTH_SHORT,
            ).show()
            dialog.dismiss()
        }
        dialog.show()
    }

    private fun showMultiPresetDialog(
        titleRes: Int,
        entriesRes: Int,
        valuesRes: Int,
        current: Set<String>,
        prefKey: String,
    ) {
        val ctx = requireContext()
        val themed = ContextThemeWrapper(ctx, R.style.myDialog)
        val entries = resources.getStringArray(entriesRes)
        val values = resources.getStringArray(valuesRes)
        val selected = HashSet(current)

        val view = LayoutInflater.from(themed).inflate(R.layout.dialog_25d_message, null, false)
        view.findViewById<TextView>(R.id.dlg_title).setText(titleRes)
        view.findViewById<TextView>(R.id.dlg_body).visibility = View.GONE
        val scroll: ScrollView = view.findViewById(R.id.dlg_scroll)
        val list = LinearLayout(themed).apply { orientation = LinearLayout.VERTICAL }
        scroll.removeAllViews()
        scroll.addView(list)

        for (i in entries.indices) {
            val cb = CheckBox(themed).apply {
                text = entries[i]
                textSize = 14.5f
                setTextColor(ContextCompat.getColor(themed, R.color.text_primary))
                isChecked = selected.contains(values[i])
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = dpToPx(2); bottomMargin = dpToPx(2) }
                setOnCheckedChangeListener { _, isChecked ->
                    if (isChecked) selected.add(values[i]) else selected.remove(values[i])
                }
            }
            list.addView(cb)
        }

        val negBtn: AppCompatButton = view.findViewById(R.id.dlg_btn_negative)
        val posBtn: AppCompatButton = view.findViewById(R.id.dlg_btn_positive)
        negBtn.visibility = View.VISIBLE
        negBtn.setText(R.string.cancel)
        posBtn.setText(R.string.ok)

        val dialog = AlertDialog.Builder(themed).setView(view).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setDimAmount(0.55f)
        trackDialog(dialog)

        negBtn.setOnClickListener { dialog.dismiss() }
        posBtn.setOnClickListener {
            if (selected.size < 2) {
                Toast.makeText(ctx, R.string.select_at_least_two, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            prefs.edit().putStringSet(prefKey, HashSet(selected)).apply()
            refreshList(scrollToTop = false)
            dialog.dismiss()
        }
        dialog.show()
    }

    private fun showSingleChoiceDialog(
        titleRes: Int,
        entriesRes: Int,
        valuesRes: Int,
        current: String,
        prefKey: String,
    ) {
        val ctx = requireContext()
        val themed = ContextThemeWrapper(ctx, R.style.myDialog)
        val entries = resources.getStringArray(entriesRes)
        val values = resources.getStringArray(valuesRes)
        var picked = current

        val view = LayoutInflater.from(themed).inflate(R.layout.dialog_25d_message, null, false)
        view.findViewById<TextView>(R.id.dlg_title).setText(titleRes)
        view.findViewById<TextView>(R.id.dlg_body).visibility = View.GONE
        val scroll: ScrollView = view.findViewById(R.id.dlg_scroll)
        val group = RadioGroup(themed).apply { orientation = RadioGroup.VERTICAL }
        scroll.removeAllViews()
        scroll.addView(group)

        for (i in entries.indices) {
            val rb = RadioButton(themed).apply {
                id = View.generateViewId()
                text = entries[i]
                textSize = 14.5f
                setTextColor(ContextCompat.getColor(themed, R.color.text_primary))
                isChecked = values[i] == current
                setOnClickListener { picked = values[i] }
            }
            group.addView(rb)
        }

        val negBtn: AppCompatButton = view.findViewById(R.id.dlg_btn_negative)
        val posBtn: AppCompatButton = view.findViewById(R.id.dlg_btn_positive)
        negBtn.visibility = View.VISIBLE
        negBtn.setText(R.string.cancel)
        posBtn.setText(R.string.ok)

        val dialog = AlertDialog.Builder(themed).setView(view).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setDimAmount(0.55f)
        trackDialog(dialog)

        negBtn.setOnClickListener { dialog.dismiss() }
        posBtn.setOnClickListener {
            prefs.edit().putString(prefKey, picked).apply()
            refreshList(scrollToTop = false)
            dialog.dismiss()
        }
        dialog.show()
    }

    private fun showSimple25dDialog(title: String, message: String) {
        val themed = ContextThemeWrapper(requireContext(), R.style.myDialog)
        val view = LayoutInflater.from(themed).inflate(R.layout.dialog_25d_message, null, false)
        view.findViewById<TextView>(R.id.dlg_title).text = title
        view.findViewById<TextView>(R.id.dlg_body).text = message
        val posBtn: AppCompatButton = view.findViewById(R.id.dlg_btn_positive)
        posBtn.setText(R.string.ok)

        val dialog = AlertDialog.Builder(themed).setView(view).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setDimAmount(0.55f)
        trackDialog(dialog)
        posBtn.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun showHtml25dDialog(titleRes: Int, htmlMessage: String) {
        val themed = ContextThemeWrapper(requireContext(), R.style.myDialog)
        val view = LayoutInflater.from(themed).inflate(R.layout.dialog_25d_message, null, false)
        view.findViewById<TextView>(R.id.dlg_title).setText(titleRes)
        val body: TextView = view.findViewById(R.id.dlg_body)
        body.text = Html.fromHtml(htmlMessage, Html.FROM_HTML_MODE_LEGACY)
        body.movementMethod = LinkMovementMethod.getInstance()
        val posBtn: AppCompatButton = view.findViewById(R.id.dlg_btn_positive)
        posBtn.setText(R.string.ok)

        val dialog = AlertDialog.Builder(themed).setView(view).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setDimAmount(0.55f)
        trackDialog(dialog)
        posBtn.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun showCreditsWithLibsDialog() {
        val themed = ContextThemeWrapper(requireContext(), R.style.myDialog)
        val view = LayoutInflater.from(themed).inflate(R.layout.dialog_25d_message, null, false)
        view.findViewById<TextView>(R.id.dlg_title).setText(R.string.credits)
        val body: TextView = view.findViewById(R.id.dlg_body)
        body.text = Html.fromHtml(getString(R.string.credits_description), Html.FROM_HTML_MODE_LEGACY)
        body.movementMethod = LinkMovementMethod.getInstance()

        val negBtn: AppCompatButton = view.findViewById(R.id.dlg_btn_negative)
        val posBtn: AppCompatButton = view.findViewById(R.id.dlg_btn_positive)
        negBtn.visibility = View.VISIBLE
        negBtn.setText(R.string.open_source_libraries)
        posBtn.setText(R.string.ok)

        val dialog = AlertDialog.Builder(themed).setView(view).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setDimAmount(0.55f)
        trackDialog(dialog)

        negBtn.setOnClickListener {
            dialog.dismiss()
            val intent = LibsBuilder()
                .withActivityTitle(getString(R.string.open_source_libraries))
                .withAboutIconShown(true)
                .withLicenseShown(true)
                .withAboutAppName(getString(R.string.app_name))
                .intent(requireContext())
            intent.setClass(requireContext(), LocalizedLibsActivity::class.java)
            startActivity(intent)
        }
        posBtn.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun triggerManualUpdateCheck() {
        val ctx = requireContext()
        Toast.makeText(ctx, R.string.checking_updates, Toast.LENGTH_SHORT).show()
        HaokeUpdateRuntime.checkAsync(ctx, manual = true) { result ->
            if (!isAdded) return@checkAsync
            when (result.kind) {
                HaokeUpdateModels.ResultKind.UPDATE_AVAILABLE -> {
                    val release = result.release
                    val client = HaokeUpdateRuntime.getClient(requireContext())
                    if (release != null && client != null) {
                        HaokeUpdateDialog.show(requireContext(), client, release, manual = true)
                    }
                }
                HaokeUpdateModels.ResultKind.UP_TO_DATE ->
                    Toast.makeText(requireContext(), R.string.update_up_to_date, Toast.LENGTH_SHORT).show()
                HaokeUpdateModels.ResultKind.CHANNEL_NOT_READY ->
                    showSimple25dDialog(getString(R.string.check_haoke_updates), getString(R.string.update_channel_not_ready))
                HaokeUpdateModels.ResultKind.INCOMPATIBLE ->
                    showSimple25dDialog(
                        getString(R.string.check_haoke_updates),
                        getString(R.string.update_incompatible, result.release?.versionName.orEmpty()),
                    )
                HaokeUpdateModels.ResultKind.SUPPRESSED,
                HaokeUpdateModels.ResultKind.SKIPPED -> Unit
                HaokeUpdateModels.ResultKind.FAILED ->
                    showSimple25dDialog(
                        getString(R.string.check_haoke_updates),
                        getString(R.string.update_check_failed, result.errorCode ?: "NETWORK"),
                    )
            }
        }
    }

    // --- SAF Backup / Restore ---

    private fun handleExportUri(uri: Uri?) {
        if (uri == null || !isAdded) return
        val appCtx = requireContext().applicationContext
        GrantPermissionDialogs.runOnIo {
            try {
                ConfigBackupManager.writeToUri(appCtx, uri)
                mainHandler.post {
                    if (isAdded) {
                        Toast.makeText(requireContext(), R.string.backup_success, Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Backup export failed", e)
                val reason = e.message ?: e.javaClass.simpleName
                mainHandler.post {
                    if (isAdded) {
                        Toast.makeText(requireContext(), getString(R.string.backup_failed, reason), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun handleImportUri(uri: Uri?) {
        if (uri == null || !isAdded) return
        val appCtx = requireContext().applicationContext
        GrantPermissionDialogs.runOnIo {
            try {
                val result = ConfigBackupManager.readAndRestoreFromUri(appCtx, uri)
                mainHandler.post {
                    if (!isAdded) return@post
                    val msg = if (result.skippedPermissionTiles > 0 || result.skippedUnsupportedTiles > 0) {
                        getString(
                            R.string.restore_success_with_skips,
                            result.restoredCount,
                            result.enabledTiles,
                            result.skippedPermissionTiles,
                            result.skippedUnsupportedTiles,
                        )
                    } else {
                        getString(R.string.restore_success, result.restoredCount, result.enabledTiles)
                    }
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    refreshList(scrollToTop = false)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Backup import failed", e)
                val reason = e.message ?: e.javaClass.simpleName
                mainHandler.post {
                    if (isAdded) {
                        Toast.makeText(requireContext(), getString(R.string.restore_failed, reason), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun trackDialog(dialog: android.app.Dialog): android.app.Dialog {
        openDialogsCount++
        dialog.window?.setDimAmount(0.55f)
        dialog.setOnDismissListener {
            openDialogsCount = (openDialogsCount - 1).coerceAtLeast(0)
        }
        return dialog
    }

    private fun setComponentState(enabled: Boolean, serviceClass: Class<*>) {
        val pm = requireContext().packageManager
        pm.setComponentEnabledSetting(
            ComponentName(requireContext(), serviceClass),
            if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }

    private fun requestTileListeningStateSafely(serviceClass: Class<*>) {
        try {
            TileService.requestListeningState(requireContext(), ComponentName(requireContext(), serviceClass))
        } catch (e: Exception) {
            Log.w(TAG, "requestListeningState failed for ${serviceClass.simpleName}", e)
        }
    }

    private fun parseStep(raw: String, fallback: Int): Int {
        return try {
            raw.trim().toInt().coerceIn(1, SharedPreferencesUtil.MAX_COUNTER_STEP)
        } catch (_: NumberFormatException) {
            fallback.coerceIn(1, SharedPreferencesUtil.MAX_COUNTER_STEP)
        }
    }

    private fun hideKeyboard(view: View) {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
        view.clearFocus()
    }

    private fun dpToPx(dp: Int): Int {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp.toFloat(), resources.displayMetrics))
    }

    companion object {
        private const val TAG = "QuickTilesDashboard"
        private const val STATE_FILTER_ENABLED = "filter_enabled_only"
        private const val STATE_CATEGORY = "selected_category"
        private const val STATE_QUERY = "search_query"
    }
}
