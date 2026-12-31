"""RF2 refit station. Author a shared 1024 atlas, two CRT states, and a hand tool.
The existing 299-cube station is the input. Re-running replaces only our groups
and the previously blank tile strip. No second workstation mesh or texture."""
import base64
import copy
import io
import json
import math
from pathlib import Path
import uuid
from PIL import Image, ImageDraw
from field_workshop import write

ROOT=Path(__file__).resolve().parents[1]
PACK=ROOT/'RF2_Armory/assets/rf2'
MOD=ROOT/'RF2_Reticles/resources/assets/rf2_reticles'
NORMAL='rf2_terminal_illuminated'
KIT='rf2_refit'
ACTIVE='rf2_refit_crt_illuminated'
SCREEN=(4,500,144,84)
SIDES=('north','south','east','west','up','down')

def crest(d,x,y,col,shine,hole):
    # Open jaw at the top right, closed socket at the heel.
    def poly(pts,c):
        d.polygon([(a+x,b+y) for a,b in pts],fill=c)
    poly([(8,2),(10,0),(13,0),(10,3),(10,5),(12,7),(14,7),(17,4),
          (17,7),(15,9),(11,10),(6,15),(6,16),(5,17),(1,17),(0,16),
          (0,13),(2,11),(3,11),(8,6)],col)
    poly([(8,2),(10,0),(13,0),(9,4),(9,6),(3,12),(1,12),(8,5)],shine)
    d.rectangle((x+2,y+13,x+4,y+15),fill=hole)
    d.line((x+8,y+9,x+5,y+12),fill=shine)

def icon():
    tile=Image.new('RGBA',(32,32))
    d=ImageDraw.Draw(tile)
    ink='#121722'
    # Four protected corners with copper side contacts, sturdy graphite carrier.
    def octagon(a,b,c,e,r,fill):
        d.polygon([(a+r,b),(c-r,b),(c,b+r),(c,e-r),(c-r,e),(a+r,e),(a,e-r),(a,b+r)],fill)
    octagon(1,1,30,30,6,ink)
    octagon(2,2,29,29,6,'#454d5c')
    octagon(2,2,28,27,6,'#869ba0')
    octagon(3,3,27,26,5,'#2d3845')
    d.line((7,2,23,2),'#d6e2de')
    for x in (0,28):
        for y in (8,14,20):
            d.rectangle((x,y,x+3,y+4),ink)
            d.rectangle((x+1,y+1,x+2,y+3),'#d4752d')
            d.line((x+1,y+1,x+2,y+1),'#ffe586')
    octagon(4,4,27,27,5,'#864321')
    octagon(4,4,27,25,5,'#e58c2b')
    d.line((9,4,22,4),'#ffdf88')
    octagon(5,5,26,25,5,ink)
    octagon(6,6,25,24,5,'#0d2c32')
    d.line((8,9,10,7,14,7),'#247070')
    d.line((17,23,21,23,24,20),'#226061')
    crest(d,7,7,'#52efcf','#c9ffef','#112632')
    for x in (8,21):
        d.line((x,28,x+2,28),'#c0ccc6')
    d.line((13,28,18,28),'#182332')
    d.line((14,28,17,28),'#ffb246')
    tile.save(MOD/'textures/item/refit_core.png',optimize=True)
    write(MOD/'models/item/refit_core.json',{'parent':'minecraft:item/generated',
                                              'textures':{'layer0':'rf2_reticles:item/refit_core'}})

# Five by seven CRT lettering. Keep the large state glyphs readable at game scale.
CHARS={
 'R':(30,17,17,30,20,18,17),'F':(31,16,16,30,16,16,16),'2':(30,1,1,14,16,16,31),
 'E':(31,16,16,30,16,16,31),'I':(31,4,4,4,4,4,31),'T':(31,4,4,4,4,4,4),
 'C':(15,16,16,16,16,16,15),'O':(14,17,17,17,17,17,14),'N':(17,25,25,21,19,19,17),
 'L':(16,16,16,16,16,16,31),'M':(17,27,21,17,17,17,17),'A':(14,17,17,31,17,17,17),
 '0':(14,17,19,21,25,17,14),'1':(4,12,4,4,4,4,14),'/':(1,1,2,4,8,16,16)
}

