"""The whole picture without a screen. Use: view_test.py LIB PACK TAPE OUT.png [FRAMES]. TAPE: 64 numbers (f32) that say which vehicle stands where and the camera; their order is in game/viewprobe.blood."""
import sys,time,ctypes as C,os
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__))); from desk import Desk
lib,pack,tape,out=sys.argv[1:5]; w,h=1280,576; steps=int(sys.argv[5]) if len(sys.argv)>5 else 3
d=Desk(lib,pack,w,h); t=time.time()
f=os.open(tape,os.O_RDONLY); g=d.call('testView',C.c_uint64,C.c_int(d.fd),C.c_int(f),C.c_int(2))
if not g: sys.exit('no view')
print('ready',round(time.time()-t,2))
d.call('testViewDraw',C.c_int,C.c_uint64(g),C.c_int(w),C.c_int(h),C.c_int(steps),C.c_float(0))
d.save(out)
