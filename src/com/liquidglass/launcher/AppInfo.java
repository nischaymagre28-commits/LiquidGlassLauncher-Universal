package com.liquidglass.launcher;

import android.content.ComponentName;
import android.graphics.Bitmap;

public class AppInfo {
    public final String label;
    public final String packageName;
    public final String className;
    public final ComponentName componentName;
    public final boolean isSystemApp;
    public final int androidCategory; // ApplicationInfo.CATEGORY_* or -1
    public int accentColor;
    public String glyphKey;
    public volatile Bitmap glassIcon; // cached lightweight ref for quick bind

    public AppInfo(String label, String packageName, String className,
                   boolean isSystemApp, int androidCategory, int accentColor, String glyphKey) {
        this.label = label != null ? label : packageName;
        this.packageName = packageName;
        this.className = className;
        this.componentName = new ComponentName(packageName, className);
        this.isSystemApp = isSystemApp;
        this.androidCategory = androidCategory;
        this.accentColor = accentColor;
        this.glyphKey = glyphKey;
    }

    public String getKey() {
        return packageName + "/" + className;
    }
}
