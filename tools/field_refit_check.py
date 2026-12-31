"""Collect sanitized RFTEST results from disposable installs. Verify an archive without Minecraft."""
from __future__ import annotations
import argparse
import collections
import csv
import gzip
import hashlib
import io
import json
import math
from pathlib import Path
import re
import tomllib
from zipfile import ZipFile

ROOT=Path(__file__).resolve().parents[1]
FORGE='1.20.1-47.4.29'
OLD='ab882861cabc1b94497e0d76b46bd15c28415422fd251916c618b2219d7ecbec'
PEER_SHA='fca142014df26438c8a61f452d754d2215c994573cd5497267e9b50798edaedc'
LEGACY_SHA='86e46effaf347288adad31d08ca88699da72ac3ac9404664aee49a4b14dd89fc'
FLAGS={'shader','ftb','bot','ap','holes','chunks','jei','settings','ignore','locales','delay80','film','ysm','transfers'}
# Reference builds for old-world migration. The beta.6 sound comparison
# is independent of the two public versions used to create worlds.
PUBLIC_SHA={'upgrade':'07ae98c3601404014ff5bd93c507e8aed7bad8096301d1b1e25c86c02874f2b4',
            'upgrade11':'ae0260407b745c2cd6b83c9d8c281fd21d4ac5edf3de521f45dfc350b12f5ab3'}
def previous_sha(kind):
    return PUBLIC_SHA.get(kind,LEGACY_SHA if kind=='carry' else PEER_SHA)
LEGACY={'upgrade':{'legacy'},'upgrade6':{'table6'},'carry':{'carry3'},'oldserver':{'dedicated'},'oldclient':{'decline'},'upgrade11':{'legacy11'}}
PARTS={'upgrade':{'legacy','upgrade-range'},'upgrade6':{'table6','retrofit7','restore7'},'station':{'station','restation'},'carry':{'carry3','stack4','reopen4'},'network':{'dedicated','viewer-alpha','viewer-bravo','viewer-return'},'oldclient':{'dedicated','decline'},
       'oldserver':{'dedicated','decline'},'saved':{'cover-savecase','cover-reuse'},'pair':{'host','guest'},
       'upgrade11':{'legacy11','migrate','revisit'},'falling':{'fallstart','fallresume'}}
SKIP=('BUTTON ','SCREEN ','TRACE ','MATCHTRACE ','WAIT ','SMITH ','STATE client ','STATE Viewer ','VIEW ','PHOTO language-')
LOCALES={'zh_cn','zh_tw','en_us','ru_ru','ko_kr','ja_jp','pt_br','es_es','fr_fr','de_de'}

def read(path):
    return path.read_text('utf8',errors='replace')
def load(path):
    return json.loads(read(path))
def write(path,data):
    path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n','utf8',newline='\n')
def need(value,detail):
    if not value:
        raise ValueError('Refit check failed: '+str(detail))
def sha(data):
    return hashlib.sha256(data).hexdigest()
def digest(path):
    with path.open('rb') as inp:
        return hashlib.file_digest(inp,'sha256').hexdigest()

def mod_info(path):
    checksum=digest(path)
    with ZipFile(path) as archive:
        meta=archive.read('META-INF/mods.toml').decode('utf8')
        info=tomllib.loads(meta)['mods'][0]
        version=info.get('version','unknown')
        if '$' in version:
            manifest=archive.read('META-INF/MANIFEST.MF').decode('utf8','replace')
            version=next(iter(re.findall(r'(?im)^Implementation-Version:\s*(\S+)',manifest)),'unspecified')
    return dict(mod=info['modId'],version=version,sha256=checksum)

def logical(rows):
    if 'dedicated' in rows:
        return rows['dedicated']['flags'][0]
    for kind in ('station','upgrade','upgrade6','carry','falling','upgrade11','saved','pair'):
        if PARTS[kind]&rows.keys():return kind
    return sorted(rows)[0]

def scrub(records,ids):
    result=[]
    def alias(m):
        return ids.setdefault(m[0],f'entity_{len(ids)+1:03d}')
    for line in records:
        if not line.startswith('RFTEST '):continue
        raw=line[7:].strip()
        if raw.startswith(SKIP) or not raw or re.search(r'[a-zA-Z]:[/\\]|https?://|\.minecraft\b|\\Users\\',raw):continue
        raw=re.sub(r'\b(?:[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}|[a-f0-9]{32})\b',alias,raw,flags=re.I)
        raw=re.sub(r'@\w{4,8}\b','',raw)
        raw=raw.replace('RF2Pilot','B').replace('RF2QA','A')
        result.append(raw[:410])
    return result

