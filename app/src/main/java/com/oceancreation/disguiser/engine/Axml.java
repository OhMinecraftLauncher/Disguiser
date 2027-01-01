package com.oceancreation.disguiser.engine;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Minimal Android binary XML (AXML) editor.
 * Rewrites the string pool (in place / append) and patches attribute values of
 * &lt;manifest&gt; and &lt;application&gt;, then serializes the document again.
 * Pure java.* implementation so it can run on-device and in a desktop JVM.
 */
public final class Axml {

    private static final int CHUNK_STRING_POOL = 0x0001;
    private static final int CHUNK_XML = 0x0003;
    private static final int CHUNK_START_ELEMENT = 0x0102;
    private static final int CHUNK_END_ELEMENT = 0x0103;

    private static final int TYPE_STRING = 0x03;
    private static final int TYPE_INT_DEC = 0x10;

    private final boolean utf8;
    private final List<String> strings = new ArrayList<>();
    private byte[] rest; // bytes after the string pool chunk (resource map + xml nodes)

    private Axml(boolean utf8) {
        this.utf8 = utf8;
    }

    // ------------------------------------------------------------------ parse

    public static Axml parse(byte[] data) {
        if (u16(data, 0) != CHUNK_XML) throw new IllegalArgumentException("not an AXML document");
        int xmlSize = u32(data, 4);
        if (xmlSize <= 8 || xmlSize > data.length) xmlSize = data.length;

        int pool = 8;
        if (u16(data, pool) != CHUNK_STRING_POOL) throw new IllegalArgumentException("missing string pool");
        int poolHeader = u16(data, pool + 2);
        int poolSize = u32(data, pool + 4);
        int stringCount = u32(data, pool + 8);
        int styleCount = u32(data, pool + 12);
        int flags = u32(data, pool + 16);
        int stringsStart = u32(data, pool + 20);
        boolean utf8 = (flags & 0x100) != 0;
        if (styleCount != 0) throw new IllegalStateException("styled string pools are not supported");

        Axml axml = new Axml(utf8);
        int dataBase = pool + stringsStart;
        for (int i = 0; i < stringCount; i++) {
            int off = u32(data, pool + poolHeader + i * 4);
            axml.strings.add(readString(data, dataBase + off, utf8));
        }
        axml.rest = Arrays.copyOfRange(data, pool + poolSize, xmlSize);
        return axml;
    }

    private static String readString(byte[] d, int p, boolean utf8) {
        if (utf8) {
            int len16 = d[p] & 0xFF;
            if ((len16 & 0x80) != 0) {
                len16 = ((len16 & 0x7F) << 8) | (d[p + 1] & 0xFF);
                p += 2;
            } else {
                p += 1;
            }
            int byteLen = d[p] & 0xFF;
            if ((byteLen & 0x80) != 0) {
                byteLen = ((byteLen & 0x7F) << 8) | (d[p + 1] & 0xFF);
                p += 2;
            } else {
                p += 1;
            }
            return new String(d, p, byteLen, StandardCharsets.UTF_8);
        }
        int len = u16(d, p);
        p += 2;
        if ((len & 0x8000) != 0) {
            len = ((len & 0x7FFF) << 16) | u16(d, p);
            p += 2;
        }
        char[] cs = new char[len];
        for (int i = 0; i < len; i++) cs[i] = (char) u16(d, p + i * 2);
        return new String(cs);
    }

    // ------------------------------------------------------------------ patch

    /**
     * Patches package name, version code, version name and application label.
     */
    public void patch(String packageName, int versionCode, String versionName, String label) {
        int p = 0;
        while (p + 8 <= rest.length) {
            int type = u16(rest, p);
            int headerSize = u16(rest, p + 2);
            int size = u32(rest, p + 4);
            if (size < 8 || p + size > rest.length) break;

            if (type == CHUNK_START_ELEMENT) {
                int ext = p + headerSize;
                int elemNameIdx = u32(rest, ext + 4);
                String elemName = stringAt(elemNameIdx);
                int attrStart = u16(rest, ext + 8);
                int attrSize = u16(rest, ext + 10);
                int attrCount = u16(rest, ext + 12);
                int attrBase = ext + attrStart;
                for (int i = 0; i < attrCount; i++) {
                    int a = attrBase + i * attrSize;
                    String attrName = stringAt(u32(rest, a + 4));
                    if ("manifest".equals(elemName)) {
                        if ("package".equals(attrName) && packageName != null) {
                            setString(a, intern(packageName));
                        } else if ("versionCode".equals(attrName)) {
                            setInt(a, versionCode);
                        } else if ("versionName".equals(attrName) && versionName != null) {
                            setString(a, intern(versionName));
                        }
                    } else if ("application".equals(elemName)) {
                        if ("label".equals(attrName) && label != null) {
                            setString(a, intern(label));
                        }
                    }
                }
            }
            p += size;
        }
    }

