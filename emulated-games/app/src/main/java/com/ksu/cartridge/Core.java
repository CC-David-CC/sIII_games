// SPDX-License-Identifier: GPL-2.0-only
package com.ksu.cartridge;

import java.nio.ByteBuffer;

final class Core {
    static { System.loadLibrary("cartridge"); }
    static native int boot(byte[] cart, ByteBuffer screen);
    static native int frame(int buttons, short[] sound);
    static native byte[] snapshot(boolean battery);
    static native boolean restore(byte[] data, boolean battery);
    static native void reset();
    static native boolean changed();
    static native void close();
}
