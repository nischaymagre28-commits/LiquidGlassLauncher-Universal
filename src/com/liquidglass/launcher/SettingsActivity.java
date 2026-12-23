package com.liquidglass.launcher;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

/**
 * Full Liquid Glass Customization Settings with LIVE real-time glass icon preview
 * and device diagnostics (32/64-bit ABI, Android API, RAM, sensor check).
 */
public class SettingsActivity extends Activity {
    private Prefs prefs;
    private float dp;
    private LinearLayout previewRow;

    private final String[] previewGlyphs = {"calculator", "whatsapp", "youtube", "facebook", "music", "camera"};
    private final int[] previewColors = {
            Color.parseColor("#FF12EB6E"),
            Color.parseColor("#FF1BE86C"),
            Color.parseColor("#FFFF2442"),
            Color.parseColor("#FF1877F2"),
            Color.parseColor("#FFB53BFF"),
            Color.parseColor("#FF9FB4C7")
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        dp = getResources().getDisplayMetrics().density;
        prefs = Prefs.get(this);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Color.parseColor("#FF050D0A"));
        outer.setPadding(dp(14), dp(42), dp(14), dp(18));
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        }
        outer.setOnApplyWindowInsetsListener((v, insets) -> {
            int top, bot;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets sb = insets.getInsets(
                        android.view.WindowInsets.Type.systemBars()
                                | android.view.WindowInsets.Type.displayCutout());
                top = sb.top;
                bot = sb.bottom;
            } else {
                top = insets.getSystemWindowInsetTop();
                bot = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(dp(14), Math.max(dp(28), top + dp(10)), dp(14), Math.max(dp(16), bot + dp(10)));
            return insets;
        });

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(4), 0, dp(4), dp(12));

        TextView back = makePillBtn("←", "#33FFFFFF");
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(38)));

        TextView title = new TextView(this);
        title.setText("  Liquid Glass Settings");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        outer.addView(header);

        // LIVE Glass Icons Preview Card
        LinearLayout previewCard = makeGlassCard();
        TextView pTitle = new TextView(this);
        pTitle.setText("LIVE GLASS ICON PREVIEW");
        pTitle.setTextColor(Color.parseColor("#FF3BF58D"));
        pTitle.setTextSize(11);
        pTitle.setTypeface(Typeface.DEFAULT_BOLD);
        pTitle.setPadding(0, 0, 0, dp(8));
        previewCard.addView(pTitle);

        previewRow = new LinearLayout(this);
        previewRow.setOrientation(LinearLayout.HORIZONTAL);
        previewRow.setGravity(Gravity.CENTER);
        previewCard.addView(previewRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));
        LinearLayout.LayoutParams pcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pcLp.bottomMargin = dp(10);
        outer.addView(previewCard, pcLp);
        refreshPreview();

        // Scrollable customization cards
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        // 1. Glass Icons Section
        LinearLayout iconCard = makeSectionCard(list, "LIQUID GLASS ICONS");
        addChoiceRow(iconCard, "Icon Glass Style",
                new String[]{"Obsidian Color (+ / -)", "Crystal Jewel (=)", "Clear Liquid Glass"},
                prefs.getIconStyle(), v -> {
                    prefs.setIconStyle(v);
                    markChanged();
                    refreshPreview();
                });
        addChoiceRow(iconCard, "Icon Shape",
                new String[]{"Sphere Orb", "Soft Squircle", "Crystal Pill", "Hexagon Crystal"},
                prefs.getIconShape(), v -> {
                    prefs.setIconShape(v);
                    markChanged();
                    refreshPreview();
                });
        addChoiceRow(iconCard, "Inner Glyph Finish",
                new String[]{"Frosted Chrome Silver", "Tinted Color Glass"},
                prefs.getGlyphStyle(), v -> {
                    prefs.setGlyphStyle(v);
                    markChanged();
                    refreshPreview();
                });
        addSliderRow(iconCard, "Icon Size", 75, 125, prefs.getIconSizePct(), "%", v -> {
            prefs.setIconSizePct(v);
            markChanged();
        });
        addToggleRow(iconCard, "App-Color Glow Halo", prefs.isIconGlowEnabled(), v -> {
            prefs.setIconGlowEnabled(v);
            markChanged();
            refreshPreview();
        });
        addSliderRow(iconCard, "Glow Intensity", 0, 100, prefs.getGlowIntensity(), "%", v -> {
            prefs.setGlowIntensity(v);
            markChanged();
        });
        addSliderRow(iconCard, "Glow Animation Speed", 10, 100, prefs.getGlowSpeed(), "%", v -> {
            prefs.setGlowSpeed(v);
            markChanged();
        });
        addToggleRow(iconCard, "Sparkle Shimmer Glint", prefs.isIconShimmerEnabled(), v -> {
            prefs.setIconShimmerEnabled(v);
            markChanged();
        });
        addToggleRow(iconCard, "Floating Micro-Animation", prefs.isIconFloatEnabled(), v -> {
            prefs.setIconFloatEnabled(v);
            markChanged();
        });
        addToggleRow(iconCard, "Show App Names", prefs.isShowLabels(), v -> {
            prefs.setShowLabels(v);
            markChanged();
        });

        // 2. Depth Wallpaper & 3D Parallax
        LinearLayout wpCard = makeSectionCard(list, "DEPTH WALLPAPER & 3D PARALLAX");
        addChoiceRow(wpCard, "Wallpaper Theme",
                new String[]{
                        "Emerald Obsidian 3D",
                        "Deep Ocean Aqua 3D",
                        "Cosmic Amethyst 3D",
                        "Aurora Live Glass",
                        "Sunset Molten Live",
                        "System Live Wallpaper"
                },
                prefs.getWallpaperMode(), v -> {
                    prefs.setWallpaperMode(v);
                    markChanged();
                });
        addToggleRow(wpCard, "3D Tilt Parallax Effect", prefs.isParallaxEnabled(), v -> {
            prefs.setParallaxEnabled(v);
            markChanged();
        });
        addSliderRow(wpCard, "3D Depth Strength", 0, 100, prefs.getParallaxStrength(), "%", v -> {
            prefs.setParallaxStrength(v);
            markChanged();
        });

        // 3. Live Depth Clock
        LinearLayout clkCard = makeSectionCard(list, "LIVE DEPTH CLOCK");
        addToggleRow(clkCard, "Show Depth Clock", prefs.isShowClock(), v -> {
            prefs.setShowClock(v);
            markChanged();
        });
        addChoiceRow(clkCard, "Clock Style",
                new String[]{"Depth Glass Big", "Liquid Minimal", "Compact Glass Pill"},
                prefs.getClockStyle(), v -> {
                    prefs.setClockStyle(v);
                    markChanged();
                });
        addToggleRow(clkCard, "24-Hour Time Format", prefs.isClock24Hour(), v -> {
            prefs.setClock24Hour(v);
            markChanged();
        });
        addToggleRow(clkCard, "Depth Orb Overlap", prefs.isClockDepthOverlap(), v -> {
            prefs.setClockDepthOverlap(v);
            markChanged();
        });

        // 4. Water Drop Touch & Scroll Transitions
        LinearLayout waterCard = makeSectionCard(list, "WATER DROP EFFECTS & TRANSITIONS");
        addToggleRow(waterCard, "Touch Water Drop Ripple", prefs.isWaterDropTouchEnabled(), v -> {
            prefs.setWaterDropTouchEnabled(v);
            markChanged();
        });
        addToggleRow(waterCard, "Water Splash Droplets", prefs.isWaterSplashEnabled(), v -> {
            prefs.setWaterSplashEnabled(v);
            markChanged();
        });
        addSliderRow(waterCard, "Water Drop Intensity", 20, 100, prefs.getWaterDropIntensity(), "%", v -> {
            prefs.setWaterDropIntensity(v);
            markChanged();
        });
        addChoiceRow(waterCard, "Page Scroll Transition",
                new String[]{
                        "Water Drop Elastic",
                        "Liquid Wave",
                        "3D Glass Depth",
                        "Ripple Zoom",
                        "Bubble Cascade"
                },
                prefs.getTransitionStyle(), v -> {
                    prefs.setTransitionStyle(v);
                    markChanged();
                });

        // 5. Home Screen Layout (No App Drawer!)
        LinearLayout gridCard = makeSectionCard(list, "HOME SCREEN & DOCK (NO APP DRAWER)");
        addChoiceRow(gridCard, "Grid Columns",
                new String[]{"3 Columns", "4 Columns", "5 Columns"},
                prefs.getGridCols() - 3, v -> {
                    prefs.setGridCols(v + 3);
                    markChanged();
                });
        addChoiceRow(gridCard, "Grid Rows",
                new String[]{"4 Rows", "5 Rows", "6 Rows"},
                prefs.getGridRows() - 4, v -> {
                    prefs.setGridRows(v + 4);
                    markChanged();
                });
        addToggleRow(gridCard, "Show Liquid Glass Dock", prefs.isShowDock(), v -> {
            prefs.setShowDock(v);
            markChanged();
        });
        addChoiceRow(gridCard, "Dock Icons Count",
                new String[]{"4 Icons", "5 Icons"},
                prefs.getDockCount() - 4, v -> {
                    prefs.setDockCount(v + 4);
                    markChanged();
                });
        addSliderRow(gridCard, "Dock Glass Opacity", 10, 85, prefs.getDockOpacity(), "%", v -> {
            prefs.setDockOpacity(v);
            markChanged();
        });
        addToggleRow(gridCard, "Battery Saver / Lite Mode", prefs.isLiteMode(), v -> {
            prefs.setLiteMode(v);
            markChanged();
        });

        // 6. Actions
        LinearLayout actCard = makeSectionCard(list, "ACTIONS");
        addActionButton(actCard, "Set as Default Launcher", "#FF14B85A",
                () -> HomeActivity.requestDefaultLauncher(this));
        addActionButton(actCard, "Refresh All Apps & Icons", "#FF1E6BFF", () -> {
            LiquidGlassIconEngine.get(this).clearCache();
            markChanged();
            Toast.makeText(this, "Icon cache refreshed!", Toast.LENGTH_SHORT).show();
        });
        addActionButton(actCard, "Reset All Settings", "#66FF3B5C", () -> {
            prefs.resetAll();
            markChanged();
            Toast.makeText(this, "Settings reset to default", Toast.LENGTH_SHORT).show();
            recreate();
        });

        // 7. Device & Compatibility Info Card (helps verify Pixel 10a + Realme C83!)
        LinearLayout diagCard = makeSectionCard(list, "DEVICE & COMPATIBILITY");
        TextView infoTv = new TextView(this);
        infoTv.setText(buildDeviceInfo());
        infoTv.setTextColor(Color.parseColor("#FFC8E2D6"));
        infoTv.setTextSize(12);
        infoTv.setTypeface(Typeface.MONOSPACE);
        diagCard.addView(infoTv);

        File crashFile = new File(getFilesDir(), LiquidGlassApp.CRASH_LOG_FILE);
        if (crashFile.exists()) {
            addActionButton(diagCard, "View Last Crash Log", "#44FFFFFF", () -> showCrashLog(crashFile));
        }

        scroll.addView(list, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        outer.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(outer);
    }

    private void refreshPreview() {
        previewRow.removeAllViews();
        LiquidGlassIconEngine engine = LiquidGlassIconEngine.get(this);
        int size = dp(96);
        int style = prefs.getIconStyle();
        int shape = prefs.getIconShape();
        int gStyle = prefs.getGlyphStyle();
        for (int i = 0; i < previewGlyphs.length; i++) {
            ImageView iv = new ImageView(this);
            Bitmap b = engine.renderPreview(previewGlyphs[i], previewColors[i], style, shape, gStyle, size);
            iv.setImageBitmap(b);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(54), 1f);
            lp.leftMargin = dp(2);
            lp.rightMargin = dp(2);
            previewRow.addView(iv, lp);
        }
    }

    private String buildDeviceInfo() {
        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        int memMb = am != null ? am.getMemoryClass() : 0;
        SensorManager sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        boolean hasGyro = sm != null && sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null;
        boolean hasAccel = sm != null && sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null;
        String abis = (Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0)
                ? String.join(", ", Build.SUPPORTED_ABIS) : Build.CPU_ABI;

        return "Phone: " + Build.MANUFACTURER + " " + Build.MODEL + "\n"
                + "Android: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")\n"
                + "Architecture: Universal 32 & 64-bit\n"
                + "Device ABIs: " + abis + "\n"
                + "Heap Class: " + memMb + " MB\n"
                + "3D Sensors: " + (hasGyro ? "Rotation Vector" : (hasAccel ? "Accelerometer" : "None"));
    }

    private void showCrashLog(File f) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        } catch (Throwable ignored) {}
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Last Crash Log")
                .setMessage(sb.toString())
                .setPositiveButton("Close", null)
                .show();
    }

    private void markChanged() {
        prefs.bumpSettingsVersion();
    }

    private LinearLayout makeGlassCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(46, 255, 255, 255), Color.argb(26, 16, 40, 32)});
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), Color.argb(85, 255, 255, 255));
        card.setBackground(bg);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        return card;
    }

    private LinearLayout makeSectionCard(LinearLayout parent, String title) {
        LinearLayout card = makeGlassCard();
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(Color.parseColor("#FF39F287"));
        tv.setTextSize(11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, 0, 0, dp(8));
        card.addView(tv);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        parent.addView(card, lp);
        return card;
    }

    private interface IntCb { void onPick(int v); }
    private interface BoolCb { void onToggle(boolean v); }

    private void addChoiceRow(LinearLayout card, String label, String[] options, int current, IntCb cb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));

        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(Color.WHITE);
        l.setTextSize(14);
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int safeIdx = Math.max(0, Math.min(options.length - 1, current));
        TextView val = makePillBtn(options[safeIdx] + " ▾", "#331CE87A");
        val.setOnClickListener(v -> new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(label)
                .setItems(options, (d, which) -> {
                    val.setText(options[which] + " ▾");
                    cb.onPick(which);
                }).show());
        row.addView(val, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));
        card.addView(row);
    }

    private void addToggleRow(LinearLayout card, String label, boolean initial, BoolCb cb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));

        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(Color.WHITE);
        l.setTextSize(14);
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(initial);
        sw.setOnCheckedChangeListener((b, isChecked) -> cb.onToggle(isChecked));
        row.addView(sw);
        card.addView(row);
    }

    private void addSliderRow(LinearLayout card, String label, int min, int max, int initial, String unit, IntCb cb) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, dp(6), 0, dp(6));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(Color.WHITE);
        l.setTextSize(14);
        TextView vText = new TextView(this);
        vText.setText(initial + unit);
        vText.setTextColor(Color.parseColor("#FF78FFB5"));
        vText.setTextSize(13);
        top.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(vText);
        col.addView(top);

        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(Math.max(0, Math.min(max - min, initial - min)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int actual = min + progress;
                vText.setText(actual + unit);
                if (fromUser) cb.onPick(actual);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        col.addView(sb);
        card.addView(col);
    }

    private void addActionButton(LinearLayout card, String label, String colorHex, Runnable action) {
        TextView b = makePillBtn(label, colorHex);
        b.setTextSize(14);
        b.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp.topMargin = dp(8);
        card.addView(b, lp);
    }

    private TextView makePillBtn(String text, String bgHex) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(12.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(12), 0, dp(12), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgHex));
        bg.setCornerRadius(dp(19));
        bg.setStroke(dp(1), Color.argb(110, 255, 255, 255));
        tv.setBackground(bg);
        return tv;
    }

    private int dp(int v) {
        return Math.round(v * dp);
    }
}
