package com.liquidglass.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.provider.AlarmClock;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Live Frosted Liquid Glass Depth Clock:
 * - Translucent glass chrome typography with sweeping caustic specular shimmer
 * - Foreground floating glass wave / depth bubbles overlap bottom of digits for true Depth Clock effect
 * - Shows Live Date, Day & Battery % inside a matching floating liquid glass pill
 * - Tapping opens the system Clock / Alarms safely
 */
public class DepthClockView extends View {
    private boolean is24Hour = false;
    private int clockStyle = Prefs.CLOCK_DEPTH_BIG;
    private boolean depthOverlap = true;
    private int accentColor = Color.parseColor("#FF1CF276");
    private float tiltX = 0f, tiltY = 0f;
    private float shimmerPhase = 0f;

    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glassPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pillRect = new RectF();

    private long lastTickMs = 0;
    private int cachedBatteryPct = -1;
    private boolean cachedCharging = false;
    private long lastBatteryCheckMs = 0;

    public DepthClockView(Context ctx) {
        super(ctx);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));

        strokePaint.setTextAlign(Paint.Align.CENTER);
        strokePaint.setTypeface(textPaint.getTypeface());
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        shadowPaint.setTextAlign(Paint.Align.CENTER);
        shadowPaint.setTypeface(textPaint.getTypeface());
        shadowPaint.setColor(Color.argb(120, 0, 12, 8));

        subPaint.setTextAlign(Paint.Align.CENTER);
        subPaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        subPaint.setColor(Color.argb(235, 235, 250, 245));

        setOnClickListener(v -> openClockApp());
    }

    public void applyPrefs(Prefs p) {
        this.is24Hour = p.isClock24Hour();
        this.clockStyle = p.getClockStyle();
        this.depthOverlap = p.isClockDepthOverlap();
        int wp = p.getWallpaperMode();
        this.accentColor = wp == Prefs.WP_OCEAN_DEPTH ? Color.parseColor("#FF2EE6FF")
                : wp == Prefs.WP_AMETHYST_DEPTH ? Color.parseColor("#FFD26AFF")
                : wp == Prefs.WP_SUNSET_LIVE ? Color.parseColor("#FFFF7A59")
                : Color.parseColor("#FF1CF276");
        invalidate();
    }

    public void setTilt(float tx, float ty) {
        this.tiltX = tx;
        this.tiltY = ty;
    }

    private void openClockApp() {
        try {
            Intent i = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
        } catch (Throwable ignored) {
        }
    }

    private void updateBatteryIfNeeded() {
        long now = System.currentTimeMillis();
        if (now - lastBatteryCheckMs < 15_000 && cachedBatteryPct >= 0) return;
        lastBatteryCheckMs = now;
        try {
            Intent bs = getContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bs != null) {
                int level = bs.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = bs.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (level >= 0 && scale > 0) {
                    cachedBatteryPct = (level * 100) / scale;
                }
                int status = bs.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                cachedCharging = (status == BatteryManager.BATTERY_STATUS_CHARGING
                        || status == BatteryManager.BATTERY_STATUS_FULL);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        long now = System.currentTimeMillis();
        float dt = lastTickMs == 0 ? 0.03f : Math.min(0.08f, (now - lastTickMs) / 1000f);
        lastTickMs = now;
        shimmerPhase = (shimmerPhase + dt * 0.45f) % 2.2f;
        updateBatteryIfNeeded();

        Date d = new Date(now);
        String timeStr = new SimpleDateFormat(is24Hour ? "HH:mm" : "hh:mm", Locale.getDefault()).format(d);
        String ampm = is24Hour ? "" : new SimpleDateFormat(" a", Locale.getDefault()).format(d).toUpperCase(Locale.ROOT);
        String dateStr = new SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(d);
        String batteryStr = cachedBatteryPct >= 0 ? (cachedCharging ? "  •  ⚡ " : "  •  ") + cachedBatteryPct + "%" : "";

        float px = tiltX * w * 0.022f;
        float py = tiltY * h * 0.032f;

        if (clockStyle == Prefs.CLOCK_COMPACT_PILL) {
            drawCompactPillClock(canvas, w, h, timeStr + ampm, dateStr + batteryStr, px, py);
        } else {
            boolean big = (clockStyle == Prefs.CLOCK_DEPTH_BIG);
            float textSize = big ? Math.min(w * 0.255f, h * 0.62f) : Math.min(w * 0.19f, h * 0.48f);
            float cx = w * 0.5f + px;
            float baseY = h * (big ? 0.66f : 0.62f) + py;

            // Optional floating glass depth aura behind digits
            if (depthOverlap) {
                glassPaint.setShader(new RadialGradient(cx - px * 1.4f, baseY - textSize * 0.35f, w * 0.36f,
                        new int[]{ColorUtilsX.withAlpha(accentColor, 58), Color.TRANSPARENT},
                        null, Shader.TileMode.CLAMP));
                canvas.drawCircle(cx - px * 1.4f, baseY - textSize * 0.35f, w * 0.36f, glassPaint);
                glassPaint.setShader(null);
            }

            // Soft 3D depth shadow
            shadowPaint.setTextSize(textSize);
            canvas.drawText(timeStr, cx + 2f, baseY + textSize * 0.065f, shadowPaint);

            // Liquid glass gradient with sweeping specular shimmer
            float sweepX = -w * 0.25f + shimmerPhase * w * 0.85f;
            textPaint.setTextSize(textSize);
            textPaint.setShader(new LinearGradient(
                    sweepX, baseY - textSize, sweepX + w * 0.35f, baseY,
                    new int[]{
                            Color.argb(big ? 195 : 225, 225, 248, 242),
                            Color.argb(255, 255, 255, 255),
                            ColorUtilsX.withAlpha(ColorUtilsX.lighten(accentColor, 0.55f), 220),
                            Color.argb(185, 200, 232, 228)
                    },
                    new float[]{0f, 0.42f, 0.64f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawText(timeStr, cx, baseY, textPaint);
            textPaint.setShader(null);

            // Crisp outer chrome bevel stroke
            strokePaint.setTextSize(textSize);
            strokePaint.setStrokeWidth(Math.max(1.8f, textSize * 0.022f));
            strokePaint.setShader(new LinearGradient(0, baseY - textSize * 0.8f, 0, baseY,
                    new int[]{Color.argb(235, 255, 255, 255), ColorUtilsX.withAlpha(accentColor, 185), Color.argb(150, 255, 255, 255)},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawText(timeStr, cx, baseY, strokePaint);
            strokePaint.setShader(null);

            // Foreground overlapping translucent glass orbs/wave (true Depth Clock illusion!)
            if (depthOverlap) {
                float r1 = textSize * 0.20f;
                float bx1 = cx + textSize * 1.15f - px * 2.1f;
                float by1 = baseY - r1 * 0.35f - py * 1.8f;
                drawMiniGlassOrb(canvas, bx1, by1, r1);

                float r2 = textSize * 0.12f;
                float bx2 = cx - textSize * 1.24f - px * 1.8f;
                float by2 = baseY - textSize * 0.18f - py * 2.2f;
                drawMiniGlassOrb(canvas, bx2, by2, r2);
            }

            // Glass Date & Battery Pill underneath (or above for minimal)
            String meta = dateStr + ampm + batteryStr;
            float pillTextSize = Math.max(12f, getResources().getDisplayMetrics().density * 12.5f);
            subPaint.setTextSize(pillTextSize);
            float tw = subPaint.measureText(meta);
            float ph = pillTextSize * 2.05f;
            float pw = tw + ph * 1.25f;
            float pillTop = baseY + textSize * 0.16f;
            pillRect.set(cx - pw * 0.5f, pillTop, cx + pw * 0.5f, pillTop + ph);
            drawGlassPill(canvas, pillRect, ph * 0.5f);
            Paint.FontMetrics fm = subPaint.getFontMetrics();
            canvas.drawText(meta, cx, pillRect.centerY() - (fm.ascent + fm.descent) * 0.5f, subPaint);
        }

        postInvalidateDelayed(42);
    }

    private void drawCompactPillClock(Canvas canvas, int w, int h, String time, String meta, float px, float py) {
        float dp = getResources().getDisplayMetrics().density;
        float pw = Math.min(w * 0.78f, dp * 270);
        float ph = dp * 52;
        float cx = w * 0.5f + px * 0.6f;
        float cy = h * 0.5f + py * 0.6f;
        pillRect.set(cx - pw * 0.5f, cy - ph * 0.5f, cx + pw * 0.5f, cy + ph * 0.5f);
        drawGlassPill(canvas, pillRect, ph * 0.5f);

        textPaint.setTextSize(dp * 22);
        textPaint.setShader(new LinearGradient(0, pillRect.top, 0, pillRect.bottom,
                Color.WHITE, ColorUtilsX.lighten(accentColor, 0.45f), Shader.TileMode.CLAMP));
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        canvas.drawText(time + "  ·  " + meta, cx, pillRect.centerY() - (fm.ascent + fm.descent) * 0.5f, textPaint);
        textPaint.setShader(null);
    }

    private void drawGlassPill(Canvas c, RectF r, float radius) {
        glassPaint.setStyle(Paint.Style.FILL);
        glassPaint.setShader(new LinearGradient(0, r.top, 0, r.bottom,
                Color.argb(66, 255, 255, 255), Color.argb(26, 10, 28, 22), Shader.TileMode.CLAMP));
        c.drawRoundRect(r, radius, radius, glassPaint);
        glassPaint.setShader(null);

        glassPaint.setStyle(Paint.Style.STROKE);
        glassPaint.setStrokeWidth(Math.max(1f, getResources().getDisplayMetrics().density * 1.1f));
        glassPaint.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                new int[]{Color.argb(175, 255, 255, 255), ColorUtilsX.withAlpha(accentColor, 145), Color.argb(120, 255, 255, 255)},
                null, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, radius, radius, glassPaint);
        glassPaint.setShader(null);
        glassPaint.setStyle(Paint.Style.FILL);
    }

    private void drawMiniGlassOrb(Canvas c, float cx, float cy, float r) {
        glassPaint.setShader(new RadialGradient(cx - r * 0.3f, cy - r * 0.35f, r * 1.2f,
                new int[]{Color.argb(180, 255, 255, 255), ColorUtilsX.withAlpha(accentColor, 115), Color.argb(95, 5, 24, 18)},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, glassPaint);
        glassPaint.setShader(null);

        glassPaint.setStyle(Paint.Style.STROKE);
        glassPaint.setStrokeWidth(Math.max(1f, r * 0.08f));
        glassPaint.setColor(Color.argb(210, 255, 255, 255));
        c.drawCircle(cx, cy, r * 0.94f, glassPaint);
        glassPaint.setStyle(Paint.Style.FILL);

        glassPaint.setColor(Color.argb(230, 255, 255, 255));
        c.drawCircle(cx - r * 0.32f, cy - r * 0.32f, r * 0.22f, glassPaint);
    }
}
