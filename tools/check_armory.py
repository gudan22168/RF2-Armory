"""Standalone read-only consistency checks for RF2 Armory.

Run with Python 3.11, Pillow and soundfile. No Minecraft libraries required.
Report directory is always supplied by the caller.
"""
from pathlib import Path
from zipfile import ZipFile
from PIL import Image
from collections import Counter
import argparse,base64,hashlib,io,json,math,re,sys,tomllib
import soundfile as sf
from field_locale_check import check as locale_check
from field_sights import sprites, sight
from field_tuning import rules as tuning_rules, SCHEMA as tuning_path

ROOT=Path(__file__).resolve().parents[1]
PACK=ROOT/'RF2_Armory'
A=PACK/'assets/rf2'
D=PACK/'data/rf2'
RET=ROOT/'RF2_Reticles/resources'
BB=ROOT/'RF2_Workshop'
IDS=('assault_rifle','silenced_smg','sniper_rifle','hmg','nano_gl','wasp')
ALT={'shotgun_fire':'shotgun','nicw_gl':'nicw'}
errors=[]
notices=[]
def pairs(p):
    d=dict(p)
    if len(d)!=len(p):raise ValueError('duplicate keys '+str([k for k,v in Counter(a for a,b in p).items() if v>1]))
    return d
def invalid(s):raise ValueError('non-finite value '+s)
def obj(f):
    try:return json.loads(f.read_text(encoding='utf-8-sig'),object_pairs_hook=pairs,parse_constant=invalid)
    except Exception as ex:raise RuntimeError(str(f)+': '+str(ex)) from ex
def test(v,*message):
    if not v:errors.append(' '.join(map(str,message)))
def local(s):
    test(s.startswith('rf2:'),s,'namespace')
    return s.split(':',1)[-1]
def texture(t):return A/('textures/'+local(t)+'.png')
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def available(p):
    if p and not p.is_file():errors.append('missing '+p.relative_to(ROOT).as_posix())
    return p
def finite(x):
    if isinstance(x,float):return math.isfinite(x)
    if isinstance(x,list):return all(map(finite,x))
    if isinstance(x,dict):return all(map(finite,x.values()))
    return True

