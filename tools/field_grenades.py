"""Three original Java item meshes from the supplied playthrough.
The pin is one shared mesh. Only the two submodels move in first person.
No frame copies are embedded in the item or the flight renderer.
"""
import base64,io,math,uuid
from pathlib import Path
from PIL import Image,ImageDraw
from field_rig import ROOT,WORKSHOP,write,read
A=ROOT/'RF2_Reticles/resources/assets/rf2_reticles'
MODELS=A/'models/item'
TEXTURES=A/'textures/item'
KEYS=('frag_grenade','fire_grenade','shock_grenade')
NAMES=(('破片手雷','Frag Grenade'),('燃烧手雷','Incendiary Grenade'),('电击手雷','Shock Grenade'))
FACES=('north','south','east','west','up','down')
PIGMENTS=[
    ('56633a','353f28','7c8e50','c4de74','f6d571','b3be82'),
    ('9f3724','57251e','dd5731','ff902c','ffdb84','ffa470'),
    ('254675','152643','3269ad','39d6fb','bbfaff','75baff')]
def rgb(s):return tuple(bytes.fromhex(s))
def vary(c,x):return tuple(max(0,min(255,p+x)) for p in c)
def encode(im):
    b=io.BytesIO();im.save(b,'PNG')
    return 'data:image/png;base64,'+base64.b64encode(b.getvalue()).decode()
