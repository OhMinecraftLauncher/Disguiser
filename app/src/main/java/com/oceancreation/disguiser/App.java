package com.oceancreation.disguiser;

import android.app.Application;

import com.oceancreation.disguiser.store.AppStore;
import com.oceancreation.disguiser.store.Lang;

public class App extends Application {

    // Shizuku delivers permission results through a process-wide listener; keep a strong reference.
    private static final rikka.shizuku.Shizuku.OnRequestPermissionResultListener SHIZUKU_PERMISSION_LISTENER =
            (requestCode, grantResult) -> {
            };

    @Override
    public void onCreate() {
        super.onCreate();
        Lang.init(this);
        AppStore.get(this);
        try {
            rikka.shizuku.Shizuku.addRequestPermissionResultListener(SHIZUKU_PERMISSION_LISTENER);
        } catch (Throwable ignored) {
        }
        try {
            com.rosan.dhizuku.api.Dhizuku.init(this);
        } catch (Throwable ignored) {
        }
    }
}
