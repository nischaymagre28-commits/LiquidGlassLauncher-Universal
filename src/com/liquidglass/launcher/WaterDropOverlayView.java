package com.liquidglass.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Global Liquid Water Drop Touch Effect Overlay.
 * Non-blocking (never intercepts clicks!) — spawns realistic expanding refractive
 * water droplet ripples & sparkling micro-splash droplets wherever you touch or drag!
 */
public class WaterDropOverlayView extends View {
    private boolean enabled = true;
    private boolean splashEnabled = true;
    private float intensity = 0.75f;
    private int accentColor = Color.parseColor("#FF2CF28A");

    private static class Ripple {
        float x, y, radius, maxRadius, age, duration;
        int color;
        boolean heavy;
    }

    private static class Droplet {
        float x, y, vx, vy, radius, age, duration;
        int color;
    }

    private final List<Ripple> ripples = new ArrayList<>();
    private final List<Droplet> droplets = new ArrayList<>();
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rng = new Random();
    private long lastDragRippleMs = 0;
    private long lastFrameNs = 0;
    private float dp;

    public WaterDropOverlayView(Context ctx) {
        super(ctx);
        dp = ctx.getResources().getDisplayMetrics().density;
        ringPaint.setStyle(Paint.Style.STROKE);
        setClickable(false);
        setFocusable(false);
    }

    public void applyPrefs(Prefs p) {
        this.enabled = p.isWaterDropTouchEnabled();
        this.splashEnabled = p.isWaterSplashEnabled();
        this.intensity = Math.max(0.2f, p.getWaterDropIntensity() / 100f);
        int wp = p.getWallpaperMode();
        this.accentColor = wp == Prefs.WP_OCEAN_DEPTH ? Color.parseColor("#FF3BE2FF")
                : wp == Prefs.WP_AMETHYST_DEPTH ? Color.parseColor("#FFD26AFF")
                : wp == Prefs.WP_SUNSET_LIVE ? Color.parseColor("#FFFF8A5C")
                : Color.parseColor("#FF2AF28B");
    }

    public void handleGlobalTouch(MotionEvent ev) {
        if (!enabled || ev == null) return;
        int action = ev.getActionMasked();
        float x = ev.getX();
        float y = ev.getY();
        long now = System.currentTimeMillis();

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            int idx = ev.getActionIndex();
            spawnRipple(ev.getX(idx), ev.getY(idx), true);
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (now - lastDragRippleMs > 55) {
                lastDragRippleMs = now;
                spawnRipple(x, y, false);
            }
        }
    }

    public void spawnAppLaunchSplash(float x, float y, int appColor) {
        if (!enabled) return;
        Ripple r = new Ripple();
        r.x = x; r.y = y;
        r.radius = dp * 16;
        r.maxRadius = dp * (135 + 75 * intensity);
        r.age = 0; r.duration = 0.62f;
        r.color = ColorUtilsX.boostVibrancy(appColor);
        r.heavy = true;
        ripples.add(r);
        if (splashEnabled) spawnDroplets(x, y, 10, r.color);
        invalidate();
    }

    private void spawnRipple(float x, float y, boolean heavy) {
        if (ripples.size() > 14) ripples.remove(0);
        Ripple r = new Ripple();
        r.x = x; r.y = y;
        r.radius = dp * (heavy ? 10 : 6);
        r.maxRadius = dp * ((heavy ? 88 : 48) + (heavy ? 52 : 28) * intensity);
        r.age = 0f;
        r.duration = heavy ? 0.68f : 0.44f;
        r.color = accentColor;
        r.heavy = heavy;
        ripples.add(r);

        if (heavy && splashEnabled) {
            spawnDroplets(x, y, 6, accentColor);
        }
        invalidate();
    }

    private void spawnDroplets(float x, float y, int count, int color) {
        for (int i = 0; i < count; i++) {
            if (droplets.size() > 36) droplets.remove(0);
            double ang = rng.nextDouble() * Math.PI * 2.0;
            float speed = dp * (95f + rng.nextFloat() * 145f) * (0.65f + 0.55f * intensity);
            Droplet d = new Droplet();
            d.x = x; d.y = y;
            d.vx = (float) Math.cos(ang) * speed;
            d.vy = (float) Math.sin(ang) * speed - dp * 35f;
            d.radius = dp * (2.6f + rng.nextFloat() * 4.2f) * (0.7f + 0.45f * intensity);
            d.age = 0f;
            d.duration = 0.42f + rng.nextFloat() * 0.28f;
            d.color = color;
            droplets.add(d);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (ripples.isEmpty() && droplets.isEmpty()) {
            lastFrameNs = 0;
            return;
        }
        long now = System.nanoTime();
        float dt = lastFrameNs == 0 ? 0.016f : Math.min(0.05f, (now - lastFrameNs) / 1_000_000_000f);
        lastFrameNs = now;

        Iterator<Ripple> rit = ripples.iterator();
        while (rit.hasNext()) {
            Ripple r = rit.next();
            r.age += dt;
            if (r.age >= r.duration) {
                rit.remove();
                continue;
            }
            float p = r.age / r.duration;
            // Smooth water ease-out curve
            float ease = 1f - (1f - p) * (1f - p) * (1f - p);
            float rad = r.radius + (r.maxRadius - r.radius) * ease;
            float alpha = (1f - p) * intensity;

            // Inner water sheen disc
            fillPaint.setShader(new RadialGradient(r.x, r.y, rad,
                    new int[]{Color.TRANSPARENT, ColorUtilsX.withAlpha(r.color, (int) (36 * alpha)),
                            Color.argb((int) (55 * alpha), 255, 255, 255), Color.TRANSPARENT},
                    new float[]{0.55f, 0.80f, 0.94f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(r.x, r.y, rad, fillPaint);
            fillPaint.setShader(null);

            // Outer primary crisp white specular water ring
            ringPaint.setStrokeWidth(Math.max(1.2f, dp * (r.heavy ? 3.2f : 2.0f) * (1f - p * 0.65f)));
            ringPaint.setColor(Color.argb((int) (200 * alpha), 255, 255, 255));
            canvas.drawCircle(r.x, r.y, rad, ringPaint);

            // Secondary trailing colored caustic ring
            if (p > 0.08f && r.heavy) {
                float r2 = rad * 0.72f;
                ringPaint.setStrokeWidth(Math.max(1f, dp * 1.9f * (1f - p * 0.6f)));
                ringPaint.setColor(ColorUtilsX.withAlpha(r.color, (int) (165 * alpha)));
                canvas.drawCircle(r.x, r.y, r2, ringPaint);
            }
        }

        Iterator<Droplet> dit = droplets.iterator();
        while (dit.hasNext()) {
            Droplet d = dit.next();
            d.age += dt;
            if (d.age >= d.duration) {
                dit.remove();
                continue;
            }
            float p = d.age / d.duration;
            d.vy += dp * 380f * dt; // subtle gravity arc
            d.x += d.vx * dt;
            d.y += d.vy * dt;
            float r = d.radius * (1f - p * 0.55f);
            float a = (1f - p) * intensity;

            fillPaint.setShader(new RadialGradient(d.x - r * 0.3f, d.y - r * 0.3f, Math.max(1f, r),
                    new int[]{Color.argb((int) (235 * a), 255, 255, 255),
                            ColorUtilsX.withAlpha(d.color, (int) (145 * a)),
                            Color.TRANSPARENT},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(d.x, d.y, r, fillPaint);
            fillPaint.setShader(null);
        }

        postInvalidateOnAnimation();
    }
}
