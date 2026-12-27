package com.jainz.offroad;
import com.badlogic.gdx.*; import com.badlogic.gdx.graphics.*; import com.badlogic.gdx.backends.lwjgl3.*; import java.util.*;
/** Draws every page at every screen size in one run, by changing the window while the game runs, and names text that leaves the screen or runs into other text. Started by tools/pages.sh */
public class Pages {
    static final String[] PAGE = {"garage", "buy", "workshop", "jobs", "job", "map", "menu", "menu1", "menu2", "menu3", "menuhome", "controller", "drive", "arrows", "winch", "tilt", "paddrive", "padwinch"};
    static int bad;
    public static void main(String[] a) {
        final String out = a[0]; final String[] sizes = a[1].split(","), pages = a.length > 2 ? a[2].split(",") : PAGE; String[] z = sizes[0].split("x");
        Lwjgl3ApplicationConfiguration c = new Lwjgl3ApplicationConfiguration(); c.setWindowedMode(Integer.parseInt(z[0]), Integer.parseInt(z[1])); c.useVsync(false); c.setForegroundFPS(0); c.disableAudio(true); c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30, 4, 5); c.setPreferencesConfig(out + "/prefs", Files.FileType.Absolute);
        final OffroadGame g = new OffroadGame(new Platform() { public void fatal(String t) { System.err.println("FATAL " + t); Runtime.getRuntime().halt(3); } public void log(String s) { } public String device() { return "desktop"; } public boolean canTilt() { return true; } public int screens() { return 1; } }).fixed(.0333f); g.safe = true;
        g.script = new Runnable() { int s = 0, p = 0, n = 0; boolean ready; public void run() {
            if (!ready) { ready = true; g.home = 0; g.spawnGarage(); g.startDrive(false); g.showFps = true; g.openJobs(); g.mini.put(g.w.sites[g.w.sites.length - 1].x, g.w.sites[g.w.sites.length - 1].z, g.w.sites.length - 1); }
            int fr = n++; if (fr == 0) page(g, pages[p]); g.msgT = 3; Ui.texts = fr == 3 ? new ArrayList<Object[]>() : Ui.texts; if (fr < 4) return;
            String name = sizes[s] + "-" + pages[p]; check(name, g.ui); Ui.texts = null; Pixmap q = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight()); PixmapIO.writePNG(Gdx.files.absolute(out + "/" + name + ".png"), q, 1, true); q.dispose(); n = 0;
            if (++s < sizes.length) { String[] z = sizes[s].split("x"); Gdx.graphics.setWindowedMode(Integer.parseInt(z[0]), Integer.parseInt(z[1])); return; } s = 0; String[] z = sizes[0].split("x"); Gdx.graphics.setWindowedMode(Integer.parseInt(z[0]), Integer.parseInt(z[1]));
            if (++p == pages.length) { System.out.println(bad == 0 ? "no text leaves the screen or touches other text" : bad + " places to look at"); Runtime.getRuntime().halt(0); }
        } };
        new Lwjgl3Application(g, c);
    }
    static void page(OffroadGame g, String p) {
        g.back = OffroadGame.DRIVE; g.v.trailer = null; g.v.unhook(); g.pull = false; g.say("Refuelling and repairing at the garage in the harbour", 3); g.steerMode = 0; g.camInit = false; g.sure = -1; g.jobs.free = false; g.jobs.cash = 12500; g.jobs.done = 128;
        if (p.equals("garage") || p.equals("buy") || p.equals("workshop")) { int k = 0; for (int i = 0; i < g.specs.length; i++) if (g.shop.owned(i) != p.equals("buy") && Makers.full(g.specs[i]).length() > Makers.full(g.specs[k]).length() | g.shop.owned(k) == p.equals("buy")) k = i; g.car = k; g.spawnGarage(); g.state = OffroadGame.GARAGE; if (p.equals("buy")) g.sure = OffroadGame.CAR; if (p.equals("workshop")) { g.shop.level[k][0] = 1; click(g, g.ui.W - 34 - 400, 640); g.sure = 1; g.msgT = 0; g.msg = ""; } return; }
        if (p.equals("jobs")) { g.jobs.drop(); g.openJobs(); return; } if (g.jobs.offers.isEmpty()) g.openJobs(); Jobs.Job l = g.jobs.offers.get(0); for (Jobs.Job j : g.jobs.offers) if (j.title.length() > l.title.length()) l = j; if (g.jobs.job == null) { g.jobs.take(l); g.flags(); g.jobs.say = null; }
        if (p.equals("job")) { g.state = OffroadGame.JOBS; return; } if (p.equals("map")) { g.openMap(); return; } if (p.startsWith("menu")) { g.back = p.endsWith("home") ? OffroadGame.GARAGE : OffroadGame.DRIVE; g.state = OffroadGame.MENU; g.menu.tab = p.length() == 5 ? p.charAt(4) - 48 : 0; g.menu.note = "Off is for experts: wheels lock and spin"; return; } if (p.equals("controller")) { g.pads.open(); return; }
        if (p.startsWith("pad")) { if (!g.pads.pad.connected()) g.pads.pad.connect("DualSense Wireless Controller", 0x054c, PadTest.ax(0, PadTest.C(), 1, PadTest.C(), 11, PadTest.C(), 14, PadTest.C(), 17, PadTest.T(), 18, PadTest.T()), false); g.pads.pad.axis(0, .5f); g.pads.pad.axesDone(); g.pads.pad.axis(0, 0); g.pads.pad.axesDone(); }
        g.state = OffroadGame.DRIVE; g.v.drive = 2; g.v.lockers = g.hand = true; if (p.equals("arrows") || p.equals("paddrive")) { g.steerMode = 1; g.v.trailer = g.v; } if (p.equals("arrows")) g.v.gearMode = -1; if (p.equals("arrows") || p.equals("paddrive") || p.equals("drive")) for (Jobs.Job j : g.jobs.offers) if (j.kind == Jobs.GOODS && !j.trailer) { g.jobs.drop(); g.jobs.take(j); g.flags(); g.jobs.say = null; Vehicle tr = g.v.trailer; g.v.place(j.from.x, j.from.z + 12, 0); g.v.trailer = tr; break; } if (p.equals("tilt")) g.steerMode = 2; if (p.equals("winch") || p.equals("padwinch")) { g.v.trailer = null; g.v.winchOn = true; g.v.ropeNow = 12; g.v.ropeF = 9000; g.pull = true; }
    }
    static void click(OffroadGame g, float x, float y) { int sx = Math.round(x * Gdx.graphics.getWidth() / g.ui.W), sy = Math.round((y + g.ui.top) * Gdx.graphics.getWidth() / g.ui.W); g.touchDown(sx, sy, 0, 0); g.touchUp(sx, sy, 0, 0); }
    static void check(String page, Ui ui) {
        List<Object[]> t = Ui.texts; if (t == null || t.isEmpty()) { bad++; System.out.println(page + ": no text at all"); return; }
        for (int i = 0; i < t.size(); i++) { Object[] a = t.get(i); float x = (Float) a[1], y = (Float) a[2], w = (Float) a[3], s = (Float) a[4]; if (((String) a[0]).trim().isEmpty()) continue; if (x < 2 || x + w > ui.W - 2 || y < -ui.top || y + s > 720 + ui.top) { bad++; System.out.println(page + ": leaves the screen: " + a[0]); }
            for (int j = i + 1; j < t.size(); j++) { Object[] b = t.get(j); float bx = (Float) b[1], by = (Float) b[2], bw = (Float) b[3], bs = (Float) b[4]; float ox = Math.min(x + w, bx + bw) - Math.max(x, bx), oy = Math.min(y + s * .95f, by + bs * .95f) - Math.max(y + s * .22f, by + bs * .22f); if (ox > 1 && oy > 1 && !page.endsWith("map")) { bad++; System.out.println(page + ": \"" + a[0] + "\" touches \"" + b[0] + "\" by " + Math.round(ox) + " x " + Math.round(oy)); } } }
    }
}
