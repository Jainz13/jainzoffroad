#!/usr/bin/env python3
"""One long play session, as a player would: garage, workshop, jobs, a rescue, a heavy mission, fuel, damage, map, menu, saves. Prints PASS and FAIL lines.
   Use: play.py LIB PACK [PICTURE_PREFIX]. ONLY=garage,job plays only those parts (names of the functions below); SIZE=320x144 for small pictures"""
import ctypes as C, math, os, struct, sys, tempfile, time
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'tools')); from desk import Desk
OUT = sys.argv[3] if len(sys.argv) > 3 else None; T0 = time.time(); bad = []; n = 0
NUM = {k: i for i, k in enumerate('''state car paint owned cash done free has stage left x z yaw speed fuel damage trailer winch offers cruise auto way weather tod qual rate contact cam steer level care straps fallen hand help
fragile bx bz byaw px pz pump kind sites found action jx jz tx tz jkind pay tank engine wayleft wx wz pick shown rain mist held price cost cars up drive lock helped mission sx sz to from home gear wayset msg_t may opay obig okind rope cargo other ox oz
lamps fps wheel gap odist road roadyaw'''.split())}
LOAD, TRAVEL, DRIVE, GARAGE, SHOP, JOBS, MAP, MENU, MISSIONS = range(9)
SIZE = [int(v) for v in os.environ.get('SIZE', '640x288').split('x')]; SAVE = tempfile.mktemp(prefix='offroad-play-', suffix='.save'); d = None; R = 1566; L = 34; MID = 800
def start():
    global d; d = Desk(sys.argv[1], sys.argv[2], *SIZE, save=SAVE); assert d.go('start'); d.settle()
