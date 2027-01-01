package com.oceancreation.disguiser.priv;

import android.content.Context;
import android.content.IntentSender;
import android.content.pm.PackageInstaller;
import android.os.RemoteException;

import java.io.OutputStream;

/**
 * UserService executed inside Dhizuku's device-owner process.
 *
 * The Dhizuku user-service environment is not a regular app process: registerReceiver()
 * and getContentResolver() do not work there. So this service only *submits*
 * PackageInstaller sessions using an IntentSender created by our own process; the status
 * broadcast is delivered to our app's {@link SessionResultReceiver}.
 */
public class DhizukuUserService extends IPrivService.Stub {

    private Context context;

    public DhizukuUserService(Context context) {
        this.context = context;
    }

    public DhizukuUserService() {
        // Older Dhizuku servers use the no-arg constructor; try to obtain a usable context.
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Object thread = at.getMethod("currentActivityThread").invoke(null);
            Object ctx = at.getMethod("getSystemContext").invoke(thread);
            if (ctx instanceof Context) context = (Context) ctx;
        } catch (Throwable ignored) {
        }
    }

    @Override
    public String install(final byte[] apk, String packageName, String token, IntentSender sender) throws RemoteException {
        Context ctx = context;
        if (ctx == null) return "ERR:no context";
        if (apk == null || apk.length == 0) return "ERR:empty apk";
        if (sender == null) return "ERR:no sender";
        final PackageInstaller.Session session;
        try {
            PackageInstaller installer = ctx.getPackageManager().getPackageInstaller();
            if (installer == null) return "ERR:no PackageInstaller";
            PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            int sessionId = installer.createSession(params);
            session = installer.openSession(sessionId);
        } catch (Throwable t) {
            return "ERR:create session " + t;
        }
        try {
            OutputStream out = session.openWrite("base.apk", 0, apk.length);
            try {
                out.write(apk);
                session.fsync(out);
            } finally {
                out.close();
            }
            session.commit(sender);
            return "SUBMITTED";
        } catch (Throwable t) {
            try {
                session.abandon();
            } catch (Throwable ignored) {
            }
            return "ERR:commit " + t;
        }
    }

    @Override
    public String uninstall(String packageName, String token, IntentSender sender) throws RemoteException {
        Context ctx = context;
        if (ctx == null) return "ERR:no context";
        if (packageName == null || packageName.isEmpty()) return "ERR:empty package";
        if (sender == null) return "ERR:no sender";
        try {
            PackageInstaller installer = ctx.getPackageManager().getPackageInstaller();
            if (installer == null) return "ERR:no PackageInstaller";
            installer.uninstall(packageName, sender);
            return "SUBMITTED";
        } catch (Throwable t) {
            return "ERR:" + t;
        }
    }
}
