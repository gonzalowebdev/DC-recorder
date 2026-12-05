import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont, ImageChops
try:
    from scipy.ndimage import uniform_filter1d
except Exception:
    uniform_filter1d=None

SS=3
FONT_LCD="/tmp/fonts/VT323.ttf"; FONT_HAND="/tmp/fonts/CaveatBrush.ttf"

def hexc(h): h=h.lstrip('#'); return tuple(int(h[i:i+2],16) for i in (0,2,4))
def arr(img): return np.asarray(img).astype(np.float32)
def toimg(a,mode='RGB'): return Image.fromarray(np.clip(a,0,255).astype('uint8'),mode)

def vgrad(w,h,stops):
    """stops: [(pos,(r,g,b)),...]"""
    t=np.linspace(0,1,h)
    out=np.zeros((h,3),np.float32)
    ps=[p for p,_ in stops]; 
    for c in range(3): out[:,c]=np.interp(t,ps,[col[c] for _,col in stops])
    return np.repeat(out[:,None,:],w,axis=1)

def brushed(w,h,stops,seed=3,amp=9,length=70):
    base=vgrad(w,h,stops)
    rng=np.random.default_rng(seed)
    n=rng.normal(0,1,(h,w)).astype(np.float32)
    if uniform_filter1d is not None:
        n=uniform_filter1d(n,length,axis=1,mode='wrap')
    else:
        k=np.ones(length)/length
        n=np.apply_along_axis(lambda r: np.convolve(r,k,mode='same'),1,n)
    n=n/ (n.std()+1e-6)
    fine=rng.normal(0,1,(h,w)).astype(np.float32)
    base+= (n*amp+fine*1.5)[:,:,None]
    return base

def rr_mask(W,H,box,r):
    m=Image.new("L",(W,H),0); ImageDraw.Draw(m).rounded_rectangle(box,r,fill=255); return m

def blur(m,r): return m.filter(ImageFilter.GaussianBlur(r))

def comp(base_rgba,layer_rgb,mask,opacity=1.0):
    """pega layer_rgb (np HxWx3) con mask (L) sobre base RGBA (PIL)"""
    lay=toimg(layer_rgb).convert("RGBA")
    a=mask.point(lambda v:int(v*opacity))
    lay.putalpha(a)
    return Image.alpha_composite(base_rgba,lay)

def shadow(base,mask,off=(0,6),r=10,op=0.55,color=(0,0,0)):
    W,H=base.size
    sh=Image.new("RGBA",(W,H),color+(0,))
    m=ImageChops.offset(mask,off[0],off[1]); m=blur(m,r).point(lambda v:int(v*op))
    sh.putalpha(m); return Image.alpha_composite(base,sh)

def bevel(base,mask,hl=0.5,sh=0.5,w=3,light=(-1,-1)):
    """luz de borde: aclara los bordes superiores y oscurece los inferiores dentro de la máscara"""
    m=mask
    up=ImageChops.offset(m,-light[0]*w,-light[1]*w)   # desplazar hacia abajo-derecha
    edge_hl=ImageChops.subtract(m,up)       # borde expuesto a la luz
    dn=ImageChops.offset(m,light[0]*w,light[1]*w)
    edge_sh=ImageChops.subtract(m,dn)
    out=base
    for e,col,op in ((edge_hl,(255,255,255),hl),(edge_sh,(0,0,0),sh)):
        e=blur(e,w*0.6)
        lay=Image.new("RGBA",base.size,col+(0,)); lay.putalpha(ImageChops.multiply(e.point(lambda v:int(v*op)),m)); out=Image.alpha_composite(out,lay)
    return out

# ------------------------------------------------------------------ FONDO METAL
def make_metal(path,W=720,H=1280):
    a=brushed(W,H,[(0,hexc('#2f5f66')),(0.5,hexc('#214549')),(1,hexc('#142a2d'))],seed=7,amp=7,length=90)
    # brillo suave en diagonal
    yy,xx=np.mgrid[0:H,0:W].astype(np.float32)
    g=np.exp(-(((xx/W-0.25)*1.2+(yy/H-0.12))**2)/0.05)*14
    a+=g[:,:,None]
    # viñeta
    v=1-0.28*(((xx/W-0.5)**2+(yy/H-0.5)**2)*2.0)
    a*=v[:,:,None]
    toimg(a).save(path,optimize=True)

