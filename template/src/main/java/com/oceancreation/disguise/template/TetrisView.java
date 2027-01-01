package com.oceancreation.disguise.template;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;

import java.util.Random;

class TetrisView extends GameView {

    private static final int COLS = 10;
    private static final int ROWS = 20;

    private static final int[][][] BASE = {
            {{0, 0, 0, 0}, {1, 1, 1, 1}, {0, 0, 0, 0}, {0, 0, 0, 0}}, // I
            {{0, 0, 1, 0}, {1, 1, 1, 0}, {0, 0, 0, 0}, {0, 0, 0, 0}}, // J
            {{1, 0, 0, 0}, {1, 1, 1, 0}, {0, 0, 0, 0}, {0, 0, 0, 0}}, // L
            {{0, 1, 1, 0}, {0, 1, 1, 0}, {0, 0, 0, 0}, {0, 0, 0, 0}}, // O
            {{0, 1, 1, 0}, {1, 1, 0, 0}, {0, 0, 0, 0}, {0, 0, 0, 0}}, // S
            {{0, 1, 0, 0}, {1, 1, 1, 0}, {0, 0, 0, 0}, {0, 0, 0, 0}}, // T
            {{1, 1, 0, 0}, {0, 1, 1, 0}, {0, 0, 0, 0}, {0, 0, 0, 0}}, // Z
    };

    private static final int[][][][] ROT = new int[7][4][4][4];
    /** Occupied bounding box of each piece state: {minCol, maxCol, minRow, maxRow}. */
    private static final int[][][] BOUNDS = new int[7][4][4];

    static {
        for (int t = 0; t < 7; t++) {
            int[][] m = BASE[t];
            for (int r = 0; r < 4; r++) {
                for (int i = 0; i < 4; i++) System.arraycopy(m[i], 0, ROT[t][r][i], 0, 4);
                int minC = 4, maxC = -1, minR = 4, maxR = -1;
                for (int i = 0; i < 4; i++) {
                    for (int j = 0; j < 4; j++) {
                        if (ROT[t][r][i][j] != 0) {
                            if (j < minC) minC = j;
                            if (j > maxC) maxC = j;
                            if (i < minR) minR = i;
                            if (i > maxR) maxR = i;
                        }
                    }
                }
                BOUNDS[t][r] = new int[]{minC, maxC, minR, maxR};
                m = rotateCW(m);
            }
        }
    }

    private static int[][] rotateCW(int[][] m) {
        int[][] r = new int[4][4];
        for (int i = 0; i < 4; i++)
            for (int j = 0; j < 4; j++)
                r[j][3 - i] = m[i][j];
        return r;
    }

    private static final int[] PIECE_COLORS = {
            0xFF67E8F9, 0xFF60A5FA, 0xFFFBBF24, 0xFFFDE047,
            0xFF4ADE80, 0xFFC084FC, 0xFFF87171
    };

    private static final String[] BTN_LABELS = {"◀", "▶", "↻", "▼", "⇓"};

    private final int[][] board = new int[ROWS][COLS];
    private final Random random = new Random();

    private int curType, curRot, curX, curY, nextType;
    private int score, lines, level;
    private long lastDropTime;
    private boolean running;

