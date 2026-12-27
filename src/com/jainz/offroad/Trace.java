package com.jainz.offroad;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.*;
import java.lang.reflect.*;
/** For test drives only: asks after every graphics call whether it was refused, and writes down which one and where it came from. */
final class Trace implements InvocationHandler {
    private final GL30 g; private final Platform log; private int told, early;
    private Trace(GL30 g, Platform log) { this.g = g; this.log = log; }
    static void on(Platform log) { GL30 g = Gdx.gl30; GL30 t = (GL30) Proxy.newProxyInstance(Trace.class.getClassLoader(), new Class<?>[]{GL30.class}, new Trace(g, log)); Gdx.gl30 = t; Gdx.gl20 = t; Gdx.gl = t; log.log("graphics calls are being watched"); }
    public Object invoke(Object self, Method m, Object[] a) throws Throwable {
        boolean ask = m.getName().equals("glGetError"); if (told >= 12) return call(m, a);
        if (!ask) { int e = g.glGetError(); if (e != 0 && early++ < 6) log.log("GL TRACE 0x" + Integer.toHexString(e) + " was there before " + m.getName() + where()); }
        Object r = call(m, a); if (ask) return r; int e = g.glGetError();
        if (e != 0) { told++; StringBuilder s = new StringBuilder(); if (a != null) for (Object o : a) s.append(o instanceof java.nio.Buffer ? "buffer " + ((java.nio.Buffer) o).remaining() : String.valueOf(o)).append(' '); log.log("GL TRACE 0x" + Integer.toHexString(e) + " from " + m.getName() + " " + s + where()); }
        return r;
    }
    private Object call(Method m, Object[] a) throws Throwable { try { return m.invoke(g, a); } catch (InvocationTargetException e) { throw e.getCause(); } }
    private static String where() { StringBuilder s = new StringBuilder(" in"); int n = 0; for (StackTraceElement e : new Throwable().getStackTrace()) if (e.getClassName().startsWith("com.jainz") && !e.getClassName().endsWith("Trace") && n++ < 6) s.append(' ').append(e.getFileName()).append(':').append(e.getLineNumber()); return s.toString(); }
}
