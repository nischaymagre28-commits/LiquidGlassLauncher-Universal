package com.liquidglass.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import java.util.Random;

/**
 * Multi-layer 3D Depth Wallpaper view:
 * - Renders 3 studio-rendered liquid glass depth wallpapers (Emerald, Ocean, Amethyst),
 *   2 live animated aurora/sunset glass shaders, OR completely transparent to reveal
 *   the Android system live wallpaper safely with zero storage permission!
 * - Smoothly shifts background, midground caustic rays, and foreground floating glass
 *   bubbles in 3D parallax driven by device tilt (gyroscope/accelerometer) + page scroll.
 */
public class DepthWallpaperView extends View {
    private int mode = Prefs.WP_EMERALD_DEPTH;
    private Bitmap wpBitmap;
    private int loadedWpMode = -1;

    private float tiltX = 0f, tiltY = 0f;         // -1..1
    private float targetTiltX = 0f, targetTiltY = 0f;
    private float scrollFraction = 0f;            // 0..1 across pages
    private float parallaxStrength = 0.7f;
    private boolean liteMode = false;
    private float animTime = 0f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint bubblePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF dstRect = new RectF();

    private static class FloatingBubble {
        float nx, ny, radiusFactor, speed, phase, depth;
        FloatingBubble(float nx, float ny, float r, float sp, float ph, float d) {
            this.nx = nx; this.ny = ny; this.radiusFactor = r;
            this.speed = sp; this.phase = ph; this.depth = d;
        }
    }

    private final FloatingBubble[] bubbles = new FloatingBubble[14];
    private long lastFrameNs = 0;

    public DepthWallpaperView(Context ctx) {
        super(ctx);
        Random rng = new Random(42);
        for (int i = 0; i < bubbles.length; i++) {
            float depth = 0.35f + (i / (float) bubbles.length) * 0.95f;
            bubbles[i] = new FloatingBubble(
                    rng.nextFloat(),
                    rng.nextFloat(),
                    0.018f + rng.nextFloat() * 0.055f,
                    0.004f + rng.nextFloat() * 0.009f,
                    rng.nextFloat() * 6.283f,
                    depth
            );
        }
    }

    public void applyPrefs(Prefs p) {
        this.mode = p.getWallpaperMode();
        this.parallaxStrength = p.isParallaxEnabled() ? p.getParallaxStrength() / 100f : 0f;
        this.liteMode = p.isLiteMode();
        ensureWallpaperLoaded();
        invalidate();
    }

    public void setTilt(float tx, float ty) {
        this.targetTiltX = Math.max(-1f, Math.min(1f, tx));
        this.targetTiltY = Math.max(-1f, Math.min(1f, ty));
    }

    public void setScrollFraction(float fraction) {
        this.scrollFraction = fraction;
    }