def evidence(directory,actual):
    cases={}
    ids={}
    for log in sorted(directory.glob('*.log')):
        body=read(log)
        lines=body.splitlines()
        if not lines or not lines[0].startswith('BUILD '):continue
        if len(lines)<2:continue
        header=lines[1].split()
        server=header[0]=='SERVER'
        if header[0] not in ('WORLD','SERVER') or len(header)<(3 if server else 5):continue
        side='server' if server else header[3]
        record=dict(sha256=lines[0].split()[1],forge=header[1 if server else 2],side=side,
                    flags=header[2 if server else 4:],log=scrub(lines,ids))
        record['checks']=('RFTEST PASS' in body and 'RFTEST FAIL' not in body)
        if 'ftb' in record['flags'] and 'was not found in the known players list' in body:
            record['checks']=False
            record['log'].append('FAIL FTB fixture profile mismatch')
        if 'LOGIN_TIMEOUT ' in body:record['timeoutRetries']=body.count('RFTEST LOGIN_TIMEOUT ')
        if log.stem=='guest':
            record['extraAttempts']=max(0,body.count('Connecting to 127.0.0.1')-1)
        if 'shader' in record['flags']:
            shader="Bliss_v2.1.2_(Chocapic13_Shaders_edit).zip"
            file=directory/side/"shaderpacks"/shader
            if file.is_file() and ("Using shaderpack: "+shader) in body and "Creating pipeline for dimension" in body:
                record['shader']=dict(name=shader,sha256=digest(file))
        if 'jei' in record['flags']:
            record['jeiTableWarnings']=sum('GUI did not draw the dark background' in l and 'GunSmithTableScreen' in l for l in lines)
        if server or log.stem=='decline':
            record['rejected']=bool(re.search(r'(?i)rf2_reticles:paired[^\n]*rejected',body))
            record['joined']=bool(re.search(r'(?i)logged in with entity id|connected to a modded server',body))
        cases[log.stem]=record
    if not any(r['sha256']==actual for r in cases.values()):return
    kind=logical(cases)
    tags=set().union(*(r['flags'] for r in cases.values()))&FLAGS
    key='+'.join([kind]+sorted(tags))
    valid=set(cases)==PARTS.get(kind,{kind})
    for name,record in cases.items():
        valid &= record['sha256']==((previous_sha(kind)) if name in LEGACY.get(kind,set()) else actual)
        valid &= record['forge']==FORGE
        if kind in ('oldserver','oldclient') and name=='dedicated':
            valid &= not record['joined']
        else:
            valid &= record['checks']
    if kind in ('oldserver','oldclient') and valid:
        valid &= any(c['rejected'] for c in cases.values())
        valid &= 'ModMismatchDisconnectedScreen' in str(cases['decline']['log']) and not cases['decline']['joined']
    return key,valid,dict(case=kind,options=sorted(tags),phases=cases)

def saved_clock(directory):
    """Read the actual persisted state, after any final ticks during client shutdown.

    This one fixture has a single entity in chunk (0, 0). Read only the fields
    needed from that exact zlib Anvil layout and reject any other arrangement.
    Neither the world nor raw player/entity identifiers go into the report.
    """
    import uuid
    import zlib
    region=(directory/'before-world/entities/r.0.0.mca').read_bytes()
    pos=int.from_bytes(region[:3],'big')*4096
    size=int.from_bytes(region[pos:pos+4],'big')
    need(pos>=8192 and 1<size<=region[3]*4096-4 and region[pos+4]==2,'fixture chunk')
    block=zlib.decompress(region[pos+5:pos+4+size])
    need(block.count(b'\x09\x00\x08Entities\x0a\x00\x00\x00\x01')==1 and
         block.count(b'\x08\x00\x02id\x00\x14rf2_reticles:satchel')==1,'single saved satchel')
    m=re.search(r'RFTEST Legacy11 ([0-9a-f-]{36}) side=2 remaining=(\d+)',read(directory/'legacy11.log'))
    need(m and block.count(b'\x0b\x00\x04UUID\x00\x00\x00\x04'+uuid.UUID(m[1]).bytes)==1,'saved UUID')
    def integer(name):
        key=b'\x03'+len(name).to_bytes(2,'big')+name
        need(block.count(key)==1,'unique saved field '+name.decode())
        value=block.split(key,1)[1][:4]
        need(len(value)==4,'truncated saved field')
        return int.from_bytes(value,'big',signed=True)
    return dict(side=integer(b'Surface'),remaining=integer(b'Countdown'),chunk=sha(block))


def compare_export(game,cache):
    jar=game/'mods/rf2.jar'
    jar_hash=digest(jar)
    if jar_hash not in cache:
        with ZipFile(jar) as z:
            prefix='packs/rf2_armory/'
            cache[jar_hash]={p[len(prefix):]:sha(z.read(p)) for p in z.namelist() if p.startswith(prefix) and not p.endswith('/')}
    root=game/'tacz/rf2_armory'
    actual={p.relative_to(root).as_posix():digest(p) for p in root.rglob('*') if p.is_file()}
    need(actual and actual==cache[jar_hash],(game.name,'resource export'))
    return {'jar':jar_hash,'files':len(actual)}

