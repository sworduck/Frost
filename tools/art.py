from PIL import Image, ImageDraw, ImageFont
import numpy as np, random, math
from pathlib import Path
random.seed(5)
np.random.seed(5)
Path("assets").mkdir(exist_ok=True)
S=3
y,x=np.mgrid[0:742*S,0:400*S]/S
def ramp(v,colors):
    a=np.array([list(bytes.fromhex(c)) for c in colors.split()])
    return np.stack([np.interp(v,np.linspace(0,1,len(a)),col) for col in a.T],-1)
def mask(box,r):
    m=Image.new('L',(400*S,742*S))
    ImageDraw.Draw(m).rounded_rectangle(tuple(int(i*S) for i in box),int(r*S),255)
    return m
im=Image.new('RGBA',(400*S,742*S))
def layer(box,r,v,c,noise=0):
    a=ramp(v,c)+noise*(np.random.randn(len(y),1,1)*.8+np.random.randn(*y.shape,1))
    im.paste(Image.fromarray(a.clip(0,255).astype('uint8')),mask=mask(box,r))
layer((0,0,399,741),40,y/741,'ffdbbb c77357 731121 480917')
layer((2,2,397,737),38,x/400,'540119 ed7760 ba1328 86031d ff957b 530215')
layer((5,5,394,734),36,y/742+.24*((x-170)/200)**2,'eb4950 d91e36 c91430 ba0828 9d0021 680416',3)
layer((21,25,379,316),20,y/315,'651222 ff8a77')
layer((22,27,378,314),19,(x+y)/660,'0b1017 30333c 0a0c11')
layer((31,36,369,303),10,y/300,'050812 454857')
layer((32,37,368,302),9,y/302,'ffffff f0f6ff d8e3f0')
layer((32,37,368,72),8,(y-37)/35,'ffffff cad6e7 a5b5c8')
layer((32,62,368,72),0,(y-37)/35,'ffffff cad6e7 a5b5c8')
def ring(r,Y,v,c,n=0):
    layer((200-r,Y-r,200+r,Y+r),r,v,c,n)
v=(y-378)/302
ring(153,530,v,'600018 ff776c')
ring(151,529,v,'43000b 710019')
ring(148,529,v,'ffffff c5c0b9')
ring(146,528,v,'fffffa f9f6ec e7e2da',1)
ring(56,529,v,'554b41 ffffff')
ring(54,529,(y-475)/108,'a5937d fff1cc b49465')
ring(52,528,(y-476)/104,'ffffea f4dba5 d6a361',2)
d=ImageDraw.Draw(im)
def pts(p):return [(round(a*S),round(b*S)) for a,b in p]
def label(X,Y,t,size,color):
    f=ImageFont.truetype('C:/Windows/Fonts/segoeuib.ttf',round(size*S))
    d.text((X*S,Y*S),t,font=f,anchor='mm',fill=color)
ink='#6a6261'
label(200,419,'MENU',18,ink)
label(200,346,'✦   F R O S T   ✦',14,'#ffd9a8')
for sign in [-1,1]:
    def poly(p): d.polygon(pts([(200+sign*a,529+b) for a,b in p]),ink)
    for i in [95,108]:poly([(i,-10),(i+14,0),(i,10)])
    poly([(121,-10),(125,-10),(125,10),(121,10)])
d.polygon(pts([(181,629),(181,651),(198,640)]),ink)
for i in [202,212]: d.rectangle((i*S,630*S,(i+6)*S,650*S),ink)
def flake(cx,cy,R,col):
    for i in range(6):
        a=i*math.pi/3
        def p(u,v):return cx+R*(u*math.sin(a)+v*math.cos(a)),cy+R*(u*math.cos(a)-v*math.sin(a))
        for line in [[p(0,0),p(1,0)],[p(.84,-.26),p(.56,0),p(.84,.26)]]:
            d.line(pts(line),col,round(R*S*.11))
flake(200,530,26,'#fff2c8')
flake(200,529,26,'#935423')
im.save('assets/body.png')
im.crop((30*S,359*S,370*S,699*S)).resize((256,256),Image.Resampling.LANCZOS).save('assets/icon.png')
for j,colors in enumerate(['10234a 427498 ffbe97','0a183c 2f9fa4 b8eed6','361d58 b3455b ffad58']):
    im=Image.fromarray(ramp(y[:360,:360]/286,colors).astype('uint8'))
    d=ImageDraw.Draw(im)
    def polygon(p,c):d.polygon(pts(p),c)
    d.ellipse((207,44,289,126),'#fff4c4')
    for i in range(42):
        X=random.randrange(360);Y=random.randrange(220)
        d.ellipse((X,Y,X+3,Y+3),'#ffffef')
    for off,c in [(0,'#6280a1'),(14,'#304d72')]:
        polygon([(0,110)]+[(i,random.randint(42,65)+off) for i in range(0,125,10)]+[(120,110)],c)
    d.ellipse((-100,245,500,450),'#def2ff')
    for i in range(12):
        X=random.choice([random.randrange(0,35),random.randrange(95,122)])
        Y=random.randint(85,115);H=random.randint(34,84)
        for k in range(4):
            h=Y-H+k*H*.19;w=H*(.10+k*.035)
            polygon([(X,h),(X-w,h+H*.46),(X+w,h+H*.46)],'#10284a')
            polygon([(X,h),(X-w*.75,h+H*.33),(X,h+H*.22)],'#b9dbf2')
    polygon([(36,90),(36,69),(56,51),(81,69),(81,90)],'#72352e')
    polygon([(29,72),(56,46),(87,72),(78,72),(56,54),(35,73)],'#fff6de')
    for X in [43,62]:
        d.rectangle((X*S,72*S,(X+11)*S,83*S),'#ffbd50')
        d.line(pts([(X+5,72),(X+5,83)]),'#87351e',3)
    polygon([(0,98),(80,86),(120,97),(120,120),(0,120)],'#a7c7e4')
    polygon([(0,93),(120,113),(120,120),(0,120)],'#f4ffff')
    im.save('assets/cover%d.png'%j)
