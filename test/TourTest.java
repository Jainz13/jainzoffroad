package com.jainz.offroad;
import com.badlogic.gdx.*; import com.badlogic.gdx.graphics.*; import com.badlogic.gdx.backends.lwjgl3.*; import java.util.*;
/** Goes to every place on the island and draws it looking four ways: nothing may be missing, crash or be refused by the graphics.
 *  args: from=0 to=99 q=0 w=480 h=270 tod=2 yaw=0 out=/tmp/tour (a picture of each) */
public class TourTest {
    static int bad;
    public static void main(String[] a) {
        final Map<String, String> A = new HashMap<>(); for (String s : a) A.put(s.substring(0, s.indexOf('=')), s.substring(s.indexOf('=') + 1));
        Lwjgl3ApplicationConfiguration c = new Lwjgl3ApplicationConfiguration(); c.setWindowedMode(Integer.parseInt(A.getOrDefault("w", "480")), Integer.parseInt(A.getOrDefault("h", "270"))); c.useVsync(false); c.setForegroundFPS(0); c.disableAudio(true); c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30, 4, 5); c.setPreferencesConfig("/tmp/prefs-tour" + A.getOrDefault("from", "0"), Files.FileType.Absolute);
        final OffroadGame g = new OffroadGame(new Platform() { public void fatal(String t) { System.out.println("FATAL " + t); System.out.flush(); Runtime.getRuntime().halt(3); } public void log(String s) { if (s.contains("failed") || s.contains("ERROR")) { bad++; System.out.println(s); } } public String device() { return "desktop"; } public boolean canTilt() { return false; } public void tilt(TiltSteer t) { } public int edge(int i) { return 0; } }).fixed(.0333f);
        g.script = new Runnable() { int at = Integer.parseInt(A.getOrDefault("from", "0")) - 1, fr; boolean there, go; public void run() {
            if (!go) { go = true; g.qual = Integer.parseInt(A.getOrDefault("q", "0")); g.r.quality(g.quals[g.qual]); g.tod = Integer.parseInt(A.getOrDefault("tod", "2")); g.car = 8; g.paints[8] = g.paint = 10; g.setSky(true); g.spawnGarage(); g.startDrive(false); there = true; fr = 99; }
            if (!there) return; g.offIdle = 0; g.offYaw = (A.containsKey("yaw") ? 0 : fr * 1.5708f) + (float) Math.toRadians(Float.parseFloat(A.getOrDefault("yaw", "0"))); g.msg = ""; if (fr++ < 5) return;
            if (at >= 0 && A.containsKey("out") && fr < 90) { Pixmap p = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight()); PixmapIO.writePNG(Gdx.files.absolute(A.get("out") + "/" + at + ".png"), p, 1, true); }
            int e = Gdx.gl.glGetError(); if (e != 0) { bad++; System.out.println("GL " + e + " at " + g.w.sites[at].name); }
            if (++at >= Math.min(g.w.sites.length, Integer.parseInt(A.getOrDefault("to", "99")))) { System.out.println(at + " places seen, " + (bad == 0 ? "ALL OK" : bad + " WRONG")); System.out.flush(); Runtime.getRuntime().halt(bad); }
            final Places.Place p = g.jobs.places.all[at]; there = false; System.out.print(p.s.name + ", "); System.out.flush(); g.travel(p.bx, p.bz, "", new Runnable() { public void run() { g.v.place(p.bx, p.bz, p.yaw); g.camInit = false; g.state = OffroadGame.DRIVE; there = true; fr = 0; } });
        } };
        new Lwjgl3Application(g, c);
    }
}
