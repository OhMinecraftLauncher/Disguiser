package com.oceancreation.disguiser.engine;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Small zip reader/writer tailored for APK files: preserves compression method,
 * stores entries uncompressed where Android requires it and aligns stored entries
 * (4 bytes for resources, 4096 for shared libraries).
 */
public final class ZipBuilder {

    private ZipBuilder() {
    }

    public static final class Entry {
        public final String name;
        public final byte[] data;
        public final boolean stored;

        public Entry(String name, byte[] data, boolean stored) {
            this.name = name;
            this.data = data;
            this.stored = stored;
        }
    }

    public static List<Entry> read(byte[] apk) throws IOException {
        List<Entry> list = new ArrayList<>();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(apk))) {
            byte[] buf = new byte[16384];
            ZipEntry ze;
            while ((ze = zis.getNextEntry()) != null) {
                if (ze.isDirectory()) continue;
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                int n;
                while ((n = zis.read(buf)) > 0) bos.write(buf, 0, n);
                boolean stored = ze.getMethod() == ZipEntry.STORED;
                list.add(new Entry(ze.getName(), bos.toByteArray(), stored));
            }
        }
        return list;
    }

    /** Builds a zip archive (no comments, fixed timestamp) from the given entries. */
    public static byte[] write(List<Entry> entries) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 20);
        ByteArrayOutputStream cd = new ByteArrayOutputStream(1 << 16);
        long offset = 0;
        int dosTime = 0;
        int dosDate = ((2024 - 1980) << 9) | (1 << 5) | 1;

        for (Entry e : entries) {
            byte[] name = e.name.getBytes("UTF-8");
            byte[] data = e.data;
            int crc = crc32(data);
            boolean store = e.stored || e.name.endsWith(".arsc") || e.name.endsWith(".so");
            byte[] payload;
            int method;
            if (store) {
                method = 0;
                payload = data;
            } else {
                method = 8;
                payload = deflate(data);
            }

            int extraLen = 0;
            if (method == 0) {
                int align = e.name.endsWith(".so") ? 4096 : 4;
                int rem = (int) ((offset + 30 + name.length) % align);
                extraLen = (align - rem) % align;
                if (extraLen != 0 && extraLen < 4) extraLen += 4;
            }

            int flags = 0;
            for (byte b : name) {
                if ((b & 0x80) != 0) {
                    flags = 0x800;
                    break;
                }
            }

            // local file header
            wr32(out, 0x04034b50);
            wr16(out, 20);
            wr16(out, flags);
            wr16(out, method);
            wr16(out, dosTime);
            wr16(out, dosDate);
            wr32(out, crc);
            wr32(out, payload.length);
            wr32(out, data.length);
            wr16(out, name.length);
            wr16(out, extraLen);
            out.write(name, 0, name.length);
            if (extraLen > 0) {
                wr16(out, 0xd935);
                wr16(out, extraLen - 4);
                for (int i = 4; i < extraLen; i++) out.write(0);
            }
            long localOffset = offset;
            out.write(payload, 0, payload.length);
            offset += 30L + name.length + extraLen + payload.length;

            // central directory record
            wr32(cd, 0x02014b50);
            wr16(cd, 20);        // version made by
            wr16(cd, 20);        // version needed
            wr16(cd, flags);
            wr16(cd, method);
            wr16(cd, dosTime);
            wr16(cd, dosDate);
            wr32(cd, crc);
            wr32(cd, payload.length);
            wr32(cd, data.length);
            wr16(cd, name.length);
            wr16(cd, 0);         // extra
            wr16(cd, 0);         // comment
            wr16(cd, 0);         // disk start
            wr16(cd, 0);         // internal attrs
            wr32(cd, 0);         // external attrs
            wr32(cd, (int) localOffset);
            cd.write(name, 0, name.length);
        }

        long cdOffset = offset;
        byte[] cdBytes = cd.toByteArray();
        out.write(cdBytes, 0, cdBytes.length);

        // end of central directory
        wr32(out, 0x06054b50);
        wr16(out, 0);
        wr16(out, 0);
        wr16(out, entries.size());
        wr16(out, entries.size());
        wr32(out, cdBytes.length);
        wr32(out, (int) cdOffset);
        wr16(out, 0);
        return out.toByteArray();
    }

    static int crc32(byte[] data) {
        CRC32 c = new CRC32();
        c.update(data, 0, data.length);
        return (int) c.getValue();
    }

    static byte[] deflate(byte[] data) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(Math.max(64, data.length / 2));
        Deflater def = new Deflater(Deflater.DEFAULT_COMPRESSION, true);
        try (DeflaterOutputStream dos = new DeflaterOutputStream(bos, def, 8192)) {
            dos.write(data);
        } finally {
            def.end();
        }
        return bos.toByteArray();
    }

    static void wr16(ByteArrayOutputStream o, int v) {
        o.write(v & 0xFF);
        o.write((v >> 8) & 0xFF);
    }

    static void wr32(ByteArrayOutputStream o, int v) {
        o.write(v & 0xFF);
        o.write((v >> 8) & 0xFF);
        o.write((v >> 16) & 0xFF);
        o.write((v >> 24) & 0xFF);
    }
}
