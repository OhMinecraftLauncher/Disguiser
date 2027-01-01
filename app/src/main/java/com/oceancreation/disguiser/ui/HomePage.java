package com.oceancreation.disguiser.ui;

import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.oceancreation.disguiser.R;
import com.oceancreation.disguiser.store.AppStore;
import com.oceancreation.disguiser.store.Lang;
import com.oceancreation.disguiser.store.SigningStore;
import com.oceancreation.disguiser.util.IconUtil;

/** Home tab: big status card with the number of disguised apps. */
public class HomePage extends ScrollView {

    private final MainActivity a;
    private final Theme t;
    private TextView countView;
    private TextView statusView;
    private View statusDot;

    public HomePage(MainActivity a) {
        super(a);
        this.a = a;
        this.t = a.theme;
        setFillViewport(true);
        setVerticalScrollBarEnabled(false);
        setBackgroundColor(t.surface);
        setClipToPadding(false);
        build();
    }

    private void build() {
        LinearLayout col = Ui.col(a);
        int h = Ui.dp(a, 20);
        col.setPadding(h, Ui.dp(a, 14), h, Ui.dp(a, 28));

        // header
        LinearLayout header = Ui.rowCenter(a);
        ImageView logo = new ImageView(a);
        Bitmap bmp = IconUtil.defaultIcon(Ui.dp(a, 40));
        logo.setImageBitmap(bmp);
        header.addView(logo, Ui.lp(Ui.dp(a, 40), Ui.dp(a, 40)));
        TextView title = Ui.tv(a, "Disguiser", 26, t.onSurface, 2);
        LinearLayout.LayoutParams tlp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = Ui.dp(a, 12);
        header.addView(title, tlp);
        col.addView(header);
        col.addView(Ui.space(a, 18));

        // status card
        LinearLayout card = Ui.col(a);
        card.setBackground(Ui.round(t.surfaceContainerLow, Ui.dp(a, 28)));
        card.setPadding(Ui.dp(a, 22), Ui.dp(a, 20), Ui.dp(a, 22), Ui.dp(a, 20));
        card.setElevation(Ui.dp(a, 1));

        LinearLayout top = Ui.rowCenter(a);
        LinearLayout texts = Ui.col(a);
        countView = Ui.tv(a, "0", 54, t.onSurface, 2);
        texts.addView(countView);
        TextView unit = Ui.tv(a, Lang.t("home_unit"), 14, t.onSurfaceVariant, 0);
        texts.addView(unit);
        top.addView(texts, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FrameLayout badge = new FrameLayout(a);
        GradientDrawable circle = Ui.circle(t.primaryContainer);
        badge.setBackground(circle);
        ImageView badgeIcon = new ImageView(a);
        badgeIcon.setImageResource(R.drawable.ic_apps);
        badgeIcon.setColorFilter(t.onPrimaryContainer);
        int bp = Ui.dp(a, 14);
        badgeIcon.setPadding(bp, bp, bp, bp);
        badge.addView(badgeIcon, new FrameLayout.LayoutParams(Ui.dp(a, 56), Ui.dp(a, 56), Gravity.CENTER));
        top.addView(badge, Ui.lp(Ui.dp(a, 56), Ui.dp(a, 56)));
        card.addView(top);

        card.addView(Ui.space(a, 10));

        LinearLayout statusRow = Ui.rowCenter(a);
        statusDot = new View(a);
        LinearLayout.LayoutParams dlp = Ui.lp(Ui.dp(a, 8), Ui.dp(a, 8));
        statusDot.setLayoutParams(dlp);
        statusRow.addView(statusDot);
        statusView = Ui.tv(a, "", 13, t.onSurfaceVariant, 0);
        LinearLayout.LayoutParams slp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = Ui.dp(a, 8);
        statusRow.addView(statusView, slp);
        card.addView(statusRow);

        card.addView(Ui.space(a, 18));

        TextView add = Ui.button(a, t, Lang.t("home_add"), 0);
        add.setOnClickListener(v -> a.startEditor(null));
        card.addView(add, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 50)));

