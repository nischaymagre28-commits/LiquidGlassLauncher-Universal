package com.liquidglass.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * Renders 55+ crisp minimalist vector glyphs embossed in the exact 3D frosted
 * silver-white chrome style of the reference photo (+, -, =).
 */
public final class CustomGlyphRenderer {
    private CustomGlyphRenderer() {}

    public static boolean hasCustomGlyph(String key) {
        return key != null && !key.isEmpty() && !"dynamic".equals(key);
    }

    /**
     * Renders a glyph onto a transparent bitmap with 3D chrome bevel, recessed shadow,
     * glossy top highlight, and optional app-color inner rim tint.
     */
    public static Bitmap renderEmbossedGlyph(String key, int size, int accentColor, boolean tintedStyle) {
        Bitmap rawMask = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas mc = new Canvas(rawMask);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);

        float s = size;
        float cx = s * 0.5f;
        float cy = s * 0.5f;
        float u = s * 0.23f; // core glyph half-radius (~46% of orb diameter)
        float sw = Math.max(2f, s * 0.068f); // bold chunky stroke matching photo + / - / =
        p.setStrokeWidth(sw);

        drawGlyphShape(mc, p, key, cx, cy, u, sw);

        return applyChromeEmboss(rawMask, accentColor, tintedStyle);
    }

    /**
     * Converts any extracted monochrome/foreground icon bitmap into the same 3D embossed
     * frosted silver-white chrome style so ALL installed apps match seamlessly!
     */
    public static Bitmap applyChromeEmboss(Bitmap maskBmp, int accentColor, boolean tintedStyle) {
        int size = maskBmp.getWidth();
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);

        // 1. Deep recessed inner cavity shadow (shifted down slightly like photo's embossed groove)
        Paint shadowP = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        shadowP.setColorFilter(new android.graphics.PorterDuffColorFilter(
                Color.argb(185, 0, 8, 6), PorterDuff.Mode.SRC_IN));
        c.drawBitmap(maskBmp, 0, size * 0.022f, shadowP);

        // 2. Subtle colored outer rim groove (matches emerald groove around = in photo!)
        Paint grooveP = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        int grooveColor = ColorUtilsX.withAlpha(ColorUtilsX.boostVibrancy(accentColor), 125);
        grooveP.setColorFilter(new android.graphics.PorterDuffColorFilter(
                grooveColor, PorterDuff.Mode.SRC_IN));
        c.drawBitmap(maskBmp, 0, -size * 0.012f, grooveP);

        // 3. Soft dark outline around glyph for crisp 3D depth separation
        Paint rimShadow = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        rimShadow.setColorFilter(new android.graphics.PorterDuffColorFilter(
                Color.argb(145, 0, 0, 0), PorterDuff.Mode.SRC_IN));
        float o = Math.max(1f, size * 0.010f);
        c.drawBitmap(maskBmp, -o, o, rimShadow);
        c.drawBitmap(maskBmp, o, o, rimShadow);

        // 4. Main metallic frosted silver-white (or tinted) chrome body
        Bitmap fillLayer = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas fc = new Canvas(fillLayer);
        Paint gradP = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (tintedStyle) {
            int topC = ColorUtilsX.lighten(accentColor, 0.72f);
            int midC = ColorUtilsX.lighten(accentColor, 0.30f);
            int botC = ColorUtilsX.blend(accentColor, Color.parseColor("#FF0B1C16"), 0.18f);
            gradP.setShader(new LinearGradient(0, size * 0.2f, 0, size * 0.8f,
                    new int[]{topC, midC, botC}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        } else {
            // Exact frosted pearl-silver chrome gradient from the reference photo's +, -, =
            gradP.setShader(new LinearGradient(0, size * 0.20f, 0, size * 0.82f,
                    new int[]{
                            Color.parseColor("#FFFFFFFF"),
                            Color.parseColor("#FFEBF4F8"),
                            Color.parseColor("#FFC5D5DF"),
                            Color.parseColor("#FFF0F8FC")
                    },
                    new float[]{0f, 0.36f, 0.74f, 1f}, Shader.TileMode.CLAMP));
        }
        fc.drawRect(0, 0, size, size, gradP);
        Paint xfer = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        xfer.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        fc.drawBitmap(maskBmp, 0, 0, xfer);
        c.drawBitmap(fillLayer, 0, 0, null);
        fillLayer.recycle();

        // 5. Sharp glossy white specular edge highlight on top edge of glyph
        Bitmap hiLayer = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas hc = new Canvas(hiLayer);
        hc.drawColor(Color.argb(180, 255, 255, 255));
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        hc.drawBitmap(maskBmp, 0, size * 0.018f, cut);
        Paint clip = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        clip.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        hc.drawBitmap(maskBmp, 0, 0, clip);
        c.drawBitmap(hiLayer, 0, 0, null);
        hiLayer.recycle();

        maskBmp.recycle();
        return out;
    }

    private static void drawGlyphShape(Canvas c, Paint p, String key, float cx, float cy, float u, float sw) {
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(Color.WHITE);
        fill.setStyle(Paint.Style.FILL);
        fill.setStrokeJoin(Paint.Join.ROUND);
        fill.setStrokeCap(Paint.Cap.ROUND);

        Paint thin = new Paint(p);
        thin.setStrokeWidth(sw * 0.72f);

        Path path = new Path();
        switch (key) {
            case "phone": {
                // Iconic tilted handset
                path.moveTo(cx - u * 0.72f, cy - u * 0.62f);
                path.quadTo(cx - u * 0.35f, cy - u * 0.85f, cx - u * 0.16f, cy - u * 0.42f);
                path.lineTo(cx - u * 0.25f, cy - u * 0.18f);
                path.quadTo(cx - u * 0.05f, cy + u * 0.15f, cx + u * 0.20f, cy + u * 0.26f);
                path.lineTo(cx + u * 0.46f, cy + u * 0.16f);
                path.quadTo(cx + u * 0.86f, cy + u * 0.36f, cx + u * 0.62f, cy + u * 0.72f);
                path.quadTo(cx + u * 0.26f, cy + u * 0.94f, cx - u * 0.32f, cy + u * 0.36f);
                path.quadTo(cx - u * 0.92f, cy - u * 0.24f, cx - u * 0.72f, cy - u * 0.62f);
                path.close();
                c.drawPath(path, fill);
                break;
            }
            case "messages": {
                // Rounded chat bubble with tail & two dots
                RectF r = new RectF(cx - u * 0.92f, cy - u * 0.74f, cx + u * 0.92f, cy + u * 0.44f);
                c.drawRoundRect(r, u * 0.42f, u * 0.42f, p);
                path.moveTo(cx - u * 0.38f, cy + u * 0.44f);
                path.lineTo(cx - u * 0.62f, cy + u * 0.84f);
                path.lineTo(cx - u * 0.05f, cy + u * 0.44f);
                c.drawPath(path, p);
                c.drawCircle(cx - u * 0.34f, cy - u * 0.15f, sw * 0.55f, fill);
                c.drawCircle(cx + u * 0.02f, cy - u * 0.15f, sw * 0.55f, fill);
                c.drawCircle(cx + u * 0.38f, cy - u * 0.15f, sw * 0.55f, fill);
                break;
            }
            case "whatsapp": {
                // Chat ring + handset
                RectF r = new RectF(cx - u * 0.84f, cy - u * 0.84f, cx + u * 0.84f, cy + u * 0.72f);
                c.drawArc(r, 142, 316, false, p);
                path.moveTo(cx - u * 0.65f, cy + u * 0.42f);
                path.lineTo(cx - u * 0.85f, cy + u * 0.90f);
                path.lineTo(cx - u * 0.30f, cy + u * 0.68f);
                c.drawPath(path, p);
                // mini handset inside
                c.save();
                c.translate(cx, cy - u * 0.04f);
                c.scale(0.50f, 0.50f);
                drawGlyphShape(c, p, "phone", 0, 0, u, sw);
                c.restore();
                break;
            }
            case "facebook": {
                // Clean bold lowercase f
                path.moveTo(cx + u * 0.38f, cy - u * 0.85f);
                path.lineTo(cx + u * 0.12f, cy - u * 0.85f);
                path.quadTo(cx - u * 0.18f, cy - u * 0.85f, cx - u * 0.18f, cy - u * 0.46f);
                path.lineTo(cx - u * 0.18f, cy + u * 0.90f);
                c.drawPath(path, p);
                c.drawLine(cx - u * 0.50f, cy - u * 0.10f, cx + u * 0.34f, cy - u * 0.10f, p);
                break;
            }
            case "messenger": {
                // Bubble + lightning bolt
                RectF r = new RectF(cx - u * 0.86f, cy - u * 0.78f, cx + u * 0.86f, cy + u * 0.68f);
                c.drawArc(r, 145, 315, false, p);
                path.moveTo(cx - u * 0.56f, cy + u * 0.48f);
                path.lineTo(cx - u * 0.62f, cy + u * 0.92f);
                path.lineTo(cx - u * 0.22f, cy + u * 0.64f);
                c.drawPath(path, p);
                Path bolt = new Path();
                bolt.moveTo(cx - u * 0.42f, cy + u * 0.14f);
                bolt.lineTo(cx - u * 0.08f, cy - u * 0.26f);
                bolt.lineTo(cx + u * 0.12f, cy - u * 0.02f);
                bolt.lineTo(cx + u * 0.44f, cy - u * 0.26f);
                bolt.lineTo(cx + u * 0.08f, cy + u * 0.18f);
                bolt.lineTo(cx - u * 0.12f, cy - u * 0.04f);
                bolt.close();
                c.drawPath(bolt, fill);
                break;
            }
            case "instagram": {
                RectF r = new RectF(cx - u * 0.84f, cy - u * 0.84f, cx + u * 0.84f, cy + u * 0.84f);
                c.drawRoundRect(r, u * 0.44f, u * 0.44f, p);
                c.drawCircle(cx, cy, u * 0.36f, p);
                c.drawCircle(cx + u * 0.48f, cy - u * 0.46f, sw * 0.55f, fill);
                break;
            }
            case "youtube": {
                RectF r = new RectF(cx - u * 0.96f, cy - u * 0.64f, cx + u * 0.96f, cy + u * 0.64f);
                c.drawRoundRect(r, u * 0.32f, u * 0.32f, p);
                path.moveTo(cx - u * 0.20f, cy - u * 0.30f);
                path.lineTo(cx + u * 0.34f, cy);
                path.lineTo(cx - u * 0.20f, cy + u * 0.30f);
                path.close();
                c.drawPath(path, fill);
                break;
            }
            case "ytmusic": {
                c.drawCircle(cx, cy, u * 0.86f, p);
                c.drawCircle(cx, cy, u * 0.48f, thin);
                path.moveTo(cx - u * 0.14f, cy - u * 0.22f);
                path.lineTo(cx + u * 0.22f, cy);
                path.lineTo(cx - u * 0.14f, cy + u * 0.22f);
                path.close();
                c.drawPath(path, fill);
                break;
            }
            case "telegram": {
                path.moveTo(cx - u * 0.90f, cy - u * 0.06f);
                path.lineTo(cx + u * 0.88f, cy - u * 0.72f);
                path.lineTo(cx + u * 0.46f, cy + u * 0.78f);
                path.lineTo(cx - u * 0.08f, cy + u * 0.32f);
                path.lineTo(cx - u * 0.38f, cy + u * 0.58f);
                path.lineTo(cx - u * 0.32f, cy + u * 0.18f);
                path.close();
                c.drawPath(path, p);
                c.drawLine(cx - u * 0.24f, cy + u * 0.20f, cx + u * 0.65f, cy - u * 0.52f, thin);
                break;
            }
            case "camera": {
                RectF body = new RectF(cx - u * 0.94f, cy - u * 0.52f, cx + u * 0.94f, cy + u * 0.72f);
                c.drawRoundRect(body, u * 0.26f, u * 0.26f, p);
                path.moveTo(cx - u * 0.38f, cy - u * 0.52f);
                path.lineTo(cx - u * 0.22f, cy - u * 0.80f);
                path.lineTo(cx + u * 0.22f, cy - u * 0.80f);
                path.lineTo(cx + u * 0.38f, cy - u * 0.52f);
                c.drawPath(path, p);
                c.drawCircle(cx, cy + u * 0.10f, u * 0.34f, p);
                c.drawCircle(cx + u * 0.54f, cy - u * 0.22f, sw * 0.42f, fill);
                break;
            }
            case "gallery": {
                RectF frame = new RectF(cx - u * 0.90f, cy - u * 0.74f, cx + u * 0.90f, cy + u * 0.74f);
                c.drawRoundRect(frame, u * 0.26f, u * 0.26f, p);
                c.drawCircle(cx - u * 0.38f, cy - u * 0.26f, u * 0.18f, fill);
                path.moveTo(cx - u * 0.72f, cy + u * 0.54f);
                path.lineTo(cx - u * 0.16f, cy - u * 0.02f);
                path.lineTo(cx + u * 0.16f, cy + u * 0.28f);
                path.lineTo(cx + u * 0.46f, cy - u * 0.12f);
                path.lineTo(cx + u * 0.76f, cy + u * 0.54f);
                c.drawPath(path, p);
                break;
            }
            case "browser": {
                c.drawCircle(cx, cy, u * 0.88f, p);
                RectF oval = new RectF(cx - u * 0.42f, cy - u * 0.88f, cx + u * 0.42f, cy + u * 0.88f);
                c.drawOval(oval, thin);
                c.drawLine(cx - u * 0.86f, cy - u * 0.24f, cx + u * 0.86f, cy - u * 0.24f, thin);
                c.drawLine(cx - u * 0.86f, cy + u * 0.24f, cx + u * 0.86f, cy + u * 0.24f, thin);
                break;
            }
            case "settings": {
                // Crisp 8-tooth gear
                int teeth = 8;
                float rOut = u * 0.90f;
                float rIn = u * 0.68f;
                for (int i = 0; i < teeth; i++) {
                    double a0 = Math.toRadians(i * 45 - 12);
                    double a1 = Math.toRadians(i * 45 + 12);
                    double a2 = Math.toRadians(i * 45 + 22);
                    double a3 = Math.toRadians(i * 45 + 33);
                    float x0 = cx + (float) Math.cos(a0) * rOut;
                    float y0 = cy + (float) Math.sin(a0) * rOut;
                    float x1 = cx + (float) Math.cos(a1) * rOut;
                    float y1 = cy + (float) Math.sin(a1) * rOut;
                    float x2 = cx + (float) Math.cos(a2) * rIn;
                    float y2 = cy + (float) Math.sin(a2) * rIn;
                    float x3 = cx + (float) Math.cos(a3) * rIn;
                    float y3 = cy + (float) Math.sin(a3) * rIn;
                    if (i == 0) path.moveTo(x0, y0);
                    else path.lineTo(x0, y0);
                    path.lineTo(x1, y1);
                    path.lineTo(x2, y2);
                    path.lineTo(x3, y3);
                }
                path.close();
                c.drawPath(path, p);
                c.drawCircle(cx, cy, u * 0.30f, p);
                break;
            }
            case "calculator": {
                // Iconic bold +, -, = homage to the user's reference photo!
                p.setStrokeWidth(sw * 1.15f);
                // Plus top-left
                float lx = cx - u * 0.44f, ty = cy - u * 0.44f;
                c.drawLine(lx - u * 0.28f, ty, lx + u * 0.28f, ty, p);
                c.drawLine(lx, ty - u * 0.28f, lx, ty + u * 0.28f, p);
                // Minus bottom-left
                float by = cy + u * 0.44f;
                c.drawLine(lx - u * 0.28f, by, lx + u * 0.28f, by, p);
                // Equals right
                float rx = cx + u * 0.44f;
                c.drawLine(rx - u * 0.28f, cy - u * 0.16f, rx + u * 0.28f, cy - u * 0.16f, p);
                c.drawLine(rx - u * 0.28f, cy + u * 0.16f, rx + u * 0.28f, cy + u * 0.16f, p);
                break;
            }
            case "music": {
                // Double beamed music note
                c.drawCircle(cx - u * 0.44f, cy + u * 0.56f, u * 0.24f, fill);
                c.drawCircle(cx + u * 0.46f, cy + u * 0.38f, u * 0.24f, fill);
                c.drawLine(cx - u * 0.24f, cy + u * 0.52f, cx - u * 0.24f, cy - u * 0.56f, p);
                c.drawLine(cx + u * 0.66f, cy + u * 0.34f, cx + u * 0.66f, cy - u * 0.74f, p);
                c.drawLine(cx - u * 0.24f, cy - u * 0.56f, cx + u * 0.66f, cy - u * 0.74f, p);
                break;
            }
            case "spotify": {
                c.drawCircle(cx, cy, u * 0.88f, p);
                RectF a1 = new RectF(cx - u * 0.58f, cy - u * 0.36f, cx + u * 0.58f, cy + u * 0.62f);
                RectF a2 = new RectF(cx - u * 0.48f, cy - u * 0.04f, cx + u * 0.48f, cy + u * 0.82f);
                RectF a3 = new RectF(cx - u * 0.38f, cy + u * 0.26f, cx + u * 0.38f, cy + u * 0.96f);
                c.drawArc(a1, 210, 120, false, thin);
                c.drawArc(a2, 212, 116, false, thin);
                c.drawArc(a3, 215, 110, false, thin);
                break;
            }
            case "video":
            case "prime": {
                c.drawCircle(cx, cy, u * 0.86f, p);
                path.moveTo(cx - u * 0.22f, cy - u * 0.36f);
                path.lineTo(cx + u * 0.42f, cy);
                path.lineTo(cx - u * 0.22f, cy + u * 0.36f);
                path.close();
                c.drawPath(path, fill);
                break;
            }
            case "netflix": {
                // Bold stylized N
                c.drawLine(cx - u * 0.48f, cy + u * 0.82f, cx - u * 0.48f, cy - u * 0.82f, p);
                c.drawLine(cx + u * 0.48f, cy + u * 0.82f, cx + u * 0.48f, cy - u * 0.82f, p);
                c.drawLine(cx - u * 0.46f, cy - u * 0.78f, cx + u * 0.46f, cy + u * 0.78f, p);
                break;
            }
            case "game": {
                // Sleek gamepad controller
                RectF pad = new RectF(cx - u * 0.96f, cy - u * 0.50f, cx + u * 0.96f, cy + u * 0.56f);
                c.drawRoundRect(pad, u * 0.46f, u * 0.46f, p);
                // D-pad
                c.drawLine(cx - u * 0.58f, cy + u * 0.03f, cx - u * 0.22f, cy + u * 0.03f, thin);
                c.drawLine(cx - u * 0.40f, cy - u * 0.15f, cx - u * 0.40f, cy + u * 0.21f, thin);
                // Action buttons
                c.drawCircle(cx + u * 0.34f, cy - u * 0.10f, sw * 0.46f, fill);
                c.drawCircle(cx + u * 0.56f, cy + u * 0.14f, sw * 0.46f, fill);
                break;
            }
            case "clock": {
                c.drawCircle(cx, cy, u * 0.88f, p);
                c.drawLine(cx, cy, cx, cy - u * 0.50f, p);
                c.drawLine(cx, cy, cx + u * 0.38f, cy + u * 0.18f, p);
                c.drawCircle(cx, cy, sw * 0.45f, fill);
                break;
            }
            case "calendar": {
                RectF box = new RectF(cx - u * 0.84f, cy - u * 0.68f, cx + u * 0.84f, cy + u * 0.82f);
                c.drawRoundRect(box, u * 0.26f, u * 0.26f, p);
                c.drawLine(cx - u * 0.82f, cy - u * 0.20f, cx + u * 0.82f, cy - u * 0.20f, thin);
                c.drawLine(cx - u * 0.42f, cy - u * 0.90f, cx - u * 0.42f, cy - u * 0.52f, p);
                c.drawLine(cx + u * 0.42f, cy - u * 0.90f, cx + u * 0.42f, cy - u * 0.52f, p);
                c.drawCircle(cx - u * 0.32f, cy + u * 0.28f, sw * 0.48f, fill);
                c.drawCircle(cx + u * 0.28f, cy + u * 0.28f, sw * 0.48f, fill);
                break;
            }
            case "contacts": {
                c.drawCircle(cx, cy - u * 0.32f, u * 0.34f, p);
                RectF shoulders = new RectF(cx - u * 0.72f, cy + u * 0.18f, cx + u * 0.72f, cy + u * 1.16f);
                c.drawArc(shoulders, 195, 150, false, p);
                break;
            }
            case "mail": {
                RectF env = new RectF(cx - u * 0.92f, cy - u * 0.62f, cx + u * 0.92f, cy + u * 0.62f);
                c.drawRoundRect(env, u * 0.22f, u * 0.22f, p);
                path.moveTo(cx - u * 0.82f, cy - u * 0.46f);
                path.lineTo(cx, cy + u * 0.12f);
                path.lineTo(cx + u * 0.82f, cy - u * 0.46f);
                c.drawPath(path, p);
                break;
            }
            case "maps": {
                path.moveTo(cx, cy + u * 0.90f);
                path.quadTo(cx - u * 0.76f, cy + u * 0.12f, cx - u * 0.68f, cy - u * 0.28f);
                RectF top = new RectF(cx - u * 0.68f, cy - u * 0.92f, cx + u * 0.68f, cy + u * 0.38f);
                path.arcTo(top, 180, 180, false);
                path.quadTo(cx + u * 0.76f, cy + u * 0.12f, cx, cy + u * 0.90f);
                path.close();
                c.drawPath(path, p);
                c.drawCircle(cx, cy - u * 0.26f, u * 0.26f, p);
                break;
            }
            case "playstore": {
                path.moveTo(cx - u * 0.56f, cy - u * 0.78f);
                path.lineTo(cx + u * 0.78f, cy);
                path.lineTo(cx - u * 0.56f, cy + u * 0.78f);
                path.close();
                c.drawPath(path, p);
                c.drawLine(cx - u * 0.48f, cy - u * 0.64f, cx + u * 0.22f, cy + u * 0.24f, thin);
                c.drawLine(cx - u * 0.48f, cy + u * 0.64f, cx + u * 0.22f, cy - u * 0.24f, thin);
                break;
            }
            case "files": {
                path.moveTo(cx - u * 0.88f, cy - u * 0.46f);
                path.lineTo(cx - u * 0.88f, cy - u * 0.68f);
                path.lineTo(cx - u * 0.22f, cy - u * 0.68f);
                path.lineTo(cx - u * 0.02f, cy - u * 0.42f);
                path.lineTo(cx + u * 0.88f, cy - u * 0.42f);
                path.lineTo(cx + u * 0.88f, cy + u * 0.66f);
                path.lineTo(cx - u * 0.88f, cy + u * 0.66f);
                path.close();
                c.drawPath(path, p);
                break;
            }
            case "notes":
            case "document": {
                RectF doc = new RectF(cx - u * 0.68f, cy - u * 0.84f, cx + u * 0.68f, cy + u * 0.84f);
                c.drawRoundRect(doc, u * 0.22f, u * 0.22f, p);
                c.drawLine(cx - u * 0.34f, cy - u * 0.30f, cx + u * 0.34f, cy - u * 0.30f, thin);
                c.drawLine(cx - u * 0.34f, cy + u * 0.04f, cx + u * 0.34f, cy + u * 0.04f, thin);
                c.drawLine(cx - u * 0.34f, cy + u * 0.38f, cx + u * 0.14f, cy + u * 0.38f, thin);
                break;
            }
            case "weather": {
                RectF cloud = new RectF(cx - u * 0.86f, cy - u * 0.08f, cx + u * 0.86f, cy + u * 0.68f);
                c.drawRoundRect(cloud, u * 0.38f, u * 0.38f, p);
                c.drawCircle(cx - u * 0.16f, cy - u * 0.22f, u * 0.38f, p);
                c.drawCircle(cx + u * 0.40f, cy - u * 0.44f, u * 0.24f, fill);
                break;
            }
            case "mic": {
                RectF capsule = new RectF(cx - u * 0.32f, cy - u * 0.86f, cx + u * 0.32f, cy + u * 0.12f);
                c.drawRoundRect(capsule, u * 0.32f, u * 0.32f, p);
                RectF cradle = new RectF(cx - u * 0.60f, cy - u * 0.28f, cx + u * 0.60f, cy + u * 0.44f);
                c.drawArc(cradle, 0, 180, false, p);
                c.drawLine(cx, cy + u * 0.44f, cx, cy + u * 0.84f, p);
                c.drawLine(cx - u * 0.36f, cy + u * 0.84f, cx + u * 0.36f, cy + u * 0.84f, p);
                break;
            }
            case "wallet":
            case "bank": {
                RectF w = new RectF(cx - u * 0.90f, cy - u * 0.58f, cx + u * 0.90f, cy + u * 0.66f);
                c.drawRoundRect(w, u * 0.24f, u * 0.24f, p);
                c.drawLine(cx - u * 0.86f, cy - u * 0.12f, cx + u * 0.86f, cy - u * 0.12f, thin);
                c.drawCircle(cx + u * 0.46f, cy + u * 0.26f, sw * 0.58f, fill);
                break;
            }
            case "shopping": {
                path.moveTo(cx - u * 0.72f, cy - u * 0.30f);
                path.lineTo(cx + u * 0.72f, cy - u * 0.30f);
                path.lineTo(cx + u * 0.62f, cy + u * 0.80f);
                path.lineTo(cx - u * 0.62f, cy + u * 0.80f);
                path.close();
                c.drawPath(path, p);
                RectF handle = new RectF(cx - u * 0.36f, cy - u * 0.82f, cx + u * 0.36f, cy + u * 0.04f);
                c.drawArc(handle, 180, 180, false, p);
                break;
            }
            case "shield": {
                path.moveTo(cx, cy - u * 0.88f);
                path.lineTo(cx + u * 0.74f, cy - u * 0.52f);
                path.lineTo(cx + u * 0.66f, cy + u * 0.14f);
                path.quadTo(cx + u * 0.50f, cy + u * 0.66f, cx, cy + u * 0.92f);
                path.quadTo(cx - u * 0.50f, cy + u * 0.66f, cx - u * 0.66f, cy + u * 0.14f);
                path.lineTo(cx - u * 0.74f, cy - u * 0.52f);
                path.close();
                c.drawPath(path, p);
                c.drawLine(cx - u * 0.26f, cy + u * 0.04f, cx - u * 0.04f, cy + u * 0.26f, thin);
                c.drawLine(cx - u * 0.04f, cy + u * 0.26f, cx + u * 0.32f, cy - u * 0.20f, thin);
                break;
            }
            case "heart": {
                path.moveTo(cx, cy + u * 0.80f);
                path.cubicTo(cx - u * 0.96f, cy + u * 0.20f, cx - u * 1.00f, cy - u * 0.68f, cx - u * 0.44f, cy - u * 0.72f);
                path.quadTo(cx - u * 0.12f, cy - u * 0.72f, cx, cy - u * 0.36f);
                path.quadTo(cx + u * 0.12f, cy - u * 0.72f, cx + u * 0.44f, cy - u * 0.72f);
                path.cubicTo(cx + u * 1.00f, cy - u * 0.68f, cx + u * 0.96f, cy + u * 0.20f, cx, cy + u * 0.80f);
                path.close();
                c.drawPath(path, p);
                break;
            }
            case "sparkle": {
                path.moveTo(cx, cy - u * 0.90f);
                path.quadTo(cx + u * 0.14f, cy - u * 0.14f, cx + u * 0.90f, cy);
                path.quadTo(cx + u * 0.14f, cy + u * 0.14f, cx, cy + u * 0.90f);
                path.quadTo(cx - u * 0.14f, cy + u * 0.14f, cx - u * 0.90f, cy);
                path.quadTo(cx - u * 0.14f, cy - u * 0.14f, cx, cy - u * 0.90f);
                path.close();
                c.drawPath(path, fill);
                break;
            }
            case "search": {
                c.drawCircle(cx - u * 0.14f, cy - u * 0.14f, u * 0.56f, p);
                c.drawLine(cx + u * 0.28f, cy + u * 0.28f, cx + u * 0.78f, cy + u * 0.78f, p);
                break;
            }
            case "download": {
                c.drawLine(cx, cy - u * 0.74f, cx, cy + u * 0.30f, p);
                path.moveTo(cx - u * 0.42f, cy - u * 0.04f);
                path.lineTo(cx, cy + u * 0.38f);
                path.lineTo(cx + u * 0.42f, cy - u * 0.04f);
                c.drawPath(path, p);
                c.drawLine(cx - u * 0.70f, cy + u * 0.74f, cx + u * 0.70f, cy + u * 0.74f, p);
                break;
            }
            case "flashlight": {
                path.moveTo(cx - u * 0.44f, cy - u * 0.80f);
                path.lineTo(cx + u * 0.44f, cy - u * 0.80f);
                path.lineTo(cx + u * 0.26f, cy - u * 0.18f);
                path.lineTo(cx + u * 0.26f, cy + u * 0.82f);
                path.lineTo(cx - u * 0.26f, cy + u * 0.82f);
                path.lineTo(cx - u * 0.26f, cy - u * 0.18f);
                path.close();
                c.drawPath(path, p);
                c.drawCircle(cx, cy + u * 0.22f, sw * 0.48f, fill);
                break;
            }
            case "compass": {
                c.drawCircle(cx, cy, u * 0.88f, p);
                path.moveTo(cx + u * 0.42f, cy - u * 0.42f);
                path.lineTo(cx + u * 0.12f, cy + u * 0.12f);
                path.lineTo(cx - u * 0.42f, cy + u * 0.42f);
                path.lineTo(cx - u * 0.12f, cy - u * 0.12f);
                path.close();
                c.drawPath(path, fill);
                break;
            }
            case "twitter": {
                // Bold sleek X
                c.drawLine(cx - u * 0.64f, cy - u * 0.68f, cx + u * 0.64f, cy + u * 0.68f, p);
                c.drawLine(cx + u * 0.64f, cy - u * 0.68f, cx - u * 0.64f, cy + u * 0.68f, p);
                break;
            }
            case "tiktok": {
                // Stylized music note glyph
                c.drawCircle(cx - u * 0.24f, cy + u * 0.48f, u * 0.30f, fill);
                c.drawLine(cx + u * 0.04f, cy + u * 0.46f, cx + u * 0.04f, cy - u * 0.72f, p);
                RectF hook = new RectF(cx + u * 0.04f, cy - u * 0.74f, cx + u * 0.68f, cy - u * 0.12f);
                c.drawArc(hook, 180, -140, false, p);
                break;
            }
            case "discord": {
                RectF visor = new RectF(cx - u * 0.88f, cy - u * 0.56f, cx + u * 0.88f, cy + u * 0.52f);
                c.drawRoundRect(visor, u * 0.48f, u * 0.48f, p);
                c.drawCircle(cx - u * 0.34f, cy + u * 0.04f, sw * 0.68f, fill);
                c.drawCircle(cx + u * 0.34f, cy + u * 0.04f, sw * 0.68f, fill);
                break;
            }
            case "snapchat": {
                path.moveTo(cx, cy - u * 0.80f);
                path.quadTo(cx + u * 0.52f, cy - u * 0.76f, cx + u * 0.48f, cy - u * 0.12f);
                path.quadTo(cx + u * 0.82f, cy + u * 0.48f, cx + u * 0.86f, cy + u * 0.62f);
                path.quadTo(cx + u * 0.32f, cy + u * 0.66f, cx, cy + u * 0.86f);
                path.quadTo(cx - u * 0.32f, cy + u * 0.66f, cx - u * 0.86f, cy + u * 0.62f);
                path.quadTo(cx - u * 0.82f, cy + u * 0.48f, cx - u * 0.48f, cy - u * 0.12f);
                path.quadTo(cx - u * 0.52f, cy - u * 0.76f, cx, cy - u * 0.80f);
                path.close();
                c.drawPath(path, p);
                break;
            }
            case "drive": {
                path.moveTo(cx, cy - u * 0.74f);
                path.lineTo(cx + u * 0.82f, cy + u * 0.62f);
                path.lineTo(cx - u * 0.82f, cy + u * 0.62f);
                path.close();
                c.drawPath(path, p);
                break;
            }
            case "videocall": {
                RectF cam = new RectF(cx - u * 0.90f, cy - u * 0.50f, cx + u * 0.28f, cy + u * 0.50f);
                c.drawRoundRect(cam, u * 0.24f, u * 0.24f, p);
                path.moveTo(cx + u * 0.34f, cy - u * 0.16f);
                path.lineTo(cx + u * 0.88f, cy - u * 0.44f);
                path.lineTo(cx + u * 0.88f, cy + u * 0.44f);
                path.lineTo(cx + u * 0.34f, cy + u * 0.16f);
                path.close();
                c.drawPath(path, p);
                break;
            }
            case "home": {
                path.moveTo(cx - u * 0.86f, cy - u * 0.04f);
                path.lineTo(cx, cy - u * 0.80f);
                path.lineTo(cx + u * 0.86f, cy - u * 0.04f);
                c.drawPath(path, p);
                path.reset();
                path.moveTo(cx - u * 0.58f, cy + u * 0.08f);
                path.lineTo(cx - u * 0.58f, cy + u * 0.78f);
                path.lineTo(cx + u * 0.58f, cy + u * 0.78f);
                path.lineTo(cx + u * 0.58f, cy + u * 0.08f);
                c.drawPath(path, p);
                break;
            }
            case "share": {
                c.drawCircle(cx - u * 0.54f, cy, u * 0.22f, fill);
                c.drawCircle(cx + u * 0.52f, cy - u * 0.52f, u * 0.22f, fill);
                c.drawCircle(cx + u * 0.52f, cy + u * 0.52f, u * 0.22f, fill);
                c.drawLine(cx - u * 0.36f, cy - u * 0.08f, cx + u * 0.36f, cy - u * 0.44f, p);
                c.drawLine(cx - u * 0.36f, cy + u * 0.08f, cx + u * 0.36f, cy + u * 0.44f, p);
                break;
            }
            case "food": {
                c.drawArc(new RectF(cx - u * 0.82f, cy - u * 0.42f, cx + u * 0.82f, cy + u * 0.92f),
                        180, 180, false, p);
                c.drawLine(cx - u * 0.92f, cy + u * 0.32f, cx + u * 0.92f, cy + u * 0.32f, p);
                c.drawCircle(cx, cy - u * 0.56f, sw * 0.52f, fill);
                break;
            }
            case "car": {
                RectF lower = new RectF(cx - u * 0.86f, cy - u * 0.08f, cx + u * 0.86f, cy + u * 0.50f);
                c.drawRoundRect(lower, u * 0.24f, u * 0.24f, p);
                path.moveTo(cx - u * 0.58f, cy - u * 0.08f);
                path.lineTo(cx - u * 0.36f, cy - u * 0.60f);
                path.lineTo(cx + u * 0.36f, cy - u * 0.60f);
                path.lineTo(cx + u * 0.58f, cy - u * 0.08f);
                c.drawPath(path, p);
                c.drawCircle(cx - u * 0.44f, cy + u * 0.58f, u * 0.16f, fill);
                c.drawCircle(cx + u * 0.44f, cy + u * 0.58f, u * 0.16f, fill);
                break;
            }
            case "radio":
            case "news": {
                RectF box = new RectF(cx - u * 0.86f, cy - u * 0.58f, cx + u * 0.86f, cy + u * 0.68f);
                c.drawRoundRect(box, u * 0.24f, u * 0.24f, p);
                c.drawLine(cx - u * 0.48f, cy - u * 0.12f, cx + u * 0.48f, cy - u * 0.12f, thin);
                c.drawLine(cx - u * 0.48f, cy + u * 0.24f, cx + u * 0.12f, cy + u * 0.24f, thin);
                c.drawCircle(cx + u * 0.40f, cy + u * 0.26f, sw * 0.55f, fill);
                break;
            }
            case "palette": {
                c.drawCircle(cx, cy, u * 0.82f, p);
                c.drawCircle(cx - u * 0.30f, cy - u * 0.24f, sw * 0.5f, fill);
                c.drawCircle(cx + u * 0.26f, cy - u * 0.30f, sw * 0.5f, fill);
                c.drawCircle(cx + u * 0.32f, cy + u * 0.22f, sw * 0.5f, fill);
                break;
            }
            case "book": {
                c.drawRoundRect(new RectF(cx - u * 0.68f, cy - u * 0.82f, cx + u * 0.68f, cy + u * 0.82f),
                        u * 0.20f, u * 0.20f, p);
                c.drawLine(cx - u * 0.32f, cy - u * 0.80f, cx - u * 0.32f, cy + u * 0.80f, thin);
                break;
            }
            case "sim": {
                path.moveTo(cx - u * 0.58f, cy - u * 0.80f);
                path.lineTo(cx + u * 0.22f, cy - u * 0.80f);
                path.lineTo(cx + u * 0.62f, cy - u * 0.40f);
                path.lineTo(cx + u * 0.62f, cy + u * 0.80f);
                path.lineTo(cx - u * 0.58f, cy + u * 0.80f);
                path.close();
                c.drawPath(path, p);
                c.drawRoundRect(new RectF(cx - u * 0.26f, cy - u * 0.14f, cx + u * 0.30f, cy + u * 0.44f),
                        u * 0.10f, u * 0.10f, thin);
                break;
            }
            case "linkedin": {
                c.drawRoundRect(new RectF(cx - u * 0.78f, cy - u * 0.78f, cx + u * 0.78f, cy + u * 0.78f),
                        u * 0.26f, u * 0.26f, p);
                c.drawCircle(cx - u * 0.34f, cy - u * 0.32f, sw * 0.46f, fill);
                c.drawLine(cx - u * 0.34f, cy - u * 0.04f, cx - u * 0.34f, cy + u * 0.42f, thin);
                c.drawLine(cx + u * 0.06f, cy - u * 0.04f, cx + u * 0.06f, cy + u * 0.42f, thin);
                c.drawArc(new RectF(cx + u * 0.06f, cy - u * 0.08f, cx + u * 0.44f, cy + u * 0.30f),
                        180, 180, false, thin);
                c.drawLine(cx + u * 0.44f, cy + u * 0.10f, cx + u * 0.44f, cy + u * 0.42f, thin);
                break;
            }
            case "reddit": {
                c.drawCircle(cx, cy + u * 0.08f, u * 0.62f, p);
                c.drawCircle(cx - u * 0.24f, cy + u * 0.04f, sw * 0.48f, fill);
                c.drawCircle(cx + u * 0.24f, cy + u * 0.04f, sw * 0.48f, fill);
                c.drawLine(cx, cy - u * 0.54f, cx + u * 0.26f, cy - u * 0.86f, thin);
                c.drawCircle(cx + u * 0.38f, cy - u * 0.86f, sw * 0.42f, fill);
                break;
            }
            case "pinterest": {
                c.drawCircle(cx, cy, u * 0.86f, p);
                c.drawLine(cx - u * 0.14f, cy + u * 0.56f, cx + u * 0.02f, cy - u * 0.40f, p);
                c.drawArc(new RectF(cx - u * 0.32f, cy - u * 0.46f, cx + u * 0.42f, cy + u * 0.20f),
                        200, 220, false, p);
                break;
            }
            case "translate": {
                c.drawLine(cx - u * 0.64f, cy - u * 0.48f, cx + u * 0.06f, cy - u * 0.48f, thin);
                c.drawLine(cx - u * 0.30f, cy - u * 0.72f, cx - u * 0.30f, cy - u * 0.48f, thin);
                c.drawLine(cx - u * 0.52f, cy + u * 0.18f, cx - u * 0.08f, cy - u * 0.44f, thin);
                c.drawLine(cx + u * 0.16f, cy + u * 0.74f, cx + u * 0.46f, cy - u * 0.08f, thin);
                c.drawLine(cx + u * 0.46f, cy - u * 0.08f, cx + u * 0.76f, cy + u * 0.74f, thin);
                c.drawLine(cx + u * 0.28f, cy + u * 0.42f, cx + u * 0.64f, cy + u * 0.42f, thin);
                break;
            }
            default: {
                // Clean liquid sparkle fallback
                c.drawCircle(cx, cy, u * 0.56f, p);
                c.drawCircle(cx, cy, u * 0.20f, fill);
                break;
            }
        }
    }
}
