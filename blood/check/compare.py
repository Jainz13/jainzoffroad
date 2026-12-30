#!/usr/bin/env python3
"""Compares two lists of world values (Java, Blood). Use: compare.py JAVA.txt BLOOD.txt"""
import struct, sys, collections
f = lambda s: struct.unpack('<f', struct.pack('<i', int(s)))[0]
a, b = [open(p).read().splitlines() for p in sys.argv[1:3]]
worst = collections.defaultdict(float); bad = collections.Counter(); n = collections.Counter(); shown = 0
print(len(a), 'and', len(b), 'lines')
for i, (x, y) in enumerate(zip(a, b)):
    x, y = x.split(), y.split(); t = x[0]
    if t != y[0] or len(x) != len(y): print('line', i + 1, 'differs in kind:', x[:4], y[:4]); break
    n[t] += 1
    if t in ('roads', 'road', 'trees', 'rocks', 'words', 'pieces', 'plane', 'heights', 'picture', 'side') and (len(x) == 7 or t != 'road'):
        if x != y:
            bad[t] += 1
            if bad[t] < 4: print(i + 1, x, y)
        continue
    for k in range(1, len(x)):
        p, q = f(x[k]), f(y[k]); d = abs(p - q)
        if t == 'treesum': d /= max(1, abs(p))
        key = '%s.%d' % (t, k)
        if d > worst[key]: worst[key] = d
print(dict(n)); print('lists that differ:', dict(bad))
if not any(worst.values()): print('no number differs at all')
for k, v in sorted(worst.items()):
    if v: print('%-12s largest difference %.7g' % (k, v))
