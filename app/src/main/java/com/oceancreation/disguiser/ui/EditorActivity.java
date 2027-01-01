package com.oceancreation.disguiser.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.oceancreation.disguiser.R;
import com.oceancreation.disguiser.store.AppStore;
import com.oceancreation.disguiser.store.DisguiseItem;
import com.oceancreation.disguiser.store.Lang;
import com.oceancreation.disguiser.store.SigningStore;
import com.oceancreation.disguiser.util.ApkInstall;
import com.oceancreation.disguiser.util.DisguiseBuilder;
import com.oceancreation.disguiser.util.IconUtil;
import com.oceancreation.disguiser.util.TemplateIO;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.regex.Pattern;

/** Add / edit a disguised app: identity, icon, launch behavior, then build + install. */
public class EditorActivity extends Activity {

    private static final int REQ_IMAGE = 201;
    private static final int REQ_IMPORT_TEMPLATE = 202;
    private static final Pattern PKG_PATTERN = Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$");

    private static final String[][] GAMES = {
            {"tetris", "game_tetris", "game_tetris_desc"},
            {"g2048", "game_g2048", "game_g2048_desc"},
            {"snake", "game_snake", "game_snake_desc"},
            {"mines", "game_mines", "game_mines_desc"},
    };

    private Theme t;
    private AppStore store;
    private DisguiseItem item;
    private boolean editing;

    private Bitmap iconBitmap;

    private EditText labelField, packageField, versionNameField, versionCodeField;
    private EditText targetPkgField, targetActivityField, intentActionField, dataField;
    private TextView packageHint;
    private TextView iconCaption;
    private ImageView iconPreview;

    private LinearLayout optionsBox;
    private LinearLayout launchDetail;
    private TextView generateBtn;
    private ImageView shareBtn;
    private boolean shareMode;
    private android.widget.Switch noIconSwitch;

    private String action = "game";
    private String game = "tetris";
    private boolean noIcon;
    private boolean building;
    private final java.util.Set<String> suspectedInstalled = new java.util.HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        t = Theme.of(this);
        store = AppStore.get(this);
        applyWindowColors();

        String editId = getIntent().getStringExtra("id");
        if (editId != null) item = store.find(editId);
        editing = item != null;
        if (item == null) {
            item = new DisguiseItem();
            String id = String.valueOf(System.currentTimeMillis());
            while (store.find(id) != null) id = id + "1";
            item.id = id;
            item.action = "game";
            item.game = "tetris";
        }
        action = item.action == null ? "game" : item.action;
        game = item.game == null ? "tetris" : item.game;
        noIcon = item.noIcon;

        if (editing) {
            File iconFile = store.iconFile(item.id);
            if (iconFile.exists()) {
                iconBitmap = BitmapFactory.decodeFile(iconFile.getAbsolutePath());
            }
        }

        // package names that may already exist on the device (previously generated / installed apps)
        for (DisguiseItem x : store.all()) {
            if (editing && x.id != null && x.id.equals(item.id)) continue;
            if (x.packageName != null && !x.packageName.isEmpty()) suspectedInstalled.add(x.packageName);
        }
        if (editing && item.packageName != null && !item.packageName.isEmpty()) {
            suspectedInstalled.add(item.packageName);
        }

