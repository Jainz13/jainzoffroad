#!/usr/bin/env python3
"""Runs the game's library on a computer without a screen, through the same calls the phone's shell makes, and saves pictures.
   Use: desk.py LIB PACK OUT.png [W H [FRAMES [WHAT...]]]
   FRAMES count from the moment of driving. WHAT is at such a frame: 30:down:0:1400:600 30:move:0:1420:600 90:up:0 (finger, pixels), 60:shot:FILE.png, 5:key:2:1, 9:axis:1:0.7, 9:tap:1200:50 (page of 720 units), 0:demo"""
import ctypes as C, ctypes.util, os, struct, sys, threading, time, zlib
class Desk:
    def __init__(s, lib, pack, w=1280, h=576, gl=True, save=None):
        s.w, s.h = w, h
        if gl: s.context(w, h)
        s.l = C.CDLL(lib); s.fd = os.open(pack, os.O_RDONLY); s.game = s.call('open', C.c_uint64, C.c_int(s.fd), C.c_int64(0), C.c_int(2))
        if not s.game: sys.exit('open failed')
        if save: s.keep = os.open(save, os.O_RDWR | os.O_CREAT, 0o600); s.go('save_1file', C.c_int(s.keep), res=None)
        s.stop = False; s.made = 0; mail = s.go('mail', res=C.c_uint64); s.hand = threading.Thread(target=s.land, args=(mail,), daemon=True); s.hand.start()
    def land(s, mail):
        """the second thread, as in the phone's shell"""
        k = s.call('crew', C.c_uint64, C.c_int(s.fd), C.c_int64(0), C.c_int(2), C.c_uint64(mail))
        while k and not s.stop:
            r = s.call('work', C.c_int, C.c_uint64(k)); s.made += r > 0
            if r < 0: print('the land thread broke'); os._exit(1)
            if r == 0: time.sleep(.004)
    def end(s): s.stop = True; s.hand.join(20)
    def frame(s, dt=1 / 60):
        r = s.go('frame', C.c_int(s.w), C.c_int(s.h), C.c_float(dt))
        if not r: sys.exit('frame failed')
        return r
    def touch(s, finger, action, x=0, y=0): s.go('touch', C.c_int(finger), C.c_int(action), C.c_float(x), C.c_float(y), res=None)
    def settle(s, most=120):
        """draws until the land is there and a page or the road shows; gives the state"""
        t = time.time()
        while s.go('state') < 2:
            s.frame()
            if time.time() - t > most: s.save('/tmp/desk-stuck.png'); sys.exit('still loading')
        return s.go('state')
    def arrive(s, most=120):
        """draws until the car stands on the road; out of the garage with a tap on Drive, or on the button for starting here"""
        t = time.time(); n = s.made
        while s.settle(most) != 2:
            if s.go('state') != 3: sys.exit('a page is open')
            s.tap(-169, 643)
        print('driving after %.1f s, %d pieces of land' % (time.time() - t, s.made))
    def tap(s, x, y, draw=2):
        """a finger down and up at a place on the page of 720 units; x below 0 counts from the right edge"""
        k = max(1280, 720 * s.w / s.h) / s.w; top = (s.h * k - 720) / 2; x = x / k + (s.w if x < 0 else 0); y = (y + top) / k
        s.touch(9, 0, x, y); s.touch(9, 2, x, y)
        for i in range(draw): s.frame()
    def do(s, what):
        a = what[1:]
        if a[0] in ('down', 'move', 'up'): s.touch(int(a[1]), ('down', 'move', 'up').index(a[0]), *[float(v) for v in a[2:4]])
        elif a[0] == 'tap': s.tap(float(a[1]), float(a[2]))
        elif a[0] == 'shot': s.save(a[1])
        elif a[0] == 'key': s.go('key', C.c_int(int(a[1])), C.c_int(int(a[2])), res=None)
        elif a[0] == 'axis': s.go('axis', C.c_int(int(a[1])), C.c_float(float(a[2])), res=None)
        elif a[0] == 'demo': s.go('demo', res=None)
    def call(s, name, res, *a):
        f = getattr(s.l, 'Java_com_jainz_blood_Native_' + name); f.restype = res; r = f(C.c_uint64(0), C.c_uint64(0), *a)
        c = s.l.blood_last_trap_code; c.restype = C.c_int
        if c(): m = s.l.blood_last_trap_msg; m.restype = C.c_char_p; sys.exit('TRAP in %s: %s' % (name, m()))
        return r
    def go(s, name, *a, res=C.c_int): return s.call(name, res, C.c_uint64(s.game), *a)
    def context(s, w, h):
        E = s.e = C.CDLL('libEGL.so.1'); E.eglGetPlatformDisplay.restype = C.c_void_p; E.eglCreateContext.restype = C.c_void_p; E.eglCreatePbufferSurface.restype = C.c_void_p
        d = C.c_void_p(E.eglGetPlatformDisplay(0x31DD, None, None)); assert E.eglInitialize(d, None, None); E.eglBindAPI(0x30A0)
        I = lambda *a: (C.c_int * len(a))(*a); cfg = C.c_void_p(); n = C.c_int()
        assert E.eglChooseConfig(d, I(0x3033, 1, 0x3040, 0x40, 0x3024, 8, 0x3023, 8, 0x3022, 8, 0x3021, 8, 0x3025, 16, 0x3038), C.byref(cfg), 1, C.byref(n)) and n.value
        x = C.c_void_p(E.eglCreateContext(d, cfg, None, I(0x3098, 3, 0x3038))); p = C.c_void_p(E.eglCreatePbufferSurface(d, cfg, I(0x3057, w, 0x3056, h, 0x3038))); assert E.eglMakeCurrent(d, p, p, x)
        s.gl = C.CDLL('libGLESv2.so.2')
    def save(s, f):
        b = C.create_string_buffer(s.w * s.h * 4); s.gl.glBindFramebuffer(0x8D40, 0); s.gl.glPixelStorei(0xD05, 1); s.gl.glReadPixels(0, 0, s.w, s.h, 0x1908, 0x1401, b); e = s.gl.glGetError(); r = b.raw
        rows = b''.join(b'\0' + bytes(x for i in range(0, s.w * 4, 4) for x in r[y * s.w * 4 + i:y * s.w * 4 + i + 3]) for y in range(s.h - 1, -1, -1))
        k = lambda t, d: struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
        open(f, 'wb').write(b'\x89PNG\r\n\x1a\n' + k(b'IHDR', struct.pack('>IIBBBBB', s.w, s.h, 8, 2, 0, 0, 0)) + k(b'IDAT', zlib.compress(rows, 6)) + k(b'IEND', b'')); print(f, 'gl error', hex(e))
if __name__ == '__main__':
    a = sys.argv; w, h = (int(a[4]), int(a[5])) if len(a) > 5 else (1280, 576); d = Desk(a[1], a[2], w, h)
    if not d.go('start'): sys.exit('start failed')
    n = int(a[6]) if len(a) > 6 else 3; todo = [w.split(':') for w in a[7:]]; d.arrive(); t = time.time()
    for i in range(n):
        for x in todo:
            if int(x[0]) == i: d.do(x)
        d.frame()
        if d.go('state') == 1: d.settle()
    print('%d pictures, %.1f ms each' % (n, (time.time() - t) * 1000 / max(1, n))); d.end(); d.save(a[3])
