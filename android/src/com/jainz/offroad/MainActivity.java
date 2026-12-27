package com.jainz.offroad;

import android.os.Bundle;
import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;

public class MainActivity extends AndroidApplication implements Platform {
    private boolean shown, ready;

    @Override protected void onCreate(Bundle b) {
        App.write("start.txt", "", false); super.onCreate(b); App.log("activity open");
        try {
            AndroidApplicationConfiguration c = new AndroidApplicationConfiguration();
            c.useGL30 = true;
            c.useAccelerometer = false;
            c.useCompass = false;
            c.useGyroscope = false;
            c.useImmersiveMode = true;
            c.useWakelock = true;
            c.renderUnderCutout = true;
            c.depth = 16;
            c.stencil = 0;
            c.numSamples = 0;
            OffroadGame g = new OffroadGame(this); g.safe = getIntent().getBooleanExtra("safe", false); g.demo = getIntent().getStringExtra("demo");
            initialize(new Pacer(this, g), c); App.log("engine open" + (g.safe ? ", safe start" : ""));
        } catch (Throwable e) { fatal(App.trace(e)); }
    }
    @Override protected void onPause() { if (!shown && !ready) App.log("LEFT while loading"); super.onPause(); }

    @Override public void fatal(final String text) {
        if (shown) return; shown = true;
        runOnUiThread(new Runnable() { public void run() { App.crashed(MainActivity.this, text); finish(); } });
    }
    @Override public void log(String s) { if (s.startsWith("READY")) ready = true; App.log(s); }
    @Override public String device() { return StartActivity.device(); }
}
