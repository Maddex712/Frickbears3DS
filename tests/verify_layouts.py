"""Check the host's actual drawing and action output for a saved Night 1 run."""
from pathlib import Path
import struct
import sys

folder = Path(sys.argv[1])
# frame -> mode, active menu row, number of controls
cases = {420:(5,-1,1), 585:(1,0,5), 730:(1,1,5), 1010:(4,-1,11),
         1130:(3,-1,16), 1200:(3,-1,16), 1320:(4,-1,11), 1630:(2,0,7), 1775:(4,-1,11)}
if "--fresh" in sys.argv:
    cases = {410:(5,-1,1), 570:(1,0,4), 770:(6,0,4), 920:(6,1,4),
             1040:(1,0,4), 1120:(1,1,4)}
widths = (360, 412, 480, 540, 576, 640)
for width in widths:
    for frame, (mode, choice, count) in cases.items():
        base = folder / f"lower_{frame}_{width}"
        png = base.with_suffix(".png").read_bytes()
        assert struct.unpack(">II", png[16:24]) == (width,360), base
        fields = list(map(int, base.with_suffix(".txt").read_text().split()))
        assert fields[:3] == [mode,choice,width], (base,fields[:3])
        assert len(fields) == 3+7*count, base
        rects = [fields[i:i+7] for i in range(3,len(fields),7)]
        for n,(l,t,r,b,key,x,y) in enumerate(rects):
            assert 0 <= l < r <= width and 0 <= t < b <= 360, (base,n)
            if key == 0:
                assert 0 <= x < 640 and 0 <= y < 360
            for a,c,d,e,*_ in rects[:n]:
                assert r<=a or d<=l or e<=t or b<=c, (base,n,rects[n])
        if mode == 3:
            assert rects[1][4:] == [0,120,187], base
        if mode == 6:
            assert rects[0][4] == 111 and [row[4] for row in rects[1:]] == [1000,1001,1002]
        if mode in (1,2):
            assert [row[4] for row in rects] == list(range(1000,1000+count))
    if "--fresh" not in sys.argv:
        assert (folder/"shot_840.png").is_file()
        assert not (folder/f"lower_840_{width}.png").exists(), "Intro should have no active panel"
print(f"Verified {len(cases)*len(widths)} layouts.")