def check_model(k,view):
    file=A/('geo_models/'+local(view['model'])+'.json')
    group=obj(available(file))['minecraft:geometry'][0]
    bones=group['bones']
    rig={node['name']:node for node in bones}
    test(len(rig)==len(bones),k,'non-unique bone')
    for node in bones:
        name=node['name'];seen=set()
        while name in rig:
            if name in seen:errors.append('cycle '+k+' '+name);break
            seen.add(name)
            name=rig[name].get('parent')
        test(name==None or name in seen,k,'missing parent',name)
    w=group['description']['texture_width'];h=group['description']['texture_height']
    tex=Image.open(available(texture(view['texture']))).convert('RGBA')
    test(tex.size==(w,h),k,'atlas mismatch',tex.size,w,h)
    uvs=0;plane=0;count=0;duplicates=0;rotated=0;over=0;inverted=0
    for b in bones:
        visited=set()
        for c in b.get('cubes',[]):
            mesh=(tuple(c['origin']),tuple(c['size']),tuple(c.get('pivot',[])),tuple(c.get('rotation',[])),c.get('inflate',0))
            if mesh in visited:duplicates+=1
            visited.add(mesh)
            plane+=min(c['size'])==0
            inverted+=min(c['size'])<0
            rotated+=any(c.get('rotation',()))
            count+=1
            uv=c['uv']
            if isinstance(uv,dict):
                test(uv and set(uv)<={'east','west','up','down','north','south'},k,b['name'],'face list')
                for f,a in uv.items():
                    u,v=a['uv'];du,dv=a['uv_size'];uvs+=1
                    if min(u,v,u+du,v+dv)<-.001 or max(u,u+du)>w+.001 or max(v,v+dv)>h+.001:
                        over+=1
            else:uvs+=6
    test(over==0,k,'UV out of bounds',over)
    if duplicates:notices.append(f'{k} {duplicates} matching same-bone transforms')
    if inverted:notices.append(f'{k} {inverted} negative dimensions')
    if k in IDS:
        test(uvs<=2200 and count<=370 and (w,h)==(512,512),k,'budget')
        test(inverted==duplicates==0,k,'unexpected mirror or duplicate',duplicates,inverted)
    editor=BB/(ALT.get(k,k)+'.bbmodel')
    book=obj(available(editor))
    if k=='nano_mp':
        # Compare the non-rendering ADS locator with the editable project.
        # On this rig the fixed upper shroud and slide have axis-aligned
        # top faces. Project their far edges as a static regression check.
        # Gameplay captures cover the remaining rotated parts and recoil.
        anchor=rig['iron_view']['pivot']
        origins=[node['origin'] for node in book['outliner']
                 if isinstance(node,dict) and node.get('name')=='iron_view']
        test(origins==[anchor],k,'editor and exported ADS anchors differ')
        x,y,z=anchor
        half_tan=math.tan(math.radians(view['zoom_model_fov']/2))
        test(x==0 and view.get('show_crosshair'),k,'expected centered ADS and visible crosshair')
        for part in ('frame','nano_slider'):
            edges=[(c['origin'][1]+c['size'][1],c['origin'][2])
                   for c in rig[part]['cubes'] if not any(c.get('rotation',[])) and c['origin'][2]<z]
            test(edges and all(y-top >= .10*2*half_tan*(z-front) for top,front in edges),
                 k,part,'ADS clearance below 10% of screen height at rest')
    elems=len(book['elements'])
    displayed=sum(1 for g in book['elements'] for face in g['faces'].values() if face.get('texture') is not None)
    if k not in ALT and (elems!=count or displayed!=uvs):notices.append(f'{k} editor: {elems}/{displayed} runtime: {count}/{uvs}')
    if k in IDS:
        src=Image.open(io.BytesIO(base64.b64decode(book['textures'][0]['source'].split(',',1)[1]))).convert('RGBA')
        test(src.size==tex.size and src.tobytes()==tex.tobytes(),k,'editor and game atlas differ')
        test(elems==count and displayed==uvs,k,'editor and runtime face count mismatch')
    clip=obj(available(A/('animations/'+local(view['animation'])+'.animation.json')))['animations']
    for name,anim in clip.items():
        names=set(anim['bones'])
        missing=names-set(rig)
        if missing:
            if k in IDS:errors.append(f'{k}.{name} missing {missing}')
            else:notices.append(f'{k}.{name} extra target {missing}')
        for t,cue in anim.get('sound_effects',{}).items():
            if cue['effect'].startswith('rf2:'):available(A/('tacz_sounds/'+local(cue['effect'])+'.ogg'))
        if k in IDS:
            for bone,track in anim['bones'].items():
                for channel,data in track.items():
                    if not isinstance(data,dict):continue
                    seconds=list(map(float,data))
                    test(min(seconds)>=0 and max(seconds)<=anim['animation_length']+.0001 and sorted(seconds)==seconds,k,name,bone,channel,'timing')
                    if name!='static_idle':
                        first,last=data[tuple(data)[0]],data[tuple(data)[-1]]
                        if name=='draw':
                            test(last==[0,0,0],k,'draw must end at rest')
                        elif name=='put_away':
                            test(first==[0,0,0],k,'holster must begin at rest')
                        else:
                            test(first==last,k,name,bone,channel,'unbalanced track')
    for j in ('hud','slot'):available(texture(view[j]))
    for fx in view.get('sounds',{}).values():
        if isinstance(fx,dict):
            test(isinstance(fx.get('id'),str) and 0<=fx.get('volume',1)<=1 and 0<fx.get('pitch',1)<=2,'invalid sound parameters',fx)
            fx=fx.get('id')
        if isinstance(fx,str) and fx.startswith('rf2:'):available(A/('tacz_sounds/'+local(fx)+'.ogg'))
    hist=tex.getchannel('A').histogram()
    return dict(editor=elems,editorFaces=displayed,cuboids=count,faces=uvs,planes=plane,rotated=rotated,inverted=inverted,
            duplicates=duplicates,UV_outside=over,bones=len(bones),size=[w,h],materials=1,pixels=w*h,textureAlphaPixels=sum(hist[1:255]),
            cutoutPixels=hist[0],clips=len(clip),atlasBytes=texture(view['texture']).stat().st_size)

