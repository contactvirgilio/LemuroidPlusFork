import subprocess,re,os
os.chdir('/tmp/up')
P={'fceumm':'fceumm_','snes9x':'snes9x_','genesis_plus_gx':'genesis_plus_gx_','gambatte':'gambatte_','mgba':'mgba_','mupen64plus_next_gles3':'mupen64plus-','pcsx_rearmed':'pcsx_rearmed_','ppsspp':'ppsspp_','fbneo':'fbneo-','mame2003_plus':'mame2003-plus_','desmume':'desmume_','melonds':'melonds_','stella':'stella_','handy':'handy_','mednafen_pce_fast':'pce_','mednafen_wswan':'wswan_','dosbox_pure':'dosbox_pure_','prosystem':'prosystem_','mednafen_ngp':'ngp_','azahar':'citra_'}
for c,p in P.items():
    g=lambda d:{l for l in subprocess.run(['strings',f'{d}/lib{c}_libretro_android.so'],capture_output=True,text=True).stdout.split('\n') if re.fullmatch(re.escape(p)+r'[\w\-]{2,50}',l)}
    o,n=g('old'),g('new')
    if o!=n: print(c,'| removed',sorted(o-n)[:14],'| added',sorted(n-o)[:22])
