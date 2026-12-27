"""Says in numbers what a raw Android screenshot shows, so an empty or one-coloured screen is noticed: python3 look.py shot.raw"""
import struct, sys
d = open(sys.argv[1], 'rb').read(); w, h = struct.unpack('<II', d[:8]); o = len(d) - w * h * 4
rows, vals, cols = [], [], set()
for gy in range(6):
    r = []
    for gx in range(12):
        s = n = 0
        for y in range(gy * h // 6, (gy + 1) * h // 6, 9):
            for x in range(gx * w // 12, (gx + 1) * w // 12, 9):
                p = o + (y * w + x) * 4; c = d[p:p + 3]; s += sum(c); n += 3; cols.add((c[0] >> 3, c[1] >> 3, c[2] >> 3))
        r.append(s // n); vals.append(s // n)
    rows.append(' '.join('%3d' % v for v in r))
ok = len(cols) > 60 and max(vals) - min(vals) > 25
print('PICTURE %dx%d, %d colours, brightness %d to %d, %s' % (w, h, len(cols), min(vals), max(vals), 'ok' if ok else 'EMPTY')); print('\n'.join(rows))
