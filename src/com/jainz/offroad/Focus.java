package com.jainz.offroad;

/** Moves a highlight between the buttons of a page. The boxes are the same ones a finger can hit: the page's touch code is asked once a frame with a finger that is nowhere, and every box it looks at is noted here (see OffroadGame.in). */
final class Focus {
    static final int MOST = 160; final float[] b = new float[MOST * 4]; int n; boolean asking; float x, y, w, h; boolean on;
    void clear() { n = 0; }
    void add(float bx, float by, float bw, float bh) { if (n >= MOST || bw < 8 || bh < 8) return; for (int i = 0; i < n * 4; i += 4) if (Math.abs(b[i] - bx) + Math.abs(b[i + 1] - by) + Math.abs(b[i + 2] - bw) + Math.abs(b[i + 3] - bh) < 4) return; int k = n++ * 4; b[k] = bx; b[k + 1] = by; b[k + 2] = bw; b[k + 3] = bh; }
    private void set(int i) { x = b[i * 4]; y = b[i * 4 + 1]; w = b[i * 4 + 2]; h = b[i * 4 + 3]; }
    float midX() { return x + w / 2; } float midY() { return y + h / 2; }
    /** the box nearest to a point becomes the one */
    void near(float px, float py) { int k = -1; float bd = 1e9f; for (int i = 0; i < n; i++) { float dx = Math.max(0, Math.abs(px - b[i * 4] - b[i * 4 + 2] / 2) - b[i * 4 + 2] / 2), dy = Math.max(0, Math.abs(py - b[i * 4 + 1] - b[i * 4 + 3] / 2) - b[i * 4 + 3] / 2), d = (float) Math.hypot(dx, dy) * 100 + (float) Math.hypot(px - b[i * 4] - b[i * 4 + 2] / 2, py - b[i * 4 + 1] - b[i * 4 + 3] / 2); if (d < bd) { bd = d; k = i; } } on = k >= 0; if (on) set(k); }
    /** the page may have changed since the last frame: stay on the box that is still there */
    void keep() { near(midX(), midY()); }
    /** the box under a point, or -1 */
    int at(float px, float py, float most) { for (int i = 0; i < n; i++) if (b[i * 4 + 2] < most && px >= b[i * 4] && px <= b[i * 4] + b[i * 4 + 2] && py >= b[i * 4 + 1] && py <= b[i * 4 + 1] + b[i * 4 + 3]) { set(i); return i; } return -1; }
    /** one step in a direction: the closest box on that side, preferring one straight ahead. False when there is none */
    boolean move(int dx, int dy, float most) {
        int k = -1; float bd = 1e9f, cx = midX(), cy = midY(); for (int i = 0; i < n; i++) {
            float bx = b[i * 4], by = b[i * 4 + 1], bw = b[i * 4 + 2], bh = b[i * 4 + 3]; if (bw >= most) continue; float mx = bx + bw / 2, my = by + bh / 2, along = (mx - cx) * dx + (my - cy) * dy; float gap = dx != 0 ? dx > 0 ? bx - x - w : x - bx - bw : dy > 0 ? by - y - h : y - by - bh; if (along < 6 || gap < -.5f * Math.min(dx != 0 ? w : h, dx != 0 ? bw : bh)) continue;
            float apart = dx != 0 ? Math.max(0, Math.max(by - y - h, y - by - bh)) : Math.max(0, Math.max(bx - x - w, x - bx - bw)), off = dx != 0 ? Math.abs(my - cy) : Math.abs(mx - cx), d = Math.max(0, gap) + apart * 3 + off * .25f + (apart > 0 ? 60 : 0); if (d < bd) { bd = d; k = i; }
        }
        if (k < 0) return false; set(k); return true;
    }
}
