package com.jainz.offroad;
/**
 * Two pedals are enough: the brake turns into reverse once the car stands, the gas brakes first while it rolls back.
 * Pure Java, asked once per frame with what the thumbs or triggers say.
 */
public final class Pedals {
    public float gas, brake; private float still; private boolean rolled, down;
    public void clear() { gas = brake = still = 0; rolled = down = false; }
    /** held: the brake has another job now, winching or holding with the parking brake, and must not turn into reverse */
    public void step(Vehicle v, float g, float b, boolean held, float dt) {
        float sp = v.speed(); boolean moving = Math.abs(sp) > .45f; still = moving ? 0 : still + dt;
        if (b > .05f) { if (!down) { down = true; rolled = moving; } } else down = false;
        if (v.gearMode >= 0) {
            v.gearMode = 1; gas = g; brake = b;
            // a stop out of driving needs half a second more on the pedal, a new press while standing hardly any
            if (b > .05f && g < .05f && !held && still > (rolled ? .55f : .12f)) { v.gearMode = -1; gas = b; brake = 0; }
        } else if (g > .05f) {
            if (sp < -.45f) { gas = 0; brake = g; } else if (still > .10f || sp > 0) { v.gearMode = 1; gas = g; brake = b; } else { gas = 0; brake = Math.max(.5f, g); }
        } else { gas = held ? 0 : b; brake = held ? b : 0; }
        if (gas > 0 && v.gearMode < 0) gas *= sp < -6 ? Math.max(0, 1 - (-sp - 6) * .6f) : 1;      // no faster than 25 km/h backwards
    }
}
