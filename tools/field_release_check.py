"""Check archived release evidence against a local rebuild, without starting Minecraft."""
from hashlib import sha256
from pathlib import Path
from zipfile import ZipFile
import json

ROOT=Path(__file__).resolve().parents[1]
PACK=ROOT/'RF2_Armory'
def read(path):
    return json.loads(path.read_text('utf8'))
def require(test,context):
    if not test:
        raise ValueError('Release check failed: '+str(context))

def verify():
    version=read(PACK/'assets/rf2/gunpack_info.json')['version']
    if version=='1.2.0':
        from field_refit_check import verify as verify_refits
        return verify_refits(ROOT,version)
    if version in ('1.1.0-beta.1','1.1.0-beta.2','1.1.0-beta.3','1.1.0-beta.5'):
        from field_integration_check import verify as verify_integration
        return verify_integration(ROOT,version)
    details=ROOT/('validation-'+version)
    base='RF2-Armory-'+version
    jar=ROOT/(base+'.jar')
    actual=sha256(jar.read_bytes()).hexdigest()
    def load(name):
        return read(details/(name+'.json'))
    def proved(name):
        obj=load(name)
        require(obj['sha256']==actual,'different build for '+name)
        return obj
    pack=proved('pack')
    require(not pack['errors'],'archive audit')
    verification=proved('verification')
    runs=verification['runs']
    require({'shots','tbank','cover','perf','tactical','inventory','craft6','pcltest','recheck','upgrade',
             'volley','shoot','language','passage','slot','film','demo','coop6-duohost','coop6-duoguest'}<=set(runs),'isolated test sessions')
    require(verification['impact']==17.712 and verification['phases']==[1,6,2,3,4],'pounce')
    require(verification['prior']!=actual and verification['changes']>52,'release scope')
    tests=proved('gameplay')
    cases=tests['occlusion']
    require(len(cases)==14 and cases['arch']['aim']==[.6] and cases['arch']['damage']==[17.,17.],'partially buried target')
    require(cases['ankles']['aim']==[.22] and cases['tall']['aim']==[0.] and cases['husk']['aim']==[0.],'vertical target choice')
    require(len(tests['clearance'])==10 and tests['clearance']['slot']['firstJump']>123,'small openings')
    require(len(tests['groups'])==8 and all(r['hit']==r['burst'] for r in tests['groups']),'volleys')
    require(tests['migration']['returned'] and tests['network']['ownerOnly'] and tests['network']['profilesMatch'],'ownership and sync')
    ui=tests['inventory']
    require(len(ui)==33 and ui['duo']['counts']==[0,0,0,0,2,1] and ui['lostAll']['cell']==-1,'changing inventory')
    for i in range(6):
        held=ui['held'+str(i)]
        require(not held['hud'] and held['cell']==-1,'held item '+str(i))
    require(tests['profile']['inventoryAfter']['cast']==[1,4,7],'loaded quick throw')
    require(len(proved('reticles')['centerChecks'])==14,'in-game sight pairs')
    with ZipFile(jar) as archive:
        names=archive.namelist()
        require(len(names)==len(set(names))==pack['tests']['entries'] and archive.testzip() is None,'archive')
        exports=[name for name in names if name.startswith('packs/rf2_armory/') and not name.endswith('/')]
        require(set(n.removeprefix('packs/rf2_armory/') for n in exports)=={p.relative_to(PACK).as_posix() for p in PACK.rglob('*') if p.is_file()},'export paths')
        for name in exports:
            require(archive.read(name)==(PACK/name.removeprefix('packs/rf2_armory/')).read_bytes(),name)
        for key,record in runs.items():
            require(record['sha256']==actual and record['exported']==len(exports),key)
        require(not any(n.startswith(('workshop/','localqa/')) or n.endswith(('.java','.bbmodel','.py','.jar')) for n in names),'runtime-only JAR')
        sounds=proved('sounds')
        require(len(sounds['tracks'])==54 and sounds['synthesized']==52,'audio count')
        require(sounds['rail']=='6b8f52197e135fc94cf4935c35599ca13851982c27c70e4ac8ef110d63510c86','rail discharge')
        require({n for n in names if n.endswith('.ogg')}==set(sounds['tracks']),'audio paths')
        for path,track in sounds['tracks'].items():
            require(track['peak']<1 and sha256(archive.read(path)).hexdigest()==track['sha256'],path)
        require(sum('/reticle/' in n and n.endswith('.png') for n in names)==28,'sight count')
        tex='assets/rf2_reticles/textures/item/spider_bomb.png'
        require(archive.read(tex)==(ROOT/'RF2_Reticles/resources'/tex).read_bytes(),'atlas')
    from field_workshop_check import validate
    from field_spider_check import inspect as poses
    from field_linkage_check import inspect as linkage
    actualModels={p.stem:validate(p) for p in sorted((ROOT/'RF2_Workshop').glob('*.bbmodel'))}
    require(actualModels==load('workshop'),'editor models')
    model=actualModels['spider_bomb']
    require(model['elements']==41 and model['meshes']==13 and model['textures']==1 and model['texels']==4096,'spider model')
    require(poses()==load('spider') and model['faces']==load('spider')[0]['faces']==419,'spider poses')
    require(linkage()==load('linkage') and load('linkage')['legs']==3,'piston connections')
    recipes=load('recipes')
    require(len(recipes)==30,'recipe count')
    for key,info in recipes.items():
        name=info['group']+'/'+key
        src=read(PACK/('data/rf2/recipes/'+name+'.json'))
        now=info['current']
        raw=src['result']
        count=raw.get('count',raw.get('item',{}).get('count',1))
        require(count==now['quantity'],key)
        req={r['item']['item'].removeprefix('minecraft:'):r['count'] for r in src['materials']}
        require(req==now['ingredients'],key+' ingredients')
    require(recipes['spider_bomb']['current']==recipes['spider_bomb_pvp']['current'],'variant costs')
    require(all(info['current']==info['previous'] for info in recipes.values()),'recipe continuity')
    def spacing(ticks):
        return all(y-x>=13 for x,y in zip(ticks,ticks[1:]))
    from field_tuning import SCHEMA,rules
    from field_locale_check import check
    schema=rules()
    require(schema==read(SCHEMA),'rule manifest')
    require(sum(map(len,schema['guns'].values()))==104 and sum(map(len,schema['field'].values()))==26,'settings coverage')
    require(len(schema['recipes'])==30,'recipe coverage')
    require(check()==load('text') and load('text')['total']==1050,'ten languages')
    editor=load('editor')
    require(editor['htmlSha256']==sha256((ROOT/(base+'-整合包编辑器.html')).read_bytes()).hexdigest(),'offline editor')
    require(editor['controls']==146 and editor['recipes']==30 and len(editor['displays'])==8,'editor inputs')
    hide=load('cover')
    require(hide['boxHeights']==[.54,.49996,.40448,.29052,.19504,.155] and hide['pistolShorted'],'cover and hitbox')
    require(hide['dropped']==2 and hide['rebury'] and hide['lowCeilingHeld'],'support and low ceiling')
    per=proved('performance')
    require(per['crowd']['placed']==per['crowd']['explosions']==per['crowd']['effective']==12,'12 devices')
    require(spacing(per['crowd']['contact']) and per['crowd']['remaining']==0,'coordinated attacks')
    require(len(per['idle']['runs'])==3 and all(per[k]['n']>60 for k in ('clear','idle','approach','fight','carry','move')),'timing samples')
    require(len(load('workshop'))==20 and len(load('spider'))==23,'model checks')
    require(all(r['faces']<=420 for r in load('spider')),'spider face budget')
    parked=load('spider')[-1]
    require(parked['name']=='parked' and parked['faces']==188 and parked['min'][1]==0 and
            .14<=parked['exposedHeight']<.155 and parked['caps']>0,'parked pose')
    shots=load('traces')[version]
    summary=proved('tbank')['rows']
    require(shots['sha256']==actual and len(shots['rows'])==len(summary)==12,'range shots')
    for track,row in zip(shots['rows'],summary):
        require(track['angle']==row['angle'] and len(track['samples'])==row['ticks']==38,'trajectory')
        require(max(y for _,y in track['samples'])==row['peak'],'measured height')
    html=ROOT/(base+'-速查.html')
    guide=load('guide')
    require(guide['htmlSha256']==sha256(html.read_bytes()).hexdigest(),'guide')
    require(guide['bills']==len(recipes) and guide['angles']==len(set(row['angle'] for row in summary)),'guide coverage')
    require(len(guide['displays'])==8,'offline guide coverage')
    print(version,'verified',len(runs),'logs,',len(exports),'exported files,',len(recipes),'recipes')
    print('JAR SHA256',actual)
if __name__=='__main__':
    verify()