def atlas(which):
    base,low,side,accent,hot,label=map(rgb,PIGMENTS[which])
    colors=[base,low,side,accent,hot,label,rgb('343d42'),rgb('151d24'),
            rgb('868b86'),rgb('555e64'),rgb('abb1ad'),rgb('a88552'),base,base,low,side]
    im=Image.new('RGBA',(64,64))
    for i,col in enumerate(colors):
        for y in range(16):
            for x in range(16):
                diff=[15,7,3,1,0,1,0,0,-1,-2,-3,-3,-4,-7,-12,-23][y]
                diff+=9 if x==0 else -13 if x==15 else (-4,0,0,0,0,4)[(x*11+y*7+x*y)%6]
                im.putpixel((16*(i%4)+x,16*(i//4)+y),(*vary(col,diff),255))
    d=ImageDraw.Draw(im)
    # Wraparound plates use texture grooves, not individual voxel tiles.
    for n in [0,1,2,3]:
        x=n*16
        for col in (0,15):
            d.line((x+col,48,x+col,63),fill=vary(low,-7))
        d.line((x+1,49,x+1,61),fill=vary(side,-8))
        if which==0:
            for k in (7,):
                d.line((x+k,48,x+k,63),fill=low)
                d.line((x+k+1,48,x+k+1,62),fill=vary(base,14))
            for k in (7,):
                d.line((x,48+k,x+15,48+k),fill=low)
                d.line((x+1,49+k,x+14,49+k),fill=side)
        if which==1:
            for a in [2,6,10]:
                d.polygon([(x+a,62),(x+a+2,59),(x+a+4,59),(x+a+2,62)],fill=hot)
            d.line((x+1,49,x+14,49),fill=accent)
        if which==2:
            for k in (2,4,6,8,10,12):
                d.line((x+k,50,x+k,61),fill=low)
            for k in (50,51,60):
                d.line((x+1,k,x+14,k),fill=accent if k!=51 else side)
    # Marking on the forward facet remains distinct even in monochrome.
    glyphs=[
        ['01000010','00100100','10011001','00111100','00111100','10011001','00100100','01000010'],
        ['00010000','00011000','01011100','01111101','11101111','11000111','11010110','01111100'],
        ['00001110','00011100','00111000','01111110','00011100','00111000','00110000','01100000']]
    d.rounded_rectangle((18,50,29,61),radius=2,fill=low,outline=vary(side,-3))
    for v,row in enumerate(glyphs[which]):
        for u,c in enumerate(row):
            if c=='1':d.point((20+u,52+v),fill=hot if (u+v)%5==0 else label)
    im.save(TEXTURES/(KEYS[which]+'.png'))
    return im
def tile(i):
    u,v=i%4*4,i//4*4
    return [u+.035,v+.035,u+3.965,v+3.965]
def uid(key):return str(uuid.uuid5(uuid.NAMESPACE_URL,'armory/rf2/v4/'+key))
class Mesh:
    def __init__(self,key):
        self.key=key;self.parts=[];self.edit=[]
    def box(self,label,c,size,mat,rot=0,axis='y',skip=(),forward=None):
        x,y,z=c
        lo=[round(a-b*.5,5) for a,b in zip(c,size)]
        hi=[round(a+b*.5,5) for a,b in zip(c,size)]
        el={'from':lo,'to':hi,'faces':{}}
        if rot:el['rotation']=dict(angle=rot,axis=axis,origin=c)
        ed=dict(name=label,type='cube',uuid=uid(self.key+str(len(self.parts))),box_uv=False,origin=c,
                rotation=[rot if j==axis else 0 for j in 'xyz'])
        ed.update({'from':lo,'to':hi,'faces':{}})
        for name in FACES:
            if name in skip:
                ed['faces'][name]=dict(uv=[0]*4,texture=None)
                continue
            tex=forward if forward!=None and name in ('north','south') else mat
            uv=tile(tex) if self.key!='pull_pin' else [1,1,15,15]
            el['faces'][name]=dict(texture='#0',uv=uv)
            ed['faces'][name]=dict(texture=int(self.key=='pull_pin'),uv=uv)
        self.parts.append(el);self.edit.append(ed)
    def oct(self,name,y,h,w,mat,*,cap=(),front=None):
        # Four overlapping long solids make eight facets. Only their two
        # outward ends and genuinely visible horizontal caps are emitted.
        for i,theta in enumerate([0,45,-45,90]):
            a=w*.414216
            size=[a,h-i*.013,w] if theta!=90 else [w,h-i*.013,a]
            side=['east','west'] if theta!=90 else ['north','south']
            self.box(name,(8,y,8),size,mat,theta if theta!=90 else 0,
                     skip=(*side,*cap),forward=front if i==0 else None)
    def export(self):
        key=self.key
        texture='rf2_reticles:item/'+key
        write(MODELS/(key+('' if key=='pull_pin' else '_body')+'.json'),
              dict(textures={'0':texture,'particle':'#0'},elements=self.parts,gui_light='front'))
def pin():
    m=Mesh('pull_pin')
    im=Image.new('RGBA',(16,16))
    for y in range(16):
        for x in range(16):
            value=[151,194,229,215,211,207,202,186,177,152,148,142,128,116,95,84][y]
            im.putpixel((x,y),(value+2,value+1,value-7,255))
    im.save(TEXTURES/'pull_pin.png')
    m.box('Pin',(10.65,12.55,8.88),(3.55,.365,.36),0,skip=('west',))
    for i in range(8):
        theta=45*i
        r=theta*math.pi/180
        ang=(theta+45)%180-45
        w,h=.365,1.07
        if ang==90:w,h=h,w;ang=0
        if ang==135:ang=-45
        if ang not in (-45,0,45):raise ValueError(ang)
        c=(round(13.48+1.19*math.cos(r),5),round(12.55+1.19*math.sin(r),5),8.88)
        m.box('Pull ring',c,(w,h,.385+(i%2)*.026),0,ang,'z')
    m.export()
    return m,im
def body(i,detail):
    m=Mesh(KEYS[i])
    # Broad equator and two stepped shoulders preserve the round low silhouette.
    m.oct('Foot',2.57,1.42,6.1,1,cap=('up',))
    m.oct('Lower bevel',3.75,1.51,8.28,0,cap=('up',))
    m.oct('Casing',6.9,5.01,9.45,12,front=13 if detail else 12)
    m.oct('Shoulder',9.96,1.67,8.21,2,cap=('down',))
    m.oct('Upper bevel',11.07,1.18,6.06,0,cap=('down',))
    if detail:
        m.oct('Identification band',9.29,.565,9.56,3,cap=('down',))
        if i!=0:m.oct('Bottom band',4.62,.38,9.55,3,cap=('up','down'))
    b=m.box
    b('Collar',(8,11.78,8),(4.79,.84,4.2),7,skip=('down',))
    b('Cap',(8,12.48,8),(4.02,1.52,3.52),6,skip=('down',))
    b('Lever',(7.67,13.55,8),(5.89,.75,2.14),9,skip=('west',))
    b('Lever heel',(4.39,12.47,8),(1.03,3.03,2.15),9,-45,'z')
    b('Safety lever',(2.69,9.18,8),(.78,5.50,1.86),9,-22.5,'z')
    if detail:
        b('Hinge',(9.53,13.24,8),(.87,.91,3.81),8)
        b('Spring',(7.63,12.63,9.81),(1.06,.55,.33),11,skip=('north',))
        b('Identification tab',(7.4,13.956,8),(2.26,.16,1.67),5,skip=('down',))
        if i==2:
            b('Charge window',(8,11.81,10.136),(2.95,.39,.18),4,skip=('north',))
    return m
def build(detail=True):
    for f in MODELS,TEXTURES,A/'lang':f.mkdir(exist_ok=True,parents=True)
    ring,pic=pin()
    for i,key in enumerate(KEYS):
        im=atlas(i)
        m=body(i,detail);m.export()
        display={}
        def view(key,rot,pos,scale):
            display[key]=dict(rotation=rot,translation=pos,scale=[scale]*3)
        view('gui',[-9,16,12],[0,0,0],1.09)
        view('ground',[0,0,-10],[0,1,0],.52)
        view('fixed',[0,180,0],[0,0,0],.89)
        for hand in ['righthand','lefthand']:
            view('thirdperson_'+hand,[68,-12,4],[0,2,.7],.5)
            view('firstperson_'+hand,[-8,13,-12],[-1.3,3.65,-.8],.588)
        model=dict(loader='forge:composite',textures=dict(particle='rf2_reticles:item/'+key),display=display,
                   gui_light='front',children=dict(shell=dict(parent='rf2_reticles:item/'+key+'_body'),
                   pin=dict(parent='rf2_reticles:item/pull_pin')),item_render_order=['shell','pin'])
        write(MODELS/(key+'.json'),model)
        groups=[dict(name=n,origin=[8,8,8] if j==0 else [13.48,12.55,8.88],uuid=uid(key+n),children=[b['uuid'] for b in mesh.edit]) for j,(n,mesh) in enumerate([('Casing',m),('Pull ring',ring)])]
        textures=[dict(id=str(j),uuid=uid(k+'/tex'),name=k+'.png',internal=True,width=img.width,height=img.height,source=encode(img)) for j,(k,img) in enumerate([(key,im),('pull_pin',pic)])]
        bb=dict(meta=dict(format_version='4.10',model_format='java_block',box_uv=False),name=NAMES[i][1],
           resolution=dict(width=16,height=16),elements=m.edit+ring.edit,outliner=groups,display=display,textures=textures)
        assert len(bb['elements'])<=48
        write(WORKSHOP/(key+'.bbmodel'),bb)
        print(key,len(m.parts),'body +',len(ring.parts),'pin,',sum(len(el['faces']) for el in m.parts+ring.parts),'faces')
if __name__=='__main__':build()

