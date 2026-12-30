package com.jainz.blood;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.ParcelFileDescriptor;
import java.io.InputStream;

/** Plays what the game reckons (game/sound.blood): 16 bits, both ears, on a thread of its own.
 *  Blood writes 10 ms at a time into a pipe and this same thread reads them straight out again, so the pipe adds no waiting, and nothing of Java's memory has to be shown to Blood.
 *  What waits in the player is 30 ms, and grows to 50 ms at most when the phone could not keep up. */
final class Ears extends Thread {
    private final long box; private boolean away, end;
    /** box: from Native.ears */
    Ears(long box) { super("sound"); this.box = box; setDaemon(true); }
    /** quiet: the game is away or the player switched sound off. It fades out, then the player stops and this thread sleeps */
    synchronized void quiet(boolean q) { if (away != q) { away = q; notifyAll(); } }
    synchronized void close() { end = true; notifyAll(); }
    private synchronized boolean away() { return away; } private synchronized boolean end() { return end; }

    @Override public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO); long mixer = 0; AudioTrack t = null; ParcelFileDescriptor[] pipe = null; InputStream in = null;
        try {
            int rate = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC); if (rate < 16000 || rate > 96000) rate = 48000; final int block = rate / 100; byte[] b = new byte[block * 4];
            pipe = ParcelFileDescriptor.createPipe(); in = new ParcelFileDescriptor.AutoCloseInputStream(pipe[0]); mixer = Native.mixer(rate, box); if (mixer == 0) { Main.log("sound off: no mixer"); return; } int size = 0, late = 0, faded = 0, broken = 0;
            while (!end()) {
                boolean q = away(); faded = q ? faded + 1 : 0;
                if (faded > 25) { if (t != null) { t.pause(); t.flush(); } synchronized (this) { while (away && !end) wait(); } faded = 0; if (t != null && !end()) t.play(); continue; }
                if (t == null) { t = open(rate, block); size = t.setBufferSizeInFrames(block * 3); late = 0; t.play(); Main.log("sound " + rate + " a second, " + size * 1000 / rate + " ms waiting, " + (t.getPerformanceMode() == AudioTrack.PERFORMANCE_MODE_LOW_LATENCY ? "the quick way" : "the ordinary way")); }
                int n = Native.mix(mixer, pipe[1].getFd(), block, q ? 1 : 0); if (n != b.length) throw new java.io.IOException("the game gave " + n); int k = 0; while (k < n) { int r = in.read(b, k, n - k); if (r <= 0) throw new java.io.IOException("pipe"); k += r; }
                int w = t.write(b, 0, n); if (w < 0) { t.release(); t = null; if (++broken > 20) throw new java.io.IOException("player " + w); Thread.sleep(200); continue; }        // the headphones went, or Android's sound service: a new player
                int u = t.getUnderrunCount(); if (u > late) { late = u; if (size > 0 && size < block * 5) { size = t.setBufferSizeInFrames(size + block); Main.log("sound came late, " + size * 1000 / rate + " ms waiting now"); } }
            }
        } catch (Throwable e) { Main.log("sound off: " + e); } finally { if (t != null) t.release(); if (mixer != 0) Native.mute(mixer); try { if (in != null) in.close(); if (pipe != null) pipe[1].close(); } catch (Throwable e) { /* closing anyway */ } }
    }
    private static AudioTrack open(int rate, int block) {
        int least = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
        return new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setTransferMode(AudioTrack.MODE_STREAM).setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY).setBufferSizeInBytes(Math.max(least, block * 5 * 4)).build();
    }
}