def perf(rows,values):
    counters=collections.defaultdict(list)
    for row in csv.DictReader(io.StringIO(values.decode('ascii'))):
        k=tuple(row[t] for t in ('layout','count','spacing','condition','series'))
        need(int(row['tick'])==len(counters[k]),(k,'missing sample'))
        counters[k].append(int(row['nanos']))
    result=[]
    for msg in rows:
        if not msg.startswith('METRIC '):continue
        data=msg.split()[1].split(',')
        layout,count,distance,task,series,n,seconds,median,p95,maximum,fps=data
        samples=sorted(counters.pop(tuple(data[:5])))
        need(len(samples)==int(n)==1200 and min(samples)>0 and 56<float(seconds)<105 and float(fps)>1,'duration')
        for q,expected in [(600,median),(1139,p95),(1199,maximum)]:
            need(abs(float(expected)-samples[q]*1e-6)<.000051,'timing quantile')
        result.append(dict(layout=int(layout),count=int(count),spacing=int(distance),condition=task,series=int(series),
                           seconds=float(seconds),ticks=int(n),p50=float(median),p95=float(p95),max=float(maximum),fps=float(fps)))
    need(len(result)==34 and not counters,'expected 34 series')
    frames=[row.split()[1].split(',') for row in rows if row.startswith('FRAMETIME ')]
    need(len(frames)==len(result),'one frame-time report per series')
    for output,measure in zip(result,frames):
        need([str(output[key]) for key in ('layout','count','spacing','condition','series')]==measure[:5],'frame interval series')
        n,med,hi,tail,top,slow=measure[5:]
        need(0<float(med)<=float(hi)<=float(tail)<=float(top) and 0<=int(slow)<=int(n),'frame intervals')
        need(abs((int(n)+1)/output['seconds']-output['fps'])<.02,'frame count')
        output.update(frameCount=int(n)+1,frameP50=float(med),frameP95=float(hi),frameP99=float(tail),frameMax=float(top),slow=int(slow))
    for i,count in enumerate([0,64,64,256,256]):
        obs=[r for r in result if r['layout']==i and r['count']==count and r['spacing']==[1,1,2,1,2][i]]
        need(collections.Counter(r['condition'] for r in obs)==dict(still=3,cross=3,**({'settled':1} if i else {})),i)
    return result

def corner_summary(lines):
    points = [[],[]]
    for row in lines:
        if not row.startswith('ELBOW '): continue
        _,i,*tokens = row.split()
        args=dict(t.split('=',1) for t in tokens)
        quick=bool(int(args['quick']))
        a,b=map(float,args['damage'].split('/'))
        points[int(i)//10].append(dict(index=int(i),short=quick,x=round(float(args['x']),4),
            z=round(float(args['z']),4),body=args.get('body')=='true',damage=[round(a,4),round(b,4)],delay=int(args['burst'])-int(args['first'])))
    groups=[]
    for i,(targets,shots) in enumerate(zip([[[-4,12],[-8.2,17.4]],[[-4.55,15.65],[-8,19.50]]],points)):
        need(len(shots)==10,'10 shots per target layout')
        hits=[[sum(1 for s in shots if s['short']==short and s['damage'][j]>0) for j in (0,1)] for short in (False,True)]
        need(any('CORNER layout='+str(i)+' count=5 ' in row and 'near=%d/%d far=%d/%d'%(hits[0][0],hits[1][0],hits[0][1],hits[1][1]) in row for row in lines),'target damage tally')
        groups.append(dict(targets=targets,shots=shots,hits=hits))
    return groups

def collect(root,lab,version,old):
    jar=root/f'RF2-Armory-{version}.jar'
    actual=digest(jar)
    out=root/('validation-'+version)
    out.mkdir(exist_ok=True)
    need(digest(old)==OLD,'supply the unmodified beta.6 archive')
    candidates={};failed=[];mods={};cache={}
    fixtures=[d for area in (lab,lab/'extras') for d in area.glob('RF2-forge-????????')]
    for d in sorted(fixtures,key=lambda q:q.stat().st_mtime):
        info=evidence(d,actual)
        if not info:continue
        key,passed,record=info
        if passed:
            # A full game run can still have a gap in the instrumented frames.
            # Keep its diagnostic if it was replaced by a fresh capture. The
            # latest run must pass the unchanged per-shot checks in verify().
            if key in candidates and record['case']=='rotor':
                import field_ui_check as ui
                rows=candidates[key][1]['phases']['rotor']['log']
                try:
                    ui.rotation(rows)
                except ValueError as exc:
                    note='rotor measurement: '+str(exc)
                    match=re.fullmatch(r'prior chamber (\d+)',str(exc))
                    if match:
                        frames,triggers=ui.spin_data(rows)
                        when=triggers[int(match[1])][0]
                        gap=min((when-x[0] for x in frames.values() if x[0]<when),default=None)
                        if gap is not None:note+=f' gap={gap}ms'
                    failed.append(dict(run=key,note=[note]))
            candidates[key]=(d,record)
        else:
            traces=[s for phase in record['phases'].values() for s in phase['log'] if s.startswith('FAIL')]
            failed.append(dict(run=key,note=traces[:2] or ['incomplete']))
    result=dict(version=version,sha256=actual,previous=OLD,forge=FORGE,wan=False,runs={},dependencies=mods,earlier=failed)
    for key,(d,run) in sorted(candidates.items()):
        print('collect',key)
        run['exports']={}
        for side in sorted({t['side'] for t in run['phases'].values()}):
            install=d/side
            export=compare_export(install,cache)
            need(export['jar']==(PEER_SHA if key=='oldserver' and side=='server' or key=='oldclient' and side=='viewerA' else actual),'installed JAR')
            run['exports'][side]=export
            deps=[]
            for f in sorted((install/'mods').glob('*.jar')):
                if f.name not in ('qa.jar','rf2.jar'):
                    meta=mod_info(f)
                    name=meta['mod']
                    need(name not in mods or mods[name]==meta,name)
                    mods[name]=meta;deps.append(name)
            export['dependencies']=sorted(deps)
        if key=='corner' and any(t.startswith('CORNER layout=') for t in run['phases']['corner']['log']):
            write(out/'corner.json',dict(sha256=actual,groups=corner_summary(run['phases']['corner']['log'])))
        if key=='crowd':
            raw=(d/'solo/timings.csv').read_bytes()
            result['performance']=perf(run['phases']['crowd']['log'],raw)
            result['timings']=sha(raw)
            (out/'timings.csv.gz').write_bytes(gzip.compress(raw,mtime=0))
        if key=='upgrade11':run['savedClock']=saved_clock(d)
        if key in PUBLIC_SHA:
            for name in ('before-world','before-config'):
                files=sorted((d/name).rglob('*'))
                run[name]=len([p for p in files if p.is_file()])
                need(run[name]>0,'rollback folder')
        result['runs'][key]=run
    with ZipFile(old) as a,ZipFile(jar) as b:
        def sounds(z):
            return {n:sha(z.read(n)) for n in z.namelist() if n.endswith(('.ogg','/sounds.json'))}
        need(sounds(a)==sounds(b),'unchanged audio')
        result['unchangedAudio']=sounds(b)
    print('valid',len(candidates),'unpassed',failed)
    write(out/'refits.json',result)
    return result

