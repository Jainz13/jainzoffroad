package com.jainz.blood;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.*;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.view.InputDevice;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.*;

/** Stiff triggers of a PS5 controller over Bluetooth. Android has no public call for this. Its Bluetooth service has one that is not in the public list, BluetoothHidHost.sendData, and that is asked for here in the ordinary way, once.
 *  When Android says no, at any point, this class switches itself off, says why in plain words and the game goes on without it. Nothing here gets around a refusal. All of it runs on Shake's own thread, apart from on(). */
final class DualSense implements BluetoothProfile.ServiceListener {
    static final int ASK = 3105; private static final int HID_HOST = 4;
    private final Activity a; private volatile boolean want, refused; private boolean asked; private volatile BluetoothProfile proxy; private volatile BluetoothDevice pad; private volatile Method send; private BluetoothAdapter ad; private int seq, bad, sent; private ParcelFileDescriptor[] pipe; private InputStream in; private final byte[] letters = new byte[156]; private long looked;
    private static final String OFF = "Off. Choose Light or more to try them"; private boolean bound;
    volatile String state = OFF, answer = "Nothing sent yet";

    DualSense(Activity a) { this.a = a; }

    static boolean is(InputDevice d) { return d != null && d.getVendorId() == 0x054c && (d.getProductId() == 0x0ce6 || d.getProductId() == 0x0df2); }
    private static boolean there() { for (int i : InputDevice.getDeviceIds()) if (is(InputDevice.getDevice(i))) return true; return false; }

    /** from the settings. The permission is asked for only when the player has just switched it on. */
    void on(boolean on, boolean ask) {
        if (on && want && refused) return; want = on; if (!on) { state = OFF; return; } refused = false; bad = 0; looked = 0; pad = null;
        if (Build.VERSION.SDK_INT < 31) { refuse("Needs Android 12 or newer", "Not asked"); return; }
        if (!allowed()) { state = "Android has not allowed Bluetooth yet"; answer = "Allow Nearby devices for this game in the phone's settings, or switch stiff triggers off and on"; if (ask && !asked) { asked = true; a.runOnUiThread(new Runnable() { public void run() { try { a.requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, ASK); } catch (Throwable e) { refuse("Android did not ask for permission", say(e)); } } }); } return; }
        state = "Looking for the controller";
    }
    void answered(boolean yes) { asked = false; if (yes) on(want, false); else state = "Bluetooth was not allowed"; }
    private boolean allowed() { return a.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED; }
    private void refuse(String s, String why) { refused = true; pad = null; state = s; answer = why; Main.log("triggers: " + s + ", " + why); }
    private static String say(Throwable e) { if (e instanceof InvocationTargetException && e.getCause() != null) e = e.getCause(); String m = e.getMessage(); return e.getClass().getSimpleName() + (m == null ? "" : ": " + (m.length() > 110 ? m.substring(0, 110) : m)); }

    boolean open() { return pad != null; }
    boolean wanted() { return want && !refused; }
    /** is there a controller to send to? Looks for one every two seconds while there isn't, and checks on it now and then */
    boolean ready() {
        if (!want || refused) return false; long now = android.os.SystemClock.uptimeMillis(); if (now - looked < 2000) return pad != null; looked = now;
        try {
            if (!allowed()) { pad = null; return false; }
            if (ad == null) ad = ((BluetoothManager) a.getSystemService(Context.BLUETOOTH_SERVICE)).getAdapter(); if (ad == null || !ad.isEnabled()) { pad = null; state = "Bluetooth is off"; return false; }
            if (proxy == null) { if (!bound) { bound = true; if (!ad.getProfileProxy(a.getApplicationContext(), this, HID_HOST)) { bound = false; refuse("This phone doesn't let games reach the controller's Bluetooth link", "Android gave no access to the service"); } } return false; }
            if (send == null) try { send = proxy.getClass().getMethod("sendData", BluetoothDevice.class, String.class); } catch (NoSuchMethodException e) { refuse("Android keeps the trigger command closed to this game", "Refused: the command is not open to apps on this phone"); return false; }
            BluetoothDevice d = find(); if (d == null) { pad = null; state = there() ? "The controller is not on Bluetooth" : "No PS5 controller connected"; return false; }
            if (pad == null || !d.equals(pad)) { pad = d; bad = 0; state = "Open, over Bluetooth"; answer = "Controller found"; raw(Shake.OFF, Shake.OFF, -1, -1); }
        } catch (Throwable e) { refuse("Android refused", say(e)); }
        return pad != null;
    }
    private BluetoothDevice find() {
        if (!there()) return null; Collection<BluetoothDevice> l; try { l = proxy.getConnectedDevices(); } catch (SecurityException e) { l = null; }
        if (l == null || l.isEmpty()) { l = new ArrayList<BluetoothDevice>(); for (BluetoothDevice d : ad.getBondedDevices()) if (proxy.getConnectionState(d) == BluetoothProfile.STATE_CONNECTED) l.add(d); }
        for (BluetoothDevice d : l) { String n = d.getName(); if (n != null && n.contains("DualSense")) return d; } return null;
    }
    /** both triggers, and the motors unless they are -1 */
    boolean set(long gas, long brake, int heavy, int light) { return pad != null && raw(gas, brake, heavy, light); }
    /** the message itself is packed and signed in Blood (game/padreport.blood), which writes it as letters into a pipe */
    private synchronized String message(long gas, long brake, int heavy, int light) throws java.io.IOException {
        if (pipe == null) { pipe = ParcelFileDescriptor.createPipe(); in = new ParcelFileDescriptor.AutoCloseInputStream(pipe[0]); }
        if (Native.report(pipe[1].getFd(), seq++, gas, brake, heavy, light) != letters.length) throw new java.io.IOException("no message");
        int n = 0; while (n < letters.length) { int k = in.read(letters, n, letters.length - n); if (k <= 0) throw new java.io.IOException("no message"); n += k; } return new String(letters, "US-ASCII");
    }
    private boolean raw(long gas, long brake, int heavy, int light) {
        BluetoothDevice d = pad; Method m = send; BluetoothProfile p = proxy; if (d == null || m == null || p == null) return false;
        try { if (Boolean.TRUE.equals(m.invoke(p, d, message(gas, brake, heavy, light)))) { bad = 0; sent++; answer = "Android took " + sent + (sent == 1 ? " command" : " commands") + ". It can't say whether the controller followed them, only your fingers can"; return true; } if (++bad >= 5) refuse("Android turned the trigger commands away", "It answered no five times in a row"); }
        catch (Throwable e) { refuse("Android refused the trigger command", say(e)); } return false;
    }
    /** let go of both triggers, whatever happens */
    void release() { try { if (pad != null) raw(Shake.OFF, Shake.OFF, 0, 0); } catch (Throwable e) { /* the controller is gone */ } }
    void close() { try { if (proxy != null && ad != null) ad.closeProfileProxy(HID_HOST, proxy); } catch (Throwable e) { /* already closed */ } proxy = null; pad = null; try { if (pipe != null) { in.close(); pipe[1].close(); pipe = null; } } catch (Throwable e) { /* already closed */ } }
    @Override public void onServiceConnected(int kind, BluetoothProfile p) { proxy = p; looked = 0; }
    @Override public void onServiceDisconnected(int kind) { proxy = null; pad = null; send = null; }
}
