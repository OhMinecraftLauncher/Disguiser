package com.oceancreation.disguise.template;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

/**
 * Launcher entry of a disguised app. Reads its embedded configuration and performs
 * the configured launch behavior.
 */
public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        DisguiseConfig cfg = DisguiseConfig.load(this);

        if ("game".equals(cfg.action)) {
            Intent i = new Intent(this, GameActivity.class);
            i.putExtra("game", cfg.game);
            i.putExtra("lang", cfg.lang);
            startActivity(i);
            finish();
            return;
        }

        if ("activity".equals(cfg.action)) {
            boolean started = false;
            try {
                String pkg = cfg.targetPackage == null ? "" : cfg.targetPackage.trim();
                if (pkg.isEmpty()) pkg = getPackageName();
                String cls = cfg.targetActivity == null ? "" : cfg.targetActivity.trim();
                if (cls.startsWith(".")) {
                    cls = pkg + cls;
                } else if (!cls.isEmpty() && !cls.contains(".")) {
                    cls = pkg + "." + cls;
                }
                if (!cls.isEmpty()) {
                    Intent i = new Intent();
                    i.setClassName(pkg, cls);
                    if (!cfg.intentAction.isEmpty()) i.setAction(cfg.intentAction);
                    if (!cfg.data.isEmpty()) i.setData(Uri.parse(cfg.data));
                    startActivity(i);
                    started = true;
                }
            } catch (Throwable ignored) {
            }
            if (started) {
                finish();
                return;
            }
            // Fall through to the quiet blank screen when the target cannot be opened.
        }

        showBlank();
    }

    private void showBlank() {
        View v = new View(this);
        v.setBackgroundColor(Color.BLACK);
        v.setKeepScreenOn(true);
        setContentView(v);
    }
}
