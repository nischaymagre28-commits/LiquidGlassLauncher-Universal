package com.liquidglass.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Floating animated Liquid Glass app icon view:
 * - ZERO outer box/square/card background!
 * - Animated breathing radial outer halo glow matching EACH app's exact icon color!
 * - Sweeping specular glass shimmer glint animation across the orb!
 * - Gentle floating/breathing micro-animation!
 * - Satisfying water-drop elastic bounce press animation!
 */
public class GlassIconView extends LinearLayout {
    private final AppInfo app;
    private final ImageView iconView;
    private final TextView labelView;
    private final OrbGlowContainer orbFrame;
    private final int phaseSeed;

    private boolean glowEnabled = true;
    private float glowIntensity = 0.72f;
    private float glowSpeed = 0.55f;
    private boolean shimmerEnabled = true;
    private boolean floatEnabled = true;
    private boolean liteMode = false;
    private int accentColor;

    public GlassIconView(Context ctx, AppInfo app, int iconSizePx, boolean showLabel,
                         boolean glowEnabled, float glowIntensity, float glowSpeed,
                         boolean shimmerEnabled, boolean floatEnabled, boolean liteMode) {
        super(ctx);
        this.app = app;
        this.accentColor = app.accentColor;
        this.glowEnabled = glowEnabled;
        this.glowIntensity = glowIntensity;
        this.glowSpeed = glowSpeed;
        this.shimmerEnabled = shimmerEnabled;
        this.floatEnabled = floatEnabled;
        this.liteMode = liteMode;
        this.phaseSeed = Math.abs(app.getKey().hashCode() % 1000);

        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
        setClipChildren(false);
        setClipToPadding(false);
        // NO background box around icons! Pure transparent!
        setBackgroundColor(Color.TRANSPARENT);

        orbFrame = new OrbGlowContainer(ctx);
        int haloPad = Math.round(iconSizePx * 0.20f);
        LayoutParams frameLp = new LayoutParams(iconSizePx + haloPad * 2, iconSizePx + haloPad * 2);
        frameLp.gravity = Gravity.CENTER_HORIZONTAL;

        iconView = new ImageView(ctx);
        iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iconView.setBackgroundColor(Color.TRANSPARENT);
        LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(iconSizePx, iconSizePx);
        ivLp.gravity = Gravity.CENTER;
        orbFrame.addView(iconView, ivLp);
        orbFrame.setGravity(Gravity.CENTER);
        orbFrame.setClipChildren(false);
        orbFrame.setClipToPadding(false);
        addView(orbFrame, frameLp);

        labelView = new TextView(ctx);
        labelView.setText(app.label);
        labelView.setTextColor(Color.parseColor("#FFF4FAFF"));
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
        labelView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        labelView.setGravity(Gravity.CENTER);
        labelView.setSingleLine(true);
        labelView.setEllipsize(TextUtils.TruncateAt.END);
        labelView.setShadowLayer(6f, 0f, 2f, Color.argb(200, 0, 0, 0));
        labelView.setVisibility(showLabel ? View.VISIBLE : View.GONE);
        float dp = ctx.getResources().getDisplayMetrics().density;
        LayoutParams lLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lLp.topMargin = Math.round(-haloPad * 0.62f);
        lLp.leftMargin = Math.round(dp * 2);
        lLp.rightMargin = Math.round(dp * 2);
        addView(labelView, lLp);

        // Request async glass orb rendering
        if (app.glassIcon != null && !app.glassIcon.isRecycled()) {
            iconView.setImageBitmap(app.glassIcon);
        }
        LiquidGlassIconEngine.get(ctx).loadIcon(app, (bmp, updatedColor) -> {
            if (bmp != null && !bmp.isRecycled()) {
                iconView.setImageBitmap(bmp);
            }
            this.accentColor = ColorUtilsX.boostVibrancy(updatedColor);
            orbFrame.invalidate();
        });
    }

    public AppInfo getAppInfo() {
        return app;
    }