SOURCES=('RF2_Armory','RF2_Reticles','hud','RF2_Workshop')

def tree(folder):
    return {p.relative_to(folder).as_posix():digest(p) for sub in sorted(SOURCES)
            for p in sorted((folder/sub).rglob('*')) if p.is_file() and '__pycache__' not in p.parts}

def independent(root,path,version):
    need(root.resolve()!=path.resolve(),'separate regenerated project required')
    old=tree(root);new=tree(path)
    mismatch=sorted(key for key in old.keys()|new.keys() if old.get(key)!=new.get(key))
    name='RF2-Armory-'+version+'.jar'
    a=digest(root/name);b=digest(path/name)
    need(a==b and not mismatch,'regeneration drift '+str(mismatch[:8]))
    totals={sub:sum(name.startswith(sub+'/') for name in new) for sub in SOURCES}
    need(min(totals.values())>0,'empty source folder')
    write(root/('validation-'+version)/'rebuild.json',
          dict(version=version,sha256=a,rebuild=b,diff=mismatch,folders=totals,files=new))

def source_checks(root,folder):
    # Run the actual checkers in clean interpreters. Never regenerate into the
    # user's checked-out tree, and never accept a count in place of the report.
    import subprocess
    import sys
    import tempfile
    checks={'check_armory':'pack','field_locale_check':'locale','field_workshop_check':'workshop',
            'field_spider_check':'spider','field_linkage_check':'linkage','check_field_geometry':None}
    with tempfile.TemporaryDirectory(prefix='rf2-offline-check-') as tmp:
        for tool,out in checks.items():
            args=[sys.executable,'-B','-X','utf8',str(root/'tools'/(tool+'.py'))]
            if out:
                dest=Path(tmp)/(out+'.json')
                args.append(str(dest))
            process=subprocess.run(args,cwd=root,text=True,encoding='utf8',errors='replace',capture_output=True,timeout=180)
            need(process.returncode==0,(tool,process.stdout[-520:],process.stderr[-740:]))
            if out:need(load(dest)==load(folder/dest.name),'current report '+out)
            print('checked',tool,flush=True)

