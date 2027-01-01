package com.oceancreation.disguiser.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;

/** Icon rendering helpers: default icon drawing, app icon capture, PNG encoding. */
public final class IconUtil {

    public static final int ICON_SIZE = 192;

    private IconUtil() {
    }

    public static Bitmap defaultIcon(int size) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        float s = size;
        float radius = s * 0.22f;
        RectF full = new RectF(0, 0, s, s);
        p.setShader(new LinearGradient(0, 0, s, s, 0xFF8B6CFF, 0xFF4433C4, Shader.TileMode.CLAMP));
        c.drawRoundRect(full, radius, radius, p);

        // top-left glow
        p.setShader(new RadialGradient(s * 0.22f, s * 0.14f, s * 0.8f,
                new int[]{0x2EFFFFFF, 0x00FFFFFF}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(full, radius, radius, p);

        // droplet
        p.setShader(null);
        p.setColor(0xF5FFFFFF);
        float cx = s * 0.5f;
        c.drawCircle(cx, s * 0.59f, s * 0.235f, p);
        Path tip = new Path();
        tip.moveTo(cx, s * 0.155f);
        tip.cubicTo(cx + s * 0.09f, s * 0.24f, cx + s * 0.235f, s * 0.40f, cx + s * 0.235f, s * 0.59f);
        tip.lineTo(cx - s * 0.235f, s * 0.59f);
        tip.cubicTo(cx - s * 0.235f, s * 0.40f, cx - s * 0.09f, s * 0.24f, cx, s * 0.155f);
        tip.close();
        c.drawPath(tip, p);

        // eyes
        p.setColor(0xFF4C3BD0);
        float er = s * 0.048f;
        c.drawCircle(cx - s * 0.095f, s * 0.585f, er, p);
        c.drawCircle(cx + s * 0.095f, s * 0.585f, er, p);
        return bmp;
    }

    /** Renders the launcher icon of an installed app into a square bitmap. */
    public static Bitmap renderAppIcon(Context ctx, String pkg, int size) {
        Drawable d;
        try {
            d = ctx.getPackageManager().getApplicationIcon(pkg);
        } catch (Throwable e) {
            return defaultIcon(size);
        }
        if (Build.VERSION.SDK_INT >= 26 && d instanceof AdaptiveIconDrawable) {
            int big = size * 3 / 2;
            Bitmap full = Bitmap.createBitmap(big, big, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(full);
            d.setBounds(0, 0, big, big);
            d.draw(c);
            int off = (big - size) / 2;
            return Bitmap.createBitmap(full, off, off, size, size);
        }
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        d.setBounds(0, 0, size, size);
        d.draw(c);
        return b;
    }

    /** Center-crops and scales a bitmap to an exact square. */
    public static Bitmap scaleSquare(Bitmap src, int size) {
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        float scale = Math.max((float) size / src.getWidth(), (float) size / src.getHeight());
        Matrix m = new Matrix();
        m.setScale(scale, scale);
        m.postTranslate((size - src.getWidth() * scale) / 2f, (size - src.getHeight() * scale) / 2f);
        c.drawBitmap(src, m, p);
        return out;
    }

    /** Returns a copy of the bitmap with rounded corners. */
    public static Bitmap rounded(Bitmap src, float radiusPx) {
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        Path clip = new Path();
        clip.addRoundRect(new RectF(0, 0, src.getWidth(), src.getHeight()), radiusPx, radiusPx, Path.Direction.CW);
        c.clipPath(clip);
        c.drawBitmap(src, 0, 0, p);
        return out;
    }

    public static byte[] toPng(Bitmap b) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.PNG, 100, bos);
        return bos.toByteArray();
    }

    public static void savePng(Bitmap b, File f) throws Exception {
        if (f.getParentFile() != null) f.getParentFile().mkdirs();
        try (FileOutputStream out = new FileOutputStream(f)) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }
}
