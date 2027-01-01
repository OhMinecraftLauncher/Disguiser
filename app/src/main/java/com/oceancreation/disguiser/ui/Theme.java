package com.oceancreation.disguiser.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;

/**
 * Material 3-ish palette. Uses the device dynamic accent colour on Android 12+ (like Shizuku)
 * and falls back to the classic purple seed.
 */
public final class Theme {

    public final boolean dark;
    public final int primary;
    public final int onPrimary;
    public final int primaryContainer;
    public final int onPrimaryContainer;
    public final int secondaryContainer;
    public final int onSecondaryContainer;
    public final int surface;
    public final int onSurface;
    public final int surfaceContainerLow;
    public final int surfaceContainer;
    public final int surfaceContainerHigh;
    public final int surfaceContainerHighest;
    public final int onSurfaceVariant;
    public final int outline;
    public final int outlineVariant;
    public final int error;
    public final int onError;
    public final int errorContainer;
    public final int onErrorContainer;

    private Theme(boolean dark, int seed) {
        this.dark = dark;
        if (!dark) {
            primary = ensureMaxLuminance(seed, 0.155);
            onPrimary = 0xFFFFFFFF;
            primaryContainer = mix(primary, 0xFFFFFFFF, 0.85f);
            onPrimaryContainer = mix(primary, 0xFF000000, 0.55f);
            secondaryContainer = mix(primary, 0xFFFFFFFF, 0.88f);
            onSecondaryContainer = mix(primary, 0xFF000000, 0.62f);
            surface = 0xFFFDF8FF;
            onSurface = 0xFF1C1B1F;
            surfaceContainerLow = 0xFFF7F2FA;
            surfaceContainer = 0xFFF3EDF7;
            surfaceContainerHigh = 0xFFECE6F0;
            surfaceContainerHighest = 0xFFE6E0E9;
            onSurfaceVariant = 0xFF49454F;
            outline = 0xFF79747E;
            outlineVariant = 0xFFCAC4D0;
            error = 0xFFB3261E;
            onError = 0xFFFFFFFF;
            errorContainer = 0xFFF9DEDC;
            onErrorContainer = 0xFF410E0B;
        } else {
            primary = ensureMinLuminance(seed, 0.42);
            onPrimary = mix(primary, 0xFF000000, 0.72f);
            primaryContainer = mix(primary, 0xFF000000, 0.60f);
            onPrimaryContainer = mix(primary, 0xFFFFFFFF, 0.78f);
            secondaryContainer = mix(primary, 0xFF000000, 0.72f);
            onSecondaryContainer = mix(primary, 0xFFFFFFFF, 0.78f);
            surface = 0xFF131218;
            onSurface = 0xFFE6E0E9;
            surfaceContainerLow = 0xFF1D1B20;
            surfaceContainer = 0xFF211F26;
            surfaceContainerHigh = 0xFF2B2930;
            surfaceContainerHighest = 0xFF36343B;
            onSurfaceVariant = 0xFFCAC4D0;
            outline = 0xFF938F99;
            outlineVariant = 0xFF49454F;
            error = 0xFFF2B8B5;
            onError = 0xFF601410;
            errorContainer = 0xFF8C1D18;
            onErrorContainer = 0xFFF9DEDC;
        }
    }

    public static Theme of(Context c) {
        boolean night = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        int seed = 0xFF6750A4;
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                seed = c.getColor(android.R.color.system_accent1_600);
            } catch (Throwable ignored) {
            }
        }
        return new Theme(night, seed);
    }

    // ------------------------------------------------------------------ colour math

    public static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = (int) (ar + (br - ar) * t + 0.5f);
        int g = (int) (ag + (bg - ag) * t + 0.5f);
        int bl = (int) (ab + (bb - ab) * t + 0.5f);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    public static double luminance(int color) {
        double r = linear((color >> 16) & 0xFF);
        double g = linear((color >> 8) & 0xFF);
        double b = linear(color & 0xFF);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double linear(int v) {
        double c = v / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static int ensureMaxLuminance(int color, double maxLum) {
        int out = color;
        for (int i = 0; i < 24 && luminance(out) > maxLum; i++) out = mix(out, 0xFF000000, 0.08f);
        return out;
    }

    private static int ensureMinLuminance(int color, double minLum) {
        int out = color;
        for (int i = 0; i < 24 && luminance(out) < minLum; i++) out = mix(out, 0xFFFFFFFF, 0.10f);
        return out;
    }
}
