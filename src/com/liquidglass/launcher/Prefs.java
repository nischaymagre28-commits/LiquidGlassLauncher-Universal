package com.liquidglass.launcher;

import android.content.Context;
import android.content.SharedPreferences;

public class Prefs {
    private static final String PREF_NAME = "liquid_glass_prefs";
    private static Prefs sInstance;
    private final SharedPreferences sp;

    // Icon Style
    public static final int ICON_STYLE_OBSIDIAN = 0; // Matches '+' and '-' dark obsidian glass spheres in reference
    public static final int ICON_STYLE_CRYSTAL = 1;  // Matches '=' glowing colored jewel glass in reference
    public static final int ICON_STYLE_CLEAR = 2;    // Ultra-transparent liquid glass sphere

    // Icon Shape
    public static final int SHAPE_ORB = 0;           // Pure sphere orb
    public static final int SHAPE_SQUIRCLE = 1;      // Rounded liquid squircle
    public static final int SHAPE_CAPSULE = 2;       // Tall pill crystal like '=' icon
    public static final int SHAPE_HEXAGON = 3;       // Crystal hexagon

    // Glyph Style
    public static final int GLYPH_CHROME = 0;        // Frosted silver-white 3D embossed chrome (photo exact)
    public static final int GLYPH_TINTED = 1;        // Vibrant app-color embossed glass glyph

    // Wallpapers
    public static final int WP_EMERALD_DEPTH = 0;
    public static final int WP_OCEAN_DEPTH = 1;
    public static final int WP_AMETHYST_DEPTH = 2;
    public static final int WP_AURORA_LIVE = 3;
    public static final int WP_SUNSET_LIVE = 4;
    public static final int WP_SYSTEM = 5;

    // Transitions
    public static final int TRANS_WATER_DROP = 0;
    public static final int TRANS_LIQUID_WAVE = 1;
    public static final int TRANS_DEPTH_GLASS = 2;
    public static final int TRANS_RIPPLE_ZOOM = 3;
    public static final int TRANS_BUBBLE_CASCADE = 4;

    // Clock Style
    public static final int CLOCK_DEPTH_BIG = 0;
    public static final int CLOCK_LIQUID_MINIMAL = 1;
    public static final int CLOCK_COMPACT_PILL = 2;

