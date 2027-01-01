package com.oceancreation.disguise.template;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Hosts a built-in mini game. Keeps the screen on, stays immersive and asks for a
 * second back press before leaving, so usage focus remains in this (disguised) app.
 */
public class GameActivity extends Activity {

    private static final String[] ORDER = {"tetris", "g2048", "snake", "mines"};

    private FrameLayout container;
    private TextView titleView;
    private GameView game;
    private String current = "tetris";
    private String lang = "zh";
    private long lastBack;

    private boolean zh() {
        return !"en".equals(lang);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        applyImmersive();

        lang = getIntent().getStringExtra("lang");
        if (lang == null) lang = "zh";
        current = getIntent().getStringExtra("game");
        if (!valid(current)) current = "tetris";

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(GameView.COL_BG);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        int pad = dp(10);
        bar.setPadding(pad, 0, pad, 0);

        titleView = new TextView(this);
        titleView.setTextColor(GameView.COL_TEXT);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        bar.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        TextView switchBtn = barButton(zh() ? "切换" : "Switch");
        switchBtn.setOnClickListener(v -> switchGame());
        bar.addView(switchBtn);

        View gap = new View(this);
        bar.addView(gap, new LinearLayout.LayoutParams(dp(8), 1));

        TextView restartBtn = barButton(zh() ? "重开" : "Restart");
        restartBtn.setOnClickListener(v -> {
            if (game != null) game.restart();
        });
        bar.addView(restartBtn);

        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));

        container = new FrameLayout(this);
        root.addView(container, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        loadGame(current);
    }

    private static boolean valid(String id) {
        if (id == null) return false;
        for (String s : ORDER) if (s.equals(id)) return true;
        return false;
    }

    private String gameName(String id) {
        switch (id) {
            case "g2048":
                return "2048";
            case "snake":
                return zh() ? "贪吃蛇" : "Snake";
            case "mines":
                return zh() ? "扫雷" : "Minesweeper";
            case "tetris":
            default:
                return zh() ? "俄罗斯方块" : "Tetris";
        }
    }

    private GameView createGame(String id) {
        switch (id) {
            case "g2048":
                return new Game2048View(this);
            case "snake":
                return new SnakeView(this);
            case "mines":
                return new MinesweeperView(this);
            case "tetris":
            default:
                return new TetrisView(this);
        }
    }

    private void loadGame(String id) {
        if (game != null) {
            game.onHidden();
            container.removeAllViews();
        }
        game = createGame(id);
        game.setLang(lang);
        container.addView(game, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        titleView.setText(gameName(id));
        game.onShown();
    }

    private void switchGame() {
        int idx = 0;
        for (int i = 0; i < ORDER.length; i++) if (ORDER[i].equals(current)) idx = i;
        current = ORDER[(idx + 1) % ORDER.length];
        loadGame(current);
    }

    private TextView barButton(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(GameView.COL_TEXT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setGravity(Gravity.CENTER);
        int h = dp(12), v = dp(6);
        tv.setPadding(h, v, h, v);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(18));
        bg.setColor(0x22FFFFFF);
        tv.setBackground(bg);
        return tv;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void applyImmersive() {
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) applyImmersive();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (game != null) game.onShown();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (game != null) game.onHidden();
    }

    @Override
    public void onBackPressed() {
        long now = SystemClock.uptimeMillis();
        if (now - lastBack < 2000) {
            super.onBackPressed();
            return;
        }
        lastBack = now;
        Toast.makeText(this, zh() ? "再按一次退出" : "Press back again to exit", Toast.LENGTH_SHORT).show();
    }
}
