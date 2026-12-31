"""A small Java-format item model, shared by the inventory, hand and projectile."""
import base64,io,uuid
from PIL import Image,ImageDraw
from field_rig import ROOT,WORKSHOP,write
ASSETS=ROOT/'RF2_Reticles/resources/assets/rf2_reticles'
def distance_case(pieces,tex):
    """Orthographic front of our own case baked to a miniature, plus a real
    8-sided shell and a raised cap. No change to the held or inventory item."""
    import math
    key='satchel_contact_far'
    bitmap=Image.new('RGBA',(128,128))
    size=13.56
    # Sample only visible south faces, using the source cube/UV geometry. The
    # UV for south increases with local X, V decreases with local Y.
    for y in range(64):
        for x in range(64):
            u=8+size*((x+.5)/64-.5)
            v=8+size*(.5-(y+.5)/64)
            if abs(u-8)+abs(v-8)>size/math.sqrt(2):continue
            bitmap.putpixel((64+x,y),(38,31,39,255))
            high=-1
            col=(88,33,47,255)
            for piece in pieces:
                face=piece['faces'].get('south')
                if face is None or piece['to'][2]<high:continue
                r=piece.get('rotation')
                pu,pv=u,v
                if r:
                    a=math.radians(-r['angle'])
                    ox,oy,_=r['origin']
                    pu=ox+(u-ox)*math.cos(a)-(v-oy)*math.sin(a)
                    pv=oy+(u-ox)*math.sin(a)+(v-oy)*math.cos(a)
                x0,y0,_=piece['from'];x1,y1,z1=piece['to']
                if x0<=pu<=x1 and y0<=pv<=y1:
                    s,t,h,k=face['uv']
                    col=tex.getpixel((int(4*(s+(h-s)*(pu-x0)/(x1-x0))),
                                      int(4*(t+(k-t)*(y1-pv)/(y1-y0)))))
                    high=z1
            bitmap.putpixel((x,y),col)
    paint=ImageDraw.Draw(bitmap)
    for a,b,c in [(64,66,'#852e40'),(67,72,'#6b2533'),(73,76,'#541f2d'),(77,79,'#29212a')]:
        paint.rectangle((0,a,63,b),fill=c)
    paint.rectangle((0,84,23,95),fill='#665673')
    # Pressed arrow comes from the cap's generated stamp, not a second design.
    for y in range(16):
        for x in range(16):bitmap.putpixel((64+x,64+y),tex.getpixel((32+x,48+y)))
    elements=[]
    def add(fr,to,faces,angle=0):
        e={'from':fr,'to':to,'faces':{k:dict(texture='#0',uv=uv) for k,uv in faces.items()}}
        if angle:e['rotation']=dict(axis='z',angle=angle,origin=[8,8,8])
        elements.append(e)
    for i,angle in enumerate([0,0,45,-45]):
        w,h=size*.41422,size
        if i==1:w,h=h,w
        dirs=('east','west') if i==1 else ('up','down')
        add([round(8-w/2,4),round(8-h/2,4),6.555],
            [round(8+w/2,4),round(8+h/2,4),9.52],
            {d:[.028,8.03,7.97,9.97] for d in dirs},angle)
    add([1.22,1.22,6.555],[14.78,14.78,9.52],
        {'south':[.01,.01,7.99,7.99],'north':[8.01,.01,15.99,7.99]})
    cap={d:[.04,10.54,2.96,11.96] for d in ('east','west','up','down')}
    cap['south']=[8.008,8.008,9.992,9.992]
    add([5.6345,5.6965,9.52],[9.1455,9.6835,10.246],cap)
    assert sum(len(p['faces']) for p in elements)==15
    bitmap.save(ASSETS/f'textures/item/{key}.png',optimize=True)
    write(ASSETS/f'models/item/{key}.json',dict(textures={'0':'rf2_reticles:item/'+key,'particle':'#0'},elements=elements))

