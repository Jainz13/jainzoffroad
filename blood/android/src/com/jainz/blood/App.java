package com.jainz.blood;

import android.app.ActivityManager;
import android.app.Application;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Process;
import java.io.*;
import java.util.List;

/** Keeps a start-up log and catches every error. Uses only plain Android, so it works when the game itself can't start. */
public class App extends Application {
    static File dir;

    @Override public void onCreate() {
        super.onCreate();
        dir = getFilesDir();
        final Thread.UncaughtExceptionHandler old = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread t, Throwable e) {
                Shake.crash();
                try { crashed(App.this, "Thread " + t.getName() + "\n" + trace(e)); Process.killProcess(Process.myPid()); System.exit(10); }
                catch (Throwable x) { if (old != null) old.uncaughtException(t, e); }
            }
        });
    }
    static String trace(Throwable e) { StringWriter s = new StringWriter(); e.printStackTrace(new PrintWriter(s)); String t = s.toString(); return t.length() > 9000 ? t.substring(0, 9000) : t; }
    /** remember an error and open the error screen */
    static void crashed(Context c, String text) {
        write("crash.txt", text, false); android.util.Log.e("blood", "CRASH " + text);
        Intent i = new Intent(c, StartActivity.class); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK); i.putExtra("crash", true); c.startActivity(i);
    }
    static synchronized void write(String f, String s, boolean add) { try { FileOutputStream o = new FileOutputStream(new File(dir, f), add); o.write(s.getBytes("UTF-8")); o.close(); } catch (Throwable e) { /* nothing more to do */ } }
    static String read(String f) { try { File x = new File(dir, f); if (!x.exists()) return ""; DataInputStream in = new DataInputStream(new FileInputStream(x)); byte[] b = new byte[(int) Math.min(40000, x.length())]; in.readFully(b); in.close(); return new String(b, "UTF-8"); } catch (Throwable e) { return ""; } }
    /** the last lines: when Android ends the game at once, nobody was left to copy them */
    static String tail(String f) { try { RandomAccessFile x = new RandomAccessFile(new File(dir, f), "r"); byte[] b = new byte[(int) Math.min(3000, x.length())]; x.seek(x.length() - b.length); x.readFully(b); x.close(); return new String(b, "UTF-8"); } catch (Throwable e) { return ""; } }
    static void drop(String f) { new File(dir, f).delete(); }
    static void log(String s) { android.util.Log.i("blood", s); write("start.txt", s + "\n", true); }
    /** how Android says the game ended last time, or null when it was an ordinary end or already shown */
    static String ending(Context c) {
        if (Build.VERSION.SDK_INT < 30) return null;
        try {
            List<ApplicationExitInfo> l = ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getHistoricalProcessExitReasons(null, 0, 6);
            for (ApplicationExitInfo x : l) {
                if (x.getProcessName() != null && x.getProcessName().endsWith(":start")) continue;
                String seen = read("seen.txt"); if (seen.equals("" + x.getTimestamp())) return null; write("seen.txt", "" + x.getTimestamp(), false);
                String n; switch (x.getReason()) { case ApplicationExitInfo.REASON_CRASH: n = "Java error"; break; case ApplicationExitInfo.REASON_CRASH_NATIVE: n = "error in native code or the graphics driver"; break; case ApplicationExitInfo.REASON_ANR: n = "stopped answering"; break; case ApplicationExitInfo.REASON_INITIALIZATION_FAILURE: n = "could not start"; break; case ApplicationExitInfo.REASON_LOW_MEMORY: if (x.getImportance() > 125) return null; n = "phone ran out of memory"; break; default: return null; }
                String t = "Android's reason: " + n + (x.getDescription() == null ? "" : ", " + x.getDescription()) + ", memory " + x.getPss() / 1024 + " MB";
                if (x.getReason() == ApplicationExitInfo.REASON_ANR || x.getReason() == ApplicationExitInfo.REASON_CRASH_NATIVE) try { InputStream in = x.getTraceInputStream(); if (in != null) { byte[] b = new byte[60000]; int k, m = 0; while (m < b.length && (k = in.read(b, m, b.length - m)) > 0) m += k; in.close(); t += "\n" + words(b, m); } } catch (Throwable e) { /* no trace kept */ }
                return t;
            }
        } catch (Throwable e) { return null; }
        return null;
    }
    /** the readable parts of a trace */
    private static String words(byte[] b, int n) { StringBuilder o = new StringBuilder(), w = new StringBuilder(); for (int i = 0; i <= n && o.length() < 5000; i++) { char ch = i < n ? (char) (b[i] & 255) : 0; if (ch >= 32 && ch < 127) w.append(ch); else { if (w.length() > 7) o.append(w).append('\n'); w.setLength(0); } } return o.toString(); }
}
