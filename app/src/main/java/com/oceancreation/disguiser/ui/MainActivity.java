package com.oceancreation.disguiser.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.oceancreation.disguiser.R;
import com.oceancreation.disguiser.store.Lang;

/** Three-tab shell: Home / Manage / Settings. */
public class MainActivity extends Activity {

    public static final int REQ_KEY_FILE = 101;
    public static final int REQ_EXPORT = 102;
    public static final int REQ_EXPORT_TEMPLATE = 103;
    private static int restoreTab = 0;
    private String pendingTemplateJson;

    public Theme theme;
    private FrameLayout contentHost;
    private final ScrollView[] pages = new ScrollView[3];
    private final LinearLayout[] navItems = new LinearLayout[3];
    private final FrameLayout[] navPills = new FrameLayout[3];
    private final ImageView[] navIcons = new ImageView[3];
    private final TextView[] navLabels = new TextView[3];
    private HomePage homePage;
    private ManagePage managePage;
    private SettingsPage settingsPage;
    private LinearLayout fab;
    private int tab = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Lang.init(this);
        theme = Theme.of(this);
        applyWindowColors();
        buildUi();
        showTab(restoreTab);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == com.oceancreation.disguiser.util.ApkInstall.REQ_UNINSTALL) {
            com.oceancreation.disguiser.util.ApkInstall.onUninstallResult(this, resultCode);
            return;
        }
        if (resultCode != RESULT_OK || data == null || data.getData() == null || settingsPage == null) return;
        if (requestCode == REQ_EXPORT_TEMPLATE) {
            if (settingsPage != null && pendingTemplateJson != null) {
                try (java.io.OutputStream out = getContentResolver().openOutputStream(data.getData())) {
                    if (out == null) throw new java.io.IOException("cannot open output");
                    out.write(pendingTemplateJson.getBytes("UTF-8"));
                    android.widget.Toast.makeText(this, Lang.t("manage_template_exported"), android.widget.Toast.LENGTH_SHORT).show();
                } catch (Throwable e) {
                    android.widget.Toast.makeText(this, Lang.f("manage_template_export_fail", String.valueOf(e.getMessage())), android.widget.Toast.LENGTH_LONG).show();
                }
            }
            pendingTemplateJson = null;
            return;
        }
        if (requestCode == REQ_KEY_FILE) settingsPage.onKeyFilePicked(data.getData());
        else if (requestCode == REQ_EXPORT) settingsPage.onExportTarget(data.getData());
    }

    /** Asks for a destination file and writes the template JSON of the given item. */
    public void exportTemplate(com.oceancreation.disguiser.store.DisguiseItem item) {
        try {
            pendingTemplateJson = com.oceancreation.disguiser.util.TemplateIO.exportJson(this, item);
        } catch (Throwable e) {
            android.widget.Toast.makeText(this, Lang.f("manage_template_export_fail", String.valueOf(e.getMessage())), android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, com.oceancreation.disguiser.util.TemplateIO.suggestedFileName(item));
        try {
            startActivityForResult(i, REQ_EXPORT_TEMPLATE);
        } catch (Throwable e) {
            android.widget.Toast.makeText(this, Lang.f("manage_template_export_fail", String.valueOf(e.getMessage())), android.widget.Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshCurrent();
        if (tab == 1 && managePage != null) managePage.onShown();
    }

    private void applyWindowColors() {
        Window w = getWindow();
        w.setStatusBarColor(theme.surface);
        w.setNavigationBarColor(theme.surface);
        View decor = w.getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (Build.VERSION.SDK_INT >= 23) {
            if (!theme.dark) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            if (!theme.dark) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        decor.setSystemUiVisibility(flags);
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(theme.surface);

        LinearLayout column = Ui.col(this);
        root.addView(column, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        contentHost = new FrameLayout(this);
        column.addView(contentHost, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        homePage = new HomePage(this);
        managePage = new ManagePage(this);
        settingsPage = new SettingsPage(this);
        pages[0] = homePage;
        pages[1] = managePage;
        pages[2] = settingsPage;
        for (ScrollView p : pages) {
            p.setVisibility(View.GONE);
            contentHost.addView(p, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        fab = buildFab();
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 56));
        fp.gravity = Gravity.BOTTOM | Gravity.END;
        fp.setMargins(0, 0, Ui.dp(this, 20), Ui.dp(this, 18));
        contentHost.addView(fab, fp);
        fab.setOnClickListener(v -> startEditor(null));

        // navigation bar
        LinearLayout nav = Ui.row(this);
        nav.setBackgroundColor(theme.surface);
        int[] icons = {R.drawable.ic_home, R.drawable.ic_apps, R.drawable.ic_settings};
        String[] labels = {"nav_home", "nav_manage", "nav_settings"};
        for (int i = 0; i < 3; i++) {
            final int index = i;
            LinearLayout item = Ui.col(this);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            item.setClickable(true);
            item.setFocusable(true);
            item.setBackground(Ui.ripple(0x22000000 | (theme.onSurface & 0xFFFFFF), Ui.round(0x00000000, 0)));
            item.setOnClickListener(v -> showTab(index));

            FrameLayout pill = new FrameLayout(this);
            ImageView ic = new ImageView(this);
            ic.setImageResource(icons[i]);
            ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int ip = Ui.dp(this, 5);
            ic.setPadding(ip, ip, ip, ip);
            pill.addView(ic, new FrameLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24), Gravity.CENTER));
            item.addView(pill, Ui.lp(Ui.dp(this, 58), Ui.dp(this, 30)));

            TextView label = Ui.tv(this, Lang.t(labels[i]), 12, theme.onSurfaceVariant, 1);
            LinearLayout.LayoutParams lpLabel = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lpLabel.topMargin = Ui.dp(this, 3);
            item.addView(label, lpLabel);

            LinearLayout.LayoutParams lpItem = new LinearLayout.LayoutParams(0, Ui.dp(this, 68), 1f);
            nav.addView(item, lpItem);

            navItems[i] = item;
            navPills[i] = pill;
            navIcons[i] = ic;
            navLabels[i] = label;
        }
        column.addView(nav, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 70)));

        setContentView(root);
    }

    private LinearLayout buildFab() {
        LinearLayout b = Ui.rowCenter(this);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Ui.ripple(theme.onPrimaryContainer & 0xFFFFFF | 0x33000000, Ui.round(theme.primaryContainer, Ui.dp(this, 18))));
        b.setElevation(Ui.dp(this, 3));
        b.setClickable(true);
        b.setFocusable(true);
        int ph = Ui.dp(this, 20), pv = Ui.dp(this, 0);

        ImageView ic = new ImageView(this);
        ic.setImageResource(R.drawable.ic_add);
        ic.setColorFilter(theme.onPrimaryContainer);
        b.addView(ic, Ui.lp(Ui.dp(this, 24), Ui.dp(this, 24)));
        TextView tv = Ui.tv(this, Lang.t("manage_add"), 15, theme.onPrimaryContainer, 1);
        LinearLayout.LayoutParams tlp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = Ui.dp(this, 8);
        b.addView(tv, tlp);
        b.setPadding(ph, pv, ph, pv);
        return b;
    }

    public void showTab(int index) {
        tab = index;
        restoreTab = index;
        for (int i = 0; i < pages.length; i++) {
            pages[i].setVisibility(i == index ? View.VISIBLE : View.GONE);
            boolean sel = i == index;
            GradientDrawable pillBg = Ui.round(sel ? theme.secondaryContainer : 0x00000000, Ui.dp(this, 15));
            navPills[i].setBackground(pillBg);
            navIcons[i].setColorFilter(sel ? theme.onSecondaryContainer : theme.onSurfaceVariant);
            navLabels[i].setTextColor(sel ? theme.onSurface : theme.onSurfaceVariant);
            navLabels[i].setTypeface(Typeface.create("sans-serif-medium", sel ? Typeface.BOLD : Typeface.NORMAL));
        }
        Ui.setVisible(fab, index == 1);
        refreshCurrent();
        if (index == 1 && managePage != null) managePage.onShown();
    }

    public void refreshCurrent() {
        if (homePage == null) return;
        homePage.refresh();
        managePage.refresh();
        settingsPage.refresh();
    }

    public void startEditor(String itemId) {
        Intent i = new Intent(this, EditorActivity.class);
        if (itemId != null) i.putExtra("id", itemId);
        startActivity(i);
    }

    public void refreshAfterLanguageChange() {
        recreate();
    }
}
