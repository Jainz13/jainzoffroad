#!/usr/bin/env python3
"""The whole game played with a made-up PS5 pad, as the Java version's PadTest does. Use: pad.py LIB PACK [PICTURE_PREFIX]. PART=drive leaves the pages out"""
import ctypes as C, math, os, struct, sys, time
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'tools')); from desk import Desk
KEY = dict(cross=96, circle=97, square=99, triangle=100, l1=102, r1=103, create=109, options=108, l3=106, r3=107, up=19, down=20, left=21, right=22, touch=188)
WHAT = 'state car part job way x z steer gear diffs hand cam yaw drive on speed lamps tab bound winch rope auto feel fx fy shaking rpm pushing'.split()
PAGES = """?garage;k right;?on 1;pic garage;cash;s -1 0;w 1;s 0 0;w 2;s -1 0;w 1;s 0 0;w 2;k cross;w 3;?car 0;k left;k cross;w 3;?car 8;k right;k right;w 2;k cross;w 3;?shop;pic shop;k right;k left;k cross;w 1;k cross;w 4;?part 1;k circle;w 2;?garage;
k options;w 2;?menu;?tab 0;pic menu;k r1;w 1;?tab 1;k r1;w 1;?tab 2;k down;k cross;w 2;?feelpage;pic feel;k down;k cross;w 6;?pushing;k circle;w 2;?menu;k r1;w 1;?tab 3;k l1;w 1;?tab 2;k cross;w 2;?padpage;pic pad;k down;k down;k cross;w 2;pic ask;k square;w 2;?bound 3 2;?bound 4 4;k right;k right;k down;w 1;k cross;w 1;?bound 3 4;?bound 4 2;k circle;w 2;?menu;k options;w 2;?garage;k right;w 1"""
DRIVE = """?garage;k cross;w 5;arrive;?drive;w 20;mark;t 0 1;w 90;t 0 0;?moved;?shaking;?rpm;pic drive;s 1 0;w 12;?steer 1;s .5 0;w 12;s 0 0;t 1 0;w 45;?steer 0;?slow;t 0 1;w 20;?gear 1;t 0 0;k right;?diffs 1;k up;w 2;?low;t 1 0;w 60;?gear -1;?back;t 0 1;w 60;?gear 1;t 0 0;w 5;k l1;?hand 1;w 60;?slow;k l1;?hand 0;k r1;?lamps 1;k r1;k circle;w 2;?jobs;k circle;w 2;?drive;r 1 0;w 10;?looks;r 0 0;k r3;w 1;?yaw 0;k triangle;?cam 1;k triangle;k triangle;k triangle;?cam 0;
w 20;k cross;w 3;?jobs;pic jobs;k down;k down;k cross;w 5;?drive;?job 1;w 3;k create;w 3;?map;s -.8 1;w 10;s 0 0;w 2;pic map;k cross;w 2;?way 1;k cross;w 2;?way 0;k circle;w 2;?drive;k touch;w 6;?auto 1;s .8 0;w 10;s 0 0;?auto 0;t 1 0;w 30;t 0 0;tree;w 10;k square;w 2;?winch 1;down square;w 14;?rope 1;pic winch;up square;w 3;?winch 1;k square;w 2;?winch 0;
k options;w 2;?menu;k circle;w 2;?drive;touch;w 2;?on 0;pic touch;k r3;w 2;?on 1;t 0 1;w 5;gone;w 3;?menu;?on 0"""
STATE = dict(drive=2, garage=3, shop=4, jobs=5, map=6, menu=7, feelpage=9, padpage=20)
d = Desk(sys.argv[1], sys.argv[2], *([640, 288] if len(sys.argv) > 3 else [320, 144])); out = sys.argv[3] if len(sys.argv) > 3 else None; bad = 0
if not d.go('start'): sys.exit('start failed')
def num(n, i=0): return d.go('testPad', C.c_int(WHAT.index(n)), C.c_int(int(i)), res=C.c_float)
def key(c, down): d.go('key', C.c_int(c), C.c_int(down), res=None)
def axis(i, v): d.go('axis', C.c_int(i), C.c_float(v), res=None)
def loaded():
    t = time.time()
    while d.go('state') in (0, 1):
        d.frame()
        if time.time() - t > 150: sys.exit('still loading')
loaded(); d.go('range', C.c_int(-1), *[C.c_float(0)] * 3, res=None)
for a in (0, 1, 11, 14, 15, 16): d.go('range', C.c_int(a), C.c_float(-1), C.c_float(1), C.c_float(.03), res=None)
for a in (17, 18): d.go('range', C.c_int(a), C.c_float(0), C.c_float(1), C.c_float(0), res=None)
n = b'DualSense Wireless Controller'; n += b'\0' * (-len(n) % 8)
for i in range(0, len(n), 8): d.go('word', C.c_int(1), C.c_int(0 if i == 0 else 2 if i + 8 >= len(n) else 1), C.c_uint64(struct.unpack('<Q', n[i:i + 8])[0]), res=None)
d.go('testStand', C.c_int(-1), res=None); d.go('pad', C.c_int(0x54c), C.c_int(0), res=None); t0 = time.time(); frames = 0; mark = (0, 0)
def frame():
    global frames; d.frame(1 / 30); frames += 1
for line in (DRIVE if os.environ.get('PART') == 'drive' else PAGES + ';' + DRIVE).replace('\n', '').split(';'):
    q = line.split(); c = q[0]
    if c == 'k': frame(); key(1000 + KEY[q[1]], 1); frame(); frame(); key(1000 + KEY[q[1]], 0); frame()
    elif c in ('down', 'up'): key(1000 + KEY[q[1]], c == 'down'); frame()
    elif c == 'w': [frame() for i in range(int(q[1]))]
    elif c in 'srt': a, b = dict(s=(100, 101), r=(111, 114), t=(117, 118))[c]; axis(a, float(q[1])); axis(b, float(q[2])); axis(199, 0); frame()
    elif c == 'arrive': loaded()
    elif c == 'pic': out and d.save(out + '-' + q[1] + '.png')
    elif c == 'cash': d.go('testStand', C.c_int(99999), res=None)
    elif c == 'tree': d.go('testStand', C.c_int(0), res=None)
    elif c == 'mark': mark = (num('x'), num('z'))
    elif c == 'touch': d.touch(0, 0, 300, 120); d.touch(0, 2, 300, 120); frame()
    elif c == 'gone': key(999, 1); frame()
    else:
        w = c[1:]; v = None
        if w in STATE: ok = num('state') == STATE[w]
        elif w == 'moved': ok = math.hypot(num('x') - mark[0], num('z') - mark[1]) > 6
        elif w == 'slow': ok = abs(num('speed')) < 1
        elif w == 'back': ok = num('speed') < -.8
        elif w == 'low': ok = num('drive') == 2
        elif w == 'looks': ok = num('yaw') > .3
        elif w == 'shaking': ok = num('shaking') > 0
        elif w == 'pushing': ok = num('pushing') > 0
        elif w == 'rpm': ok = num('rpm') > 700
        elif w == 'bound': ok = num('bound', q[1]) == float(q[2])
        else: ok = abs(num(w) - float(q[1])) < .03
        bad += not ok; print(('ok   ' if ok else 'FAIL ') + line[1:] + ('' if ok else '   state %d, at %d,%d, %s %.2f' % (num('state'), num('fx'), num('fy'), w, num(w) if w in WHAT else 0)), flush=True)
print('ALL OK' if not bad else '%d FAILED' % bad, '%d pictures, %d s' % (frames, time.time() - t0)); d.end(); sys.exit(bad)
