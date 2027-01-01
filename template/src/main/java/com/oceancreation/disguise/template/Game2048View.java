package com.oceancreation.disguise.template;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;

import java.util.Random;

class Game2048View extends GameView {

    private static final int N = 4;
    private final int[][] board = new int[N][N];
    private final Random random = new Random();
    private int score;
    private boolean won;
    private float boardX, boardY, boardSize, cellSize;
    private float downX, downY;

    Game2048View(Context c) {
        super(c);
        restart();
    }

    @Override
    void restart() {
        for (int r = 0; r < N; r++) for (int c = 0; c < N; c++) board[r][c] = 0;
        score = 0;
        won = false;
        over = false;
        spawnTile();
        spawnTile();
        invalidate();
    }

    private void spawnTile() {
        int empty = 0;
        for (int r = 0; r < N; r++) for (int c = 0; c < N; c++) if (board[r][c] == 0) empty++;
        if (empty == 0) return;
        int pick = random.nextInt(empty);
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                if (board[r][c] == 0) {
                    if (pick == 0) {
                        board[r][c] = random.nextInt(10) == 0 ? 4 : 2;
                        return;
                    }
                    pick--;
                }
            }
        }
    }

    /** dir: 0 left, 1 right, 2 up, 3 down. Returns true when anything moved. */
    private boolean move(int dir) {
        boolean changed = false;
        for (int line = 0; line < N; line++) {
            int[] row = new int[N];
            for (int i = 0; i < N; i++) {
                int r, c;
                if (dir == 0) { r = line; c = i; }
                else if (dir == 1) { r = line; c = N - 1 - i; }
                else if (dir == 2) { r = i; c = line; }
                else { r = N - 1 - i; c = line; }
                row[i] = board[r][c];
            }
            int[] merged = merge(row);
            for (int i = 0; i < N; i++) {
                int r, c;
                if (dir == 0) { r = line; c = i; }
                else if (dir == 1) { r = line; c = N - 1 - i; }
                else if (dir == 2) { r = i; c = line; }
                else { r = N - 1 - i; c = line; }
                if (board[r][c] != merged[i]) changed = true;
                board[r][c] = merged[i];
            }
        }
        if (changed) spawnTile();
        return changed;
    }

    private int[] merge(int[] row) {
        int[] out = new int[N];
        int[] tmp = new int[N];
        int n = 0;
        for (int i = 0; i < N; i++) if (row[i] != 0) tmp[n++] = row[i];
        int idx = 0;
        for (int i = 0; i < n; i++) {
            if (i + 1 < n && tmp[i] == tmp[i + 1]) {
                int v = tmp[i] * 2;
                out[idx++] = v;
                score += v;
                if (v == 2048 && !won) won = true;
                i++;
            } else {
                out[idx++] = tmp[i];
            }
        }
        return out;
    }

    private boolean canMove() {
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                if (board[r][c] == 0) return true;
                if (c + 1 < N && board[r][c] == board[r][c + 1]) return true;
                if (r + 1 < N && board[r][c] == board[r + 1][c]) return true;
            }
        }
        return false;
    }

    private void doMove(int dir) {
        if (over) return;
        if (move(dir)) {
            if (!canMove()) {
                over = true;
            }
            invalidate();
        }
    }

    private static int tileColor(int v) {
        switch (v) {
            case 0: return COL_CELL;
            case 2: return 0xFF2B3040;
            case 4: return 0xFF3A4157;
            case 8: return 0xFFF59E0B;
            case 16: return 0xFFF97316;
            case 32: return 0xFFEF4444;
            case 64: return 0xFFDC2626;
            case 128: return 0xFFA855F7;
            case 256: return 0xFF8B5CF6;
            case 512: return 0xFF6366F1;
            case 1024: return 0xFF3B82F6;
            case 2048: return 0xFF10B981;
            default: return 0xFF0EA5E9;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        float infoH = 46 * d;
        float ctrlH = 60 * d;
        float availH = h - infoH - ctrlH - 16 * d;
        boardSize = Math.min(w - 32 * d, availH);
        if (boardSize <= 0) return;
        boardX = (w - boardSize) / 2f;
        boardY = infoH + 6 * d + (availH - boardSize) / 2f;
        cellSize = (boardSize - 5 * 8 * d) / N;

        text(canvas, zh() ? "分数" : "SCORE", 18 * d, 18 * d, 10 * d, COL_SUB, Paint.Align.LEFT, false);
        text(canvas, String.valueOf(score), 18 * d, 39 * d, 18 * d, COL_TEXT, Paint.Align.LEFT, true);
        text(canvas, zh() ? "滑动合并相同数字" : "Swipe to merge tiles", w - 18 * d, 39 * d, 11 * d, COL_SUB, Paint.Align.RIGHT, false);
        if (won) {
            text(canvas, zh() ? "已达成 2048" : "2048 reached!", w / 2f, 39 * d, 12 * d, COL_ACCENT, Paint.Align.CENTER, true);
        }

        fillRound(canvas, boardX - 6 * d, boardY - 6 * d, boardX + boardSize + 6 * d, boardY + boardSize + 6 * d, 16 * d, COL_PANEL);

        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                float l = boardX + c * (cellSize + 8 * d) + 4 * d;
                float t = boardY + r * (cellSize + 8 * d) + 4 * d;
                int v = board[r][c];
                fillRound(canvas, l, t, l + cellSize, t + cellSize, 10 * d, tileColor(v));
                if (v != 0) {
                    String s = String.valueOf(v);
                    float size = cellSize * (s.length() <= 2 ? 0.42f : s.length() == 3 ? 0.34f : 0.28f);
                    text(canvas, s, l + cellSize / 2f, t + cellSize / 2f + size * 0.36f, size,
                            v <= 4 ? 0xFFB9B5CC : 0xFFFFFFFF, Paint.Align.CENTER, true);
                }
            }
        }

        // bottom hint + restart
        text(canvas, zh() ? "滑动屏幕合并 · 失败后点击重开" : "Swipe to merge · tap to restart when game over",
                w / 2f, h - 30 * d, 11 * d, COL_SUB, Paint.Align.CENTER, false);

        if (over) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xCC000000);
            canvas.drawRect(0, 0, w, h, paint);
            text(canvas, "GAME OVER", w / 2f, h / 2f - 8 * d, 26 * d, COL_TEXT, Paint.Align.CENTER, true);
            text(canvas, zh() ? "点击任意处重新开始" : "Tap anywhere to restart", w / 2f, h / 2f + 22 * d, 13 * d, COL_SUB, Paint.Align.CENTER, false);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                return true;
            case MotionEvent.ACTION_UP:
                if (over) {
                    restart();
                    return true;
                }
                float dx = e.getX() - downX, dy = e.getY() - downY;
                float th = 24 * d;
                if (Math.abs(dx) > th || Math.abs(dy) > th) {
                    if (Math.abs(dx) > Math.abs(dy)) doMove(dx > 0 ? 1 : 0);
                    else doMove(dy > 0 ? 3 : 2);
                }
                return true;
            default:
                return true;
        }
    }
}