THROW=('frag_grenade','fire_grenade','shock_grenade')
def check_throw(k):
    assets=RET/'assets/rf2_reticles'
    read_model=lambda name:obj(available(assets/f'models/item/{name}.json'))
    base=read_model(k)
    test(base['loader']=='forge:composite' and base['item_render_order']==['shell','pin'],k,'loader')
    bb=obj(available(BB/(k+'.bbmodel')))
    test(base['display']==bb['display'] and len(bb['outliner'])==len(bb['textures'])==2,k,'editor hierarchy')
    parts=[];faces=0;dims=[];counts=[]
    for i,(branch,name,atlas) in enumerate([('shell',k+'_body',k),('pin','pull_pin','pull_pin')]):
        test(base['children'][branch]['parent']=='rf2_reticles:item/'+name,k,'missing branch',branch)
        mesh=read_model(name)
        test(mesh['textures']['0']=='rf2_reticles:item/'+atlas,k,'wrong atlas')
        img=Image.open(assets/f'textures/item/{atlas}.png').convert('RGBA')
        src=Image.open(io.BytesIO(base64.b64decode(bb['textures'][i]['source'].split(',',1)[1]))).convert('RGBA')
        test(img.size==src.size and img.tobytes()==src.tobytes() and max(img.size)<=64,k,branch,'atlas')
        dims.append(img.size)
        children=bb['outliner'][i]['children']
        counts.append(len(mesh['elements']))
        test(counts[-1]==len(children),k,branch,'child count')
        for j,c in enumerate(mesh['elements']):
            elem=bb['elements'][len(parts)]
            parts.append(c)
            test(children[j]==elem['uuid'] and c['from']==elem['from'] and c['to']==elem['to'],k,branch,j,'editor mismatch')
            test(all(-16<=x<y<=32 for x,y in zip(c['from'],c['to'])),k,branch,j,'extent')
            if 'rotation' in c:
                r=c['rotation']
                test(r['axis'] in ('x','y','z') and r['angle'] in (0,22.5,-22.5,45,-45),k,branch,j,'rotation')
            test(c['faces'] and len(c['faces'])==sum(f.get('texture') is not None for f in elem['faces'].values()),k,branch,j,'face count')
            for side,f in c['faces'].items():
                faces+=1
                uv=f['uv'];q=elem['faces'][side]
                test(f['texture']=='#0' and q['texture']==i and q['uv']==uv,k,branch,j,'face mapping')
                test(0<=min(uv) and max(uv)<=16 and uv[2]!=uv[0] and uv[3]!=uv[1],k,branch,j,'UV')
    n=len(parts)
    test(n==len(bb['elements']) and len({json.dumps(c,sort_keys=True) for c in parts})==n,k,'duplicates')
    test(n<=48 and faces<=195 and counts[1]==9,k,'rendering budget')
    return dict(editor=len(bb['elements']),cuboids=n,faces=faces,planes=0,size=dims,materials=2,
            pixels=sum(math.prod(d) for d in dims),inverted=0,body=counts[0],sharedPin=counts[1])

