package com.oceancreation.disguiser.engine;

import java.io.ByteArrayOutputStream;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Arrays;
import java.util.List;

/**
 * APK Signature Scheme v2 signer (pure java.*). Produces an APK that passes
 * {@code apksigner verify} on Android 7.0+ without any external tooling.
 */
public final class ApkSigner {

    private static final int SIG_ALG_RSA_PKCS1_SHA256 = 0x0103;
    private static final int V2_BLOCK_ID = 0x7109871a;
    private static final byte[] MAGIC = ascii("APK Sig Block 42");
    private static final int CHUNK_SIZE = 1024 * 1024;

    private ApkSigner() {
    }

    public static byte[] sign(byte[] zip, PrivateKey privateKey, PublicKey publicKey, List<byte[]> certChain) throws Exception {
        int eocd = findEocd(zip);
        int cdSize = u32(zip, eocd + 12);
        int cdOffset = u32(zip, eocd + 16);
        if (cdOffset + cdSize > eocd) throw new IllegalStateException("malformed zip");

        byte[] digest1 = chunkedDigest(zip, 0, cdOffset);
        byte[] digest2 = chunkedDigest(zip, cdOffset, cdSize);
        byte[] eocdForDigest = Arrays.copyOfRange(zip, eocd, zip.length); // cd offset already points to the signing block position
        byte[] digest3 = chunkedDigest(eocdForDigest, 0, eocdForDigest.length);
        byte[] contentDigest = combineDigests(digest1, digest2, digest3);

        // --- signed data (layout mirrors apksig's V2SchemeSigner.generateSignerBlock)
        byte[] digestRecord = lp(concat(le32(SIG_ALG_RSA_PKCS1_SHA256), lp(contentDigest)));
        byte[] digestsSeq = lp(digestRecord);
        ByteArrayOutputStream certs = new ByteArrayOutputStream();
        for (byte[] c : certChain) certs.write(lp(c));
        byte[] certsSeq = lp(certs.toByteArray());
        byte[] attrsSeq = le32(0); // no additional attributes
        byte[] signedData = concat(digestsSeq, certsSeq, attrsSeq, le32(0));

        // --- signature
        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initSign(privateKey);
        sig.update(signedData);
        byte[] sigBytes = sig.sign();
        byte[] signatureRecord = lp(concat(le32(SIG_ALG_RSA_PKCS1_SHA256), lp(sigBytes)));
        byte[] signaturesSeq = lp(signatureRecord);

        byte[] publicKeyField = lp(publicKey.getEncoded());
        byte[] signer = concat(lp(signedData), signaturesSeq, publicKeyField);
        byte[] signersSeq = lp(signer);   // length-prefixed sequence of length-prefixed signers
        byte[] v2Value = lp(signersSeq);

        // --- APK Signing Block
        byte[] pair = concat(le32(V2_BLOCK_ID), v2Value);
        byte[] pairs = concat(le64(pair.length), pair);
        long blockSizeField = pairs.length + 8 + MAGIC.length;
        byte[] block = concat(le64(blockSizeField), pairs, le64(blockSizeField), MAGIC);

        // --- final APK
        byte[] eocdOut = Arrays.copyOf(eocdForDigest, eocdForDigest.length);
        put32(eocdOut, 16, cdOffset + block.length);

        ByteArrayOutputStream out = new ByteArrayOutputStream(zip.length + block.length + 64);
        out.write(zip, 0, cdOffset);
        out.write(block, 0, block.length);
        out.write(zip, cdOffset, eocd - cdOffset);
        out.write(eocdOut, 0, eocdOut.length);
        return out.toByteArray();
    }

    // ------------------------------------------------------------------ digests

    /**
     * Chunk digest of one APK section: returns concatenation of the 1MB chunk digests
     * (each computed as SHA-256(0xa5 || le32(len) || chunk)).
     */
    private static byte[] chunkedDigest(byte[] data, int offset, int length) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        int chunks = (length + CHUNK_SIZE - 1) / CHUNK_SIZE;
        ByteArrayOutputStream chunkDigests = new ByteArrayOutputStream(chunks * 32);
        for (int i = 0; i < chunks; i++) {
            int chunkLen = Math.min(CHUNK_SIZE, length - i * CHUNK_SIZE);
            md.reset();
            md.update((byte) 0xa5);
            md.update(le32(chunkLen));
            md.update(data, offset + i * CHUNK_SIZE, chunkLen);
            chunkDigests.write(md.digest());
        }
        return chunkDigests.toByteArray();
    }

    private static byte[] combineDigests(byte[]... sectionChunkDigests) throws Exception {
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        int totalChunks = 0;
        for (byte[] section : sectionChunkDigests) {
            all.write(section);
            totalChunks += section.length / 32;
        }
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        md.update((byte) 0x5a);
        md.update(le32(totalChunks));
        md.update(all.toByteArray());
        return md.digest();
    }

    // ------------------------------------------------------------------ helpers

    private static int findEocd(byte[] zip) {
        int min = Math.max(0, zip.length - 22 - 0xFFFF);
        for (int i = zip.length - 22; i >= min; i--) {
            if (u32(zip, i) == 0x06054b50) {
                int commentLen = u16(zip, i + 20);
                if (i + 22 + commentLen == zip.length) return i;
            }
        }
        throw new IllegalStateException("EOCD not found");
    }

    private static byte[] lp(byte[] b) {
        return concat(le32(b.length), b);
    }

    private static byte[] concat(byte[]... parts) {
        int len = 0;
        for (byte[] p : parts) len += p.length;
        byte[] out = new byte[len];
        int pos = 0;
        for (byte[] p : parts) {
            System.arraycopy(p, 0, out, pos, p.length);
            pos += p.length;
        }
        return out;
    }

    private static byte[] le32(int v) {
        return new byte[]{(byte) v, (byte) (v >> 8), (byte) (v >> 16), (byte) (v >> 24)};
    }

    private static byte[] le64(long v) {
        return new byte[]{(byte) v, (byte) (v >> 8), (byte) (v >> 16), (byte) (v >> 24),
                (byte) (v >> 32), (byte) (v >> 40), (byte) (v >> 48), (byte) (v >> 56)};
    }

    private static byte[] ascii(String s) {
        try {
            return s.getBytes("US-ASCII");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static int u16(byte[] b, int p) {
        return (b[p] & 0xFF) | ((b[p + 1] & 0xFF) << 8);
    }

    private static int u32(byte[] b, int p) {
        return (b[p] & 0xFF) | ((b[p + 1] & 0xFF) << 8) | ((b[p + 2] & 0xFF) << 16) | ((b[p + 3] & 0xFF) << 24);
    }

    private static void put32(byte[] b, int p, int v) {
        b[p] = (byte) v;
        b[p + 1] = (byte) (v >> 8);
        b[p + 2] = (byte) (v >> 16);
        b[p + 3] = (byte) (v >> 24);
    }
}
