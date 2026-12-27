package com.jainz.offroad;
/** Light and weather for one time of day. */
final class Env {
    String name; float[] sun = new float[3], sunCol, zen, hor, glow; float cloud, stars, disc, fogD, fogH, haze, exposure, baked, volSun, volLamp, flakes, lampMul; float sat, contrast, warm;
    private static Env of(String n, float az, float el, float[] sc, float[] z, float[] h, float[] g) { Env e = new Env(); e.name = n; double a = Math.toRadians(az), b = Math.toRadians(el); e.sun[0] = (float) (Math.cos(a) * Math.cos(b)); e.sun[1] = (float) Math.sin(b); e.sun[2] = (float) (Math.sin(a) * Math.cos(b)); e.sunCol = sc; e.zen = z; e.hor = h; e.glow = g; return e; }
    static Env[] all() {
        Env d = of("Dusk", 248, 9, new float[]{9.6f, 4.3f, 1.75f}, new float[]{.085f, .135f, .30f}, new float[]{.42f, .36f, .47f}, new float[]{1.55f, .66f, .28f});
        d.cloud = 1; d.disc = 1; d.fogD = .00085f; d.fogH = .022f; d.haze = .7f; d.exposure = .84f; d.baked = 1; d.volSun = .0042f; d.volLamp = .085f; d.flakes = 1; d.lampMul = 1; d.sat = 1.02f; d.contrast = .30f; d.warm = 1;
        Env n = of("Night", 215, 34, new float[]{.30f, .40f, .62f}, new float[]{.0065f, .011f, .026f}, new float[]{.020f, .028f, .052f}, new float[]{.034f, .045f, .075f});
        n.cloud = .7f; n.stars = .9f; n.fogD = .0012f; n.fogH = .03f; n.haze = .3f; n.exposure = 2.6f; n.baked = .0f; n.volSun = .004f; n.volLamp = .08f; n.flakes = 1; n.lampMul = .62f; n.sat = .95f; n.contrast = .25f; n.warm = .8f;
        Env b = of("Day", 200, 27, new float[]{15.5f, 13.4f, 10.6f}, new float[]{.16f, .30f, .66f}, new float[]{.62f, .74f, .92f}, new float[]{1.0f, .95f, .86f});
        b.cloud = .9f; b.disc = 1; b.fogD = .00045f; b.fogH = .02f; b.haze = .35f; b.exposure = .56f; b.baked = 0; b.volSun = .0022f; b.volLamp = .05f; b.flakes = .5f; b.lampMul = 1; b.sat = 1.03f; b.contrast = .28f; b.warm = .35f;
        return new Env[]{d, n, b};
    }
}
