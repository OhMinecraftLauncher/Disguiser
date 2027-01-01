package com.oceancreation.disguiser.engine;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;

/** Minimal DER encoder, enough for a self-signed X.509 v3 certificate. Pure java.* only. */
final class Der {

    private Der() {
    }

    static byte[] concat(byte[]... parts) {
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

    static byte[] tlv(int tag, byte[] content) {
        ByteArrayOutputStream o = new ByteArrayOutputStream(content.length + 6);
        o.write(tag);
        int len = content.length;
        if (len < 128) {
            o.write(len);
        } else {
            byte[] l = unsignedBytes(BigInteger.valueOf(len));
            o.write(0x80 | l.length);
            o.write(l, 0, l.length);
        }
        o.write(content, 0, content.length);
        return o.toByteArray();
    }

    static byte[] seq(byte[]... parts) {
        return tlv(0x30, concat(parts));
    }

    static byte[] set(byte[]... parts) {
        return tlv(0x31, concat(parts));
    }

    static byte[] raw(byte[] encoded) {
        return encoded;
    }

    static byte[] integer(long value) {
        return integer(BigInteger.valueOf(value));
    }

    static byte[] integer(BigInteger value) {
        return tlv(0x02, value.toByteArray());
    }

    static byte[] oid(int... arcs) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(arcs[0] * 40 + arcs[1]);
        for (int i = 2; i < arcs.length; i++) {
            int v = arcs[i];
            if (v < 128) {
                o.write(v);
            } else {
                int[] tmp = new int[5];
                int n = 0;
                while (v > 0) {
                    tmp[n++] = v & 0x7F;
                    v >>>= 7;
                }
                for (int j = n - 1; j >= 0; j--) {
                    o.write(tmp[j] | (j == 0 ? 0 : 0x80));
                }
            }
        }
        return tlv(0x06, o.toByteArray());
    }

    static byte[] nullValue() {
        return new byte[]{0x05, 0x00};
    }

    static byte[] utf8String(String s) {
        try {
            return tlv(0x0C, s.getBytes("UTF-8"));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static byte[] utcTime(String s) {
        try {
            return tlv(0x17, s.getBytes("US-ASCII"));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static byte[] generalizedTime(String s) {
        try {
            return tlv(0x18, s.getBytes("US-ASCII"));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static byte[] bitString(byte[] content) {
        return tlv(0x03, concat(new byte[]{0x00}, content));
    }

    static byte[] contextExplicit(int tagNumber, byte[] content) {
        return tlv(0xA0 | tagNumber, content);
    }

    static byte[] unsignedBytes(BigInteger v) {
        byte[] b = v.toByteArray();
        if (b.length > 1 && b[0] == 0) {
            byte[] nb = new byte[b.length - 1];
            System.arraycopy(b, 1, nb, 0, nb.length);
            return nb;
        }
        return b;
    }
}
