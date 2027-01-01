package com.oceancreation.disguiser.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.oceancreation.disguiser.R;
import com.oceancreation.disguiser.store.AppStore;
import com.oceancreation.disguiser.store.DisguiseItem;
import com.oceancreation.disguiser.store.Lang;
import com.oceancreation.disguiser.util.ApkInstall;
import com.oceancreation.disguiser.util.DisguiseBuilder;
import com.oceancreation.disguiser.util.IconUtil;

import java.io.File;
import java.util.List;

/** Manage tab: list of disguised apps with install / delete / edit. */
public class ManagePage extends ScrollView {

    private final MainActivity a;
    private final Theme t;
    private LinearLayout listCol;
    private TextView subtitle;
    private boolean scanning;

    public ManagePage(MainActivity a) {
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
        col.setPadding(Ui.dp(a, 20), Ui.dp(a, 14), Ui.dp(a, 20), Ui.dp(a, 110));

        LinearLayout header = Ui.rowCenter(a);
        LinearLayout titles = Ui.col(a);
        titles.addView(Ui.tv(a, Lang.t("manage_title"), 26, t.onSurface, 2));
        subtitle = Ui.tv(a, "", 13, t.onSurfaceVariant, 0);
        LinearLayout.LayoutParams slp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(a, 2);
        titles.addView(subtitle, slp);
        header.addView(titles, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView refreshBtn = Ui.iconButton(a, t, R.drawable.ic_refresh, t.onSurfaceVariant, 44, v -> rescan(true));
        header.addView(refreshBtn);
        col.addView(header);

        col.addView(Ui.space(a, 14));
        listCol = Ui.col(a);
        col.addView(listCol);
        addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /** Called when the manage tab becomes visible: reconcile the list with what is really installed. */
    public void onShown() {
        rescan(false);
    }

    /** Re-queries the device for installed disguised apps (marker receiver) and refreshes the list. */
    public void rescan(boolean toast) {
        if (scanning) return;
        scanning = true;
        final android.content.Context appCtx = a.getApplicationContext();
        new Thread(() -> {
            try {
                AppStore.get(appCtx).syncWithDevice(appCtx);
            } catch (Throwable ignored) {
            }
            a.runOnUiThread(() -> {
                scanning = false;
                refresh();
                if (toast) Toast.makeText(a, Lang.t("manage_rescan_done"), Toast.LENGTH_SHORT).show();
            });
        }, "manage-scan").start();
    }

    public static String gameName(String id) {
        String key = "game_" + id;
        String name = Lang.t(key);
        return name.equals(key) ? "Tetris" : name;
    }

    private String metaLine(DisguiseItem it) {
        String version = Lang.f("manage_version", it.versionName, it.versionCode);
        String actionText;
        if (it.isGame()) {
            actionText = Lang.f("manage_action_game", gameName(it.game));
        } else if (it.isActivity()) {
            String target = it.targetActivity == null ? "" : it.targetActivity;
            if (target.startsWith(".") && it.targetPackage != null && !it.targetPackage.isEmpty()) {
                target = it.targetPackage + target;
            }
            if (!it.targetPackage.isEmpty() && !target.startsWith(it.targetPackage)) {
                target = it.targetPackage + "/" + target;
            }
            actionText = Lang.f("manage_action_activity", target);
        } else {
            actionText = Lang.t("manage_action_none");
        }
        String line = version + " · " + actionText;
        if (it.noIcon) line = line + " · " + Lang.t("manage_no_icon");
        return line;
    }

    private Bitmap loadIcon(DisguiseItem it) {
        File f = AppStore.get(a).iconFile(it.id);
        Bitmap bmp = null;
        if (f.exists()) bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
        if (bmp == null) bmp = IconUtil.defaultIcon(Ui.dp(a, 48));
        return IconUtil.rounded(bmp, Ui.dp(a, 12));
    }

    public void refresh() {
        if (listCol == null) return;
        AppStore store = AppStore.get(a);
        List<DisguiseItem> items = store.installed();
        subtitle.setText(Lang.f("manage_count", items.size()));
        listCol.removeAllViews();

        if (items.isEmpty()) {
            LinearLayout empty = Ui.col(a);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(0, Ui.dp(a, 56), 0, Ui.dp(a, 40));
            ImageView icon = new ImageView(a);
            icon.setImageResource(R.drawable.ic_apps);
            icon.setColorFilter(t.onSurfaceVariant & 0xFFFFFF | 0x99000000);
            icon.setBackground(Ui.circle(t.surfaceContainerHigh));
            int p = Ui.dp(a, 20);
            icon.setPadding(p, p, p, p);
            empty.addView(icon, Ui.lp(Ui.dp(a, 76), Ui.dp(a, 76)));
            TextView title = Ui.tv(a, Lang.t("manage_empty"), 16, t.onSurface, 1);
            LinearLayout.LayoutParams tlp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = Ui.dp(a, 16);
            empty.addView(title, tlp);
            TextView desc = Ui.tv(a, Lang.t("manage_empty_desc"), 13, t.onSurfaceVariant, 0);
            LinearLayout.LayoutParams dlp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = Ui.dp(a, 4);
            empty.addView(desc, dlp);
            listCol.addView(empty);
            return;
        }

        for (DisguiseItem it : items) {
            listCol.addView(buildCard(it));
            listCol.addView(Ui.space(a, 10));
        }
    }

    private View buildCard(DisguiseItem it) {
        LinearLayout card = Ui.rowCenter(a);
        card.setBackground(Ui.ripple(t.onSurface & 0xFFFFFF | 0x1F000000, Ui.round(t.surfaceContainerLow, Ui.dp(a, 24))));
        card.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 6), Ui.dp(a, 12));
        card.setElevation(Ui.dp(a, 1));
        card.setClickable(true);

        ImageView icon = new ImageView(a);
        icon.setImageBitmap(loadIcon(it));
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        card.addView(icon, Ui.lp(Ui.dp(a, 48), Ui.dp(a, 48)));

        LinearLayout texts = Ui.col(a);
        LinearLayout.LayoutParams tlp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(a, 14);
        tlp.rightMargin = Ui.dp(a, 6);
        texts.addView(Ui.tv(a, it.label == null ? "" : it.label, 16, t.onSurface, 1));
        LinearLayout.LayoutParams plp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = Ui.dp(a, 2);
        TextView pkg = Ui.tv(a, it.packageName == null ? "" : it.packageName, 12, t.onSurfaceVariant, 0);
        pkg.setSingleLine(true);
        pkg.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        texts.addView(pkg, plp);
        LinearLayout.LayoutParams mlp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = Ui.dp(a, 2);
        TextView meta = Ui.tv(a, metaLine(it), 12, t.onSurfaceVariant, 0);
        meta.setSingleLine(true);
        meta.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(meta, mlp);
        card.addView(texts, tlp);

        ImageView install = Ui.iconButton(a, t, R.drawable.ic_download, t.primary, 42, v -> {
            File apk = AppStore.get(a).apkFile(it.id);
            ApkInstall.installFlow(a, it, apk, suspectedInstalled(), null);
        });
        card.addView(install);

        ImageView more = Ui.iconButton(a, t, R.drawable.ic_more, t.onSurfaceVariant, 42, v -> showMenu(it));
        card.addView(more);

        card.setOnClickListener(v -> a.startEditor(it.id));
        return card;
    }

