package com.oceancreation.disguise.template;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * Launch configuration written into assets/disguise_config.json at build time by Disguiser.
 */
final class DisguiseConfig {

    String action = "game"; // "none" | "activity" | "game"
    String game = "tetris"; // "tetris" | "g2048" | "snake" | "mines"
    String lang = "zh";     // "zh" | "en"
    String targetPackage = "";
    String targetActivity = "";
    String intentAction = "";
    String data = "";

    static DisguiseConfig load(Context context) {
        DisguiseConfig c = new DisguiseConfig();
        try (InputStream in = context.getAssets().open("disguise_config.json")) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            JSONObject o = new JSONObject(new String(bos.toByteArray(), "UTF-8"));
            c.action = o.optString("action", c.action);
            c.game = o.optString("game", c.game);
            c.lang = o.optString("lang", c.lang);
            c.targetPackage = o.optString("targetPackage", "");
            c.targetActivity = o.optString("targetActivity", "");
            c.intentAction = o.optString("intentAction", "");
            c.data = o.optString("data", "");
        } catch (Throwable ignored) {
        }
        return c;
    }
}
