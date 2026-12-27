package com.jainz.offroad;
/** Light and weather for one time of day. */
final class Env {
    String name; float[] sun = new float[3], sunCol, zen, hor, glow; float cloud, stars, disc, fogD, fogH, haze, exposure, baked, volSun, volLamp, flakes, lampMul, storm; float sat, contrast, warm;
    private static Env of(String n, float az, float el, float[] sc, float[] z, float[] h, float[] g) { Env e = new Env(); e.name = n; double a = Math.toRadians(az), b = Math.toRadians(el); e.sun[0] = (float) (Math.cos(a) * Math.cos(b)); e.sun[1] = (float) Math.sin(b); e.sun[2] = (float) (Math.sin(a) * Math.cos(b)); e.sunCol = sc; e.zen = z; e.hor = h; e.glow = g; return e; }
    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
    /** the same hour under heavy cloud (st) and mist (mi), both 0..1 */
    Env under(float st, float mi) {
        Env e = new Env(); e.name = name; e.sun = sun.clone(); e.sunCol = sunCol.clone(); e.zen = zen.clone(); e.hor = hor.clone(); e.glow = glow.clone(); float dim = (1 - .93f * st) * (1 - .45f * mi); float lz = zen[0] * .3f + zen[1] * .5f + zen[2] * .2f, lh = hor[0] * .3f + hor[1] * .5f + hor[2] * .2f; float[] tint = {.80f, .98f, 1.12f};
        for (int i = 0; i < 3; i++) { e.sunCol[i] *= dim; e.zen[i] = mix(zen[i], lz * 1.25f * tint[i], st * .85f); e.hor[i] = mix(hor[i], (lh * .62f + lz * .2f) * tint[i], st * .85f); e.glow[i] = mix(glow[i], hor[i] * .75f, st * .82f) * (1 - .25f * mi); e.hor[i] = mix(e.hor[i], (e.hor[0] + e.hor[1] + e.hor[2]) / 3 * (i == 2 ? 1.06f : 1), mi * .45f); }
        e.storm = st; e.cloud = cloud; e.stars = stars * (1 - st) * (1 - mi); e.disc = disc * (1 - st) * (1 - .8f * mi); e.fogD = fogD * (1 + 2.6f * st + 1.2f * mi); e.fogH = fogH * (1 - .55f * st); e.haze = haze * (1 - .8f * st); e.exposure = exposure * (1 + .55f * st + .10f * mi); e.baked = baked; e.volSun = volSun * (1 - st) * (1 + 1.2f * mi); e.volLamp = volLamp * (1 - .72f * st) * (1 - .35f * mi); e.flakes = flakes * (1 + 1.4f * st); e.lampMul = lampMul; e.sat = sat * (1 - .20f * st - .06f * mi); e.contrast = contrast + .07f * st; e.warm = mix(warm, -.35f, st * .8f); return e;
    }
    static Env[] all() {
        Env d = of("Dusk", 248, 9, new float[]{8.6f, 5.0f, 2.65f}, new float[]{.135f, .185f, .285f}, new float[]{.50f, .47f, .46f}, new float[]{1.22f, .70f, .38f});
        d.cloud = 1; d.disc = 1; d.fogD = .00085f; d.fogH = .022f; d.haze = .7f; d.exposure = .84f; d.baked = 1; d.volSun = .0042f; d.volLamp = .085f; d.flakes = 1; d.lampMul = .55f; d.sat = .94f; d.contrast = .18f; d.warm = .30f;
        Env n = of("Night", 215, 34, new float[]{.30f, .40f, .62f}, new float[]{.0065f, .011f, .026f}, new float[]{.020f, .028f, .052f}, new float[]{.034f, .045f, .075f});
        n.cloud = .7f; n.stars = .9f; n.fogD = .0012f; n.fogH = .03f; n.haze = .3f; n.exposure = 2.6f; n.baked = .0f; n.volSun = .004f; n.volLamp = .08f; n.flakes = 1; n.lampMul = .62f; n.sat = .95f; n.contrast = .18f; n.warm = .5f;
        Env b = of("Day", 200, 27, new float[]{15.5f, 13.4f, 10.6f}, new float[]{.125f, .285f, .74f}, new float[]{.52f, .70f, .98f}, new float[]{.98f, .97f, .92f});
        b.cloud = .55f; b.disc = 1; b.fogD = .00045f; b.fogH = .02f; b.haze = .35f; b.exposure = .56f; b.baked = 0; b.volSun = .0022f; b.volLamp = .05f; b.flakes = .5f; b.lampMul = .30f; b.sat = .96f; b.contrast = .18f; b.warm = .10f;
        return new Env[]{d, n, b};
    }
}