        col.addView(card);
        col.addView(Ui.space(a, 14));

        // built-in games card
        LinearLayout games = Ui.col(a);
        games.setBackground(Ui.round(t.surfaceContainerLow, Ui.dp(a, 24)));
        games.setPadding(Ui.dp(a, 18), Ui.dp(a, 16), Ui.dp(a, 18), Ui.dp(a, 18));
        games.addView(Ui.tv(a, Lang.t("home_games_title"), 15, t.onSurface, 1));
        games.addView(Ui.space(a, 4));
        games.addView(Ui.tv(a, Lang.t("home_games_desc"), 12, t.onSurfaceVariant, 0));
        games.addView(Ui.space(a, 12));
        String[][] chips = {
                {"game_tetris", "game_tetris_desc"},
                {"game_g2048", "game_g2048_desc"},
                {"game_snake", "game_snake_desc"},
                {"game_mines", "game_mines_desc"},
        };
        for (int r = 0; r < 2; r++) {
            LinearLayout row = Ui.row(a);
            for (int c = 0; c < 2; c++) {
                String[] chip = chips[r * 2 + c];
                LinearLayout cell = Ui.col(a);
                cell.setBackground(Ui.round(t.surfaceContainerHigh, Ui.dp(a, 14)));
                cell.setPadding(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 10));
                cell.addView(Ui.tv(a, Lang.t(chip[0]), 13, t.onSurface, 1));
                LinearLayout.LayoutParams dlp2 = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                dlp2.topMargin = Ui.dp(a, 2);
                cell.addView(Ui.tv(a, Lang.t(chip[1]), 11, t.onSurfaceVariant, 0), dlp2);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                clp.leftMargin = c == 0 ? 0 : Ui.dp(a, 4);
                clp.rightMargin = c == 0 ? Ui.dp(a, 4) : 0;
                if (r == 1) clp.topMargin = Ui.dp(a, 8);
                row.addView(cell, clp);
            }
            games.addView(row);
        }
        col.addView(games);
        col.addView(Ui.space(a, 14));

        // how it works card
        LinearLayout how = Ui.col(a);
        how.setBackground(Ui.round(t.surfaceContainerLow, Ui.dp(a, 24)));
        how.setPadding(Ui.dp(a, 18), Ui.dp(a, 16), Ui.dp(a, 18), Ui.dp(a, 18));
        how.addView(Ui.tv(a, Lang.t("home_how_title"), 15, t.onSurface, 1));
        how.addView(Ui.space(a, 12));
        String[] steps = {"home_how_1", "home_how_2", "home_how_3"};
        for (int i = 0; i < steps.length; i++) {
            LinearLayout row = Ui.rowCenter(a);
            TextView numBadge = Ui.tv(a, String.valueOf(i + 1), 12, t.onPrimaryContainer, 1);
            numBadge.setGravity(Gravity.CENTER);
            numBadge.setBackground(Ui.circle(t.primaryContainer));
            row.addView(numBadge, Ui.lp(Ui.dp(a, 24), Ui.dp(a, 24)));
            TextView text = Ui.tv(a, Lang.t(steps[i]), 13, t.onSurfaceVariant, 0);
            LinearLayout.LayoutParams lp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.leftMargin = Ui.dp(a, 12);
            row.addView(text, lp);
            how.addView(row);
            if (i < steps.length - 1) how.addView(Ui.space(a, 10));
        }
        col.addView(how);

        addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    public void refresh() {
        if (countView == null) return;
        countView.setText(String.valueOf(AppStore.get(a).installedCount()));
        boolean ready = SigningStore.has(a);
        statusView.setText(Lang.t(ready ? "home_sign_ready" : "home_sign_missing"));
        statusDot.setBackground(Ui.circle(ready ? 0xFF2EBD85 : t.error));
    }
}
