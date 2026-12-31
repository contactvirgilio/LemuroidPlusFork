"""Makes small discs of every kind (and .chd ones with chdman) to try DiscIdentifier on. make.py <chdman>"""
import pycdlib,io,os,random,struct,subprocess,sys,zlib
CH=sys.argv[1];random.seed(4);W=b''.join(bytes([random.randrange(97,123)])*random.randrange(1,9) for _ in range(400000))
def iso(name,maker,files,pad=3000000):
    i=pycdlib.PyCdlib();i.new(sys_ident=maker)
    for n,b in [('AAA.DAT',W[:pad//2]),*files.items(),('ZZZ.DAT',(W+os.urandom(200000))[:pad])]:i.add_fp(io.BytesIO(b),len(b),'/'+n+';1')
    i.write(name);i.close()
def raw(src,dst,mode,cook=None):
    d=open(src,'rb').read();o=open(dst,'wb')
    for n in range(len(d)//2048):
        s=n+150;b=lambda v:(v//10<<4)|v%10
        h=b'\0'+b'\xff'*10+b'\0'+bytes([b(s//4500),b(s//75%60),b(s%75),mode]);u=d[n*2048:n*2048+2048]
        o.write((h+(b'\0\0\x08\0'*2 if mode==2 else b'')+u).ljust(2352,b'\x5a'))
def cue(b,t):open(b[:-4]+'.cue','w').write(f'FILE "{b}" BINARY\n'+t)
def chd(kind,src,dst,*x):subprocess.run([CH,kind,'-f','-i',src,'-o',dst,*x],check=True,capture_output=True)
iso('ps1.iso','PLAYSTATION',{'SYSTEM.CNF':b'BOOT = cdrom:\\SLUS_005.94;1\r\nTCB = 4\r\n'});raw('ps1.iso','ps1.bin',2);cue('ps1.bin','  TRACK 01 MODE2/2352\n    INDEX 01 00:00:00\n')
iso('old.iso','PLAYSTATION',{'PSX.EXE':b'x'*3000});raw('old.iso','ps1old.bin',2);cue('ps1old.bin','  TRACK 01 MODE2/2352\n    INDEX 01 00:00:00\n')
iso('ps2.iso','PLAYSTATION',{'SYSTEM.CNF':b'BOOT2 = cdrom0:\\SLUS_209.46;1\r\nVER = 1.00\r\n'});raw('ps2.iso','ps2cd.bin',2);cue('ps2cd.bin','  TRACK 01 MODE2/2352\n    INDEX 01 00:00:00\n')
iso('psp.iso','PSP GAME',{'UMD_DATA.BIN':b'ULUS-10041|0123456789ABCDEF|0001|G'});iso('pc.iso','WINDOWS',{'README.TXT':b'hello'})
s=bytearray(open('pc.iso','rb').read());s[0:0x200]=b'SEGADISCSYSTEM  '.ljust(0x180)+b'GM T-93175 -00 '.ljust(0x70)+b'U'.ljust(16);open('scd.iso','wb').write(s);raw('scd.iso','scd.bin',1);cue('scd.bin','  TRACK 01 MODE1/2352\n    INDEX 01 00:00:00\n')
open('pce.bin','wb').write(os.urandom(2352*400));cue('pce.bin','  TRACK 01 AUDIO\n    INDEX 01 00:00:00\n')
for b in ('ps1','ps1old','ps2cd','scd','pce'):chd('createcd',b+'.cue',b+'.chd')
chd('createcd','ps1.cue','ps1_zlib.chd','-c','cdzl');chd('createcd','ps1.cue','ps1_plain.chd','-c','none');chd('createcd','ps1.cue','ps1_bighunk.chd','-hs','78336')
chd('createcd','ps1.cue','ps1_zstd.chd','-c','cdzs');chd('createcd','ps1.cue','ps1_flac.chd','-c','cdfl')
chd('createdvd','ps2.iso','ps2dvd.chd');chd('createdvd','ps2.iso','ps2dvd_zstd.chd','-c','zstd');chd('createdvd','psp.iso','psp.chd')
def cso(src,dst):
    d=open(src,'rb').read();n=len(d)//2048;ix=[];b=b'';p=0x18+4*(n+1)
    for i in range(n):
        c=zlib.compressobj(9,8,-15);z=c.compress(d[i*2048:i*2048+2048])+c.flush();f=0
        if len(z)>=2048:z=d[i*2048:i*2048+2048];f=1<<31
        ix.append((p+len(b))|f);b+=z
    ix.append(p+len(b));open(dst,'wb').write(b'CISO'+struct.pack('<IQIBBH',0x18,len(d),2048,1,0,0)+struct.pack(f'<{n+1}I',*ix)+b)
cso('ps2.iso','ps2.cso');cso('psp.iso','psp.cso')
gc=bytearray(1500000);gc[:6]=b'GALE01';gc[0x1c:0x20]=bytes.fromhex('c2339f3d');open('gc.iso','wb').write(gc);wii=bytearray(1500000);wii[:6]=b'RSBE01';wii[0x18:0x1c]=bytes.fromhex('5d1c9ea3');open('wii.iso','wb').write(wii)
for n,t in(('gc',1),('wii',2)):open(n+'.rvz','wb').write((b'RVZ\1'.ljust(0x48,b'\0')+struct.pack('>I',t)).ljust(1500000,b'\0'));open(n+'.gcz','wb').write((struct.pack('<II',0xB10BC001,t-1)).ljust(1500000,b'\0'))
open('gc.ciso','wb').write((b'CISO'+struct.pack('<I',0x200000)+b'\1').ljust(0x8000,b'\0')+gc)
open('junk.bin','wb').write(os.urandom(2000000));open('short.chd','wb').write(open('ps1.chd','rb').read()[:3000])
