#!/usr/bin/env python3
"""Compares two lists of words and numbers line by line, however a number is written. Use: same.py JAVA.txt BLOOD.txt"""
import sys
def num(s):
    try: return float(s)
    except ValueError: return s
a, b = [open(p).read().splitlines() for p in sys.argv[1:3]]
bad = [(x, y) for x, y in zip(a, b) if x != y and [num(s) for s in x.split()] != [num(s) for s in y.split()]]
print(len(a), 'and', len(b), 'lines,', len(bad), 'differ')
for x, y in bad[:10]: print('Java ', x); print('Blood', y)