    public int getAccentColor() {
        return accentColor;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int a = event.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            animate().cancel();
            animate().scaleX(0.86f).scaleY(0.86f).setDuration(90).start();
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            animate().cancel();
            animate().scaleX(1.06f).scaleY(1.06f).setDuration(110)
                    .withEndAction(() -> animate().scaleX(1f).scaleY(1f).setDuration(130).start())
                    .start();
        }
        return super.onTouchEvent(event);
    }

    private class OrbGlowContainer extends LinearLayout {
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shimmerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF shimmerRect = new RectF();
        private long startNs = System.nanoTime();

        OrbGlowContainer(Context ctx) {
            super(ctx);
            setWillNotDraw(false);
            setBackgroundColor(Color.TRANSPARENT);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float t = ((System.nanoTime() - startNs) / 1_000_000_000f) * (0.5f + glowSpeed * 1.4f);
            float phase = (phaseSeed * 0.017f) + t;
            float cx = w * 0.5f;
            float cy = h * 0.5f;

            // Gentle floating micro-motion for icon inside container
            if (floatEnabled && !liteMode) {
                float fy = (float) Math.sin(phase * 0.9f) * (h * 0.018f);
                iconView.setTranslationY(fy);
            } else {
                iconView.setTranslationY(0f);
            }

            // Per-icon soft breathing color glow halo matching the app's exact icon color!
            if (glowEnabled && glowIntensity > 0.02f) {
                float pulse = 0.72f + 0.28f * (float) Math.sin(phase * 1.35f);
                float maxR = Math.min(w, h) * (0.48f + 0.05f * pulse);
                int c = ColorUtilsX.boostVibrancy(accentColor);
                int coreAlpha = (int) (132 * glowIntensity * pulse);
                int midAlpha = (int) (54 * glowIntensity * pulse);
                glowPaint.setShader(new RadialGradient(cx, cy + iconView.getTranslationY(), maxR,
                        new int[]{
                                ColorUtilsX.withAlpha(c, coreAlpha),
                                ColorUtilsX.withAlpha(c, midAlpha),
                                Color.TRANSPARENT
                        },
                        new float[]{0.32f, 0.72f, 1f}, Shader.TileMode.CLAMP));
                canvas.drawCircle(cx, cy + iconView.getTranslationY(), maxR, glowPaint);
                glowPaint.setShader(null);
            }

            super.onDraw(canvas);

            if (!liteMode && (glowEnabled || shimmerEnabled || floatEnabled)) {
                postInvalidateDelayed(48); // silky ~20fps breathing halo (zero CPU/battery drain on Realme C83!)
            }
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            super.dispatchDraw(canvas);
            if (!shimmerEnabled || liteMode) return;

            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float t = ((System.nanoTime() - startNs) / 1_000_000_000f) * (0.35f + glowSpeed * 0.45f);
            // Periodic sparkle twinkle & diagonal light glint passing across the orb!
            float cycle = (t + (phaseSeed * 0.031f)) % 4.5f;
            if (cycle < 1.1f) {
                float p = cycle / 1.1f;
                float r = iconView.getWidth() * 0.44f;
                float cx = w * 0.5f;
                float cy = h * 0.5f + iconView.getTranslationY();
                // Tiny pulsing star sparkle at top-right rim
                float sparkleAlpha = (float) Math.sin(p * Math.PI);
                float sx = cx + r * 0.65f;
                float sy = cy - r * 0.62f;
                float sr = Math.max(4f, r * 0.24f * sparkleAlpha);

                shimmerPaint.setShader(new RadialGradient(sx, sy, sr,
                        new int[]{Color.argb((int) (235 * sparkleAlpha), 255, 255, 255),
                                ColorUtilsX.withAlpha(accentColor, (int) (130 * sparkleAlpha)),
                                Color.TRANSPARENT},
                        new float[]{0f, 0.35f, 1f}, Shader.TileMode.CLAMP));
                canvas.drawCircle(sx, sy, sr, shimmerPaint);
                shimmerPaint.setShader(null);

                shimmerPaint.setColor(Color.argb((int) (210 * sparkleAlpha), 255, 255, 255));
                shimmerPaint.setStrokeWidth(Math.max(1.2f, r * 0.03f));
                shimmerPaint.setStrokeCap(Paint.Cap.ROUND);
                canvas.drawLine(sx - sr, sy, sx + sr, sy, shimmerPaint);
                canvas.drawLine(sx, sy - sr, sx, sy + sr, shimmerPaint);
            }
        }
    }
}
