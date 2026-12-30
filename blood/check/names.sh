#!/bin/bash
# Do the shell and the game's library fit together? Every class of the shell is in the dex, every native call has its function
# in the library with the same numbers in the same order, and the library offers nothing the shell doesn't know. Use: names.sh CLASSES.dex LIBRARY.so
set -e; cd "$(dirname "$0")/.."; T=$(mktemp -d /tmp/blood-names-XXXXXX); dexdump "$1" > "$T/dex.txt"; NM=$(command -v llvm-nm || command -v nm); "$NM" -D --defined-only "$2" > "$T/lib.txt"
python3 - "$T/dex.txt" "$T/lib.txt" <<'P'
import glob, re, sys
dex, lib = open(sys.argv[1]).read(), {l.split()[-1].split('@')[0] for l in open(sys.argv[2]) if l.strip()}; bad = []
have = set(re.findall(r"Class descriptor\s*: 'L([^;]+);'", dex)); want = {re.search(r'src/(.*)\.java', f)[1] for f in glob.glob('android/src/**/*.java', recursive=True)}
bad += ['class %s is not in the dex' % c for c in sorted(want - have)]
man = open('android/AndroidManifest.xml').read(); pkg = re.search(r'package="([^"]+)"', man)[1]
bad += ['the manifest names .%s, which is not there' % c for c in re.findall(r'android:name="\.(\w+)"', man) if '%s/%s' % (pkg.replace('.', '/'), c) not in have]
native = {}
for c in re.split(r'\n\s*Class #\d+\s', dex):
    d = re.search(r"Class descriptor\s*: 'L([^;]+);'", c)
    for n, t, a in re.findall(r"name\s*: '([^']+)'\s*\n\s*type\s*: '([^']+)'\s*\n\s*access\s*: 0x[0-9a-f]+ \(([^)]*)\)", c):
        if 'NATIVE' in a: native['Java_' + '_'.join(x.replace('_', '_1') for x in d[1].split('/') + [n])] = t
LETTER = dict(u64='J', i64='J', i32='I', f32='F'); told = {}
for f in glob.glob('game/*.blood'):
    for n, a, r in re.findall(r'@export\("(Java_\w+)"\)\s*\npub fn \w+\(([^)]*)\)(?: -> (\w+))?', open(f).read()):
        told[n] = '(%s)%s' % (''.join(LETTER.get(x.split(':')[1].strip(), '?') for x in a.split(',')[2:]), LETTER.get(r, '?') if r else 'V')
for n, t in sorted(native.items()):
    if n not in lib: bad.append(n + ' is not in the library')
    if told.get(n) != t: bad.append('%s: the shell says %s, the game %s' % (n, t, told.get(n)))
bad += [n + ' is in the library, but the shell does not know it' for n in sorted(lib) if n.startswith('Java_') and '_Native_test' not in n and n not in native]
if not native: bad.append('no native call was found in the dex')
print('\n'.join('STOP: ' + b for b in bad) if bad else 'names: %d classes, %d native calls, all there and alike' % (len(have), len(native))); sys.exit(bool(bad))
P
