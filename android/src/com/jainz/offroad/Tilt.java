package com.jainz.offroad;

import android.content.Context;
import android.hardware.*;
import android.os.*;
import android.view.*;

/** Reads how the phone is held and hands it to TiltSteer. The game rotation vector joins gyroscope and gravity and needs no permission; simpler phones have gravity or only the accelerometer. */
final class Tilt implements SensorEventListener {
    private final SensorManager sm; private final Display screen; private final Sensor sensor; private HandlerThread th; private volatile TiltSteer to; private long last; private int turn, n;

    Tilt(Context c) {
        sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE); screen = ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay(); Sensor s = null;
        if (sm != null) { if (sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null) s = sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR); if (s == null) s = sm.getDefaultSensor(Sensor.TYPE_GRAVITY); if (s == null) s = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER); } sensor = s;
    }
    boolean there() { return sensor != null; }
    synchronized void send(TiltSteer t) {
        if (sensor == null) return; sm.unregisterListener(this); if (th != null) { th.quitSafely(); th = null; } to = t; last = 0; n = 0; if (t == null) return;
        th = new HandlerThread("tilt", android.os.Process.THREAD_PRIORITY_DISPLAY); th.start(); sm.registerListener(this, sensor, 10000, new Handler(th.getLooper()));
    }
    @Override public void onSensorChanged(SensorEvent e) {
        TiltSteer t = to; if (t == null) return; if (n++ % 10 == 0) turn = screen.getRotation(); float dt = last == 0 ? .01f : Math.max(.001f, Math.min(.1f, (e.timestamp - last) / 1e9f)); last = e.timestamp; float[] v = e.values;
        if (sensor.getType() == Sensor.TYPE_GAME_ROTATION_VECTOR) { float w = v.length > 3 ? v[3] : (float) Math.sqrt(Math.max(0, 1 - v[0] * v[0] - v[1] * v[1] - v[2] * v[2])); t.attitude(v[0], v[1], v[2], w, turn, dt); } else t.gravity(v[0], v[1], v[2], turn, dt);
    }
    @Override public void onAccuracyChanged(Sensor s, int a) { }
}
