package com.jainz.offroad;
import com.badlogic.gdx.*; import com.badlogic.gdx.backends.lwjgl3.*;
/** Takes the picture memory away while loading, travelling, in the garage, driving with a job and in the menu, changes the window at the same moment, and checks that the game comes back to the same place. Run as Shot is run. */
public class LostTest {
    public static void main(String[] a) {
        Lwjgl3ApplicationConfiguration c = new Lwjgl3ApplicationConfiguration(); c.setWindowedMode(640, 360); c.useVsync(false); c.setForegroundFPS(0); c.disableAudio(true); c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30, 4, 5); c.setPreferencesConfig("/tmp/prefslost" + System.nanoTime(), Files.FileType.Absolute);
        final OffroadGame g = new OffroadGame(new Platform() { public void fatal(String t) { System.err.println("FATAL " + t); Runtime.getRuntime().halt(3); } public void log(String s) { if (!s.startsWith("step")) System.out.println("log " + s); } public String device() { return "desktop"; } }).fixed(.0333f); g.safe = true;
        new Lwjgl3Application(new ApplicationListener() { int step, n; final long t0 = System.nanoTime(); float x, z; String job;
            void lose(int w, int h) { Gdx.gl.glDeleteTexture(g.ui.tex); Gdx.graphics.setWindowedMode(w, h); g.resize(w, h); n = 0; step++; }
            public void render() { g.render(); n++; if (System.nanoTime() - t0 > 100000000000L) { System.out.println("FAILED: no end, step " + step + " state " + g.state); Runtime.getRuntime().halt(1); }
                switch (step) { case 0: if (g.state == OffroadGame.LOAD && n == 1) lose(480, 360); break; case 1: if (g.state == OffroadGame.LOAD && g.loadStep == 4) lose(720, 405); break; case 2: if (g.state == OffroadGame.TRAVEL) lose(780, 360); break;
                    case 3: if (g.state == OffroadGame.GARAGE && n > 20) lose(640, 360); break; case 4: if (g.state == OffroadGame.GARAGE && n > 20) { g.startDrive(false); g.openJobs(); g.jobs.take(g.jobs.offers.get(0)); g.state = OffroadGame.DRIVE; n = 0; step++; } break;
                    case 5: if (n > 30) { x = g.v.p[0]; z = g.v.p[2]; job = g.jobs.job.title; lose(840, 360); } break; case 6: case 7: if (g.state == OffroadGame.DRIVE && n > 20) { boolean ok = Math.hypot(g.v.p[0] - x, g.v.p[2] - z) < 2 && g.jobs.job != null && g.jobs.job.title.equals(job); System.out.println((ok ? "back on the road with the job" : "FAILED: not in the same place or no job") + ", picture " + g.r.W + "x" + g.r.H); if (!ok) Runtime.getRuntime().halt(1); if (step == 7) { System.out.println("PASSED"); Runtime.getRuntime().halt(0); } g.back = OffroadGame.DRIVE; g.state = OffroadGame.MENU; lose(640, 480); } break; }
            } public void create() { g.create(); } public void resize(int w, int h) { g.resize(w, h); } public void pause() { } public void resume() { } public void dispose() { } }, c);
    }
}
