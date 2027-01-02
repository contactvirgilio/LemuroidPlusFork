import re,os,subprocess
R='/home/claude/lemuroidplusfork/';src=''
for d in ('retrograde-app-shared/src/main','lemuroid-app/src/main'):
    for p,_,fs in os.walk(R+d):
        for f in fs:
            if f.endswith('.kt'): src+=open(os.path.join(p,f)).read()+'\n'
fn=dict(re.findall(r'^    (\w+)\(\s*"[^"]*",\s*"[^"]*",\s*"lib(\w+)_libretro_android\.so"',open(R+'retrograde-app-shared/src/main/java/com/swordfish/lemuroid/lib/library/CoreID.kt').read(),re.M))
S=lambda f:set(subprocess.run(['strings','-n','1',f],capture_output=True,text=True).stdout.split('\n'))
keys=sorted(set(re.findall(r'"([a-z0-9]+(?:[_\-][A-Za-z0-9_\-]+)+)"',src)))
pairs=re.findall(r'"([a-z0-9]+[_\-][\w\-]+)"\s*(?:,|to)\s*"([^"\n$]{1,60})"',src)
# values listed in ExposedSetting blocks
for m in re.finditer(r'ExposedSetting\(\s*"([^"]+)"(.*?)(?=ExposedSetting\(|CoreVariable\(|SystemCoreConfig\()',src,re.S):
    pairs+=[(m[1],v) for v in re.findall(r'ExposedSetting\.Value\(\s*"([^"]+)"',m[2])]
for f in sorted(os.listdir('new')):
    o,n=('old/'+f,'new/'+f)
    if not os.path.exists(o) or os.path.getsize(o)==0: continue
    a,b=S(o),S(n);used=[k for k in keys if k in a]
    gone=[k for k in used if k not in b]
    gv=sorted({(k,v) for k,v in pairs if k in used and v in a and v not in b})
    ex=lambda x:{l.split()[-1] for l in subprocess.run(['nm','-D','--defined-only',x],capture_output=True,text=True).stdout.splitlines() if ' retro_' in l}
    need=subprocess.run(['readelf','-d',n],capture_output=True,text=True).stdout
    al=re.findall(r'LOAD.*?(0x\w+)\n',subprocess.run(['readelf','-lW',n],capture_output=True,text=True).stdout)
    print(f[3:-20],'| keys used',len(used),'gone',gone,'| values gone',gv,'| exports lost',sorted(ex(o)-ex(n)),'| needs',re.findall(r'NEEDED.*\[(.*?)\]',need))
