package com.oceancreation.disguiser.util;

import android.content.Context;
import android.graphics.Bitmap;

import com.oceancreation.disguiser.engine.ApkAssembler;
import com.oceancreation.disguiser.engine.ZipBuilder;
import com.oceancreation.disguiser.store.DisguiseItem;
import com.oceancreation.disguiser.store.Lang;
import com.oceancreation.disguiser.store.SigningStore;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Builds a signed disguised APK from the embedded template, entry by entry. */
public final class DisguiseBuilder {

    /** Fully qualified launcher activity class inside every disguised APK. */
    public static final String TEMPLATE_MAIN_ACTIVITY = "com.oceancreation.disguise.template.MainActivity";

    private static byte[] templateCache;

    private DisguiseBuilder() {
    }

    public static synchronized byte[] template(Context c) throws Exception {
        if (templateCache == null) {
            try (InputStream in = c.getAssets().open("disguise_template.apk")) {
                ByteArrayOutputStream bos = new ByteArrayOutputStream(131072);
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                templateCache = bos.toByteArray();
            }
        }
        return templateCache;
    }

    /**
     * @param icon 192px icon bitmap, or null for the default icon
     */
    public static byte[] build(Context c, DisguiseItem item, Bitmap icon) throws Exception {
        byte[] template = template(c);
        List<ZipBuilder.Entry> entries = ZipBuilder.read(template);

        Map<String, byte[]> extra = new LinkedHashMap<>();

        JSONObject cfg = new JSONObject();
        cfg.put("action", item.action);
        cfg.put("game", item.game);
        cfg.put("lang", Lang.localeCode());
        cfg.put("targetPackage", item.targetPackage == null ? "" : item.targetPackage);
        cfg.put("targetActivity", item.targetActivity == null ? "" : item.targetActivity);
        cfg.put("intentAction", item.intentAction == null ? "" : item.intentAction);
        cfg.put("data", item.data == null ? "" : item.data);
        extra.put("assets/disguise_config.json", cfg.toString().getBytes("UTF-8"));

        Bitmap iconBmp = icon != null ? icon : IconUtil.defaultIcon(IconUtil.ICON_SIZE);
        byte[] png = IconUtil.toPng(iconBmp);
        for (ZipBuilder.Entry e : entries) {
            if (e.name.toLowerCase(Locale.ROOT).endsWith(".png")) extra.put(e.name, png);
        }

        ApkAssembler.PkgInfo info = new ApkAssembler.PkgInfo();
        info.packageName = item.packageName;
        info.versionName = item.versionName;
        info.versionCode = item.versionCode;
        info.label = item.label;
        info.noLauncherIcon = item.noIcon;

        KeyStore ks = SigningStore.load(c);
        String alias = SigningStore.alias(c);
        PrivateKey key = SigningStore.privateKey(ks, alias);
        PublicKey pub = SigningStore.publicKey(ks, alias);
        List<byte[]> chain = SigningStore.chainDer(ks, alias);

        return ApkAssembler.assemble(template, info, extra, key, pub, chain);
    }
}