def run(out):
    errors.clear();notices.clear()
    version=obj(A/'gunpack_info.json')['version']
    mod=tomllib.loads((RET/'META-INF/mods.toml').read_text(encoding='utf8'))
    test(mod['mods'][0]['version']==version,'Version mismatched')
    jar=ROOT/('RF2-Armory-'+version+'.jar')
    guns={p.stem:obj(p) for p in sorted((D/'index/guns').glob('*.json'))}
    gunsmith={p.stem:obj(p) for p in (D/'recipes/gun').glob('*.json')}
    lang=[obj(A/('lang/'+code+'.json')) for code in ('zh_cn','en_us')]
    tabs={s['id'] for s in obj(D/'data/blocks/armory.json')['tabs']}
    test(set(guns)==set(gunsmith)|set(ALT) and len(gunsmith)==14,'gun entries')
    report=dict(version=version,sha256=sha(jar),tests={},models={},errors=errors,notes=notices)
    with ZipFile(jar) as z:
        names=z.namelist()
        test(z.testzip()==None and len(names)==len(set(names)),'JAR CRC or duplicate')
        test(not any(n.startswith(('localqa/','net/minecraft/','com/tacz/')) or n.endswith(('.java','.py','.jar','.bbmodel','.mkv','.zip')) for n in names),'foreign code')
        config=obj(RET/'rf2_reticles.mixins.json')
        for k in config['client']+config['mixins']:
            test('rf2/reticles/mixin/'+k+'.class' in names,'missing mixin',k)
        for folder,prefix in [(PACK,'packs/rf2_armory/'),(RET,'')]:
            for path in folder.rglob('*'):
                if not path.is_file():continue
                name=prefix+path.relative_to(folder).as_posix()
                test(name in names and z.read(name)==path.read_bytes(),name,'not packaged identically')
        for name in names:
            if name.endswith(('.json','.mcmeta')):
                test(finite(json.loads(z.read(name),object_pairs_hook=pairs,parse_constant=invalid)),name,'non finite')
            if name.endswith('.png'):Image.open(io.BytesIO(z.read(name))).verify()
            if name.endswith('.ogg'):
                info=sf.info(io.BytesIO(z.read(name)))
                test(info.duration>0 and info.channels>0,name,'bad audio stream')
        # Verify both tints from the procedural source. Disallow unrelated HUD files.
        roots='assets/rf2_reticles/textures/reticle/'
        expected={roots+p.name for p,_,_,_ in sprites()}
        test({n for n in names if n.startswith(roots)}==expected,'reticle whitelist')
        for path,key,height,enemy in sprites():
            clean=sight(key,height,enemy)
            with Image.open(path) as src:
                test(src.mode=='RGBA' and src.size==(64,height) and src.tobytes()==clean.tobytes(),path.name,'untracked sprite')
            if key=='rail':
                tile=Image.new('RGBA',(64,64))
                tile.paste(clean.resize((34,34),Image.Resampling.LANCZOS),(15,15))
                clean=tile
            with Image.open(io.BytesIO(z.read(roots+path.name))) as tex:
                test(tex.size==clean.size and tex.convert('RGBA').tobytes()==clean.tobytes(),path.name,'reticle mismatch')
        test(not any(n.startswith(('workshop/','assets/rf2_reticles/textures/reticle/reticle_dual')) for n in names),'authoring files in archive')
        report['tests']['reticles']=len(expected)
        java=len(list((ROOT/'RF2_Reticles/src').rglob('*.java')))
        report['tests'].update(entries=len(names),javaSources=java,mixins=len(config['client'])+len(config['mixins']),
          classes=sum(n.endswith('.class') for n in names),json=sum(n.endswith('.json') for n in names),
          png=sum(n.endswith('.png') for n in names),ogg=sum(n.endswith('.ogg') for n in names))
    throwables=(*THROW,'satchel','spider_bomb','spider_bomb_pvp','satchel_contact')
    extra=RET/'assets/rf2_reticles'
    defs=obj(extra/'sounds.json')
    available(extra/'sounds/servo.ogg')
    for code in sorted(p.stem for p in (extra/'lang').glob('*.json')):
        captions=obj(extra/f'lang/{code}.json')
        test(captions.get('itemGroup.rf2_reticles.armory'),code,'creative label')
        for key in (*throwables,'short_fuse','trajectory_module','refit_core'):
            test(all(captions.get('item.rf2_reticles.'+key+s) for s in ('','.desc')),key,code,'caption')
        for key in ('cast','attach','skip','pin','arc','select','spring','rail_warning'):
            test(defs[key]['subtitle'] in captions,key,'sound caption')
            available(extra/f'sounds/{key}.ogg')
    test(len(tabs)==7 and 'rf2:ammo' in tabs and 'rf2:refit' not in tabs,'workbench tabs')
    filt=obj(D/'recipe_filters/armory.json')['whitelist']
    private={'short_fuse','trajectory_module'}
    core=obj(D/'recipes/refit_core.json')
    test(core['type']=='minecraft:crafting_shaped' and core['pattern']==['ICI','R=R','ICI'] and
         core['result']=={'item':'rf2_reticles:refit_core'} and
         [core['key'][x]['item'] for x in 'ICR=']==['minecraft:'+k for k in ('iron_ingot','copper_ingot','redstone','comparator')],'core recipe')
    test(obj(D/'advancements/recipes/refit_core.json')['rewards']['recipes']==['rf2:refit_core'],'core discovery')
    test(obj(extra/'models/item/refit_core.json')['textures']=={'layer0':'rf2_reticles:item/refit_core'}
         and Image.open(extra/'textures/item/refit_core.png').size==(32,32),'core item')
    screens={'ammo':0,'gun':0}
    for group in ('ammo','gun'):
        for file in (D/('recipes/'+group)).glob('*.json'):
            rec=obj(file);result=rec['result']
            public=file.stem not in private
            test((result['group'] in tabs)==public,file.name,'wrong page',result['group'])
            test(any(re.fullmatch(reg,'rf2:'+group+'/'+file.stem) for reg in filt)==public,file.name,'recipe filter')
            if public:screens[group]+=1
            parts=rec['materials']
            test(1<=len(parts)<=6 and all(0<m['count']<=64 for m in parts),file.name,'material cost')
            test(len({m['item']['item'] for m in parts})==len(parts),file.name,'duplicate ingredient')
            test(file.stem!='satchel_contact',file.name,'contact must only come from conversion')
            if file.stem=='short_fuse':
                test(group=='ammo' and result==dict(type='custom',group='rf2:refit',item=dict(item='rf2_reticles:short_fuse',count=1)),file.name,'short fuse output')
                test({v['item']['item']:v['count'] for v in parts}==dict.fromkeys(['minecraft:copper_ingot','minecraft:quartz','minecraft:redstone'],1),'fuse price')
            elif file.stem=='trajectory_module':
                test(group=='ammo' and result==dict(type='custom',group='rf2:refit',item=dict(item='rf2_reticles:trajectory_module',count=1)),file.name,'guide output')
                test({v['item']['item']:v['count'] for v in parts}=={'minecraft:copper_ingot':2,'minecraft:amethyst_shard':1,'minecraft:redstone':2},'module price')
            elif file.stem in throwables:
                test(result==dict(type='custom',group='rf2:ammo',item=dict(item='rf2_reticles:'+file.stem,count=2)),file.name,'throwable result')
            elif group=='ammo':
                test(result['type']=='ammo' and 0<result['count']<=64,file.name,'ammo result')
            if group=='gun':test(result['id']=='rf2:'+file.stem,file.stem,'recipe')
    for k,index in guns.items():
        for translation in lang:
            test(index['name'] in translation and index['tooltip'] in translation,k,'translation')
        data=obj(D/('data/guns/'+local(index['data'])+'.json'))
        view=obj(A/('display/guns/'+local(index['display'])+'.json'))
        test(data['ammo_amount']>0 and data['rpm']>0,k,'stats')
        if k in IDS:
            i=IDS.index(k)
            test(data['ammo_amount']==[48,64,6,99,6,6][i],k,'amount')
            test(data['fire_mode']==[['burst','auto'],['semi','auto'],['semi'],['auto'],['semi','auto'],['semi']][i],k,'modes')
            test(data['reload']['cooldown']['empty']>=data['reload']['feed']['empty'],k,'reload phases')
        report['models'][k]=check_model(k,view)
    gl=obj(A/'geo_models/gun/nano_gl.json')['minecraft:geometry'][0]
    parts={b['name']:b for b in gl['bones'] if b['name'].startswith('rf2_short_timer')}
    test(set(parts)=={'rf2_short_timer','rf2_short_timer_illuminated'},'timer bones')
    test(parts['rf2_short_timer_illuminated']['parent']=='rf2_short_timer' and parts['rf2_short_timer']['parent']=='frame','timer parent')
    glass=[cube for bone in parts.values() for cube in bone.get('cubes',[])]
    test(len(glass)<=6 and all(c['origin'][1]>6 and c['origin'][1]+c['size'][1]<7.42 and
         abs(c['origin'][0]+c['size'][0]/2)<1.8 and -9.2<c['origin'][2]<-8.5 for c in glass),'top glass only')
    test(sum(len(c['uv']) for c in glass)<=30,'timer budget')
    module=[b for b in gl['bones'] if b['name']=='rf2_guide_illuminated']
    test(len(module)==1 and module[0]['parent']=='frame','independent guide bone')
    marks=module[0]['cubes']
    test(len(marks)==2 and marks[0]['uv']==marks[1]['uv'] and all(set(c['uv'])=={'south'}
        and c['size']==[.312,.182,0] and abs(c['origin'][0])<=1.54 and 6.3<c['origin'][1]<6.5
        and -8.7<c['origin'][2]<-8.55 for c in marks),'two inset faces on existing top display')
    test(obj(extra/'models/item/trajectory_module.json')=={'parent':'minecraft:item/generated',
        'textures':{'layer0':'rf2_reticles:item/trajectory_module'}},'guide inventory model')
    chip=Image.open(extra/'textures/item/trajectory_module.png')
    test(chip.size==(32,32) and chip.getchannel('A').getextrema()==(0,255),'module cutout')
    box=obj(RET/'assets/rf2_reticles/models/item/satchel.json')
    bb=obj(BB/'satchel.bbmodel')
    n=len(box['elements']);f=sum(len(b['faces']) for b in box['elements'])
    dims=Image.open(RET/'assets/rf2_reticles/textures/item/satchel.png').size
    test(n==len(bb['elements']) and n<=55 and max(dims)<=128,'satchel budget')
    report['models']['satchel']=dict(editor=n,cuboids=n,faces=f,planes=0,size=dims,materials=1,pixels=math.prod(dims),inverted=0)
    panel=obj(extra/'models/item/satchel_contact.json')
    new=panel['elements']
    nf=sum(len(e['faces']) for e in new)
    test(panel['display']==box['display'] and new[:17]==box['elements'][:17],'same shell and hand transforms')
    test(len(new)==len(obj(BB/'satchel_contact.bbmodel')['elements']) and len(new)<n and nf<f,'contact geometry')
    test(all(0<=v<=16 for e in new for face in e['faces'].values() for v in face['uv']),'contact UV')
    test(Image.open(extra/'textures/item/satchel_contact.png').size==(64,64),'contact atlas')
    report['models']['satchel_contact']=dict(editor=len(new),cuboids=len(new),faces=nf,planes=0,size=[64,64],materials=1,pixels=4096,inverted=0)
    far=obj(extra/'models/item/satchel_contact_far.json')['elements']
    count=sum(len(b['faces']) for b in far)
    test(len(far)==6 and count==15 and count*10<nf,'distance geometry')
    test(all(0<=v<=16 for e in far for face in e['faces'].values() for v in face['uv']),'distance UV')
    small=Image.open(extra/'textures/item/satchel_contact_far.png')
    test(small.size==(128,128) and small.getpixel((0,0))[-1]==0 and small.getpixel((32,32))[-1]==255,'distance case')
    test(min(e['from'][2] for e in far)==min(e['from'][2] for e in new)
        and max(e['to'][2] for e in far)==max(e['to'][2] for e in new),'seating depth')
    report['distance']=dict(source='satchel_contact',fromBlocks=8,cuboids=len(far),faces=count,size=list(small.size))
    test(Image.open(extra/'textures/item/short_fuse.png').size==(32,32) and
         obj(extra/'models/item/short_fuse.json')['parent']=='minecraft:item/generated','fuse icon')
    glyph=Image.open(extra/'textures/gui/loadout.png')
    test(glyph.size==(128,16) and len({glyph.crop((16*i,0,16*(i+1),16)).getchannel('A').tobytes() for i in range(7)})==7,'seven distinct icon silhouettes')
    source=(ROOT/'RF2_Reticles/src/rf2/reticles/FieldKit.java').read_text('utf8')
    ids=['frag_grenade','fire_grenade','shock_grenade','satchel','spider_bomb','spider_bomb_pvp','satchel_contact']
    order=[source.index('("'+k+'",') for k in ids]
    test(order==sorted(order) and all(id not in source[source.index('enum Kind'):source.index('public final String id;')] for id in ('short_fuse','trajectory_module','refit_core')),'wire order or fuse in throwable list')
    report['tests'].update(creative=len(gunsmith),profiles=len(guns),ammoRecipes=screens['ammo'],tabs=len(tabs))
    test(report['tests']['ammoRecipes']==16 and screens['gun']==14,'16 supplies and 14 guns on native tabs')
    for k in THROW:report['models'][k]=check_throw(k)
    project=obj(BB/'spider_bomb.bbmodel')
    tex=extra/'textures/item/spider_bomb.png'
    with Image.open(tex) as im:
        test(im.size==(64,64) and im.convert('RGBA').getextrema()[3]==(255,255),'spider atlas')
    parts=project['elements']
    faces=[f for box in parts for f in box['faces'].values() if f['texture'] is not None]
    test(0<len(parts)<=80 and len(faces)<=420,'spider budget')
    from field_workshop_check import validate as check_workshop
    stats=check_workshop(BB/'spider_bomb.bbmodel')
    test(stats['faces']==len(faces) and stats['elements']==len(parts),'spider workshop')
    test(all(all(a<b for a,b in zip(bx['from'],bx['to'])) for bx in parts if bx['type']=='cube'),'spider positive dimensions')
    test(len({b['uuid'] for b in parts})==len(parts),'spider UUIDs')
    def tile(f):
        coords=f['uv']
        u,v=coords[:2] if isinstance(coords,list) else next(iter(coords.values()))
        return int(u//16)+4*int(v//16)
    tiles=[tile(f) for f in faces]
    test(tiles.count(9)==3 and tiles.count(8)>=6 and all(0<=t<16 for t in tiles),'sensor and stripe tiles')
    keys=('spider_bomb','spider_bomb_pvp')
    test(obj(D/f'recipes/ammo/{keys[0]}.json')['materials']==obj(D/f'recipes/ammo/{keys[1]}.json')['materials'],'spider recipe mismatch')
    for k in keys:
        model=obj(extra/f'models/item/{k}.json')
        test(model['parent']=='builtin/entity' and model['textures']['particle']=='rf2_reticles:item/spider_bomb',k,'shared mesh')
        test(len(model['display'])==7,k,'display contexts')
        report['models'][k]=dict(editor=len(parts),cuboids=stats['cubes'],meshes=stats['meshes'],faces=len(faces),planes=0,size=[64,64],materials=1,pixels=4096,inverted=0,sharedRig='spider_bomb')
    for n in ('SpiderMesh','SpiderView','SpiderView$ItemView','SpiderBomb','Stagger'):
        test('rf2/reticles/'+n+'.class' in names,'spider class',n)
    for tr in lang:
        for k in gunsmith:
            words=tr['rf2.gun.'+k+'.desc']
            test(not any(c.isdigit() for c in words) and '\\n' not in words,k,'numeric or multiline tooltip')
        for k in ('mkap97.bounce','mkap97.sticky','nicw.rifle','nicw.launcher','assault_rifle.burst','assault_rifle.auto','nano_gl.impact','nano_gl.rebound','nano_gl.short','silenced_smg.auto','silenced_smg.semi'):
            test(bool(tr.get('rf2.gun.'+k)),k,'missing mode translation')
    report['tests'].update(throwables=len(throwables),supplies=10,armoryRecipes=sum(screens.values()),conversions=1,parts=2,creativeTab=28,cores=1)
    locales=locale_check()
    rules=tuning_rules()
    test(obj(tuning_path)==rules,'outdated settings, regenerate the configuration schema')
    report['tests'].update(languages=len(locales['languages']),localizedEntries=locales['total'],
        gunOptions=sum(map(len,rules['guns'].values())),fieldOptions=sum(map(len,rules['field'].values())),
        recipeOptions=len(rules['recipes']))
    print(report['tests'])
    print('ERROR',len(errors),errors[:12]);print('NOTES',len(notices),notices[:9])
    out.parent.mkdir(exist_ok=True,parents=True)
    out.write_text(json.dumps(report,indent=2,ensure_ascii=False)+'\n',encoding='utf8')
    return bool(errors)
if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('report',type=Path)
    sys.exit(run(p.parse_args().report))

