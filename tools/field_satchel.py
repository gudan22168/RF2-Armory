"""A small Java-format item model, shared by the inventory, hand and projectile."""
import base64,io,uuid
from PIL import Image,ImageDraw
from field_rig import ROOT,WORKSHOP,write
ASSETS=ROOT/'RF2_Reticles/resources/assets/rf2_reticles'
def build(detail=False):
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
    tex.save(ASSETS/'textures/item/satchel.png')
    pieces=[]; edit=[]
    def uid(name):return str(uuid.uuid5(uuid.NAMESPACE_URL,'rf2_satchel/'+name))
    def tile(name):
        i=names.index(name)
        u,v=4*(i%4),4*(i//4)
        return [u+.03,v+.03,u+3.97,v+3.97]
    def block(label,x,y,z,w,h,d,mat,angle=0,mask=()):
        fr=[round(c-a/2,4) for c,a in zip([x,y,z],[w,h,d])]
        to=[round(c+a/2,4) for c,a in zip([x,y,z],[w,h,d])]
        f={side:dict(texture='#0',uv=tile(mat)) for side in ('north','south','east','west','up','down') if side not in mask}
        e={'from':fr,'to':to,'faces':f}
        if angle:e['rotation']={'origin':[x,y,z],'axis':'z','angle':angle}
        pieces.append(e)
        elem=dict(type='cube',uuid=uid(str(len(edit))),name=label,box_uv=False,origin=[x,y,z],
                  rotation=[0,0,angle],**{'from':fr,'to':to},faces={})
        for side in ('north','south','east','west','up','down'):
            elem['faces'][side]=dict(uv=tile(mat),texture=0) if side in f else dict(uv=[0,0,0,0],texture=None)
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
    panel('Timer cover',7.3,7.72,9.73,3.51,3.93,.35,'paint')
    for x in [10.45,12.14]:
        panel('Vertical cell',x,7.51,9.54,1.36,5.24,.46,'screen')
        panel('Status bar',x,7.51,9.826,.8,4.4,.17,'mint')
    panel('Top cell',7.04,11.85,9.55,5.85,1.64,.49,'screen')
    panel('Top indicator',7.04,11.85,9.86,5.22,.91,.19,'mint')
    for i in range(4):
        panel('Slot',3.37,6.19+i*.89,9.45,2.16,.42,.36,'body')
    if detail:
        panel('Lamp core',7.041,11.934,9.985,4.553,.389,.087,'tip')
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
    write(ASSETS/'models/item/satchel.json',dict(textures={'0':'rf2_reticles:item/satchel','particle':'#0'},
          elements=pieces,gui_light='front',display=display))
    mem=io.BytesIO();tex.save(mem,format='PNG')
    write(WORKSHOP/'satchel.bbmodel',dict(meta=dict(format_version='4.10',model_format='java_block',box_uv=False),
        name='Satchel',resolution=dict(width=16,height=16),elements=edit,outliner=[e['uuid'] for e in edit],display=display,
        textures=[dict(id='0',uuid=uid('case'),name='satchel.png',internal=True,width=64,height=64,
                       source='data:image/png;base64,'+base64.b64encode(mem.getvalue()).decode())]))
    # Captions for every item live in field_throwables.localize().
    print(len(pieces),'vanilla cubes')
if __name__=='__main__':
    import sys
    build('--detail' in sys.argv)

