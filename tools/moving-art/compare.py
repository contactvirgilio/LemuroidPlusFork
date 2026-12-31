"""Compares MovingArt.kt with the mocks. compare.py <folder with moving_specials.py> <file from Main.kt>"""
import sys;sys.path.insert(0,sys.argv[1])
import numpy as np,moving_blocks as B,moving_eras as E,moving_genres_alt as G,spine as S
PICKS=[(r[0],(r[1],r[3],r[4])['ABC'.index(k)]) for r,k in zip(G.AL,'ACABBACAAAAA')]   # the owner's, 2026-12-31
d=np.fromfile(sys.argv[2],'>i4').astype(np.int64);at=0;bad=0
for n,f in B.FX+B.BL+E.ER+PICKS:
    worst=0
    for w,h in((37,33),(27,25),(29,15),(4,38),(20,30)):
        Y,X=np.mgrid[:h,:w].astype(float)
        for k in range(30):
            a=np.clip(S.spine(n,f,k/30) if w==4 else f(X,Y,w,h,k/30),0,255).astype(int);v=d[at:at+w*h].reshape(h,w);at+=w*h;b=np.stack([(v>>16)&255,(v>>8)&255,v&255],-1);worst=max(worst,(abs(a-b).max(-1)>3).mean())
    if worst>.01:bad+=1;print(n,'differs in up to',round(worst*100,1),'% of a frame')
print('done,',bad,'differ')
