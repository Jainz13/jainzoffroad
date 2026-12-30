package com.jainz.blood;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.*;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

/** The first thing that opens. Goes straight to the game, unless the last run ended badly: then it shows why. */
public class StartActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String err = App.read("crash.txt"), steps = App.read("start.txt"), why = App.ending(this);
        boolean half = steps.length() > 0 && !steps.contains("READY") && !steps.contains("LEFT");
        if (err.length() == 0 && why == null && !half) { play(false); return; }
        show("Offroad Blood " + version() + "\n" + device() + "\n\n" + (err.length() > 0 ? err + "\n" : "") + (why != null ? why + "\n" : "") + "\nSteps of the last start:\n" + steps + "\nThe end of the game's own log:\n" + App.tail("blood.log"));
    }
    private String version() { return version(this); }
    /** the only place the version is written is the manifest */
    static String version(android.content.Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Throwable e) { return "?"; } }
    static String device() { return Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + ", " + (Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : ""); }
    private void play(boolean safe) { App.drop("crash.txt"); Intent i = new Intent(this, Main.class); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); i.putExtra("safe", safe); i.putExtra("demo", getIntent().getStringExtra("demo")); startActivity(i, here()); finish(); }
    /** the game opens on the screen this was opened on, also when it still runs on another one */
    private Bundle here() { try { return ActivityOptions.makeBasic().setLaunchDisplayId(getWindowManager().getDefaultDisplay().getDisplayId()).toBundle(); } catch (Throwable e) { return null; } }
    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private Button button(String t, View.OnClickListener l) { Button b = new Button(this); b.setText(t); b.setAllCaps(false); b.setOnClickListener(l); return b; }
    private void show(final String report) {
        App.write("shown.txt", report, false);
        LinearLayout v = new LinearLayout(this); v.setOrientation(LinearLayout.VERTICAL); v.setBackgroundColor(0xff0b1320); v.setPadding(dp(28), dp(20), dp(28), dp(12));
        TextView h = new TextView(this); h.setText("The game stopped last time"); h.setTextSize(24); h.setTextColor(0xffffffff); v.addView(h);
        TextView s = new TextView(this); s.setText("Copy the report and paste it to Claude. Safe start uses the simplest picture."); s.setTextSize(16); s.setTextColor(0xffb8cbe6); s.setPadding(0, dp(6), 0, dp(8)); v.addView(s);
        LinearLayout r = new LinearLayout(this);
        r.addView(button("Copy report", new View.OnClickListener() { public void onClick(View x) { ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Offroad Blood", report)); Toast.makeText(StartActivity.this, "Copied", Toast.LENGTH_SHORT).show(); } }));
        r.addView(button("Safe start", new View.OnClickListener() { public void onClick(View x) { play(true); } }));
        r.addView(button("Start normally", new View.OnClickListener() { public void onClick(View x) { play(false); } })); v.addView(r);
        ScrollView sc = new ScrollView(this); TextView t = new TextView(this); t.setText(report); t.setTextSize(12); t.setTypeface(Typeface.MONOSPACE); t.setTextColor(0xffdfe8f5); t.setTextIsSelectable(true); t.setPadding(0, dp(8), 0, dp(20)); sc.addView(t); v.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1)); setContentView(v);
    }
}