    private void setString(int attrPos, int stringIndex) {
        put32(rest, attrPos + 8, stringIndex);        // rawValue
        rest[attrPos + 15] = TYPE_STRING;             // typedValue.dataType
        put32(rest, attrPos + 16, stringIndex);       // typedValue.data
    }

    private void setInt(int attrPos, int value) {
        put32(rest, attrPos + 8, 0xFFFFFFFF);         // rawValue = none
        rest[attrPos + 15] = TYPE_INT_DEC;            // typedValue.dataType
        put32(rest, attrPos + 16, value);             // typedValue.data
    }

    /**
     * Removes every element with the given tag (start element .. matching end element chunk),
     * e.g. all &lt;intent-filter&gt; nodes to hide the launcher entry.
     */
    public void removeElements(String elementName) {
        List<int[]> ranges = new ArrayList<>();
        int p = 0;
        while (p + 8 <= rest.length) {
            int type = u16(rest, p);
            int size = u32(rest, p + 4);
            if (size < 8 || p + size > rest.length) break;
            if (type == CHUNK_START_ELEMENT) {
                int ext = p + u16(rest, p + 2);
                String name = stringAt(u32(rest, ext + 4));
                if (elementName.equals(name)) {
                    int depth = 1;
                    int q = p + size;
                    while (q + 8 <= rest.length && depth > 0) {
                        int t2 = u16(rest, q);
                        int s2 = u32(rest, q + 4);
                        if (s2 < 8 || q + s2 > rest.length) {
                            q = rest.length;
                            break;
                        }
                        if (t2 == CHUNK_START_ELEMENT) depth++;
                        else if (t2 == CHUNK_END_ELEMENT) depth--;
                        q += s2;
                    }
                    ranges.add(new int[]{p, q});
                    p = q;
                    continue;
                }
            }
            p += size;
        }
        if (ranges.isEmpty()) return;
        removeRanges(ranges);
    }

    /**
     * Removes only the &lt;intent-filter&gt; elements that declare the given action
     * (e.g. {@code android.intent.action.MAIN}), keeping other filters such as the
     * Disguiser marker receiver intact.
     */
    public void removeIntentFiltersWithAction(String actionName) {
        List<int[]> ranges = new ArrayList<>();
        int p = 0;
        while (p + 8 <= rest.length) {
            int type = u16(rest, p);
            int size = u32(rest, p + 4);
            if (size < 8 || p + size > rest.length) break;
            if (type == CHUNK_START_ELEMENT) {
                int ext = p + u16(rest, p + 2);
                String name = stringAt(u32(rest, ext + 4));
                if ("intent-filter".equals(name)) {
                    int depth = 1;
                    int q = p + size;
                    boolean match = false;
                    while (q + 8 <= rest.length && depth > 0) {
                        int t2 = u16(rest, q);
                        int s2 = u32(rest, q + 4);
                        if (s2 < 8 || q + s2 > rest.length) {
                            q = rest.length;
                            break;
                        }
                        if (t2 == CHUNK_START_ELEMENT) {
                            depth++;
                            if (depth == 2) {
                                int ext2 = q + u16(rest, q + 2);
                                String childName = stringAt(u32(rest, ext2 + 4));
                                if ("action".equals(childName) && actionName.equals(elementNameAttr(q, ext2))) {
                                    match = true;
                                }
                            }
                        } else if (t2 == CHUNK_END_ELEMENT) {
                            depth--;
                        }
                        q += s2;
                    }
                    if (match) ranges.add(new int[]{p, q});
                    p = q;
                    continue;
                }
            }
            p += size;
        }
        if (ranges.isEmpty()) return;
        removeRanges(ranges);
    }

