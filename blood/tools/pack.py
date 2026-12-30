#!/usr/bin/env python3
"""Puts all the game's data files into one, so the game can read it straight out of the APK. Use: pack.py ASSETS_FOLDER OUT"""
import os, struct, sys
src, out = sys.argv[1], sys.argv[2]
files = sorted(os.path.relpath(os.path.join(d, f), src) for d, _, fs in os.walk(src) for f in fs)
if os.environ.get('ONLY'): files = [f for f in files if f.startswith(tuple(os.environ['ONLY'].split(',')))]  # a small test app needs only some
at = 8 + 56 * len(files); at += -at % 16; head = [struct.pack('<4sI', b'JPK1', len(files))]; body = []
for f in files:
    b = open(os.path.join(src, f), 'rb').read(); name = f.encode()
    if len(name) > 47: sys.exit('name too long: ' + f)
    head.append(struct.pack('<48sII', name, at, len(b))); b += b'\0' * (-len(b) % 16); body.append(b); at += len(b)
h = b''.join(head); h += b'\0' * (-len(h) % 16)
with open(out, 'wb') as o: o.write(h); [o.write(b) for b in body]
print(len(files), 'files,', at, 'bytes')
