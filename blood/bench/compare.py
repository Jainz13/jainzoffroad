"""How far two runs of the drives are apart, and what a step costs in each. compare.py path A.txt B.txt | compare.py time JAVA*.txt -- BLOOD*.txt"""
import math, statistics, sys

def read(files):
    path, time = {}, {}
    for f in files:
        for line in open(f):
            a = line.split()
            if a[0] == "P" and (a[1], int(a[2])) not in path: path[a[1], int(a[2])] = [float(x) for x in a[3:]]
            elif a[0] == "T" and int(a[2]) >= 4: time.setdefault(a[1], []).append(float(a[3]))
    return path, time

if sys.argv[1] == "path":
    (a, _), (b, _) = read(sys.argv[2:3]), read(sys.argv[3:4])
    for n in dict.fromkeys(k[0] for k in a):
        print(n)
        for t in [0, 1] + list(range(5, 61, 5)):
            row = f"  {t:3d} s, {math.dist(a[n, t][:3], b[n, t][:3]):8.4f} m apart"
            for q in (a[n, t], b[n, t]): row += f" | {q[0]:8.2f} {q[1]:6.2f} {q[2]:8.2f} {q[3]:6.2f} m/s {q[4]:5.0f} rpm g{q[5]:.0f} harm {q[6]:.2f}"
            print(row)
else:
    k = sys.argv.index("--")
    j, b = read(sys.argv[2:k])[1], read(sys.argv[k + 1:])[1]
    for n in j:
        m = [statistics.median(q[n]) for q in (j, b)]
        print(f"{n:6s} Java {m[0]:7.0f} ns ({min(j[n]):.0f} to {max(j[n]):.0f}, {len(j[n])} rounds)   Blood {m[1]:7.0f} ns ({min(b[n]):.0f} to {max(b[n]):.0f}, {len(b[n])} rounds)   Blood takes {m[1] / m[0]:.2f} of Java's time")
