"""Generate the click and tag the last two bundled Ogg tracks. Run after music.py."""
import base64, math, random, struct, subprocess, wave
from pathlib import Path
rng=random.Random(12)
rate=44100
samples=[]
for i in range(round(.036*rate)):
    t=i/rate
    v=0
    for offset, strength in [(0,1),(.009,.34)]:
        u=t-offset
        if u>=0:
            v+=strength*(.5*math.sin(2*math.pi*1230*u)*math.exp(-275*u)+
                         .24*math.sin(2*math.pi*3060*u)*math.exp(-475*u)+
                         rng.uniform(-.45,.45)*math.exp(-880*u))
    samples.append(round(24000*v))
with wave.open('assets/click.wav','wb') as f:
    f.setparams((1,2,rate,0,'NONE','NONE'))
    f.writeframes(struct.pack('<%dh'%len(samples),*samples))
for i in (1,2):
    png=Path(f'assets/cover{i}.png').read_bytes()
    w,h=struct.unpack('>II',png[16:24])
    block=struct.pack('>II',3,9)+b'image/png'+struct.pack('>IIIIII',0,w,h,24,0,len(png))+png
    song=Path(f'assets/{i}.ogg')
    tag='METADATA_BLOCK_PICTURE='+base64.b64encode(block).decode()
    out=song.with_suffix('.tagged.ogg')
    subprocess.run(['ffmpeg','-v','error','-y','-i',str(song),'-map','0:a','-c:a','copy',
                    '-map_metadata','-1','-metadata',tag,str(out)],check=True)
    out.replace(song)
