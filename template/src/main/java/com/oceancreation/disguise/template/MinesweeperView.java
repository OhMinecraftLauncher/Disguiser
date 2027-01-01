package com.oceancreation.disguise.template;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;

import java.util.Random;

class MinesweeperView extends GameView {

    private static final int COLS = 9;
    private static final int ROWS = 9;
    private static final int MINES = 10;

    private static final int HIDDEN = 0, REVEALED = 1, FLAGGED = 2;

    private final boolean[] mine = new boolean[COLS * ROWS];
    private final int[] adj = new int[COLS * ROWS];
    private final int[] state = new int[COLS * ROWS];
    private final Random random = new Random();

    private boolean minesPlaced;
    private boolean won;
    private boolean lost;
    private int revealedCount;
    private int flagCount;

    private float boardX, boardY, cellSize;
    private int downCell = -1;
    private float downX, downY;
    private boolean longFired;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable longPress = new Runnable() {
        @Override
        public void run() {
            if (downCell >= 0 && !over && state[downCell] != REVEALED) {
                longFired = true;
                toggleFlag(downCell);
            }
        }
    };

    MinesweeperView(Context c) {
        super(c);
        restart();
    }

    @Override
    void restart() {
        for (int i = 0; i < COLS * ROWS; i++) {
            mine[i] = false;
            adj[i] = 0;
            state[i] = HIDDEN;
        }
        minesPlaced = false;
        won = false;
        lost = false;
        revealedCount = 0;
        flagCount = 0;
        over = false;
        downCell = -1;
        invalidate();
    }

