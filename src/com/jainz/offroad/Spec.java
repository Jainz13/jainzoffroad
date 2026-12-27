package com.jainz.offroad;

/** Numbers that make one vehicle different from another. Body axes: x left, y up, z forward; origin at the centre of mass. */
public final class Spec {
    public String id, name, blurb;
    public float mass, ix, iy, iz;               // kg, kg m2 (pitch, yaw, roll)
    public float wheelbase, zFront, track, hubY; // hubY: hub height below the centre of mass at rest, negative
    public float R, W, wheelI, unsprung;
    public float kF, kR, cF, cR, droop, bump, arbF, arbR;
    public float[] curve;                        // engine torque at 0,500,1000... rpm
    public float redline, idle;
    public float[] gears; public float reverse, fin, low;
    public float lock, brakeN, drag;
    public float fuelL, winchN;
    public float length, width, height, belly;   // body box; belly: underside height relative to the centre of mass
    public float zBack;                          // rear end
    public float intakeY;                        // air intake above the centre of mass
    public float[] pts;                          // points of the body that can touch the ground
    public float bonnetY, bonnetZ;
    public float[] helm;                         // middle of the steering wheel
    public float eyeY() { return helm[1] + .30f; } public float eyeZ() { return helm[2] - .42f; }   // where the driver's eyes are, at helm[0] across
    public float bedY, bedZ;                     // where goods lie on an open bed; bedZ 0: it has no bed
    public float gripMud, gripSnow, gripSand;    // extra bite of better tyres, 0: the standard ones
    public float rope = 30, winchV = .75f, guard = 1, tough = 1, quick = 1;   // winch rope, m, and winding speed, m/s; how much of a blow from below does harm, how much of any blow, how fast the wheels turn to the side
    public float rollLoss = 1;                   // how much a rolling tyre holds back at speed; below 1 for road tyres that run cool
    public boolean mudTyres, snorkel, bigWinch, plate;   // parts from the workshop that show on the vehicle
    public int price;                            // what the garage asks for it; 0: it is yours from the start
    public Makers.Maker maker() { return Makers.of(id); }
    public float zRear() { return zFront - wheelbase; }

    private static float[] box(float hw, float f, float b, float under, float bump, float top, float zF, float zR) {
        return new float[]{
            // underside
            hw * .45f, under, zF, -hw * .45f, under, zF, 0, under, (zF + zR) / 2, hw * .8f, under + .06f, (zF + zR) / 2 + .55f, -hw * .8f, under + .06f, (zF + zR) / 2 + .55f,
            hw * .8f, under + .06f, (zF + zR) / 2 - .55f, -hw * .8f, under + .06f, (zF + zR) / 2 - .55f, 0, under, zR + .5f,
            // bumpers
            hw * .85f, bump, f, 0, bump - .03f, f, -hw * .85f, bump, f, hw * .85f, bump, b, 0, bump, b, -hw * .85f, bump, b,
            // corners and roof
            hw, bump + .45f, f - .1f, -hw, bump + .45f, f - .1f, hw, bump + .5f, b + .05f, -hw, bump + .5f, b + .05f,
            hw * .8f, top, .35f, -hw * .8f, top, .35f, hw * .8f, top, -.9f, -hw * .8f, top, -.9f, hw, bump + .4f, 0, -hw, bump + .4f, 0};
    }

