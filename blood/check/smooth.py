#!/usr/bin/env python3
"""How even the pictures come: the car goes along a road at a steady speed, 120 pictures a second, and the longest ones are listed with what took the time (this thread's own time, so other programs do not count; the parts are by the clock).
   Use: smooth.py LIB PACK [ROAD FROM_METRES SECONDS KMH QUALITY]. For the processor's share alone, put a graphics library that does nothing first (LD_LIBRARY_PATH) and set MUTE=its file."""
import ctypes as C, os, sys, time
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'tools')); from desk import Desk
a = sys.argv; road, start, secs, kmh, q = (int(a[3]), float(a[4]), float(a[5]), float(a[6]), int(a[7])) if len(a) > 7 else (0, 100, 60, 90, 1); mute = os.environ.get('MUTE'); hz = 120
d = Desk(a[1], a[2], 1280, 576, gl=not mute); m = C.CDLL(mute) if mute else None
def take(i):
    if not m: return 0
    m.mute_take.restype = C.c_long; return m.mute_take(i)
def f(n, *v, res=None): return d.go(n, *[C.c_int(x) if isinstance(x, int) else C.c_float(x) for x in v], res=res)
hands = [d.hand]
for i in range(int(os.environ.get('HANDS', '1')) - 1): import threading; h = threading.Thread(target=d.land, args=(d.go('mail', res=C.c_uint64),), daemon=True); h.start(); hands.append(h)
d.go('start'); d.settle(); f('testSet', 0, q); f('testSet', 1, 2)
if road < 0:
    for i in range(400):
        k = f('testRoad', i, 0, res=C.c_float)
        if k < 0: break
        print(i, 'kind', int(k), 'middle %.0f %.0f' % (f('testRoad', i, 1, res=C.c_float), f('testRoad', i, 2, res=C.c_float)), 'length %.0f' % f('testRide', i, 0.0, 0.0, res=C.c_float))
    d.end(); sys.exit()
v = kmh / 3.6; long = f('testRide', road, start, v, res=C.c_float); x, z = f('testPad', 5, 0, res=C.c_float), f('testPad', 6, 0, res=C.c_float); f('testGo', x, z)
t = time.time()
while True:
    d.frame()
    if d.go('state') == 2: break
    if time.time() - t > 60: sys.exit('stuck')
for i in range(60): d.frame(1 / hz); 
part = 'land fine choose shadows mirror scene rest taking'.split(); rows = []; take(0); asked = 0; t0 = time.time()
for i in range(int(secs * hz)):
    s = start + v * i / hz; s = s % (2 * long - 20); s = s if s < long - 10 else 2 * (long - 10) - s; f('testRide', road, max(0., s), v, res=C.c_float)
    m0 = d.go('testPart', C.c_int(8), res=C.c_double); a0 = time.thread_time(); d.frame(1 / hz); ms = (time.thread_time() - a0) * 1e3; m1 = d.go('testPart', C.c_int(8), res=C.c_double)
    rows.append((ms, i, [d.go('testPart', C.c_int(k), res=C.c_double) for k in range(8)], take(0) / 1024, m1 - m0))
    w = i / hz - (time.time() - t0)    # the land threads get the time they would have
    if w > 0: time.sleep(w)
rows.sort(key=lambda r: -r[0]); n = len(rows); g = lambda p: rows[int(n * p)][0]
print('%d pictures, mean %.2f ms, half below %.2f, 1%% above %.2f, 0.1%% above %.2f, longest %.2f; %d above 3 ms, %d above 5; %.1f askings for memory a picture; pieces of land made %d' % (n, sum(r[0] for r in rows) / n, g(.5), g(.01), g(.001), rows[0][0], sum(r[0] > 3 for r in rows), sum(r[0] > 5 for r in rows), sum(r[4] for r in rows) / n, d.made))
for r in rows[:14]: print('%6.2f ms at %6.2f s: ' % (r[0], r[1] / hz) + ', '.join('%s %.2f' % (p, k) for p, k in zip(part, r[2])) + ', before drawing about %.2f; %d kB sent, %d askings' % (r[0] - sum(r[2]), r[3], r[4]))
d.stop = True; [h.join(20) for h in hands]
