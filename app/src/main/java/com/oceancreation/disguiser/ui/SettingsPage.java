package com.oceancreation.disguiser.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.oceancreation.disguiser.R;
import com.oceancreation.disguiser.priv.Priv;
import com.oceancreation.disguiser.store.Lang;
import com.oceancreation.disguiser.store.SigningStore;
import com.oceancreation.disguiser.util.IconUtil;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Settings tab: language switch, signing key management, about. */
public class SettingsPage extends ScrollView {

    private final MainActivity a;
    private final Theme t;
    private LinearLayout signCard;
    private LinearLayout privCard;
    private Uri pendingImportUri;
    private TextView importFileLabel;

    public SettingsPage(MainActivity a) {
        super(a);
        this.a = a;
        this.t = a.theme;
        setFillViewport(true);
        setVerticalScrollBarEnabled(false);
        setBackgroundColor(t.surface);
        setClipToPadding(false);
        build();
    }

    private TextView caption(String key) {
        TextView tv = Ui.tv(a, Lang.t(key), 13, t.onSurfaceVariant, 1);
        tv.setPadding(Ui.dp(a, 4), 0, 0, 0);
        return tv;
    }

    private void build() {
        LinearLayout col = Ui.col(a);
        col.setPadding(Ui.dp(a, 20), Ui.dp(a, 14), Ui.dp(a, 20), Ui.dp(a, 44));
        col.addView(Ui.tv(a, Lang.t("settings_title"), 26, t.onSurface, 2));
        col.addView(Ui.space(a, 18));

        // ---------------- language
        col.addView(caption("sec_language"));
        col.addView(Ui.space(a, 8));
        LinearLayout langCard = Ui.row(a);
        langCard.setBackground(Ui.round(t.surfaceContainerLow, Ui.dp(a, 24)));
        langCard.setPadding(Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6));
        String[][] langs = {{Lang.SYSTEM, "lang_system"}, {Lang.ZH, "lang_zh"}, {Lang.EN, "lang_en"}};
        String current = Lang.setting();
        for (int i = 0; i < langs.length; i++) {
            final String code = langs[i][0];
            boolean selected = code.equals(current);
            TextView option = new TextView(a);
            option.setText(Lang.t(langs[i][1]));
            option.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            option.setGravity(Gravity.CENTER);
            option.setSingleLine(true);
            option.setTextColor(selected ? t.onPrimaryContainer : t.onSurfaceVariant);
            option.setTypeface(Typeface.create("sans-serif-medium", selected ? Typeface.BOLD : Typeface.NORMAL));
            option.setBackground(Ui.ripple(t.primary & 0xFFFFFF | 0x22000000,
                    Ui.round(selected ? t.primaryContainer : 0x00000000, Ui.dp(a, 19))));
            option.setClickable(true);
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(0, Ui.dp(a, 42), 1f);
            if (i > 0) olp.leftMargin = Ui.dp(a, 2);
            option.setOnClickListener(v -> {
                if (!code.equals(Lang.setting())) {
                    Lang.set(a, code);
                    a.refreshAfterLanguageChange();
                }
            });
            langCard.addView(option, olp);
        }
        col.addView(langCard);
        col.addView(Ui.space(a, 18));

