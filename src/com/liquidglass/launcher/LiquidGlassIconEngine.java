package com.liquidglass.launcher;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Generates ultra-glossy, photorealistic 3D liquid glass orb icons for EVERY app
 * (system apps + downloaded apps) using the studio-rendered specular glass shell
 * combined with app-color caustic edge lighting and 3D embossed frosted silver glyphs.
 *
 * ZERO outer square background — 100% transparent around the floating glass orb!
 * Uses memory-aware LruCache so Realme C83 never OOMs and Pixel 10a gets razor-sharp icons.
 */
public class LiquidGlassIconEngine {
    private static LiquidGlassIconEngine sInstance;
    private final Context appCtx;
    private final PackageManager pm;
    private final LruCache<String, Bitmap> cache;
    private final ExecutorService executor;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile Bitmap specularShell;
    private final int renderSize;

    public interface Callback {
        void onIconReady(Bitmap bmp, int accentColor);
    }

    private LiquidGlassIconEngine(Context ctx) {
        this.appCtx = ctx.getApplicationContext();
        this.pm = appCtx.getPackageManager();

        ActivityManager am = (ActivityManager) appCtx.getSystemService(Context.ACTIVITY_SERVICE);
        int memMb = am != null ? am.getMemoryClass() : 128;
        // Lean cache sized safely for budget phones (Realme C83) and generous for flagships (Pixel 10a)
        int cacheKb = Math.max(8 * 1024, Math.min(36 * 1024, (memMb * 1024) / 8));
        this.renderSize = memMb >= 256 ? 192 : 144;

        this.cache = new LruCache<String, Bitmap>(cacheKb) {
            @Override
            protected int sizeOf(String key, Bitmap bmp) {
                return Math.max(1, bmp.getByteCount() / 1024);
            }
        };

        int threads = Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() / 2));
        this.executor = Executors.newFixedThreadPool(threads);
        loadSpecularShell();
    }

    public static synchronized LiquidGlassIconEngine get(Context ctx) {
        if (sInstance == null) {
            sInstance = new LiquidGlassIconEngine(ctx);
        }
        return sInstance;
    }

    private void loadSpecularShell() {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            specularShell = BitmapFactory.decodeResource(appCtx.getResources(), R.drawable.glass_orb_specular, opts);
        } catch (Throwable ignored) {
            specularShell = null;
        }
    }

    public void clearCache() {
        cache.evictAll();
    }

    public void loadIcon(final AppInfo app, final Callback cb) {
        final Prefs prefs = Prefs.get(appCtx);
        final int style = prefs.getIconStyle();
        final int shape = prefs.getIconShape();
        final int glyphStyle = prefs.getGlyphStyle();
        final String cacheKey = app.getKey() + "#" + style + "#" + shape + "#" + glyphStyle;

        Bitmap cached = cache.get(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            app.glassIcon = cached;
            cb.onIconReady(cached, app.accentColor);
            return;
        }

        executor.execute(() -> {
            try {
                Bitmap rendered = renderAppGlassIcon(app, style, shape, glyphStyle, renderSize);
                cache.put(cacheKey, rendered);
                app.glassIcon = rendered;
                final int accent = app.accentColor;
                mainHandler.post(() -> cb.onIconReady(rendered, accent));
            } catch (Throwable ignored) {
            }
        });
    }

    /**
     * Renders a single preview orb synchronously (used inside Settings live preview!).
     */
    public Bitmap renderPreview(String glyphKey, int accentColor, int style, int shape, int glyphStyle, int size) {
        AppInfo fake = new AppInfo("Preview", "preview." + glyphKey, "Main", false, -1, accentColor, glyphKey);
        return renderAppGlassIcon(fake, style, shape, glyphStyle, size);
    }

    private static class ExtractedIcon {
        final Bitmap foreground;
        final int color;
        ExtractedIcon(Bitmap fg, int color) {
            this.foreground = fg;
            this.color = color;
        }
    }

    private Bitmap renderAppGlassIcon(AppInfo app, int style, int shape, int glyphStyle, int size) {
        int accent = app.accentColor;
        Bitmap glyphBmp;

        boolean tintedGlyph = (glyphStyle == Prefs.GLYPH_TINTED);
        if (CustomGlyphRenderer.hasCustomGlyph(app.glyphKey)) {
            glyphBmp = CustomGlyphRenderer.renderEmbossedGlyph(app.glyphKey, size, accent, tintedGlyph);
        } else {
            // Dynamic extraction for ANY installed app not in the 55+ custom glyph list
            Drawable rawDrawable = safeLoadAppDrawable(app);
            ExtractedIcon ext = extractCleanForeground(rawDrawable, size, accent);
            if (ext != null && ext.foreground != null) {
                accent = ext.color;
                app.accentColor = accent;
                Bitmap mask = convertToGlyphMask(ext.foreground, size);
                ext.foreground.recycle();
                glyphBmp = CustomGlyphRenderer.applyChromeEmboss(mask, accent, tintedGlyph);
            } else {
                // Clean first-letter fallback monogram in 3D chrome!
                glyphBmp = renderLetterGlyph(app.label, size, accent, tintedGlyph);
            }
        }

        return composeGlassOrb(glyphBmp, accent, style, shape, size);
    }

    private Drawable safeLoadAppDrawable(AppInfo app) {
        try {
            return pm.getActivityIcon(app.componentName);
        } catch (Throwable ignored) {
        }
        try {
            return pm.getApplicationIcon(app.packageName);
        } catch (Throwable ignored) {
        }
        return null;
    }

    private ExtractedIcon extractCleanForeground(Drawable d, int size, int fallbackColor) {
        if (d == null) return null;
        try {
            if (Build.VERSION.SDK_INT >= 26 && d instanceof AdaptiveIconDrawable) {
                AdaptiveIconDrawable aid = (AdaptiveIconDrawable) d;
                // Extract true vibrant brand color from full adaptive icon (background + foreground)
                Bitmap full = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                Canvas fc = new Canvas(full);
                d.setBounds(0, 0, size, size);
                d.draw(fc);
                int brandCol = ColorUtilsX.extractVibrantColor(full, fallbackColor);

                Drawable fg = aid.getForeground();
                if (fg != null) {
                    Bitmap fgBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                    Canvas c = new Canvas(fgBmp);
                    int inset = (int) (size * -0.14f);
                    fg.setBounds(inset, inset, size - inset, size - inset);
                    fg.draw(c);
                    int fgCol = ColorUtilsX.extractVibrantColor(fgBmp, brandCol);
                    int chosen = (fgCol != fallbackColor) ? fgCol : brandCol;
                    full.recycle();
                    return new ExtractedIcon(fgBmp, chosen);
                }
                return new ExtractedIcon(full, brandCol);
            }
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            int pad = (int) (size * 0.14f);
            d.setBounds(pad, pad, size - pad, size - pad);
            d.draw(c);
            int col = ColorUtilsX.extractVibrantColor(bmp, fallbackColor);
            return new ExtractedIcon(bmp, col);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Turns an arbitrary app icon bitmap into a clean centered glyph mask so it
     * can be sculpted into 3D embossed frosted silver chrome inside the glass orb.
     */
    private Bitmap convertToGlyphMask(Bitmap src, int size) {
        int w = src.getWidth();
        int h = src.getHeight();
        int[] pixels = new int[w * h];
        src.getPixels(pixels, 0, w, 0, 0, w, h);

        // Estimate whether icon has a solid opaque square background around edges
        int cornerAlpha = (Color.alpha(pixels[0]) + Color.alpha(pixels[w - 1])
                + Color.alpha(pixels[(h - 1) * w]) + Color.alpha(pixels[h * w - 1])) / 4;
        int cornerColor = pixels[2 * w + 2];
        int cr = Color.red(cornerColor), cg = Color.green(cornerColor), cb = Color.blue(cornerColor);
        boolean solidBg = cornerAlpha > 200;

        int[] out = new int[w * h];
        float cx = w * 0.5f, cy = h * 0.5f;
        float maxR = w * 0.34f; // keep glyph neatly inside the glass sphere!

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int p = pixels[i];
                int a = Color.alpha(p);
                if (a < 40) {
                    out[i] = 0;
                    continue;
                }
                float dist = (float) Math.hypot(x - cx, y - cy);
                if (dist > maxR) {
                    out[i] = 0;
                    continue;
                }
                float softEdge = dist > maxR * 0.88f ? (maxR - dist) / (maxR * 0.12f) : 1f;

                int r = Color.red(p), g = Color.green(p), b = Color.blue(p);
                if (solidBg) {
                    // Remove pixels matching the outer icon background so only the inner logo remains!
                    int diff = Math.abs(r - cr) + Math.abs(g - cg) + Math.abs(b - cb);
                    if (diff < 72) {
                        out[i] = 0;
                        continue;
                    }
                    float maskAlpha = Math.min(1f, (diff - 72f) / 90f) * softEdge;
                    out[i] = Color.argb((int) (maskAlpha * 255), 255, 255, 255);
                } else {
                    // Already transparent foreground logo: keep its crisp silhouette alpha!
                    int lum = (r * 3 + g * 6 + b) / 10;
                    float weight = lum > 22 ? 1f : 0.78f;
                    out[i] = Color.argb((int) (a * weight * softEdge), 255, 255, 255);
                }
            }
        }

        Bitmap mask = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        mask.setPixels(out, 0, w, 0, 0, w, h);

        // Scale down slightly to sit luxuriously inside the orb with breathing room
        Bitmap centered = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cc = new Canvas(centered);
        float scale = 0.84f;
        float offset = size * (1f - scale) * 0.5f;
        RectF dst = new RectF(offset, offset, size - offset, size - offset);
        cc.drawBitmap(mask, null, dst, new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        mask.recycle();
        return centered;
    }

    private Bitmap renderLetterGlyph(String label, int size, int accent, boolean tintedStyle) {
        String letter = (label != null && !label.trim().isEmpty())
                ? label.trim().substring(0, 1).toUpperCase() : "A";
        Bitmap mask = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(mask);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(size * 0.44f);
        Paint.FontMetrics fm = p.getFontMetrics();
        float y = size * 0.5f - (fm.ascent + fm.descent) * 0.5f;
        c.drawText(letter, size * 0.5f, y, p);
        return CustomGlyphRenderer.applyChromeEmboss(mask, accent, tintedStyle);
    }

    private Bitmap composeGlassOrb(Bitmap glyphBmp, int accent, int style, int shape, int size) {
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        float cx = size * 0.5f;
        float cy = size * 0.5f;
        // Sphere occupies 90% of bitmap leaving 5% transparent rim for sparkling glints (NO background box!)
        float r = size * 0.445f;
        int vibrant = ColorUtilsX.boostVibrancy(accent);

        Path clipPath = buildShapePath(cx, cy, r, shape);

        // Save layer clipped tightly to glass shape -> ZERO outer background!
        c.save();
        c.clipPath(clipPath);

        // 1. Glass Body Base
        if (style == Prefs.ICON_STYLE_CRYSTAL) {
            // Vibrant colored crystal jewel (matches the green '=' pill in the reference photo!)
            int deep = ColorUtilsX.blend(vibrant, Color.parseColor("#FF03140D"), 0.42f);
            int bright = ColorUtilsX.lighten(vibrant, 0.22f);
            p.setShader(new RadialGradient(cx - r * 0.25f, cy - r * 0.30f, r * 1.35f,
                    new int[]{ColorUtilsX.withAlpha(bright, 232), ColorUtilsX.withAlpha(vibrant, 215), ColorUtilsX.withAlpha(deep, 245)},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, size, size, p);
        } else if (style == Prefs.ICON_STYLE_CLEAR) {
            // Ultra-transparent liquid crystal glass over wallpaper!
            int softTint = ColorUtilsX.withAlpha(vibrant, 55);
            p.setShader(new RadialGradient(cx, cy - r * 0.25f, r * 1.25f,
                    new int[]{Color.argb(46, 255, 255, 255), softTint, ColorUtilsX.withAlpha(vibrant, 118)},
                    new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, size, size, p);
        } else {
            // OBSIDIAN COLOR GLASS (exact match to '+' and '-' in reference photo!)
            int coreDark = ColorUtilsX.darkenForObsidian(vibrant, 0.14f);
            int midSlate = ColorUtilsX.blend(Color.parseColor("#FF19262B"), coreDark, 0.45f);
            int edgeTint = ColorUtilsX.blend(Color.parseColor("#FF030706"), vibrant, 0.26f);
            p.setShader(new RadialGradient(cx, cy + r * 0.10f, r * 1.15f,
                    new int[]{
                            ColorUtilsX.withAlpha(midSlate, 236),
                            ColorUtilsX.withAlpha(Color.parseColor("#FF081012"), 244),
                            ColorUtilsX.withAlpha(edgeTint, 250)
                    },
                    new float[]{0f, 0.66f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, size, size, p);
        }

        // 2. Vibrant Internal Caustic Light Reflections inside the lower-left and right curved glass walls
        // (This is the secret sauce that gives the exact emerald glow rim on the reference photo's + and -!)
        p.setShader(null);
        Paint caustic = new Paint(Paint.ANTI_ALIAS_FLAG);
        caustic.setStyle(Paint.Style.STROKE);
        caustic.setStrokeCap(Paint.Cap.ROUND);
        // Right internal caustic crescent
        caustic.setStrokeWidth(r * 0.19f);
        caustic.setShader(new LinearGradient(cx + r * 0.3f, cy - r * 0.6f, cx + r * 0.9f, cy + r * 0.8f,
                new int[]{ColorUtilsX.withAlpha(vibrant, 0), ColorUtilsX.withAlpha(vibrant, 225), ColorUtilsX.withAlpha(ColorUtilsX.lighten(vibrant, 0.35f), 195), ColorUtilsX.withAlpha(vibrant, 0)},
                new float[]{0f, 0.38f, 0.68f, 1f}, Shader.TileMode.CLAMP));
        RectF innerOval = new RectF(cx - r * 0.88f, cy - r * 0.88f, cx + r * 0.88f, cy + r * 0.88f);
        c.drawArc(innerOval, -58, 128, false, caustic);
        // Left internal caustic crescent (softer cool bounce)
        caustic.setStrokeWidth(r * 0.14f);
        caustic.setShader(new LinearGradient(cx - r * 0.9f, cy - r * 0.3f, cx - r * 0.3f, cy + r * 0.85f,
                new int[]{ColorUtilsX.withAlpha(vibrant, 0), ColorUtilsX.withAlpha(vibrant, 185), ColorUtilsX.withAlpha(vibrant, 0)},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawArc(innerOval, 108, 92, false, caustic);

        // 3. Soft internal caustic glow pool behind the embossed glyph
        p.setShader(new RadialGradient(cx, cy + r * 0.18f, r * 0.72f,
                new int[]{ColorUtilsX.withAlpha(vibrant, style == Prefs.ICON_STYLE_CRYSTAL ? 140 : 62), Color.TRANSPARENT},
                null, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy + r * 0.18f, r * 0.72f, p);

        // 4. Recessed 3D glossy frosted silver-white chrome glyph!
        p.setShader(null);
        c.drawBitmap(glyphBmp, 0, 0, p);
        glyphBmp.recycle();

        // 5. Studio-rendered photorealistic liquid glass specular highlights & chrome bevel rim!
        if (specularShell != null && !specularShell.isRecycled()) {
            RectF dst = new RectF(cx - r * 1.06f, cy - r * 1.06f, cx + r * 1.06f, cy + r * 1.06f);
            Paint spPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            spPaint.setAlpha(style == Prefs.ICON_STYLE_CLEAR ? 245 : 230);
            c.drawBitmap(specularShell, null, dst, spPaint);
        } else {
            // Crisp procedural fallback glossy specular crescents if asset missing
            drawProceduralGlassHighlights(c, cx, cy, r, vibrant);
        }

        // 6. Crisp outer refractive glass rim
        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1.5f, r * 0.055f));
        rim.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r,
                new int[]{
                        Color.argb(235, 255, 255, 255),
                        ColorUtilsX.withAlpha(ColorUtilsX.lighten(vibrant, 0.55f), 205),
                        Color.argb(175, 210, 235, 245),
                        ColorUtilsX.withAlpha(vibrant, 225)
                },
                new float[]{0f, 0.34f, 0.68f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(clipPath, rim);

        c.restore();

        // 7. Tiny sparkling 4-point star glints right on the outer edge (exact signature detail from photo!)
        drawSparkleGlint(c, cx + r * 0.66f, cy - r * 0.66f, r * 0.16f, Color.WHITE);
        drawSparkleGlint(c, cx - r * 0.80f, cy + r * 0.44f, r * 0.11f, ColorUtilsX.lighten(vibrant, 0.72f));

        return out;
    }

    private Path buildShapePath(float cx, float cy, float r, int shape) {
        Path p = new Path();
        switch (shape) {
            case Prefs.SHAPE_SQUIRCLE: {
                RectF rect = new RectF(cx - r * 0.96f, cy - r * 0.96f, cx + r * 0.96f, cy + r * 0.96f);
                p.addRoundRect(rect, r * 0.60f, r * 0.60f, Path.Direction.CW);
                break;
            }
            case Prefs.SHAPE_CAPSULE: {
                RectF rect = new RectF(cx - r * 0.72f, cy - r * 0.98f, cx + r * 0.72f, cy + r * 0.98f);
                p.addRoundRect(rect, r * 0.72f, r * 0.72f, Path.Direction.CW);
                break;
            }
            case Prefs.SHAPE_HEXAGON: {
                for (int i = 0; i < 6; i++) {
                    double a = Math.toRadians(i * 60 - 30);
                    float x = cx + (float) Math.cos(a) * r * 0.98f;
                    float y = cy + (float) Math.sin(a) * r * 0.98f;
                    if (i == 0) p.moveTo(x, y);
                    else p.lineTo(x, y);
                }
                p.close();
                break;
            }
            default: {
                p.addCircle(cx, cy, r, Path.Direction.CW);
                break;
            }
        }
        return p;
    }

    private void drawProceduralGlassHighlights(Canvas c, float cx, float cy, float r, int vibrant) {
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setShader(new LinearGradient(cx, cy - r * 0.95f, cx, cy - r * 0.10f,
                Color.argb(215, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP));
        c.drawOval(new RectF(cx - r * 0.62f, cy - r * 0.86f, cx + r * 0.62f, cy - r * 0.24f), hp);
        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        bp.setShader(new LinearGradient(cx, cy + r * 0.88f, cx, cy + r * 0.36f,
                ColorUtilsX.withAlpha(ColorUtilsX.lighten(vibrant, 0.7f), 175), Color.TRANSPARENT, Shader.TileMode.CLAMP));
        c.drawOval(new RectF(cx - r * 0.50f, cy + r * 0.44f, cx + r * 0.50f, cy + r * 0.84f), bp);
    }

    private void drawSparkleGlint(Canvas c, float x, float y, float radius, int color) {
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setShader(new RadialGradient(x, y, radius,
                new int[]{Color.argb(255, 255, 255, 255), ColorUtilsX.withAlpha(color, 130), Color.TRANSPARENT},
                new float[]{0f, 0.35f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, radius, glow);

        Paint ray = new Paint(Paint.ANTI_ALIAS_FLAG);
        ray.setColor(Color.argb(220, 255, 255, 255));
        ray.setStrokeWidth(Math.max(1f, radius * 0.10f));
        ray.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(x - radius * 0.85f, y, x + radius * 0.85f, y, ray);
        c.drawLine(x, y - radius * 0.85f, x, y + radius * 0.85f, ray);
    }
}
