package com.jainz.blood;

import android.content.Context;
import android.hardware.input.InputManager;
import android.os.Handler;
import android.os.Looper;
import android.view.*;

/** Leaves the events of a game controller for the drawing thread, which hands them to the game (game/pad.blood), and keeps them away from Android, which would take the touch pad for a mouse and Circle for the back key. Works over Bluetooth and cable, plugged in at any time. */
final class PadInput implements InputManager.InputDeviceListener {
    private static final int AXES = 24; private final Post to; private final Main main; private final float[] sent = new float[AXES]; private final boolean[] has = new boolean[AXES]; private boolean plain; private final InputManager im; private final View decor; private int id = -1; private boolean noArrow; private long clickAt;

    PadInput(Main a, Post p) {
        main = a; to = p; im = (InputManager) a.getSystemService(Context.INPUT_SERVICE); decor = a.getWindow().getDecorView(); im.registerInputDeviceListener(this, new Handler(Looper.getMainLooper())); look();
    }
    void close() { im.unregisterInputDeviceListener(this); }
    private void look() { for (int i : InputDevice.getDeviceIds()) if (use(InputDevice.getDevice(i))) return; }
    /** a real pad has a stick and at least the lowest face button. The motion sensors of a DualSense also call themselves a stick, but have no buttons */
    private static boolean isPad(InputDevice d) { if (d == null || d.isVirtual()) return false; int s = d.getSources(); return ((s & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK || (s & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) && d.hasKeys(KeyEvent.KEYCODE_BUTTON_A)[0]; }
    private boolean use(InputDevice d) {
        if (!isPad(d)) return false; if (d.getId() == id) return true; id = d.getId(); final float[][] r = new float[AXES][]; StringBuilder s = new StringBuilder();
        for (int i = 0; i < AXES; i++) { has[i] = false; sent[i] = 0; InputDevice.MotionRange m = d.getMotionRange(i, InputDevice.SOURCE_JOYSTICK); if (m == null) continue; has[i] = true; r[i] = new float[]{m.getMin(), m.getMax(), m.getFlat()}; s.append(' ').append(MotionEvent.axisToString(i).replace("AXIS_", "")); }
        final boolean c = d.hasKeys(KeyEvent.KEYCODE_BUTTON_C)[0]; plain = c; main.pad(d.getName(), d.getVendorId(), r, c); Main.log("controller " + Integer.toHexString(d.getVendorId()) + ":" + Integer.toHexString(d.getProductId()) + (c ? ", plain key layout," : ",") + s); return true;
    }
    @Override public void onInputDeviceAdded(int i) { if (id < 0) use(InputDevice.getDevice(i)); }
    @Override public void onInputDeviceRemoved(int i) { if (i == id) { id = -1; to.add(Post.KEY, 999, 1); look(); } }
    @Override public void onInputDeviceChanged(int i) { if (i == id) { id = -1; if (!use(InputDevice.getDevice(i))) to.add(Post.KEY, 999, 1); } }

    /** the keys game/pad.blood knows as buttons. Two of a pad with a key layout, and one of a plain one, are none */
    private boolean ours(int k) { return k >= 19 && k <= 23 || k == 4 || k == 82 || k == 188 || k >= 96 && k <= 109 && (plain ? k != 107 : k != 98 && k != 101); }
    /** true when the event was the pad's */
    boolean key(KeyEvent e) {
        InputDevice d = e.getDevice(); if (!isPad(d)) return false; int a = e.getAction(), k = e.getKeyCode(); if (a != KeyEvent.ACTION_DOWN && a != KeyEvent.ACTION_UP) return false; if (k == KeyEvent.KEYCODE_BACK && (e.getFlags() & KeyEvent.FLAG_FALLBACK) != 0) return true;
        if (d.getId() != id && a == KeyEvent.ACTION_DOWN) use(d); if (d.getId() != id) return false; if (e.getRepeatCount() > 0) return ours(k); if (!ours(k)) return false; to.add(Post.KEY, 1000 + k, a == KeyEvent.ACTION_DOWN ? 1 : 0); return true;
    }
    boolean motion(MotionEvent e) {
        if (touchPad(e)) return true; if (noArrow && e.isFromSource(InputDevice.SOURCE_MOUSE)) arrow(true); if (!e.isFromSource(InputDevice.SOURCE_JOYSTICK)) return false; InputDevice d = e.getDevice(); if (!isPad(d)) return false;
        if (d.getId() != id) { boolean moved = false; for (int i = 0; i < 2; i++) moved |= Math.abs(e.getAxisValue(i)) > .5f; if (id >= 0 && !moved) return true; if (!use(d)) return false; }
        if (e.getAction() == MotionEvent.ACTION_MOVE) { for (int i = 0; i < AXES; i++) if (has[i]) { float v = e.getAxisValue(i); if (v != sent[i]) { sent[i] = v; to.add(Post.AXIS, 100 + i, v); } } to.add(Post.AXIS, 199, 0); } return true;
    }
    /** Android moves a mouse arrow with the touch pad of a DualSense. The game wants none of that, only the press: a click that lasts, because a light touch makes one of no length */
    boolean touchPad(MotionEvent e) {
        InputDevice d = e.getDevice(); if (d == null || d.getVendorId() != 0x054c || !(e.isFromSource(InputDevice.SOURCE_MOUSE) || e.isFromSource(InputDevice.SOURCE_TOUCHPAD))) return false; if (!noArrow) arrow(false);
        int a = e.getActionMasked(); if (a == MotionEvent.ACTION_DOWN) clickAt = e.getEventTime(); else if (a == MotionEvent.ACTION_UP && clickAt > 0) { if (e.getEventTime() - clickAt >= 45) to.add(Post.KEY, 998, 1); clickAt = 0; } else if (a == MotionEvent.ACTION_CANCEL) clickAt = 0; return true;
    }
    private void arrow(boolean show) { noArrow = !show; PointerIcon p = show ? null : PointerIcon.getSystemIcon(decor.getContext(), PointerIcon.TYPE_NULL); set(decor, p); }
    private static void set(View v, PointerIcon p) { v.setPointerIcon(p); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) set(((ViewGroup) v).getChildAt(i), p); }
}