        // ---------------- signing
        col.addView(caption("sec_signing"));
        col.addView(Ui.space(a, 8));
        signCard = Ui.col(a);
        signCard.setBackground(Ui.round(t.surfaceContainerLow, Ui.dp(a, 24)));
        signCard.setPadding(Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18));
        col.addView(signCard);
        col.addView(Ui.space(a, 18));

        // ---------------- install & uninstall backend
        col.addView(caption("sec_privilege"));
        col.addView(Ui.space(a, 8));
        privCard = Ui.col(a);
        privCard.setBackground(Ui.round(t.surfaceContainerLow, Ui.dp(a, 24)));
        privCard.setPadding(Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 14), Ui.dp(a, 10));
        col.addView(privCard);
        col.addView(Ui.space(a, 18));

        // ---------------- about
        col.addView(caption("sec_about"));
        col.addView(Ui.space(a, 8));
        LinearLayout about = Ui.col(a);
        about.setBackground(Ui.round(t.surfaceContainerLow, Ui.dp(a, 24)));
        about.setPadding(Ui.dp(a, 18), Ui.dp(a, 16), Ui.dp(a, 18), Ui.dp(a, 18));
        LinearLayout head = Ui.rowCenter(a);
        ImageView logo = new ImageView(a);
        Bitmap bmp = IconUtil.defaultIcon(Ui.dp(a, 44));
        logo.setImageBitmap(bmp);
        head.addView(logo, Ui.lp(Ui.dp(a, 44), Ui.dp(a, 44)));
        LinearLayout names = Ui.col(a);
        LinearLayout.LayoutParams nlp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nlp.leftMargin = Ui.dp(a, 12);
        names.addView(Ui.tv(a, "Disguiser", 16, t.onSurface, 1));
        String version;
        try {
            version = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
        } catch (Throwable e) {
            version = "1.0.0";
        }
        names.addView(Ui.tv(a, Lang.t("about_version") + " " + version, 12, t.onSurfaceVariant, 0));
        head.addView(names, nlp);
        about.addView(head);
        about.addView(Ui.space(a, 12));
        about.addView(Ui.tv(a, Lang.t("about_desc"), 13, t.onSurfaceVariant, 0));
        col.addView(about);

        addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    // ------------------------------------------------------------------ signing card

    public void refresh() {
        if (signCard == null) return;
        signCard.removeAllViews();
        if (!SigningStore.has(a)) {
            buildNoKey();
        } else {
            buildWithKey();
        }
        buildPrivSection();
    }

    private void buildPrivSection() {
        if (privCard == null) return;
        privCard.removeAllViews();
        for (final Priv.Kind k : Priv.order()) {
            boolean on = Priv.enabled(a, k);
            int state = on ? Priv.state(a, k) : -1;

            LinearLayout row = Ui.rowCenter(a);
            row.setPadding(Ui.dp(a, 10), Ui.dp(a, 8), 0, Ui.dp(a, 8));

            LinearLayout texts = Ui.col(a);
            String titleKey = k == Priv.Kind.SHIZUKU ? "priv_shizuku" : k == Priv.Kind.DHIZUKU ? "priv_dhizuku" : "priv_root";
            texts.addView(Ui.tv(a, Lang.t(titleKey), 15, t.onSurface, 0));

            String statusText;
            int statusColor = t.onSurfaceVariant;
            if (!on) {
                statusText = Lang.t("priv_state_off");
            } else if (state == Priv.STATE_READY) {
                statusText = Lang.t("priv_state_ready");
                statusColor = 0xFF2EBD85;
            } else if (state == Priv.STATE_NEED_PERMISSION) {
                statusText = Lang.t("priv_state_need");
                statusColor = t.primary;
            } else {
                statusText = Lang.t("priv_state_unavailable");
            }
            TextView status = Ui.tv(a, statusText, 12, statusColor, state == Priv.STATE_NEED_PERMISSION && on ? 1 : 0);
            LinearLayout.LayoutParams slp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = Ui.dp(a, 2);
            texts.addView(status, slp);
            if (on && state == Priv.STATE_NEED_PERMISSION) {
                texts.setClickable(true);
                texts.setOnClickListener(v -> {
                    Priv.requestPermission(a, k);
                    a.getWindow().getDecorView().postDelayed(this::refresh, 800);
                });
            }
            LinearLayout.LayoutParams tlp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tlp.rightMargin = Ui.dp(a, 8);
            row.addView(texts, tlp);

            android.widget.Switch sw = new android.widget.Switch(a);
            sw.setChecked(on);
            sw.setPadding(0, 0, 0, 0);
            sw.setOnCheckedChangeListener((btn, checked) -> {
                Priv.setEnabled(a, k, checked);
                if (checked && Priv.state(a, k) == Priv.STATE_NEED_PERMISSION) {
                    Priv.requestPermission(a, k);
                    a.getWindow().getDecorView().postDelayed(this::refresh, 800);
                }
                buildPrivSection();
            });
            row.addView(sw, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            privCard.addView(row);
        }
        TextView hint = Ui.tv(a, Lang.t("priv_order_hint"), 11, t.onSurfaceVariant, 0);
        hint.setPadding(Ui.dp(a, 10), Ui.dp(a, 6), 0, Ui.dp(a, 2));
        privCard.addView(hint);
    }

    private ImageView keyBadge(int iconRes) {
        ImageView icon = new ImageView(a);
        icon.setImageResource(iconRes);
        icon.setColorFilter(t.onSecondaryContainer);
        icon.setBackground(Ui.circle(t.secondaryContainer));
        int p = Ui.dp(a, 11);
        icon.setPadding(p, p, p, p);
        return icon;
    }

    private void buildNoKey() {
        LinearLayout head = Ui.rowCenter(a);
        head.addView(keyBadge(R.drawable.ic_key), Ui.lp(Ui.dp(a, 44), Ui.dp(a, 44)));
        LinearLayout texts = Ui.col(a);
        LinearLayout.LayoutParams tlp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(a, 12);
        texts.addView(Ui.tv(a, Lang.t("sign_none"), 16, t.onSurface, 1));
        LinearLayout.LayoutParams dlp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = Ui.dp(a, 2);
        texts.addView(Ui.tv(a, Lang.t("sign_none_desc"), 12, t.onSurfaceVariant, 0), dlp);
        head.addView(texts, tlp);
        signCard.addView(head);
        signCard.addView(Ui.space(a, 14));

        LinearLayout btns = Ui.row(a);
        TextView gen = Ui.button(a, t, Lang.t("sign_generate"), 0);
        gen.setOnClickListener(v -> doGenerate());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, Ui.dp(a, 44), 1f);
        btns.addView(gen, blp);
        btns.addView(Ui.hSpace(a, 8));
        TextView imp = Ui.button(a, t, Lang.t("sign_import"), 1);
        imp.setOnClickListener(v -> showImportDialog());
        btns.addView(imp, new LinearLayout.LayoutParams(0, Ui.dp(a, 44), 1f));
        signCard.addView(btns);
    }

    private void buildWithKey() {
        SigningStore.Info info = SigningStore.info(a);
        if (info == null) {
            buildNoKey();
            return;
        }
        LinearLayout head = Ui.rowCenter(a);
        head.addView(keyBadge(R.drawable.ic_key), Ui.lp(Ui.dp(a, 44), Ui.dp(a, 44)));
        LinearLayout texts = Ui.col(a);
        LinearLayout.LayoutParams tlp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(a, 12);
        String sourceLabel = Lang.t("import".equals(info.source) ? "sign_source_import" : "sign_source_random");
        texts.addView(Ui.tv(a, sourceLabel, 16, t.onSurface, 1));
        LinearLayout.LayoutParams dlp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = Ui.dp(a, 2);
        texts.addView(Ui.tv(a, info.algorithm, 12, t.onSurfaceVariant, 0), dlp);
        head.addView(texts, tlp);
        signCard.addView(head);
        signCard.addView(Ui.space(a, 14));

        if (info.alias != null && !info.alias.isEmpty()) {
            addInfoRow("sign_alias", info.alias, false);
            signCard.addView(Ui.space(a, 8));
        }
        addInfoRow("sign_created", new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(new Date(info.created)), false);
        signCard.addView(Ui.space(a, 8));
        addInfoRow("sign_fingerprint", info.fingerprint, true);

        signCard.addView(Ui.space(a, 14));
        LinearLayout row1 = Ui.row(a);
        TextView regen = Ui.button(a, t, Lang.t("sign_regenerate"), 1);
        regen.setOnClickListener(v -> confirmRegenerate());
        row1.addView(regen, new LinearLayout.LayoutParams(0, Ui.dp(a, 44), 1f));
        row1.addView(Ui.hSpace(a, 8));
        TextView exp = Ui.button(a, t, Lang.t("sign_export"), 2);
        exp.setOnClickListener(v -> startExport());
        row1.addView(exp, new LinearLayout.LayoutParams(0, Ui.dp(a, 44), 1f));
        signCard.addView(row1);

        signCard.addView(Ui.space(a, 6));
        LinearLayout row2 = Ui.row(a);
        TextView imp = Ui.button(a, t, Lang.t("sign_import"), 3);
        imp.setOnClickListener(v -> showImportDialog());
        row2.addView(imp, new LinearLayout.LayoutParams(0, Ui.dp(a, 44), 1f));
        row2.addView(Ui.hSpace(a, 8));
        TextView remove = Ui.button(a, t, Lang.t("sign_remove"), 4);
        remove.setOnClickListener(v -> confirmRemove());
        row2.addView(remove, new LinearLayout.LayoutParams(0, Ui.dp(a, 44), 1f));
        signCard.addView(row2);
    }

    private void addInfoRow(String labelKey, String value, boolean mono) {
        LinearLayout row = Ui.col(a);
        row.addView(Ui.tv(a, Lang.t(labelKey), 11, t.onSurfaceVariant, 0));
        TextView v = Ui.tv(a, value == null ? "" : value, mono ? 11 : 13, t.onSurface, 0);
        if (mono) v.setTypeface(Typeface.MONOSPACE);
        v.setTextIsSelectable(true);
        LinearLayout.LayoutParams vlp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = Ui.dp(a, 2);
        row.addView(v, vlp);
        signCard.addView(row);
    }

    // ------------------------------------------------------------------ actions

    private void doGenerate() {
        Toast.makeText(a, Lang.t("sign_generating"), Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                SigningStore.generate(a);
                a.runOnUiThread(() -> {
                    Toast.makeText(a, Lang.t("sign_ready"), Toast.LENGTH_SHORT).show();
                    refresh();
                    a.refreshCurrent();
                });
            } catch (Throwable e) {
                a.runOnUiThread(() -> Toast.makeText(a, Lang.f("err_build_failed", String.valueOf(e.getMessage())), Toast.LENGTH_LONG).show());
            }
        }, "signing-generate").start();
    }

    private void confirmRegenerate() {
        new AlertDialog.Builder(a)
                .setTitle(Lang.t("sign_confirm_regen_title"))
                .setMessage(Lang.t("sign_confirm_regen_msg"))
                .setPositiveButton(Lang.t("sign_regenerate"), (d, w) -> doGenerate())
                .setNegativeButton(Lang.t("action_cancel"), null)
                .show();
    }

    private void confirmRemove() {
        new AlertDialog.Builder(a)
                .setTitle(Lang.t("sign_confirm_remove_title"))
                .setMessage(Lang.t("sign_confirm_remove_msg"))
                .setPositiveButton(Lang.t("sign_remove"), (d, w) -> {
                    SigningStore.remove(a);
                    Toast.makeText(a, Lang.t("sign_removed"), Toast.LENGTH_SHORT).show();
                    refresh();
                    a.refreshCurrent();
                })
                .setNegativeButton(Lang.t("action_cancel"), null)
                .show();
    }

    private void startExport() {
        try {
            if (SigningStore.exportBytes(a) == null) {
                Toast.makeText(a, Lang.t("sign_none_to_export"), Toast.LENGTH_SHORT).show();
                return;
            }
        } catch (Throwable e) {
            Toast.makeText(a, Lang.f("sign_export_fail", String.valueOf(e.getMessage())), Toast.LENGTH_LONG).show();
            return;
        }
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/x-pkcs12");
        i.putExtra(Intent.EXTRA_TITLE, "disguiser-signing.p12");
        try {
            a.startActivityForResult(i, MainActivity.REQ_EXPORT);
        } catch (Throwable e) {
            Toast.makeText(a, Lang.f("sign_export_fail", String.valueOf(e.getMessage())), Toast.LENGTH_LONG).show();
        }
    }

    public void onExportTarget(Uri uri) {
        try {
            byte[] data = SigningStore.exportBytes(a);
            if (data == null) return;
            try (OutputStream out = a.getContentResolver().openOutputStream(uri)) {
                if (out == null) throw new java.io.IOException("cannot open output");
                out.write(data);
            }
            Toast.makeText(a, Lang.t("sign_export_done"), Toast.LENGTH_SHORT).show();
        } catch (Throwable e) {
            Toast.makeText(a, Lang.f("sign_export_fail", String.valueOf(e.getMessage())), Toast.LENGTH_LONG).show();
        }
    }

    private void showImportDialog() {
        pendingImportUri = null;
        LinearLayout box = Ui.col(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, Ui.dp(a, 12), pad, Ui.dp(a, 4));

        box.addView(Ui.tv(a, Lang.t("sign_import_msg"), 13, t.onSurfaceVariant, 0));
        box.addView(Ui.space(a, 12));

        LinearLayout fileRow = Ui.rowCenter(a);
        TextView pick = Ui.button(a, t, Lang.t("sign_import_pick"), 1);
        pick.setOnClickListener(v -> pickKeyFile());
        fileRow.addView(pick, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 40)));
        importFileLabel = Ui.tv(a, Lang.t("sign_import_no_file"), 12, t.onSurfaceVariant, 0);
        importFileLabel.setSingleLine(true);
        importFileLabel.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams flp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        flp.leftMargin = Ui.dp(a, 10);
        fileRow.addView(importFileLabel, flp);
        box.addView(fileRow);

        box.addView(Ui.space(a, 10));
        EditText pwd = new EditText(a);
        pwd.setHint(Lang.t("sign_import_pwd"));
        pwd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pwd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        pwd.setTextColor(t.onSurface);
        pwd.setHintTextColor(t.onSurfaceVariant);
        pwd.setBackground(Ui.roundStroke(t.surfaceContainerHighest, Ui.dp(a, 14), t.outlineVariant, Ui.dp(a, 1)));
        int ep = Ui.dp(a, 12);
        pwd.setPadding(ep, ep, ep, ep);
        box.addView(pwd, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 48)));

        AlertDialog dialog = new AlertDialog.Builder(a)
                .setView(box)
                .setPositiveButton(Lang.t("sign_import_ok"), null)
                .setNegativeButton(Lang.t("action_cancel"), null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (pendingImportUri == null) {
                Toast.makeText(a, Lang.t("sign_import_no_file"), Toast.LENGTH_SHORT).show();
                return;
            }
            String password = pwd.getText().toString();
            new Thread(() -> {
                try {
                    byte[] data = readAll(a.getContentResolver().openInputStream(pendingImportUri));
                    SigningStore.importFrom(a, data, password.toCharArray());
                    a.runOnUiThread(() -> {
                        dialog.dismiss();
                        Toast.makeText(a, Lang.t("sign_import_done"), Toast.LENGTH_SHORT).show();
                        refresh();
                        a.refreshCurrent();
                    });
                } catch (Throwable e) {
                    a.runOnUiThread(() -> Toast.makeText(a, Lang.f("sign_import_fail", String.valueOf(e.getMessage())), Toast.LENGTH_LONG).show());
                }
            }, "signing-import").start();
        });
    }

    private void pickKeyFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            a.startActivityForResult(i, MainActivity.REQ_KEY_FILE);
        } catch (Throwable ignored) {
        }
    }

    public void onKeyFilePicked(Uri uri) {
        pendingImportUri = uri;
        if (importFileLabel != null) {
            String name = uri.getLastPathSegment();
            importFileLabel.setText(name == null ? uri.toString() : name);
            importFileLabel.setTextColor(t.onSurface);
        }
    }

    private static byte[] readAll(InputStream in) throws Exception {
        if (in == null) throw new java.io.IOException("cannot open file");
        try (InputStream is = in) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toByteArray();
        }
    }
}
