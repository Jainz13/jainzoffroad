package com.jainz.offroad;
/** Watches one car on slopes and says, now and then, what a driver could try. Asked once per frame; answers null most of the time. */
public final class SlopeHints {
    private Vehicle v; private int stalls; private float fight, rest, brakeRest;
    public String step(Vehicle n, float dt) {
        if (n != v) { v = n; stalls = n.stalls; fight = 0; } rest -= dt; brakeRest -= dt; float sp = Math.abs(v.speed()), up = v.m[7] * v.gearMode, sand = 0, snow = 0, slip = 0; for (int i = 0; i < 4; i++) { sand += v.wheelSand[i] / 4; snow += v.wheelSnow[i] / 4; slip = Math.max(slip, Math.abs(v.slip[i])); }
        if (v.stalls != stalls) { stalls = v.stalls; rest = 20; fight = 0; return v.speed() < -.5f ? "Stalled. Hold the brake, then try low range" : "Stalled. Too steep for this gear, try low range"; }
        if (v.brakeHeat > 1.15f && sp > 2 && brakeRest <= 0) { brakeRest = 30; return v.drive == Vehicle.L4 ? "Brakes are hot and fading. Let the engine hold you" : "Brakes are hot and fading. Use low range downhill"; }
        fight = up > .13f && v.throttle > .4f && v.speed() < 1.2f && (v.bog > .5f || slip > 1.5f) ? fight + dt : Math.max(0, fight - dt * .5f); if (fight < 1.8f || rest > 0) return null;
        rest = 28; fight = 0; return v.drive != Vehicle.L4 ? v.lockers ? "Try low range for this slope" : "Try low range and lock the diffs" : !v.lockers ? "Lock the diffs for this slope" : sand > .5f ? "Sand gives way here. Back down and take a run straight up" : snow > .5f ? "Too slippery. Back down for a run, or use the winch" : "Too steep from a stand. Back down for a run, or use the winch";
    }
}