    /** Long boxy family 4x4: heavy, soft, lots of travel. */
    public static Spec suv() {
        Spec s = new Spec(); s.id = "suv"; s.name = "Kumado"; s.blurb = "Long, soft and steady diesel SUV. Somebody's uncle has one and will tell you about it.";
        s.mass = 2380; s.ix = 3500; s.iy = 3950; s.iz = 980;
        s.wheelbase = 2.80f; s.zFront = 1.32f; s.track = 1.60f; s.hubY = -.36f;
        s.R = .415f; s.W = .285f; s.wheelI = 2.6f; s.unsprung = 62;
        s.kF = 33e3f; s.kR = 35e3f; s.cF = 3300; s.cR = 3400; s.droop = .17f; s.bump = .13f; s.arbF = 6e3f; s.arbR = 2e3f;
        s.curve = new float[]{0, 210, 330, 470, 510, 505, 480, 440, 380, 250, 0}; s.redline = 4300; s.idle = 760;
        s.gears = new float[]{3.75f, 2.12f, 1.38f, 1.0f, .74f}; s.reverse = 3.6f; s.fin = 4.1f; s.low = 2.55f;
        s.lock = .60f; s.brakeN = 5200; s.drag = .62f; s.fuelL = 90; s.winchN = 42e3f;
        s.length = 4.85f; s.width = 1.92f; s.height = 1.95f; s.belly = -.42f; s.zBack = -2.44f; s.intakeY = .28f;
        s.pts = box(.94f, 2.30f, -2.44f, -.46f, -.26f, 1.12f, s.zFront, s.zRear()); s.bonnetY = .62f; s.bonnetZ = .55f;
        s.helm = new float[]{.36f, .45f, .12f};
        return s;
    }
    /** Double-cab pickup: longer, stiff at the back and light over the rear wheels. */
    public static Spec pickup() {
        Spec s = new Spec(); s.id = "pickup"; s.name = "Takibi"; s.blurb = "Tall tyres and a snorkel. The empty tail is light and likes to dance, so load it up.";
        s.mass = 2060; s.ix = 3500; s.iy = 3800; s.iz = 800;
        s.wheelbase = 3.10f; s.zFront = 1.34f; s.track = 1.58f; s.hubY = -.35f;
        s.R = .43f; s.W = .275f; s.wheelI = 2.7f; s.unsprung = 58;
        s.kF = 32e3f; s.kR = 41e3f; s.cF = 3000; s.cR = 3200; s.droop = .14f; s.bump = .13f; s.arbF = 9e3f; s.arbR = 0;
        s.curve = new float[]{0, 180, 290, 410, 450, 450, 430, 400, 340, 210, 0}; s.redline = 4400; s.idle = 780;
        s.gears = new float[]{3.95f, 2.25f, 1.42f, 1.0f, .76f}; s.reverse = 3.8f; s.fin = 4.1f; s.low = 2.57f;
        s.lock = .58f; s.brakeN = 4700; s.drag = .60f; s.fuelL = 80; s.winchN = 40e3f;
        s.length = 5.25f; s.width = 1.86f; s.height = 1.88f; s.belly = -.40f; s.zBack = -2.88f; s.intakeY = 1.05f;
        s.pts = box(.91f, 2.28f, -2.88f, -.44f, -.22f, 1.08f, s.zFront, s.zRear()); s.bonnetY = .60f; s.bonnetZ = .55f;
        // a pickup has no roof over the bed
        for (int i = 0; i < s.pts.length; i += 3) if (s.pts[i + 1] == 1.08f && s.pts[i + 2] < 0) s.pts[i + 2] = -.55f;
        s.helm = new float[]{.35f, .455f, .20f}; s.bedY = .02f; s.bedZ = -1.85f;
        return s;
    }
    /** Small light 4x4: short, narrow, little power, floats over snow. */
    public static Spec mini() {
        Spec s = new Spec(); s.id = "mini"; s.name = "Mameko"; s.blurb = "Tiny and light, so it skips over mud and snow. Little power, endless opinions.";
        s.mass = 1140; s.ix = 1080; s.iy = 1180; s.iz = 380;
        s.wheelbase = 2.25f; s.zFront = 1.06f; s.track = 1.42f; s.hubY = -.33f;
        s.R = .37f; s.W = .215f; s.wheelI = 1.4f; s.unsprung = 38;
        s.kF = 19e3f; s.kR = 20e3f; s.cF = 1650; s.cR = 1700; s.droop = .16f; s.bump = .12f; s.arbF = 2.5e3f; s.arbR = 0;
        s.curve = new float[]{0, 60, 95, 112, 122, 128, 130, 132, 133, 130, 124, 112, 90, 0}; s.redline = 6100; s.idle = 850;
        s.gears = new float[]{4.42f, 2.50f, 1.50f, 1.0f, .80f}; s.reverse = 4.3f; s.fin = 4.3f; s.low = 2.2f;
        s.lock = .64f; s.brakeN = 2600; s.drag = .50f; s.fuelL = 40; s.winchN = 24e3f;
        s.length = 3.55f; s.width = 1.62f; s.height = 1.75f; s.belly = -.36f; s.zBack = -1.82f; s.intakeY = .22f;
        s.pts = box(.80f, 1.70f, -1.82f, -.38f, -.20f, 1.02f, s.zFront, s.zRear()); s.bonnetY = .60f; s.bonnetZ = 1.02f;
        s.helm = new float[]{.30f, .39f, 0};
        return s;
    }
    /** Short three-door 4x4: quick, nimble, steep at both ends, thirsty. */
    public static Spec shorty() {
        Spec s = new Spec(); s.id = "short"; s.name = "Kogarashi"; s.blurb = "Short, lively V6, quick to turn. Thinks every car park is a rally stage."; s.price = 2800;
        s.mass = 1790; s.ix = 2050; s.iy = 2300; s.iz = 700;
        s.wheelbase = 2.42f; s.zFront = 1.15f; s.track = 1.52f; s.hubY = -.34f;
        s.R = .40f; s.W = .285f; s.wheelI = 2.2f; s.unsprung = 52;
        s.kF = 28e3f; s.kR = 29e3f; s.cF = 2800; s.cR = 2900; s.droop = .15f; s.bump = .12f; s.arbF = 8e3f; s.arbR = 4e3f;
        s.curve = new float[]{0, 130, 190, 235, 262, 282, 296, 304, 300, 288, 265, 225, 0}; s.redline = 5800; s.idle = 800;
        s.gears = new float[]{4.05f, 2.30f, 1.45f, 1.0f, .75f}; s.reverse = 3.9f; s.fin = 4.6f; s.low = 2.45f;
        s.lock = .64f; s.brakeN = 4300; s.drag = .52f; s.fuelL = 70; s.winchN = 36e3f;
        s.length = 4.18f; s.width = 1.86f; s.height = 1.87f; s.belly = -.40f; s.zBack = -2.06f; s.intakeY = .26f;
        s.pts = box(.92f, 2.08f, -2.04f, -.42f, -.22f, 1.10f, s.zFront, s.zRear()); s.bonnetY = .58f; s.bonnetZ = .60f; s.helm = new float[]{.34f, .465f, .10f};
        return s;
    }
    /** Tall work wagon: slow and heavy, narrow tyres that cut down to firm ground, a very big tank. */
    public static Spec wagon() {
        Spec s = new Spec(); s.id = "wagon"; s.name = "Ganseki"; s.blurb = "Slow, strong, huge tank. Narrow tyres dig down to firm ground. Top speed is a rumour."; s.price = 4600;
        s.mass = 2290; s.ix = 3300; s.iy = 3600; s.iz = 980;
        s.wheelbase = 2.73f; s.zFront = 1.30f; s.track = 1.52f; s.hubY = -.38f;
        s.R = .42f; s.W = .235f; s.wheelI = 2.5f; s.unsprung = 64;
        s.kF = 38e3f; s.kR = 41e3f; s.cF = 3500; s.cR = 3700; s.droop = .15f; s.bump = .13f; s.arbF = 5e3f; s.arbR = 0;
        s.curve = new float[]{0, 330, 430, 490, 500, 480, 440, 380, 270, 0}; s.redline = 3900; s.idle = 650;
        s.gears = new float[]{4.45f, 2.45f, 1.45f, 1.0f, .82f}; s.reverse = 4.4f; s.fin = 4.1f; s.low = 2.6f;
        s.lock = .56f; s.brakeN = 4900; s.drag = .74f; s.fuelL = 150; s.winchN = 48e3f;
        s.length = 4.66f; s.width = 1.80f; s.height = 2.12f; s.belly = -.40f; s.zBack = -2.36f; s.intakeY = 1.18f;
        s.pts = box(.88f, 2.25f, -2.36f, -.44f, -.22f, 1.17f, s.zFront, s.zRear()); s.bonnetY = .62f; s.bonnetZ = .55f; s.helm = new float[]{.34f, .46f, .26f};
        return s;
    }
    /** Heavy work pickup: pulls anything, sinks in soft ground, needs room to turn. */
    public static Spec heavy() {
        Spec s = new Spec(); s.id = "heavy"; s.name = "Omoni"; s.blurb = "Pulls the most and turns the least. Sinks deep in mud and stays calm about it."; s.price = 6800;
        s.mass = 3250; s.ix = 6900; s.iy = 7500; s.iz = 1650;
        s.wheelbase = 3.52f; s.zFront = 1.62f; s.track = 1.66f; s.hubY = -.47f;
        s.R = .48f; s.W = .31f; s.wheelI = 4.0f; s.unsprung = 84;
        s.kF = 52e3f; s.kR = 66e3f; s.cF = 5000; s.cR = 5600; s.droop = .14f; s.bump = .13f; s.arbF = 14e3f; s.arbR = 4e3f;
        s.curve = new float[]{0, 380, 590, 760, 800, 770, 710, 610, 420, 0}; s.redline = 3700; s.idle = 620;
        s.gears = new float[]{4.6f, 2.6f, 1.55f, 1.0f, .76f}; s.reverse = 4.5f; s.fin = 4.3f; s.low = 2.72f;
        s.lock = .54f; s.brakeN = 7600; s.drag = .95f; s.fuelL = 130; s.winchN = 62e3f;
        s.length = 5.94f; s.width = 1.98f; s.height = 2.15f; s.belly = -.40f; s.zBack = -3.18f; s.intakeY = .62f;
        s.pts = box(.96f, 2.70f, -3.18f, -.44f, -.24f, 1.16f, s.zFront, s.zRear()); s.bonnetY = .70f; s.bonnetZ = .75f; s.helm = new float[]{.38f, .495f, .45f}; s.bedY = .23f; s.bedZ = -2.28f;
        for (int i = 0; i < s.pts.length; i += 3) if (s.pts[i + 1] == 1.16f && s.pts[i + 2] < 0) s.pts[i + 2] = -.80f;
        return s;
    }
    /** Comfortable five-door: soft, quick and quiet on roads, less room below than the work vehicles. */
    public static Spec comfy() {
        Spec s = new Spec(); s.id = "comfy"; s.name = "Hidamari"; s.blurb = "Soft and quick on roads, sits a little low. Considers gravel an adventure."; s.price = 3600;
        s.mass = 1960; s.ix = 2800; s.iy = 3150; s.iz = 820;
        s.wheelbase = 2.80f; s.zFront = 1.33f; s.track = 1.60f; s.hubY = -.355f;
        s.R = .39f; s.W = .260f; s.wheelI = 2.0f; s.unsprung = 46;
        s.kF = 26e3f; s.kR = 27e3f; s.cF = 2900; s.cR = 3000; s.droop = .14f; s.bump = .13f; s.arbF = 12e3f; s.arbR = 8e3f;
        s.curve = new float[]{0, 190, 310, 400, 430, 435, 430, 415, 385, 340, 260, 0}; s.redline = 5000; s.idle = 720;
        s.gears = new float[]{4.1f, 2.35f, 1.52f, 1.10f, .82f, .64f}; s.reverse = 3.8f; s.fin = 3.9f; s.low = 2.35f;
        s.lock = .61f; s.brakeN = 5400; s.drag = .44f; s.fuelL = 75; s.winchN = 36e3f;
        s.length = 4.70f; s.width = 1.90f; s.height = 1.77f; s.belly = -.38f; s.zBack = -2.44f; s.intakeY = .28f;
        s.pts = box(.91f, 2.26f, -2.44f, -.42f, -.22f, 1.00f, s.zFront, s.zRear()); s.bonnetY = .47f; s.bonnetZ = .62f; s.helm = new float[]{.36f, .455f, .22f};
        return s;
    }
    /** Big heavy wagon: wide, tall, three rows of seats, pulls hard and drinks a lot. */
    public static Spec grand() {
        Spec s = new Spec(); s.id = "grand"; s.name = "Taiju"; s.blurb = "Mighty diesel and three rows of seats. Wide, heavy, thirsty. Fits most villages."; s.price = 8400;
        s.mass = 2860; s.ix = 4900; s.iy = 5500; s.iz = 1420;
        s.wheelbase = 3.02f; s.zFront = 1.46f; s.track = 1.70f; s.hubY = -.445f;
        s.R = .455f; s.W = .300f; s.wheelI = 3.4f; s.unsprung = 74;
        s.kF = 42e3f; s.kR = 46e3f; s.cF = 4300; s.cR = 4600; s.droop = .17f; s.bump = .14f; s.arbF = 12e3f; s.arbR = 5e3f;
        s.curve = new float[]{0, 340, 540, 690, 710, 690, 650, 580, 470, 300, 0}; s.redline = 4300; s.idle = 660;
        s.gears = new float[]{4.0f, 2.30f, 1.48f, 1.0f, .76f}; s.reverse = 3.9f; s.fin = 4.1f; s.low = 2.65f;
        s.lock = .56f; s.brakeN = 6800; s.drag = .88f; s.fuelL = 110; s.winchN = 54e3f;
        s.length = 5.36f; s.width = 2.06f; s.height = 2.10f; s.belly = -.42f; s.zBack = -2.76f; s.intakeY = .40f;
        s.pts = box(.98f, 2.54f, -2.74f, -.46f, -.26f, 1.16f, s.zFront, s.zRear()); s.bonnetY = .50f; s.bonnetZ = .80f; s.helm = new float[]{.40f, .475f, .40f};
        return s;
    }
    /** The player's own car: a long five-door with a big petrol V6 and independent springs all round, calm at any speed. Its numbers are public figures for a car of this size, see README.md. */
    public static Spec own() {
        Spec s = new Spec(); s.id = "own"; s.name = "Yamaneko"; s.blurb = "Seven leather seats and a smooth V6. Expects to win every rally, with the shopping on board.";
        s.mass = 2215; s.ix = 3300; s.iy = 3700; s.iz = 900;
        s.wheelbase = 2.78f; s.zFront = 1.30f; s.track = 1.57f; s.hubY = -.362f;
        s.R = .388f; s.W = .265f; s.wheelI = 2.0f; s.unsprung = 48;
        s.kF = 28e3f; s.kR = 30e3f; s.cF = 3150; s.cR = 3250; s.droop = .15f; s.bump = .13f; s.arbF = 12e3f; s.arbR = 7e3f;
        s.curve = new float[]{0, 165, 228, 272, 304, 325, 329, 324, 318, 313, 308, 303, 297, 262, 0}; s.redline = 6300; s.idle = 700;   // 329 Nm near 2750, 250 hp at 6000
        s.gears = new float[]{3.789f, 2.057f, 1.421f, 1.0f, .731f}; s.reverse = 3.865f; s.fin = 4.300f; s.low = 1.900f;
        s.lock = .62f; s.brakeN = 5600; s.drag = .20f; s.fuelL = 88; s.winchN = 40e3f; s.quick = 1.12f; s.rollLoss = .15f;
        s.length = 4.90f; s.width = 1.875f; s.height = 1.87f; s.belly = -.40f; s.zBack = -2.77f; s.intakeY = .30f;
        s.pts = box(.90f, 2.12f, -2.60f, -.44f, -.25f, 1.04f, s.zFront, s.zRear()); s.bonnetY = .50f; s.bonnetZ = .72f; s.helm = new float[]{.37f, .457f, .235f};
        return s;
    }
    /** Two-axle flatbed trailer. The coupling is at its front end. */
    public static Spec trailer() {
        Spec s = new Spec(); s.id = "trailer"; s.name = "Trailer"; s.mass = 900; s.ix = 1900; s.iy = 2050; s.iz = 620; s.wheelbase = .92f; s.zFront = .28f; s.track = 1.78f; s.hubY = -.26f; s.R = .36f; s.W = .235f; s.wheelI = 1.3f; s.unsprung = 34;
        s.kF = 18e3f; s.kR = 18e3f; s.cF = 2600; s.cR = 2600; s.droop = .13f; s.bump = .15f; s.arbF = s.arbR = 12e3f; s.curve = new float[]{0, 0}; s.redline = 1000; s.gears = new float[]{1}; s.fin = s.low = s.reverse = 1; s.brakeN = 2600; s.drag = .7f; s.winchN = 1; s.fuelL = 1;
        s.length = 5.45f; s.width = 2.0f; s.height = .8f; s.belly = -.12f; s.zBack = -2.35f; s.intakeY = 9; s.pts = new float[]{.95f, -.10f, 1.6f, -.95f, -.10f, 1.6f, .95f, -.12f, -2.3f, -.95f, -.12f, -2.3f, 0, -.50f, 2.55f, 0, -.12f, 0, .95f, .05f, 1.65f, -.95f, .05f, 1.65f, .95f, 0, -2.35f, -.95f, 0, -2.35f, 0, 0, -2.35f, .95f, .35f, 0, -.95f, .35f, 0}; return s;
    }
    public float wide = 1, push;                 // heavy trailers: how much better their many tyres carry on soft ground; what the helper motors in their hubs add, share of the pull a slope asks for
    /** Heavy trailers for the big loads: a low-loader with its deck between the wheels, and a flatbed on two close axles. Couplings as high as on the small one. */
    public static Spec heavyTrailer(boolean low) {
        Spec s = trailer(); s.id = low ? "tr_low" : "tr_tan"; s.name = low ? "Low-loader" : "Heavy trailer"; s.mass = low ? 1450 : 1400; s.ix = 4300; s.iy = 4700; s.iz = 1100; s.wheelbase = 1.0f; s.zFront = .30f; s.track = low ? 2.16f : 1.86f; s.R = low ? .34f : .37f; s.hubY = s.R - .62f; s.W = .34f; s.wheelI = 2.4f; s.unsprung = 75;
        s.kF = s.kR = 30e3f; s.cF = s.cR = 3300; s.droop = .10f; s.bump = .11f; s.arbF = s.arbR = 26e3f; s.brakeN = 4600; s.drag = 1.1f; s.length = low ? 6.30f : 6.50f; s.width = low ? 2.34f : 2.16f; s.height = 1.1f; s.belly = -.24f; s.zBack = low ? -2.90f : -3.00f; s.wide = 1.7f; s.push = .55f;
        float w = low ? .9f : 1.05f, d = low ? -.28f : .12f, f = low ? 2.05f : 2.30f, b = s.zBack; s.pts = new float[]{w, d, f, -w, d, f, w, d, b, -w, d, b, 0, -.50f, s.zBack + s.length - .5f, 0, d, 0, w, d + .1f, f, -w, d + .1f, f, w, d + .1f, b, -w, d + .1f, b, 0, d + .1f, b, w, d + .3f, 0, -w, d + .3f, 0}; return s;
    }
    /** Cab-over delivery lorry: heavy and helpless off the road. */
    public static Spec lorry() {
        Spec s = new Spec(); s.id = "lorry"; s.name = "Lorry"; s.mass = 4700; s.ix = 12500; s.iy = 13500; s.iz = 4200; s.wheelbase = 3.75f; s.zFront = 1.95f; s.track = 1.80f; s.hubY = -.55f; s.R = .44f; s.W = .25f; s.wheelI = 4.5f; s.unsprung = 95;
        s.kF = 105e3f; s.kR = 125e3f; s.cF = 9000; s.cR = 9500; s.droop = .10f; s.bump = .11f; s.arbF = 25e3f; s.arbR = 20e3f; s.curve = new float[]{0, 260, 430, 560, 580, 540, 430, 0}; s.redline = 2900; s.idle = 650; s.gears = new float[]{5.4f, 3.2f, 1.9f, 1.25f, 1f}; s.reverse = 5; s.fin = 4.6f; s.low = 1; s.lock = .62f; s.brakeN = 11000; s.drag = 2.2f; s.fuelL = 100; s.winchN = 1;
        s.length = 6.35f; s.width = 2.12f; s.height = 2.9f; s.belly = -.42f; s.zBack = -3.25f; s.intakeY = .6f; s.pts = box(1.02f, 3.10f, -3.25f, -.45f, -.35f, 1.95f, s.zFront, s.zRear()); s.bonnetY = 1; s.bonnetZ = 2; return s;
    }
    public static Spec[] all() { Spec[] a = {suv(), pickup(), mini(), shorty(), wagon(), heavy(), comfy(), grand(), own()}; for (Spec s : a) Makers.tune(s); return a; }
}
