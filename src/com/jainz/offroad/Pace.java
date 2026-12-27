package com.jainz.offroad;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.*;
import java.nio.IntBuffer;
/** Keeps an even frame rate: measures how long the graphics chip works, draws fewer pixels when it can't keep up and more again when there is room. */
final class Pace {
    static final float[] STEP = {1, .92f, .84f, .76f, .68f, .60f, .54f}; private static final int TIME = 0x88BF, READY = 0x8867, BROKEN = 0x8FBB;
    /** set from outside: 0 cool, 1 warm, 2 hot. slow: 60 a second is too much here even with the fewest pixels */
    volatile int heat; volatile boolean slow; /** how many steps down from the chosen frame rate */ volatile int less; private final GL30 g; private boolean timer, open; private final boolean es; private final int[] q = new int[4]; private int head, tail, bad, at; float gpu, ms = 16.7f; private float late, room, calm = 5000, since = 1e6f, slowFor; private final IntBuffer ib = com.badlogic.gdx.utils.BufferUtils.newIntBuffer(4);
    Pace(GL30 g) { this.g = g; es = Gdx.graphics.supportsExtension("GL_EXT_disjoint_timer_query"); timer = es || Gdx.graphics.supportsExtension("GL_ARB_timer_query"); if (timer) { ib.clear(); g.glGenQueries(4, ib); for (int i = 0; i < 4; i++) q[i] = ib.get(i); timer = g.glGetError() == 0; } }
    boolean measures() { return timer; }
    void begin() {
        if (open) end(); if (!timer) return; while (tail < head) { ib.clear(); g.glGetQueryObjectuiv(q[tail & 3], READY, ib); if (ib.get(0) == 0) break; ib.clear(); g.glGetQueryObjectuiv(q[tail & 3], GL30.GL_QUERY_RESULT, ib); float v = (ib.get(0) & 0xffffffffL) / 1e6f; tail++; boolean ok = v > .05f && v < 900; if (es) { ib.clear(); g.glGetIntegerv(BROKEN, ib); if (ib.get(0) != 0) continue; } if (ok) { gpu += (v - gpu) * (gpu == 0 ? 1 : .1f); bad = 0; } else if (++bad > 30) { timer = false; gpu = 0; return; } }
        if (head - tail >= 4) return; if (head == 0) GLX.calm(); g.glBeginQuery(TIME, q[head & 3]); if (head == 0 && g.glGetError() != 0) { timer = false; return; } open = true;
    }
    void end() { if (open) { g.glEndQuery(TIME); head++; open = false; } }
    /** another frame rate was chosen: find out again what this phone can do */
    void fresh() { slow = false; less = at = 0; slowFor = late = room = since = 0; calm = 5000; }
    private void go(Renderer r, int to) { at = Math.max(0, Math.min(STEP.length - 1, to)); r.dynScale = STEP[at]; late = room = since = 0; if (gpu > 0) gpu = 0; }
    /** once a frame while driving: how long it took, and how long it may take */
    void adapt(Renderer r, float took, float may) {
        if (r.dynScale != STEP[at]) at = 0; ms += (Math.min(100, took) - ms) * .05f; since += took; if (since < 700) return; int least = heat == 0 ? 0 : 1; boolean full = !timer || gpu == 0 || gpu > may * .72f;   // otherwise the processor is what holds it up, and fewer pixels would not help
        late = ms > may * 1.14f ? late + took : 0; if (at < least) { go(r, least); return; }
        if (late > 900 && full && at < STEP.length - 1) { calm = since < 9000 ? Math.min(240000, calm * 2) : calm; go(r, at + (gpu > may * 1.5f || (!timer && ms > may * 1.6f) ? 2 : 1)); return; }
        if (late > 5000 && (at == STEP.length - 1 || !full)) { slow = true; less = Math.min(2, less + 1); slowFor = 0; late = 0; } if (slow && (slowFor += took) > 300000) { slow = false; less = 0; slowFor = 0; }
        if (at > least) { float k = STEP[at - 1] / STEP[at]; boolean fits = timer && gpu > 0 ? gpu * k * k < may * .66f : ms < may * 1.04f; room = fits && late == 0 ? room + took : 0; if (room > (timer ? calm : calm * 5)) { go(r, at - 1); } }
        if (since > 60000) calm = Math.max(5000, calm * .999f);
    }
}
