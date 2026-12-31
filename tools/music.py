"""Render the three original, looping winter miniatures. Requires numpy and ffmpeg."""
import numpy as np
import subprocess
from pathlib import Path
rate = 44100
rng = np.random.default_rng(42)
for idx, (bpm, shift, roots, melody) in enumerate([
    (102,0,[0,9,5,7,4,5,2,7], [4,7,12,11,7,4,2,7]),
    (84,3,[9,5,0,7,9,2,5,7], [12,7,4,0,2,4,7,11]),
    (119,5,[0,4,5,7,9,5,7,0], [7,11,12,16,14,12,7,4])
]):
    beat=60/bpm
    size=round(64*beat*rate)
    out=np.zeros((size,2))
    def note(at,key,length,gain,pan=0,kind='bell'):
        t=np.arange(round(length*rate))/rate
        f=440*2**((key+shift-69)/12)
        w=2*np.pi*t*f
        if kind=='bell':
            a=(np.sin(w)+.36*np.sin(w*2.003)+.14*np.sin(w*3.99)*np.exp(-5*t)+.06*np.sin(w*6.02))*np.exp(-2.2*t)
        elif kind=='pad':
            a=(np.sin(w)+.48*np.sin(w*1.004)+.15*np.sin(2*w))*np.sin(np.pi*t/length)**1.4
        elif kind=='hat':
            a=np.diff(rng.normal(size=len(t)+1))*.24*np.exp(-25*t)
        else:
            a=np.sin(w+3*(1-np.exp(-50*t)))*np.exp(-3*t)
        a*=gain*np.minimum(1,t*150)*np.minimum(1,(length-t)*45)
        start=round(at*beat*rate)
        ix=(np.arange(len(t))+start)%size
        out[ix]+=a[:,None]*np.array([1-pan,1+pan])
    for bar in range(16):
        root=roots[bar%8]
        chord=[root,root+(3 if root in [2,4,9] else 4),root+7]
        for j,k in enumerate(chord):
            note(bar*4-.0,48+k,beat*5,.105,(j-1)*.35,'pad')
        for b in range(4):
            t=bar*4+b
            if b%2==0:note(t,36+root,beat*1.8,.29,0,'bass')
            if idx!=1:note(t+.5,60,.2,.08,.2,'hat')
            note(t+.5,60+chord[(bar+b)%3],1.6,.083,-.35)
            if b!=3 or bar%2==0:
                pitch=melody[(b+bar*2)%8] if b%2 else chord[(bar+b)%3]+(12 if root<5 else 0)
                note(t,60+pitch,2,.22,.22)
                if bar>=8:note(t+.75,72+pitch,1.3,.047,-.4)
    out+=.16*np.roll(out,round(beat*.75*rate),axis=0)[:,::-1]
    out*=.84/np.max(np.abs(out))
    subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar',str(rate),'-ac','2','-i','-','-c:a','libvorbis','-q:a','4',f'assets/{idx}.ogg'],input=out.astype('<f4').tobytes(),check=True)
