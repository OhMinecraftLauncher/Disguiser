package com.oceancreation.disguiser.engine;

import java.io.IOException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Assembles a signed disguised APK from the embedded template:
 * rewrites AndroidManifest.xml (package / version / label), replaces or adds
 * zip entries (icon PNGs, assets/disguise_config.json) and signs with APK v2.
 */
public final class ApkAssembler {

    private ApkAssembler() {
    }

    public static final class PkgInfo {
        public String packageName;
        public String versionName;
        public int versionCode;
        public String label;
        public boolean noLauncherIcon;
    }

    public static byte[] assemble(byte[] templateApk, PkgInfo info, Map<String, byte[]> replaceOrAdd,
                                  PrivateKey privateKey, PublicKey publicKey, List<byte[]> certChain) throws Exception {
        List<ZipBuilder.Entry> entries = ZipBuilder.read(templateApk);

        byte[] manifest = null;
        for (ZipBuilder.Entry e : entries) {
            if ("AndroidManifest.xml".equals(e.name)) manifest = e.data;
        }
        if (manifest == null) throw new IOException("template has no AndroidManifest.xml");

        Axml axml = Axml.parse(manifest);
        axml.patch(info.packageName, info.versionCode, info.versionName, info.label);
        if (info.noLauncherIcon) axml.removeIntentFiltersWithAction("android.intent.action.MAIN");
        byte[] newManifest = axml.toByteArray();

        List<ZipBuilder.Entry> out = new ArrayList<>(entries.size() + 4);
        Set<String> seen = new HashSet<>();
        for (ZipBuilder.Entry e : entries) {
            String n = e.name;
            if (isOldSignature(n)) continue;
            if ("AndroidManifest.xml".equals(n)) {
                out.add(new ZipBuilder.Entry(n, newManifest, false));
                seen.add(n);
            } else if ("resources.arsc".equals(n)) {
                byte[] arsc = Arsc.patchPackageName(e.data, info.packageName);
                out.add(new ZipBuilder.Entry(n, arsc, true));
                seen.add(n);
            } else if (replaceOrAdd.containsKey(n)) {
                out.add(new ZipBuilder.Entry(n, replaceOrAdd.get(n), e.stored));
                seen.add(n);
            } else {
                out.add(e);
                seen.add(n);
            }
        }
        for (Map.Entry<String, byte[]> extra : replaceOrAdd.entrySet()) {
            if (!seen.contains(extra.getKey())) {
                out.add(new ZipBuilder.Entry(extra.getKey(), extra.getValue(), false));
            }
        }

        byte[] zip = ZipBuilder.write(out);
        return ApkSigner.sign(zip, privateKey, publicKey, certChain);
    }

    private static boolean isOldSignature(String name) {
        if (!name.startsWith("META-INF/")) return false;
        String upper = name.toUpperCase();
        return upper.endsWith(".SF") || upper.endsWith(".RSA") || upper.endsWith(".DSA")
                || upper.endsWith(".EC") || upper.equals("META-INF/MANIFEST.MF");
    }
}