    private void showMenu(DisguiseItem it) {
        String[] items = {
                Lang.t("manage_launch"),
                Lang.t("manage_uninstall_app"),
                Lang.t("manage_share"),
                Lang.t("manage_export_template")
        };
        String title = (it.label == null || it.label.isEmpty()) ? it.packageName : it.label;
        new AlertDialog.Builder(a)
                .setTitle(title)
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0:
                            launchApp(it);
                            break;
                        case 1:
                            ApkInstall.uninstallFlow(a, it.packageName, () -> rescan(false));
                            break;
                        case 2:
                            ApkInstall.share(a, AppStore.get(a).apkFile(it.id), it.label);
                            break;
                        case 3:
                            a.exportTemplate(it);
                            break;
                        default:
                            break;
                    }
                })
                .show();
    }

    /** Package names of every configured disguised app (they are usually installed already). */
    private java.util.Set<String> suspectedInstalled() {
        java.util.Set<String> set = new java.util.HashSet<>();
        for (DisguiseItem x : AppStore.get(a).all()) {
            if (x.packageName != null && !x.packageName.isEmpty()) set.add(x.packageName);
        }
        return set;
    }

    private void launchApp(DisguiseItem it) {
        try {
            Intent i = new Intent();
            i.setClassName(it.packageName, DisguiseBuilder.TEMPLATE_MAIN_ACTIVITY);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
        } catch (Throwable e) {
            Toast.makeText(a, Lang.t("manage_not_installed"), Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmDelete(DisguiseItem it) {
        // kept for source compatibility; records are now only removed by uninstall + rescan
    }
}