    /** Reads the attribute named "name" (android:name) of a start-element chunk. */
    private String elementNameAttr(int chunkPos, int ext) {
        try {
            int attrStart = u16(rest, ext + 8);
            int attrSize = u16(rest, ext + 10);
            int attrCount = u16(rest, ext + 12);
            int base = ext + attrStart;
            for (int i = 0; i < attrCount; i++) {
                int a = base + i * attrSize;
                if (!"name".equals(stringAt(u32(rest, a + 4)))) continue;
                int raw = u32(rest, a + 8);
                if (raw != 0xFFFFFFFF && raw >= 0 && raw < strings.size()) return strings.get(raw);
                if ((rest[a + 15] & 0xFF) == TYPE_STRING) return stringAt(u32(rest, a + 16));
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private void removeRanges(List<int[]> ranges) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(rest.length);
        int cursor = 0;
        for (int[] r : ranges) {
            bos.write(rest, cursor, r[0] - cursor);
            cursor = r[1];
        }
        bos.write(rest, cursor, rest.length - cursor);
        rest = bos.toByteArray();
    }

    private String stringAt(int idx) {
        return (idx >= 0 && idx < strings.size()) ? strings.get(idx) : null;
    }

    private int intern(String s) {
        for (int i = 0; i < strings.size(); i++) {
            if (strings.get(i).equals(s)) return i;
        }
        strings.add(s);
        return strings.size() - 1;
    }

    // ------------------------------------------------------------------ write

    public byte[] toByteArray() {
        byte[] pool = buildPool();
        int total = 8 + pool.length + rest.length;
        byte[] out = new byte[total];
        put16(out, 0, CHUNK_XML);
        put16(out, 2, 8);
        put32(out, 4, total);
        System.arraycopy(pool, 0, out, 8, pool.length);
        System.arraycopy(rest, 0, out, 8 + pool.length, rest.length);
        return out;
    }

    private byte[] buildPool() {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        int[] offsets = new int[strings.size()];
        for (int i = 0; i < strings.size(); i++) {
            offsets[i] = data.size();
            String s = strings.get(i);
            if (utf8) {
                byte[] b = s.getBytes(StandardCharsets.UTF_8);
                writeLen8(data, s.length());
                writeLen8(data, b.length);
                data.write(b, 0, b.length);
                data.write(0);
            } else {
                int len = s.length();
                if (len > 0x7FFF) {
                    int hi = ((len >> 16) & 0x7FFF) | 0x8000;
                    data.write(hi & 0xFF);
                    data.write((hi >> 8) & 0xFF);
                    data.write(len & 0xFF);
                    data.write((len >> 8) & 0xFF);
                } else {
                    data.write(len & 0xFF);
                    data.write((len >> 8) & 0xFF);
                }
                for (int j = 0; j < len; j++) {
                    char c = s.charAt(j);
                    data.write(c & 0xFF);
                    data.write((c >> 8) & 0xFF);
                }
                data.write(0);
                data.write(0);
            }
            while (data.size() % 4 != 0) data.write(0);
        }

        int headerSize = 28;
        int stringsStart = headerSize + strings.size() * 4;
        byte[] stringData = data.toByteArray();
        int poolSize = stringsStart + stringData.length;

        byte[] pool = new byte[poolSize];
        put16(pool, 0, CHUNK_STRING_POOL);
        put16(pool, 2, headerSize);
        put32(pool, 4, poolSize);
        put32(pool, 8, strings.size());
        put32(pool, 12, 0);                       // styleCount
        put32(pool, 16, utf8 ? 0x100 : 0);        // flags (never sorted)
        put32(pool, 20, stringsStart);
        put32(pool, 24, 0);                       // stylesStart
        for (int i = 0; i < offsets.length; i++) put32(pool, headerSize + i * 4, offsets[i]);
        System.arraycopy(stringData, 0, pool, stringsStart, stringData.length);
        return pool;
    }

    private static void writeLen8(ByteArrayOutputStream out, int len) {
        if (len > 0x7F) {
            out.write(((len >> 8) & 0x7F) | 0x80);
            out.write(len & 0xFF);
        } else {
            out.write(len);
        }
    }

    // ------------------------------------------------------------------ byte helpers

    private static int u16(byte[] b, int p) {
        return (b[p] & 0xFF) | ((b[p + 1] & 0xFF) << 8);
    }

    private static int u32(byte[] b, int p) {
        return (b[p] & 0xFF) | ((b[p + 1] & 0xFF) << 8) | ((b[p + 2] & 0xFF) << 16) | ((b[p + 3] & 0xFF) << 24);
    }

    private static void put16(byte[] b, int p, int v) {
        b[p] = (byte) (v & 0xFF);
        b[p + 1] = (byte) ((v >> 8) & 0xFF);
    }

    private static void put32(byte[] b, int p, int v) {
        b[p] = (byte) (v & 0xFF);
        b[p + 1] = (byte) ((v >> 8) & 0xFF);
        b[p + 2] = (byte) ((v >> 16) & 0xFF);
        b[p + 3] = (byte) ((v >> 24) & 0xFF);
    }
}