        buildUi();
        renderOptions();
    }

    private void applyWindowColors() {
        Window w = getWindow();
        w.setStatusBarColor(t.surface);
        w.setNavigationBarColor(t.surface);
        View decor = w.getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (Build.VERSION.SDK_INT >= 23) {
            if (!t.dark) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            if (!t.dark) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        decor.setSystemUiVisibility(flags);
    }

    // ------------------------------------------------------------------ layout

    private void buildUi() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(t.surface);

        // top bar
        LinearLayout topBar = Ui.rowCenter(this);
        topBar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        ImageView back = Ui.iconButton(this, t, R.drawable.ic_back, t.onSurface, 44, v -> finish());
        topBar.addView(back);
        TextView title = Ui.tv(this, Lang.t(editing ? "editor_title_edit" : "editor_title_add"), 19, t.onSurface, 1);
        LinearLayout.LayoutParams tlp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 6);
        topBar.addView(title, tlp);
        if (!editing) {
            TextView imp = smallButton(Lang.t("editor_import_template"), 3);
            imp.setOnClickListener(v -> pickTemplate());
            topBar.addView(imp, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40)));
        }
        root.addView(topBar);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 20), Ui.dp(this, 4), Ui.dp(this, 20), Ui.dp(this, 28));

        content.addView(caption("sec_icon"));
        content.addView(Ui.space(this, 8));
        content.addView(buildIconCard());
        content.addView(Ui.space(this, 18));

        content.addView(caption("sec_basic"));
        content.addView(Ui.space(this, 8));
        content.addView(buildBasicCard());
        content.addView(Ui.space(this, 18));

        content.addView(caption("sec_launch"));
        content.addView(Ui.space(this, 8));
        content.addView(buildLaunchCard());

        scroll.addView(content, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // bottom bar
        LinearLayout bottom = Ui.rowCenter(this);
        bottom.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 14));
        generateBtn = Ui.button(this, t, Lang.t("editor_generate"), 0);
        generateBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        generateBtn.setBackground(Ui.ripple(t.onPrimary & 0xFFFFFF | 0x40000000, Ui.round(t.primary, Ui.dp(this, 26))));
        generateBtn.setOnClickListener(v -> submitInternal(false));
        bottom.addView(generateBtn, new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1f));
        bottom.addView(Ui.hSpace(this, 10));
        shareBtn = new ImageView(this);
        shareBtn.setImageResource(R.drawable.ic_share);
        shareBtn.setColorFilter(t.onSecondaryContainer);
        shareBtn.setScaleType(ImageView.ScaleType.CENTER);
        shareBtn.setBackground(Ui.ripple(t.onSecondaryContainer & 0xFFFFFF | 0x33000000, Ui.circle(t.secondaryContainer)));
        shareBtn.setClickable(true);
        shareBtn.setFocusable(true);
        shareBtn.setOnClickListener(v -> submitInternal(true));
        bottom.addView(shareBtn, Ui.lp(Ui.dp(this, 52), Ui.dp(this, 52)));
        root.addView(bottom);

        setContentView(root);
    }

    private TextView caption(String key) {
        TextView tv = Ui.tv(this, Lang.t(key), 13, t.onSurfaceVariant, 1);
        tv.setPadding(Ui.dp(this, 4), 0, 0, 0);
        return tv;
    }

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.round(t.surfaceContainerLow, Ui.dp(this, 24)));
        c.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        c.setElevation(Ui.dp(this, 1));
        return c;
    }

    private TextView smallButton(String label, int kind) {
        TextView b = Ui.button(this, t, label, kind);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        b.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        b.setMinHeight(0);
        return b;
    }

    private EditText edit(String hint, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        e.setTextColor(t.onSurface);
        e.setHintTextColor(t.onSurfaceVariant & 0xFFFFFF | 0x99000000);
        e.setInputType(inputType);
        e.setBackground(Ui.roundStroke(t.surfaceContainerHighest, Ui.dp(this, 14), t.outlineVariant, Ui.dp(this, 1)));
        int ph = Ui.dp(this, 14), pv = Ui.dp(this, 11);
        e.setPadding(ph, pv, ph, pv);
        e.setMinHeight(Ui.dp(this, 46));
        return e;
    }

    private void fieldBlock(LinearLayout parent, String captionKey, EditText field) {
        TextView cap = Ui.tv(this, Lang.t(captionKey), 12, t.onSurfaceVariant, 0);
        parent.addView(cap);
        LinearLayout.LayoutParams flp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = Ui.dp(this, 6);
        parent.addView(field, flp);
    }

    private LinearLayout buildIconCard() {
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.round(t.surfaceContainerLow, Ui.dp(this, 24)));
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        c.setElevation(Ui.dp(this, 1));

        LinearLayout head = Ui.rowCenter(this);
        iconPreview = new ImageView(this);
        iconPreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        head.addView(iconPreview, Ui.lp(Ui.dp(this, 64), Ui.dp(this, 64)));

        LinearLayout side = Ui.col(this);
        LinearLayout.LayoutParams slp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        slp.leftMargin = Ui.dp(this, 14);
        iconCaption = Ui.tv(this, "", 12, t.onSurfaceVariant, 0);
        iconCaption.setSingleLine(true);
        iconCaption.setEllipsize(android.text.TextUtils.TruncateAt.END);
        side.addView(iconCaption);
        side.addView(Ui.space(this, 8));
        TextView fromImage = smallButton(Lang.t("editor_icon_from_image"), 1);
        fromImage.setOnClickListener(v -> pickFromImage());
        side.addView(fromImage, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 38)));
        head.addView(side, slp);
        c.addView(head);

        // divider
        View divider = new View(this);
        divider.setBackgroundColor(t.outlineVariant & 0xFFFFFF | 0x66000000);
        LinearLayout.LayoutParams dlp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        dlp.topMargin = Ui.dp(this, 14);
        dlp.bottomMargin = Ui.dp(this, 12);
        c.addView(divider, dlp);

        // show-on-launcher switch
        LinearLayout swRow = Ui.rowCenter(this);
        LinearLayout swTexts = Ui.col(this);
        swTexts.addView(Ui.tv(this, Lang.t("icon_show_title"), 15, t.onSurface, 0));
        LinearLayout.LayoutParams ddlp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ddlp.topMargin = Ui.dp(this, 2);
        swTexts.addView(Ui.tv(this, Lang.t("icon_show_desc"), 12, t.onSurfaceVariant, 0), ddlp);
        LinearLayout.LayoutParams stlp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        stlp.rightMargin = Ui.dp(this, 10);
        swRow.addView(swTexts, stlp);

        android.widget.Switch toggle = new android.widget.Switch(this);
        toggle.setChecked(!noIcon);
        toggle.setPadding(0, 0, 0, 0);
        toggle.setOnCheckedChangeListener((btn, checked) -> noIcon = !checked);
        swRow.addView(toggle, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        noIconSwitch = toggle;
        c.addView(swRow);

        updateIconPreview();
        return c;
    }

    private LinearLayout buildBasicCard() {
        LinearLayout c = card();

        TextView fill = Ui.button(this, t, Lang.t("editor_fill_from_app"), 1);
        fill.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_apps, 0, 0, 0);
        fill.setCompoundDrawablePadding(Ui.dp(this, 6));
        android.graphics.drawable.Drawable[] cd = fill.getCompoundDrawables();
        if (cd[0] != null) {
            android.graphics.drawable.Drawable d0 = cd[0].mutate();
            d0.setTint(t.onSecondaryContainer);
            int ds = Ui.dp(this, 17);
            d0.setBounds(0, 0, ds, ds);
            fill.setCompoundDrawables(d0, null, null, null);
        }
        fill.setOnClickListener(v -> pickFromApp());
        c.addView(fill, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46)));
        c.addView(Ui.space(this, 14));

        labelField = edit(Lang.t("hint_label"), InputType.TYPE_CLASS_TEXT);
        labelField.setText(item.label);
        fieldBlock(c, "field_label", labelField);

        c.addView(Ui.space(this, 12));
        packageField = edit(Lang.t("hint_package"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        packageField.setText(item.packageName);
        fieldBlock(c, "field_package", packageField);
        packageHint = Ui.tv(this, "", 12, t.error, 0);
        LinearLayout.LayoutParams hlp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(this, 6);
        c.addView(packageHint, hlp);
        packageField.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updatePackageHint();
            }
        });

        c.addView(Ui.space(this, 12));
        LinearLayout row = Ui.row(this);
        LinearLayout left = Ui.col(this);
        versionNameField = edit(Lang.t("hint_version_name"), InputType.TYPE_CLASS_TEXT);
        versionNameField.setText(item.versionName);
        fieldBlock(left, "field_version_name", versionNameField);
        row.addView(left, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.hSpace(this, 12));
        LinearLayout right = Ui.col(this);
        versionCodeField = edit(Lang.t("hint_version_code"), InputType.TYPE_CLASS_NUMBER);
        versionCodeField.setText(String.valueOf(item.versionCode));
        fieldBlock(right, "field_version_code", versionCodeField);
        row.addView(right, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(row);

        updatePackageHint();
        return c;
    }

    private LinearLayout buildLaunchCard() {
        LinearLayout c = card();
        optionsBox = Ui.col(this);
        c.addView(optionsBox);
        launchDetail = Ui.col(this);
        c.addView(launchDetail);
        return c;
    }

    // ------------------------------------------------------------------ launch behavior

    private void setAction(String value) {
        if (value.equals(action)) return;
        action = value;
        renderOptions();
    }

    private void renderOptions() {
        optionsBox.removeAllViews();
        String[] values = {"none", "activity", "game"};
        String[] titles = {"opt_none", "opt_activity", "opt_game"};
        String[] descs = {"opt_none_desc", "opt_activity_desc", "opt_game_desc"};
        for (int i = 0; i < 3; i++) {
            final String value = values[i];
            boolean selected = value.equals(action);
            LinearLayout row = Ui.rowCenter(this);
            row.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
            row.setClickable(true);
            row.setBackground(Ui.ripple(t.onSurface & 0xFFFFFF | 0x14000000, Ui.round(0x00000000, Ui.dp(this, 12))));

            ImageView radio = new ImageView(this);
            radio.setImageDrawable(Ui.radio(this, t, selected));
            LinearLayout.LayoutParams rlp = Ui.lp(Ui.dp(this, 22), Ui.dp(this, 22));
            row.addView(radio, rlp);

            LinearLayout texts = Ui.col(this);
            LinearLayout.LayoutParams tlp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = Ui.dp(this, 12);
            TextView title = Ui.tv(this, Lang.t(titles[i]), 15, t.onSurface, selected ? 1 : 0);
            texts.addView(title);
            LinearLayout.LayoutParams dlp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = Ui.dp(this, 2);
            texts.addView(Ui.tv(this, Lang.t(descs[i]), 12, t.onSurfaceVariant, 0), dlp);
            row.addView(texts, tlp);

            row.setOnClickListener(v -> setAction(value));
            optionsBox.addView(row);
        }
        renderActionDetail();
    }

    private void renderActionDetail() {
        launchDetail.removeAllViews();
        if ("activity".equals(action)) {
            buildActivityPanel();
        } else if ("game".equals(action)) {
            buildGamePanel();
        }
    }

    private void buildActivityPanel() {
        if (targetPkgField == null) {
            targetPkgField = edit(Lang.t("hint_target_pkg"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
            targetPkgField.setText(item.targetPackage);
            targetActivityField = edit(Lang.t("hint_target_activity"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
            targetActivityField.setText(item.targetActivity);
            intentActionField = edit(Lang.t("hint_intent_action"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
            intentActionField.setText(item.intentAction);
            dataField = edit(Lang.t("hint_data"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
            dataField.setText(item.data);
        }
        View divider = new View(this);
        divider.setBackgroundColor(t.outlineVariant & 0xFFFFFF | 0x66000000);
        LinearLayout.LayoutParams dlp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        dlp.topMargin = Ui.dp(this, 6);
        dlp.bottomMargin = Ui.dp(this, 14);
        launchDetail.addView(divider, dlp);

        fieldBlock(launchDetail, "field_target_pkg", targetPkgField);
        launchDetail.addView(Ui.space(this, 12));
        fieldBlock(launchDetail, "field_target_activity", targetActivityField);
        launchDetail.addView(Ui.space(this, 12));
        fieldBlock(launchDetail, "field_intent_action", intentActionField);
        launchDetail.addView(Ui.space(this, 12));
        fieldBlock(launchDetail, "field_data", dataField);
    }

    private void buildGamePanel() {
        View divider = new View(this);
        divider.setBackgroundColor(t.outlineVariant & 0xFFFFFF | 0x66000000);
        LinearLayout.LayoutParams dlp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        dlp.topMargin = Ui.dp(this, 6);
        dlp.bottomMargin = Ui.dp(this, 12);
        launchDetail.addView(divider, dlp);

        for (int r = 0; r < 2; r++) {
            LinearLayout row = Ui.row(this);
            for (int c = 0; c < 2; c++) {
                final String[] g = GAMES[r * 2 + c];
                boolean selected = g[0].equals(game);
                LinearLayout cell = Ui.col(this);
                cell.setBackground(Ui.ripple(t.primary & 0xFFFFFF | 0x22000000,
                        Ui.roundStroke(selected ? t.primaryContainer : t.surfaceContainerHigh, Ui.dp(this, 16),
                                selected ? t.primary : (t.outlineVariant & 0xFFFFFF | 0x55000000), Ui.dp(this, selected ? 1.5f : 1))));
                cell.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
                cell.setClickable(true);
                cell.addView(Ui.tv(this, Lang.t(g[1]), 14, selected ? t.onPrimaryContainer : t.onSurface, 1));
                LinearLayout.LayoutParams tlp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                tlp.topMargin = Ui.dp(this, 2);
                cell.addView(Ui.tv(this, Lang.t(g[2]), 11, selected ? t.onPrimaryContainer : t.onSurfaceVariant, 0), tlp);
                cell.setOnClickListener(v -> {
                    game = g[0];
                    renderActionDetail();
                });
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                clp.leftMargin = c == 0 ? 0 : Ui.dp(this, 4);
                clp.rightMargin = c == 0 ? Ui.dp(this, 4) : 0;
                if (r == 1) clp.topMargin = Ui.dp(this, 8);
                row.addView(cell, clp);
            }
            launchDetail.addView(row);
        }
    }

    // ------------------------------------------------------------------ icon handling

    private void updateIconPreview() {
        int px = Ui.dp(this, 64);
        Bitmap src = iconBitmap != null ? iconBitmap : IconUtil.defaultIcon(192);
        Bitmap small = Bitmap.createScaledBitmap(src, px, px, true);
        iconPreview.setImageBitmap(IconUtil.rounded(small, Ui.dp(this, 15)));
        if (iconCaption != null) {
            iconCaption.setText(Lang.t(iconBitmap == null ? "editor_icon_default" : "editor_icon_custom"));
        }
    }

    private void pickFromApp() {
        AppPickerDialog.show(this, t, new AppPickerDialog.Listener() {
            @Override
            public void onPicked(String pkg, String label, String versionName, int versionCode, Bitmap icon) {
                if (icon != null) iconBitmap = icon;
                labelField.setText(label);
                packageField.setText(pkg);
                versionNameField.setText(versionName);
                versionCodeField.setText(String.valueOf(versionCode));
                updateIconPreview();
                updatePackageHint();
            }
        });
    }

    private void pickFromImage() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        try {
            startActivityForResult(i, REQ_IMAGE);
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == ApkInstall.REQ_UNINSTALL) {
            ApkInstall.onUninstallResult(this, resultCode);
            return;
        }
        if (requestCode == REQ_IMPORT_TEMPLATE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                byte[] raw = readAll(getContentResolver().openInputStream(data.getData()));
                TemplateIO.Template tp = TemplateIO.parse(new String(raw, "UTF-8"));
                applyTemplate(tp);
                Toast.makeText(this, Lang.t("editor_template_imported"), Toast.LENGTH_SHORT).show();
            } catch (Throwable e) {
                Toast.makeText(this, Lang.f("editor_template_fail", String.valueOf(e.getMessage())), Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (requestCode == REQ_IMAGE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                iconBitmap = decodeImage(data.getData());
                updateIconPreview();
            } catch (Throwable e) {
                Toast.makeText(this, String.valueOf(e.getMessage()), Toast.LENGTH_SHORT).show();
            }
        }
    }

    private Bitmap decodeImage(Uri uri) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        int sample = 1;
        while (bounds.outWidth / sample > 768 || bounds.outHeight / sample > 768) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap src;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            src = BitmapFactory.decodeStream(in, null, opts);
        }
        if (src == null) throw new Exception("decode failed");
        return IconUtil.scaleSquare(src, IconUtil.ICON_SIZE);
    }

    // ------------------------------------------------------------------ template import

    private void pickTemplate() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_IMPORT_TEMPLATE);
        } catch (Throwable ignored) {
        }
    }

    private void applyTemplate(TemplateIO.Template tp) {
        labelField.setText(tp.label);
        packageField.setText(tp.packageName);
        versionNameField.setText(tp.versionName);
        versionCodeField.setText(String.valueOf(tp.versionCode));
        action = tp.action;
        game = tp.game;
        noIcon = tp.noIcon;
        item.targetPackage = tp.targetPackage;
        item.targetActivity = tp.targetActivity;
        item.intentAction = tp.intentAction;
        item.data = tp.data;
        if (targetPkgField != null) {
            targetPkgField.setText(tp.targetPackage);
            targetActivityField.setText(tp.targetActivity);
            intentActionField.setText(tp.intentAction);
            dataField.setText(tp.data);
        }
        if (tp.icon != null) iconBitmap = tp.icon;
        if (noIconSwitch != null) noIconSwitch.setChecked(!noIcon);
        renderOptions();
        updateIconPreview();
        updatePackageHint();
    }

    private static byte[] readAll(InputStream in) throws Exception {
        if (in == null) throw new java.io.IOException("cannot open file");
        try (InputStream is = in) {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toByteArray();
        }
    }

    private void updatePackageHint() {
        if (packageHint == null || packageField == null) return;
        String pkg = packageField.getText().toString().trim();
        String msg = "";
        if (!pkg.isEmpty()) {
            if (pkg.equals(getPackageName())) {
                msg = Lang.t("editor_pkg_self");
            } else if (PKG_PATTERN.matcher(pkg).matches() && isInstalled(pkg)) {
                msg = Lang.t("editor_pkg_conflict");
            }
        }
        packageHint.setText(msg);
        packageHint.setVisibility(msg.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private boolean isInstalled(String pkg) {
        try {
            getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    // ------------------------------------------------------------------ submit

    private void submitInternal(boolean share) {
        if (building) return;
        shareMode = share;
        String label = labelField.getText().toString().trim();
        String pkg = packageField.getText().toString().trim();
        String vName = versionNameField.getText().toString().trim();
        String vCodeStr = versionCodeField.getText().toString().trim();

        if (label.isEmpty()) {
            toastKey("err_label");
            return;
        }
        if (!PKG_PATTERN.matcher(pkg).matches()) {
            toastKey("err_package");
            return;
        }
        if (pkg.equals(getPackageName())) {
            toastKey("err_pkg_self");
            return;
        }
        if (vName.isEmpty()) {
            toastKey("err_version_name");
            return;
        }
        int vCode;
        try {
            vCode = Integer.parseInt(vCodeStr);
            if (vCode <= 0) throw new NumberFormatException();
        } catch (Throwable e) {
            toastKey("err_version_code");
            return;
        }
        if ("activity".equals(action)) {
            String ta = targetActivityField == null ? "" : targetActivityField.getText().toString().trim();
            if (ta.isEmpty()) {
                toastKey("err_activity");
                return;
            }
        }

        item.label = label;
        item.packageName = pkg;
        item.versionName = vName;
        item.versionCode = Math.min(vCode, 2100000000);
        item.action = action;
        item.game = game;
        item.noIcon = noIcon;
        if (targetPkgField != null) {
            item.targetPackage = targetPkgField.getText().toString().trim();
            item.targetActivity = targetActivityField.getText().toString().trim();
            item.intentAction = intentActionField.getText().toString().trim();
            item.data = dataField.getText().toString().trim();
        } else {
            item.targetPackage = "";
            item.targetActivity = "";
            item.intentAction = "";
            item.data = "";
        }

        if (!SigningStore.has(this)) {
            new AlertDialog.Builder(this)
                    .setTitle(Lang.t("no_sign_title"))
                    .setMessage(Lang.t("no_sign_msg"))
                    .setPositiveButton(Lang.t("action_generate"), (d, w) -> generateKeyThenBuild())
                    .setNegativeButton(Lang.t("action_cancel"), null)
                    .show();
            return;
        }
        startBuild();
    }

    private void generateKeyThenBuild() {
        Toast.makeText(this, Lang.t("sign_generating"), Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                SigningStore.generate(getApplicationContext());
                runOnUiThread(() -> {
                    Toast.makeText(this, Lang.t("sign_ready"), Toast.LENGTH_SHORT).show();
                    startBuild();
                });
            } catch (Throwable e) {
                runOnUiThread(() -> Toast.makeText(this, Lang.f("err_build_failed", String.valueOf(e.getMessage())), Toast.LENGTH_LONG).show());
            }
        }, "keygen").start();
    }

    private void toastKey(String key) {
        Toast.makeText(this, Lang.t(key), Toast.LENGTH_SHORT).show();
    }

    private void setBuildingUi(boolean busy) {
        generateBtn.setEnabled(!busy);
        generateBtn.setText(Lang.t(busy ? "editor_generating" : "editor_generate"));
        if (shareBtn != null) {
            shareBtn.setEnabled(!busy);
            shareBtn.setAlpha(busy ? 0.5f : 1f);
        }
    }

    private void startBuild() {
        if (building) return;
        building = true;
        setBuildingUi(true);
        final android.content.Context appCtx = getApplicationContext();
        final DisguiseItem target = item;
        final Bitmap icon = iconBitmap;
        final boolean doShare = shareMode;
        new Thread(() -> {
            try {
                byte[] apk = DisguiseBuilder.build(appCtx, target, icon);
                AppStore st = AppStore.get(appCtx);
                if (icon != null) {
                    IconUtil.savePng(icon, st.iconFile(target.id));
                } else {
                    File old = st.iconFile(target.id);
                    if (old.exists()) old.delete();
                }
                File apkFile = st.apkFile(target.id);
                try (FileOutputStream out = new FileOutputStream(apkFile)) {
                    out.write(apk);
                }
                if (target.createdAt == 0) target.createdAt = System.currentTimeMillis();
                st.put(target);
                runOnUiThread(() -> {
                    building = false;
                    setBuildingUi(false);
                    if (doShare) {
                        ApkInstall.share(EditorActivity.this, apkFile, target.label);
                        finish();
                    } else {
                        Toast.makeText(this, Lang.t("build_done"), Toast.LENGTH_SHORT).show();
                        ApkInstall.installFlow(EditorActivity.this, target, apkFile, suspectedInstalled, () -> finish());
                    }
                });
            } catch (Throwable e) {
                runOnUiThread(() -> {
                    building = false;
                    setBuildingUi(false);
                    Toast.makeText(this, Lang.f("err_build_failed", String.valueOf(e.getMessage())), Toast.LENGTH_LONG).show();
                });
            }
        }, "apk-build").start();
    }

    @Override
    public void onBackPressed() {
        if (building) return; // keep the screen while packaging
        super.onBackPressed();
    }
}
