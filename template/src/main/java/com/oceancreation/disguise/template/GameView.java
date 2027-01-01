package com.oceancreation.disguise.template;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * Shared base for the built-in mini games. Every game draws itself on a single canvas
 * (board + in-canvas buttons) so the whole game runs inside one lightweight Activity.
 */
abstract class GameView extends View {

    static final int COL_BG = 0xFF0D0F14;
    static final int COL_PANEL = 0xFF171A22;
    static final int COL_CELL = 0xFF1E222D;
    static final int COL_TEXT = 0xFFEAE8F2;
    static final int COL_SUB = 0xFF9693A6;
    static final int COL_ACCENT = 0xFFB9A4FF;
    static final int COL_BTN = 0xFF232838;
    static final int COL_BTN_DOWN = 0xFF333A4F;

    protected final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    protected final RectF rect = new RectF();
    protected float d;
    protected boolean active = true;
    protected boolean over = false;
    protected String lang = "zh";

    GameView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        setBackgroundColor(COL_BG);
    }

    void setLang(String l) {
        lang = (l == null || l.isEmpty()) ? "zh" : l;
    }

    protected boolean zh() {
        return !"en".equals(lang);
    }

    abstract void restart();

    void onShown() {
        active = true;
    }

    void onHidden() {
        active = false;
    }

    protected void fillRound(Canvas c, float l, float t, float r, float b, float rad, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        rect.set(l, t, r, b);
        c.drawRoundRect(rect, rad, rad, paint);
    }

    protected void text(Canvas c, String s, float x, float y, float size, int color, Paint.Align align, boolean bold) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setTextSize(size);
        paint.setTextAlign(align);
        paint.setFakeBoldText(bold);
        c.drawText(s, x, y, paint);
        paint.setFakeBoldText(false);
    }
}
