package com.oceancreation.disguiser.engine;

import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Generates an RSA 2048 key pair and a self-signed X.509 v3 certificate for APK signing.
 * Pure java.* implementation, works the same on Android and on a desktop JVM.
 */
public final class CertFactory {

    public static final class KeyMaterial {
        public final PrivateKey privateKey;
        public final PublicKey publicKey;
        public final byte[] certDer;

        KeyMaterial(PrivateKey privateKey, PublicKey publicKey, byte[] certDer) {
            this.privateKey = privateKey;
            this.publicKey = publicKey;
            this.certDer = certDer;
        }
    }

    private static final String SIG_ALG_OID = "1.2.840.113549.1.1.11"; // sha256WithRSAEncryption

    public static KeyMaterial generate(String commonName) throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048, new SecureRandom());
        KeyPair kp = gen.generateKeyPair();
        byte[] cert = selfSign(kp, commonName);
        return new KeyMaterial(kp.getPrivate(), kp.getPublic(), cert);
    }

    private static byte[] selfSign(KeyPair kp, String cn) throws Exception {
        byte[] sigAlg = Der.seq(Der.oid(1, 2, 840, 113549, 1, 1, 11), Der.nullValue());
        byte[] name = Der.seq(Der.set(Der.seq(Der.oid(2, 5, 4, 3), Der.utf8String(cn))));

        long now = System.currentTimeMillis();
        Date notBefore = new Date(now - 24L * 3600 * 1000);
        Date notAfter = new Date(now + 30L * 365 * 24 * 3600 * 1000);

        // random positive 64-bit serial
        byte[] serialRaw = new byte[10];
        new SecureRandom().nextBytes(serialRaw);
        serialRaw[0] = 0;                    // keep it positive
        serialRaw[1] &= 0x7F;
        BigInteger serial = new BigInteger(serialRaw);
        if (serial.signum() == 0) serial = BigInteger.ONE;

        byte[] spki = kp.getPublic().getEncoded(); // already SubjectPublicKeyInfo DER

        byte[] tbs = Der.seq(
                Der.contextExplicit(0, Der.integer(2)), // v3
                Der.integer(serial),
                sigAlg,
                name,
                Der.seq(derTime(notBefore), derTime(notAfter)),
                name,
                Der.raw(spki)
        );

        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initSign(kp.getPrivate());
        sig.update(tbs);
        byte[] sigBytes = sig.sign();

        return Der.seq(tbs, sigAlg, Der.bitString(sigBytes));
    }

    private static byte[] derTime(Date date) {
        SimpleDateFormat year = new SimpleDateFormat("yyyy", Locale.US);
        year.setTimeZone(TimeZone.getTimeZone("UTC"));
        int y = Integer.parseInt(year.format(date));
        if (y >= 1950 && y <= 2049) {
            SimpleDateFormat f = new SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            return Der.utcTime(f.format(date));
        }
        SimpleDateFormat f = new SimpleDateFormat("yyyyMMddHHmmss'Z'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return Der.generalizedTime(f.format(date));
    }
}
