package com.liquidglass.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * Gooey water-drop stretching page indicator dots.
 */
public class WaterDropIndicatorView extends View {
    private int pageCount = 1;
    private float pageOffset = 0f;
    private int accentColor = Color.parseColor("#FF25F288");
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF capsule = new RectF();
    private float dp;

    public WaterDropIndicatorView(Context ctx) {
        super(ctx);
        dp = ctx.getResources().getDisplayMetrics().density;
    }

    public void setPageCount(int count) {
        this.pageCount = Math.max(1, count);
        invalidate();
    }

    public void setPageOffset(float offset) {
        this.pageOffset = Math.max(0f, Math.min(Math.max(0, pageCount - 1), offset));
        invalidate();
    }

    public void setAccentColor(int color) {
        this.accentColor = color;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (pageCount <= 1) return;
        float w = getWidth();
        float h = getHeight();
        float dotR = dp * 3.4f;
        float spacing = dp * 16f;
        float totalW = (pageCount - 1) * spacing;
        float startX = (w - totalW) * 0.5f;
        float cy = h * 0.5f;

        // Draw inactive frosted glass dots
        for (int i = 0; i < pageCount; i++) {
            float x = startX + i * spacing;
            paint.setColor(Color.argb(95, 255, 255, 255));
            canvas.drawCircle(x, cy, dotR, paint);
        }

        // Draw stretching liquid water-drop active capsule!
        int baseIdx = (int) Math.floor(pageOffset);
        float frac = pageOffset - baseIdx;
        float stretch = (float) Math.sin(frac * Math.PI);
        float ax = startX + pageOffset * spacing;
        float halfW = dotR * 1.45f + stretch * spacing * 0.44f;
        capsule.set(ax - halfW, cy - dotR * 1.15f, ax + halfW, cy + dotR * 1.15f);

        paint.setColor(ColorUtilsX.withAlpha(accentColor, 230));
        canvas.drawRoundRect(capsule, dotR * 1.2f, dotR * 1.2f, paint);

        // Specular highlight glint on active droplet
        paint.setColor(Color.argb(200, 255, 255, 255));
        canvas.drawCircle(ax - halfW * 0.35f, cy - dotR * 0.35f, dotR * 0.42f, paint);
    }
}
