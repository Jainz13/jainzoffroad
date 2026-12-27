package com.jainz.offroad;
import com.badlogic.gdx.*; import com.badlogic.gdx.graphics.*; import com.badlogic.gdx.backends.lwjgl3.*; import java.util.*;
/** Close pictures of every kind of surface from the bonnet: Surf OUTDIR q tod1,tod2 [names, or all] [size]. A spot is a name, x, z, yaw, look right, look up, metres ahead of the car, height. "@model" stands 7 m in front of the first such building at the place */
public class Surf {
    static final String[] SPOTS = System.getProperty("spots", "").length() > 0 ? System.getProperty("spots").split(";") : new String[0];
    public static void main(final String[] a) {
        String[] sz = (a.length > 4 ? a[4] : "880x405").split("x"); Lwjgl3ApplicationConfiguration c = new Lwjgl3ApplicationConfiguration(); c.setWindowedMode(Integer.parseInt(sz[0]), Integer.parseInt(sz[1])); c.useVsync(false); c.setForegroundFPS(0); c.disableAudio(true); c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30, 4, 5); c.setPreferencesConfig("/tmp/prefs-surf" + a[0].hashCode(), Files.FileType.Absolute);
        final OffroadGame g = new OffroadGame(new Platform() { public void fatal(String t) { System.err.println("FATAL " + t); System.exit(3); } public void log(String s) { } public String device() { return "desktop"; } public boolean canTilt() { return false; } public void tilt(TiltSteer t) { } public int edge(int i) { return 0; } }).fixed(.0333f);
        final String[] tods = a[2].split(","); final List<String> todo = new ArrayList<String>(); for (String t : tods) for (String s : SPOTS) if (a.length < 4 || a[3].equals("all") || ("," + a[3] + ",").contains("," + s.split(",")[0] + ",")) todo.add(t + "," + s);
        g.script = new Runnable() { int k = -1, fr; boolean ready; String[] s; long t0; public void run() {
            if (k < 0) { k = 0; next(); return; } if (!ready) return; g.v.s.helm[2] = s.length > 7 ? Float.parseFloat(s[7]) : 1; g.v.s.helm[1] = s.length > 8 ? Float.parseFloat(s[8]) : 1.3f; g.offIdle = 0; g.msgT = 0; g.msg = ""; g.offYaw = (float) Math.toRadians(Float.parseFloat(s[5])); g.offPitch = Float.parseFloat(s[6]); g.gasT = 0; g.kU = false; if (fr++ == 3) t0 = System.nanoTime(); if (fr < 8) return;
            Pixmap p = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight()); PixmapIO.writePNG(Gdx.files.absolute(a[0] + "/" + s[1] + "-" + s[0] + ".png"), p, 1, true); p.dispose(); System.out.printf("%s tod %s %.0f ms err %d%n", s[1], s[0], (System.nanoTime() - t0) / 4e6, Gdx.gl.glGetError()); k++; if (k >= todo.size()) Runtime.getRuntime().halt(0); next(); }
            void next() { ready = false; s = todo.get(k).split(","); g.qual = Integer.parseInt(a[1]); g.r.quality(g.quals[g.qual]); g.tod = Integer.parseInt(s[0]); g.weather = Integer.getInteger("wx", 0); g.setSky(true); g.lamps = false; g.camMode = 2; float x, z, y;
                if (s[2].startsWith("@")) { String[] q = s[2].substring(1).split(":"); x = z = y = 0; for (Places.Place p : g.jobs.places.all) if (p.s.name.equals(q[1])) for (Places.Item o : p.items) if (o.model.equals(q[0]) && x == 0) { double t = o.yaw + Math.toRadians(Float.parseFloat(s[4])); float d = Float.parseFloat(s[3]); x = o.x + (float) Math.sin(t) * d; z = o.z + (float) Math.cos(t) * d; y = (float) (t + Math.PI); } }
                else { x = Float.parseFloat(s[2]); z = Float.parseFloat(s[3]); y = (float) Math.toRadians(Float.parseFloat(s[4])); }
                final float fx = x, fz = z, fy = y; g.travel(x, z, "", new Runnable() { public void run() { g.spawnGarage(); g.startDrive(false); g.v.place(fx, fz, fy); g.camInit = false; fr = 0; ready = true; } }); } };
        new Lwjgl3Application(g, c);
    }
}
