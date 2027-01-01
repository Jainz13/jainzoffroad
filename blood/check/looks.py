#!/usr/bin/env python3
"""Pictures at given places, to be laid beside those of the Java version's test/Shot. Use: looks.py LIB PACK OUT_PREFIX LIST [W H]. LIST: a file with lines `name x z turn quality hour weather camera [frames]`, the numbers as Shot has them. GARAGE=1: one of the garage first. LOST=1: the graphics are made again before each picture"""
import ctypes as C, math, os, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'tools')); from desk import Desk
a = sys.argv; d = Desk(a[1], a[2], *([int(a[5]), int(a[6])] if len(a) > 6 else [640, 288])); s = 1 / 60
def f(n, *v): d.go(n, *[C.c_int(x) if isinstance(x, int) else C.c_float(x) for x in v], res=None)
if os.environ.get('SAFE'): f('safe')
if not d.go('start'): sys.exit("start failed")
d.settle()
if os.environ.get('GARAGE'):
    f('testSet', 0, 2); f('testSet', 1, 0)
    for i in range(30): d.frame(s)
    d.save(a[3] + 'garage.png')
for l in open(a[4]):
    n, x, z, turn, *r = l.split(); x, z = float(x), float(z); r = [int(v) for v in r]
    for i in range(4): f('testSet', i, r[i])
    f('testGo', x, z); d.settle(); f('testPut', x, z, math.radians(float(turn)))
    for i in range(r[4] if len(r) > 4 else 30):
        d.frame(s)
        if i == 10 and os.environ.get('LOST'): assert d.go('start'); d.settle()
    d.save(a[3] + n + '.png')
d.end()