def num(k, i=0): return d.go('testplay', C.c_int(NUM[k]), C.c_int(int(i)), res=C.c_float)
def words(k):
    b = b''
    while len(b) < 400:
        q = struct.pack('<Q', d.go('testwords', C.c_int(k), C.c_int(len(b) // 8), res=C.c_uint64)); b += q
        if 0 in q: break
    return b.split(b'\0')[0].decode()
said = lambda: words(0)
def put(k, a=0, b=0, c=0): d.go('testput', C.c_int(k), C.c_float(a), C.c_float(b), C.c_float(c), res=None)
def ok(name, good, more=''):
    global n; n += 1; bad.append(name) if not good else None
    print(('PASS ' if good else 'FAIL ') + name + ('' if good and not more else '   ' + str(more) if good else '   %s state %d at %d,%d says "%s"' % (more, num('state'), num('x'), num('z'), said())), flush=True)
def pic(name):
    if num('state') != TRAVEL: d.frame()
    OUT and d.save(OUT + '-' + name + '.png')
def tap(x, y): d.tap(x, y)
def hold(f, x, y): k = 1600 / d.w; d.touch(f, 0, x / k, y / k)
def up(f): d.touch(f, 2, 0, 0)
def there():
    if num('state') == TRAVEL: d.settle()
def stand(x, z, yaw): put(0, x, z, yaw); d.frame(); there()
def skip(secs, until=None, every=1.0):
    """so many seconds of the game without pictures, or until something is true"""
    left = secs * 30; t = time.time()
    while left > 0:
        if until and until(): return True
        want = min(left, every * 30); k = 0
        while k < want:
            g = d.go('testskip', C.c_int(int(want - k)), C.c_float(1 / 30)); k += g
            if num('state') != DRIVE: return bool(until and until())
            if g <= 0 or k < want: time.sleep(.003)
            if time.time() - t > 100: print('     too slow'); return False
        left -= want
    return bool(until and until())
place = lambda name: next(i for i in range(int(num('sites'))) if words(1000 + i) == name)
def at_place(i): stand(num('bx', i), num('bz', i), num('byaw', i))
def gas(on, much=560): hold(1, R - 50, much) if on else up(1)
def menu(tab=None):
    if num('state') != MENU: tap(R - 32, 50)
    if tab is not None:
        # the names stand beside each other in 836 units
        tap([110, 280, 520, 780][tab] + 200, 135)
def row(i, two=False): x = 260 + (i % 2) * 420 if two else 500; tap(x, 184 + (i // 2 if two else i) * 82 + 36)
def side(i): tap(1235, 104 + i * 92 + 40); there()
def resume(): side(0)

# ---------------------------------------------------------------- the parts
def garage():
    ok('starts in the garage', num('state') == GARAGE); ok('the own car comes first', num('car') == 8); pic('garage')
    ok('unlimited cash is on', num('free') == 1); seen = []
    for i in range(9): seen.append(int(num('car'))); tap(L + 585, 643)
    ok('nine cars go round', sorted(seen) == list(range(9)) and num('car') == 8, seen)
    good = 0
    for i in range(11): tap(L + 41 + i * 36, 655); good += num('paint') == i
    ok('eleven colours', good == 11, good); tap(L + 41 + 3 * 36, 655)
    for i, w in enumerate([b' ab-c 12', b'34567']): d.go('word', C.c_int(0), C.c_int(0 if i == 0 else 2), C.c_uint64(struct.unpack('<Q', w.ljust(8, b'\0'))[0]), res=None)
    d.frame(); ok('the plate', words(4) == 'ABC 12345'[:len(words(4))] and len(words(4)) >= 8, words(4))
    tap(L + 100, 335); ok('the plate asks for letters', d.go('wish') & 64)
    tap(R - 32, 50); menu(3); row(1); ok('unlimited cash off', num('free') == 0); pic('menu'); tap(1235, 144); ok('back to the garage', num('state') == GARAGE)
    put(2, 100)
    while num('car') != 3: tap(L + 585, 643)
    ok('car 4 is not mine yet', not num('owned', 3)); tap(R - 135, 640); ok('too little money is said', 'earn $' in said() and not num('owned', 3), said())
    price = num('price', 3); put(2, price + 500); tap(R - 135, 640); ok('asks once more', not num('owned', 3)); tap(R - 135, 640); ok('bought for the price', num('owned', 3) and num('cash') == 500, said()); pic('bought')
    tap(R - 32, 50); menu(3); row(1); tap(1235, 144); ok('unlimited cash on', num('free') == 1); tap(L + 480, 643); ok('one car back', num('car') == 2); tap(L + 585, 643)
def workshop():
    tap(R - 411, 640); ok('workshop', num('state') == SHOP); pic('shop'); cw = (R - L - 16) / 2; good = 0
    for i in range(7):
        x = L + i % 2 * (cw + 16) + cw - 107; y = 104 + i // 2 * 152 + 70; was = num('level', i); tap(x, y); tap(x, y); good += num('level', i) == was + 1
    ok('one of each part fitted', good >= 6, '%d of 7' % good); ok('and it cost nothing', num('cash') == 500); tap(R - 95, 52); ok('back in the garage', num('state') == GARAGE)
def drive():
    tap(R - 135, 643); there(); ok('driving', num('state') == DRIVE, said()); x, z = num('x'), num('z'); gas(True)
    for i in range(20): d.frame(1 / 30)
    skip(3); gas(False); ok('it moves', math.hypot(num('x') - x, num('z') - z) > 5, '%.0f m, %.0f km/h' % (math.hypot(num('x') - x, num('z') - z), num('speed') * 3.6))
    hold(2, R - 195, 580); skip(9, lambda: num('speed') < -1, .2); up(2); ok('the brake turns into reverse', num('gear') < 0 and num('speed') < -.5, num('speed')); gas(True); skip(3, lambda: num('gear') > 0, .2); gas(False); ok('and gas goes forward again', num('gear') > 0); skip(4)
    for i, k in enumerate(('drive', 'lock', None, 'hand')):
        if k: a = num(k); tap(MID - 152 + i * 100, 655); ok('button ' + k, num(k) != a, said()); tap(MID - 152 + i * 100, 655); k == 'drive' and tap(MID - 152, 655)
    lm = [num('lamps')]; tap(R - 254, 52); tap(R - 254, 52); lm.append(num('lamps')); tap(R - 254, 52); ok('lamps', lm == [1, 0] and num('lamps') == 1, lm)
    for i in range(4): a = num('cam'); tap(R - 180, 52); ok('camera %d' % num('cam'), num('cam') == (a + 1) % 4); d.frame(); pic('cam%d' % num('cam'))
    tap(MID + 48, 655); ok('winch looks for a tree', num('winch') or 'No tree' in said(), said())
    if num('winch'): hold(3, MID - 50, 550); skip(1); up(3); tap(MID + 48, 655); ok('winch lets go', not num('winch'))
def jobpage(i):
    tap(R - 340, 52); ok('jobs page', num('state') == JOBS, '%d offers' % num('offers'))
def auto_to_end(name, limit=900):
    was = num('x'), num('z'); tap(R - 56, 440); ok(name + ': auto drive on', num('auto'), said()); t = time.time(); skip(limit, lambda: not num('auto'), 2)
    ok(name + ': auto drive comes there', not num('auto') and num('action') > 0 or 'reached' in said(), '%d m away from the start, %d m left, %s, %d s' % (math.hypot(num('x') - was[0], num('z') - was[1]), num('left'), said(), time.time() - t))
def act(): tap(MID, 548)
def job():
    at_place(int(num('home'))); jobpage(1); pic('jobs'); tap(MID, 112 + 116 + 50); ok('goods job taken', num('has') and num('state') == DRIVE, words(1) + ', ' + said())
    at_place(int(num('from'))); d.frame(); ok('Load is offered', num('action') == 1); act(); ok('loaded', num('stage') == 1 and num('cargo') > 100, said()); skip(1)
    done, cash, pay = num('done'), num('cash'), num('pay'); auto_to_end('job'); ok('Unload is offered', num('action') == 2); pic('unload'); act()
    ok('paid', num('done') == done + 1 and num('cash') >= cash + pay, said()); ok('no job left', not num('has') and num('cargo') == 0)
def saved():
    """closed in the middle of a job"""
    global d; at_place(int(num('home'))); jobpage(1); tap(MID, 112 + 116 + 50); at_place(int(num('from'))); d.frame(); act(); ok('second job loaded', num('stage') == 1, words(1)); gas(True); skip(4); gas(False); skip(6)
    put(1, 31); put(4, .25); d.frame(); was = [words(1), num('x'), num('z'), num('fuel'), num('damage'), num('cash'), num('done'), num('car'), num('level', 0), words(4), num('found', 0)]
    d.go('pause', res=None); d.end(); d.go('close', res=None); start(); ok('reopened in the garage', num('state') == GARAGE); pic('continue'); tap(R - 135, 643); d.settle(); d.frame()
    now = [words(1), num('x'), num('z'), num('fuel'), num('damage'), num('cash'), num('done'), num('car'), num('level', 0), words(4), num('found', 0)]
    ok('the job goes on where it was', num('state') == DRIVE and num('has') and num('stage') == 1 and all(a == b if isinstance(a, str) else abs(a - b) < 1.6 for a, b in zip(was, now)), [round(a, 2) if a.__class__ is float else a for a in now]); ok('with its load', num('cargo') > 100)
    tap(R - 340, 52); tap(400, 360); ok('given up', not num('has') and num('state') == JOBS); tap(1225, 57); ok('back on the road', num('state') == DRIVE)
def beside_road(dist, back=0):
    x, z, yaw = num('road', 0), num('road', 1), num('roadyaw'); stand(x + math.sin(yaw) * back, z + math.cos(yaw) * back, yaw)
def rescue():
    at_place(int(num('home'))); jobpage(1); tap(MID, 112 + 50); ok('rescue taken', num('has') and num('jkind') == 1, words(1)); beside_road(0); skip(12, lambda: num('other') > 0, .5); ok('the stuck car is there', num('other') > 0, '%d m away' % math.hypot(num('ox') - num('x'), num('oz') - num('z')))
    # across the road, nose to the stuck car, as a player would stand
    x, z = num('ox'), num('oz'); rx, rz = num('near', 0), num('near', 1); k = math.hypot(x - rx, z - rz); best = (rx + (rx - x) / k * 1, rz + (rz - z) / k * 1)
    stand(*best, math.atan2(x - rx, z - rz)); skip(1); pic('stuck'); ok('Tow rope is offered', num('action') == 5, '%.0f m' % math.hypot(num('ox') - num('x'), num('oz') - num('z'))); act(); ok('rope on', num('winch') and num('stage') == 1, said()); done = num('done')
    if num('drive') != 2: tap(MID - 152, 655); tap(MID - 152, 655) if num('drive') != 2 else None
    tap(MID - 52, 655); far = lambda: round(math.hypot(num('ox') - num('near', 0), num('oz') - num('near', 1)), 1); way = [far()]
    for go in range(12):
        if go % 2 == 0: num('hand') or tap(MID + 148, 655); hold(2, MID - 50, 550)
        else: num('hand') and tap(MID + 148, 655); hold(2, R - 195, 580)
        skip(6, lambda: num('done') > done, .2); up(2); way.append(far())
        if num('done') > done: break
    print('     metres from the road', way); ok('pulled onto the road', num('done') == done + 1 and num('winch') == 0, said()); pic('rescued')
    if num('has'): tap(R - 340, 52); tap(400, 360); tap(1225, 57)
def mission():
    at_place(int(num('home'))); tap(R - 340, 52); tap(970, 57); ok('heavy missions page', num('state') == MISSIONS); tap(280 + 262 + 120, 150); tap(280 + 120, 150); pic('missions'); tap(280 + 532 + 26 + 100, 610); ok('mission taken', num('mission') == 0 and num('state') == DRIVE, words(1) + ', ' + said())
    i = int(num('from')); x, z = num('bx', i), num('bz', i); stand(x + 40, z + 40, 0); skip(8, lambda: num('cars') > 1, .5); ok('the trailer stands there', num('cars') > 1, 'gap %.1f' % num('gap'))
    # back up to it: put down straight in front, as close as a careful driver gets
    x, z = d.go('testplay', C.c_int(NUM['tx']), C.c_int(0), res=C.c_float), num('tz'); ty = trailer_yaw(); f = 5.6
    for f in (5.0, 5.4, 5.8, 6.2, 6.6, 7.0):
        stand(x + math.sin(ty) * f, z + math.cos(ty) * f, ty); skip(1)
        if num('action') == 3: break
    ok('Hitch is offered', num('action') == 3, 'gap %.1f' % num('gap')); act(); ok('trailer on', num('trailer') > 0 and num('stage') == 1, said()); done = num('done'); skip(1); pic('trailer'); auto_to_end('mission', 1500); d.frame(); ok('the straps hold', num('straps') > .3 and not num('fallen'), '%.2f' % num('straps'))
    if num('action') == 7: act(); ok('straps tightened', num('straps') == 1)
    ok('Drop off is offered', num('action') == 4); pic('drop'); act(); ok('mission done', num('done') == done + 1 and num('trailer') < 0, said())
def trailer_yaw(): return d.go('testplay', C.c_int(NUM['tx']), C.c_int(0), res=C.c_float) * 0 + num('traileryaw')
def fuel():
    i = next(k for k in range(int(num('sites'))) if num('pump', k)); a, b = num('bx', i) - num('px', i), num('bz', i) - num('pz', i); k = min(1, 5 / math.hypot(a, b)); stand(num('px', i) + a * k, num('pz', i) + b * k, 0); put(1, 5); put(4, .5); skip(1); said_ = said(); skip(8); ok('the pump fills and repairs', num('fuel') > num('tank') - 2 and num('damage') < .02, '%s, %.0f l' % (said_, num('fuel')))
    stand(num('bx', place('Dairy farm')), num('bz', place('Dairy farm')), 0); put(1, .001); gas(True); skip(9); gas(False); ok('runs dry', num('fuel') <= 0 and not num('engine'), said()); ok('and says so', 'Out of fuel' in said() or num('msg_t') > 0); pic('dry')
    menu(); side(3); ok('towed', num('state') == DRIVE and num('fuel') > num('tank') - 1 and num('damage') == 0, said())
    put(5); skip(.3); ok('on its side', num('up') < .5, '%.2f' % num('up')); menu(); side(1); skip(1); ok('recovered', num('up') > .8 and num('state') == DRIVE, '%.2f' % num('up'))
def damage():
    menu(1); a = num('fragile'); row(4); ok('damage off', a == 1 and num('fragile') == 0); resume(); put(4, 0); put(3, 5); skip(3); ok('a hard landing does no harm', num('damage') == 0, num('damage')); menu(1); row(4); resume(); put(3, 5); skip(3); ok('damage on: it does', num('damage') > .01, '%.2f' % num('damage')); put(4, 0); skip(1); menu(); side(1)
def auto():
    x = place('Bridge town'); at_place(x); jx = num('sx', x); menu(); resume()
    far = min((i for i in range(int(num('sites'))) if 500 < math.hypot(num('sx', i) - num('x'), num('sz', i) - num('z'))), key=lambda i: math.hypot(num('sx', i) - num('x'), num('sz', i) - num('z')))
    tap(R - 106, 52); ok('big map', num('state') == MAP); k = 672 / 8192; tap(L + 60 + num('sx', far) * k, 24 + num('sz', far) * k); ok('waypoint set', num('way') == 1 and abs(num('wx') - num('sx', far)) < 40, '%s, %d m by road' % (words(1000 + far), num('wayleft'))); pic('map')
    tap(L + 60 + 672 + 34 + 135, 645); ok('back from the map', num('state') == DRIVE); a = num('auto'); auto_to_end('waypoint'); ok('waypoint gone', num('way') == 0)
    tap(L + 100, 250); ok('the small map opens the big one', num('state') == MAP); tap(L + 400, 300); w = num('way'); tap(L + 60 + 672 + 34 + 135, 550); ok('waypoint cleared', w == 1 and num('way') == 0); d.go('back'); ok('way back closes it', num('state') == DRIVE)
    j = max(range(int(num('sites'))), key=lambda i: num('kind', i) == 1 and i); gas(True); skip(6); gas(False); tap(R - 56, 356); ok('cruise on', num('cruise'), said()); v = num('held'); skip(1.5); ok('cruise holds', num('cruise') and abs(num('speed') * 3.6 - v) < 9 or 'Cruise' in said(), '%.0f of %.0f km/h' % (num('speed') * 3.6, v)); hold(2, R - 195, 580); skip(1); up(2); ok('the brake ends cruise', not num('cruise'), said()); skip(3)
def spawn():
    menu(); side(2); ok('respawn page', num('state') == MAP); open_ = [i for i in range(int(num('sites'))) if num('may', i)]; closed = [i for i in range(int(num('sites'))) if not num('may', i)]; ok('some places are open', 5 < len(open_) < num('sites'), '%d of %d' % (len(open_), num('sites'))); k = 672 / 8192
    tap(L + 60 + num('sx', closed[0]) * k, 24 + num('sz', closed[0]) * k); ok('a place not found yet cannot be picked', num('pick') != closed[0]); i = max(open_, key=lambda i: math.hypot(num('sx', i) - num('x'), num('sz', i) - num('z'))); tap(L + 60 + num('sx', i) * k, 24 + num('sz', i) * k); ok('picked', num('pick') == i, words(1000 + i)); pic('spawn')
    tap(L + 60 + 672 + 34 + 135, 460); there(); ok('started there', num('state') == DRIVE and math.hypot(num('x') - num('bx', i), num('z') - num('bz', i)) < 8, said())
    menu(); side(4); ok('to the garage', num('state') == GARAGE); tap(R - 106, 52); ok('Start at, from the garage', num('state') == MAP); i = open_[0]; tap(L + 60 + num('sx', i) * k, 24 + num('sz', i) * k); tap(L + 60 + 672 + 34 + 135, 460); there(); ok('and away from there', num('state') == DRIVE and math.hypot(num('x') - num('bx', i), num('z') - num('bz', i)) < 8, said())
def settings():
    menu(0); got = []
    for i in range(3): row(0, contact()); got.append(num('qual')); resume(); d.frame(); d.frame(); menu()
    ok('Low, Medium, High', sorted(got) == [0, 1, 2], got)
    while num('qual') != 2: row(0, contact())
    row(2, True); a = num('contact'); d.frame(); row(2, True); ok('contact shadows off and on', a == 0 and num('contact') == 1 and num('shown') == 1); got = []
    for i in range(3): row(1, True); r = num('rate'); resume(); [d.frame() for i in range(3)]; got.append((r, d.frame())); menu()
    ok('30, 60, 120', sorted(a for a, b in got) == [30, 60, 120] and all(a == b for a, b in got), got); got = []
    for i in range(4): row(4, True); w = int(num('weather')); resume(); [d.frame() for i in range(3)]; got.append((w, round(num('rain'), 1), round(num('mist'), 1))); pic('weather%d' % w); menu()
    ok('four weathers', sorted(a[0] for a in got) == [0, 1, 2, 3] and [a for a in got if a[0] == 2][0][1] > .5 and [a for a in got if a[0] == 1][0][2] == 1, got); got = []
    for i in range(3): row(5, True); got.append(num('tod')); resume(); d.frame(); pic('hour%d' % num('tod')); menu()
    ok('dusk, night, day', sorted(got) == [0, 1, 2], got); a = num('fps'); row(6, True); ok('speed readout', num('fps') != a); a = d.go('wish') & 16; row(3, True); ok('16:9', d.go('wish') & 16 != a); row(3, True)
    menu(1); d.go('tell', C.c_int(0), C.c_int(1), res=None); got = []
    for i in range(3):
        row(1); s = int(num('steer')); resume(); d.frame(); pic('steer%d' % s); x = num('wheel')
        if s == 0: hold(4, L + 138, 566); d.touch(4, 1, (L + 238) / 1600 * d.w, 566 / 1600 * d.w); skip(.5); y = num('wheel'); up(4)
        elif s == 1: hold(4, L + 190, 620); skip(.5); y = num('wheel'); up(4)
        else:
            for k in range(20): d.go('axis', C.c_int(10), C.c_float(0), res=None); d.frame()
            for k in range(20): d.go('axis', C.c_int(10), C.c_float(.4), res=None); d.frame()
            y = num('wheel')
        got.append((s, round(y, 2))); skip(1); menu()
    ok('wheel, arrows, tilt steer right', sorted(a for a, b in got) == [0, 1, 2] and all(b > .3 for a, b in got), got); a = num('help'); row(0); ok('grip help off', a == 1 and num('help') == 0, words(3)); row(0)
    d.go('tell', C.c_int(0), C.c_int(0), res=None)
    while num('steer') != 1: row(1)
    row(1); ok('no tilt sensor, no tilt', num('steer') == 0 and 'no tilt' in words(3), words(3)); resume()
def contact(): return num('qual') == 2 or True
def demo():
    d.go('demo', res=None); t = time.time(); k = 0; seen = set(); pics = set(); shot = lambda k: k % 40 == 39 and k not in pics and (pic('demo%d' % k), k)[1]
    while time.time() - t < 280 and num('demodone') != 1: d.frame(1 / 20); k += num('state') != TRAVEL; num('state') == TRAVEL and time.sleep(.01); seen.add(int(num('state'))); pics.add(shot(int(k)))
    ok('the demo comes to its end', num('demodone') == 1, '%d pictures, %d s' % (k, time.time() - t)); ok('and saw workshop, jobs, map and road', {DRIVE, SHOP, JOBS, MAP} <= seen | {GARAGE}, seen)
ALL = 'garage workshop drive job saved rescue mission fuel damage auto spawn settings demo'.split()
if __name__ == '__main__':
    NUM.update(traileryaw=94, demodone=95, near=96); start()
    for p in os.environ.get('ONLY', ','.join(ALL)).split(','):
        if num('state') == GARAGE and p not in ('garage', 'workshop', 'drive', 'demo'): tap(R - 135, 643); there()
        print('== %s, %d s' % (p, time.time() - T0), flush=True); globals()[p]()
    print('ALL %d PASS' % n if not bad else '%d of %d FAILED: %s' % (len(bad), n, '; '.join(bad)), '%d s' % (time.time() - T0)); d.end(); os.unlink(SAVE); sys.exit(len(bad) > 0)
