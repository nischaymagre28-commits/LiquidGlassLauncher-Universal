package com.liquidglass.launcher;

import android.graphics.Bitmap;
import android.graphics.Color;

public final class ColorUtilsX {
    private ColorUtilsX() {}

    public static int withAlpha(int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)),
                Color.red(color), Color.green(color), Color.blue(color));
    }

    public static int blend(int c1, int c2, float ratio) {
        float r = Math.max(0f, Math.min(1f, ratio));
        float ir = 1f - r;
        int a = (int) (Color.alpha(c1) * ir + Color.alpha(c2) * r);
        int red = (int) (Color.red(c1) * ir + Color.red(c2) * r);
        int green = (int) (Color.green(c1) * ir + Color.green(c2) * r);
        int blue = (int) (Color.blue(c1) * ir + Color.blue(c2) * r);
        return Color.argb(a, red, green, blue);
    }

    public static int boostVibrancy(int color) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        if (hsv[1] < 0.14f) {
            // Neutral icon -> cool liquid chrome cyan-emerald tint
            return Color.parseColor("#FF2AE898");
        }
        hsv[1] = Math.max(0.72f, Math.min(1.0f, hsv[1] * 1.18f));
        hsv[2] = Math.max(0.86f, Math.min(1.0f, hsv[2] * 1.12f));
        return Color.HSVToColor(hsv);
    }

    public static int darkenForObsidian(int color, float factor) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[1] = Math.min(1f, hsv[1] * 0.85f);
        hsv[2] = Math.max(0.06f, Math.min(0.28f, hsv[2] * factor));
        return Color.HSVToColor(hsv);
    }

    public static int lighten(int color, float amount) {
        return blend(color, Color.WHITE, amount);
    }

    /**
     * Extracts the most vibrant dominant color from a small sample of the bitmap.
     * Safe against null, recycled, or fully transparent bitmaps.
     */
    public static int extractVibrantColor(Bitmap bmp, int fallback) {
        if (bmp == null || bmp.isRecycled()) return fallback;
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        if (w <= 0 || h <= 0) return fallback;

        int stepX = Math.max(1, w / 16);
        int stepY = Math.max(1, h / 16);
        float[] hsv = new float[3];

        // 12 hue buckets weighted by saturation & value
        float[] hueWeight = new float[12];
        double[] sumR = new double[12];
        double[] sumG = new double[12];
        double[] sumB = new double[12];

        for (int y = stepY; y < h - stepY; y += stepY) {
            for (int x = stepX; x < w - stepX; x += stepX) {
                int p = bmp.getPixel(x, y);
                if (Color.alpha(p) < 120) continue;
                Color.colorToHSV(p, hsv);
                float sat = hsv[1];
                float val = hsv[2];
                // Skip near white, near black, and dull grays
                if (sat < 0.22f || val < 0.20f) continue;
                if (sat < 0.30f && val > 0.88f) continue;

                int bucket = ((int) (hsv[0] / 30f)) % 12;
                float weight = sat * sat * (0.4f + 0.6f * val);
                hueWeight[bucket] += weight;
                sumR[bucket] += Color.red(p) * weight;
                sumG[bucket] += Color.green(p) * weight;
                sumB[bucket] += Color.blue(p) * weight;
            }
        }

        int best = -1;
        float maxW = 0.01f;
        for (int i = 0; i < 12; i++) {
            if (hueWeight[i] > maxW) {
                maxW = hueWeight[i];
                best = i;
            }
        }
        if (best < 0) return fallback;
        int r = (int) Math.min(255, sumR[best] / hueWeight[best]);
        int g = (int) Math.min(255, sumG[best] / hueWeight[best]);
        int b = (int) Math.min(255, sumB[best] / hueWeight[best]);
        return boostVibrancy(Color.rgb(r, g, b));
    }
}
