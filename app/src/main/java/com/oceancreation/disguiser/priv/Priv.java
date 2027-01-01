package com.oceancreation.disguiser.priv;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.IBinder;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Privileged backends for silent install / uninstall: Shizuku, Dhizuku and root (su).
 * Priority order is fixed: Shizuku &gt; Dhizuku &gt; Root; each can be toggled in settings.
 * Every backend ultimately runs the system {@code pm} command with elevated identity:
 * Shizuku and Dhizuku spawn a remote process (shell / device-owner identity), root uses su.
 */
public final class Priv {

    public enum Kind {
        SHIZUKU("shizuku", "Shizuku"),
        DHIZUKU("dhizuku", "Dhizuku"),
        ROOT("root", "Root");

        public final String id;
        public final String label;

        Kind(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    public static final int STATE_READY = 0;
    public static final int STATE_NEED_PERMISSION = 1;
    public static final int STATE_UNAVAILABLE = 2;

    public static final int REQ_SHIZUKU_PERMISSION = 4101;

    public static final class ExecResult {
        public final int exitCode;
        public final String output;
        public final boolean timedOut;

        public ExecResult(int exitCode, String output, boolean timedOut) {
            this.exitCode = exitCode;
            this.output = output == null ? "" : output;
            this.timedOut = timedOut;
        }

        public boolean ok() {
            return !timedOut && exitCode == 0 && output.contains("Success");
        }
    }

    private Priv() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("disguiser", Context.MODE_PRIVATE);
    }

    public static boolean enabled(Context c, Kind k) {
        return prefs(c).getBoolean("priv_" + k.id, true);
    }

    public static void setEnabled(Context c, Kind k, boolean on) {
        prefs(c).edit().putBoolean("priv_" + k.id, on).apply();
    }

    public static Kind[] order() {
        return new Kind[]{Kind.SHIZUKU, Kind.DHIZUKU, Kind.ROOT};
    }

    /** First enabled backend that is ready to use, or null. */
    public static Kind pick(Context c) {
        for (Kind k : order()) {
            if (enabled(c, k) && state(c, k) == STATE_READY) return k;
        }
        return null;
    }

    public static int state(Context c, Kind k) {
        try {
            switch (k) {
                case SHIZUKU: {
                    if (!rikka.shizuku.Shizuku.pingBinder()) return STATE_UNAVAILABLE;
                    return rikka.shizuku.Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
                            ? STATE_READY : STATE_NEED_PERMISSION;
                }
                case DHIZUKU: {
                    com.rosan.dhizuku.api.Dhizuku.init(c.getApplicationContext());
                    if (!com.rosan.dhizuku.api.Dhizuku.isAvailable()) return STATE_UNAVAILABLE;
                    return com.rosan.dhizuku.api.Dhizuku.isPermissionGranted()
                            ? STATE_READY : STATE_NEED_PERMISSION;
                }
                case ROOT:
                default:
                    return suExists() ? STATE_READY : STATE_UNAVAILABLE;
            }
        } catch (Throwable t) {
            return STATE_UNAVAILABLE;
        }
    }

