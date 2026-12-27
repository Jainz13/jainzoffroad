package com.jainz.offroad;

import android.content.Context;
import android.hardware.input.InputManager;
import android.os.Handler;
import android.os.Looper;
import android.view.*;

/** Hands the events of a game controller to Pad, and keeps them away from the engine, which would take the touch pad for a mouse and Circle for the back key. Works over Bluetooth and cable, plugged in at any time. */
final class PadInput implements InputManager.InputDeviceListener {
    private final Pad pad; private final InputManager im; private final View decor; private int id = -1; private boolean noArrow; private long clickAt;

    PadInput(MainActivity a, Pad p) {
        pad = p; im = (InputManager) a.getSystemService(Context.INPUT_SERVICE); decor = a.getWindow().getDecorView(); im.registerInputDeviceListener(this, new Handler(Looper.getMainLooper())); look();
    }
    void close() { im.unregisterInputDeviceListener(this); }
    private void look() { for (int i : InputDevice.getDeviceIds()) if (use(InputDevice.getDevice(i))) return; }
    /** a real pad has a stick and at least the lowest face button. The motion sensors of a DualSense also call themselves a stick, but have no buttons */
    private static boolean isPad(InputDevice d) { if (d == null || d.isVirtual()) return false; int s = d.getSources(); return ((s & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK || (s & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) && d.hasKeys(KeyEvent.KEYCODE_BUTTON_A)[0]; }
    private boolean use(InputDevice d) {
        if (!isPad(d)) return false; if (d.getId() == id) return true; id = d.getId(); float[][] r = new float[Pad.AXES][]; StringBuilder s = new StringBuilder();
        for (int i = 0; i < Pad.AXES; i++) { InputDevice.MotionRange m = d.getMotionRange(i, InputDevice.SOURCE_JOYSTICK); if (m == null) continue; r[i] = new float[]{m.getMin(), m.getMax(), m.getFlat()}; s.append(' ').append(MotionEvent.axisToString(i).replace("AXIS_", "")); }
        boolean c = d.hasKeys(KeyEvent.KEYCODE_BUTTON_C)[0]; pad.connect(d.getName(), d.getVendorId(), r, c); App.log("controller " + Integer.toHexString(d.getVendorId()) + ":" + Integer.toHexString(d.getProductId()) + (c ? ", plain key layout," : ",") + s); return true;
    }
    @Override public void onInputDeviceAdded(int i) { if (id < 0) use(InputDevice.getDevice(i)); }
    @Override public void onInputDeviceRemoved(int i) { if (i == id) { id = -1; pad.gone(); look(); } }
    @Override public void onInputDeviceChanged(int i) { if (i == id) { id = -1; if (!use(InputDevice.getDevice(i))) pad.gone(); } }

    /** true when the event was the pad's */
    boolean key(KeyEvent e) {
        InputDevice d = e.getDevice(); if (!isPad(d)) return false; int a = e.getAction(), k = e.getKeyCode(); if (a != KeyEvent.ACTION_DOWN && a != KeyEvent.ACTION_UP) return false; if (k == KeyEvent.KEYCODE_BACK && (e.getFlags() & KeyEvent.FLAG_FALLBACK) != 0) return true;
        if (d.getId() != id && a == KeyEvent.ACTION_DOWN) use(d); if (d.getId() != id) return false; if (e.getRepeatCount() > 0) return pad.button(k) >= 0; return pad.key(k, a == KeyEvent.ACTION_DOWN);
    }
    boolean motion(MotionEvent e) {
        if (touchPad(e)) return true; if (noArrow && e.isFromSource(InputDevice.SOURCE_MOUSE)) arrow(true); if (!e.isFromSource(InputDevice.SOURCE_JOYSTICK)) return false; InputDevice d = e.getDevice(); if (!isPad(d)) return false;
        if (d.getId() != id) { boolean moved = false; for (int i = 0; i < 2; i++) moved |= Math.abs(e.getAxisValue(i)) > .5f; if (id >= 0 && !moved) return true; if (!use(d)) return false; }
        if (e.getAction() == MotionEvent.ACTION_MOVE) { for (int i = 0; i < Pad.AXES; i++) pad.axis(i, e.getAxisValue(i)); pad.axesDone(); } return true;
    }
    /** Android moves a mouse arrow with the touch pad of a DualSense. The game wants none of that, only the press: a click that lasts, because a light touch makes one of no length */
    boolean touchPad(MotionEvent e) {
        InputDevice d = e.getDevice(); if (d == null || d.getVendorId() != 0x054c || !(e.isFromSource(InputDevice.SOURCE_MOUSE) || e.isFromSource(InputDevice.SOURCE_TOUCHPAD))) return false; if (!noArrow) arrow(false);
        int a = e.getActionMasked(); if (a == MotionEvent.ACTION_DOWN) clickAt = e.getEventTime(); else if (a == MotionEvent.ACTION_UP && clickAt > 0) { if (e.getEventTime() - clickAt >= 45) pad.click(); clickAt = 0; } else if (a == MotionEvent.ACTION_CANCEL) clickAt = 0; return true;
    }
    private void arrow(boolean show) { noArrow = !show; PointerIcon p = show ? null : PointerIcon.getSystemIcon(decor.getContext(), PointerIcon.TYPE_NULL); set(decor, p); }
    private static void set(View v, PointerIcon p) { v.setPointerIcon(p); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) set(((ViewGroup) v).getChildAt(i), p); }
}
