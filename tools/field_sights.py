"""Draw the RF2 Armory sight family from geometric primitives, with no file inputs.
Pixel units use the nominal GUI size. A single inner gap is kept at both tints.
"""
from pathlib import Path
from PIL import Image, ImageDraw
import math
ROOT=Path(__file__).resolve().parents[1]
# Resource folder, sprite stem and unscaled HUD height.
SIGHTS=[('glock','glock',42),('oicw','nicw',64),('railgun','rail',64),
        ('anti_personnel','anti',64),('nano_mp','nano_mp',32),('mp','mp',32),
        ('quill_gun','quill',96),('shotgun','shotgun',64),('assault','assault',64),
        ('silenced_smg','smg',64),('sniper_rifle','sniper',30),('hmg','hmg',64),
        ('grenade_launcher','gl',112),('stinger','stinger01',64)]
def sprites():
    for folder,key,h in SIGHTS:
        for enemy in (False,True):
            name='reticle_'+key+('_e' if enemy else '')+'.png'
            yield ROOT/'hud'/folder/name,key,h,enemy

def sight(k,h,enemy):
    patches=[]
    def line(points,weight=2.0,accent=False):
        patches.append((points,weight,accent))
    def radial(points,sides=4,offset=0,weight=2.,accent=False):
        for side in range(sides):
            a=2*math.pi*side/sides+math.radians(offset)
            c,s=math.cos(a),math.sin(a)
            line([(x*c-y*s,x*s+y*c) for x,y in points],weight,accent)
    def arc(rx,ry,a,b,w=2,accent=False):
        n=max(8,round((b-a)*max(rx,ry)/36))
        theta=(math.radians(a+(b-a)*i/n) for i in range(n+1))
        line([(rx*math.cos(t),ry*math.sin(t)) for t in theta],w,accent)
    def sides(points,w=2,accent=False):
        for s in (-1,1):line([(x*s,y) for x,y in points],w,accent)
    if k=='glock':
        radial([(-7,-7),(-2,-12),(2,-12),(7,-7)],weight=1.9)
        radial([(-3,-1),(-3,1)],weight=1.6,accent=True)
        sides([(16,0),(22,0)],3.5)
        for s in (-1,1):line([(0,14*s),(0,s*19)],2.4)
    elif k=='nicw':
        for d,l in ((8,2),(13,4),(18,6)):
            radial([(-l,-d),(l,-d)],weight=2.65,accent=d==8)
        radial([(-14,-23),(-17,-23),(-24,-16),(-24,-13)],weight=2.6)
    elif k=='rail':
        radial([(-29,-29),(-17,-17)],weight=2.8)
        radial([(-14,-14),(-10,-10)],weight=3.3,accent=True)
        for i in range(4):arc(7.2,7.2,90*i-30,90*i+30,2.35)
        radial([(0,-9),(0,-11)],weight=2,accent=True)
    elif k=='anti':
        for s in (-1,1):
            sides([(21,s*6),(18,s*12),(14,s*13),(9,s*11),(3,s*10)],2.2)
        sides([(10,0),(19,0)],2.2,True)
        sides([(22,-2),(22,2)],1.75)
    elif k=='nano_mp':
        for s in (-1,1):sides([(29,s*14),(15,s*7),(12,s*7)],1.9)
        sides([(10,-2),(10,2)],2.6,True)
        for a in (0,180):arc(8,8,a+23,a+157,2.25)
    elif k=='mp':
        sides([(0,-7),(8,0),(0,7)],2)
        sides([(10,0),(23,0)],2)
        sides([(26,-2.5),(26,2.5)],2.5,True)
        line([(0,8),(0,14)],2.2)
    elif k=='quill':
        for x,y in ((20,41),(19,45)):
            for a in (0,180):arc(x,y,a-32,a+32,2.2)
        for s in (-1,1):
            for y in range(6,42,6):line([(-y*.17,y*s),(y*.17,y*s)],2.35,y==6)
            for d in (-1,1):
                line([(s*15,d*24),(s*10,d*36)],1.75)
        sides([(7,-3),(4,0),(7,3)],2,True)
        sides([(11,0),(16,0)],2.4)
    elif k=='shotgun':
        radial([(-6,-17),(-2,-27),(2,-27),(6,-17)],weight=2.4)
        radial([(-4,-9),(0,-12),(4,-9)],weight=1.7,accent=True)
        radial([(-2,-30),(2,-30)],weight=1.55)
    elif k=='assault':
        for i in range(4):
            arc(28,28,90*i+12,90*i+78,2.8)
            arc(12,12,90*i+13,90*i+77,2.2)
        radial([(0,-15),(0,-10)],weight=2,accent=True)
        radial([(-3,-26),(0,-30),(3,-26)],weight=2.2)
    elif k=='smg':
        radial([(-23,-6),(-19,-9),(-16,-14),(-15,-20)],weight=2.6)
        radial([(-6,-23),(-9,-19),(-14,-16),(-20,-15)],weight=2.6)
        radial([(-11,-11),(-8,-8)],weight=2.1,accent=True)
    elif k=='sniper':
        for d,half in ((8,1),(12,2),(17,3),(22,5),(28,8)):
            sides([(d,half),(d,-half)],1.9,d==8)
        for s in (-1,1):
            line([(-3,s*10),(3,s*10)],1.55)
            line([(0,s*10),(0,s*6)],1.9,True)
    elif k=='hmg':
        sides([(27,-10),(22,-20),(18,-21),(10,-10),(14,-4)],2.9)
        sides([(27,10),(22,20),(18,21),(10,10),(14,4)],2.9)
        sides([(29,-6),(29,6)],2.4)
        sides([(14,0),(21,0)],2.1,True)
    elif k=='gl':
        for i in (0,180):
            arc(21,14,i-74,i+74,2.6)
        sides([(26,-2),(29,0),(26,2)],2.8,True)
        for s in (-1,1):
            line([(0,s*23),(0,s*48)],2)
            for d,w in ((26,5),(36,7),(48,11)):
                line([(-w,d*s),(w,d*s)],2.2,d==26)
    elif k=='stinger01':
        for i in range(4):arc(30,30,90*i+17,90*i+73,2.6)
        radial([(14,18),(17,17),(18,14)],weight=2.4,accent=True)
        radial([(18,18),(21,21)],weight=2.55)
    else:raise ValueError(k)
    # Thin contrast edge lets the reticle survive white snow and dark stone.
    scale=4
    img=Image.new('RGBA',(64*scale,h*scale))
    d=ImageDraw.Draw(img)
    main=(248,120,48,255) if enemy else (237,243,241,247) if k=='rail' else (200,202,200,239)
    bright=(255,211,111,255) if enemy else (245,247,235,255)
    for edge in (True,False):
        for points,w,accent in patches:
            pts=[(round((x+32)*scale-.5),round((y+h/2)*scale-.5)) for x,y in points]
            col=(15,12,15,163) if edge else bright if accent else main
            d.line(pts,fill=col,width=round((w+(1.58 if edge else 0))*scale),joint='curve')
    img=img.resize((64,h),Image.Resampling.BOX)
    assert img.getpixel((32,h//2))[3]==0,(k,h)
    return img
def build():
    for path,key,h,enemy in sprites():
        path.parent.mkdir(parents=True,exist_ok=True)
        sight(key,h,enemy).save(path)
    print(len(SIGHTS),'reticles, each with a separate target tint')
if __name__=='__main__':build()
