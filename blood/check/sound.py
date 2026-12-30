"""Java's sound against Blood's: loudness and spectrum of twelve pieces of 10 s, and saves them as wav."""
import sys, wave, numpy as np
o = sys.argv[1]; J = np.fromfile(o + '/java.pcm', '<i2'); names = 'road road2 soft soft2 rails rails2 idle revving rain+thunder wind+water winch+gears slip+knocks'.split()
def wav(f, a, r):
    with wave.open(f, 'wb') as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(r); w.writeframes(a.tobytes())
def bands(a, r):
    n = 4096; k = len(a) // n; s = (np.abs(np.fft.rfft(a[:k * n].reshape(k, n) * np.hanning(n))) ** 2).mean(0); f = np.fft.rfftfreq(n, 1 / r); e = [40, 100, 250, 600, 1500, 4000, 9000]
    return np.array([10 * np.log10(s[(f >= p) & (f < q)].sum() + 1e-9) for p, q in zip(e, e[1:])])
db = lambda a: 20 * np.log10(np.sqrt((a.astype(float) ** 2).mean()) + 1e-9); wav(o + '/java.wav', J, 32000)
for r in (32000, 48000):
    B = np.fromfile(o + '/blood%d.pcm' % r, '<i2'); wav(o + '/blood%d.wav' % r, B, r); assert len(B) == 120 * r
    for i, n in enumerate(names):
        j, b = J[i * 320000:(i + 1) * 320000], B[i * 10 * r:(i + 1) * 10 * r]; d = bands(b, r) - bands(j, 32000); same = ' samples apart: at most %d, rms %.1f' % (np.abs(j.astype(int) - b).max(), np.sqrt(((j.astype(float) - b) ** 2).mean())) if r == 32000 else ''
        print('%5d %-14s level %6.1f dB, Blood %+.2f; six bands 40 Hz to 9 kHz apart by %s dB%s' % (r, n, db(j), db(b) - db(j), ' '.join('%+.1f' % x for x in d), same))
