package com.liquidglass.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Pure Liquid Glass Home Screen Launcher (NO App Drawer!).
 * All system apps & downloaded apps live directly across paginated home screens
 * with 3D depth parallax wallpaper, live frosted glass depth clock, animated
 * per-app glowing liquid glass orbs, and water-drop touch & scroll effects.
 */
public class HomeActivity extends Activity implements SensorEventListener {

    private FrameLayout rootFrame;
    private DepthWallpaperView wallpaperView;
    private LinearLayout mainOverlay;
    private LinearLayout topBar;
    private WaterDropPagerView pagerView;
    private WaterDropIndicatorView indicatorView;
    private LinearLayout dockContainer;
    private WaterDropOverlayView waterOverlay;
    private FrameLayout searchOverlay;
    private EditText searchInput;
    private GridLayout searchResultsGrid;
    private DepthClockView activeClockView;
    private ViewGroup iconsTiltLayer;

    private Prefs prefs;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService bgExec = Executors.newSingleThreadExecutor();

    private List<AppInfo> allApps = new ArrayList<>();
    private List<AppInfo> dockApps = new ArrayList<>();
    private int lastSettingsVersion = -1;
    private int insetTop = 0, insetBottom = 0;

    private SensorManager sensorManager;
    private Sensor parallaxSensor;
    private boolean usingRotationVector = false;
    private float baseTiltX = 0f, baseTiltY = 0f;
    private boolean hasBaseTilt = false;

    private BroadcastReceiver packageReceiver;
    private boolean receiverRegistered = false;
    private float dp;
    private boolean layoutBuiltOnce = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        dp = getResources().getDisplayMetrics().density;
        prefs = Prefs.get(this);

        configureEdgeToEdgeWindow();
        buildViewHierarchy();
        initSensors();
        registerPackageReceiver();

