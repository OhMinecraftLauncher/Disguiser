package com.oceancreation.disguiser.store;

import org.json.JSONException;
import org.json.JSONObject;

/** One disguised app the user has configured. */
public class DisguiseItem {

    public String id;
    public String label = "";
    public String packageName = "";
    public String versionName = "1.0.0";
    public int versionCode = 1;
    public String action = "game"; // none | activity | game
    public String game = "tetris"; // tetris | g2048 | snake | mines
    public String targetPackage = "";
    public String targetActivity = "";
    public String intentAction = "";
    public String data = "";
    public boolean noIcon = false;
    public boolean installed = false;
    public long createdAt;

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("label", label);
            o.put("packageName", packageName);
            o.put("versionName", versionName);
            o.put("versionCode", versionCode);
            o.put("action", action);
            o.put("game", game);
            o.put("targetPackage", targetPackage);
            o.put("targetActivity", targetActivity);
            o.put("intentAction", intentAction);
            o.put("data", data);
            o.put("noIcon", noIcon);
            o.put("installed", installed);
            o.put("createdAt", createdAt);
        } catch (JSONException ignored) {
        }
        return o;
    }

    public static DisguiseItem fromJson(JSONObject o) {
        DisguiseItem it = new DisguiseItem();
        it.id = o.optString("id", "");
        it.label = o.optString("label", "");
        it.packageName = o.optString("packageName", "");
        it.versionName = o.optString("versionName", "1.0");
        it.versionCode = o.optInt("versionCode", 1);
        it.action = o.optString("action", "game");
        it.game = o.optString("game", "tetris");
        it.targetPackage = o.optString("targetPackage", "");
        it.targetActivity = o.optString("targetActivity", "");
        it.intentAction = o.optString("intentAction", "");
        it.data = o.optString("data", "");
        it.noIcon = o.optBoolean("noIcon", false);
        it.installed = o.optBoolean("installed", false);
        it.createdAt = o.optLong("createdAt", 0);
        return it;
    }

    public boolean isGame() {
        return "game".equals(action);
    }

    public boolean isActivity() {
        return "activity".equals(action);
    }
}
