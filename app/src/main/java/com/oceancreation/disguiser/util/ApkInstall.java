package com.oceancreation.disguiser.util;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import com.oceancreation.disguiser.priv.Priv;
import com.oceancreation.disguiser.store.DisguiseItem;
import com.oceancreation.disguiser.store.Lang;
import com.oceancreation.disguiser.store.SigningStore;
import com.oceancreation.disguiser.ui.ApkProvider;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Install / uninstall flows for generated APKs.
 *
 * Order of preference for privileged work: Shizuku &gt; Dhizuku &gt; Root &gt; system installer.
 * A same-package app only has to be uninstalled when its signing key differs from the
 * active Disguiser signing key.
 */
public final class ApkInstall {

    public static final int REQ_UNINSTALL = 301;

    private static Pending pending;

    private static final class Pending {
        File apk;
        String pkg;
        Runnable onLaunched;
    }

    private ApkInstall() {
    }

    // ------------------------------------------------------------------ permission & helpers

    /** Returns true when the app may open the installer; otherwise sends the user to the toggle. */
    public static boolean ensurePermission(Activity a) {
        if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(a, Lang.t("manage_need_install_permission"), Toast.LENGTH_LONG).show();
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + a.getPackageName()));
                a.startActivity(i);
            } catch (Throwable ignored) {
            }
            return false;
        }
        return true;
    }

    public static boolean isInstalled(Context c, String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        try {
            c.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    private static String shorten(String s) {
        if (s == null) return "";
        String t = s.replace('\n', ' ').replace('\r', ' ').trim();
        return t.length() > 160 ? t.substring(0, 160) + "…" : t;
    }

    // ------------------------------------------------------------------ signature comparison

    /** True when the installed package is signed with the same key as the current Disguiser key. */
    public static boolean sameSignature(Context c, String pkg) {
        try {
            byte[] ours = SigningStore.publicKeyDigest(c);
            if (ours == null) return false;
            List<byte[]> theirs = installedKeyDigests(c.getPackageManager(), pkg);
            for (byte[] t : theirs) if (Arrays.equals(t, ours)) return true;
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    private static List<byte[]> installedKeyDigests(PackageManager pm, String pkg) {
        List<byte[]> out = new ArrayList<>();
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES);
                SigningInfo si = pi.signingInfo;
                Signature[] sigs = null;
                if (si != null) {
                    sigs = si.hasMultipleSigners() ? si.getApkContentsSigners() : si.getSigningCertificateHistory();
                }
                addDigests(out, sigs);
            } else {
                PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES);
                addDigests(out, pi.signatures);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static void addDigests(List<byte[]> out, Signature[] sigs) {
        if (sigs == null) return;
        for (Signature s : sigs) {
            try {
                CertificateFactory cf = CertificateFactory.getInstance("X.509");
                Certificate cert = cf.generateCertificate(new ByteArrayInputStream(s.toByteArray()));
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                out.add(md.digest(cert.getPublicKey().getEncoded()));
            } catch (Throwable ignored) {
            }
        }
    }

    // ------------------------------------------------------------------ plain installer

    public static boolean install(Activity a, File apk) {
        if (apk == null || !apk.exists()) {
            Toast.makeText(a, Lang.t("manage_apk_missing"), Toast.LENGTH_SHORT).show();
            return false;
        }
        if (!ensurePermission(a)) return false;
        try {
            Uri uri = ApkProvider.uriFor(apk.getName());
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(i);
            Toast.makeText(a, Lang.t("manage_installer_open"), Toast.LENGTH_SHORT).show();
            return true;
        } catch (Throwable e) {
            Toast.makeText(a, "installer error: " + e.getMessage(), Toast.LENGTH_LONG).show();
            return false;
        }
    }

    private static void startSystemUninstaller(Activity a, String pkg) {
        try {
            Intent i = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg));
            a.startActivityForResult(i, REQ_UNINSTALL);
        } catch (Throwable e) {
            Toast.makeText(a, String.valueOf(e.getMessage()), Toast.LENGTH_LONG).show();
        }
    }

    // ------------------------------------------------------------------ install flow

    /**
     * Full install flow.
     *
     * @param suspectedInstalled package names that may already be installed even when package
     *                           visibility filtering hides them (previously generated disguised apps)
     * @param onLaunched         run after the system installer has been launched (may be null)
     */
    public static void installFlow(Activity a, DisguiseItem item, File apk, Set<String> suspectedInstalled, Runnable onLaunched) {
        if (apk == null || !apk.exists()) {
            Toast.makeText(a, Lang.t("manage_apk_missing"), Toast.LENGTH_SHORT).show();
            return;
        }
        String pkg = item.packageName;
        boolean visible = isInstalled(a, pkg);
        if (visible && !sameSignature(a, pkg)) {
            promptUninstall(a, item.label, pkg, apk, onLaunched);
            return;
        }
        startInstall(a, item.label, pkg, apk, onLaunched, false);
    }

    private static void promptUninstall(Activity a, String label, String pkg, File apk, Runnable onLaunched) {
        new AlertDialog.Builder(a)
                .setTitle(Lang.t("conflict_title"))
                .setMessage(Lang.f("conflict_msg", label, pkg))
                .setPositiveButton(Lang.t("conflict_uninstall"), (d, w) -> attemptUninstallThenInstall(a, pkg, apk, onLaunched))
                .setNegativeButton(Lang.t("action_cancel"), null)
                .show();
    }

    private static void attemptUninstallThenInstall(Activity a, String pkg, File apk, Runnable onLaunched) {
        final Context app = a.getApplicationContext();
        final Priv.Kind kind = Priv.pick(app);
        if (kind == null) {
            suspendForSystemUninstaller(a, pkg, apk, onLaunched);
            return;
        }
        Toast.makeText(a, Lang.f("priv_working", kind.label), Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            final Priv.ExecResult r = Priv.pmUninstall(app, kind, pkg, 60000);
            a.runOnUiThread(() -> {
                if (r.ok() || Priv.looksLikeNotInstalled(r.output) || !isInstalled(a, pkg)) {
                    Toast.makeText(a, Lang.f("priv_uninstall_ok", kind.label), Toast.LENGTH_SHORT).show();
                    startInstall(a, pkg, pkg, apk, onLaunched, true);
                } else {
                    Toast.makeText(a, Lang.f("priv_uninstall_fail", kind.label, shorten(r.output)), Toast.LENGTH_LONG).show();
                    suspendForSystemUninstaller(a, pkg, apk, onLaunched);
                }
            });
        }, "priv-uninstall").start();
    }

    private static void suspendForSystemUninstaller(Activity a, String pkg, File apk, Runnable onLaunched) {
        Pending p = new Pending();
        p.apk = apk;
        p.pkg = pkg;
        p.onLaunched = onLaunched;
        pending = p;
        startSystemUninstaller(a, pkg);
    }

    private static void startInstall(Activity a, String label, String pkg, File apk, Runnable onLaunched, boolean retriedMismatch) {
        final Context app = a.getApplicationContext();
        final Priv.Kind kind = Priv.pick(app);
        if (kind == null) {
            install(a, apk);
            if (onLaunched != null) onLaunched.run();
            return;
        }
        Toast.makeText(a, Lang.f("priv_working", kind.label), Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            byte[] bytes = null;
            try {
                bytes = Files.readAllBytes(apk.toPath());
            } catch (Throwable ignored) {
            }
            final Priv.ExecResult r = bytes == null
                    ? new Priv.ExecResult(-1, "cannot read apk", false)
                    : Priv.pmInstall(app, kind, bytes, pkg, 90000);
            a.runOnUiThread(() -> {
                if (r.ok()) {
                    Toast.makeText(a, Lang.f("priv_install_ok", kind.label), Toast.LENGTH_SHORT).show();
                    if (onLaunched != null) onLaunched.run();
                    return;
                }
                if (!retriedMismatch && Priv.looksLikeSignatureMismatch(r.output)) {
                    promptUninstall(a, label, pkg, apk, onLaunched);
                    return;
                }
                Toast.makeText(a, Lang.f("priv_install_fail", kind.label, shorten(r.output)), Toast.LENGTH_LONG).show();
                install(a, apk);
                if (onLaunched != null) onLaunched.run();
            });
        }, "priv-install").start();
    }

    /** Call from Activity.onActivityResult for {@link #REQ_UNINSTALL}. */
    public static void onUninstallResult(Activity a, int resultCode) {
        Pending p = pending;
        pending = null;
        if (p == null) return;
        boolean uninstalled = resultCode == Activity.RESULT_OK || !isInstalled(a, p.pkg);
        if (!uninstalled) {
            Toast.makeText(a, Lang.t("conflict_still_there"), Toast.LENGTH_SHORT).show();
            return;
        }
        startInstall(a, p.pkg, p.pkg, p.apk, p.onLaunched, true);
    }

    // ------------------------------------------------------------------ plain uninstall flow

    /** Uninstalls an installed app: privileged backend when available, system uninstaller otherwise. */
    public static void uninstallFlow(Activity a, String pkg, Runnable onDone) {
        if (pkg == null || pkg.isEmpty()) return;
        final Context app = a.getApplicationContext();
        final Priv.Kind kind = Priv.pick(app);
        if (kind == null) {
            startSystemUninstaller(a, pkg);
            return;
        }
        Toast.makeText(a, Lang.f("priv_working", kind.label), Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            final Priv.ExecResult r = Priv.pmUninstall(app, kind, pkg, 60000);
            a.runOnUiThread(() -> {
                if (r.ok()) {
                    Toast.makeText(a, Lang.f("priv_uninstall_ok", kind.label), Toast.LENGTH_SHORT).show();
                    if (onDone != null) onDone.run();
                } else if (Priv.looksLikeNotInstalled(r.output) || !isInstalled(a, pkg)) {
                    Toast.makeText(a, Lang.t("manage_uninstall_not_installed"), Toast.LENGTH_SHORT).show();
                    if (onDone != null) onDone.run();
                } else {
                    Toast.makeText(a, Lang.f("priv_uninstall_fail", kind.label, shorten(r.output)), Toast.LENGTH_LONG).show();
                    startSystemUninstaller(a, pkg);
                }
            });
        }, "priv-uninstall").start();
    }

    // ------------------------------------------------------------------ share

    public static void share(Activity a, File apk, String label) {
        if (apk == null || !apk.exists()) {
            Toast.makeText(a, Lang.t("manage_apk_missing"), Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Uri uri = ApkProvider.uriFor(apk.getName());
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("application/vnd.android.package-archive");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.putExtra(Intent.EXTRA_SUBJECT, label == null ? "" : label);
            i.setClipData(android.content.ClipData.newRawUri(label == null ? "apk" : label, uri));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(Intent.createChooser(i, Lang.t("manage_share")));
        } catch (Throwable e) {
            Toast.makeText(a, String.valueOf(e.getMessage()), Toast.LENGTH_LONG).show();
        }
    }
}
