package com.oceancreation.disguise.template;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;

import java.util.ArrayDeque;
import java.util.Random;

class SnakeView extends GameView {

    private static final int N = 20;
    private static final String[] BTN_LABELS = {"▲", "◀", "▼", "▶"};

    private final int[] bx = new int[N * N + 8];
    private final int[] by = new int[N * N + 8];
    private int len;
    private int dirX = 1, dirY = 0;
    private final ArrayDeque<int[]> turnQueue = new ArrayDeque<>();
    private int foodX = 5, foodY = 10;
    private int score;
    private long interval = 150;
    private long lastMove;
    private boolean running;

    private final Random random = new Random();
    private float boardX, boardY, cellSize;
    private final float[][] btnRects = new float[4][4];
    private int activeBtn = -1;
    private float downX, downY;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!active || !running) return;
            long now = SystemClock.uptimeMillis();
            if (now - lastMove >= interval) {
                step();
                lastMove = now;
            }
            handler.postDelayed(this, 30);
        }
    };

    SnakeView(Context c) {
        super(c);
        restart();
    }

    @Override
    void restart() {
        len = 3;
        bx[0] = 8;
        by[0] = 10;
        bx[1] = 7;
        by[1] = 10;
        bx[2] = 6;
        by[2] = 10;
        dirX = 1;
        dirY = 0;
        turnQueue.clear();
        score = 0;
        interval = 150;
        over = false;
        running = true;
        spawnFood();
        lastMove = SystemClock.uptimeMillis();
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 30);
        invalidate();
    }

    @Override
    void onShown() {
        super.onShown();
        if (!over) running = true;
        lastMove = SystemClock.uptimeMillis();
        handler.removeCallbacks(tick);
        if (!over) handler.postDelayed(tick, 30);
    }

    @Override
    void onHidden() {
        super.onHidden();
        running = false;
        handler.removeCallbacks(tick);
        activeBtn = -1;
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    private void spawnFood() {
        for (int tries = 0; tries < 500; tries++) {
            int x = random.nextInt(N), y = random.nextInt(N);
            boolean taken = false;
            for (int i = 0; i < len; i++) {
                if (bx[i] == x && by[i] == y) {
                    taken = true;
                    break;
                }
            }
            if (!taken) {
                foodX = x;
                foodY = y;
                return;
            }
        }
    }

    /** Queues a turn; up to two turns are buffered so quick consecutive swipes both register. */
    private void turn(int dx, int dy) {
        if (over) return;
        int lastX = dirX, lastY = dirY;
        if (!turnQueue.isEmpty()) {
            int[] last = turnQueue.peekLast();
            lastX = last[0];
            lastY = last[1];
        }
        if (dx == lastX && dy == lastY) return;
        if (dx == -lastX && dy == -lastY) return;
        if (turnQueue.size() >= 2) return;
        turnQueue.add(new int[]{dx, dy});
    }

    private void step() {
        if (over) return;
        while (!turnQueue.isEmpty()) {
            int[] d = turnQueue.poll();
            if (d[0] == dirX && d[1] == dirY) continue;
            if (d[0] == -dirX && d[1] == -dirY) continue;
            dirX = d[0];
            dirY = d[1];
            break;
        }
        int hx = bx[0] + dirX;
        int hy = by[0] + dirY;
        if (hx < 0 || hx >= N || hy < 0 || hy >= N) {
            gameOver();
            return;
        }
        boolean eat = (hx == foodX && hy == foodY);
        int limit = eat ? len : len - 1;
        for (int i = 0; i < limit; i++) {
            if (bx[i] == hx && by[i] == hy) {
                gameOver();
                return;
            }
        }
        if (eat) {
            len++;
        }
        int newLen = eat ? len : len;
        for (int i = newLen - 1; i >= 1; i--) {
            bx[i] = bx[i - 1];
            by[i] = by[i - 1];
        }
        bx[0] = hx;
        by[0] = hy;
        if (eat) {
            score += 10;
            if (score % 50 == 0 && interval > 70) interval -= 8;
            spawnFood();
        }
        invalidate();
    }

    private void gameOver() {
        over = true;
        running = false;
        handler.removeCallbacks(tick);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        float infoH = 46 * d;
        float ctrlH = 136 * d;
        float availH = h - infoH - ctrlH - 12 * d;
        cellSize = Math.min((w - 28 * d) / N, availH / N);
        if (cellSize <= 0) return;
        float size = cellSize * N;
        boardX = (w - size) / 2f;
        boardY = infoH + 4 * d + (availH - size) / 2f;

        text(canvas, zh() ? "分数" : "SCORE", 18 * d, 18 * d, 10 * d, COL_SUB, Paint.Align.LEFT, false);
        text(canvas, String.valueOf(score), 18 * d, 39 * d, 18 * d, COL_TEXT, Paint.Align.LEFT, true);
        text(canvas, zh() ? "长度" : "LENGTH", 112 * d, 18 * d, 10 * d, COL_SUB, Paint.Align.LEFT, false);
        text(canvas, String.valueOf(len), 112 * d, 39 * d, 18 * d, COL_TEXT, Paint.Align.LEFT, true);
        text(canvas, zh() ? "滑动棋盘或点方向键" : "Swipe or use the pad", w - 18 * d, 39 * d, 11 * d, COL_SUB, Paint.Align.RIGHT, false);

        fillRound(canvas, boardX - 6 * d, boardY - 6 * d, boardX + size + 6 * d, boardY + size + 6 * d, 14 * d, COL_PANEL);

        // checkerboard
        paint.setStyle(Paint.Style.FILL);
        for (int y = 0; y < N; y++) {
            for (int x = 0; x < N; x++) {
                if (((x + y) & 1) == 0) {
                    paint.setColor(0xFF1A1E28);
                    canvas.drawRect(boardX + x * cellSize, boardY + y * cellSize,
                            boardX + (x + 1) * cellSize, boardY + (y + 1) * cellSize, paint);
                }
            }
        }

        // food
        paint.setColor(0xFFFB7185);
        canvas.drawCircle(boardX + (foodX + 0.5f) * cellSize, boardY + (foodY + 0.5f) * cellSize, cellSize * 0.34f, paint);
        paint.setColor(0x66FFFFFF);
        canvas.drawCircle(boardX + (foodX + 0.38f) * cellSize, boardY + (foodY + 0.36f) * cellSize, cellSize * 0.1f, paint);

        // snake
        for (int i = len - 1; i >= 0; i--) {
            float t = len <= 1 ? 0 : (float) i / (len - 1);
            int color = blend(0xFFC4B5FD, 0xFF6D28D9, t);
            float inset = Math.max(1f, cellSize * 0.08f);
            float l = boardX + bx[i] * cellSize + inset;
            float tp = boardY + by[i] * cellSize + inset;
            float r = boardX + (bx[i] + 1) * cellSize - inset;
            float b = boardY + (by[i] + 1) * cellSize - inset;
            fillRound(canvas, l, tp, r, b, cellSize * 0.3f, color);
        }
        // eyes on head
        if (len > 0) {
            paint.setColor(0xFF1B1330);
            float hx = boardX + (bx[0] + 0.5f) * cellSize;
            float hy = boardY + (by[0] + 0.5f) * cellSize;
            float off = cellSize * 0.16f;
            float ex = dirY != 0 ? off : 0, ey = dirX != 0 ? off : 0;
            float fx = dirX * cellSize * 0.14f, fy = dirY * cellSize * 0.14f;
            canvas.drawCircle(hx + ex + fx, hy + ey + fy, cellSize * 0.09f, paint);
            canvas.drawCircle(hx - ex + fx, hy - ey + fy, cellSize * 0.09f, paint);
        }

        // direction pad: up / (left, down, right)
        float bs = 56 * d;
        float gap = 8 * d;
        float cx = w / 2f;
        float padTop = h - ctrlH + (ctrlH - (bs * 2 + gap)) / 2f;
        float[][] pos = {
                {cx - bs / 2f, padTop},
                {cx - bs / 2f - bs - gap, padTop + bs + gap},
                {cx - bs / 2f, padTop + bs + gap},
                {cx + bs / 2f + gap, padTop + bs + gap},
        };
        for (int i = 0; i < 4; i++) {
            btnRects[i][0] = pos[i][0];
            btnRects[i][1] = pos[i][1];
            btnRects[i][2] = pos[i][0] + bs;
            btnRects[i][3] = pos[i][1] + bs;
            fillRound(canvas, btnRects[i][0], btnRects[i][1], btnRects[i][2], btnRects[i][3], 18 * d,
                    i == activeBtn ? COL_BTN_DOWN : COL_BTN);
            text(canvas, BTN_LABELS[i], pos[i][0] + bs / 2f, pos[i][1] + bs / 2f + 6.5f * d, 20 * d, COL_TEXT, Paint.Align.CENTER, true);
        }

        if (over) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xCC000000);
            canvas.drawRect(0, 0, w, h, paint);
            text(canvas, "GAME OVER", w / 2f, h / 2f - 8 * d, 26 * d, COL_TEXT, Paint.Align.CENTER, true);
            text(canvas, zh() ? "点击任意处重新开始" : "Tap anywhere to restart", w / 2f, h / 2f + 22 * d, 13 * d, COL_SUB, Paint.Align.CENTER, false);
        }
    }

    private static int blend(int c1, int c2, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int a1 = (c1 >>> 24) & 0xFF, r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int a2 = (c2 >>> 24) & 0xFF, r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        int a = (int) (a1 + (a2 - a1) * t), r = (int) (r1 + (r2 - r1) * t);
        int g = (int) (g1 + (g2 - g1) * t), b = (int) (b1 + (b2 - b1) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private int hitButton(float x, float y) {
        for (int i = 0; i < 4; i++) {
            if (x >= btnRects[i][0] && x <= btnRects[i][2] && y >= btnRects[i][1] && y <= btnRects[i][3]) return i;
        }
        return -1;
    }

    private void applyButton(int i) {
        switch (i) {
            case 0: turn(0, -1); break;
            case 1: turn(-1, 0); break;
            case 2: turn(0, 1); break;
            case 3: turn(1, 0); break;
            default: break;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x;
                downY = y;
                if (over) {
                    restart();
                    return true;
                }
                activeBtn = hitButton(x, y);
                if (activeBtn >= 0) {
                    applyButton(activeBtn);
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (activeBtn < 0 && !over) {
                    float dx = x - downX, dy = y - downY;
                    float th = 18 * d;
                    if (Math.abs(dx) > th || Math.abs(dy) > th) {
                        if (Math.abs(dx) > Math.abs(dy)) turn(dx > 0 ? 1 : -1, 0);
                        else turn(0, dy > 0 ? 1 : -1);
                        downX = x;
                        downY = y;
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (activeBtn >= 0) {
                    activeBtn = -1;
                    invalidate();
                } else if (!over) {
                    float dx = x - downX, dy = y - downY;
                    float th = 18 * d;
                    if (Math.abs(dx) > th || Math.abs(dy) > th) {
                        if (Math.abs(dx) > Math.abs(dy)) turn(dx > 0 ? 1 : -1, 0);
                        else turn(0, dy > 0 ? 1 : -1);
                    }
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                activeBtn = -1;
                invalidate();
                return true;
            default:
                return true;
        }
    }
}