        lastSettingsVersion = prefs.getSettingsVersion();
        applyVisualPrefs();
        reloadAppsAsync();
    }

    private void configureEdgeToEdgeWindow() {
        Window w = getWindow();
        if (w == null) return;
        w.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
        } else {
            w.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    private void buildViewHierarchy() {
        rootFrame = new FrameLayout(this);
        rootFrame.setBackgroundColor(Color.TRANSPARENT);
        rootFrame.setClipChildren(false);

        // Layer 0: Multi-layer 3D Depth Wallpaper
        wallpaperView = new DepthWallpaperView(this);
        rootFrame.addView(wallpaperView, matchParent());

        // Layer 1: Home Screen UI (Top glass bar + Paginated Home Screens + Water Indicator + Glass Dock)
        mainOverlay = new LinearLayout(this);
        mainOverlay.setOrientation(LinearLayout.VERTICAL);
        mainOverlay.setClipChildren(false);
        mainOverlay.setClipToPadding(false);

        // Top floating subtle glass action pills (Search + Customize)
        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        topBar.setPadding(dp(16), dp(8), dp(16), dp(2));

        TextView searchPill = makeGlassPillButton("🔍  Search");
        searchPill.setOnClickListener(v -> openSearchOverlay());
        TextView settingsPill = makeGlassPillButton("⚙");
        settingsPill.setOnClickListener(v -> openSettings());

        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        spLp.rightMargin = dp(8);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(dp(40), dp(34));
        topBar.addView(searchPill, spLp);
        topBar.addView(settingsPill, stLp);
        mainOverlay.addView(topBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Container that tilts subtly in 3D parallax opposite to wallpaper!
        FrameLayout pagerHolder = new FrameLayout(this);
        pagerHolder.setClipChildren(false);
        iconsTiltLayer = pagerHolder;

        pagerView = new WaterDropPagerView(this);
        pagerView.setListener(new WaterDropPagerView.PageListener() {
            @Override
            public void onPageScroll(float pageOffset) {
                indicatorView.setPageOffset(pageOffset);
                int denom = Math.max(1, pagerView.getPageCount() - 1);
                wallpaperView.setScrollFraction(pageOffset / denom);
            }

            @Override
            public void onPageSelected(int page) {
                indicatorView.setPageOffset(page);
            }

            @Override
            public void onSwipeDownGesture() {
                expandNotificationShade();
            }
        });
        pagerHolder.addView(pagerView, matchParent());

        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        mainOverlay.addView(pagerHolder, pLp);

        // Gooey Water Drop Page Indicator
        indicatorView = new WaterDropIndicatorView(this);
        LinearLayout.LayoutParams indLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(22));
        indLp.bottomMargin = dp(6);
        mainOverlay.addView(indicatorView, indLp);

        // Floating Liquid Glass Dock Pill
        dockContainer = new LinearLayout(this);
        dockContainer.setOrientation(LinearLayout.HORIZONTAL);
        dockContainer.setGravity(Gravity.CENTER);
        dockContainer.setClipChildren(false);
        dockContainer.setClipToPadding(false);
        dockContainer.setPadding(dp(10), dp(6), dp(10), dp(6));
        LinearLayout.LayoutParams dockLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(88));
        dockLp.leftMargin = dp(14);
        dockLp.rightMargin = dp(14);
        dockLp.bottomMargin = dp(12);
        mainOverlay.addView(dockContainer, dockLp);

        rootFrame.addView(mainOverlay, matchParent());

        // Layer 2: Liquid Glass Search Overlay (filters directly on home screen — NOT an app drawer!)
        buildSearchOverlay();
        rootFrame.addView(searchOverlay, matchParent());

        // Layer 3: Global Non-Blocking Water Drop Touch Ripple Overlay (always on top!)
        waterOverlay = new WaterDropOverlayView(this);
        rootFrame.addView(waterOverlay, matchParent());

        // Safe WindowInsets handling for Pixel 10a & Realme C83 status bars / cutouts / gesture bars
        rootFrame.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets sb = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                insetTop = sb.top;
                insetBottom = sb.bottom;
            } else {
                insetTop = insets.getSystemWindowInsetTop();
                insetBottom = insets.getSystemWindowInsetBottom();
            }
            applySafeMargins();
            return insets;
        });

        setContentView(rootFrame);

        rootFrame.post(() -> {
            if (!layoutBuiltOnce) {
                layoutBuiltOnce = true;
                applySafeMargins();
                rebuildPages();
            }
        });
    }

    private void applySafeMargins() {
        int topPad = Math.max(dp(24), insetTop + dp(4));
        int botPad = Math.max(dp(10), insetBottom + dp(4));
        mainOverlay.setPadding(0, topPad, 0, botPad);
        if (searchOverlay != null) {
            searchOverlay.setPadding(dp(14), topPad + dp(8), dp(14), botPad + dp(8));
        }
    }

    private TextView makeGlassPillButton(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#FFF0FFF8"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(12), 0, dp(12), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(64, 18, 34, 28));
        bg.setCornerRadius(dp(17));
        bg.setStroke(Math.max(1, dp(1)), Color.argb(115, 255, 255, 255));
        tv.setBackground(bg);
        return tv;
    }

    private void applyVisualPrefs() {
        wallpaperView.applyPrefs(prefs);
        waterOverlay.applyPrefs(prefs);
        pagerView.setTransitionStyle(prefs.getTransitionStyle());
        if (activeClockView != null) activeClockView.applyPrefs(prefs);

        int wp = prefs.getWallpaperMode();
        int accent = wp == Prefs.WP_OCEAN_DEPTH ? Color.parseColor("#FF2EE6FF")
                : wp == Prefs.WP_AMETHYST_DEPTH ? Color.parseColor("#FFD26AFF")
                : wp == Prefs.WP_SUNSET_LIVE ? Color.parseColor("#FFFF8A5C")
                : Color.parseColor("#FF1CF276");
        indicatorView.setAccentColor(accent);

        // Update glass dock pill style
        if (prefs.isShowDock()) {
            dockContainer.setVisibility(View.VISIBLE);
            int alpha = Math.round(prefs.getDockOpacity() * 2.55f);
            GradientDrawable dockBg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{
                            Color.argb(Math.min(220, alpha + 38), 255, 255, 255),
                            Color.argb(alpha, 12, 26, 22),
                            Color.argb(Math.min(230, alpha + 22), 6, 18, 14)
                    });
            dockBg.setCornerRadius(dp(32));
            dockBg.setStroke(Math.max(1, Math.round(dp * 1.2f)),
                    ColorUtilsX.withAlpha(ColorUtilsX.lighten(accent, 0.65f), 145));
            dockContainer.setBackground(dockBg);
        } else {
            dockContainer.setVisibility(View.GONE);
        }

        // Toggle wallpaper window flag cleanly
        if (wp == Prefs.WP_SYSTEM) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        }
    }

    private void reloadAppsAsync() {
        bgExec.execute(() -> {
            List<AppInfo> loaded = AppRepository.loadAllApps(this);
            List<AppInfo> dock = AppRepository.selectDockApps(this, loaded, prefs.getDockCount());
            mainHandler.post(() -> {
                allApps = loaded;
                dockApps = dock;
                rebuildPages();
            });
        });
    }

    private void rebuildPages() {
        if (pagerView == null || allApps == null) return;
        int prevPage = pagerView.getCurrentPage();
        pagerView.removeAllViews();
        dockContainer.removeAllViews();

        int cols = prefs.getGridCols();
        int rows = prefs.getGridRows();
        boolean showDock = prefs.isShowDock();
        boolean showClock = prefs.isShowClock();
        boolean showLabels = prefs.isShowLabels();
        boolean glowOn = prefs.isIconGlowEnabled();
        float glowInt = prefs.getGlowIntensity() / 100f;
        float glowSpd = prefs.getGlowSpeed() / 100f;
        boolean shimmerOn = prefs.isIconShimmerEnabled();
        boolean floatOn = prefs.isIconFloatEnabled();
        boolean lite = prefs.isLiteMode();

        int screenW = Math.max(320, getResources().getDisplayMetrics().widthPixels);
        int cellW = (screenW - dp(24)) / cols;
        int baseIconPx = Math.min(cellW - dp(16), dp(64));
        int iconPx = Math.round(baseIconPx * (prefs.getIconSizePct() / 100f));
        iconPx = Math.max(dp(42), Math.min(dp(84), iconPx));

        // Populate Floating Liquid Glass Dock (no labels inside dock for ultra-sleek look!)
        Set<String> dockKeys = new HashSet<>();
        if (showDock) {
            int dockIconPx = Math.round(iconPx * 0.94f);
            for (AppInfo app : dockApps) {
                dockKeys.add(app.getKey());
                GlassIconView iv = new GlassIconView(this, app, dockIconPx, false,
                        glowOn, glowInt, glowSpd, shimmerOn, floatOn, lite);
                bindIconListeners(iv, app, true);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                dockContainer.addView(iv, lp);
            }
        }

        // All remaining apps live directly on Home Screen pages (ZERO app drawer!)
        List<AppInfo> pageApps = new ArrayList<>();
        for (AppInfo app : allApps) {
            if (!dockKeys.contains(app.getKey())) {
                pageApps.add(app);
            }
        }

        // Calculate capacity per page: Page 0 holds Depth Clock + lower app rows!
        int clockRowsUsed = showClock ? (prefs.getClockStyle() == Prefs.CLOCK_COMPACT_PILL ? 1 : 2) : 0;
        int page0Cap = Math.max(cols, (rows - clockRowsUsed) * cols);
        int otherCap = Math.max(cols, rows * cols);

        int idx = 0;
        int pageIndex = 0;
        do {
            LinearLayout pageLayout = new LinearLayout(this);
            pageLayout.setOrientation(LinearLayout.VERTICAL);
            pageLayout.setPadding(dp(12), dp(2), dp(12), dp(4));
            pageLayout.setClipChildren(false);
            pageLayout.setClipToPadding(false);
            pageLayout.setOnLongClickListener(v -> {
                showQuickCustomizeMenu();
                return true;
            });

            if (pageIndex == 0 && showClock) {
                DepthClockView clock = new DepthClockView(this);
                clock.applyPrefs(prefs);
                activeClockView = clock;
                int clockH = prefs.getClockStyle() == Prefs.CLOCK_COMPACT_PILL ? dp(66) : dp(164);
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, clockH);
                cLp.bottomMargin = dp(4);
                pageLayout.addView(clock, cLp);
            }

            int cap = (pageIndex == 0) ? page0Cap : otherCap;
            int pageRows = (pageIndex == 0) ? Math.max(1, rows - clockRowsUsed) : rows;
            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(cols);
            grid.setRowCount(pageRows);
            grid.setClipChildren(false);
            grid.setClipToPadding(false);
            grid.setOnLongClickListener(v -> {
                showQuickCustomizeMenu();
                return true;
            });

            int added = 0;
            while (idx < pageApps.size() && added < cap) {
                AppInfo app = pageApps.get(idx++);
                GlassIconView iv = new GlassIconView(this, app, iconPx, showLabels,
                        glowOn, glowInt, glowSpd, shimmerOn, floatOn, lite);
                bindIconListeners(iv, app, false);

                GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
                glp.width = 0;
                glp.height = 0;
                glp.columnSpec = GridLayout.spec(added % cols, 1f);
                glp.rowSpec = GridLayout.spec(added / cols, 1f);
                glp.setGravity(Gravity.CENTER);
                grid.addView(iv, glp);
                added++;
            }

            pageLayout.addView(grid, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            pagerView.addView(pageLayout, matchParent());
            pageIndex++;
        } while (idx < pageApps.size());

        int count = pagerView.getPageCount();
        indicatorView.setPageCount(count);
        int target = Math.min(prevPage, Math.max(0, count - 1));
        pagerView.setCurrentPage(target, false);
    }

    private void bindIconListeners(GlassIconView view, AppInfo app, boolean isDock) {
        view.setOnClickListener(v -> launchAppWithSplash(v, app));
        view.setOnLongClickListener(v -> {
            showAppContextMenu(app, isDock);
            return true;
        });
    }

    private void launchAppWithSplash(View v, AppInfo app) {
        int[] loc = new int[2];
        v.getLocationInWindow(loc);
        waterOverlay.spawnAppLaunchSplash(loc[0] + v.getWidth() * 0.5f,
                loc[1] + v.getHeight() * 0.45f, app.accentColor);
        v.animate().scaleX(1.16f).scaleY(1.16f).setDuration(90)
                .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(100).start()).start();

        mainHandler.postDelayed(() -> {
            try {
                Intent i = new Intent(Intent.ACTION_MAIN);
                i.addCategory(Intent.CATEGORY_LAUNCHER);
                i.setComponent(app.componentName);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                startActivity(i);
            } catch (Throwable t) {
                try {
                    Intent fallback = getPackageManager().getLaunchIntentForPackage(app.packageName);
                    if (fallback != null) startActivity(fallback);
                    else Toast.makeText(this, "Cannot open " + app.label, Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) {
                    Toast.makeText(this, "Cannot open " + app.label, Toast.LENGTH_SHORT).show();
                }
            }
        }, 55);
    }

    private void showAppContextMenu(AppInfo app, boolean isDock) {
        List<String> items = new ArrayList<>();
        items.add("Open " + app.label);
        items.add(isDock ? "Remove from Dock" : "Pin to Dock");
        items.add("App Info");
        if (!app.isSystemApp) items.add("Uninstall");

        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(app.label)
                .setItems(items.toArray(new String[0]), (d, which) -> {
                    String choice = items.get(which);
                    if (choice.startsWith("Open ")) {
                        try {
                            Intent i = new Intent(Intent.ACTION_MAIN);
                            i.addCategory(Intent.CATEGORY_LAUNCHER);
                            i.setComponent(app.componentName);
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(i);
                        } catch (Throwable ignored) {}
                    } else if (choice.equals("Pin to Dock")) {
                        if (dockApps.size() >= prefs.getDockCount()) dockApps.remove(dockApps.size() - 1);
                        dockApps.add(0, app);
                        AppRepository.saveDockOrder(this, dockApps);
                        rebuildPages();
                    } else if (choice.equals("Remove from Dock")) {
                        dockApps.remove(app);
                        AppRepository.saveDockOrder(this, dockApps);
                        rebuildPages();
                    } else if (choice.equals("App Info")) {
                        try {
                            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:" + app.packageName));
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(i);
                        } catch (Throwable ignored) {}
                    } else if (choice.equals("Uninstall")) {
                        try {
                            Intent i = new Intent(Intent.ACTION_DELETE,
                                    Uri.parse("package:" + app.packageName));
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(i);
                        } catch (Throwable ignored) {}
                    }
                }).show();
    }

    private void showQuickCustomizeMenu() {
        String[] options = {
                "Liquid Glass Settings",
                "Switch Depth Wallpaper",
                "Switch Glass Icon Style",
                "Switch Water Drop Transition",
                "Set as Default Launcher",
                "Refresh All Apps & Icons"
        };
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Liquid Glass Home")
                .setItems(options, (d, which) -> {
                    switch (which) {
                        case 0:
                            openSettings();
                            break;
                        case 1:
                            prefs.setWallpaperMode((prefs.getWallpaperMode() + 1) % 6);
                            prefs.bumpSettingsVersion();
                            applyVisualPrefs();
                            rebuildPages();
                            break;
                        case 2:
                            prefs.setIconStyle((prefs.getIconStyle() + 1) % 3);
                            prefs.bumpSettingsVersion();
                            LiquidGlassIconEngine.get(this).clearCache();
                            rebuildPages();
                            break;
                        case 3:
                            prefs.setTransitionStyle((prefs.getTransitionStyle() + 1) % 5);
                            prefs.bumpSettingsVersion();
                            pagerView.setTransitionStyle(prefs.getTransitionStyle());
                            break;
                        case 4:
                            requestDefaultLauncher(this);
                            break;
                        case 5:
                            LiquidGlassIconEngine.get(this).clearCache();
                            reloadAppsAsync();
                            Toast.makeText(this, "Refreshing glass icons…", Toast.LENGTH_SHORT).show();
                            break;
                    }
                }).show();
    }

    private void buildSearchOverlay() {
        searchOverlay = new FrameLayout(this);
        searchOverlay.setVisibility(View.GONE);
        searchOverlay.setBackgroundColor(Color.argb(198, 4, 12, 10));

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(Color.argb(95, 255, 255, 255));
        barBg.setCornerRadius(dp(26));
        barBg.setStroke(dp(1), Color.argb(165, 255, 255, 255));
        bar.setBackground(barBg);
        bar.setPadding(dp(16), dp(4), dp(12), dp(4));

        searchInput = new EditText(this);
        searchInput.setHint(R.string.search_hint);
        searchInput.setHintTextColor(Color.argb(175, 220, 240, 232));
        searchInput.setTextColor(Color.WHITE);
        searchInput.setBackgroundColor(Color.TRANSPARENT);
        searchInput.setSingleLine(true);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                populateSearchResults(s != null ? s.toString() : "");
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        TextView closeBtn = makeGlassPillButton("✕");
        closeBtn.setOnClickListener(v -> closeSearchOverlay());
        bar.addView(searchInput, new LinearLayout.LayoutParams(0, dp(42), 1f));
        bar.addView(closeBtn, new LinearLayout.LayoutParams(dp(40), dp(34)));

        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.bottomMargin = dp(12);
        panel.addView(bar, bLp);

        ScrollView scroller = new ScrollView(this);
        searchResultsGrid = new GridLayout(this);
        searchResultsGrid.setColumnCount(4);
        scroller.addView(searchResultsGrid, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        panel.addView(scroller, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        searchOverlay.addView(panel, matchParent());
    }

    private void openSearchOverlay() {
        searchOverlay.setVisibility(View.VISIBLE);
        searchInput.setText("");
        populateSearchResults("");
        searchInput.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
    }

    private void closeSearchOverlay() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        searchOverlay.setVisibility(View.GONE);
    }

    private void populateSearchResults(String query) {
        searchResultsGrid.removeAllViews();
        int cols = Math.min(4, prefs.getGridCols());
        searchResultsGrid.setColumnCount(cols);
        String q = query.trim().toLowerCase(Locale.ROOT);
        int cellW = (getResources().getDisplayMetrics().widthPixels - dp(28)) / cols;
        int iconPx = Math.min(cellW - dp(18), dp(58));

        for (AppInfo app : allApps) {
            if (!q.isEmpty() && !app.label.toLowerCase(Locale.ROOT).contains(q)
                    && !app.packageName.toLowerCase(Locale.ROOT).contains(q)) continue;
            GlassIconView iv = new GlassIconView(this, app, iconPx, true,
                    prefs.isIconGlowEnabled(), 0.55f, 0.45f, false, false, true);
            iv.setOnClickListener(v -> {
                closeSearchOverlay();
                launchAppWithSplash(v, app);
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = cellW;
            lp.height = dp(100);
            lp.setGravity(Gravity.CENTER);
            searchResultsGrid.addView(iv, lp);
        }
    }

    private void openSettings() {
        Intent i = new Intent(this, SettingsActivity.class);
        startActivity(i);
    }

    public static void requestDefaultLauncher(Activity act) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                RoleManager rm = (RoleManager) act.getSystemService(Context.ROLE_SERVICE);
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)
                        && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                    act.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 101);
                    return;
                }
            }
            Intent intent = new Intent(Settings.ACTION_HOME_SETTINGS);
            act.startActivity(intent);
        } catch (Throwable t) {
            Toast.makeText(act, "Open Settings → Apps → Default apps → Home app", Toast.LENGTH_LONG).show();
        }
    }

    private void expandNotificationShade() {
        try {
            Object service = getSystemService("statusbar");
            if (service != null) {
                Class<?> statusBarMgr = Class.forName("android.app.StatusBarManager");
                Method expand = statusBarMgr.getMethod("expandNotificationsPanel");
                expand.invoke(service);
            }
        } catch (Throwable ignored) {
        }
    }

    private void initSensors() {
        try {
            sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
            if (sensorManager != null) {
                parallaxSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
                if (parallaxSensor != null) {
                    usingRotationVector = true;
                } else {
                    // Guaranteed safe fallback for Realme C-series phones without gyroscope!
                    parallaxSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
                    usingRotationVector = false;
                }
            }
        } catch (Throwable ignored) {
            sensorManager = null;
            parallaxSensor = null;
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!prefs.isParallaxEnabled() || event == null || event.values == null) return;
        float tx = 0f, ty = 0f;
        try {
            if (usingRotationVector && event.values.length >= 3) {
                float[] rot = new float[9];
                SensorManager.getRotationMatrixFromVector(rot, event.values);
                float[] ori = new float[3];
                SensorManager.getOrientation(rot, ori);
                tx = ori[2] * 2.2f; // roll
                ty = ori[1] * 2.0f; // pitch
            } else if (event.values.length >= 2) {
                tx = -event.values[0] / 5.5f;
                ty = (event.values[1] - 4.5f) / 5.5f;
            }
            if (!hasBaseTilt) {
                baseTiltX = tx;
                baseTiltY = ty;
                hasBaseTilt = true;
            }
            // Slowly re-center baseline so natural hand tilt always feels centered
            baseTiltX += (tx - baseTiltX) * 0.015f;
            baseTiltY += (ty - baseTiltY) * 0.015f;
            float rx = Math.max(-1f, Math.min(1f, tx - baseTiltX));
            float ry = Math.max(-1f, Math.min(1f, ty - baseTiltY));

            wallpaperView.setTilt(rx, ry);
            if (activeClockView != null) activeClockView.setTilt(rx, ry);

            float strength = prefs.getParallaxStrength() / 100f;
            if (iconsTiltLayer != null && !prefs.isLiteMode()) {
                iconsTiltLayer.setTranslationX(rx * dp(7) * strength);
                iconsTiltLayer.setTranslationY(ry * dp(5) * strength);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        // Non-blocking global water drop touch ripple on every single touch & drag!
        if (waterOverlay != null) {
            waterOverlay.handleGlobalTouch(ev);
        }
        return super.dispatchTouchEvent(ev);
    }

    private void registerPackageReceiver() {
        packageReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null || intent.getAction() == null) return;
                reloadAppsAsync();
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addDataScheme("package");
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(packageReceiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(packageReceiver, filter);
            }
            receiverRegistered = true;
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sensorManager != null && parallaxSensor != null && prefs.isParallaxEnabled()) {
            try {
                sensorManager.registerListener(this, parallaxSensor, SensorManager.SENSOR_DELAY_UI);
            } catch (Throwable ignored) {}
        }
        if (prefs.getSettingsVersion() != lastSettingsVersion) {
            lastSettingsVersion = prefs.getSettingsVersion();
            LiquidGlassIconEngine.get(this).clearCache();
            applyVisualPrefs();
            reloadAppsAsync();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensorManager != null) {
            try { sensorManager.unregisterListener(this); } catch (Throwable ignored) {}
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (receiverRegistered && packageReceiver != null) {
            try { unregisterReceiver(packageReceiver); } catch (Throwable ignored) {}
            receiverRegistered = false;
        }
        bgExec.shutdownNow();
    }

    @Override
    public void onBackPressed() {
        if (searchOverlay != null && searchOverlay.getVisibility() == View.VISIBLE) {
            closeSearchOverlay();
            return;
        }
        if (pagerView != null && pagerView.getCurrentPage() != 0) {
            pagerView.setCurrentPage(0, true);
        }
        // Launchers intentionally don't finish on Back
    }

    private FrameLayout.LayoutParams matchParent() {
        return new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private int dp(int v) {
        return Math.round(v * dp);
    }
}
