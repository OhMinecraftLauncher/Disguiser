package com.oceancreation.disguiser.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.oceancreation.disguiser.store.Lang;
import com.oceancreation.disguiser.util.IconUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Bottom-sheet-like dialog listing launchable installed apps to copy identity from. */
public final class AppPickerDialog {

    public interface Listener {
        void onPicked(String pkg, String label, String versionName, int versionCode, Bitmap icon);
    }

    private static final class Entry {
        String pkg;
        String label;
        String versionName;
        int versionCode;
        Drawable icon;
    }

    private AppPickerDialog() {
    }

    public static void show(Activity a, Theme t, Listener listener) {
        final PackageManager pm = a.getPackageManager();
        final List<Entry> entries = load(a, pm);
        showDialog(a, t, entries, listener, pm);
    }

    private static List<Entry> load(Activity a, PackageManager pm) {
        List<Entry> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(main, 0);
        for (ResolveInfo ri : list) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(a.getPackageName()) || seen.contains(pkg)) continue;
            seen.add(pkg);
            Entry e = new Entry();
            e.pkg = pkg;
            try {
                e.label = String.valueOf(ri.loadLabel(pm));
                e.icon = ri.loadIcon(pm);
            } catch (Throwable th) {
                e.label = pkg;
            }
            try {
                PackageInfo pi = pm.getPackageInfo(pkg, 0);
                e.versionName = pi.versionName == null ? "1.0" : pi.versionName;
                e.versionCode = Math.max(1, (int) (pi.getLongVersionCode() > Integer.MAX_VALUE ? Integer.MAX_VALUE : pi.getLongVersionCode()));
            } catch (Throwable th) {
                e.versionName = "1.0";
                e.versionCode = 1;
            }
            out.add(e);
        }
        Collections.sort(out, new Comparator<Entry>() {
            @Override
            public int compare(Entry x, Entry y) {
                return String.CASE_INSENSITIVE_ORDER.compare(x.label, y.label);
            }
        });
        return out;
    }

    private static void showDialog(Activity a, Theme t, List<Entry> entries, Listener listener, PackageManager pm) {
        Dialog dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        FrameLayout root = new FrameLayout(a);
        int margin = Ui.dp(a, 16);
        root.setPadding(margin, Ui.dp(a, 36), margin, Ui.dp(a, 36));

        LinearLayout box = Ui.col(a);
        box.setBackground(Ui.round(t.surfaceContainerHigh, Ui.dp(a, 28)));
        box.setPadding(0, Ui.dp(a, 18), 0, Ui.dp(a, 8));

        TextView title = Ui.tv(a, Lang.t("picker_title"), 18, t.onSurface, 1);
        title.setPadding(Ui.dp(a, 22), 0, Ui.dp(a, 22), Ui.dp(a, 10));
        box.addView(title);

        if (entries.isEmpty()) {
            TextView empty = Ui.tv(a, Lang.t("picker_empty"), 14, t.onSurfaceVariant, 0);
            empty.setPadding(Ui.dp(a, 22), Ui.dp(a, 10), Ui.dp(a, 22), Ui.dp(a, 22));
            box.addView(empty);
        } else {
            ListView lv = new ListView(a);
            lv.setDivider(null);
            lv.setDividerHeight(0);
            lv.setSelector(new android.graphics.drawable.ColorDrawable(0x00000000));
            lv.setVerticalScrollBarEnabled(false);

            final BaseAdapter adapter = new BaseAdapter() {
                @Override
                public int getCount() {
                    return entries.size();
                }

                @Override
                public Object getItem(int position) {
                    return entries.get(position);
                }

                @Override
                public long getItemId(int position) {
                    return position;
                }

                @Override
                public View getView(int position, View convertView, ViewGroup parent) {
                    Entry e = entries.get(position);
                    LinearLayout row = Ui.rowCenter(a);
                    row.setPadding(Ui.dp(a, 16), Ui.dp(a, 10), Ui.dp(a, 16), Ui.dp(a, 10));
                    row.setBackground(Ui.ripple(t.onSurface & 0xFFFFFF | 0x1F000000, Ui.round(0x00000000, 0)));

                    ImageView icon = new ImageView(a);
                    if (e.icon != null) icon.setImageDrawable(e.icon);
                    row.addView(icon, Ui.lp(Ui.dp(a, 40), Ui.dp(a, 40)));

                    LinearLayout texts = Ui.col(a);
                    LinearLayout.LayoutParams tlp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    tlp.leftMargin = Ui.dp(a, 14);
                    texts.addView(Ui.tv(a, e.label, 15, t.onSurface, 1));
                    LinearLayout.LayoutParams plp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    plp.topMargin = Ui.dp(a, 2);
                    TextView pkg = Ui.tv(a, e.pkg, 12, t.onSurfaceVariant, 0);
                    pkg.setSingleLine(true);
                    pkg.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
                    texts.addView(pkg, plp);
                    row.addView(texts, tlp);
                    return row;
                }
            };
            lv.setAdapter(adapter);

            int height = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.56f);
            box.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height));

            lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    Entry e = entries.get(position);
                    dialog.dismiss();
                    new Thread(() -> {
                        Bitmap bmp;
                        try {
                            bmp = IconUtil.renderAppIcon(a, e.pkg, IconUtil.ICON_SIZE);
                        } catch (Throwable th) {
                            bmp = null;
                        }
                        final Bitmap result = bmp;
                        a.runOnUiThread(() -> listener.onPicked(e.pkg, e.label, e.versionName, e.versionCode, result));
                    }, "app-icon-render").start();
                }
            });
        }

        root.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setDimAmount(0.45f);
        }
        dialog.show();
        if (w != null) w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }
}
