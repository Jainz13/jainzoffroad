package com.jainz.offroad;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.AudioDevice;

/** All sound is computed live: engine, tyres, wind, winch and knocks. No recordings. */
final class Sound implements Runnable {
    static final int SR = 32000; volatile float rpm = 800, load, speed, slip, snow, mud, ice, winch, whine, hit, scrape, water, rain, thunder, vol = 1; volatile int cyl = 6; volatile boolean on = true, run = true, paused; private Thread th;
    void start() { th = new Thread(this, "sound"); th.setDaemon(true); th.start(); }
    void stop() { run = false; }
    // state
    private double ph, wp, wh, th2; private float eN, lp1, lp2, lp3, lp4, hp, n1, n2, n3, n4, thud, thudP, r1, r2, r3, r4, sR = 800, sL, sSp, sSl, sW, sV; private float rn1, rn2, sRn, thE, tl1, tl2; private int seed = 12345; private final float[] fire = new float[8];
    { for (int i = 0; i < 8; i++) fire[i] = .82f + .36f * ((i * 37 % 11) / 11f); }
    private float noise() { seed ^= seed << 13; seed ^= seed >>> 17; seed ^= seed << 5; return seed * 4.6566e-10f; }
    void fill(short[] out, int n) {
        for (int i = 0; i < n; i++) {
            sR += (rpm - sR) * .0016f; sL += (load - sL) * .002f; sSp += (speed - sSp) * .001f; sSl += (slip - sSl) * .002f; sW += (winch - sW) * .002f; sV += ((on && !paused ? vol : 0) - sV) * .0008f; if (hit > 0) { thud = Math.max(thud, Math.min(1, hit)); hit = 0; }
            float s = 0, w = noise();
            // engine: a push of gas for each cylinder, rung through two exhaust resonances
            if (sR > 120) {
                double f = sR / 60.0 * cyl / 2 / SR; ph += f; int k = (int) ph; float x = (float) (ph - k); if (ph > 1e6) ph -= 1e6 - 1e6 % 8; float amp = fire[k & 7 % Math.max(1, cyl)];
                float pulse = (float) Math.exp(-x * (7 - 3.2f * sL)) * (1 - (float) Math.exp(-x * 60)); eN += (w - eN) * (.10f + .25f * sL); float src = (pulse * amp - .16f) * (1.0f) + eN * pulse * (.35f + .55f * sL);
                // clatter of a diesel at light load
                float cl = (float) Math.exp(-x * 46) * w * (.30f - .16f * sL) * (cyl == 6 ? 1 : .8f);
                float f1 = 88 + sR * .012f, f2 = 240 + sR * .05f; r1 += r2 * 2 * 3.14159f * f1 / SR; r2 += (src - r1 - r2 * .55f) * 2 * 3.14159f * f1 / SR; r3 += r4 * 2 * 3.14159f * f2 / SR; r4 += (src - r3 - r4 * .7f) * 2 * 3.14159f * f2 / SR;
                float e = r1 * .95f + r3 * (.30f + .5f * sL) + cl * .5f; float cut = .10f + .32f * sL + sR * 1.6e-5f; lp1 += (e - lp1) * cut; lp2 += (lp1 - lp2) * (cut * 1.4f); s += lp2 * (.50f + .75f * sL) * Math.min(1, sR / 500);
            }
            sRn += (rain - sRn) * .0004f; if (sRn > .01f) { rn1 += (w - rn1) * .42f; rn2 += (rn1 - rn2) * .06f; s += (rn1 - rn2) * .075f * sRn; if ((seed & 0x3fff) < 6 * sRn * 4) s += w * .10f; } if (thunder > 0) { thE = thunder; thunder = 0; } if (thE > .002f) { thE *= .99996f; tl1 += (w - tl1) * .012f; tl2 += (tl1 - tl2) * .02f; s += tl2 * 7f * thE * (.6f + .4f * (float) Math.sin(thE * 40)); }
            // gears sing in low range and at speed
            wh += whine / SR; wh -= Math.floor(wh); s += (float) Math.sin(wh * 6.28318) * .020f * Math.min(1, whine / 300);
            // ground
            n1 += (w - n1) * .20f; n2 += (n1 - n2) * .20f; float roll = Math.min(1, sSp / 16); lp3 += (w - lp3) * .5f; float crunch = (w - lp3) * (n2 > .10f ? 1 : .25f); s += n2 * roll * (.35f + mud * .5f) + crunch * snow * Math.min(1, sSp / 5) * .10f; s += (n1 - n2) * Math.min(1, sSl * .16f) * (.16f + .28f * mud) + (w - n1) * Math.min(1, sSl * .10f) * snow * .10f;
            if (ice > .3f) { lp4 += (w - lp4) * .35f; s += (w - lp4) * .02f * ice * roll; }
            n3 += (w - n3) * .035f; n4 += (n3 - n4) * .035f; s += n4 * Math.min(1, sSp * sSp / 420) * 1.5f; s += n1 * water * .22f;
            // winch motor
            if (sW > .01f) { wp += (150 + 40 * sW) / SR; wp -= Math.floor(wp); s += ((float) (wp * 2 - 1) * .055f + (float) Math.sin(wp * 12.566) * .05f) * Math.min(1, sW * 2); }
            if (thud > .002f) { thudP += (48 + 60 * thud) / SR; s += (float) Math.sin(thudP * 6.28318) * thud * .8f + n1 * thud * thud * 1.1f; thud *= 1 - 7.5f / SR * (thud > .3f ? 1.6f : 1); } s += (n1 - n2) * scrape * .55f;
            s *= .62f * sV; s = s / (1 + Math.abs(s) * .75f); hp += (s - hp) * .0045f; out[i] = (short) Math.max(-32000, Math.min(32000, (s - hp) * 29000));
        }
    }
    public void run() {
        AudioDevice d = null; try { d = Gdx.audio.newAudioDevice(SR, true); short[] b = new short[640]; while (run) { if (paused) { Thread.sleep(40); continue; } fill(b, b.length); d.writeSamples(b, 0, b.length); } } catch (Throwable e) { Gdx.app.error("sound", "off: " + e); } finally { if (d != null) try { d.dispose(); } catch (Throwable e) { /* closing anyway */ } }
    }
}
