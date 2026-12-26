"""Editable RF2 tripod. All dimensions in the local coordinates of the original rig.
Shared 64x64 material sheet. The field renderer swaps just the stripe and lens tiles.
"""
from field_grenades import MODELS,TEXTURES,encode,write
from field_rig import WORKSHOP
from PIL import Image,ImageDraw
import math,uuid
KEY='spider_bomb'
Y=9.75
FACES=('north','south','east','west','up','down')
GOLD,OCHRE,STEEL,VOID,BOWL,SILVER,TALON,TIP,BAND,EYE,RED,RUBY,KNEE,VENT,SOCKET,EDGE=range(16)

def atlas():
    # Directional metal, broad panels and dark edges. No scattered wear.
    im=Image.new('RGBA',(64,64))
    palette=('bd9049','885932','424452','17161d','6f473d','aaa59a','846b54','ac9038',
             '237973','4fd7d0','963730','e94b36','4a4d5b','ac7637','5b5d68','c89e54')
    waist=('44362f','5f4c42','776251','927d69','ab987f','c1ae94','d5c2a8','655346')
    for i,c in enumerate(palette):
        tile=Image.new('RGBA',(16,16))
        base=tuple(bytes.fromhex(c))
        for y in range(16):
            for x in range(16):
                if i in (GOLD,OCHRE,EDGE,BOWL,BAND,RED):
                    d=(8 if x<3 else 0 if x<12 else -5)+(5 if y<6 else -1 if y<13 else -7)
                    if i==BOWL:d=(3 if x<6 else -3)+(4 if y<4 else -3 if y<10 else -9)
                else:
                    d=(-14,-10,-7,-3,2,7,12,16,16,13,10,6,1,-3,-8,-14)[x]+(4 if y<6 else -4)
                tile.putpixel((x,y),tuple(max(0,min(255,z+d)) for z in base)+(255,))
        pen=ImageDraw.Draw(tile)
        if i in (BAND,RED):
            pen.line((0,0,0,15),fill='#583a28')
            pen.line((1,0,1,15),fill='#ebbf73')
            pen.line((15,0,15,15),fill='#563b27')
            pen.line((14,0,14,15),fill='#cf9951')
        if i in (EYE,RUBY):
            pen.rectangle((0,0,15,15),fill='#141420')
            pen.ellipse((1,1,14,14),fill='#343643')
            pen.ellipse((2,2,13,13),fill='#0c1017')
            pen.ellipse((3,3,12,12),fill='#14575b' if i==EYE else '#76241d')
            pen.ellipse((4,4,11,11),fill='#37c9c6' if i==EYE else '#ed402d')
            pen.rectangle((5,5,8,6),fill='#dcfffa' if i==EYE else '#fff0c4')
        if i==KNEE:
            for y,r in enumerate(('99989f','676876','42434d','22212b')):
                pen.line((0,y,15,y),fill='#'+r)
            pen.line((0,15,15,15),fill='#23232e',width=2)
            # Small slotted heads are inset in the two ends of the top guard.
            for x in (3,12):
                pen.polygon([(x-2,6),(x-1,4),(x+1,4),(x+2,6),(x+2,9),(x+1,11),(x-1,11),(x-2,9)],fill='#171923')
                pen.polygon([(x-1,6),(x,5),(x+1,6),(x+1,9),(x,10),(x-1,9)],fill='#848791')
                pen.line((x-1,6,x,5),fill='#cbc7b8')
                pen.line((x,7,x,9),fill='#282939')
        if i==VENT:
            for y in (9,12):
                pen.rectangle((3,y,12,y+1),fill='#362318')
                pen.line((3,y+2,12,y+2),fill='#ecbd73')
            pen.line((1,8,1,15),fill='#d1a45e')
            for y,r in enumerate(waist):
                pen.line((0,y,15,y),fill='#'+r)
            pen.rectangle((5,2,10,5),fill='#544337')
            pen.rectangle((6,1,9,5),fill='#302421')
            pen.rectangle((5,2,10,4),fill='#211d21')
            pen.line((6,6,9,6),fill='#e3d3b6')
        if i==BOWL:
            # Reserve a half-swath for the single intake below the rim.
            pen.rectangle((8,0,15,7),fill='#694338')
            pen.rectangle((9,0,14,3),fill='#342121')
            pen.rectangle((9,0,14,2),fill='#1f1a20')
            pen.line((9,4,14,4),fill='#926851')
        if i==SOCKET:
            # The perimeter is a real six-sided prism. Both caps share this
            # recessed drive, with a bright top edge and dark lower chamfer.
            pen.rectangle((0,0,15,15),fill='#272934')
            pen.rectangle((1,1,14,14),fill='#636672')
            pen.rectangle((1,1,14,6),fill='#8b8c91')
            pen.line((0,0,15,0),fill='#c9cbd1')
            pen.line((1,1,1,11),fill='#adb1bb')
            pen.line((2,13,13,13),fill='#464853')
            pen.polygon([(4,6),(6,4),(9,4),(11,6),(11,9),(9,11),(6,11),(4,9)],fill='#333441')
            pen.rectangle((5,6,10,9),fill='#191a22')
            pen.line((6,10,9,10),fill='#a5a6a2')
            pen.line((4,7,11,7),fill='#0b0c10',width=2)
        if i==SILVER:
            for x,r in enumerate(['43414b','64626b','888894','a1a2aa','b5b6b5','c8c7c1','eae5d7','eae5d7','cdcac0','a7a6a9','9b999d','86878e','7b7b85','64656d','494953','3d3c49']):
                pen.line((x,0,x,15),fill='#'+r)
            # Lower half is reserved for the waist. Horizontal shading wraps the metal.
            for y,shade in enumerate(waist,8):
                pen.line((0,y,15,y),fill='#'+shade)
        if i==VOID:pen.rectangle((0,0,15,15),fill='#1b1921')
        if i==TALON:
            for y in range(16):
                for x in range(16):
                    delta=(0 if x<4 else 5 if x<12 else 1)+(0 if y<5 else 5 if y<11 else 1)
                    paint=('705344','816550','937561','957a57','938047')[min(4,y//3)]
                    tile.putpixel((x,y),tuple(z+delta for z in bytes.fromhex(paint))+(255,))
        if i==TIP:
            for y in range(16):
                for x in range(16):
                    delta=(9 if x<5 else 2 if x<10 else -3)+(5 if y>9 else 0)
                    paint=('9c853b','ae9539','b8a248','c7ae55')[y//4]
                    tile.putpixel((x,y),tuple(z+delta for z in bytes.fromhex(paint))+(255,))
        im.paste(tile,(16*(i%4),16*(i//4)))
    return im

def uid(label):return str(uuid.uuid5(uuid.NAMESPACE_URL,'rf2_spider/'+label))
def point(x,y,z):return [round(x,5),round(y+Y,5),round(z,5)]
def uv(tile):
    index=tile if isinstance(tile,int) else tile[0]
    u,v=16*(index%4),16*(index//4)
    a,b=(.16,15.84) if isinstance(tile,int) else tile[1:3]
    left,right=tile[3:] if isinstance(tile,tuple) and len(tile)==5 else (.16,15.84)
    return [u+left,v+a,u+right,v+b]

def build():
    elements=[]
    def group(name,children,origin=(0,0,0),yaw=0):
        return dict(name=name,uuid=uid('group/'+name),origin=point(*origin),rotation=[0,yaw,0],children=children)
    def add(g,name,at,size,tile,rotation=(0,0,0),hide=(),**mapping):
        x,y,z=at;w,h,d=size
        f={}
        for side in FACES:
            f[side]=(dict(texture=None,uv=[0]*4) if side in hide else dict(texture=0,uv=uv(mapping.get(side,tile))))
        id=uid(str(len(elements))+'/'+name)
        elements.append(dict(type='cube',uuid=id,name=name,box_uv=False,origin=point(x,y,z),
            rotation=list(rotation),faces=f,**{'from':point(x-w/2,y-h/2,z-d/2),'to':point(x+w/2,y+h/2,z+d/2)}))
        g.append(id)
    def bar(g,name,a,b,width,depth,tile,z=0,**kw):
        x,y=a;u,v=b
        angle=round(math.degrees(math.atan2(v-y,u-x))-90,5)
        while angle<=-180:angle+=360
        add(g,name,((x+u)/2,(y+v)/2,z),(width,math.hypot(u-x,v-y),depth),tile,(0,0,angle),**kw)

    def loft(g,name,rings,swatches,base,cap,origin):
        # Shared ring vertices avoid internal seams. Clockwise from +Z when viewed below.
        total=len(rings[0])
        assert len(swatches)==len(rings)-1 and total%2==0 and all(len(q)==total for q in rings)
        v={};f={}
        def vertex(k,n):return 'v%03x'%(k*total+(n%total))
        def face(keys,material):
            u0,v0,u1,v1=uv(material)
            coords=[[u0,v0],[u0,v1],[u1,v1],[u1,v0]]
            f['f%03x'%len(f)]=dict(vertices=keys,uv=dict(zip(keys,coords)),texture=0)
        for k,ring in enumerate(rings):
            for n,pos in enumerate(ring):
                v[vertex(k,n)]=[round(x-y,5) for x,y in zip(pos,origin)]
                if k:
                    style=swatches[k-1]
                    face([vertex(k,n),vertex(k-1,n),vertex(k-1,n+1),vertex(k,n+1)],style[n] if isinstance(style,list) else style)
        for j in range(1,total-1,2):
            face([vertex(0,k) for k in (0,j+2,j+1,j)],base)
            face([vertex(len(rings)-1,k) for k in (0,j,j+1,j+2)],cap)
        id=uid(str(len(elements))+'/'+name)
        elements.append(dict(type='mesh',uuid=id,name=name,origin=point(*origin),rotation=[0,0,0],vertices=v,faces=f))
        g.append(id)

    def bolt(parent,label,x,y,r,length):
        # The two halves of each cap are mapped separately so both sides
        # show the same drive. The shank spans the full depth of the joint.
        def section(z):
            return [(x+r*math.cos(i*math.pi/3),y+r*math.sin(i*math.pi/3),z) for i in range(6)]
        loft(parent,label,[section(-length/2),section(length/2)],[STEEL],SOCKET,SOCKET,(x,y,0))
        part=elements[-1]
        for i,first,half in ((6,3,0),(7,2,0),(8,0,1),(9,1,1)):
            face=part['faces']['f%03x'%i]
            keys=face['vertices']
            keys=keys[first:]+keys[:first]
            u,v,r1,s=uv((SOCKET,8.01 if half else .16,15.84 if half else 7.99))
            face['uv']=dict(zip(keys,[[u,v],[u,s],[r1,s],[r1,v]]))

    hull=[]
    # Rolled armour and pressure bowl, all panels meet on shared vertices.
    def ring(y,r):
        # Keep the original front profile and eye positions. Fewer divisions
        # on the flanks leave room for the six articulated screw heads.
        angles=(0,22.5,45,67.5,96,124,152,180,208,236,264,292.5,315,337.5)
        return [(r*math.sin(math.radians(a)),y,r*math.cos(math.radians(a))) for a in angles]
    def band(gold):
        return [BAND if j in (2,4,9,11) else gold for j in range(14)]
    collar=[(SILVER,8.2,14.9)]*14
    collar[-1]=(VENT,.2,6.9,.2,7.99)
    collar[0]=(VENT,.2,6.9,8.01,15.8)
    bowl=[(BOWL,.20,7.80,.2,7.8)]*14
    bowl[-1]=(BOWL,.20,7.80,8.2,15.8)
    loft(hull,'Pressure vessel',[
        ring(-4.24,.83),ring(-3.73,2.39),ring(-2.61,3.50),ring(-1.12,4.09),
        ring(.42,3.23),ring(.54,5.09),ring(.74,5.08),ring(1.88,4.12),ring(2.61,2.97),ring(3.02,1.86)],
        [VOID,(BOWL,8.1,15.8),bowl,collar,VOID,VOID,band(GOLD),band(GOLD),band(EDGE)],VOID,GOLD,(0,0,0))
    add(hull,'Service cap',(0,3.20,-.82),(1.36,.70,1.28),OCHRE,hide=('down',),south=VOID,up=STEEL)
    # Lenses sit inside the front bevel, with one dark socket per optic.
    for x,y,z in [(-1.11,1.35,4.42),(1.11,1.35,4.42),(0,2.20,3.61)]:
        add(hull,'Optic bezel',(x,y,z),(1.04,.91,.67),VOID,(-40,0,0),hide=('north',),south=EYE)
    root=[group('Hull',hull)]
    for which,yaw in zip(('R','L','B'),(-28,-152,90)):
        arm=[];boom=[];knee=[];claw=[]
        shaft=(KNEE,.16,3.86)
        add(arm,'Upper drive',(5.20,.13,0),(4.99,.56,1.26),STEEL,hide=('west','east'),south=shaft,north=shaft,up=STEEL)
        add(arm,'Lower drive',(5.20,-.48,0),(4.99,.53,1.11),STEEL,hide=('east','west'),south=shaft,north=shaft)
        bolt(boom,'Shoulder bolt',7.64,-.11,.945,1.92)
        bar(boom,'Strut',(7.58,-.20),(10.05,4.30),1.58,1.63,OCHRE,south=GOLD,north=GOLD,west=(VENT,8.1,15.8),hide=('up','down'))
        bar(boom,'Shock shaft',(8.20,-.35),(11.45,3.92),.49,.62,(SILVER,.16,7.8),hide=('up','down'))
        add(knee,'Rivet guard',(10.66,4.13,0),(3.68,1.30,2.56),STEEL,(0,0,-24),north=KNEE,south=KNEE)
        def boxrow(y,x,w,d):
            return [(x+w*p/2,y,d*q/2) for p,q in ((-1,1),(1,1),(1,-1),(-1,-1))]
        loft(knee,'Flared greave',[boxrow(-.91,11.90,2.74,2.49),boxrow(.95,11.53,1.91,1.98),
            boxrow(3.96,11.23,1.78,1.92)],[(STEEL,7.9,15.8),(STEEL,.2,7.9)],VOID,STEEL,(11.23,3.96,0))
        # Profile widens around the bend and rolls to a narrow, inward-facing blade.
        def bevel(y,x,w):
            d=w*.94
            return [(x+w*p,y,d*q) for p,q in ((-.50,.26),(.13,.50),(.50,.22),(.50,-.22),(.13,-.50),(-.50,-.26))]
        loft(claw,'Sickle',[bevel(-9.72,12.10,.095),bevel(-6.18,13.42,1.36),
            bevel(-3.42,13.41,1.82),bevel(-.32,11.80,1.99)],
            [[TIP,TIP,TIP,TIP,TIP,OCHRE],[(TALON,8.2,15.8)]*5+[OCHRE],[(TALON,.2,8.1)]*5+[OCHRE]],
            TIP,TALON,(11.88,-.30,0))
        # Upper barrel and exposed rod share the claw transform with the pinned return.
        bar(claw,'Ram sleeve',(11.31,-3.35),(10.99,-.26),.59,.73,OCHRE,hide=('up',),down=VOID)
        bar(claw,'Inner piston',(11.54,-5.48),(11.28,-3.05),.47,.57,(SILVER,.16,7.8),hide=('up','down'))
        # Keep both ends of the narrower link buried in their mating parts.
        # The clevis no longer passes through the outside cheek of the blade.
        add(claw,'Return clevis',(12.28,-5.48,0),(1.48,.395,.46),STEEL,hide=('west','east'))
        bolt(claw,'Piston bolt',11.54,-5.48,.415,.81)
        knee.append(group('Claw_'+which,claw,(11.88,-.30,0)))
        boom.append(group('Knee_'+which,knee,(10.66,4.13,0)))
        arm.append(group('Boom_'+which,boom,(7.64,-.11,0)))
        root.append(group('Shoulder_'+which,arm,(0,0,0),yaw))
    tex=atlas()
    tex.save(TEXTURES/'spider_bomb.png')
    props=dict(meta=dict(format_version='4.10',model_format='free',box_uv=False),name='RF2 • Spider Bomb',
        resolution=dict(width=64,height=64),elements=elements,outliner=root,
        textures=[dict(id='0',uuid=uid('shell'),name='spider_bomb.png',internal=True,width=64,height=64,source=encode(tex))])
    write(WORKSHOP/'spider_bomb.bbmodel',props)
    def transform(r,t,s):return dict(rotation=r,translation=t,scale=[s]*3)
    display=dict(gui=transform([18,-13,0],[0,.15,0],1.09),fixed=transform([0,180,0],[0,0,0],.97),
        ground=transform([0,0,0],[0,2.8,0],.64))
    for side in ('right','left'):
        display['firstperson_'+side+'hand']=transform([10,-20,5],[-1.95,4.28,-.38],.59)
        display['thirdperson_'+side+'hand']=transform([59,-11,0],[0,2,.8],.59)
    for key in (KEY,KEY+'_pvp'):
        write(MODELS/(key+'.json'),dict(parent='builtin/entity',gui_light='front',
            textures=dict(particle='rf2_reticles:item/spider_bomb'),display=display))
    n=len(elements);faces=sum(f['texture'] is not None for b in elements for f in b['faces'].values())
    print('Shared spider rig',n,'elements',faces,'faces, one 64x64 atlas')
    if n>80 or faces>420:raise ValueError('Rig exceeds its geometry budget')
if __name__=='__main__':build()