def verify(root=ROOT,version=None,partial=False,resources=True):
    if version is None:version=load(root/'RF2_Armory/assets/rf2/gunpack_info.json')['version']
    from field_combat import defaults_toml
    import field_ui_check as ui
    focused=version==ui.VERSION
    base='RF2-Armory-'+version
    jar=root/(base+'.jar')
    actual=digest(jar)
    folder=root/('validation-'+version)
    def report(key):return load(folder/(key+'.json'))
    r=report('refits')
    need((r['version'],r['sha256'],r['previous'],r['forge'],r['wan'])==(version,actual,OLD,FORGE,False),'evidence build')
    need(r['dependencies']['tacz']['version']=='1.2.0-hotfix','TaCZ tested version')
    for name,ver in [('ftbteams','2001.3.2'),('taczcsbot','1.2.26'),('tacz_armory','1.8.83')]:
        if not partial or name in r['dependencies']:need(r['dependencies'][name]['version']==ver,name)
    runs=r['runs']
    required={'ward','ward+film','compact','ward+jei','pocket+locales','panels','loadout+bot+locales',
              'bench','rapid','prices','bank','twins','kit+ysm','lanes','handover+jei',
              'network+delay80+transfers','network+ftb+transfers','fuse','fuse4','fuse10','fuse120','corner','contact','falling','kit','sightline',
              'upgrade11','network','network+delay80','network+ftb','oldclient','oldserver','crowd',
              'range','salvo','balance','balanceoff','saved+holes','cover+holes','perforation+holes','pair+bot+chunks+ftb+holes','pair+ap+ftb'}
    for bot in ('bot','ap'):
        required.update(name+'+'+bot+'+ftb' for name in ('arsenal','spider','modes','network'))
        required.add('wall+'+bot+'+ftb+holes+settings')
    if focused:
        # Include actual dual hardware, forecast, persistence and protocol tests.
        required=ui.REQUIRED
        ui.verify_scope(root,folder,jar,report,need,sha)
    need(partial or not required-set(runs),sorted(required-set(runs)))
    def log(key,phase=None):
        return '\n'.join(line for name,probe in runs[key]['phases'].items() if phase is None or phase==name for line in probe['log'])
    def has(key,*texts,phase=None):
        if key not in runs and (partial or focused and key not in required):return
        proof=log(key,phase)
        for text in texts:need(text in proof,(key,text))
    for key,run in runs.items():
        kind=run['case']
        if focused:ui.verify_run(key,kind,run['options'],has)
        if kind=='botimpact':
            series=re.findall(r'(?m)^ARENA impact=(\d+) first=(-?\d+) flight=(\d+) loss=([\d.]+)',log(key))
            need([(int(i),int(w),int(t),float(hp)>0) for i,w,t,hp in series]==
                 [(0,-1,7,True),(1,6,11,True),(2,6,26,False),(3,6,11,True),(4,6,11,True)],key)
        if kind=='impact':
            witness=log(key)
            rows=re.findall(r'(?m)^CONTACT ([a-z-]+) flight=(\d+) first=(-?\d+) at=\(([^)]+)\) damage=([\d.]+) hits=(\d+)$',witness)
            expected={'short-direct':(7,-1,1),'short-bank':(11,6,1),'two-faces':(10,6,1),'cover':(44,6,0),
                      'shield':(26,6,0),'switch':(11,6,1),'moving':(11,6,1),'roll':(4,1,1),
                      'nearest':(10,6,1),'invulnerable':(26,6,0),'shield-off':(11,6,1),'switch-back':(44,6,0)}
            need(len(rows)==len(expected) and set(row[0] for row in rows)==set(expected),'contact series')
            for label,t,f,point,loss,count in rows:
                need((int(t),int(f),int(count))==expected[label] and (float(loss)>0)==(count=='1'),label)
                if label=='roll':need(0<float(point.split(',')[1])<=.099,'low contact')
            for scene,age,first in ((0,7,-1),(1,11,6)):
                has(key,f'IMPACT scene={scene} flight={age} bank={first}')
        if kind=='travel':ui.travel(run['phases']['travel']['log'])
        if kind in ('guide','guide4'):ui.measurements(run['phases'],kind)
        if kind=='rotor':ui.rotation(run['phases']['rotor']['log'])
        if kind=='hands':ui.handoff(run['phases']['hands']['log'],'ysm' in run['options'])
        if kind=='network' and 'transfers' in run['options']:ui.observer(run['phases']['viewer-bravo']['log'])
        if key in ('guide+shader+ysm','drums+shader+ysm','rotor+shader+ysm','station+shader+ysm'):
            need(run['phases'][kind].get('shader',{}).get('sha256')=='f41db92acc585fe9ffe0cc124d6ecaea27cef9ded91129ebc2a8e60226947b2c','Bliss shader and active pipeline')
            need({'oculus','embeddium','yes_steve_model'}<=set(run['exports']['solo']['dependencies']),'shader mods')
        need(key=='+'.join([kind]+sorted(run['options'])),key)
        need(set(run['phases'])==PARTS.get(kind,{kind}),key)
        for step,probe in run['phases'].items():
            stable=step in LEGACY.get(kind,set())
            need(probe['sha256']==((previous_sha(kind)) if stable else actual) and probe['forge']==FORGE,(key,step,'binary'))
            if kind in ('oldclient','oldserver') and step=='dedicated':
                need(not probe['joined'],'mismatched client joined')
            else:
                need(probe['checks'] and 'PASS' in probe['log'] and not any(l.startswith('FAIL') for l in probe['log']),(key,step,'completion'))
            need(probe['side'] in run['exports'],(key,step,'missing device'))
        for side,exp in run['exports'].items():
            old=(kind=='oldserver' and side=='server' or kind=='oldclient' and side=='viewerA')
            need(exp['jar']==(PEER_SHA if old else actual) and exp['files']==(241 if old else 243),(key,side))
            deps=exp['dependencies']
            need('tacz' in deps and all(n in r['dependencies'] for n in deps),key)
            for flag,mod in [('ftb','ftbteams'),('bot','taczcsbot'),('ap','tacz_armory'),('jei','jei'),('ysm','yes_steve_model'),('chunks','ftbchunks'),('holes','visceral_block_holes')]:
                need((flag in run['options'])==(mod in deps),(key,side,flag))
        if kind in ('oldclient','oldserver'):
            need(any(p['rejected'] for p in run['phases'].values()),'RF2 protocol not rejected')
            has(key,'net.minecraftforge.client.gui.ModMismatchDisconnectedScreen')
        if kind=='network':
            has(key,'shared table both fitted once','B return once despite replay','offline ally stood on panel',
                'offline ally shot collides without damage','offline blast hurt neither ally health nor position',
                'A disconnect/rejoin exactly one part','single post-swap 20-tick burst','both views dropped + reattached',
                'no duplicates or chain detonations',phase='dedicated')
            for side in ('viewer-bravo','viewer-return'):
                has(key,'bounce ttl','retired after client ticks',phase=side)
                for held in ('true','false'):
                    for k in ('frag_grenade','fire_grenade','shock_grenade','satchel','spider_bomb','spider_bomb_pvp','satchel_contact'):
                        has(key,'saw '+k+' held='+held,phase=side)
            if 'transfers' in run['options']:
                has(key,'allied at arrow release','arrow in flight during transfer','offline owner, changed side arrow destroyed exactly one panel',
                    'alliance restored after login','invoice A timed=0 contact=2 redstone=0 plates=0',
                    'invoice B timed=2 contact=2 redstone=2 plates=2','invoice B timed=0 contact=4 redstone=0 plates=0',
                    'batch replay did not change parts','two named launchers exchanged on server','B firing the transferred fitted launcher',
                    'projectile bounced on protected player above the ground','B short return shot seen and retired on both clients',
                    'RETURN phase=30 delay=20 ack A/B=true/true hits near/far/ally=0/1/0',
                    'RETURN phase=31 delay=20 ack A/B=true/true hits near/far/ally=1/0/0','protected A inside blast radius without displacement',phase='dedicated')
                for side in ('viewer-return','viewer-bravo'):
                    has(key,'transferred launcher matches player','step=30 retired after client ticks','step=31 retired after client ticks',phase=side)
                has(key,'A closes with reply still in flight','A delayed reply kept manual timed at zero',phase='viewer-return')
                has(key,'B explicit switch only',phase='viewer-bravo')
            if 'delay80' in run['options']:
                for side in ('viewer-bravo','dedicated'):
                    has(key,'DELAYED count=',phase=side)
                    latency=float(re.search(r'medianMs=([\d.]+)',log(key,side))[1])
                    need(latency>=79,'80ms one-way delay')
        if kind=='twins':
            has(key,'launcher became a world item before impact','old launcher retained its mode','six shots, one returned part, six explosions')
            shots=[re.search(r'part=(\w+) direct=(\w+) .* duration=(\d+)',row).groups() for row in log(key).splitlines() if row.startswith('twin ')]
            need(len(shots)==6 and [a[2] for a in shots[:4]]==['20','38','38','20'] and shots[4][2]==shots[5][2],'independent launchers')
        if kind=='handover':
            has(key,'Escape leaves timed at zero without fallback','old receipt ignored in reopened page',
                'offhand remained timed','no unwanted offer on visit 3','no unwanted offer on visit 4',
                'insufficient resources disable confirm','late result after Escape kept timed slot',
                'newer preference wins over stale switch','part crafted with no launcher',
                'slot change disables stale preview','second launcher reverted with one part',
                'two distinct stacks of the same name, mode and ammo','identical launchers, only second slot fitted',
                'two identical launchers kept one loose part')
        if kind=='kit':
            has(key,'paired Nano MP after packets 6/3','shells rf2:shotgun 4/2','idle spider returned to bag spider_bomb_pvp')
        if kind=='lanes':has(key,'lane 0 delay=38','lane 1 delay=20','both visible blasts')
        if kind=='pair':
            has(key,'human opponent can trip panel','monster filter excludes human opponents',
                'server PvP off protects opponent','scoreboard friendly fire off overrides RF2',
                'ally standing on active panel while protected','ally sets off charge when allowed')
            for label in ('FTB','scoreboard'):
                for d in ('true','false'):
                    for b in ('true','false'):has(key,label+' touch direct='+d+' blast='+b)
                    for weapon in ('melee','arrow','TaCZ'):has(key,label+' '+weapon+' safe='+d)
                ids=re.findall('RAY '+label+r' target=(\d+) wanted=(\d+)',log(key,'host'))
                need(len(ids)==4 and all(x==y for x,y in ids),label+' actual TaCZ collision '+key)
        if kind=='modes':
            has(key,'FTB team lookup','contact bot affiliations','same-tick switch invalidates unloaded and airborne only',
                'live infection','demolition settlement removal','new bomb round disarmed previous device')
            if 'ap' in run['options']:has(key,'BR revived fighter')
            for d in ['true','false']:
                for b in ['true','false']:has(key,'bot direct='+d+' blast='+b)
        if kind in ('ward','compact','pocket'):
            # Filming splits the drag across rendered frames. Both checks require turn < -.1.
            rotation='drag took effect' if 'film' in run['options'] else 'rotate preview'
            has(key,'dedicated tab 14 weapons, 3 ammo, 7 throwables, 2 modules, table','old TaCZ tabs 0, search 28',
                'preview isolated from real launcher','zoom in on model',rotation,'preview reset','client fitted Alpha only',
                'original recipe preserved on return','native material counts refreshed on return','client converted final batch')
            if kind!='pocket':has(key,'ADS physically raised 1.0')
            if 'jei' in run['options']:has(key,'JEI one listing per weapon and part','JEI lookup rf2_reticles:refit results=1')
        if kind=='modules':
            need(log(key).count('MODULE stage=')==16,'all module UI steps')
            for scene in ('guide','unfit'):
                need(set(re.findall(r'LOCAL '+scene+r' (\w+) UI=534x300',log(key)))==LOCALES,(key,scene))
        elif 'locales' in run['options']:
            for scene in ('install','convert','handover') if kind=='pocket' else ('list',):
                need(set(re.findall(r'LOCAL '+scene+r' (\w+) UI=320x240',log(key)))==LOCALES,(key,scene))
    has('bench','one fuse and an exact bill','rename invalidates preview','Alpha only','no drop on full',
        'restore NBT name, ammo, mode and count','one fuse transferred to Bravo','no room rollback',
        'merge exactly into a full inventory','missing one refuses whole batch','old request cannot take over','removed table rejected')
    has('contact','RECLAIM timed=false contact=false','nearby blast rejected','stock 70 ticks','ordinary arrow disables',
        'native TaCZ pistol disables','bullet outside silhouette misses','no mid-air detonation','second drop unarmed',
        'swept crossing, no chain','solid partition ignored','owner does not block enemy','mounted contact spent one')
    has('falling','fall UUID and downward motion preserved','one device reattached after restart','one burst on new surface only')
    has('kit','shells rf2:shotgun 4/2','paired Nano MP after packets 6/3')
    has('sightline','Nano MP ADS 1.0')
    has('loadout+bot+locales','inventory removed timed row','inventory reorder cannot confirm a different row',
        'rebound mouse hold','explicit click equipped new kind','hand item hides HUD and blocks selector','mounted tap throws exactly one contact')
    for key,stock,quick in [('fuse',38,20),('fuse4',4,2),('fuse10',10,5),('fuse120',120,63)]:
        if key not in runs and (partial or focused and key not in required):continue
        has(key,f'server timers {stock}/{quick}','one explosion per projectile with no timer reset')
        fired=re.findall(r'(?m)^launch ([012]) fired=(\d+) first=(-?\d+) blast=(\d+) (delay|impactTicks)=(\d+)$',log(key))
        need([int(f[0]) for f in fired]==[0,1,2],key+' native shots')
        for idx,shot,hit,burst,field,elapsed in fired:
            idx,shot,hit,burst,elapsed=map(int,(idx,shot,hit,burst,elapsed))
            if idx==2:
                need(field=='impactTicks' and hit==-1 and 0<burst-shot==elapsed<14,key+' direct')
            else:
                need(field=='delay' and hit>shot and burst-hit==elapsed==(quick if idx==0 else stock),key+' bounce')
        rows=re.findall(r'matched id=(\d+) launch=(\d+) contact=(\d+) burst=(\d+)',log(key))
        need(len(rows)==26 and len({row[0] for row in rows})==26,'13 matched pairs')
        for i,f,c,b in rows:
            need(int(b)-int(c)==(quick if int(i)%2 else stock) and int(c)>int(f) and (int(i)<24 or int(c)-int(f)>20),key)
    if 'corner' in runs:
        rows=re.findall(r'ELBOW (\d+) quick=(\d) fired=(\d+) first=(\d+) burst=(\d+)',log('corner'))
        need(len(rows)==20 or partial and len(rows)==10,'corner trial count')
        for i,short,f,c,b in rows:
            limit=20 if short=='1' else 38
            tag=re.search(r'(?m)^ELBOW '+i+r' .* body=(true|false)$',log('corner'))
            body=tag and tag[1]=='true'
            age=int(b)-int(c)
            need(int(c)>int(f) and (0<age<=limit if body else age==limit),i)
            if focused:need(tag and body==(int(i) in (14,16,18)),'body control '+i)
        if len(rows)==20:
            need(report('corner')==dict(sha256=actual,groups=corner_summary(log('corner').splitlines())),'measured burst points')
        has('corner','entity first contact in air detonated immediately' if focused else 'entity started full 20 ticks','low slide kept 38 ticks','cancelled hit did not start a timer')
    for case in PUBLIC_SHA.keys() & runs.keys():
        need(all(runs[case][name]>0 for name in ('before-world','before-config')),case+' backup')
    if 'upgrade' in runs:
        has('upgrade','stable override 7.75',phase='legacy')
        has('upgrade','preserved 1.0.0 override damage 7.75','nano bounce on ally',phase='upgrade-range')
    if 'upgrade11' in runs:
        old=log('upgrade11','legacy11');mid=log('upgrade11','migrate');last=log('upgrade11','revisit')
        one=re.search(r'Legacy11 (\w+) side=2 remaining=(\d+)',old)
        load_clock=re.search(r'OLDLOADED (\w+) side=2 remaining=(\d+) clock=(\d+)',mid)
        two=re.search(r'OLDBURST (\w+) clock=(\d+) elapsed=(\d+)',mid)
        saved=runs['upgrade11']['savedClock']
        need(one and load_clock and two and one[1]==load_clock[1]==two[1] and saved['side']==2
             and re.fullmatch(r'[0-9a-f]{64}',saved['chunk']),'old satchel UUID and face')
        need(16<saved['remaining']<=int(one[2])<64 and
             saved['remaining']==int(load_clock[2])==int(two[3])==int(two[2])-int(load_clock[3]),
             'satchel timer on disk == on reload == elapsed ticks')
        need('DETONATION '+re.search(r'DEPLOYED (\w+)',mid)[1] in last,'restored contact charge UUID')
        has('upgrade11','Legacy11 survival',phase='legacy11')
        has('upgrade11','survival world retained','one loose fuse before fitting','survival fit consumed one fuse',phase='migrate')
        has('upgrade11','survival world retained','no loose duplicate','persisted launcher returns one','survival contact still active',phase='revisit')
    if 'crowd' in runs:
        has('crowd','all 640 supports and independent targets')
        raw=gzip.decompress((folder/'timings.csv.gz').read_bytes())
        need(sha(raw)==r['timings'] and perf(log('crowd').splitlines(),raw)==r['performance'],'40,800 measured ticks')
    pack=report('pack');tests=pack['tests']
    need(pack['version']==version and pack['sha256']==actual and not pack['errors'] and not pack['notes'],'pack validation')
    for k,n in dict(creative=14,creativeTab=28,throwables=7,parts=2,cores=1,armoryRecipes=30,ammoRecipes=16,recipeOptions=33,conversions=1,profiles=16).items():
        need(tests[k]==n,k)
    need(pack['distance']['faces']==15 and pack['distance']['cuboids']==6,'distance model')
    need(pack['models']['nano_gl']['cuboids']==341 and pack['models']['nano_gl']['size']==[512,512],'launcher model')
    locale=report('locale')
    need(set(locale['languages'])==LOCALES and locale['perLanguage']==(153 if focused else 169),'locale coverage')
    need(len(report('workshop'))==21 and len(report('spider'))==23 and report('linkage')['legs']==3,'models')
    server=tomllib.loads(defaults_toml())
    need(not server['satchel']['monstersOnly'] and sum(map(len,server.values()))==18,'defaults')
    with ZipFile(jar) as z:
        names=z.namelist()
        need(not z.testzip() and len(names)==len(set(names)),'archive integrity')
        need(not any(n.startswith(('localqa/','localqa.','tests/','assets/tacz/')) for n in names),'test or dependency assets')
        need(len(r['unchangedAudio'])==58 and all(sha(z.read(n))==s for n,s in r['unchangedAudio'].items()),'audio hashes')
        need(sum(n.startswith('packs/rf2_armory/') and not n.endswith('/') for n in names)==243,'export file count')
        for n in LOCALES:
            info=json.loads(z.read('packs/rf2_armory/assets/rf2/lang/'+n+'.json'))
            need(re.findall('[0-9]+',info['pack.rf2.desc'])==['2','14','7'],n)
    for key,suffix,count in [('editor','整合包编辑器',7),('guide','速查',2),('design','武器设计与改装准则',5)]:
        proof=report(key)
        need(proof['page']==key and proof['sha256']==actual and proof['version']==version and len(proof['cases'])>=count,key)
        need(proof['html']==digest(root/(base+'-'+suffix+'.html')),key+' file')
    traces=report('traces')
    need(traces[version]['sha256']==actual and len(traces[version]['rows'])==12 and len(traces['matched'])==12,'trajectory')
    for row in traces['matched']:
        a,b=row['standard'],row['short']
        need(len(a)==38 and len(b)==20 and a[:20]==b,'path changed')
    if not partial:
        build=report('rebuild')
        need(build['sha256']==actual==build['rebuild'] and build['diff']==[],'byte-identical rebuild')
        if not focused or 'corner' in runs:need(log('corner').count('CORNER layout=')==2,'both target layouts')
        need(build['folders']=={'RF2_Armory':243,'RF2_Reticles':(175 if focused else 160),'hud':28,'RF2_Workshop':21},'regenerated folders')
        if focused:need('RF2_Reticles/src/rf2/reticles/DrumGrip.java' in build['files'],'missing support-hand source')
        need(build['files']==tree(root),'mismatched production or workshop sources')
        if resources:source_checks(root,folder)
    print(version,'verified' if not partial else 'partial',len(runs),'scenarios',sum(len(t['phases']) for t in runs.values()),'logs',len(r['dependencies']),'dependencies')
    print('JAR SHA256',actual)
    if partial:print('Not yet recorded',sorted(required-set(runs)))
    return r

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--collect',type=Path,help='Folder with RF2-forge-???????? fixtures')
    parser.add_argument('--collect-only',action='store_true',help='Write raw evidence before rendering the matching pages. Does not verify the release.')
    parser.add_argument('--regenerated',type=Path,help='Independent model and JAR rebuild to compare')
    parser.add_argument('--previous',type=Path,help='Unmodified 1.1.0-beta.6 JAR')
    parser.add_argument('--partial',action='store_true',help='Allow missing scenarios during testing')
    options=parser.parse_args()
    version=load(ROOT/'RF2_Armory/assets/rf2/gunpack_info.json')['version']
    if options.collect_only and (not options.collect or options.partial):
        parser.error('--collect-only requires --collect and cannot be combined with --partial')
    if options.regenerated:independent(ROOT,options.regenerated,version)
    if options.collect:
        need(options.previous is not None,'--previous')
        collect(ROOT,options.collect,version,options.previous)
    if options.collect_only:
        print('Collected evidence only. Render the pages, then run field_refit_check.py without flags to verify the release.')
    else:
        verify(ROOT,version,options.partial)
