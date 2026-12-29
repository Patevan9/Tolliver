import numpy as np
from PIL import Image, ImageFilter
# Original hand, modelled as soft 3-D shapes. Units: his face units; mouth centre = (0,0).
W,H,OX,OY,SS=560,560,300,60,2.5
w,h=int(W*SS),int(H*SS)
X,Y=np.meshgrid((np.arange(w)+.5)/SS-OX,(np.arange(h)+.5)/SS-OY); X=X.astype('f4');Y=Y.astype('f4')
def cap(x,y,z,a,b,ra,rb):
    a=np.array(a,'f4');b=np.array(b,'f4');d=b-a
    t=np.clip(((x-a[0])*d[0]+(y-a[1])*d[1]+(z-a[2])*d[2])/(d@d),0,1)
    return np.sqrt((x-a[0]-t*d[0])**2+(y-a[1]-t*d[1])**2+(z-a[2]-t*d[2])**2)-(ra+(rb-ra)*t)
def sm(a,b,k):
    q=np.clip(.5+.5*(b-a)/k,0,1); return b+(a-b)*q-k*q*(1-q)
def sdf(x,y,z):
    palm=sm(cap(x,y,z,(-104,204,0),(-88,296,0),92,84),cap(x,y,z,(-44,190,8),(-38,300,8),64,58),44)
    palm=sm(palm,cap(x,y,z,(-78,340,-8),(-80,1100,-8),82,96),60)
    th=sm(cap(x,y,z,(-138,196,26),(-184,132,30),50,43),cap(x,y,z,(-184,132,30),(-188,66,22),43,37),18)
    ix=sm(cap(x,y,z,(-70,162,46),(20,112,62),44,41),cap(x,y,z,(20,112,62),(98,108,42),41,36),16)
    mi=cap(x,y,z,(-46,212,52),(40,200,64),43,39); ri=cap(x,y,z,(-46,276,48),(32,268,60),41,37); pi=cap(x,y,z,(-44,334,40),(14,328,50),36,32)
    f=sm(sm(ix,mi,7),sm(ri,pi,7),7)
    return sm(sm(palm,th,30),f,20)
Z=np.full_like(X,190); hit=np.zeros(X.shape,bool)
for i in range(60):
    d=sdf(X,Y,Z); Z=np.where(Z>-140,Z-d*.9,Z)
d=sdf(X,Y,Z); hit=(np.abs(d)<1.2)&(Z>-130)
e=1.2
N=np.stack([sdf(X+e,Y,Z)-sdf(X-e,Y,Z),sdf(X,Y+e,Z)-sdf(X,Y-e,Z),sdf(X,Y,Z+e)-sdf(X,Y,Z-e)],-1); N/=np.linalg.norm(N,axis=-1,keepdims=True)+1e-6
ao=np.ones_like(X)
for s,k in((14,.028),(34,.012)):
    ao-=np.clip(s-sdf(X+N[...,0]*s,Y+N[...,1]*s,Z+N[...,2]*s),0,99)*k
ao=np.clip(ao,.3,1)
L=np.array([-.42,-.62,.66]);L/=np.linalg.norm(L)
dif=np.clip((N@L)*.6+.4,0,1); hv=L+np.array([0,0,1]);hv/=np.linalg.norm(hv); sp=np.clip(N@hv,0,1)**22
rim=np.clip(1-N[...,2],0,1)**3
dark=np.array([52,69,86.]);mid=np.array([98,122,144.]);lite=np.array([146,171,193.])
t=(dif*ao)[...,None]
col=np.where(t<.5,dark+(mid-dark)*t*2,mid+(lite-mid)*(t-.5)*2)+sp[...,None]*26-rim[...,None]*14
rgba=np.dstack([np.clip(col,0,255),hit*255.]).astype('u1')
# spread colour under the edge so shrinking leaves no dark fringe
im=Image.fromarray(rgba); a=im.split()[3].filter(ImageFilter.GaussianBlur(.7)); base=Image.new('RGB',im.size,(92,115,136)); base.paste(im.convert('RGB'),mask=im.split()[3]); base.putalpha(a)
im=base.resize((W,H),Image.LANCZOS)
# The wrist melts softly into his face instead of ending in a hard arm.
f=np.clip((490-(np.arange(H)-OY))/120,0,1); f=f*f*(3-2*f); f=Image.fromarray((np.repeat(f[:,None],W,1)*255).astype('u1'))
from PIL import ImageChops
def fade(m): return ImageChops.multiply(m,f)
sh=Image.new('RGBA',(W,H),(18,27,38,0)); sh.putalpha(im.split()[3].filter(ImageFilter.GaussianBlur(20)).point(lambda v:int(v*.5)))
o=Image.new('RGBA',(W,H),(18,27,38,0)); o.alpha_composite(sh.transform(sh.size,Image.AFFINE,(1,0,-8,0,1,-14))); o.alpha_composite(im)
o.putalpha(fade(o.split()[3])); import sys; o.resize((840,840),Image.LANCZOS).save(sys.argv[1],quality=90,method=6)
