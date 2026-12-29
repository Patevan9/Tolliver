import numpy as np, sys
from PIL import Image, ImageFilter
# A new hand, modelled from nothing as soft 3-D shapes around a full round palm.
# Model units; the mouth sits at (780,262). x right, y down, z towards the viewer.
X0,Y0,X1,Y1=90,60,1250,1220; Q=.72
w,h=int((X1-X0)*Q),int((Y1-Y0)*Q)
X,Y=np.meshgrid((np.arange(w)+.5)/Q+X0,(np.arange(h)+.5)/Q+Y0); X=X.astype('f4');Y=Y.astype('f4')
def cap(x,y,z,a,b,ra,rb):
    d=[b[i]-a[i] for i in range(3)]; q=sum(v*v for v in d)
    t=np.clip(((x-a[0])*d[0]+(y-a[1])*d[1]+(z-a[2])*d[2])/q,0,1)
    return np.sqrt((x-a[0]-t*d[0])**2+(y-a[1]-t*d[1])**2+(z-a[2]-t*d[2])**2)-(ra+(rb-ra)*t)
def ell(x,y,z,c,r):
    a,b,e=(x-c[0]),(y-c[1]),(z-c[2])
    k0=np.sqrt((a/r[0])**2+(b/r[1])**2+(e/r[2])**2); k1=np.sqrt((a/r[0]**2)**2+(b/r[1]**2)**2+(e/r[2]**2)**2)
    return k0*(k0-1)/(k1+1e-6)
def sm(a,b,k):
    q=np.clip(.5+.5*(b-a)/k,0,1); return b+(a-b)*q-k*q*(1-q)
def curve(x,y,z,p,r,n=5):
    # True distance to a smooth bend, so there are no seams along a finger.
    p=np.array(p,'f4'); A=p[0]-2*p[1]+p[2]; B=2*(p[1]-p[0]); C=p[0]; P=(x,y,z)
    at=lambda t:[A[k]*t*t+B[k]*t+C[k]-P[k] for k in range(3)]
    best=np.full_like(x,1e18); T=np.zeros_like(x)
    for t in np.linspace(0,1,7,dtype='f4'):
        q=at(t); d=q[0]**2+q[1]**2+q[2]**2; m=d<best; best=np.where(m,d,best); T=np.where(m,t,T)
    for _ in range(3):
        q=at(T); v=[2*A[k]*T+B[k] for k in range(3)]
        f=sum(q[k]*v[k] for k in range(3)); g=sum(v[k]*v[k]+q[k]*2*A[k] for k in range(3))
        T=np.clip(T-f/np.where(np.abs(g)<1e-3,1e-3,np.abs(g)),0,1)
    q=at(T); return np.sqrt(q[0]**2+q[1]**2+q[2]**2)-((1-T)**2*r[0]+2*T*(1-T)*r[1]+T*T*r[2])
def sdf(x,y,z):
    palm=sm(ell(x,y,z,(500,760,0),(282,330,175)),ell(x,y,z,(640,800,20),(235,270,150)),70)
    thumb=curve(x,y,z,((470,790,-60),(430,420,90),(345,262,55)),(130,92,92))
    index=curve(x,y,z,((470,640,10),(700,462,175),(1030,374,105)),(110,85,85))
    body=sm(sm(palm,thumb,110),index,90)
    f1=curve(x,y,z,((712,628,160),(790,590,205),(846,584,112)),(90,98,90),4)
    f2=curve(x,y,z,((728,790,158),(806,752,204),(862,756,116)),(88,95,90),4)
    f3=curve(x,y,z,((728,938,140),(796,908,182),(838,910,104)),(76,84,80),4)
    return np.minimum(np.minimum(body,f1),np.minimum(f2,f3))
Z=np.full_like(X,330.); 
for i in range(30):
    d=sdf(X,Y,Z); Z=np.where(Z>-160,Z-d*.95,Z)
hit=(np.abs(sdf(X,Y,Z))<2.5)&(Z>-150); e=2.
N=np.stack([sdf(X+e,Y,Z)-sdf(X-e,Y,Z),sdf(X,Y+e,Z)-sdf(X,Y-e,Z),sdf(X,Y,Z+e)-sdf(X,Y,Z-e)],-1); N/=np.linalg.norm(N,axis=-1,keepdims=True)+1e-6
ao=np.ones_like(X)
for s,k in((26,.013),(70,.0052)): ao-=np.clip(s-sdf(X+N[...,0]*s,Y+N[...,1]*s,Z+N[...,2]*s),0,999)*k
ao=np.clip(ao,.25,1)
ao=np.asarray(Image.fromarray((ao*255).astype('u1')).filter(ImageFilter.GaussianBlur(3)),'f4')/255
L=np.array([-.36,-.62,.70]);L/=np.linalg.norm(L)
dif=np.clip((N@L)*.58+.42,0,1); H2=L+[0,0,1];H2/=np.linalg.norm(H2); sp=np.clip(N@H2,0,1)**14; rim=np.clip(1-N[...,2],0,1)**2.5
dark=np.array([48,64,81.]);mid=np.array([96,120,142.]);lite=np.array([142,167,189.]); t=(dif*ao)[...,None]
col=np.where(t<.5,dark+(mid-dark)*t*2,mid+(lite-mid)*(t-.5)*2)+sp[...,None]*20-rim[...,None]*16
im=Image.fromarray(np.dstack([np.clip(col,0,255),hit*255.]).astype('u1'))
a=im.split()[3].filter(ImageFilter.GaussianBlur(1.1)); base=Image.new('RGB',im.size,(80,101,121)); base.paste(im.convert('RGB').filter(ImageFilter.GaussianBlur(.8)),mask=im.split()[3]); base.putalpha(a)
# Size on his face: k face units per model unit. The owner approved the shape at .44, then asked for 15-20% larger.
k=.515; M=(780,246); O=1.35; WIDE,TALL,LEFT,MOUTH=600,640,330,96   # must match HAND_* in ScoutFaceView
W,H=int(WIDE*O),int(TALL*O); c=base.resize((int(base.width/Q*k*O),int(base.height/Q*k*O)),Image.LANCZOS)
pos=(int((LEFT-(M[0]-X0)*k)*O),int((MOUTH-(M[1]-Y0)*k)*O))
s=Image.new('L',(W,H)); s.paste(c.split()[3],(pos[0]+int(6*O),pos[1]+int(10*O)))
o=Image.new('RGBA',(W,H),(18,27,38,0)); o.putalpha(s.filter(ImageFilter.GaussianBlur(16*O)).point(lambda v:int(v*.5)))
q=Image.new('RGBA',(W,H),(18,27,38,0)); q.paste(c,pos); o.alpha_composite(q)
o.save(sys.argv[1],quality=92,method=6)
b=c.getbbox(); a=np.asarray(o)[...,3]; print('hand box',[pos[0]+b[0],pos[1]+b[1],pos[0]+b[2],pos[1]+b[3]],'picture',(W,H),'edge alpha',a[0].max(),a[-1].max(),a[:,0].max(),a[:,-1].max())