    private void placeMines(int safe) {
        int placed = 0;
        while (placed < MINES) {
            int idx = random.nextInt(COLS * ROWS);
            if (mine[idx]) continue;
            int x = idx % COLS, y = idx / COLS;
            int sx = safe % COLS, sy = safe / COLS;
            if (Math.abs(x - sx) <= 1 && Math.abs(y - sy) <= 1) continue;
            mine[idx] = true;
            placed++;
        }
        for (int y = 0; y < ROWS; y++) {
            for (int x = 0; x < COLS; x++) {
                int count = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dy == 0) continue;
                        int nx = x + dx, ny = y + dy;
                        if (nx < 0 || nx >= COLS || ny < 0 || ny >= ROWS) continue;
                        if (mine[ny * COLS + nx]) count++;
                    }
                }
                adj[y * COLS + x] = count;
            }
        }
        minesPlaced = true;
    }

    private void toggleFlag(int idx) {
        if (state[idx] == REVEALED) return;
        if (state[idx] == HIDDEN) {
            state[idx] = FLAGGED;
            flagCount++;
        } else {
            state[idx] = HIDDEN;
            flagCount--;
        }
        invalidate();
    }

    private void reveal(int idx, boolean direct) {
        if (over || state[idx] == FLAGGED || state[idx] == REVEALED) return;
        if (!minesPlaced) placeMines(idx);
        if (mine[idx]) {
            lost = true;
            over = true;
            for (int i = 0; i < COLS * ROWS; i++) {
                if (mine[i]) state[i] = REVEALED;
            }
            invalidate();
            return;
        }
        int[] stack = new int[COLS * ROWS];
        int sp = 0;
        stack[sp++] = idx;
        while (sp > 0) {
            int cur = stack[--sp];
            if (state[cur] == REVEALED || state[cur] == FLAGGED) continue;
            state[cur] = REVEALED;
            revealedCount++;
            if (adj[cur] == 0) {
                int x = cur % COLS, y = cur / COLS;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dy == 0) continue;
                        int nx = x + dx, ny = y + dy;
                        if (nx < 0 || nx >= COLS || ny < 0 || ny >= ROWS) continue;
                        int ni = ny * COLS + nx;
                        if (state[ni] == HIDDEN) stack[sp++] = ni;
                    }
                }
            }
        }
        if (revealedCount == COLS * ROWS - MINES) {
            won = true;
            over = true;
        }
        invalidate();
    }

    /**
     * Classic chord: tapping a revealed number whose flagged neighbours already match its
     * number opens all remaining hidden neighbours (may hit a mine if flags were wrong).
     */
    private void chord(int idx) {
        if (over || state[idx] != REVEALED || adj[idx] <= 0) return;
        int x = idx % COLS, y = idx / COLS;
        int flags = 0;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0 && dy == 0) continue;
                int nx = x + dx, ny = y + dy;
                if (nx < 0 || nx >= COLS || ny < 0 || ny >= ROWS) continue;
                if (state[ny * COLS + nx] == FLAGGED) flags++;
            }
        }
        if (flags != adj[idx]) return;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0 && dy == 0) continue;
                int nx = x + dx, ny = y + dy;
                if (nx < 0 || nx >= COLS || ny < 0 || ny >= ROWS) continue;
                int ni = ny * COLS + nx;
                if (state[ni] == HIDDEN) {
                    reveal(ni, true);
                    if (over) return;
                }
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        float infoH = 46 * d;
        float bottom = 46 * d;
        float availH = h - infoH - bottom - 12 * d;
        cellSize = Math.min((w - 28 * d) / COLS, availH / ROWS);
        if (cellSize <= 0) return;
        float size = cellSize * COLS;
        boardX = (w - size) / 2f;
        boardY = infoH + 4 * d + (availH - size) / 2f;

        text(canvas, zh() ? "剩余雷数" : "MINES", 18 * d, 18 * d, 10 * d, COL_SUB, Paint.Align.LEFT, false);
        text(canvas, String.valueOf(Math.max(0, MINES - flagCount)), 18 * d, 39 * d, 18 * d, COL_TEXT, Paint.Align.LEFT, true);
        String status;
        if (won) status = zh() ? "扫雷完成！点击重开" : "Cleared! Tap to restart";
        else if (lost) status = zh() ? "踩到雷了 · 点击重开" : "Boom! Tap to restart";
        else status = zh() ? "点击翻开 · 长按插旗" : "Tap to reveal · hold to flag";
        text(canvas, status, w - 18 * d, 39 * d, 11.5f * d, won ? COL_ACCENT : COL_SUB, Paint.Align.RIGHT, won);

        fillRound(canvas, boardX - 6 * d, boardY - 6 * d, boardX + size + 6 * d, boardY + size + 6 * d, 14 * d, COL_PANEL);

        for (int i = 0; i < COLS * ROWS; i++) {
            int x = i % COLS, y = i / COLS;
            float l = boardX + x * cellSize + cellSize * 0.06f;
            float t = boardY + y * cellSize + cellSize * 0.06f;
            float r = l + cellSize * 0.88f;
            float b = t + cellSize * 0.88f;
            if (state[i] == REVEALED) {
                fillRound(canvas, l, t, r, b, cellSize * 0.16f, 0xFF171B24);
                if (mine[i]) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(lost ? 0xFFEF4444 : 0xFF4B5468);
                    canvas.drawCircle((l + r) / 2f, (t + b) / 2f, cellSize * 0.22f, paint);
                } else if (adj[i] > 0) {
                    int[] colors = {0, 0xFF60A5FA, 0xFF34D399, 0xFFF87171, 0xFFA78BFA, 0xFFFBBF24, 0xFF22D3EE, 0xFFF472B6, 0xFF9CA3AF};
                    float fs = cellSize * 0.5f;
                    text(canvas, String.valueOf(adj[i]), (l + r) / 2f, (t + b) / 2f + fs * 0.36f, fs, colors[Math.min(adj[i], 8)], Paint.Align.CENTER, true);
                }
            } else {
                fillRound(canvas, l, t, r, b, cellSize * 0.16f, 0xFF2A3040);
                paint.setColor(0x22FFFFFF);
                canvas.drawRoundRect(l + cellSize * 0.1f, t + cellSize * 0.1f, r - cellSize * 0.1f, t + cellSize * 0.36f,
                        cellSize * 0.12f, cellSize * 0.12f, paint);
                if (state[i] == FLAGGED) {
                    float cx = (l + r) / 2f, cy = (t + b) / 2f;
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(0xFFF87171);
                    android.graphics.Path path = new android.graphics.Path();
                    path.moveTo(cx - cellSize * 0.16f, cy - cellSize * 0.18f);
                    path.lineTo(cx + cellSize * 0.2f, cy - cellSize * 0.02f);
                    path.lineTo(cx - cellSize * 0.16f, cy + cellSize * 0.14f);
                    path.close();
                    canvas.drawPath(path, paint);
                    paint.setColor(0xFFE5E7EB);
                    paint.setStrokeWidth(Math.max(1.5f, cellSize * 0.06f));
                    canvas.drawLine(cx - cellSize * 0.14f, cy - cellSize * 0.2f, cx - cellSize * 0.14f, cy + cellSize * 0.22f, paint);
                    canvas.drawLine(cx - cellSize * 0.24f, cy + cellSize * 0.22f, cx - cellSize * 0.04f, cy + cellSize * 0.22f, paint);
                    paint.setStyle(Paint.Style.FILL);
                }
            }
        }

        text(canvas, "9 × 9 · " + MINES + (zh() ? " 雷" : " mines"), w / 2f, h - 26 * d, 11 * d, COL_SUB, Paint.Align.CENTER, false);
    }

    private int cellAt(float x, float y) {
        if (cellSize <= 0) return -1;
        int cx = (int) ((x - boardX) / cellSize);
        int cy = (int) ((y - boardY) / cellSize);
        if (cx < 0 || cx >= COLS || cy < 0 || cy >= ROWS) return -1;
        return cy * COLS + cx;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                longFired = false;
                if (over) return true;
                downCell = cellAt(e.getX(), e.getY());
                if (downCell >= 0) {
                    handler.removeCallbacks(longPress);
                    handler.postDelayed(longPress, 350);
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (Math.abs(e.getX() - downX) > 16 * d || Math.abs(e.getY() - downY) > 16 * d) {
                    handler.removeCallbacks(longPress);
                    downCell = -1;
                }
                return true;
            case MotionEvent.ACTION_UP:
                handler.removeCallbacks(longPress);
                if (over) {
                    if (e.getEventTime() - e.getDownTime() < 600) restart();
                    return true;
                }
                if (downCell >= 0 && !longFired) {
                    if (state[downCell] == REVEALED) chord(downCell);
                    else reveal(downCell, true);
                }
                downCell = -1;
                return true;
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(longPress);
                downCell = -1;
                return true;
            default:
                return true;
        }
    }
}
