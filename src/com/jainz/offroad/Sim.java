package com.jainz.offroad;
import java.util.ArrayList;
/** Steps every vehicle near the player together, so ropes and trailers stay in time. */
public final class Sim {
    public final ArrayList<Vehicle> all = new ArrayList<Vehicle>();
    public void step() { int n = all.size(); for (int i = 0; i < n; i++) for (int j = i + 1; j < n; j++) { Vehicle a = all.get(i), b = all.get(j); if (a.trailer != b && b.trailer != a) Vehicle.bump(a, b); } for (int i = 0; i < n; i++) { Vehicle a = all.get(i); if (i > 0) { Vehicle me = all.get(0); boolean tied = me.roped == a || me.trailer == a, near = Math.abs(a.p[0] - me.p[0]) + Math.abs(a.p[2] - me.p[2]) < 12; if (tied || near || a.throttle > 0 || Math.abs(a.v[0]) + Math.abs(a.v[1]) + Math.abs(a.v[2]) > .05f) a.rest = 0; else if (++a.rest > 240) { a.rest = 241; for (int k = 0; k < 3; k++) a.v[k] = a.om[k] = 0; continue; } } a.step(); } }
}