def crt():
    img=Image.new('RGBA',(144,84),'#0a242c')
    d=ImageDraw.Draw(img)
    aqua='#88f6f1';cyan='#4cceca';gold='#ffbc55';ice='#e4fff2';shade='#275759'
    def word(x,y,s,ink):
        for c in s:
            if c!=' ':
                for j,row in enumerate(CHARS[c]):
                    for i in range(5):
                        if row & (16>>i):d.point((x+i,y+j),ink)
            x+=7
    for x in range(7,141,9):d.line((x,15,x,68),'#12363d')
    for y in range(17,69,8):d.line((4,y,139,y),'#12363d')
    d.rectangle((0,0,143,12),'#713f1e')
    d.line((0,12,143,12),'#be7331')
    word(5,3,'RF2 / REFIT','#ffe9ac')
    word(112,3,'02',gold)
    for x in (129,133,137):d.rectangle((x,4,x+1,8),gold)
    # Center bus and two independent sockets. They are capabilities, not counters.
    for y in (29,55):
        d.line((52,42,62,42,72,y,80,y),shade,4)
        d.line((52,42,62,42,72,y,80,y),gold,2)
        d.rectangle((76,y-1,79,y+1),ice)
        d.rectangle((80,y-10,137,y+10),'#103a42',outline='#386e71')
        d.line((81,y-9,81,y+9),cyan)
        d.line((107,y-7,107,y+7),shade)
        d.rectangle((134,y-4,135,y+4),gold)
    for x in (8,49):
        for y in (27,33,39,45,51,57):
            d.rectangle((x,y,x+6,y+2),gold)
    for x in (14,21,28,35,42,49):
        d.rectangle((x,20,x+2,24),cyan)
        d.rectangle((x,60,x+2,64),cyan)
    d.rectangle((12,23,51,61),'#123a40',outline=aqua,width=2)
    d.rectangle((16,27,47,57),'#082730',outline='#216265')
    mark=Image.new('RGBA',(18,18))
    crest(ImageDraw.Draw(mark),0,0,cyan,ice,'#0c2938')
    img.alpha_composite(mark.resize((26,26),Image.Resampling.NEAREST),(19,29))
    for x in (86,94):d.line((x,24,x+5,29,x,34),aqua,3)
    word(112,26,'TMR',ice)
    d.line((85,51,94,60,100,54,104,54),aqua,2)
    d.polygon([(94,56),(98,60),(94,64),(90,60)],gold)
    word(112,52,'ARC',ice)
    d.rectangle((0,71,143,83),'#113944')
    word(5,74,'CORE',aqua)
    for x in range(39,88,5):d.rectangle((x,75,x+2,79),cyan)
    word(98,74,'ONLINE',gold)
    return img

def uid(s):
    return str(uuid.uuid5(uuid.NAMESPACE_URL,'rf2/station/refit/'+s))

def wrench(atlas):
    # The gap between the loose shells and rifle magazine is only 5.4 units.
    # Thirteen solid segments, 6.8 units across, against the mat. Only the open
    # jaw and the through-hole in the ring are silhouette geometry.
    pen=ImageDraw.Draw(atlas)
    paint={
        'top':(154,504,13,7,'#b7c7cb','#e0ebed','#78939e'),
        'edge':(154,515,10,4,'#657b88','#a0b2b5','#374555'),
        'shank':(154,524,42,9,'#aabec3','#f1f6ed','#637987'),
        'bevel':(171,504,8,6,'#90a6b0','#c4d4d5','#607380'),
        'grip':(154,539,36,5,'#384452','#778c98','#252f3a')
    }
    for k,(x,y,w,h,base,hi,dark) in paint.items():
        pen.rectangle((x,y,x+w-1,y+h-1),base)
        pen.line((x,y,x+w-1,y),hi)
        pen.line((x,y+h-1,x+w-1,y+h-1),dark)
        if k=='shank':
            pen.rectangle((x+4,y+1,x+w-5,y+h-2),'#455260')
            pen.rectangle((x+5,y+2,x+w-6,y+5),'#27303a')
            pen.rectangle((x+8,y+2,x+w-7,y+5),'#e28326')
            pen.line((x+8,y+2,x+w-7,y+2),'#ffd87a')
            for dx in (12,16,20):pen.line((x+dx,y+5,x+dx+2,y+2),'#582d16',2)
        if k=='grip':
            pen.rectangle((x+6,y+1,x+29,y+3),'#c87723')
            for dx in (9,13,17):pen.line((x+dx,y+3,x+dx+1,y+1),'#4b2d22')
    def uv(k):
        x,y,w,h,*_=paint[k]
        return dict(uv=[x,y],uv_size=[w,h])
    out=[]
    def piece(label,a,b,l,r,h=.34,top='top',lift=0,turn=0):
        # Transform each center into the common tool frame. This keeps the
        # shoulders sloped without splitting the silhouette into pixel slices.
        z=-3.49;x=11.83;ang=math.radians(61)
        u=(a+b)/2;v=(l+r)/2
        px=round(x+u*math.cos(ang)-v*math.sin(ang),5)
        pz=round(z+u*math.sin(ang)+v*math.cos(ang),5)
        tex={s:uv(top if s=='up' else 'grip' if top=='shank' and s in ('north','south') else 'edge') for s in SIDES}
        cube=dict(origin=[round(px-(b-a)/2,5),round(14.883+lift,5),round(pz-(r-l)/2,5)],
                  size=[round(b-a,5),h,round(r-l,5)],uv=tex,pivot=[px,15.06,pz],rotation=[0,-61-turn,0])
        out.append((label,cube))
    piece('Insulated shank',-2.08,2,-.38,.38,.36,'shank',.014)
    # A six-sided socket. Alternate the top height by a hundredth of one
    # model unit to prevent z-fighting where the steel facets meet.
    for i in range(6):
        angle=i*60
        x=-2.59+.59*math.cos(math.radians(angle))
        z=.59*math.sin(math.radians(angle))
        piece('Box end '+str(i+1),x-.165,x+.165,z-.431,z+.431,.393+(i%2)*.012,
              'bevel' if i in (0,3) else 'top',.003*(i%2),angle)
    piece('Jaw neck',1.93,2.41,-.65,.65,.40,'bevel')
    for sign in (-1,1):
        x=2.22;z=sign*.58
        piece(('Outer' if sign<0 else 'Inner')+' taper',x-.45,x+.45,z-.21,z+.21,.415,'top',.005,sign*37)
    piece('Open end seat',2.29,2.57,-.89,.89,.411)
    piece('Short jaw',2.48,3.24,-.98,-.49,.43,'top',.011)
    piece('Long jaw',2.48,3.48,.49,.98,.43,'top',.011)
    return out

