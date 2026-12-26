"""RF2 rail driver. Hand-authored Bedrock parts in TaCZ coordinates (front = -Z).

Prop study 07 is a silhouette reference only. No mesh or material import.
The hand, attachment and player view bones retain TaCZ's expected names.
"""
from functools import lru_cache
import math
import numpy as np
from PIL import Image, ImageDraw
from scipy.spatial.transform import Rotation

from field_workshop import Skin, vector
from inspect_tracks import rotor_name

# Each face has a local horizontal/vertical basis. The two axes follow the
# sampling convention used by TaCZ's south face and the workshop renderer.
X,Y,Z=np.eye(3)
FACES={'south':(X,Y,Z), 'north':(-X,Y,-Z),
       'west':(-Z,Y,X), 'east':(Z,Y,-X),
       'up':(X,-Z,Y), 'down':(X,Z,-Y)}
PALETTE={
    'ink':(21,26,36), 'carbon':(32,39,50), 'iron':(47,56,70),
    'edge':(73,86,102), 'alloy':(107,124,141), 'nickel':(147,164,179),
    'grip':(38,45,53), 'navy':(32,53,91), 'blue':(45,77,132),
    'enamel':(58,96,158), 'badge':(181,133,49), 'ivory':(211,222,224),
    'ice':(112,231,255), 'signal':(27,178,226), 'deep':(20,98,153),
    'cyan':(64,205,243), 'shade':(16,20,27)
}
@lru_cache(None)
def finish(name,w,h,tone):
    base=np.array(PALETTE[name],dtype=float)
    lit=name in ('ice','signal','deep','cyan')
    rng=np.random.default_rng(791*w+31*h+sum(base.astype(int)))
    yy,xx=np.mgrid[:h,:w]
    noise=rng.integers(-2,3,(h,w))+rng.integers(-1,2,(h,1))
    if lit:
        val=(np.minimum(xx,w-1-xx)==0)*-6+(yy==0)*6
    else:
        # Restrained, stepped bevel highlights rather than baked photo shading.
        val=noise+tone
        if h>3:
            val+=np.where(yy==0,14,np.where(yy==h-1,-10,0))
            if h>=8: val+=(yy<h//3)*3-(yy>h*.75)*3
        if w>3:
            val+=np.where(xx==0,7,np.where(xx==w-1,-7,0))
        if name=='grip' and h>5:
            val+=np.where(yy%4==2,-8,np.where(yy%4==3,5,0))
    return Image.fromarray(np.uint8(np.clip(base+val[:,:,None],4,255))).convert('RGBA')


class Rig(Skin):
    def __init__(self,source):
        self.bones={}; self.faces=[]; self.tiles=[]
        for b in source['bones']:
            if b['name'] not in {'root','frame','magazine','lefthand','lefthand_pos','righthand','righthand_pos',
                    'camera','idle_view','iron_view','muzzle_flash','positioning','thirdperson_hand','ground','fixed','refit_view'}:
                continue
            new=self.bone(b['name'],b.get('parent'),b['pivot'])
            if 'rotation' in b:new['rotation']=b['rotation']
            if b['name'].endswith('hand_pos'):new['cubes']=b['cubes']
        for k,v in {'camera':[2.6,8.8,9],'idle_view':[4.93,7.96,8.44],'iron_view':[0,6.99,2.7],
                    'thirdperson_hand':[0,1.25,.72],'magazine':[0,3.98,1.92],
                    'muzzle_flash':[0,4.16,-17.92]}.items():
            self.bones[k]['pivot']=v
        for node,origin in [('track_illuminated',[0,4.16,-5.8]),('rf2_flux_center',[0,4.16,-5.65]),
                            ('optic_illuminated',[0,6.99,-1.05]),('border_illuminated',[0,5.15,2.0])]:
            self.bone(node,'frame',origin)
        self.bone('cassette_band_illuminated','magazine',[0,3.98,2.58])

    def block(self,label,at,size,material,rot=(0,0,0),bone='frame'):
        c=np.array(at,dtype=float); s=np.array(size,dtype=float)
        assert min(s)>.001
        box={'origin':vector(c-s*.5),'size':vector(s),'uv':{}}
        R=Rotation.from_euler('xyz',rot,degrees=True).as_matrix()
        if any(rot):
            box.update(pivot=vector(c),rotation=vector(np.array(rot)*[-1,1,-1]))
        self.bones[bone].setdefault('cubes',[]).append(box)
        for face,(u,v,n) in FACES.items():
            w,h=abs(u@s),abs(v@s)
            nw,nh=max(2,round(w*8)),max(2,round(h*8))
            tile=finish(material,nw,nh,round((R@n)@[0,9,-2]))
            p=c+R@n*abs(n@s)*.5
            self.faces.append((tile,box,bone,label,p,R@np.column_stack((u,v,n)),w,h))
            self.tiles.append((tile,box,face))

    def octagon(self,label,at,diameter,length,material,axis='z',bone='frame'):
        # Four crossed bars form eight flats. Offset the end faces to avoid
        # coincident cut planes at the caps.
        k=math.sqrt(2)-1
        for i,angle in enumerate((0,45,90,135)):
            a,b,d=diameter*k,diameter,length-.009*i
            if axis=='z':size,rot=(a,b,d),(0,0,angle)
            if axis=='x':size,rot=(d,a,b),(angle,0,0)
            if axis=='y':size,rot=(a,d,b),(0,angle,0)
            self.block(label,at,size,material,rot,bone)

    def strut(self,label,a,b,width,depth,material,bone='frame'):
        # Links run along local Z, on the same X plane at both ends.
        a,b=np.array(a),np.array(b)
        assert abs(a[0]-b[0])<.001
        _,y,z=b-a
        self.block(label,(a+b)*.5,(width,depth,math.hypot(y,z)),material,
                   (-math.degrees(math.atan2(y,z)),0,0),bone)

    def decal(self,label,c,w,h,tile,side=0,bone='frame'):
        u=-Z*side if side else X
        self.patch(bone,label,np.asarray(c),np.column_stack((u,Y,np.cross(u,Y))),w,h,tile)
        self.tiles.append((tile,self.faces[-1][1],'south'))

    def atlas(self, width=512):
        # Identical faces, including mirrored hardware, share pixel islands.
        tex=Image.new('RGBA',(width,width))
        x=y=2; row=0; cache={}
        for tile,cube,side in sorted(self.tiles,key=lambda t:-t[0].height):
            w,h=tile.size
            key=(w,h,tile.tobytes())
            if key not in cache:
                if x+w+2>width:x=2;y+=row+3;row=0
                if y+h+2>width: raise ValueError('TaCZ atlas overflow')
                tex.paste(tile,(x,y))
                cache[key]=[x,y];x+=w+3;row=max(row,h)
            cube.setdefault('uv',{})[side]={'uv':cache[key],'uv_size':[w,h]}
        return tex


def serial():
    # A tall narrow stencil between the two opposing RF2 chevrons.
    tile=Image.new('RGBA',(24,52))
    d=ImageDraw.Draw(tile); ink=PALETTE['ivory']
    for y,sgn in [(0,1),(51,-1)]:
        for i in range(5):
            for x in (6+i,15-i):
                p=y+sgn*i
                d.rectangle((x,min(p,p+sgn),x+2,max(p,p+sgn)),ink)
    d.rectangle((2,11,12,40),ink);d.rectangle((5,14,9,37),(0,0,0,0))
    d.rectangle((18,11,21,40),ink);d.rectangle((15,11,19,14),ink)
    return tile


def fan():
    # Pixel turbine behind a raised octagonal lip. Rotor shadow is baked.
    y,x=np.mgrid[:28,:28]-13.5
    r=np.hypot(x,y); phase=(np.arctan2(y,x)+r*.068)%(math.pi/3)
    img=np.zeros((28,28,4),dtype=np.uint8)
    img[r<=13.9]=[21,28,39,255]
    for test,col in [(phase<.56,[58,73,88]),(phase<.23,[88,106,118]),
                     (r>11.8,[25,34,45]),(r<4.2,[9,15,22]),(r<3.3,[106,123,137]),(r<2.5,[43,57,74])]:
        img[(r<=13.9)&test,:3]=col
    return Image.fromarray(img)


def glass():
    y,x=np.mgrid[-1:1:12j,-1:1:56j]
    lum=np.round(10*np.exp(-3.15*x*x-1.72*y*y))/10
    rgb=np.array([14,40,94])+lum[...,None]*[74,192,157]
    rgb[1,5:-5]+=np.array([12,22,25])
    return Image.fromarray(np.uint8(rgb)).convert('RGBA')


def petals(r):
    b=r.block
    for side in (-1,1):
        for level in (-1,1):
            # Separate L sections with a cross-shaped gap. Only inward
            # surfaces emit light. Keep a continuous dark edge on the tips.
            def rail(label,x,y,w,h,z,length,mat,rot=0,lit=False):
                b(label,(side*x,4.16+level*y,z),(w,h,length),mat,(0,0,side*level*rot),
                  'track_illuminated' if lit else 'frame')
            rail('Rail | outer shoe',.85,.58,.36,.615,-11.56,12.64,'carbon')
            rail('Rail | crown',.52,.88,.68,.34,-11.55,12.525,'iron')
            rail('Rail | corner cut',.89,.87,.29,.30,-11.56,12.59,'edge',45)
            rail('Rail | inner ceramic',.59,.60,.39,.22,-11.55,12.50,'navy',-45)
            rail('Rail | inner conductor',.515,.515,.42,.093,-11.56,12.10,'ice',-45,True)
            rail('Rail | inner fillet',.31,.685,.24,.07,-11.56,12.16,'signal',0,True)
            rail('Rail | channel',.666,.344,.066,.206,-11.56,12.14,'signal',0,True)
            rail('Rail | lip',.944,.323,.182,.085,-11.51,12.28,'deep')
            rail('Rail | terminal',.88,.61,.39,.635,-17.66,.46,'iron')
            rail('Rail | terminal crown',.50,.90,.66,.35,-17.662,.494,'edge')
            rail('Rail | seat',.755,.68,.71,.85,-5.87,.79,'carbon')
            for z in (-6.76,-6.53,-6.30):
                rail('Rail | contact',1.044,.51,.052,.28,z,.09,'alloy')
    b('Spar | socket',(0,1.73,-4.84),(1.27,1.01,2.37),'carbon')
    b('Spar | lower rail',(0,1.93,-8.30),(.77,.58,7.8),'iron')
    b('Spar | dark heel',(0,1.60,-8.45),(.69,.15,7.46),'carbon')
    b('Spar | top strip',(0,2.24,-8.41),(.52,.073,7.28),'deep')
    b('Spar | return',(0,1.63,-11.86),(.97,3.14,.60),'navy',(-4,0,0))
    b('Spar | toe',(0,.13,-11.74),(1.01,.25,.65),'carbon',(-4,0,0))
    for t in (-1,1):
        b('Spar | inlay',(.49*t,1.51,-11.86),(.072,2.23,.27),'blue',(-4,0,0))


def mantlet(r):
    b=r.block
    b('Coil | core',(0,4.12,-3.16),(3.08,3.57,4.10),'navy')
    b('Coil | top bridge',(0,5.79,-3.07),(2.82,.68,3.68),'blue')
    b('Coil | nose',(0,4.09,-5.25),(2.67,2.72,1.08),'blue')
    b('Coil | upper chamfer',(0,5.45,-5.04),(2.73,.61,1.36),'blue',(-34,0,0))
    b('Coil | lower chamfer',(0,2.70,-5.03),(2.74,.62,1.42),'navy',(29,0,0))
    b('Coil | collar',(0,4.16,-5.80),(2.45,2.48,.24),'iron')
    b('Coil | heel',(0,2.36,-2.32),(2.97,.71,2.04),'navy')
    b('Coil | stepped heel',(0,2.39,-3.85),(3.02,.43,1.56),'navy',(13,0,0))
    b('Coil | rear',(0,4.21,-1.03),(2.87,2.95,.65),'blue')
    b('Coil | rear slope',(0,5.55,-1.15),(2.77,.66,1.10),'blue',(39,0,0))
    for t in (-1,1):
        b('Coil | raised cheek',(t*1.55,4.12,-1.94),(.31,3.38,1.64),'blue')
        b('Coil | upper rim',(t*1.46,5.83,-2.10),(.35,.30,1.37),'enamel',(0,0,45*t))
        b('Coil | heel rim',(t*1.52,2.46,-1.93),(.25,.33,1.48),'navy',(0,0,45*t))
        b('Coil | nose cheek',(t*1.47,4.19,-4.60),(.22,2.83,1.04),'blue')
        b('Coil | inlet',(t*1.558,4.18,-3.45),(.16,2.75,1.04),'ink')
        for i in range(9):
            b('Coil | vent vane',(t*1.697,3.015+.292*i,-3.45),(.254,.132,.822),'alloy',(0,0,12*t))
        r.decal('Coil | 01', (t*1.716,4.085,-1.94),1.05,2.59,serial(),t)
        for h in (2.81,5.39):
            b('Coil | stud',(t*1.724,h,-1.34),(.067,.126,.126),'edge')
        for z in (-4.82,-4.59,-4.36):
            b('Coil | small vent',(t*1.599,3.22,z),(.05,.28,.102),'navy')
    # Central, level rear glass. The left cheek plate is attached to the
    # side of the hood, never coplanar with the back of the lens.
    b('Scanner | shoe',(0,6.09,-2.89),(2.19,.37,3.60),'carbon')
    b('Scanner | hood',(0,6.78,-2.57),(2.06,1.29,2.77),'carbon')
    b('Scanner | crown',(0,7.42,-2.56),(1.86,.18,2.64),'iron')
    b('Scanner | brow',(0,6.56,-4.10),(1.92,.71,1.52),'carbon',(-39,0,0))
    b('Scanner | bezel',(0,6.95,-1.18),(1.94,.78,.21),'ink')
    r.decal('Scanner | gradient',(0,6.99,-1.061),1.64,.415,glass(),0,'optic_illuminated')
    b('Scanner | ramp',(0,5.935,-.97),(2.01,.41,1.36),'iron',(29,0,0))
    for x in (-.59,0,.59):
        b('Scanner | rebate',(x,6.134,-.816),(.424,.058,.629),'ink',(29,0,0))
    b('Scanner | nameplate surround',(1.054,6.84,-2.05),(.12,.50,1.28),'ink')
    b('Scanner | brass plaque',(1.124,6.84,-2.05),(.045,.33,1.11),'badge')
    b('Scanner | incision',(1.153,6.84,-2.05),(.028,.084,.80),'carbon')
    for t in (-1,1):
        b('Scanner | joint',(t*1.034,6.69,-3.34),(.06,.12,.83),'iron')


def stock(r):
    b=r.block
    b('Stock | upper spine',(0,5.265,2.10),(2.21,.63,6.74),'iron')
    b('Stock | backplate',(0,5.575,2.03),(1.82,.145,6.63),'carbon')
    b('Stock | lower spine',(0,2.545,1.99),(2.16,.59,6.43),'iron')
    b('Stock | sill',(0,2.244,2.17),(1.97,.125,6.13),'carbon')
    b('Stock | well stop',(0,3.887,4.69),(2.19,2.42,.66),'carbon')
    b('Stock | collar',(0,3.897,-.711),(2.12,2.39,.44),'ink')
    b('Stock | tail core',(0,3.509,6.63),(2.12,2.46,3.68),'carbon')
    b('Stock | rising comb',(0,3.50,9.12),(1.98,1.34,3.82),'carbon',(-24,0,0))
    b('Stock | butt',(0,4.94,10.87),(2.23,1.82,.99),'carbon')
    b('Stock | pad',(0,4.98,11.37),(1.94,1.52,.26),'grip')
    b('Stock | rear marker',(0,5.24,11.52),(1.24,.13,.08),'signal',bone='border_illuminated')
    b('Cooling | crown',(0,5.09,8.04),(2.60,2.25,5.32),'carbon')
    b('Cooling | front slope',(0,5.49,5.41),(2.36,.84,1.52),'carbon',(-31,0,0))
    b('Cooling | top',(0,6.18,8.19),(2.30,.24,5.12),'iron')
    b('Cooling | trailing slope',(0,5.77,10.73),(2.29,.62,1.15),'iron',(25,0,0))
    for t in (-1,1):
        b('Stock | light guide',(t*1.112,5.226,1.774),(.046,.108,5.196),'signal',bone='border_illuminated')
        r.strut('Stock | dogleg',(t*1.109,5.228,4.353),(t*1.109,4.657,4.94),.071,.112,'signal','border_illuminated')
        b('Stock | lower reveal',(t*1.083,2.567,1.92),(.055,.107,4.14),'ink')
        b('Stock | top tracer',(t*.731,5.652,1.955),(.085,.042,5.66),'deep')
        b('Stock | coupler',(t*.738,5.690,-.17),(.126,.083,.34),'cyan',bone='border_illuminated')
        b('Stock | butt plate',(t*1.057,3.713,6.824),(.111,1.117,3.394),'iron')
        b('Stock | butt seam',(t*1.125,3.647,6.917),(.085,.102,2.78),'carbon')
        r.strut('Stock | return light',(t*1.166,3.747,5.70),(t*1.166,3.423,6.041),.05,.10,'cyan','border_illuminated')
        b('Cooling | flange',(t*1.263,4.144,8.03),(.387,.194,5.17),'edge')
        b('Cooling | housing',(t*1.304,5.089,8.051),(.093,1.765,4.943),'ink')
        for index,z in enumerate((6.468,8.046,9.624)):
            # Eight squared-off flanges read clearly at third person scale.
            for j in range(8):
                a=j*math.pi/4
                b('Turbine | shroud',(t*1.448,5.088+.641*math.cos(a),z+.641*math.sin(a)),
                  (.30+.024*(j%2),.158,.537),'alloy' if j in (0,1,7) else 'edge',(45*j,0,0))
            center=(t*1.397,5.088,z)
            name=rotor_name(t,index)
            r.bone(name,'frame',list(center))
            r.decal('Turbine | rotor',center,1.254,1.254,fan(),t,name)
            b('Turbine | hub',(t*1.435,5.088,z),(.127,.233,.233),'iron',(45,0,0))
            b('Turbine | hub cap',(t*1.506,5.088,z),(.041,.116,.116),'alloy')


def grips(r):
    b=r.block
    # The two lower posts deliberately differ. The rear one is a smooth
    # buttress, the post beside the trigger is a rubberised grip.
    r.strut('Grip | backstrap',(0,2.291,.02),(0,-.03,.963),1.17,1.22,'carbon')
    for t in (-1,1):
        r.strut('Grip | rubber',(t*.574,2.092,.144),(t*.574,.09,.96),.123,.846,'grip')
        for j in range(4):
            b('Grip | rib',(t*.654,1.667-j*.379,.266+j*.16),(.063,.077,.578),'ink',(9,0,0))
    r.strut('Trigger | shoe',(0,2.296,-.97),(0,1.705,-.895),.23,.195,'alloy')
    r.strut('Trigger | tip',(0,1.72,-.89),(0,1.506,-1.051),.214,.161,'edge')
    b('Trigger | bow',(0,1.351,-.945),(.316,.154,1.54),'iron')
    r.strut('Trigger | return',(0,1.326,-1.657),(0,2.121,-1.80),.295,.142,'iron')
    b('Brace | heel',(0,-.059,.737),(1.215,.338,1.65),'carbon')
    r.strut('Brace | lower rail',(0,-.086,1.406),(0,.196,8.426),.892,.32,'iron')
    r.strut('Brace | rear post',(0,2.698,7.449),(0,.20,8.43),1.035,.945,'iron')
    b('Brace | shoe',(0,.251,8.33),(1.101,.415,1.24),'carbon')
    for t in (-1,1):
        r.strut('Brace | side plate',(t*.52,2.343,7.575),(t*.52,.535,8.30),.133,.569,'edge')
        for y,z in ((2.117,7.684),(.742,8.204)):
            b('Brace | rivet',(t*.595,y,z),(.067,.152,.152),'carbon',(0,0,0))
    # Positive X is the left (visible) side in TaCZ first person.
    b('Handle | spindle',(.387,1.772,-2.245),(2.246,1.031,1.061),'carbon',(45,0,0))
    b('Handle | boss',(1.418,1.774,-2.245),(.512,.98,.981),'blue')
    b('Handle | washer',(1.715,1.774,-2.245),(.19,.888,.877),'edge',(45,0,0))
    b('Handle | core',(2.677,1.774,-2.245),(1.916,.652,.651),'grip')
    for j in range(6):
        b('Handle | rib',(1.94+j*.29,1.774,-2.245),(.138,.719,.715),'carbon')
    b('Handle | end cap',(3.637,1.774,-2.245),(.176,.781,.782),'iron')
    b('Handle | button',(3.741,1.774,-2.245),(.068,.507,.51),'ink')


def cassette(r):
    def part(label,at,size,mat,rot=(0,0,0),lit=False):
        r.block('Cell | '+label,at,size,mat,rot,'cassette_band_illuminated' if lit else 'magazine')
    part('core',(0,3.908,1.987),(1.614,1.62,4.67),'ink')
    for z,length in ((.923,2.435),(3.599,1.246)):
        part('sleeve',(0,3.916,z),(1.839,1.286,length),'carbon')
        part('top and base',(0,3.916,z),(1.244,1.83,length-.012),'carbon')
        for t in (-1,1):
            for v in (-1,1):
                part('bevel',(t*.657,3.916+v*.648,z),(.398,.342,length-.023),'iron',(0,0,45*t*v))
            part('panel shadow',(t*.935,3.918,z),(.084,.769,length-.348),'ink')
            part('inset panel',(t*.987,3.932,z),(.06,.566,length-.504),'iron')
            if length>2:
                part('brass',(t*.948,3.424,z),(.082,.156,.703),'badge')
                for j in range(4):
                    part('stamp',(t*1.001,3.424,z-.202+.109*j),(.041,.112,.043),'carbon')
    for z,d,mat in [(2.286,.25,'iron'),(2.553,.155,'ice'),(2.811,.214,'edge')]:
        for t in (-1,1):
            part('band',(t*.948,3.918,z),(.12,1.328,d),mat,lit=mat=='ice')
            part('band cap',(0,3.918+t*.908,z),(1.36,.10,d),mat,lit=mat=='ice')
            for v in (-1,1):
                part('band bevel',(t*.801,3.918+v*.773,z),(.157,.433,d+.016),mat,
                     (0,0,45*t*v),mat=='ice')


def couplings(r):
    # The moving parts surround the cartridge and never move with it.
    for name,end,direction in [('dock_front',-.348,1),('dock_rear',4.322,-1)]:
        r.bone(name,'frame',[0,3.9,end])
        def z(offset): return round(end+direction*offset,6)
        def part(label,center,size,mat,rz=0):
            r.block('Lock | '+label,center,size,mat,(0,0,rz),name)
        for d,depth,rx,ry,slope,ix,iy,inner,mat in [
                (.024,.944,1.148,1.006,1.812,1.038,.94,1.653,'iron'),
                (.438,.136,1.182,1.027,1.857,1.033,.945,1.654,'carbon')]:
            for sign in (-1,1):
                part('cheek',(sign*(rx+ix)/2,3.9,z(d)),(rx-ix,2*(slope-rx),depth),mat)
                part('bridge',(0,3.9+sign*(ry+iy)/2,z(d)),(2*(slope-ry),ry-iy,depth-.005),mat)
                for t in (-1,1):
                    x=((rx-ry)+(slope+inner)*.5)*.5
                    y=((ry-rx)+(slope+inner)*.5)*.5
                    part('bevel',(sign*x,3.90+t*y,z(d)),
                        ((slope-inner)/math.sqrt(2),math.sqrt(2)*(rx+ry-slope)+.015,depth-.011),mat,45*sign*t)
        for sign in (-1,1):
            part('keyway',(sign*1.153,3.90,z(.002)),(.042,.822,.48),'ink')
            part('lug',(sign*1.174,3.90,z(.01)),(.04,.59,.293),'carbon')
            for dy in (-.49,.49):
                part('catch',(sign*1.153,3.9+dy,z(.015)),(.04,.066,.336),'alloy')
            part('witness mark',(sign*1.186,3.9,z(.437)),(.026,.54,.06),'alloy')
            part('index',(sign*1.196,3.90,z(.019)),(.026,.086,.164),'badge')
        r.block('Coupling | seat',(0,3.9,z(-.246)),(1.58,1.52,.4),'ink')
        r.block('Coupling | contact',(0,3.9,z(-.035)),(.895,.907,.035),'iron')


def assemble(source):
    rig=Rig(source)
    for make in (petals,mantlet,stock,grips,cassette,couplings):
        make(rig)
    return rig

