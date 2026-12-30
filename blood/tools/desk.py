#!/usr/bin/env python3
"""Runs the game's library on a computer without a screen, through the same calls the phone's shell makes, and saves pictures.
   Use: desk.py LIB PACK OUT.png [W H [FRAMES]]"""
import ctypes as C, ctypes.util, os, struct, sys, zlib
class Desk:
    def __init__(s, lib, pack, w=1280, h=576, gl=True):
        s.w, s.h = w, h
        if gl: s.context(w, h)
        s.l = C.CDLL(lib); s.fd = os.open(pack, os.O_RDONLY); s.game = s.call('open', C.c_uint64, C.c_int(s.fd), C.c_int64(0), C.c_int(2))
        if not s.game: sys.exit('open failed')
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
    for i in range(int(a[6]) if len(a) > 6 else 3): d.go('frame', C.c_int(w), C.c_int(h), C.c_float(1 / 60))
    d.save(a[3])
