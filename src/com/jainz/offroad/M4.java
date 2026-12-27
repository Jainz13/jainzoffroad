package com.jainz.offroad;
/** Column-major 4x4 matrices, the few operations needed. */
final class M4 {
    static float[] id() { float[] m = new float[16]; m[0] = m[5] = m[10] = m[15] = 1; return m; }
    static float[] mul(float[] a, float[] b) { float[] r = new float[16]; for (int c = 0; c < 4; c++) for (int i = 0; i < 4; i++) { float s = 0; for (int k = 0; k < 4; k++) s += a[k * 4 + i] * b[c * 4 + k]; r[c * 4 + i] = s; } return r; }
    static float[] persp(float fovy, float asp, float n, float f) { float t = 1 / (float) Math.tan(fovy / 2); float[] m = new float[16]; m[0] = t / asp; m[5] = t; m[10] = (f + n) / (n - f); m[11] = -1; m[14] = 2 * f * n / (n - f); return m; }
    static float[] ortho(float l, float r, float b, float t, float n, float f) { float[] m = id(); m[0] = 2 / (r - l); m[5] = 2 / (t - b); m[10] = -2 / (f - n); m[12] = -(r + l) / (r - l); m[13] = -(t + b) / (t - b); m[14] = -(f + n) / (f - n); return m; }
    static float[] look(float ex, float ey, float ez, float dx, float dy, float dz, float ux, float uy, float uz) {
        float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz); dx /= l; dy /= l; dz /= l; float sx = dy * uz - dz * uy, sy = dz * ux - dx * uz, sz = dx * uy - dy * ux; l = (float) Math.sqrt(sx * sx + sy * sy + sz * sz); sx /= l; sy /= l; sz /= l;
        float vx = sy * dz - sz * dy, vy = sz * dx - sx * dz, vz = sx * dy - sy * dx;
        return new float[]{sx, vx, -dx, 0, sy, vy, -dy, 0, sz, vz, -dz, 0, -(sx * ex + sy * ey + sz * ez), -(vx * ex + vy * ey + vz * ez), dx * ex + dy * ey + dz * ez, 1};
    }
    static float[] trans(float x, float y, float z) { float[] m = id(); m[12] = x; m[13] = y; m[14] = z; return m; }
    static float[] rx(float a) { float[] m = id(); float c = (float) Math.cos(a), s = (float) Math.sin(a); m[5] = c; m[6] = s; m[9] = -s; m[10] = c; return m; }
    static float[] ry(float a) { float[] m = id(); float c = (float) Math.cos(a), s = (float) Math.sin(a); m[0] = c; m[2] = -s; m[8] = s; m[10] = c; return m; }
    static float[] rz(float a) { float[] m = id(); float c = (float) Math.cos(a), s = (float) Math.sin(a); m[0] = c; m[1] = s; m[4] = -s; m[5] = c; return m; }
    static float[] inv(float[] m) {
        double[][] a = new double[4][8]; for (int r = 0; r < 4; r++) { for (int c = 0; c < 4; c++) a[r][c] = m[c * 4 + r]; a[r][4 + r] = 1; }
        for (int c = 0; c < 4; c++) { int p = c; for (int r = c + 1; r < 4; r++) if (Math.abs(a[r][c]) > Math.abs(a[p][c])) p = r; double[] t = a[c]; a[c] = a[p]; a[p] = t; double d = a[c][c]; for (int k = 0; k < 8; k++) a[c][k] /= d; for (int r = 0; r < 4; r++) if (r != c) { double q = a[r][c]; if (q != 0) for (int k = 0; k < 8; k++) a[r][k] -= q * a[c][k]; } }
        float[] o = new float[16]; for (int r = 0; r < 4; r++) for (int c = 0; c < 4; c++) o[c * 4 + r] = (float) a[r][4 + c]; return o;
    }
    /** six planes of what the camera sees */
    static float[] planes(float[] m) { return planes(m, new float[24]); }
    static float[] planes(float[] m, float[] p) { for (int i = 0; i < 6; i++) { int a = i / 2; float s = (i & 1) == 0 ? 1 : -1; for (int k = 0; k < 4; k++) p[i * 4 + k] = m[k * 4 + 3] + s * m[k * 4 + a]; } return p; }
    static boolean sees(float[] p, float x0, float y0, float z0, float x1, float y1, float z1) { for (int i = 0; i < 24; i += 4) if (p[i] * (p[i] > 0 ? x1 : x0) + p[i + 1] * (p[i + 1] > 0 ? y1 : y0) + p[i + 2] * (p[i + 2] > 0 ? z1 : z0) + p[i + 3] < 0) return false; return true; }
}
