package com.jainz.offroad;

import java.util.zip.CRC32;

/** The message a PS5 controller takes over Bluetooth to stiffen its triggers and shake: output report 0x31, 78 bytes.
 *  Layout as in the Linux driver hid-playstation (struct dualsense_output_report_bt) and the public DualSense notes: number, order count, tag, 47 bytes of settings, 24 empty, checksum. */
public final class PadReport {
    public static final int SIZE = 78, AT = 3, RIGHT = AT + 10, LEFT = AT + 21, OFF = 0x05, RESIST = 0x21, CLICK = 0x25, SHAKE = 0x26;
    private PadReport() { }

    /** right and left hold eleven bytes each, or null to leave that trigger as it is; heavy and light are the motors 0..255, or -1 to leave both to Android; rgb is the light bar, or -1 to leave it */
    public static byte[] build(int seq, byte[] right, byte[] left, int heavy, int light, int rgb) {
        byte[] b = new byte[SIZE]; b[0] = 0x31; b[1] = (byte) ((seq & 15) << 4); b[2] = 0x10; int use = 0;
        if (heavy >= 0 && light >= 0) { use |= 3; b[AT + 2] = (byte) Math.min(255, light); b[AT + 3] = (byte) Math.min(255, heavy); }       // the older of two ways to shake: every pad knows it and it is the stronger one
        if (right != null) { use |= 4; System.arraycopy(right, 0, b, RIGHT, 11); } if (left != null) { use |= 8; System.arraycopy(left, 0, b, LEFT, 11); }
        b[AT] = (byte) use; if (rgb >= 0) { b[AT + 1] = 4; b[AT + 44] = (byte) (rgb >> 16); b[AT + 45] = (byte) (rgb >> 8); b[AT + 46] = (byte) rgb; }
        long c = crc(b, SIZE - 4); for (int i = 0; i < 4; i++) b[SIZE - 4 + i] = (byte) (c >> 8 * i); return b;
    }
    /** checksum over the Bluetooth header 0xA2, which Android puts in front, and the first n bytes */
    public static long crc(byte[] b, int n) { CRC32 c = new CRC32(); c.update(0xA2); c.update(b, 0, n); return c.getValue(); }

    public static byte[] off() { byte[] e = new byte[11]; e[0] = OFF; return e; }
    /** push back with a strength of 0 to 8 at each tenth of the way down */
    public static byte[] resist(int[] ten) { return zones(RESIST, ten); }
    /** the same push from a point (0..9) to the end */
    public static byte[] resist(int from, int strength) { int[] t = new int[10]; for (int i = Math.max(0, from); i < 10; i++) t[i] = strength; return resist(t); }
    /** stiff between two points, then it gives way: from 2..7, to above it and at most 8, strength 1..8 */
    public static byte[] click(int from, int to, int strength) { if (strength < 1) return off(); byte[] e = new byte[11]; from = Math.max(2, Math.min(7, from)); to = Math.max(from + 1, Math.min(8, to)); int z = 1 << from | 1 << to; e[0] = CLICK; e[1] = (byte) z; e[2] = (byte) (z >> 8); e[3] = (byte) (Math.min(8, strength) - 1); return e; }
    /** beats against the finger from a point down, strength 1..8, beats a second 1..255 */
    public static byte[] shake(int from, int strength, int hz) { if (strength < 1 || hz < 1) return off(); int[] t = new int[10]; for (int i = Math.max(0, from); i < 10; i++) t[i] = strength; byte[] e = zones(SHAKE, t); e[9] = (byte) Math.min(255, hz); return e; }
    private static byte[] zones(int kind, int[] ten) { int on = 0; long f = 0; for (int i = 0; i < 10; i++) { int s = Math.max(0, Math.min(8, ten[i])); if (s > 0) { on |= 1 << i; f |= (long) (s - 1) << 3 * i; } } if (on == 0) return off(); byte[] e = new byte[11]; e[0] = (byte) kind; e[1] = (byte) on; e[2] = (byte) (on >> 8); for (int i = 0; i < 4; i++) e[3 + i] = (byte) (f >> 8 * i); return e; }

    private static final char[] HEX = "0123456789abcdef".toCharArray();
    /** the way Android's Bluetooth service wants the bytes: two letters each, no gaps */
    public static String hex(byte[] b) { char[] c = new char[b.length * 2]; for (int i = 0; i < b.length; i++) { c[i * 2] = HEX[b[i] >> 4 & 15]; c[i * 2 + 1] = HEX[b[i] & 15]; } return new String(c); }
}
