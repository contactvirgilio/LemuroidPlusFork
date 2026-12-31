"""Makes assets/disc_names.txt and psx_titles.txt from the owner's lists of games (2026-12-31) and the database.
disc_names.py <folder with the lists>. A line: the title as DiscTitles.kt writes it, a tab, the systems that have it."""
import glob,re,sqlite3,sys,unicodedata
A='lemuroid-metadata-libretro-db/src/main/assets/';U=sys.argv[1]+'/'
rd=lambda p:open(glob.glob(U+p)[0],encoding='utf-8',errors='replace').read()
def norm(t):
    t=re.sub(r'\([^)]*\)|\[[^\]]*\]',' ',t)
    m=re.match(r'^(.*?), ?(the|an|a)(?![a-z])(.*)$',t,re.I)
    if m:t=m[1]+m[3]
    t=''.join(c for c in unicodedata.normalize('NFD',t) if not unicodedata.combining(c)).lower().replace('&','and')
    return re.sub(r'[^a-z0-9]','',re.sub(r'^\s*(the|an|a)[\s_]+','',t))
db=sqlite3.connect(A+'libretro-db.sqlite');names={}
def add(sys_,t):
    k=norm(t)
    if len(k)>1 and (t.isascii() or len(k)>=len(re.sub(r'\W','',t))*.8):names.setdefault(k,set()).add(sys_)
for t in re.findall(r'^\tname "(.*)"',rd('*Mega-CD.txt'),re.M)[1:]:add('scd',t)
known={re.sub(r'\W','',s) for s, in db.execute("select serial from games where system='psx'")};extra=[]
for l in rd('*PSXListOFGames.txt').splitlines():
    if ';' not in l:continue
    i,t=l.split(';',1)
    if 'zzz_untranslated' in t or '\ufffd' in t:continue
    add('psx',t)
    if re.fullmatch(r'[A-Z]{4}\d{5}',i) and i not in known:extra.append(f'{i[:4]}-{i[4:]}\t{t.strip()}')
for l in rd('*ps2listusa.txt').splitlines():
    l=re.split(r' also known as | aka |  *in Japan known as ',l.strip(),flags=re.I)[0]
    for t in [l]+(l.split('/') if '/ ' in l else []):add('ps2',t)
# Only the GameCube's own discs, whose ids start with G (the others are Wii ones), without changed games.
for l in rd('*GC_List.txt').splitlines():
    m=re.match(r'^G[A-Z0-9]{5} = (.*)$',l)
    if m and not re.search(r'\bSD Remix\b|20XX|\(Demo\)',l):add('gc',m[1])
for s,t in db.execute("select system,name from games where system in ('psx','scd','psp')"):add(s,t)
open(A+'disc_names.txt','w').write(''.join(f'{k}\t{" ".join(sorted(v))}\n' for k,v in sorted(names.items())))
open(A+'psx_titles.txt','w').write(''.join(x+'\n' for x in sorted(set(extra))))
from collections import Counter
print(len(names),'titles',Counter(s for v in names.values() for s in v),'on more than one',sum(len(v)>1 for v in names.values()),'extra ps1 ids',len(set(extra)))