# ------------------------------------------------------------------ CASETE
def make_cassette(path,W=1000,H=620):
    S=SS; w,h=W*S,H*S
    img=Image.new("RGBA",(w,h),(0,0,0,0))
    body=rr_mask(w,h,(10*S,10*S,(W-10)*S,(H-14)*S),30*S)
    img=shadow(img,body,off=(0,10*S),r=14*S,op=0.6)
    plastic=brushed(w,h,[(0,hexc('#2c4a4e')),(0.5,hexc('#1c3336')),(1,hexc('#10211f'))],seed=11,amp=2.2,length=9)
    img=comp(img,plastic,body)
    img=bevel(img,body,hl=0.55,sh=0.7,w=3*S)
    d=ImageDraw.Draw(img)
    # etiqueta de papel
    lx0,ly0,lx1,ly1=62*S,56*S,(W-62)*S,398*S
    lab=rr_mask(w,h,(lx0,ly0,lx1,ly1),14*S)
    paper=brushed(w,h,[(0,hexc('#fff6e0')),(0.55,hexc('#f6e9c8')),(1,hexc('#e6d7b0'))],seed=5,amp=1.6,length=3)
    paper+= (np.random.default_rng(9).normal(0,2.2,(h,w)))[:,:,None]
    img=shadow(img,lab,off=(0,3*S),r=4*S,op=0.5)
    img=comp(img,paper,lab)
    # sombra interior arriba de la etiqueta
    inner=ImageChops.subtract(lab,ImageChops.offset(lab,0,5*S))
    lay=Image.new("RGBA",(w,h),(0,0,0,0)); lay.putalpha(blur(inner,3*S).point(lambda v:int(v*0.35))); img=Image.alpha_composite(img,lay)
    d=ImageDraw.Draw(img)
    # franjas retro (naranja, rojo, verde azulado)
    for k,col in enumerate(((246,149,80),(201,60,65),(37,93,107))):
        y0=ly0+int((338+k*18-56)*S/S)*0
        yy=(342+k*17)*S
        d.rectangle((lx0,yy,lx1,yy+13*S),fill=col+(255,))
    # renglones
    for ty in (0.42,0.58):
        y=int(ly0+(ly1-ly0)*ty)
        d.line((lx0+28*S,y,lx1-28*S,y),fill=(37,93,107,110),width=int(1.6*S))
    # marca "A" y "C-60" impresas
    fl=ImageFont.truetype(FONT_LCD,34*S)
    d.ellipse((lx0+22*S,ly0+16*S,lx0+22*S+44*S,ly0+16*S+44*S),outline=(26,52,55,255),width=3*S)
    d.text((lx0+44*S,ly0+38*S),"A",font=fl,fill=(26,52,55,255),anchor="mm")
    d.text((lx1-24*S,ly0+36*S),"C-60  NORMAL BIAS",font=fl,fill=(26,52,55,255),anchor="rm")
    # ventana (agujero real: alpha 0)
    wx0,wy0,wx1,wy1=250*S,208*S,750*S,382*S
    win=rr_mask(w,h,(wx0,wy0,wx1,wy1),(wy1-wy0)//2)
    frame=rr_mask(w,h,(wx0-9*S,wy0-9*S,wx1+9*S,wy1+9*S),(wy1-wy0)//2+9*S)
    fr=vgrad(w,h,[(0,hexc('#0b1819')),(1,hexc('#24454a'))])
    img=comp(img,fr,frame)
    img=bevel(img,frame,hl=0.35,sh=0.6,w=2*S)
    # recortar la ventana (transparente)
    a=img.split()[3]; a=ImageChops.subtract(a,win); img.putalpha(a)
    # reflejo de vidrio sobre la ventana (diagonal, translúcido)
    g=Image.new("L",(w,h),0); gd=ImageDraw.Draw(g)
    gd.polygon([(wx0+30*S,wy0),(wx0+230*S,wy0),(wx0+90*S,wy1),(wx0-60*S,wy1)],fill=70)
    gd.polygon([(wx0+260*S,wy0),(wx0+300*S,wy0),(wx0+160*S,wy1),(wx0+120*S,wy1)],fill=40)
    g=ImageChops.multiply(g,win); g=blur(g,2*S)
    lay=Image.new("RGBA",(w,h),(255,255,255,0)); lay.putalpha(g); img=Image.alpha_composite(img,lay)
    # base trapezoidal
    base=Image.new("L",(w,h),0); bd=ImageDraw.Draw(base)
    bd.polygon([(150*S,(H-26)*S),((W-150)*S,(H-26)*S),((W-232)*S,430*S),(232*S,430*S)],fill=255)
    base=base.filter(ImageFilter.GaussianBlur(1*S)).point(lambda v:255 if v>127 else 0)
    bc=brushed(w,h,[(0,hexc('#0c1819')),(1,hexc('#1a3235'))],seed=2,amp=2,length=7)
    img=shadow(img,base,off=(0,-3*S),r=4*S,op=0.5,color=(0,0,0))
    img=comp(img,bc,base)
    img=bevel(img,base,hl=0.28,sh=0.8,w=2*S)
    d=ImageDraw.Draw(img)
    for cx in (330,670):
        c=(cx*S,540*S); r=22*S
        d.ellipse((c[0]-r-3*S,c[1]-r-3*S,c[0]+r+3*S,c[1]+r+3*S),fill=(70,70,76,255))
        d.ellipse((c[0]-r,c[1]-r,c[0]+r,c[1]+r),fill=(6,6,7,255))
    for x0,x1 in ((440,470),(485,515),(530,560)):
        d.rounded_rectangle((x0*S,515*S,x1*S,568*S),5*S,fill=(6,6,7,255),outline=(60,60,66,255),width=2*S)
    # tornillos
    for sx,sy in ((38,40),(W-38,40),(38,H-52),(W-38,H-52)):
        c=(sx*S,sy*S); r=15*S
        sc=vgrad(2*r,2*r,[(0,hexc('#d9d9de')),(1,hexc('#7a7a82'))])
        m=Image.new("L",(w,h),0); ImageDraw.Draw(m).ellipse((c[0]-r,c[1]-r,c[0]+r,c[1]+r),fill=255)
        full=np.zeros((h,w,3),np.float32); full[c[1]-r:c[1]+r,c[0]-r:c[0]+r]=sc
        img=shadow(img,m,off=(0,2*S),r=2*S,op=0.5)
        img=comp(img,full,m)
        d=ImageDraw.Draw(img)
        d.line((c[0]-r*0.65,c[1]+r*0.25,c[0]+r*0.65,c[1]-r*0.25),fill=(40,40,46,255),width=int(3*S))
    # brillo general superior
    gl=Image.new("L",(w,h),0); gd=ImageDraw.Draw(gl); gd.rounded_rectangle((20*S,14*S,(W-20)*S,60*S),24*S,fill=40)
    gl=blur(gl,10*S); gl=ImageChops.multiply(gl,body)
    lay=Image.new("RGBA",(w,h),(255,255,255,0)); lay.putalpha(gl); img=Image.alpha_composite(img,lay)
    img=img.resize((W,H),Image.LANCZOS); img.save(path,optimize=True)

# ------------------------------------------------------------------ CARRETE
def make_reel(path,D=300):
    S=SS; w=D*S; img=Image.new("RGBA",(w,w),(0,0,0,0)); c=w//2
    d=ImageDraw.Draw(img)
    r=int(w*0.46)
    d.ellipse((c-r,c-r,c+r,c+r),fill=(251,240,214,255))
    d.ellipse((c-int(r*0.98),c-int(r*0.98),c+int(r*0.98),c+int(r*0.98)),outline=(214,200,168,255),width=2*S)
    r2=int(r*0.70)
    d.ellipse((c-r2,c-r2,c+r2,c+r2),fill=(26,52,55,255))
    for i in range(6):
        ang=np.pi/3*i
        x=c+np.cos(ang)*r2*0.86; y=c+np.sin(ang)*r2*0.86
        # dientes
        pts=[]
        for da,rr in ((-0.16,r2*0.98),(-0.16,r2*0.62),(0.16,r2*0.62),(0.16,r2*0.98)):
            pts.append((c+np.cos(ang+da)*rr,c+np.sin(ang+da)*rr))
        d.polygon(pts,fill=(251,240,214,255))
    r3=int(r*0.30)
    d.ellipse((c-r3,c-r3,c+r3,c+r3),fill=(26,52,55,255))
    # luz
    hl=Image.new("L",(w,w),0); ImageDraw.Draw(hl).ellipse((c-r,c-r,c+r,c),fill=26)
    hl=blur(hl,8*S); lay=Image.new("RGBA",(w,w),(255,255,255,0)); lay.putalpha(hl)
    img=Image.alpha_composite(img,lay)
    img=img.resize((D,D),Image.LANCZOS); img.save(path,optimize=True)

# ------------------------------------------------------------------ TECLAS
def make_key(path,pressed,kind="cream",W=240,H=220):
    S=SS; w,h=W*S,H*S
    img=Image.new("RGBA",(w,h),(0,0,0,0))
    pad=14*S
    top=pad+(8*S if pressed else 0)
    box=(pad,top,w-pad,h-pad-(0 if pressed else 12*S))
    m=rr_mask(w,h,box,26*S)
    img=shadow(img,m,off=(0,3*S if pressed else 12*S),r=(4 if pressed else 8)*S,op=0.6 if pressed else 0.7)
    pal={"cream":[('#fffaf0','#f1e3c0','#cdbd93'),('#e4d6b4','#d3c49f','#b3a276')],
         "red":[('#e8686b','#c93c41','#8d2428'),('#b8393d','#a52f34','#7a1f23')],
         "dark":[('#3d7380','#255d6b','#183f48'),('#2a5560','#1d4852','#12323a')]}[kind]
    st=pal[1] if pressed else pal[0]
    stops=[(0,hexc(st[0])),(0.45,hexc(st[1])),(1,hexc(st[2]))]
    a=brushed(w,h,stops,seed=21,amp=3.0,length=60)
    img=comp(img,a,m)
    img=bevel(img,m,hl=0.8,sh=0.55,w=3*S)
    inset=rr_mask(w,h,(box[0]+10*S,box[1]+10*S,box[2]-10*S,box[3]-10*S),18*S)
    ia=brushed(w,h,[(0,tuple(min(255,int(v*1.05)) for v in stops[0][1])),(1,stops[-1][1])],seed=22,amp=2.4,length=60)
    img=comp(img,ia,inset,0.5)
    img=img.resize((W,H),Image.LANCZOS); img.save(path,optimize=True)

# ------------------------------------------------------------------ LOMOS
TABS=['#F69550','#FBF0D6','#255D6B','#C93C41','#C93C41','#FBF0D6','#F69550','#F69550']
BODIES=['#255D6B','#C93C41','#F69550','#24484D','#D9CBA3','#255D6B','#C93C41','#24484D']
def make_spine(path,idx,W=1080,H=204):
    S=SS; w,h=W*S,H*S
    img=Image.new("RGBA",(w,h),(0,0,0,0))
    body=rr_mask(w,h,(6*S,4*S,(W-6)*S,(H-14)*S),26*S)
    img=shadow(img,body,off=(0,8*S),r=8*S,op=0.7)
    bc=np.array(hexc(BODIES[idx]),np.float32)
    stops=[(0,tuple(np.clip(bc*1.35+22,0,255))),(0.5,tuple(bc)),(1,tuple(bc*0.55))]
    plastic=brushed(w,h,stops,seed=30+idx,amp=2.2,length=11)
    img=comp(img,plastic,body)
    img=bevel(img,body,hl=0.6,sh=0.75,w=3*S)
    d=ImageDraw.Draw(img)
    # pestaña izquierda (color) y derecha
    tc=np.array(hexc(TABS[idx]),np.float32)
    def tab(x0,x1,col,seed):
        m=rr_mask(w,h,(x0*S,22*S,x1*S,(H-32)*S),10*S)
        a=brushed(w,h,[(0,tuple(np.clip(col*1.12,0,255))),(1,tuple(col*0.78))],seed=seed,amp=2.0,length=7)
        nonlocal img
        img=shadow(img,m,off=(0,2*S),r=2*S,op=0.5)
        img=comp(img,a,m); img=bevel(img,m,hl=0.45,sh=0.5,w=2*S)
    tab(28,170,tc,40+idx)
    tab(W-148,W-28,tc*0.92,50+idx)
    # etiqueta de papel
    lx0,lx1=188,W-166
    lab=rr_mask(w,h,(lx0*S,16*S,lx1*S,(H-26)*S),8*S)
    paper=brushed(w,h,[(0,hexc('#fff6e0')),(1,hexc('#ecdcb6'))],seed=60+idx,amp=1.6,length=3)
    paper+=(np.random.default_rng(70+idx).normal(0,2.4,(h,w)))[:,:,None]
    img=shadow(img,lab,off=(0,2*S),r=3*S,op=0.5)
    img=comp(img,paper,lab)
    inner=ImageChops.subtract(lab,ImageChops.offset(lab,0,4*S))
    lay=Image.new("RGBA",(w,h),(0,0,0,0)); lay.putalpha(blur(inner,2*S).point(lambda v:int(v*0.4))); img=Image.alpha_composite(img,lay)
    d=ImageDraw.Draw(img)
    # línea de escritura
    yb=(H-52)*S
    d.line(((lx0+22)*S,yb,(lx1-22)*S,yb),fill=(37,93,107,130),width=int(1.6*S))
    # tornillitos de los extremos
    for sx in (16,W-16):
        c=(sx*S,(H//2-6)*S); r=6*S
        d.ellipse((c[0]-r,c[1]-r,c[0]+r,c[1]+r),fill=(150,150,156,255),outline=(40,40,44,255),width=S)
    img=img.resize((W,H),Image.LANCZOS); img.save(path,optimize=True)

# ------------------------------------------------------------------ REJILLA
def make_grille(path,W=900,H=120):
    S=SS; w,h=W*S,H*S
    img=Image.new("RGBA",(w,h),(0,0,0,0))
    m=rr_mask(w,h,(6*S,6*S,(W-6)*S,(H-6)*S),22*S)
    a=brushed(w,h,[(0,hexc('#15151a')),(1,hexc('#0d0d10'))],seed=5,amp=2,length=40)
    img=comp(img,a,m); img=bevel(img,m,hl=0.25,sh=0.7,w=2*S)
    d=ImageDraw.Draw(img)
    rows=4; cols=46
    for r in range(rows):
        for c in range(cols):
            x=(40+c*(W-80)/(cols-1))*S+((r%2)*8*S); y=(24+r*24)*S
            if x>(W-30)*S: continue
            d.ellipse((x-5*S,y-5*S,x+5*S,y+5*S),fill=(2,2,3,255),outline=(70,70,78,255),width=S)
    img=img.resize((W,H),Image.LANCZOS); img.save(path,optimize=True)

if __name__=="__main__":
    import sys
    make_metal("metal_dark.png"); make_cassette("cassette_front.png"); make_reel("reel_hub.png")
    for p,n in ((False,"key_up.png"),(True,"key_down.png")): make_key(n,p)
    for p,n in ((False,"keyd_up.png"),(True,"keyd_down.png")): make_key(n,p,"dark")
    for p,n in ((False,"keyr_up.png"),(True,"keyr_down.png")): make_key(n,p,"red")
    for i in range(8): make_spine(f"spine_{i}.png",i)
    print("listo")
