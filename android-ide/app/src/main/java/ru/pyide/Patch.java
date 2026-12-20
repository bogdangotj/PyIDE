package ru.pyide;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/**
 * Binary diff/patch between two APK files. Pure Java, no Android classes, so the
 * same code runs in the app and in tools/PatchTool.java on a computer.
 *
 * Patch file (PYDP1):
 *   magic "PYDP1", sha256(old), sha256(new), long newLength,
 *   then ops until EOF: 0 offset varint + length varint (copy from old),
 *                       1 length varint + bytes (literal data).
 */
public final class Patch {
    private static final byte[] MAGIC = {'P', 'Y', 'D', 'P', '1'};
    private static final int WINDOW = 32;
    private static final int MIN_MATCH = 32;
    private static final int BLOCK_STEP = 16;
    private static final long BASE = 0x100000001b3L;
    private static final int OP_COPY = 0;
    private static final int OP_DATA = 1;

    private Patch() {
    }

    public static byte[] sha256(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return md.digest(data);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static byte[] sha256(File file) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[65536];
            try (BufferedInputStream in = new BufferedInputStream(new FileInputStream(file))) {
                int n;
                while ((n = in.read(buf)) > 0) {
                    md.update(buf, 0, n);
                }
            }
            return md.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e.getMessage());
        }
    }

    /** Applies a patch to oldFile and writes the result to outFile. */
    public static void apply(File oldFile, File patchFile, File outFile) throws IOException {
        boolean ok = false;
        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(new FileInputStream(patchFile)))) {
            byte[] magic = new byte[MAGIC.length];
            in.readFully(magic);
            if (!Arrays.equals(magic, MAGIC)) {
                throw new IOException("not a PyIDE patch");
            }
            byte[] oldHash = new byte[32];
            byte[] newHash = new byte[32];
            in.readFully(oldHash);
            in.readFully(newHash);
            long newLen = in.readLong();
            if (!Arrays.equals(oldHash, sha256(oldFile))) {
                throw new IOException("installed version does not match the patch");
            }
            MessageDigest md;
            try {
                md = MessageDigest.getInstance("SHA-256");
            } catch (NoSuchAlgorithmException e) {
                throw new IOException(e.getMessage());
            }
            long written = 0;
            try (RandomAccessFile old = new RandomAccessFile(oldFile, "r");
                 BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(outFile))) {
                byte[] buf = new byte[65536];
                while (true) {
                    int op = in.read();
                    if (op < 0) {
                        break;
                    }
                    if (op == OP_COPY) {
                        long off = readVarLong(in);
                        long len = readVarLong(in);
                        if (off < 0 || len < 0 || off + len > old.length()) {
                            throw new IOException("bad copy in patch");
                        }
                        old.seek(off);
                        long left = len;
                        while (left > 0) {
                            int n = old.read(buf, 0, (int) Math.min(buf.length, left));
                            if (n < 0) {
                                throw new IOException("bad copy in patch");
                            }
                            out.write(buf, 0, n);
                            md.update(buf, 0, n);
                            left -= n;
                        }
                        written += len;
                    } else if (op == OP_DATA) {
                        long len = readVarLong(in);
                        if (len < 0) {
                            throw new IOException("bad data in patch");
                        }
                        long left = len;
                        while (left > 0) {
                            int n = in.read(buf, 0, (int) Math.min(buf.length, left));
                            if (n < 0) {
                                throw new IOException("truncated patch");
                            }
                            out.write(buf, 0, n);
                            md.update(buf, 0, n);
                            left -= n;
                        }
                        written += len;
                    } else {
                        throw new IOException("bad op in patch");
                    }
                }
                out.flush();
                if (written != newLen) {
                    throw new IOException("wrong output size");
                }
                if (!Arrays.equals(md.digest(), newHash)) {
                    throw new IOException("wrong output hash");
                }
            }
            ok = true;
        } finally {
            if (!ok) {
                //noinspection ResultOfMethodCallIgnored
                outFile.delete();
            }
        }
    }

    /** Creates a patch that turns oldFile into newFile. Runs on a computer. */
    public static void diff(File oldFile, File newFile, File patchFile) throws IOException {
        byte[] oldB = readAll(oldFile);
        byte[] newB = readAll(newFile);
        byte[] oldHash = sha256(oldB);
        byte[] newHash = sha256(newB);
        int oldLen = oldB.length;
        int newLen = newB.length;

        int entries = Math.max(1, oldLen / BLOCK_STEP);
        int tableSize = 1024;
        while (tableSize < entries * 2) {
            tableSize <<= 1;
        }
        long[] keys = new long[tableSize];
        int[] vals = new int[tableSize];
        long pow = 1;
        for (int i = 1; i < WINDOW; i++) {
            pow *= BASE;
        }
        if (oldLen >= WINDOW) {
            for (int p = 0; p + WINDOW <= oldLen; p += BLOCK_STEP) {
                long h = hashRange(oldB, p, WINDOW);
                int slot = (int) (mix(h) & (tableSize - 1));
                for (int guard = 0; guard < tableSize; guard++) {
                    if (vals[slot] == 0) {
                        keys[slot] = h;
                        vals[slot] = p + 1;
                        break;
                    }
                    if (keys[slot] == h) {
                        break;
                    }
                    slot = (slot + 1) & (tableSize - 1);
                }
            }
        }

        try (DataOutputStream out = new DataOutputStream(
                new BufferedOutputStream(new FileOutputStream(patchFile)))) {
            out.write(MAGIC);
            out.write(oldHash);
            out.write(newHash);
            out.writeLong(newLen);
            int litStart = 0;
            int p = 0;
            long h = newLen >= WINDOW ? hashRange(newB, 0, WINDOW) : 0;
            while (newLen >= WINDOW && p + WINDOW <= newLen) {
                int oldPos = -1;
                int slot = (int) (mix(h) & (tableSize - 1));
                for (int guard = 0; guard < tableSize; guard++) {
                    if (vals[slot] == 0) {
                        break;
                    }
                    if (keys[slot] == h) {
                        oldPos = vals[slot] - 1;
                        break;
                    }
                    slot = (slot + 1) & (tableSize - 1);
                }
                boolean match = oldPos >= 0 && oldPos + WINDOW <= oldLen;
                if (match) {
                    for (int i = 0; i < WINDOW; i++) {
                        if (newB[p + i] != oldB[oldPos + i]) {
                            match = false;
                            break;
                        }
                    }
                }
                if (match) {
                    int len = WINDOW;
                    while (p + len < newLen && oldPos + len < oldLen
                            && newB[p + len] == oldB[oldPos + len]) {
                        len++;
                    }
                    int startP = p;
                    int startOld = oldPos;
                    while (startP > litStart && startOld > 0
                            && newB[startP - 1] == oldB[startOld - 1]) {
                        startP--;
                        startOld--;
                    }
                    if (startP > litStart) {
                        out.write(OP_DATA);
                        writeVarLong(out, startP - litStart);
                        out.write(newB, litStart, startP - litStart);
                    }
                    int copyLen = len + (p - startP);
                    out.write(OP_COPY);
                    writeVarLong(out, startOld);
                    writeVarLong(out, copyLen);
                    p += len;
                    litStart = p;
                    if (p + WINDOW <= newLen) {
                        h = hashRange(newB, p, WINDOW);
                    }
                    continue;
                }
                if (p + WINDOW < newLen) {
                    h = (h - (newB[p] & 255L) * pow) * BASE + (newB[p + WINDOW] & 255L);
                }
                p++;
            }
            if (litStart < newLen) {
                out.write(OP_DATA);
                writeVarLong(out, newLen - litStart);
                out.write(newB, litStart, newLen - litStart);
            }
            out.flush();
        }
    }

    private static long hashRange(byte[] b, int off, int len) {
        long h = 0;
        for (int i = 0; i < len; i++) {
            h = h * BASE + (b[off + i] & 255L);
        }
        return h;
    }

    private static long mix(long h) {
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        return h;
    }

    private static byte[] readAll(File f) throws IOException {
        long len = f.length();
        if (len > Integer.MAX_VALUE - 8) {
            throw new IOException("file too large");
        }
        byte[] data = new byte[(int) len];
        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(new FileInputStream(f)))) {
            in.readFully(data);
        }
        return data;
    }

    private static void writeVarLong(DataOutputStream out, long v) throws IOException {
        while ((v & ~0x7FL) != 0) {
            out.write((int) ((v & 0x7F) | 0x80));
            v >>>= 7;
        }
        out.write((int) v);
    }

    private static long readVarLong(DataInputStream in) throws IOException {
        long v = 0;
        int shift = 0;
        while (true) {
            int b = in.read();
            if (b < 0) {
                throw new IOException("truncated patch");
            }
            v |= (long) (b & 0x7F) << shift;
            if ((b & 0x80) == 0) {
                return v;
            }
            shift += 7;
            if (shift > 63) {
                throw new IOException("bad varint in patch");
            }
        }
    }

}
