package com.oceancreation.disguiser.store;

import android.content.Context;

import com.oceancreation.disguiser.engine.CertFactory;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;

/**
 * Holds the single active APK signing key as a PKCS#12 keystore in app-private storage.
 * Keys are either randomly generated on device or imported from a user supplied keystore.
 */
public final class SigningStore {

    private static final String KS_FILE = "signing.p12";
    private static final String META_FILE = "signing.json";
    private static final String KS_PASS = "disguiser-local-signing-key";
    private static final String ALIAS = "disguiser";

    private SigningStore() {
    }

    public static final class Info {
        public String alias = ALIAS;
        public String subject = "";
        public String algorithm = "RSA 2048 · SHA256withRSA";
        public String fingerprint = "";
        public long created = 0;
        public String source = "random";
    }

    private static File ksFile(Context c) {
        return new File(c.getApplicationContext().getFilesDir(), KS_FILE);
    }

    private static File metaFile(Context c) {
        return new File(c.getApplicationContext().getFilesDir(), META_FILE);
    }

    public static boolean has(Context c) {
        return ksFile(c).exists();
    }

    public static Info info(Context c) {
        if (!has(c)) return null;
        Info info = new Info();
        try {
            File mf = metaFile(c);
            if (mf.exists()) {
                JSONObject o = new JSONObject(new String(Files.readAllBytes(mf.toPath()), StandardCharsets.UTF_8));
                info.alias = o.optString("alias", ALIAS);
                info.created = o.optLong("created", mf.lastModified());
                info.source = o.optString("source", "random");
            } else {
                info.created = ksFile(c).lastModified();
            }
            KeyStore ks = load(c);
            Certificate cert = ks.getCertificate(ALIAS);
            if (cert == null) {
                Enumeration<String> aliases = ks.aliases();
                while (aliases.hasMoreElements()) {
                    String a = aliases.nextElement();
                    if (ks.isKeyEntry(a)) {
                        cert = ks.getCertificate(a);
                        break;
                    }
                }
            }
            if (cert instanceof X509Certificate) {
                X509Certificate x = (X509Certificate) cert;
                info.subject = x.getSubjectDN().getName();
                info.fingerprint = sha256Hex(x.getEncoded());
                info.algorithm = "RSA " + keyBits(x.getPublicKey()) + " · SHA256withRSA";
            }
        } catch (Throwable ignored) {
        }
        return info;
    }

    private static int keyBits(PublicKey key) {
        try {
            java.security.interfaces.RSAPublicKey rsa = (java.security.interfaces.RSAPublicKey) key;
            return rsa.getModulus().bitLength();
        } catch (Throwable t) {
            return 2048;
        }
    }