def build(detail=False,contact=False):
    key='satchel_contact' if contact else 'satchel'
    if contact:detail=True
    for p in ['lang','textures/item','models/item']:(ASSETS/p).mkdir(exist_ok=True,parents=True)
    tex=Image.new('RGBA',(64,64))
    names=['body','shadow','iron','paint','light','mint','dark','brass','screen','tip','wine','nickel','green']
    palette=[(87,32,46),(26,20,27),(69,71,84),(116,41,52),(200,70,68),(145,228,111),
             (34,39,46),(186,137,82),(27,64,48),(241,250,157),(53,29,40),(152,152,144),(65,140,77)]
    pix=ImageDraw.Draw(tex)
    for i,col in enumerate(palette):
        for x in range(16):
            for y in range(16):
                light=13 if y==0 or x==0 else -19 if y==15 or x==15 else 0
                if i in (2,3,4,11) and (x+y*2)%19==0:light+=8
                pix.point((i%4*16+x,i//4*16+y),fill=tuple(max(0,min(255,c+light)) for c in col))
    if contact:
        # Local, embossed pressure cap. Keep all three factory cells and the red casting.
        names.extend(['die','stamp','rim'])
        for base,dark,light in [(16,'#201b28','#57435c'),(32,'#271e30','#7a608b'),(48,'#594762','#a388a5')]:
            pix.rectangle((base,48,base+15,63),fill=dark)
            pix.line((base,62,base,48,base+15,48),fill=light)
            pix.line((base+1,63,base+15,63,base+15,49),fill='#131322')
        pix.polygon([(38,50),(41,50),(41,54),(44,52),(45,54),(40,59),(39,59),
                     (34,54),(35,52),(38,54)],fill='#d49dff')
        pix.line((38,50,41,50),fill='#ffdfff')
        pix.rectangle((35,60,44,61),fill='#c48aee')
    tex.save(ASSETS/f'textures/item/{key}.png')
    pieces=[]; edit=[]
    def uid(name):return str(uuid.uuid5(uuid.NAMESPACE_URL,'rf2_'+key+'/'+name))
    def tile(name):
        i=names.index(name)
        u,v=4*(i%4),4*(i//4)
        return [u+.03,v+.03,u+3.97,v+3.97]
    def block(label,x,y,z,w,h,d,mat,angle=0,mask=(),front=None):
        fr=[round(c-a/2,4) for c,a in zip([x,y,z],[w,h,d])]
        to=[round(c+a/2,4) for c,a in zip([x,y,z],[w,h,d])]
        f={side:dict(texture='#0',uv=tile(mat)) for side in ('north','south','east','west','up','down') if side not in mask}
        if front:f['south']['uv']=tile(front)
        e={'from':fr,'to':to,'faces':f}
        if angle:e['rotation']={'origin':[x,y,z],'axis':'z','angle':angle}
        pieces.append(e)
        elem=dict(type='cube',uuid=uid(str(len(edit))),name=label,box_uv=False,origin=[x,y,z],
                  rotation=[0,0,angle],**{'from':fr,'to':to},faces={})
        for side in ('north','south','east','west','up','down'):
            elem['faces'][side]=dict(uv=f[side]['uv'],texture=0) if side in f else dict(uv=[0,0,0,0],texture=None)
        edit.append(elem)
    def ring(label,size,z,d,col,back=False):
        # Four bars form the flats. Reduce the thickness at each angle to prevent coplanar caps.
        for i,angle in enumerate([0,0,45,-45]):
            a,b=size*.41422,size
            if i==1:a,b=b,a
            # The smaller rear pad is covered by the casing above it.
            mask={'north'} if back else set()
            if detail and label=='Rear pad':mask.add('south')
            block(label,8,8,z,a,b,d-i*.023,col,angle,mask)
    ring('Rear pad',12.4,7.15,1.19,'dark')
    ring('Octagonal case',13.56,8.15,1.52,'body')
    ring('Painted rim',12.8,8.93,.64,'paint',True)
    ring('Inset plate',12.14 if detail else 11.67,9.23,.31,'shadow',True)
    def panel(label,x,y,z,w,h,d,mat):
        block(label,x,y,z,w,h,d,mat,mask=('north',))
    panel('Timer recess',7.58,7.65,9.45,4.9,5.41,.31,'wine')
    if contact:
        panel('Seat',7.39,7.69,9.695,4.27,4.89,.28,'die')
        panel('Switch rim',7.39,7.69,9.921,3.674,4.634,.254,'rim')
        panel('Switch shoulders',7.39,7.69,9.921,4.007,4.183,.246,'rim')
        block('Depressible cap',7.39,7.69,10.118,3.511,3.987,.256,'die',mask=('north',),front='stamp')
    else:panel('Timer cover',7.3,7.72,9.73,3.51,3.93,.35,'paint')
    for x in [10.45,12.14]:
        panel('Vertical cell',x,7.51,9.54,1.36,5.24,.46,'screen')
        panel('Status bar',x,7.51,9.826,.8,4.4,.17,'mint')
    panel('Top cell',7.04,11.85,9.55,5.85,1.64,.49,'screen')
    panel('Top indicator',7.04,11.85,9.86,5.22,.91,.19,'mint')
    for i in range(4):
        panel('Slot',3.37,6.19+i*.89,9.45,2.16,.42,.36,'body')
    if detail:
        panel('Lamp core',7.041,11.934,9.985,4.553,.389,.087,'tip')
        if not contact:
            for x in (5.814,8.807):panel('Switch rail',x,7.665,10.014,.264,3.42,.215,'wine')
            for i in range(3):panel('Switch groove',6.673+i*.578,7.618,10.143,.289,.834,.106,'paint')
            panel('Arming slider',7.26,7.78,9.987,2.88,2.50,.24,'body')
            panel('Latch',7.25,8.11,10.16,2.32,.65,.16,'light')
            panel('Safety stripe',7.28,6.88,10.164,2.03,.21,.121,'brass')
        for x in (6,9.75):
            panel('Rivet',x,3.51,9.43,.53,.53,.31,'nickel')
        for i in range(3):
            panel('Base strip',6.39+1.21*i,4.54,9.47,1.05,.35,.23,'iron')
        for x in [10.45,12.14]:
            panel('Lamp core',x,7.71,9.956,.37,3.37,.102,'tip')
    display={}
    def view(key,rot,offset,scale):
        display[key]=dict(rotation=rot,translation=offset,scale=[scale]*3)
    view('gui',[-16,20,18],[0,0,0],1.01)
    view('ground',[90,0,0],[0,1,0],.56)
    view('fixed',[0,180,0],[0,0,0],.88)
    for hand in ['righthand','lefthand']:
        view('thirdperson_'+hand,[60,-20,0],[0,2,.5],.53)
        if detail:view('firstperson_'+hand,[-13,-19,6],[-1.68,4.03,-.42],.578)
        else:view('firstperson_'+hand,[-9,-26,12],[2.3,1,1.7],.72)
    write(ASSETS/f'models/item/{key}.json',dict(textures={'0':'rf2_reticles:item/'+key,'particle':'#0'},
          elements=pieces,gui_light='front',display=display))
    mem=io.BytesIO();tex.save(mem,format='PNG')
    write(WORKSHOP/f'{key}.bbmodel',dict(meta=dict(format_version='4.10',model_format='java_block',box_uv=False),
        name='Contact Satchel' if contact else 'Satchel',resolution=dict(width=16,height=16),elements=edit,outliner=[e['uuid'] for e in edit],display=display,
        textures=[dict(id='0',uuid=uid('case'),name=key+'.png',internal=True,width=64,height=64,
                       source='data:image/png;base64,'+base64.b64encode(mem.getvalue()).decode())]))
    if contact:distance_case(pieces,tex)
    # Captions for every item live in field_throwables.localize().
    print(len(pieces),'vanilla cubes')
if __name__=='__main__':
    import sys
    build('--detail' in sys.argv,'--contact' in sys.argv)

