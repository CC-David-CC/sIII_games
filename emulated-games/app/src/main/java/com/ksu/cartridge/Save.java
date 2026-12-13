// SPDX-License-Identifier: GPL-2.0-only
package com.ksu.cartridge;

import java.io.*;
import java.security.*;
import java.util.zip.CRC32;

final class Save {
    static final String AUTO = "resume", SLOT = "bookmark", RAM = "battery";
    static final int MAX = 4 * 1024 * 1024;

    static String digest(byte[] raw) {
        try {
            return hex(MessageDigest.getInstance("SHA-256").digest(raw));
        } catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }

    static String hex(byte[] digest) {
        StringBuilder b = new StringBuilder();
        for (byte v : digest) b.append(Integer.toHexString(256+(v & 255)).substring(1));
        return b.toString();
    }

    // Include cartridge, format version and purpose. Never give arbitrary bytes to the emulator.
    static void write(OutputStream stream, String cart, String kind, byte[] bytes) throws IOException {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX) throw new IOException("Size");
        DataOutputStream s = new DataOutputStream(stream);
        CRC32 crc = new CRC32();
        crc.update(bytes);
        s.writeUTF("PC1/" + cart + "/" + kind);
        s.writeInt(bytes.length);
        s.writeInt((int)crc.getValue());
        s.write(bytes);
        s.flush();
    }

    static byte[] read(InputStream stream, String cart, String kind) throws IOException {
        DataInputStream s = new DataInputStream(stream);
        if (!s.readUTF().equals("PC1/" + cart + "/" + kind)) throw new IOException("Incompatible save");
        int size = s.readInt(), expected = s.readInt();
        if (size <= 0 || size > MAX) throw new IOException("Size");
        byte[] raw = new byte[size];
        s.readFully(raw);
        CRC32 crc = new CRC32();
        crc.update(raw);
        if (s.read() != -1 || expected != (int)crc.getValue()) throw new IOException("Damaged save");
        return raw;
    }
}
