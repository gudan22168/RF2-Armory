"""Shared TaCZ rig for 0.3.0. Model coordinates are in pixels, muzzle towards -Z.
Keep the arm anchors in the proven 0.2.36 coordinate system. The model table
defines a separate camera, iron view, shell port and receiver for every gun.
"""
from functools import lru_cache
import math
import numpy as np
from PIL import Image,ImageDraw
from scipy.spatial.transform import Rotation
from field_workshop import ASSETS,ROOT,WORKSHOP,bbmodel,preview,read,write,vector,font
from rail_tacz import Rig,PALETTE,finish,FACES

DATA=ROOT/'RF2_Armory/data/rf2'
IDS=('assault_rifle','silenced_smg','sniper_rifle','hmg','nano_gl','wasp')
NAMES=('Assault Rifle','Silenced SMG','Sniper Rifle','Heavy Machine Gun','Nano GL','W.A.S.P.')
BONE='rf2_action'
LIT='rf2_indicator_illuminated'
PALETTE.update(
    void=(12,16,23), black=(24,29,36), dark=(36,42,51), cold=(48,56,68),
    gun=(63,72,84), side=(77,85,96), silver=(134,146,155), nickel=(176,182,178),
    matt=(37,43,47), rib=(31,34,41), web=(38,44,50), ox=(53,58,53),
    navy2=(36,47,67), blue2=(53,67,85), blue3=(72,87,103),
    ember=(126,56,41),red=(163,38,34), ruby=(255,58,55), hot=(255,154,112), hazard=(215,166,60),
    gold=(167,133,79), case=(192,162,92), bronze=(117,93,59), copper=(168,98,59),
    sand=(173,150,104), dust=(125,109,83), clay=(89,78,66), mud=(66,58,51),
    ochre=(181,108,42), orange=(207,137,61), honey=(239,169,80), umber=(111,63,27),
    brown=(62,41,32),mint=(48,236,196),aqua=(154,255,229),emerald=(20,134,125),
    camo=(104,114,88),olive=(83,90,68),lime=(157,168,118), forest=(55,65,55),
    porcelain=(204,211,201), screen=(10,38,45),jade=(70,183,149), yellow=(248,201,81)
)
@lru_cache(None)
def paint(mat,w,h,tone):
    tex=finish(mat,w,h,tone)
    if mat not in ('web','rib','camo','sand','clay','dust','blue2','orange','case','matt','gun'):
        return tex
    arr=np.array(tex,dtype=np.int16)
    y,x=np.mgrid[:h,:w]
    if mat=='web':
        arr[:,:,:3]+=np.where(((x+y)//2+x//3)%2==0,-6,6)[...,None]
    if mat=='rib':
        arr[:,:,:3]+=np.where((x+y)%5<2,-6,np.where((x+y)%5==2,6,0))[...,None]
    if mat=='camo':
        # Hard-edged, interlocking digital woodland pattern. No filtered noise.
        i,j=x//3,y//3
        p=np.cos(i*.48+j*.17)+np.sin(j*1.13-i*.7)+np.sin(i*.4-j*.24)
        shade=arr[:,:,:3]-PALETTE[mat]
        for test,col in [(p<-.36,(57,66,58)),(p<-1.09,(43,51,51)),(p>.32,(135,144,100)),(p>1.28,(178,183,134))]:
            arr[test,:3]=np.array(col)+shade[test]
    if mat=='case':
        arr[:,:,:3]+=np.rint(24*np.sin((x/w)*math.pi))[...,None].astype(int)
    if min(w,h)>3 and mat not in ('camo','web','rib'):
        # Tiny worn patches at edges of exposed painted panels.
        hits=(((x*13+y*37+w*7+h*11)%27)<3)&((x==0)|(y==0)|(x==w-1)|(y==h-1))
        arr[hits,:3]+=21
    return Image.fromarray(np.uint8(arr.clip(0,255)))

def letters(label,n=11,ink='porcelain',bg=None):
    ft=font(n)
    bounds=ft.getbbox(label)
    tile=Image.new('RGBA',(bounds[2]-bounds[0]+2,bounds[3]-bounds[1]+2), PALETTE[bg] if bg else (0,0,0,0))
    ImageDraw.Draw(tile).text((1-bounds[0],1-bounds[1]),label,fill=PALETTE[ink],font=ft)
    tile.putalpha(tile.getchannel('A').point(lambda v:255 if v>=100 else 0))
    return tile

def plate(kind,w=56,h=24):
    pic=Image.new('RGBA',(w,h))
    d=ImageDraw.Draw(pic)
    if kind=='risk':
        d.polygon([(0,0),(w-1,0),(w//2,h-1)],fill=PALETTE['porcelain'])
        d.polygon([(3,2),(w-4,2),(w//2,h-4)],fill=PALETTE['red'])
        d.rectangle((w//2-1,4,w//2+1,h//2),fill=PALETTE['ivory'])
        d.point((w//2,h//2+2),fill='white')
    elif kind=='lcd':
        d.rectangle((0,0,w-1,h-1),fill=PALETTE['screen'],outline=PALETTE['emerald'])
        for x in range(3,w-3,3):
            v=int(h*.25+(math.sin(x/4.1)*.16+math.sin(x/3.1)*.18+.35)*h*.65)
            d.line((x,h//2-v//2,x,h//2+v//2),fill=PALETTE['jade'])
        d.line((2,h//2,w-2,h//2),fill=PALETTE['mint'])
    elif kind=='gauge':
        d.rectangle((0,0,w-1,h-1),fill=(185,201,191))
        d.line((0,2,w-1,2),fill=PALETTE['ivory'])
        for i in range(-6,7):
            x=w//2+i*4
            d.line((x,0,x,6 if i%3 else 9),fill=PALETTE['dark'])
        d.ellipse((w//2-6,h//2-4,w//2+6,h//2+5),outline=PALETTE['dark'],width=2)
        d.line((2,h//2,w//2-11,h//2),fill='black')
        d.line((w-3,h//2,w//2+11,h//2),fill='black')
        d.rectangle((w//2-1,h//2-1,w//2+1,h//2+1),fill=PALETTE['red'])
    elif kind=='slots':
        for x in range(1,w-3,6):
            d.line((x+2,1,x,h-2),fill=PALETTE['void'],width=3)
            d.line((x+4,1,x+2,h-2),fill=PALETTE['side'])
    elif kind=='service':
        d.rectangle((0,0,w-1,h-1),fill=PALETTE['black'],outline=PALETTE['side'])
        for y in range(3,h-1,3):d.line((3,y,w-3-(y*3)%(w//2),y),fill=PALETTE['alloy'])
        d.rectangle((w-8,2,w-4,4),fill=PALETTE['red'])
    elif kind=='chevron':
        for x in range(2,w-3,8):d.line((x+5,1,x,h-2),fill=PALETTE['hazard'],width=4)
    return pic

class Field(Rig):
    def __init__(self,key,idle,iron,muzzle,mag,shell,polish=False):
        self.geo=read(ASSETS/'geo_models/gun/shotgun.json')
        self.desc=self.geo['minecraft:geometry'][0]
        super().__init__(self.desc)
        for name in ['track_illuminated','rf2_flux_center','optic_illuminated','border_illuminated','cassette_band_illuminated']:
            del self.bones[name]
        self.key=key
        self.polish=polish
        self.density=8.25 if polish else 7
        if polish:
            # Match the user's recorded shoulder positions. The WASP rests much
            # higher than the five two-handed guns. Keep separate ADS anchors.
            idle=[(5.31,7.47,9.98),(5.94,8.39,10.82),(8.39,8.42,11.46),
                  (8.41,8.12,11.41),(8.89,7.21,10.38),(11.31,4.38,10.97)][IDS.index(key)]
            iron=[(0,6.85,10.36),(0,7.36,9.53),(0,6.555,10.14),
                  (0,7.59,10.11),(0,7.73,10.54),(0,9.31,11.14)][IDS.index(key)]
        self.solids=[]
        self.removed=(0,0)
        longitudinal=(muzzle[2]+8)/2
        for name,pt in dict(idle_view=idle,iron_view=iron,muzzle_flash=muzzle,magazine=mag,
                         thirdperson_hand=[0,1.1,.9],fixed=[0,3.2,longitudinal],
                         refit_view=[max(20.,-muzzle[2]+6),2.56,longitudinal],ground=[0,-2.55,longitudinal]).items():
            self.bones[name]['pivot']=list(pt)
        if shell:self.bone('shell','frame',shell)
        self.bone(BONE,'frame',[0,4,-4])
        self.bone(LIT,'frame',[0,5,-3])
    def block(self,label,at,size,material,rot=(0,0,0),bone='frame'):
        c,s=np.array(at,float),np.array(size,float)
        assert min(s)>.001,(label,at,size)
        box={'origin':vector(c-s/2),'size':vector(s),'uv':{}}
        R=Rotation.from_euler('xyz',rot,degrees=True).as_matrix()
        if any(rot):box.update(pivot=vector(c),rotation=vector(np.array(rot)*[-1,1,-1]))
        self.bones[bone].setdefault('cubes',[]).append(box)
        self.solids.append((box,bone,c,s/2,R))
        for face,(u,v,n) in FACES.items():
            w,h=abs(u@s),abs(v@s)
            nw,nh=max(2,round(w*self.density)),max(2,round(h*self.density))
            tile=paint(material,nw,nh,round((R@n)@[0,9,-2]))
            self.faces.append((tile,box,bone,label,c+R@n*abs(n@s)*.5,R@np.column_stack((u,v,n)),w,h))
            self.tiles.append((tile,box,face))
        return box
    def b(self,name,x,y,z,w,h,d,mat,rx=0,ry=0,rz=0,bone='frame'):
        self.block(name,(x,y,z),(w,h,d),mat,(rx,ry,rz),bone)
    def cyl(self,name,y,z,diam,length,mat,x=0,bone='frame',axis='z'):
        self.octagon(name,(x,y,z),diam,length,mat,axis,bone)
    def cut(self,name,x,y,z,w,h,d,mat,edge=None,r=.26,bone='frame'):
        # Two intersecting core spars with four sloping shoulders.
        r=min(r,.37*w,.37*h)
        self.b(name,x,y,z,w-r*2,h,d,mat,bone=bone)
        self.b(name,x,y,z,w,h-r*2,d-.009,mat,bone=bone)
        for i in (-1,1):
            for j in (-1,1):
                self.b(name+' · bevel',x+i*(w/2-r),y+j*(h/2-r),z,1.4142*r,1.4142*r,d-.016,
                       edge or mat,rz=45,bone=bone)
    def stud(self,x,y,z,r=.185,mat='side',bone='frame'):
        self.b('Lock screw',x,y,z,.07,r,r,mat,rx=45,bone=bone)
        if self.polish:self.b('Screw recess',x+math.copysign(.037,x),y,z,.014,r*.22,r*.67,'void',rx=45,bone=bone)
    def mark(self,label,tile,at,w,h,side=0,bone='frame'):
        self.decal(label,at,w,h,tile,side,bone)
    def grip(self,z=1.03,y=1.01,mat='grip'):
        self.b('Grip core',0,y,z,1.48,4.05,1.54,mat,-13)
        self.cut('Palm rest',0,y-1.83,z+.41,1.71,.47,1.85,'black','cold',.14)
        self.b('Trigger well',0,y+1.43,z-1.54,.83,.45,2.34,'cold')
        self.b('Trigger',0,y+.99,z-1.35,.24,.96,.24,'silver',20)
        self.b('Guard toe',0,y+.35,z-1.51,.59,.24,2.27,'dark')
        self.b('Guard front',0,y+.91,z-2.57,.62,1.41,.26,'dark',-12)
        for s in (-1,1):
            self.b('Palm inlay',s*.735,y-.14,z+.05,.065,2.73,1.18,'rib',-13)
            self.stud(.787*s,y-1.2,z+.24,.2)
    def muzzle(self,z,y,width):
        self.cyl('Muzzle ring',y,z+.14,width,.32,'side')
        self.cyl('Crown',y,z-.029,width*.81,.13,'black')
        self.cyl('Recess',y,z-.102,width*.50,.047,'void')
    def trim(self):
        # Conservative same-bone OBB containment on the original geometry.
        # Cull only if all 4 corners are covered by one fully solid block.
        # Spare shared boundaries of different materials unless they face away.
        omit=set()
        sets={k:[q for q in self.solids if q[1]==k] for k in self.bones}
        boxes={k:(np.array([g[2] for g in vals]),np.array([g[3] for g in vals]),
                  np.array([g[4] for g in vals])) for k,vals in sets.items() if vals}
        for a,(tile,cube,bone,name,p,axes,w,h) in enumerate(self.faces):
            if not all(cube['size']):continue
            centers,ext,rot=boxes[bone]
            # Projection radius of the face onto each candidate's three local axes.
            local=np.einsum('ni,nij->nj',p-centers,rot)
            limits=abs(local)+abs(axes[:,0]@rot)*(w/2)+abs(axes[:,1]@rot)*(h/2)
            mask=np.all(limits < ext-.00015,axis=1)
            if mask.any():omit.add(a)
        self.faces=[f for a,f in enumerate(self.faces) if a not in omit]
        self.tiles=[t for a,t in enumerate(self.tiles) if a not in omit]
        live={id(t[1]) for t in self.tiles}
        dead={id(b) for b,*_ in self.solids}-live
        for b in self.bones.values():
            if 'cubes' in b: b['cubes']=[c for c in b['cubes'] if id(c) not in dead]
        self.removed=(len(omit),len(dead))
    def atlas(self,width=512):
        # Skyline packing with one extruded texel on every edge. Reuse *pixel*
        # islands only, never merge independently animated parts or their pivots.
        tiles={}
        for tile,cube,side in self.tiles:
            tiles.setdefault((tile.size,tile.tobytes()),[tile,[]])[1].append((cube,side))
        tex=Image.new('RGBA',(width,width))
        levels=np.zeros(width,dtype=np.int32)
        for tile,faces in sorted(tiles.values(),key=lambda pair:(-pair[0].height,-pair[0].width)):
            w,h=tile.size
            heights=np.lib.stride_tricks.sliding_window_view(levels,w+2).max(axis=-1)
            x=int(np.argmin(heights));y=int(heights[x])
            if y+h+2>width:raise ValueError(f'{self.key} oversize ({sum((im.width+2)*(im.height+2) for im,f in tiles.values())} px)')
            levels[x:x+w+2]=y+h+2
            tex.paste(Image.fromarray(np.pad(np.asarray(tile),((1,1),(1,1),(0,0)),mode='edge')),(x,y))
            for cube,side in faces:
                cube.setdefault('uv',{})[side]={'uv':[x+1,y+1],'uv_size':[w,h]}
        self.islands=len(tiles)
        self.used_height=int(levels.max())
        return tex
    def export(self,trim=True):
        if trim:self.trim()
        tex=self.atlas(512)
        self.desc['description'].update(identifier='geometry.rf2.'+self.key,texture_width=512,texture_height=512,
            visible_bounds_width=4,visible_bounds_height=4,visible_bounds_offset=[0,0,0])
        self.desc['bones']=[b for k,b in self.bones.items() if k not in (BONE,LIT) or b.get('cubes')]
        self.bones={b['name']:b for b in self.desc['bones']}
        tex.save(ASSETS/f'textures/gun/{self.key}.png',optimize=True)
        write(ASSETS/f'geo_models/gun/{self.key}.json',self.geo)
        title=NAMES[IDS.index(self.key)]
        write(WORKSHOP/f'{self.key}.bbmodel',bbmodel(self,tex,self.key,title))
        preview(self,448,448,(1,.21,-.32),slot=True).resize((128,128),Image.Resampling.LANCZOS).save(ASSETS/f'textures/gun/slot/{self.key}.png',optimize=True)
        preview(self,768,256,(1,.038,-.039)).resize((384,128),Image.Resampling.LANCZOS).save(ASSETS/f'textures/gun/hud/{self.key}.png')
        cubes=[c for b in self.bones.values() for c in b.get('cubes',[])]
        print(self.key,self.used_height,'atlas rows',len(cubes),'elements',len(self.faces)+12,'faces; culled faces/blocks',self.removed,flush=True)
        assert len(cubes)<=370 and len(self.faces)+12<=2200

