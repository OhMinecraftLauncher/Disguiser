package com.oceancreation.disguiser.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** View helpers: rounded shapes, ripples, buttons, labels. */
public final class Ui {

    private Ui() {
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    public static LinearLayout.LayoutParams lpMargins(int w, int h, int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(left, top, right, bottom);
        return p;
    }

    public static GradientDrawable round(int fill, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        g.setCornerRadius(radiusPx);
        return g;
    }

    public static GradientDrawable roundStroke(int fill, float radiusPx, int strokeColor, float strokePx) {
        GradientDrawable g = round(fill, radiusPx);
        g.setStroke(Math.max(1, Math.round(strokePx)), strokeColor);
        return g;
    }

    public static GradientDrawable circle(int fill) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(fill);
        return g;
    }

    public static Drawable ripple(int rippleColor, Drawable content) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    public static LinearLayout rowCenter(Context c) {
        LinearLayout l = row(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    /** style: 0 regular, 1 medium, 2 bold */
    public static TextView tv(Context c, CharSequence text, float sp, int color, int style) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (style == 1) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        else if (style == 2) t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    public static ImageView image(Context c, int resId, int tint, int sizeDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(resId);
        iv.setColorFilter(tint);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int s = dp(c, sizeDp);
        iv.setLayoutParams(lp(s, s));
        int p = dp(c, sizeDp * 0.2f);
        iv.setPadding(p, p, p, p);
        return iv;
    }

    /** Circular icon button with ripple. */
    public static ImageView iconButton(Context c, Theme t, int resId, int tint, int sizeDp, View.OnClickListener l) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(resId);
        iv.setColorFilter(tint);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int s = dp(c, sizeDp);
        int p = dp(c, sizeDp * 0.24f);
        iv.setPadding(p, p, p, p);
        iv.setBackground(ripple(t.onSurface & 0xFFFFFF | 0x33000000, circle(0x00000000)));
        iv.setLayoutParams(lp(s, s));
        iv.setClickable(true);
        iv.setFocusable(true);
        if (l != null) iv.setOnClickListener(l);
        return iv;
    }

    /**
     * Pill button. kind: 0 filled, 1 tonal, 2 outlined, 3 text, 4 error text
     */
    public static TextView button(Context c, Theme t, String label, int kind) {
        TextView b = new TextView(c);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        int px = dp(c, 18), py = dp(c, 10);
        b.setPadding(px, py, px, py);
        b.setMinHeight(dp(c, 44));
        b.setGravity(Gravity.CENTER);
        Drawable content;
        int rippleColor;
        switch (kind) {
            case 0:
                content = round(t.primary, dp(c, 22));
                b.setTextColor(t.onPrimary);
                rippleColor = t.onPrimary & 0xFFFFFF | 0x40000000;
                break;
            case 1:
                content = round(t.secondaryContainer, dp(c, 22));
                b.setTextColor(t.onSecondaryContainer);
                rippleColor = t.onSecondaryContainer & 0xFFFFFF | 0x33000000;
                break;
            case 2:
                content = roundStroke(0x00000000, dp(c, 22), t.outline, dp(c, 1));
                b.setTextColor(t.onSurface);
                rippleColor = t.onSurface & 0xFFFFFF | 0x22000000;
                break;
            case 4:
                content = round(0x00000000, dp(c, 22));
                b.setTextColor(t.error);
                rippleColor = t.error & 0xFFFFFF | 0x22000000;
                break;
            default:
                content = round(0x00000000, dp(c, 22));
                b.setTextColor(t.primary);
                rippleColor = t.primary & 0xFFFFFF | 0x33000000;
                break;
        }
        b.setBackground(ripple(rippleColor, content));
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    /** Material style radio indicator 22dp. */
    public static Drawable radio(Context c, Theme t, boolean checked) {
        int size = dp(c, 22);
        GradientDrawable outer = new GradientDrawable();
        outer.setShape(GradientDrawable.OVAL);
        outer.setColor(0x00000000);
        outer.setStroke(dp(c, 2), checked ? t.primary : t.onSurfaceVariant);
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(checked ? t.primary : 0x00000000);
        LayerDrawable ld = new LayerDrawable(new Drawable[]{outer, dot});
        int inset = dp(c, 6);
        ld.setLayerInset(1, inset, inset, inset, inset);
        ld.setBounds(0, 0, size, size);
        return ld;
    }

    public static View space(Context c, int heightDp) {
        View v = new View(c);
        v.setLayoutParams(lp(1, dp(c, heightDp)));
        return v;
    }

    public static View hSpace(Context c, int widthDp) {
        View v = new View(c);
        v.setLayoutParams(lp(dp(c, widthDp), 1));
        return v;
    }

    public static void setVisible(View v, boolean visible) {
        v.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    public static int dpWidth(Context c, float fraction, int parentWidthPx) {
        return (int) (parentWidthPx * fraction);
    }

    public static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
}
