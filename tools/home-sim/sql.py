"""Runs the two queries of GameDao.kt on SQLite."""
import re,sqlite3,os
s=open(os.path.join(os.path.dirname(__file__),'../../retrograde-app-shared/src/main/java/com/swordfish/lemuroid/lib/library/db/dao/GameDao.kt')).read()
def q(fun):
    t=s[:s.index('fun '+fun)];t=t[t.rindex('@Query('):];return ''.join(re.findall(r'"([^"]*)"',t))
d=sqlite3.connect(':memory:');d.execute('CREATE TABLE games(title,fileUri,lastIndexedAt INTEGER,lastPlayedAt INTEGER)')
A,B='content://x/tree/primary%3AROMs/document/','content://x/tree/SD_%25/document/'
d.executemany('INSERT INTO games VALUES(?,?,?,?)',[('old',A+'1',5,None),('b',A+'2',20,None),('C',A+'3',20,None),('played',A+'4',30,9),('other folder',A.replace('ROMs','ROMs2')+'5',50,None),('sd',B+'1',25,None),('sd old',B+'2',12,None)])
n=q('selectNewGames');r=lambda **k:[x[0] for x in d.execute(n,k)]
assert r(folder1=A,since1=10,folder2=B,since2=15,limit=9)==['sd','b','C'];assert r(folder1=A,since1=10,folder2=A,since2=10,limit=9)==['b','C'];assert r(folder1=A,since1=0,folder2=B,since2=0,limit=2)==['sd','b']
h=q('hasGamesIn');assert [d.execute(h,{'folder':f}).fetchone()[0] for f in (A,B,'content://none/')]==[1,1,0]
d.executemany('INSERT INTO games VALUES(?,?,?,?)',[(f'g{i}',A+f'g{i}',i%100,None) for i in range(10000)])
import time;t=time.time();r(folder1=A,since1=98,folder2=B,since2=98,limit=4);print('queries right; 10,000 games:',round((time.time()-t)*1000,1),'ms')