    private Prefs(Context ctx) {
        sp = ctx.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static synchronized Prefs get(Context ctx) {
        if (sInstance == null) {
            sInstance = new Prefs(ctx);
        }
        return sInstance;
    }

    public int getIconStyle() { return sp.getInt("icon_style", ICON_STYLE_OBSIDIAN); }
    public void setIconStyle(int v) { sp.edit().putInt("icon_style", v).apply(); }

    public int getIconShape() { return sp.getInt("icon_shape", SHAPE_ORB); }
    public void setIconShape(int v) { sp.edit().putInt("icon_shape", v).apply(); }

    public int getGlyphStyle() { return sp.getInt("glyph_style", GLYPH_CHROME); }
    public void setGlyphStyle(int v) { sp.edit().putInt("glyph_style", v).apply(); }

    public int getIconSizePct() { return sp.getInt("icon_size_pct", 100); } // 75..125
    public void setIconSizePct(int v) { sp.edit().putInt("icon_size_pct", v).apply(); }

    public boolean isIconGlowEnabled() { return sp.getBoolean("icon_glow", true); }
    public void setIconGlowEnabled(boolean v) { sp.edit().putBoolean("icon_glow", v).apply(); }

    public int getGlowIntensity() { return sp.getInt("glow_intensity", 72); } // 0..100
    public void setGlowIntensity(int v) { sp.edit().putInt("glow_intensity", v).apply(); }

    public int getGlowSpeed() { return sp.getInt("glow_speed", 55); } // 10..100
    public void setGlowSpeed(int v) { sp.edit().putInt("glow_speed", v).apply(); }

    public boolean isIconShimmerEnabled() { return sp.getBoolean("icon_shimmer", true); }
    public void setIconShimmerEnabled(boolean v) { sp.edit().putBoolean("icon_shimmer", v).apply(); }

    public boolean isIconFloatEnabled() { return sp.getBoolean("icon_float", true); }
    public void setIconFloatEnabled(boolean v) { sp.edit().putBoolean("icon_float", v).apply(); }

    public boolean isShowLabels() { return sp.getBoolean("show_labels", true); }
    public void setShowLabels(boolean v) { sp.edit().putBoolean("show_labels", v).apply(); }

    public int getGridCols() { return clamp(sp.getInt("grid_cols", 4), 3, 5); }
    public void setGridCols(int v) { sp.edit().putInt("grid_cols", clamp(v, 3, 5)).apply(); }

    public int getGridRows() { return clamp(sp.getInt("grid_rows", 5), 4, 6); }
    public void setGridRows(int v) { sp.edit().putInt("grid_rows", clamp(v, 4, 6)).apply(); }

    public boolean isShowDock() { return sp.getBoolean("show_dock", true); }
    public void setShowDock(boolean v) { sp.edit().putBoolean("show_dock", v).apply(); }

    public int getDockCount() { return clamp(sp.getInt("dock_count", 4), 4, 5); }
    public void setDockCount(int v) { sp.edit().putInt("dock_count", clamp(v, 4, 5)).apply(); }

    public int getDockOpacity() { return sp.getInt("dock_opacity", 38); } // 10..85
    public void setDockOpacity(int v) { sp.edit().putInt("dock_opacity", v).apply(); }

    public int getWallpaperMode() { return sp.getInt("wallpaper_mode", WP_EMERALD_DEPTH); }
    public void setWallpaperMode(int v) { sp.edit().putInt("wallpaper_mode", v).apply(); }

    public boolean isParallaxEnabled() { return sp.getBoolean("parallax_enabled", true); }
    public void setParallaxEnabled(boolean v) { sp.edit().putBoolean("parallax_enabled", v).apply(); }

    public int getParallaxStrength() { return sp.getInt("parallax_strength", 70); } // 0..100
    public void setParallaxStrength(int v) { sp.edit().putInt("parallax_strength", v).apply(); }

    public boolean isShowClock() { return sp.getBoolean("show_clock", true); }
    public void setShowClock(boolean v) { sp.edit().putBoolean("show_clock", v).apply(); }

    public int getClockStyle() { return sp.getInt("clock_style", CLOCK_DEPTH_BIG); }
    public void setClockStyle(int v) { sp.edit().putInt("clock_style", v).apply(); }

    public boolean isClock24Hour() { return sp.getBoolean("clock_24h", false); }
    public void setClock24Hour(boolean v) { sp.edit().putBoolean("clock_24h", v).apply(); }

    public boolean isClockDepthOverlap() { return sp.getBoolean("clock_depth_overlap", true); }
    public void setClockDepthOverlap(boolean v) { sp.edit().putBoolean("clock_depth_overlap", v).apply(); }

    public boolean isWaterDropTouchEnabled() { return sp.getBoolean("water_touch", true); }
    public void setWaterDropTouchEnabled(boolean v) { sp.edit().putBoolean("water_touch", v).apply(); }

    public int getWaterDropIntensity() { return sp.getInt("water_intensity", 75); } // 20..100
    public void setWaterDropIntensity(int v) { sp.edit().putInt("water_intensity", v).apply(); }

    public boolean isWaterSplashEnabled() { return sp.getBoolean("water_splash", true); }
    public void setWaterSplashEnabled(boolean v) { sp.edit().putBoolean("water_splash", v).apply(); }

    public int getTransitionStyle() { return sp.getInt("transition_style", TRANS_WATER_DROP); }
    public void setTransitionStyle(int v) { sp.edit().putInt("transition_style", v).apply(); }

    public boolean isLiteMode() { return sp.getBoolean("lite_mode", false); }
    public void setLiteMode(boolean v) { sp.edit().putBoolean("lite_mode", v).apply(); }

    public String getDockOrder() { return sp.getString("dock_order", ""); }
    public void setDockOrder(String csv) { sp.edit().putString("dock_order", csv).apply(); }

    public String getAppOrder() { return sp.getString("app_order", ""); }
    public void setAppOrder(String csv) { sp.edit().putString("app_order", csv).apply(); }

    public int getSettingsVersion() { return sp.getInt("settings_ver", 1); }
    public void bumpSettingsVersion() {
        sp.edit().putInt("settings_ver", getSettingsVersion() + 1).apply();
    }

    public void resetAll() {
        sp.edit().clear().apply();
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