    private float boardX, boardY, boardW, boardH, cellSize;
    private final float[][] btnRects = new float[5][4];
    private int activeBtn = -1;
    private boolean dragging, moved;
    private float downX, downY, dragBaseX, dragBaseY;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!active || !running) return;
            long now = SystemClock.uptimeMillis();
            long interval = Math.max(100, 700 - (level - 1) * 60L);
            if (now - lastDropTime >= interval) {
                if (!over) {
                    if (!collides(curX, curY + 1, curRot, curType)) {
                        curY++;
                        invalidate();
                    } else {
                        lockPiece();
                    }
                }
                lastDropTime = now;
            }
            handler.postDelayed(this, 32);
        }
    };
    private final Runnable repeatRunnable = new Runnable() {
        @Override
        public void run() {
            if (activeBtn < 0 || over) return;
            perform(activeBtn);
            handler.postDelayed(this, 85);
        }
    };

    TetrisView(Context c) {
        super(c);
        restart();
    }

    @Override
    void restart() {
        for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) board[r][c] = 0;
        score = 0;
        lines = 0;
        level = 1;
        over = false;
        running = true;
        nextType = random.nextInt(7);
        spawn();
        lastDropTime = SystemClock.uptimeMillis();
        if (active && !over) {
            handler.removeCallbacks(tick);
            handler.postDelayed(tick, 32);
        }
        invalidate();
    }

    @Override
    void onShown() {
        super.onShown();
        if (!over) running = true;
        lastDropTime = SystemClock.uptimeMillis();
        handler.removeCallbacks(tick);
        if (!over) handler.postDelayed(tick, 32);
    }

    @Override
    void onHidden() {
        super.onHidden();
        running = false;
        handler.removeCallbacks(tick);
        handler.removeCallbacks(repeatRunnable);
        activeBtn = -1;
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacks(tick);
        handler.removeCallbacks(repeatRunnable);
        super.onDetachedFromWindow();
    }

    private void spawn() {
        curType = nextType;
        nextType = random.nextInt(7);
        curRot = 0;
        curX = 3;
        curY = 0;
        if (collides(curX, curY, curRot, curType)) {
            over = true;
            running = false;
            handler.removeCallbacks(tick);
        }
    }

    private boolean collides(int x, int y, int rot, int type) {
        int[][] m = ROT[type][rot];
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 4; c++) {
                if (m[r][c] == 0) continue;
                int bx = x + c, by = y + r;
                if (bx < 0 || bx >= COLS || by >= ROWS) return true;
                if (by >= 0 && board[by][bx] != 0) return true;
            }
        }
        return false;
    }

    private void lockPiece() {
        int[][] m = ROT[curType][curRot];
        for (int r = 0; r < 4; r++)
            for (int c = 0; c < 4; c++)
                if (m[r][c] != 0) {
                    int bx = curX + c, by = curY + r;
                    if (by >= 0 && by < ROWS && bx >= 0 && bx < COLS) board[by][bx] = curType + 1;
                }
        clearLines();
        spawn();
        invalidate();
    }

    private void clearLines() {
        int cleared = 0;
        for (int r = ROWS - 1; r >= 0; r--) {
            boolean full = true;
            for (int c = 0; c < COLS; c++) {
                if (board[r][c] == 0) {
                    full = false;
                    break;
                }
            }
            if (full) {
                cleared++;
                for (int rr = r; rr > 0; rr--) System.arraycopy(board[rr - 1], 0, board[rr], 0, COLS);
                for (int c = 0; c < COLS; c++) board[0][c] = 0;
                r++;
            }
        }
        if (cleared > 0) {
            int[] pts = {0, 100, 300, 500, 800};
            score += pts[Math.min(cleared, 4)] * level;
            lines += cleared;
            level = lines / 10 + 1;
        }
    }

    private void move(int dx) {
        if (over) return;
        if (!collides(curX + dx, curY, curRot, curType)) {
            curX += dx;
            invalidate();
        }
    }

    private void rotate() {
        if (over) return;
        int nr = (curRot + 1) % 4;
        int[] ob = BOUNDS[curType][curRot];
        int[] nb = BOUNDS[curType][nr];
        // Bounding box of the piece before and after rotating.
        int oldLeft = curX + ob[0], oldRight = curX + ob[1];
        int oldTop = curY + ob[2], oldBottom = curY + ob[3];
        int newW = nb[1] - nb[0] + 1;
        int newH = nb[3] - nb[2] + 1;
        // Keep the rotated piece centred on the previous bounding box centre (rotates in place).
        int desiredLeft = Math.round((oldLeft + oldRight - (newW - 1)) / 2f);
        int desiredTop = Math.round((oldTop + oldBottom - (newH - 1)) / 2f);
        if (desiredTop < 0) desiredTop = 0;
        int baseX = desiredLeft - nb[0];
        int baseY = desiredTop - nb[2];
        // Only nudge sideways when the centred rotation collides with a wall or the stack.
        int[] dxs = {0, -1, 1, -2, 2};
        for (int dx : dxs) {
            if (!collides(baseX + dx, baseY, nr, curType)) {
                curX = baseX + dx;
                curY = baseY;
                curRot = nr;
                invalidate();
                return;
            }
        }
        int[] dys = {baseY - 1, baseY + 1};
        for (int ny : dys) {
            if (ny >= 0 && !collides(baseX, ny, nr, curType)) {
                curX = baseX;
                curY = ny;
                curRot = nr;
                invalidate();
                return;
            }
        }
    }

    private void softDropStep() {
        if (over) return;
        if (!collides(curX, curY + 1, curRot, curType)) {
            curY++;
            score += 1;
            lastDropTime = SystemClock.uptimeMillis();
            invalidate();
        } else {
            lockPiece();
        }
    }

    private void hardDrop() {
        if (over) return;
        while (!collides(curX, curY + 1, curRot, curType)) {
            curY++;
            score += 2;
        }
        lockPiece();
    }

    private void perform(int btn) {
        switch (btn) {
            case 0: move(-1); break;
            case 1: move(1); break;
            case 2: rotate(); break;
            case 3: softDropStep(); break;
            case 4: hardDrop(); break;
            default: break;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        float infoH = 46 * d;
        float ctrlH = 74 * d;

        float availH = h - infoH - ctrlH - 16 * d;
        cellSize = Math.min((w - 28 * d) / COLS, availH / ROWS);
        if (cellSize <= 0) return;
        boardW = cellSize * COLS;
        boardH = cellSize * ROWS;
        boardX = (w - boardW) / 2f;
        boardY = infoH + 6 * d + (availH - boardH) / 2f;

        // info strip
        text(canvas, zh() ? "分数" : "SCORE", 18 * d, 18 * d, 10 * d, COL_SUB, Paint.Align.LEFT, false);
        text(canvas, String.valueOf(score), 18 * d, 38 * d, 18 * d, COL_TEXT, Paint.Align.LEFT, true);
        text(canvas, zh() ? "行数" : "LINES", 112 * d, 18 * d, 10 * d, COL_SUB, Paint.Align.LEFT, false);
        text(canvas, String.valueOf(lines), 112 * d, 38 * d, 18 * d, COL_TEXT, Paint.Align.LEFT, true);
        text(canvas, zh() ? "等级" : "LEVEL", 190 * d, 18 * d, 10 * d, COL_SUB, Paint.Align.LEFT, false);
        text(canvas, String.valueOf(level), 190 * d, 38 * d, 18 * d, COL_TEXT, Paint.Align.LEFT, true);

        // next preview
        float previewCell = 11 * d;
        float px0 = w - 18 * d - previewCell * 4;
        text(canvas, zh() ? "下一个" : "NEXT", w - 18 * d, 12 * d, 10 * d, COL_SUB, Paint.Align.RIGHT, false);
        canvas.save();
        canvas.translate(px0, 16 * d);
        int[][] nm = ROT[nextType][0];
        for (int r = 0; r < 2; r++) {
            for (int c = 0; c < 4; c++) {
                if (nm[r][c] != 0) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(PIECE_COLORS[nextType]);
                    rect.set(c * previewCell + 1, r * previewCell + 1, (c + 1) * previewCell - 1, (r + 1) * previewCell - 1);
                    canvas.drawRoundRect(rect, 3 * d, 3 * d, paint);
                }
            }
        }
        canvas.restore();

        // board panel
        fillRound(canvas, boardX - 6 * d, boardY - 6 * d, boardX + boardW + 6 * d, boardY + boardH + 6 * d, 14 * d, COL_PANEL);

        // settled cells
        for (int r = 0; r < ROWS; r++)
            for (int c = 0; c < COLS; c++)
                if (board[r][c] != 0) drawCell(canvas, c, r, PIECE_COLORS[board[r][c] - 1]);

        // current piece
        if (!over) {
            int[][] m = ROT[curType][curRot];
            for (int r = 0; r < 4; r++)
                for (int c = 0; c < 4; c++)
                    if (m[r][c] != 0) {
                        int by = curY + r;
                        if (by >= 0) drawCell(canvas, curX + c, by, PIECE_COLORS[curType]);
                    }
        }

        // controls
        float gap = 7 * d;
        float pad = 14 * d;
        float btnW = (w - pad * 2 - gap * 4) / 5f;
        float btnH = 52 * d;
        float btnTop = h - ctrlH + (ctrlH - btnH) / 2f;
        if (btnW > 0) {
            for (int i = 0; i < 5; i++) {
                float l = pad + i * (btnW + gap);
                btnRects[i][0] = l;
                btnRects[i][1] = btnTop;
                btnRects[i][2] = l + btnW;
                btnRects[i][3] = btnTop + btnH;
                fillRound(canvas, l, btnTop, l + btnW, btnTop + btnH, 16 * d, i == activeBtn ? COL_BTN_DOWN : COL_BTN);
                text(canvas, BTN_LABELS[i], l + btnW / 2f, btnTop + btnH / 2f + 6 * d, 18 * d,
                        i == 2 || i == 4 ? COL_ACCENT : COL_TEXT, Paint.Align.CENTER, true);
            }
        }

        if (over) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xCC000000);
            canvas.drawRect(0, 0, w, h, paint);
            text(canvas, "GAME OVER", w / 2f, h / 2f - 8 * d, 26 * d, COL_TEXT, Paint.Align.CENTER, true);
            text(canvas, zh() ? "点击任意处重新开始" : "Tap anywhere to restart", w / 2f, h / 2f + 22 * d,
                    13 * d, COL_SUB, Paint.Align.CENTER, false);
        }
    }

    private void drawCell(Canvas canvas, int col, int row, int color) {
        float l = boardX + col * cellSize;
        float t = boardY + row * cellSize;
        float inset = Math.max(1f, cellSize * 0.06f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        rect.set(l + inset, t + inset, l + cellSize - inset, t + cellSize - inset);
        canvas.drawRoundRect(rect, cellSize * 0.18f, cellSize * 0.18f, paint);
        paint.setColor(0x33FFFFFF);
        rect.set(l + inset * 2, t + inset * 2, l + cellSize - inset * 2, t + cellSize * 0.45f);
        canvas.drawRoundRect(rect, cellSize * 0.14f, cellSize * 0.14f, paint);
    }

    private int hitButton(float x, float y) {
        for (int i = 0; i < 5; i++) {
            if (x >= btnRects[i][0] && x <= btnRects[i][2] && y >= btnRects[i][1] && y <= btnRects[i][3]) return i;
        }
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (over) {
                    restart();
                    return true;
                }
                activeBtn = hitButton(x, y);
                if (activeBtn >= 0) {
                    perform(activeBtn);
                    invalidate();
                    if (activeBtn <= 3 && activeBtn != 2) {
                        handler.removeCallbacks(repeatRunnable);
                        handler.postDelayed(repeatRunnable, 260);
                    }
                } else {
                    downX = x;
                    downY = y;
                    dragBaseX = x;
                    dragBaseY = y;
                    moved = false;
                    dragging = x > boardX - 6 * d && x < boardX + boardW + 6 * d
                            && y > boardY - 6 * d && y < boardY + boardH + 6 * d;
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (activeBtn < 0 && dragging && cellSize > 0) {
                    float threshold = Math.max(cellSize * 0.85f, 16 * d);
                    int steps = (int) ((x - dragBaseX) / threshold);
                    if (steps != 0) {
                        int dir = steps > 0 ? 1 : -1;
                        for (int i = 0; i < Math.abs(steps); i++) move(dir);
                        dragBaseX += steps * threshold;
                        moved = true;
                    }
                    if (y - dragBaseY > threshold) {
                        softDropStep();
                        dragBaseY = y;
                        moved = true;
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(repeatRunnable);
                if (activeBtn >= 0) {
                    activeBtn = -1;
                    invalidate();
                } else if (dragging && !moved && e.getActionMasked() == MotionEvent.ACTION_UP
                        && Math.abs(x - downX) < 20 * d && Math.abs(y - downY) < 20 * d) {
                    rotate();
                }
                dragging = false;
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }
}
