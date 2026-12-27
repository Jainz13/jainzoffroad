#!/bin/bash
# draws every page of the game at every screen size and puts them on sheets: tools/pages.sh OUTFOLDER [sizes] [pages]
# e.g. tools/pages.sh /tmp/pages 1280x720,1024x768 menu,map    Text that leaves the screen or touches other text is printed. Needs Mesa and Xvfb.
set -e; O=$(realpath -m "${1:?where to}"); mkdir -p "$O"; cd "$(dirname "$0")/.."; unset JAVA_TOOL_OPTIONS; S=${2:-1280x720,1920x1080,2560x1080,1560x720,1024x768}; [ -f .desk ] || ./build_desk.sh
xvfb-run -a -s "-screen 0 3840x2160x24" java -Xmx2g -cp "$(cat .desk):assets:lib/desktop/*" com.jainz.offroad.Pages "$O" "$S" ${3:+"$3"}
python3.13 - "$O" "$S" <<'P'
import sys,os
from PIL import Image,ImageDraw
o,s=sys.argv[1:3]
for z in s.split(','):
    f=sorted((os.path.getmtime(o+'/'+n),n) for n in os.listdir(o) if n.startswith(z+'-') and n.endswith('.png'))
    w,h=map(int,z.split('x')); W=960; H=round(h*W/w); c=2; r=(len(f)+c-1)//c; A=Image.new('RGB',(W*c+8,(H+24)*r),(60,60,60)); d=ImageDraw.Draw(A)
    for i,(_,n) in enumerate(f): x=i%c*(W+8); y=i//c*(H+24); d.text((x+6,y+6),n,fill='white'); A.paste(Image.open(o+'/'+n).convert('RGB').resize((W,H),Image.LANCZOS),(x,y+24))
    A.save(o+'/sheet-'+z+'.jpg',quality=88); print(o+'/sheet-'+z+'.jpg')
P