def editor_cube(label,c):
    x,y,z=c['origin'];w,h,d=c['size'];px,py,pz=c['pivot'];rx,ry,rz=c['rotation']
    faces={}
    for k,f in c['uv'].items():
        u,v=f['uv']; a,b=f['uv_size']
        faces[k]=dict(uv=[u+a,v+b,u,v] if k in ('up','down') else [u,v,u+a,v+b],texture=0)
    return dict(name=label,uuid=uid('part/'+label),type='cube',box_uv=False,origin=[-px,py,pz],
                rotation=[-rx,-ry,rz],faces=faces,**{'from':[-x-w,y,z],'to':[-x,y+h,z+d]})

def build():
    icon()
    mesh=PACK/'geo_models/block/armory.json'
    picture=PACK/'textures/shared/armory.png'
    source=ROOT/'RF2_Workshop/armory.bbmodel'
    game=json.loads(mesh.read_text('utf8'));bb=json.loads(source.read_text('utf8'))
    bones=game['minecraft:geometry'][0]['bones']
    items=bb['outliner'][0]['children']
    # Preserve all original UUIDs and rig handles, including the original screen.
    if any(b['name']==NORMAL for b in bones):
        crt_mesh=next(b for b in bones if b['name']==NORMAL)['cubes'][0]
        crt_handle=next(b for b in items if b['name']==NORMAL)['children'][0]
    else:
        crt_mesh=next(b for b in bones if b['name']=='controls_illuminated')['cubes'].pop(0)
        crt_handle=next(b for b in items if b['name']=='controls_illuminated')['children'].pop(0)
    assert next(e for e in bb['elements'] if e['uuid']==crt_handle)['name']=='CRT'
    assert crt_mesh['uv']['north']==dict(uv=[101,2],uv_size=[144,84])
    old_ids=set()
    def collect(g):
        if isinstance(g,str):old_ids.add(g)
        else:
            for c in g['children']:collect(c)
    for item in items:
        if item['name']==KIT:collect(item)
    bb['elements'][:]=[q for q in bb['elements'] if q['uuid'] not in old_ids]
    for table in [bones,items]:
        table[:]=[b for b in table if b['name'] not in (NORMAL,KIT,ACTIVE)]
    assert len(bb['elements'])==299
    for b in bones:
        for cube in b.get('cubes',[]):
            for face in cube['uv'].values():
                assert face['uv'][1]+max(0,face['uv_size'][1])<498
    atlas=Image.open(picture).convert('RGBA')
    assert atlas.size==(1024,1024)
    atlas.paste((0,0,0,0),(0,496,204,590))
    x,y,w,h=SCREEN
    atlas.paste(crt(),(x,y))
    tool=wrench(atlas)
    screen=copy.deepcopy(crt_mesh)
    screen['uv']['north']=dict(uv=[x,y],uv_size=[w,h])
    def bone(name,parent,pieces,listing,visible=True):
        ids=[]
        for key,cube in pieces:
            if name==NORMAL:ids.append(crt_handle)
            else:
                e=editor_cube(key,cube)
                bb['elements'].append(e);ids.append(e['uuid'])
        bones.append(dict(name=name,pivot=[0,0,0],parent=parent,cubes=[v for k,v in pieces]))
        listing.append(dict(name=name,uuid=uid(name),origin=[0,0,0],rotation=[0,0,0],
                            children=ids,isOpen=False,visibility=visible))
        return ids
    bone(NORMAL,'bench',[('CRT',crt_mesh)],items)
    group=bone(KIT,'bench',tool,items,False)
    bone(ACTIVE,KIT,[('Refit terminal',screen)],group)
    buf=io.BytesIO();atlas.save(buf,format='PNG',optimize=True)
    picture.write_bytes(buf.getvalue())
    bb['textures'][0]['source']='data:image/png;base64,'+base64.b64encode(buf.getvalue()).decode()
    write(mesh,game);write(source,bb)
if __name__=='__main__':build()