    public static void requestPermission(Activity a, Kind k) {
        try {
            if (k == Kind.SHIZUKU) {
                rikka.shizuku.Shizuku.requestPermission(REQ_SHIZUKU_PERMISSION);
            } else if (k == Kind.DHIZUKU) {
                com.rosan.dhizuku.api.Dhizuku.init(a.getApplicationContext());
                com.rosan.dhizuku.api.Dhizuku.requestPermission(new com.rosan.dhizuku.api.DhizukuRequestPermissionListener() {
                    @Override
                    public void onRequestPermission(int grantResult) throws android.os.RemoteException {
                    }
                });
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean suExists() {
        List<String> dirs = new ArrayList<>();
        String path = System.getenv("PATH");
        if (path != null) {
            for (String p : path.split(":")) if (!p.isEmpty()) dirs.add(p);
        }
        String[] extra = {"/sbin", "/system/bin", "/system/xbin", "/su/bin", "/debug_ramdisk", "/data/adb/magisk"};
        for (String e : extra) dirs.add(e);
        for (String d : dirs) {
            try {
                File f = new File(d, "su");
                if (f.exists() && f.canExecute()) return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ exec

    /** Runs a shell script with the given backend's identity. */
    public static ExecResult run(Context c, Kind k, String script, byte[] stdin, long timeoutMs) {
        Process p;
        try {
            if (k == Kind.SHIZUKU) {
                p = shizukuProcess(new String[]{"sh", "-c", script});
            } else if (k == Kind.DHIZUKU) {
                return new ExecResult(-1, "ERR: Dhizuku uses PackageInstaller sessions", false);
            } else {
                p = Runtime.getRuntime().exec(new String[]{"su", "-c", script});
            }
        } catch (Throwable t) {
            return new ExecResult(-1, "error: " + t, false);
        }
        return await(p, stdin, timeoutMs);
    }

    /** Shizuku#newProcess is private in 13.1.5 (deprecated upstream); invoke it reflectively. */
    private static Process shizukuProcess(String[] cmd) throws Exception {
        java.lang.reflect.Method m = rikka.shizuku.Shizuku.class.getDeclaredMethod(
                "newProcess", String[].class, String[].class, String.class);
        m.setAccessible(true);
        return (Process) m.invoke(null, cmd, null, null);
    }

    private static ExecResult await(Process p, byte[] stdin, long timeoutMs) {
        if (stdin != null) {
            Thread writer = new Thread(() -> {
                try (OutputStream os = p.getOutputStream()) {
                    os.write(stdin);
                    os.flush();
                } catch (Throwable ignored) {
                }
            }, "priv-stdin");
            writer.setDaemon(true);
            writer.start();
        }
        final ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
        final ByteArrayOutputStream errBuf = new ByteArrayOutputStream();
        Thread outReader = drain(p.getInputStream(), outBuf);
        Thread errReader = drain(p.getErrorStream(), errBuf);
        outReader.start();
        errReader.start();

        boolean finished;
        try {
            finished = p.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (Throwable t) {
            finished = false;
        }
        if (!finished) {
            try {
                p.destroy();
            } catch (Throwable ignored) {
            }
        }
        try {
            outReader.join(800);
            errReader.join(800);
        } catch (Throwable ignored) {
        }
        int exit = -1;
        try {
            exit = p.exitValue();
        } catch (Throwable ignored) {
        }
        String text = new String(outBuf.toByteArray(), StandardCharsets.UTF_8)
                + new String(errBuf.toByteArray(), StandardCharsets.UTF_8);
        return new ExecResult(exit, text, !finished);
    }

    private static Thread drain(final InputStream in, final ByteArrayOutputStream sink) {
        Thread t = new Thread(() -> {
            try (InputStream is = in) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = is.read(buf)) > 0) sink.write(buf, 0, n);
            } catch (Throwable ignored) {
            }
        }, "priv-drain");
        t.setDaemon(true);
        return t;
    }

    // ------------------------------------------------------------------ Dhizuku user service

    private static volatile IPrivService dhizukuService;
    private static ServiceConnection dhizukuConn;
    private static final Object DHIZUKU_LOCK = new Object();

    /** Binds (once) to our UserService running inside the Dhizuku device-owner process. Never call on main thread. */
    private static IPrivService dhizukuService(Context c, long timeoutMs) {
        IPrivService s = dhizukuService;
        if (s != null) {
            try {
                if (s.asBinder().pingBinder()) return s;
            } catch (Throwable ignored) {
            }
            dhizukuService = null;
        }
        synchronized (DHIZUKU_LOCK) {
            s = dhizukuService;
            if (s != null) return s;
            try {
                Context app = c.getApplicationContext();
                com.rosan.dhizuku.api.Dhizuku.init(app);
                if (!com.rosan.dhizuku.api.Dhizuku.isAvailable()
                        || !com.rosan.dhizuku.api.Dhizuku.isPermissionGranted()) return null;
                final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
                final IBinder[] binder = new IBinder[1];
                ServiceConnection conn = new ServiceConnection() {
                    @Override
                    public void onServiceConnected(ComponentName name, IBinder service) {
                        binder[0] = service;
                        latch.countDown();
                    }

                    @Override
                    public void onServiceDisconnected(ComponentName name) {
                    }
                };
                com.rosan.dhizuku.api.DhizukuUserServiceArgs args = new com.rosan.dhizuku.api.DhizukuUserServiceArgs(
                        new ComponentName(app, DhizukuUserService.class));
                if (!com.rosan.dhizuku.api.Dhizuku.bindUserService(args, conn)) return null;
                if (!latch.await(timeoutMs, TimeUnit.MILLISECONDS) || binder[0] == null) {
                    try {
                        com.rosan.dhizuku.api.Dhizuku.unbindUserService(conn);
                    } catch (Throwable ignored) {
                    }
                    return null;
                }
                IPrivService svc = IPrivService.Stub.asInterface(binder[0]);
                dhizukuConn = conn;
                dhizukuService = svc;
                return svc;
            } catch (Throwable t) {
                return null;
            }
        }
    }

    private static ExecResult sessionToResult(SessionResult.Result res) {
        if (res.success()) return new ExecResult(0, "Success", false);
        if (res.timedOut) {
            return new ExecResult(-1, "ERR: timeout" + (res.pendingUserAction ? " (waiting for user action)" : ""), true);
        }
        return new ExecResult(1, "Failure [ERR:" + res.status
                + (res.message.isEmpty() ? "" : " " + res.message) + "]", false);
    }

    private static ExecResult dhizukuInstall(Context c, byte[] apk, String pkg) {
        IPrivService svc = dhizukuService(c, 15000);
        if (svc == null) return new ExecResult(-1, "ERR: Dhizuku user service unavailable", false);
        Context app = c.getApplicationContext();
        String token = SessionResult.newToken();
        SessionResult.register(token);
        try {
            android.app.PendingIntent pi = SessionResult.createPendingIntent(app, token);
            String r = svc.install(apk, pkg == null ? "" : pkg, token, pi.getIntentSender());
            if (!"SUBMITTED".equals(r)) return new ExecResult(1, "Failure [" + (r == null ? "null" : r) + "]", false);
            return sessionToResult(SessionResult.await(token, 60000, 180000));
        } catch (Throwable t) {
            dhizukuService = null;
            return new ExecResult(-1, "ERR: " + t, false);
        } finally {
            SessionResult.unregister(token);
        }
    }

    private static ExecResult dhizukuUninstall(Context c, String pkg) {
        IPrivService svc = dhizukuService(c, 15000);
        if (svc == null) return new ExecResult(-1, "ERR: Dhizuku user service unavailable", false);
        Context app = c.getApplicationContext();
        String token = SessionResult.newToken();
        SessionResult.register(token);
        try {
            android.app.PendingIntent pi = SessionResult.createPendingIntent(app, token);
            String r = svc.uninstall(pkg, token, pi.getIntentSender());
            if (!"SUBMITTED".equals(r)) return new ExecResult(1, "Failure [" + (r == null ? "null" : r) + "]", false);
            return sessionToResult(SessionResult.await(token, 60000, 180000));
        } catch (Throwable t) {
            dhizukuService = null;
            return new ExecResult(-1, "ERR: " + t, false);
        } finally {
            SessionResult.unregister(token);
        }
    }

    public static ExecResult pmInstall(Context c, Kind k, byte[] apk, String pkg, long timeoutMs) {
        if (k == Kind.DHIZUKU) return dhizukuInstall(c, apk, pkg);
        String script = "pm install -r -d -S " + apk.length;
        return run(c, k, script, apk, timeoutMs);
    }

    public static ExecResult pmUninstall(Context c, Kind k, String pkg, long timeoutMs) {
        if (k == Kind.DHIZUKU) return dhizukuUninstall(c, pkg);
        String script = "pm uninstall " + pkg;
        return run(c, k, script, null, timeoutMs);
    }

    public static boolean looksLikeSignatureMismatch(String output) {
        if (output == null) return false;
        String s = output.toUpperCase();
        return s.contains("INSTALL_FAILED_UPDATE_INCOMPATIBLE")
                || s.contains("INSTALL_FAILED_INCONSISTENT_CERTIFICATES")
                || (s.contains("SIGNATURE") && (s.contains("INCONSISTENT") || s.contains("MISMATCH")));
    }

    public static boolean looksLikeNotInstalled(String output) {
        if (output == null) return false;
        String s = output.toUpperCase();
        return s.contains("DELETE_FAILED_NOT_INSTALLED")
                || s.contains("UNKNOWN PACKAGE")
                || s.contains("NOT INSTALLED")
                || s.contains("DOES NOT EXIST");
    }
}
