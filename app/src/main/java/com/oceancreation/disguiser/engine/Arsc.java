package com.oceancreation.disguiser.engine;

/**
 * Patches the package name stored in a compiled resources.arsc (ResTable_package.name,
 * a fixed 128 UTF-16 code unit field), keeping the chunk size unchanged.
 */
public final class Arsc {

    private static final int RES_TABLE_TYPE = 0x0002;
    private static final int RES_TABLE_PACKAGE_TYPE = 0x0200;

    private Arsc() {
    }

    public static byte[] patchPackageName(byte[] arsc, String packageName) {
        if (arsc == null || arsc.length < 12) return arsc;
        byte[] copy = arsc.clone();
        int type = u16(copy, 0);
        if (type != RES_TABLE_TYPE) return arsc;
        int headerSize = u16(copy, 2);
        int p = headerSize;
        while (p + 12 <= copy.length) {
            int chunkType = u16(copy, p);
            int chunkSize = u32(copy, p + 4);
            if (chunkSize < 8 || p + chunkSize > copy.length) break;
            if (chunkType == RES_TABLE_PACKAGE_TYPE) {
                int namePos = p + 12; // 8 header + 4 id
                char[] chars = packageName.toCharArray();
                if (chars.length > 127) return copy;
                for (int i = 0; i < 128; i++) {
                    char c = i < chars.length ? chars[i] : 0;
                    copy[namePos + i * 2] = (byte) (c & 0xFF);
                    copy[namePos + i * 2 + 1] = (byte) ((c >> 8) & 0xFF);
                }
                // there is exactly one package chunk in a single-package APK
                break;
            }
            p += chunkSize;
        }
        return copy;
    }

    private static int u16(byte[] b, int p) {
        return (b[p] & 0xFF) | ((b[p + 1] & 0xFF) << 8);
    }

    private static int u32(byte[] b, int p) {
        return (b[p] & 0xFF) | ((b[p + 1] & 0xFF) << 8) | ((b[p + 2] & 0xFF) << 16) | ((b[p + 3] & 0xFF) << 24);
    }
}