    private void ensureWallpaperLoaded() {
        if (mode == loadedWpMode) return;
        if (wpBitmap != null && !wpBitmap.isRecycled()) {
            wpBitmap.recycle();
            wpBitmap = null;
        }
        loadedWpMode = mode;
        int resId = 0;
        if (mode == Prefs.WP_EMERALD_DEPTH) resId = R.drawable.depth_wp_emerald;
        else if (mode == Prefs.WP_OCEAN_DEPTH) resId = R.drawable.depth_wp_ocean;
        else if (mode == Prefs.WP_AMETHYST_DEPTH) resId = R.drawable.depth_wp_amethyst;
        if (resId != 0) {
            try {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inPreferredConfig = Bitmap.Config.RGB_565; // ultra-light memory on Realme C83!
                wpBitmap = BitmapFactory.decodeResource(getResources(), resId, opts);
            } catch (Throwable ignored) {
                wpBitmap = null;
            }
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (wpBitmap != null && !wpBitmap.isRecycled()) {
            wpBitmap.recycle();
            wpBitmap = null;
            loadedWpMode = -1;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        long now = System.nanoTime();
        float dt = lastFrameNs == 0 ? 0.016f : Math.min(0.05f, (now - lastFrameNs) / 1_000_000_000f);
        lastFrameNs = now;
        animTime += dt;

        // Smooth exponential damping for silky 3D tilt motion
        tiltX += (targetTiltX - tiltX) * Math.min(1f, dt * 8f);
        tiltY += (targetTiltY - tiltY) * Math.min(1f, dt * 8f);

        float maxShiftX = w * 0.08f * parallaxStrength;
        float maxShiftY = h * 0.055f * parallaxStrength;
        float scrollShiftX = (scrollFraction - 0.5f) * w * 0.09f * parallaxStrength;
        float ox = -tiltX * maxShiftX - scrollShiftX;
        float oy = -tiltY * maxShiftY;

        if (mode == Prefs.WP_SYSTEM) {
            // Leave transparent so Android live system wallpaper shows through natively!
            // Add subtle depth vignette & gentle floating bubbles for liquid glass cohesion
            drawSubtleOverlayBubbles(canvas, w, h, ox, oy, Color.parseColor("#FF78FFE0"), 0.25f);
            if (!liteMode) postInvalidateDelayed(33);
            return;
        }

        if (wpBitmap != null && !wpBitmap.isRecycled()) {
            // Scale up ~18% so parallax shifting never reveals black borders!
            float scale = Math.max((float) w / wpBitmap.getWidth(), (float) h / wpBitmap.getHeight()) * 1.18f;
            float dw = wpBitmap.getWidth() * scale;
            float dh = wpBitmap.getHeight() * scale;
            float left = (w - dw) * 0.5f + ox * 0.65f;
            float top = (h - dh) * 0.5f + oy * 0.65f;
            dstRect.set(left, top, left + dw, top + dh);
            canvas.drawBitmap(wpBitmap, null, dstRect, paint);

            int accent = mode == Prefs.WP_OCEAN_DEPTH ? Color.parseColor("#FF2EE6FF")
                    : mode == Prefs.WP_AMETHYST_DEPTH ? Color.parseColor("#FFD26AFF")
                    : Color.parseColor("#FF1CF276");
            drawCausticSweep(canvas, w, h, ox, oy, accent);
            drawSubtleOverlayBubbles(canvas, w, h, ox * 1.45f, oy * 1.45f, accent, liteMode ? 0.45f : 0.78f);
        } else {
            // Live procedural animated Aurora or Sunset depth wallpaper
            drawLiveGradientWallpaper(canvas, w, h, ox, oy, mode == Prefs.WP_SUNSET_LIVE);
        }

        // Gentle top darkness vignette for razor-sharp Depth Clock legibility
        paint.setShader(new LinearGradient(0, 0, 0, h * 0.34f,
                Color.argb(115, 2, 6, 6), Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h * 0.34f, paint);
        paint.setShader(null);

        if (!liteMode) {
            postInvalidateDelayed(24); // Smooth ~40fps ambient background saves battery on Realme C83!
        } else {
            postInvalidateDelayed(66);
        }
    }

    private void drawLiveGradientWallpaper(Canvas c, int w, int h, float ox, float oy, boolean sunset) {
        int bgTop = sunset ? Color.parseColor("#FF0B0612") : Color.parseColor("#FF030B0D");
        int bgBot = sunset ? Color.parseColor("#FF180A18") : Color.parseColor("#FF07161B");
        paint.setShader(new LinearGradient(0, 0, 0, h, bgTop, bgBot, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, paint);

        int c1 = sunset ? Color.parseColor("#FFFF3864") : Color.parseColor("#FF00F08A");
        int c2 = sunset ? Color.parseColor("#FFFF9A2E") : Color.parseColor("#FF00B8FF");
        int c3 = sunset ? Color.parseColor("#FF9E38FF") : Color.parseColor("#FF7C4DFF");

        float t = animTime * 0.38f;
        drawAuroraOrb(c, w * (0.28f + 0.12f * (float) Math.sin(t)) + ox * 0.8f,
                h * (0.42f + 0.08f * (float) Math.cos(t * 0.8f)) + oy * 0.8f,
                w * 0.72f, ColorUtilsX.withAlpha(c1, 128));
        drawAuroraOrb(c, w * (0.76f + 0.12f * (float) Math.cos(t * 0.7f)) + ox * 1.1f,
                h * (0.64f + 0.08f * (float) Math.sin(t * 0.9f)) + oy * 1.1f,
                w * 0.78f, ColorUtilsX.withAlpha(c2, 120));
        drawAuroraOrb(c, w * (0.48f + 0.15f * (float) Math.sin(t * 1.1f)) + ox * 1.3f,
                h * (0.86f + 0.06f * (float) Math.cos(t * 0.6f)) + oy * 1.3f,
                w * 0.68f, ColorUtilsX.withAlpha(c3, 110));

        drawSubtleOverlayBubbles(c, w, h, ox * 1.6f, oy * 1.6f, c1, 0.85f);
    }

    private void drawAuroraOrb(Canvas c, float cx, float cy, float r, int color) {
        paint.setShader(new RadialGradient(cx, cy, r,
                new int[]{color, ColorUtilsX.withAlpha(color, 35), Color.TRANSPARENT},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, paint);
        paint.setShader(null);
    }

    private void drawCausticSweep(Canvas c, int w, int h, float ox, float oy, int accent) {
        float t = animTime * 0.45f;
        float gx = w * (0.5f + 0.25f * (float) Math.sin(t)) + ox * 1.2f;
        float gy = h * (0.55f + 0.12f * (float) Math.cos(t * 0.7f)) + oy * 1.2f;
        paint.setShader(new RadialGradient(gx, gy, w * 0.65f,
                new int[]{ColorUtilsX.withAlpha(accent, 42), Color.TRANSPARENT},
                null, Shader.TileMode.CLAMP));
        c.drawCircle(gx, gy, w * 0.65f, paint);
        paint.setShader(null);
    }

    private void drawSubtleOverlayBubbles(Canvas c, int w, int h, float ox, float oy, int accent, float alphaMul) {
        int count = liteMode ? 6 : bubbles.length;
        for (int i = 0; i < count; i++) {
            FloatingBubble b = bubbles[i];
            float yCycle = (b.ny - animTime * b.speed) % 1.0f;
            if (yCycle < 0) yCycle += 1.0f;
            float sway = (float) Math.sin(animTime * 0.85f + b.phase) * w * 0.025f;
            float cx = b.nx * w + sway + ox * b.depth;
            float cy = yCycle * h + oy * b.depth;
            float r = b.radiusFactor * Math.min(w, h) * 0.48f;

            // Soft refractive glass orb body
            bubblePaint.setStyle(Paint.Style.FILL);
            bubblePaint.setShader(new RadialGradient(cx - r * 0.3f, cy - r * 0.3f, r * 1.1f,
                    new int[]{
                            Color.argb((int) (60 * alphaMul), 255, 255, 255),
                            ColorUtilsX.withAlpha(accent, (int) (26 * alphaMul)),
                            Color.TRANSPARENT
                    },
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, r, bubblePaint);

            // Crisp specular rim
            bubblePaint.setShader(null);
            bubblePaint.setStyle(Paint.Style.STROKE);
            bubblePaint.setStrokeWidth(Math.max(1f, r * 0.06f));
            bubblePaint.setColor(Color.argb((int) (90 * alphaMul), 235, 255, 250));
            c.drawCircle(cx, cy, r * 0.94f, bubblePaint);

            // Specular highlight dot
            bubblePaint.setStyle(Paint.Style.FILL);
            bubblePaint.setColor(Color.argb((int) (145 * alphaMul), 255, 255, 255));
            c.drawCircle(cx - r * 0.34f, cy - r * 0.34f, Math.max(1.2f, r * 0.16f), bubblePaint);
        }
        bubblePaint.setShader(null);
    }
}
