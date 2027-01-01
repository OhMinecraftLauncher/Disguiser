package com.oceancreation.disguiser.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

import com.oceancreation.disguiser.store.AppStore;
import com.oceancreation.disguiser.store.DisguiseItem;

import org.json.JSONObject;

import java.io.File;
import java.nio.file.Files;

/** Exports / imports app templates: everything needed to (re)create a disguised app, icon included. */
public final class TemplateIO {

    public static final String TYPE = "disguiser-template";

    private TemplateIO() {
    }

    /** All fields needed to add a disguised app, as filled into the editor. */
    public static final class Template {
        public String label = "";
        public String packageName = "";
        public String versionName = "1.0.0";
        public int versionCode = 1;
        public String action = "game";
        public String game = "tetris";
        public String targetPackage = "";
        public String targetActivity = "";
        public String intentAction = "";
        public String data = "";
        public boolean noIcon = false;
        public Bitmap icon = null;
    }

    public static String exportJson(Context c, DisguiseItem it) throws Exception {
        JSONObject o = new JSONObject();
        o.put("type", TYPE);
        o.put("version", 1);
        o.put("label", it.label == null ? "" : it.label);
        o.put("packageName", it.packageName == null ? "" : it.packageName);
        o.put("versionName", it.versionName == null ? "1.0.0" : it.versionName);
        o.put("versionCode", it.versionCode);
        o.put("action", it.action == null ? "game" : it.action);
        o.put("game", it.game == null ? "tetris" : it.game);
        o.put("targetPackage", it.targetPackage == null ? "" : it.targetPackage);
        o.put("targetActivity", it.targetActivity == null ? "" : it.targetActivity);
        o.put("intentAction", it.intentAction == null ? "" : it.intentAction);
        o.put("data", it.data == null ? "" : it.data);
        o.put("noIcon", it.noIcon);
        File iconFile = AppStore.get(c).iconFile(it.id);
        if (iconFile.exists()) {
            byte[] png = Files.readAllBytes(iconFile.toPath());
            o.put("icon", Base64.encodeToString(png, Base64.NO_WRAP));
        }
        return o.toString(2);
    }

    public static String suggestedFileName(DisguiseItem it) {
        String base = it.label == null ? "" : it.label.trim().replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        if (base.isEmpty()) base = it.packageName == null ? "" : it.packageName;
        if (base.isEmpty()) base = "template";
        if (base.length() > 40) base = base.substring(0, 40);
        return base + ".disguiser.json";
    }

    public static Template parse(String json) throws Exception {
        JSONObject o = new JSONObject(json);
        if (!TYPE.equals(o.optString("type"))) throw new Exception("not a Disguiser template");
        Template t = new Template();
        t.label = o.optString("label", "");
        t.packageName = o.optString("packageName", "");
        t.versionName = o.optString("versionName", "1.0.0");
        t.versionCode = o.optInt("versionCode", 1);
        t.action = o.optString("action", "game");
        if (!"none".equals(t.action) && !"activity".equals(t.action) && !"game".equals(t.action)) t.action = "game";
        t.game = o.optString("game", "tetris");
        t.targetPackage = o.optString("targetPackage", "");
        t.targetActivity = o.optString("targetActivity", "");
        t.intentAction = o.optString("intentAction", "");
        t.data = o.optString("data", "");
        t.noIcon = o.optBoolean("noIcon", false);
        String icon = o.optString("icon", "");
        if (!icon.isEmpty()) {
            try {
                byte[] png = Base64.decode(icon, Base64.DEFAULT);
                Bitmap bmp = BitmapFactory.decodeByteArray(png, 0, png.length);
                if (bmp != null) t.icon = IconUtil.scaleSquare(bmp, IconUtil.ICON_SIZE);
            } catch (Throwable ignored) {
            }
        }
        return t;
    }
}