    private static String sha256Hex(byte[] data) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] d = md.digest(data);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < d.length; i++) {
            if (i > 0) sb.append(':');
            sb.append(String.format(Locale.ROOT, "%02X", d[i]));
        }
        return sb.toString();
    }

    /** Randomly generates a new RSA 2048 key pair + self-signed certificate and stores it. */
    public static synchronized void generate(Context c) throws Exception {
        CertFactory.KeyMaterial km = CertFactory.generate("Disguiser");
        CertificateFactory cf = CertificateFactory.getInstance("X.509");
        X509Certificate cert = (X509Certificate) cf.generateCertificate(new ByteArrayInputStream(km.certDer));

        KeyStore ks = KeyStore.getInstance("PKCS12");
        ks.load(null, null);
        ks.setKeyEntry(ALIAS, km.privateKey, KS_PASS.toCharArray(), new Certificate[]{cert});
        try (FileOutputStream out = new FileOutputStream(ksFile(c))) {
            ks.store(out, KS_PASS.toCharArray());
        }

        JSONObject meta = new JSONObject();
        meta.put("alias", ALIAS);
        meta.put("created", System.currentTimeMillis());
        meta.put("source", "random");
        try (FileOutputStream out = new FileOutputStream(metaFile(c))) {
            out.write(meta.toString().getBytes(StandardCharsets.UTF_8));
        }
    }

    /** Imports a PKCS#12 / JKS / BKS keystore that contains a private key entry. */
    public static synchronized void importFrom(Context c, byte[] data, char[] password) throws Exception {
        Exception last = null;
        for (String type : new String[]{"PKCS12", "JKS", "BKS"}) {
            try {
                KeyStore src = KeyStore.getInstance(type);
                src.load(new ByteArrayInputStream(data), password);
                String alias = null;
                Enumeration<String> aliases = src.aliases();
                while (aliases.hasMoreElements()) {
                    String a = aliases.nextElement();
                    if (src.isKeyEntry(a)) {
                        alias = a;
                        break;
                    }
                }
                if (alias == null) throw new IllegalStateException("no private key entry in keystore");
                PrivateKey key = (PrivateKey) src.getKey(alias, password);
                if (key == null) throw new IllegalStateException("cannot unlock private key");
                Certificate[] chain = src.getCertificateChain(alias);
                if (chain == null || chain.length == 0) {
                    Certificate cert = src.getCertificate(alias);
                    if (cert != null) chain = new Certificate[]{cert};
                }
                if (chain == null || chain.length == 0) throw new IllegalStateException("no certificate in keystore");

                KeyStore dst = KeyStore.getInstance("PKCS12");
                dst.load(null, null);
                dst.setKeyEntry(ALIAS, key, KS_PASS.toCharArray(), chain);
                try (FileOutputStream out = new FileOutputStream(ksFile(c))) {
                    dst.store(out, KS_PASS.toCharArray());
                }

                JSONObject meta = new JSONObject();
                meta.put("alias", alias);
                meta.put("created", System.currentTimeMillis());
                meta.put("source", "import");
                try (FileOutputStream out = new FileOutputStream(metaFile(c))) {
                    out.write(meta.toString().getBytes(StandardCharsets.UTF_8));
                }
                return;
            } catch (Exception e) {
                last = e;
            }
        }
        throw last != null ? last : new Exception("unsupported keystore");
    }

    public static byte[] exportBytes(Context c) throws Exception {
        File f = ksFile(c);
        if (!f.exists()) return null;
        return Files.readAllBytes(f.toPath());
    }

    public static synchronized void remove(Context c) {
        File f = ksFile(c);
        if (f.exists()) f.delete();
        File m = metaFile(c);
        if (m.exists()) m.delete();
    }

    public static KeyStore load(Context c) throws Exception {
        KeyStore ks = KeyStore.getInstance("PKCS12");
        try (InputStream in = new FileInputStream(ksFile(c))) {
            ks.load(in, KS_PASS.toCharArray());
        }
        return ks;
    }

    public static String alias(Context c) {
        try {
            File f = metaFile(c);
            if (f.exists()) {
                JSONObject o = new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
                if (o.has("alias")) return o.getString("alias");
            }
        } catch (Throwable ignored) {
        }
        return ALIAS;
    }

    public static PrivateKey privateKey(KeyStore ks, String alias) throws Exception {
        // the stored entry always uses ALIAS internally; meta alias is only for display
        if (ks.isKeyEntry(ALIAS)) return (PrivateKey) ks.getKey(ALIAS, KS_PASS.toCharArray());
        return (PrivateKey) ks.getKey(alias, KS_PASS.toCharArray());
    }

    public static List<byte[]> chainDer(KeyStore ks, String alias) throws Exception {
        Certificate[] chain = ks.getCertificateChain(ALIAS);
        if (chain == null) chain = ks.getCertificateChain(alias);
        List<byte[]> out = new ArrayList<>();
        if (chain != null) for (Certificate cert : chain) out.add(cert.getEncoded());
        return out;
    }

    public static PublicKey publicKey(KeyStore ks, String alias) throws Exception {
        Certificate cert = ks.getCertificate(ALIAS);
        if (cert == null) cert = ks.getCertificate(alias);
        return cert.getPublicKey();
    }

    /** SHA-256 digest of the active signing key's public key (null when no key yet). */
    public static byte[] publicKeyDigest(Context c) {
        try {
            KeyStore ks = load(c);
            PublicKey pk = publicKey(ks, alias(c));
            return MessageDigest.getInstance("SHA-256").digest(pk.getEncoded());
        } catch (Throwable t) {
            return null;
        }
    }
}
