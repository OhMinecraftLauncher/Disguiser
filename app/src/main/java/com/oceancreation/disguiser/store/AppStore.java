package com.oceancreation.disguiser.store;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;

import com.oceancreation.disguiser.util.IconUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Persistent list of disguised apps plus the generated artifacts on disk.
 * Records are reconciled with the packages really installed on the device
 * (disguised APKs carry a marker receiver with {@link #MARKER_ACTION}).
 */
public final class AppStore {

    /** Broadcast action declared by the marker receiver inside every disguised APK. */
    public static final String MARKER_ACTION = "com.oceancreation.disguiser.MARKER";

    private static AppStore instance;

    private final File filesDir;
    private final List<DisguiseItem> items = new ArrayList<>();

    private AppStore(Context c) {
        filesDir = c.getApplicationContext().getFilesDir();
        new File(filesDir, "apks").mkdirs();
        new File(filesDir, "icons").mkdirs();
        load();
    }

    public static synchronized AppStore get(Context c) {
        if (instance == null) instance = new AppStore(c);
        return instance;
    }

    private File indexFile() {
        return new File(filesDir, "disguised.json");
    }

    private void load() {
        items.clear();
        try {
            File f = indexFile();
            if (!f.exists()) return;
            String s = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            JSONArray arr = new JSONArray(s);
            for (int i = 0; i < arr.length(); i++) {
                items.add(DisguiseItem.fromJson(arr.getJSONObject(i)));
            }
        } catch (Throwable ignored) {
        }
    }

    private void save() {
        try {
            JSONArray arr = new JSONArray();
            for (DisguiseItem it : items) arr.put(it.toJson());
            File tmp = new File(filesDir, "disguised.json.tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
            }
            File idx = indexFile();
            if (idx.exists()) idx.delete();
            tmp.renameTo(idx);
        } catch (Throwable ignored) {
        }
    }

    public synchronized List<DisguiseItem> all() {
        return Collections.unmodifiableList(new ArrayList<>(items));
    }

    /** Only entries whose markers are actually installed on the device. */
    public synchronized List<DisguiseItem> installed() {
        List<DisguiseItem> out = new ArrayList<>();
        for (DisguiseItem it : items) if (it.installed) out.add(it);
        return out;
    }

    public synchronized int installedCount() {
        int n = 0;
        for (DisguiseItem it : items) if (it.installed) n++;
        return n;
    }

    public synchronized DisguiseItem find(String id) {
        for (DisguiseItem it : items) if (it.id != null && it.id.equals(id)) return it;
        return null;
    }

    public synchronized void put(DisguiseItem item) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).id != null && items.get(i).id.equals(item.id)) {
                items.set(i, item);
                save();
                return;
            }
        }
        items.add(0, item);
        save();
    }

    public synchronized void remove(String id) {
        DisguiseItem it = find(id);
        if (it == null) return;
        items.remove(it);
        save();
        deleteFiles(id);
    }

    private void deleteFiles(String id) {
        File apk = apkFile(id);
        if (apk.exists()) apk.delete();
        File icon = iconFile(id);
        if (icon.exists()) icon.delete();
    }

    public File apkFile(String id) {
        return new File(new File(filesDir, "apks"), id + ".apk");
    }

    public File iconFile(String id) {
        return new File(new File(filesDir, "icons"), id + ".png");
    }

    /**
     * Reconciles records with the packages that are really installed on the device:
     * queries PackageManager for the marker receiver action. Records without an installed
     * marker are dropped (with their files); installed marker packages without a record
     * get a synthesized one. Heavy (PackageManager + icon rendering): call off the UI thread.
     *
     * @return true when anything changed
     */
    public synchronized boolean syncWithDevice(Context c) {
        boolean changed = false;
        PackageManager pm = c.getPackageManager();
        List<ResolveInfo> found;
        try {
            found = pm.queryBroadcastReceivers(new Intent(MARKER_ACTION), 0);
        } catch (Throwable t) {
            return false;
        }
        Map<String, ResolveInfo> installedByPkg = new LinkedHashMap<>();
        if (found != null) {
            for (ResolveInfo ri : found) {
                if (ri == null || ri.activityInfo == null) continue;
                String pkg = ri.activityInfo.packageName;
                if (pkg != null && !installedByPkg.containsKey(pkg)) installedByPkg.put(pkg, ri);
            }
        }

        // 1. reconcile existing records (keep only the first record per installed package)
        Set<String> seenPkgs = new HashSet<>();
        for (DisguiseItem it : new ArrayList<>(items)) {
            String pkg = it.packageName == null ? "" : it.packageName;
            if (!installedByPkg.containsKey(pkg) || seenPkgs.contains(pkg)) {
                items.remove(it);
                deleteFiles(it.id);
                changed = true;
                continue;
            }
            seenPkgs.add(pkg);
            if (!it.installed) {
                it.installed = true;
                changed = true;
            }
            try {
                PackageInfo pi = pm.getPackageInfo(pkg, 0);
                String label = String.valueOf(pi.applicationInfo.loadLabel(pm));
                if (!label.equals(it.label)) {
                    it.label = label;
                    changed = true;
                }
                String vn = pi.versionName == null ? it.versionName : pi.versionName;
                int vc = (int) Math.min(pi.getLongVersionCode(), 2100000000L);
                if (!vn.equals(it.versionName) || vc != it.versionCode) {
                    it.versionName = vn;
                    it.versionCode = vc;
                    changed = true;
                }
            } catch (Throwable ignored) {
            }
        }

        // 2. installed marker packages without a record → synthesize one
        for (Map.Entry<String, ResolveInfo> e : installedByPkg.entrySet()) {
            String pkg = e.getKey();
            if (seenPkgs.contains(pkg)) continue;
            DisguiseItem it = new DisguiseItem();
            String id = String.valueOf(System.currentTimeMillis());
            while (find(id) != null) id = id + "1";
            it.id = id;
            it.packageName = pkg;
            it.installed = true;
            it.createdAt = System.currentTimeMillis();
            it.action = "game";
            it.game = "tetris";
            try {
                PackageInfo pi = pm.getPackageInfo(pkg, 0);
                it.label = String.valueOf(pi.applicationInfo.loadLabel(pm));
                it.versionName = pi.versionName == null ? "1.0" : pi.versionName;
                it.versionCode = (int) Math.min(pi.getLongVersionCode(), 2100000000L);
            } catch (Throwable t) {
                it.label = pkg;
            }
            try {
                Bitmap icon = IconUtil.renderAppIcon(c, pkg, IconUtil.ICON_SIZE);
                if (icon != null) IconUtil.savePng(icon, iconFile(id));
            } catch (Throwable ignored) {
            }
            items.add(it);
            seenPkgs.add(pkg);
            changed = true;
        }

        if (changed) save();
        return changed;
    }
}
