"""Refit station, Nano GL and regression checks. No old gameplay log counts as a fresh run."""
from hashlib import sha256
from pathlib import Path
from zipfile import ZipFile
import json
from math import cos, degrees, dist, isfinite, radians, sin
import re

VERSION='1.2.0'
PARENT='1.2.0-alpha.7'
REQUIRED={
    'upgrade','upgrade11','upgrade6','station','station+shader+ysm',
    'kit','balance','falling','modes+bot+ftb','modes+ap+ftb','spider+bot+ftb','spider+ap+ftb',
    'cover+holes','pressure+holes',
    'impact+film','botimpact+bot','botimpact+ap','range','range+ignore','fuse4','fuse10','fuse120','salvo',
    'hands','hands+ysm','rotor','rotor+shader+ysm','travel','rack','drums','drums+shader+ysm','guide','guide4','guide+shader+ysm','carry','modules+locales','oldclient','oldserver',
    'batch','batchsmall+jei','loadout','loadout+ap','loadout+bot+locales','bench','pocket+locales',
    'ward','ward+jei','compact','handover+jei','rapid','prices','twins','bank','fuse','contact',
    'panels','corner','dense','network+delay80+transfers','network+ftb+transfers'
}

def verify_scope(root,folder,jar,report,need,sha):
    baseline=json.loads((root/('validation-'+PARENT)/'refits.json').read_text('utf8'))
    previous=report('changes')
    need(previous['previous']==baseline['sha256'] and previous['sha256']==sha(jar.read_bytes()),'UI reference versions')
    old=previous['previousEntries']
    with ZipFile(jar) as z:
        current={name:sha(z.read(name)) for name in z.namelist()}
    changed=sorted(k for k in current.keys()|old.keys() if old.get(k)!=current.get(k))
    need(changed==previous['changed'],'change evidence')
    base='packs/rf2_armory/'
    names={'META-INF/mods.toml',base+'assets/rf2/gunpack_info.json',
           'rf2/reticles/APBounce.class','rf2/reticles/APBounce$Impact.class','rf2/reticles/mixin/APRound.class'}
    need(len(old)==567 and old.keys()==current.keys(),'unchanged JAR inventory')
    need(names==set(changed),'only bounce and impact code plus version stamps may change')
    release=report('stable')
    alpha=json.loads((root/'validation-1.2.0-alpha.8/refits.json').read_text('utf8'))
    need(release['previous']==alpha['sha256'] and release['sha256']==previous['sha256'],'release witness')
    witness=release['previousEntries']
    changed_final=sorted(k for k in current.keys()|witness.keys() if witness.get(k)!=current.get(k))
    need(old.keys()==witness.keys() and changed_final==sorted(release['changes'])==
         ['META-INF/mods.toml',base+'assets/rf2/gunpack_info.json'],'stable build contains metadata changes only')
    with ZipFile(jar) as z:
        table=json.loads(z.read(base+'assets/rf2/geo_models/block/armory.json'))['minecraft:geometry'][0]
        by={b['name']:b for b in table['bones']}
        d=table['description']
        need(d['texture_width']==d['texture_height']==1024,'shared 1024 atlas')
        need(len(by['rf2_refit']['cubes'])==13 and by['rf2_refit_crt_illuminated']['parent']=='rf2_refit','wrench and display structure')
        stock=by['rf2_terminal_illuminated']['cubes'][0]
        new=by['rf2_refit_crt_illuminated']['cubes'][0]
        for k in ('pivot','rotation','origin','size'):need(stock[k]==new[k],'CRT alignment '+k)
        need(stock['uv']['north']['uv_size']==new['uv']['north']['uv_size']==[144,84]
             and stock['uv']['north']['uv']!=new['uv']['north']['uv'],'distinct CRT screens')
        need(sum(len(b.get('cubes',[])) for b in by.values())==313,'299 base + 13 tool + one alternative CRT')
        need(sum(k.startswith('rf2/reticles/RefitCore') for k in z.namelist())==4,'core presence')
        need(z.read('rf2/reticles/DualPistols.class').find(b'\x00\x0213')>=0,'protocol 13')
    with ZipFile(jar) as z:
        model=json.loads(z.read(base+'assets/rf2/geo_models/gun/nano_gl.json'))['minecraft:geometry'][0]
        bones={b['name']:b for b in model['bones']}
        for node in ('rf2_drum_carrier','rf2_drum_gate','additional_magazine','rf2_payload'):
            need(bones[node]['pivot']==bones['magazine']['pivot'],node)
        need(bones['magazine']['parent']=='rf2_drum_carrier' and not bones['additional_magazine'].get('cubes'),
             'spare uses the existing drum geometry')
        def subtree(key):
            yield from bones[key].get('cubes',())
            for n,b in bones.items():
                if b.get('parent')==key:yield from subtree(n)
        for name,cubes,faces in [('root',341,1768),('magazine',64,312),('rf2_rotor',20,80),('rf2_payload',6,6)]:
            group=list(subtree(name))
            need(len(group)==cubes and sum(len(c['uv']) for c in group)==faces,name+' render budget')
        inserts=[bones['rf2_chamber_'+str(i)] for i in range(6)]
        need(all(b['parent']=='rf2_carousel' and len(b['cubes'])==1 and len(b['cubes'][0]['uv'])==1 for b in inserts)
             and all(b['cubes'][0]['uv']==inserts[0]['cubes'][0]['uv'] for b in inserts),'six bases, one UV rectangle')
        tracks=json.loads(z.read(base+'assets/rf2/animations/nano_gl.animation.json'))['animations']
        need('magazine' not in tracks['shoot']['bones'],'stationary magazine casing')
        need(bones['rf2_rotor']['parent']=='magazine' and bones['rf2_carousel']['parent']=='rf2_payload','drive hierarchy')
        axis=bones['rf2_rotor']['pivot']
        need(axis==bones['rf2_carousel']['pivot']==[0,2.27,-2.55],'common axle')
        rim=[c for c in bones['rf2_rotor']['cubes'] if 0 in c['size']]
        need(len(rim)==6,'empty sockets')
        for i,b in enumerate(inserts):
            x,y,z=b['cubes'][0]['pivot']
            a=radians(150+60*i)
            need(b['pivot']==axis and dist([x,y],[1.22*cos(a),axis[1]+1.22*sin(a)])<.00001,'bore radius')
            need(any(c['pivot'][:2]==[x,y] and -2.56<c['pivot'][2]<z<-2.541 for c in rim),'seat/base register')
            a=radians((5-i)*60)
            need(dist([x*cos(a)-(y-axis[1])*sin(a),x*sin(a)+(y-axis[1])*cos(a)],[0,1.22])<.00001,'next shell at twelve')
        for name in ('reload_empty','reload_tactical'):
            track=tracks[name]
            need(track['animation_length']==2.62,'original duration')
            frames=track['bones']
            gates=list(frames['rf2_drum_gate']['position'].values())
            need(gates[0]==gates[-1]==[0,0,0] and ([1,0,0] in gates)==(name=='reload_empty'),'only empties overlap')
            for bone in ('magazine','additional_magazine','rf2_action','rf2_drum_gate'):
                for curve in frames[bone].values():
                    need(list(curve.values())[-1]==[0,0,0],name+' '+bone+' returns to zero')
            for channel in ('rotation','position'):
                def seat(b):
                    return {k:v for k,v in frames[b][channel].items() if float(k)>=1.89}
                need(seat('magazine')==seat('additional_magazine') and len(seat('magazine'))>=5,'seated continuity')
    source=root/'RF2_Reticles/src/rf2/reticles'
    need('MAKE, FIT, REMOVE, CONVERT, MAKE_GUIDE, FIT_GUIDE, REMOVE_GUIDE;' in (source/'Refit.java').read_text('utf8'),'session order')
    need('NanoGuide' not in (source/'APBounce.java').read_text('utf8') and 'rf2/reticles/NanoFuse.class' not in changed,'original fuse independent')
    for name in ('data/guns/nano_gl','index/guns/nano_gl'):
        key=base+'data/rf2/'+name+'.json'
        need(old[key]==current[key],'base launch data')
    lang=root/'RF2_Reticles/resources/assets/rf2_reticles/lang'
    retired='controls cancel force same remain ok.convert ok.fit ok.remove ok.make sensorhint retained compare tofit mounted done.make done.convert done.fit done.remove review main_slot offhand hotbar_slot pack_slot'.split()
    for path in lang.glob('*.json'):
        messages=json.loads(path.read_text('utf8'))
        need(all('screen.rf2_reticles.'+key not in messages for key in retired),path.name)
        need('screen.rf2_reticles.remove' in messages and 'screen.rf2_reticles.confirm' in messages and 'screen.rf2_reticles.max' in messages,path.name)
        if path.stem=='zh_cn':
            need(messages['screen.rf2_reticles.confirm']=='确认' and messages['screen.rf2_reticles.max']=='最大','Chinese labels')

def measurements(phases,kind):
    """Join the pre-shot client sample with the subsequent unsteered server shot."""
    rows={};samples=None;aims={};fired={}
    def point(line,field):
        text=re.search(r'\b'+field+r'=\(([^)]+)\)',line)
        if not text:raise ValueError('missing '+field+' '+line)
        xyz=tuple(map(float,text[1].split(',')))
        if len(xyz)!=3 or not all(map(isfinite,xyz)):raise ValueError('invalid point '+line)
        return xyz
    for line in phases[kind]['log']:
        if re.match(r'^SIGHT (wall|floor|corner)-(both|module) ',line):
            key=line.split()[1]
            if key in aims:raise ValueError('duplicate aim '+key)
            aims[key]=(point(line,'eye'),point(line,'velocity'),point(line,'point'))
        elif line.startswith('SHOT '):
            key=line.split()[1]
            if key not in aims or key in fired:raise ValueError('no unique pre-shot aim '+key)
            fired[key]=point(line,'expected')
        if line.startswith("FLIGHT "):
            _,key,*parts=line.split()
            if key in rows:raise ValueError('duplicate flight '+key)
            v={k:float(n) for k,n in (p.split('=',1) for p in parts)}
            duration=(2 if key.endswith('-both') else 4) if kind=='guide4' else (20 if key.endswith('-both') else 38)
            if not (v['liveTick']==v['matchedTick']>0 and v['predictedTick']>0 and v['fuse']==duration
                    and 0<=v['replay']<.001 and 0<=v['tail']<.001 and 0<v['length']<=4.40001 and
                    0<=v['marker']<96 and 1<v['nodes']<=duration+1):
                raise ValueError('bad flight data '+line)
            eye,_,marker=aims[key]
            v['distance']=dist(eye,marker)
            # The server replays the shot with the actual randomized velocity. The
            # triangle inequality bounds how far the logged pre-shot error can differ.
            if not (0<v['distance']<=96.1 and abs(dist(marker,fired[key])-v['marker'])<=v['replay']+1e-6):
                raise ValueError('unmatched pre-shot estimate '+line)
            rows[key]=v
        elif line.startswith("FORECAST "):
            samples={k:int(n) for k,n in (p.split('=',1) for p in line.split()[1:])}
    if not (samples and samples['samples']==256 and 0<samples['medianNs']<=samples['p95Ns']):
        raise ValueError('no client measurement '+kind)
    if set(rows)!={scene+kit for scene in ['wall','floor','corner'] for kit in ['-module','-both']}:
        raise ValueError('incomplete flight set')
    for scene in ['wall','floor','corner']:
        a,b=(rows[scene+kit] for kit in ('-module','-both'))
        if aims[scene+'-module']!=aims[scene+'-both']:raise ValueError('fuse shifted first contact '+scene)
        if a['predictedTick']!=b['predictedTick'] or (kind=='guide4' and a['length']<=b['length']):
            raise ValueError('unequal contact time or missing cutoff '+scene)
    return dict(shots=rows,cost=samples)

TRAVEL=('hover','left','right','up','down','diagonal','forward','walk')
def travel(rows,baseline=False):
    """Read actual screen/impact distances and isolate velocity bias from frame interpolation."""
    result={}
    for line in rows:
        if not line.startswith('MOVE '):continue
        name=line.split()[1]
        fields={k:float(v) for k,v in re.findall(r'(\w+)=([-+0-9.Ee]+)',line)}
        if set(fields)!={'local','server','velocityDelta','visible','shift','sameEye','axis','withClient','actual','ticks'}:
            raise ValueError('missing move evidence '+line)
        if name in result or any(not isfinite(v) or v<0 for v in fields.values()):raise ValueError(line)
        if fields['actual']>=.001 or not fields['ticks'] or (name!='hover' and fields['local']<=.07):raise ValueError(line)
        if not baseline:
            if fields['velocityDelta']>=.00001 or fields['visible']>=1.5:raise ValueError('velocity bias '+name)
            if name not in ('hover','walk') and fields['sameEye']>=min(.55,fields['withClient']):
                raise ValueError('moving shot '+name)
        result[name]=fields
    if set(result)!=set(TRAVEL):raise ValueError('incomplete movement coverage')
    return result

def spin_data(rows):
    times={};frames={}
    for line in rows:
        if line.startswith('SPIN '):
            _,k,ms,s,n,mask,a,b,c,view,render=line.split()
            if render=='true':
                frames[int(k)]=(int(ms),int(s),int(n),int(mask),degrees(float(a)),degrees(float(b)),degrees(float(c)),view)
        if line.startswith('TRIGGER '):
            _,s,ms,count=line.split()
            if int(s) in times:raise ValueError(line)
            times[int(s)]=(int(ms.split('=')[1]),int(count.split('=')[1]))
    return frames,times

def rotation(rows):
    """State of the rendered hardware, read by a geometry-free child of the carousel."""
    frames,times=spin_data(rows)
    expected=[6,5,4,3,2,1,3,2,1,6,5]
    if [n for ms,n in times.values()]!=expected or not frames:raise ValueError('drum sequence')
    attempts=[list(map(int,l.split()[1:4])) for l in rows if l.startswith('DEBIT ')]
    if attempts!=[[i,n,n-1] for i,n in enumerate(expected[:9],1)]:raise ValueError('survival debits')
    if any(abs(a-b)>.001 or not all(map(isfinite,(a,b,c))) for _,_,_,_,a,b,c,_ in frames.values()):
        raise ValueError('plate and live rounds out of register')
    detail=[]
    for i,(t,n) in times.items():
        step=i if i<=6 else i-6 if i<=9 else i-9
        initial=60*(step-1)
        # The carrier can cross zero between two drums. Compare on the circle.
        def arc(a):return ((-a-initial+180)%360)-180
        old=((1<<n)-1)<<(3 if 7<=i<=9 else 0)
        new=old & ~(1<<(6-step))
        window=[(k,*v) for k,v in frames.items() if -145<=v[0]-t<=700]
        pre=[r for r in window if r[1]<t]
        post=[r for r in window if r[1]>=t and r[3]==n-1]
        if not pre or not post or not all(r[4]==old and abs(arc(r[5]))<.01 for r in pre):
            raise ValueError('prior chamber '+str(i))
        if any(r[4]!=new or abs(r[7])>.001 or r[8]!=('third' if i==8 else 'first') for r in post):
            raise ValueError('wrong seat released or casing moved '+str(i))
        # Check in model space as well as by bit pattern. On the negative-Z
        # face of this model the rendered Z angle is subtracted. No live shell
        # may remain below an empty top socket at a settled, nonempty detent.
        if any(r[4].bit_count()!=n-1 for r in post):
            raise ValueError('live chamber count '+str(i))
        if n>1:
            settled=post[-1][5]
            aligned=[j for j in range(6) if post[-1][4] & (1<<j)
                     and abs((150+60*j-settled-90+180)%360-180)<.01]
            if len(aligned)!=1:raise ValueError('no round aligned with bore '+str(i))
        offsets=[arc(r[5]) for r in post]
        if not (min(offsets)>-.01 and max(offsets)<61.1 and abs(offsets[-1]-60)<.01 and any(2<u<58 for u in offsets)):
            raise ValueError('incomplete sweep '+str(i)+' '+str(offsets))
        if any(x-y>1.1 for x,y in zip(offsets,offsets[1:])):raise ValueError('reversed '+str(i))
        mid=min(post,key=lambda r:abs(arc(r[5])-30))
        detail.append(dict(shot=i,view=post[-1][-1],loaded=n,mask=new,samples=len(post),angle=round(offsets[-1],3),
                           peak=round(max(offsets),3),start=pre[-1][0],middle=mid[0],end=post[-1][0]))
    seat=next(v[0] for v in frames.values() if v[1]==6 and v[3]==56)
    reload=int(next(l.split()[-1] for l in rows if l.startswith('RELOAD rotor ')))
    cycle=[v for v in frames.values() if seat<=v[0]<times[7][0]]
    if not (450<seat-reload<1250 and {v[2] for v in cycle}=={0,3} and all(v[3]==56 for v in cycle)):
        raise ValueError('three-round reload continuity')
    dry=[v for v in frames.values() if 1020<=v[0]-times[9][0]<=1570]
    if not dry or any(v[2] or v[3] or abs(v[4]+180)>.01 for v in dry):raise ValueError('dry trigger')
    if list(frames.values())[-1][2:4]!=(0,0):raise ValueError('switch to empty gun')
    return dict(turns=detail,frames=len(frames),reload=reload,seat=seat)

def observer(rows):
    """Confirm the full empty-to-partial swap in an independent player's render."""
    states=[]
    counts={1:0,2:0}
    series=[s.split() for s in rows if s.startswith('HANDS remote ')]
    for i,row in enumerate(series):
        _,_,frame,mask,observed,*coords,sleeve=row
        if int(frame)!=i or observed!='true' or sleeve!='true' or len(coords)!=13:
            raise ValueError('missing observer sample')
        if not all(map(isfinite,map(float,coords))):raise ValueError('nonfinite remote pose')
        m=int(mask)
        if not states or states[-1]!=m:states.append(m)
        if m and float(coords[-1])<=.35 and len(states)<4:counts[m]+=1
    if states!=[1,0,2,1] or min(counts.values())<4:
        raise ValueError('observed hand exchange '+str((states,counts)))
    return dict(stow=counts[1],lift=counts[2],frames=len(series))

def handoff(rows,custom=False):
    """Test real support-hand contact, one exchange and return after cancellation."""
    views={}
    for name in ('empty','tactical','third','limited','interrupted'):
        samples=[]
        for line in rows:
            if not line.startswith('HANDS '+name+' '):continue
            a=line.split()[2:]
            if a[2]!='true':continue
            values=[float(x) for x in a[3:-1]]
            if len(values)!=13 or not all(map(isfinite,values)):raise ValueError(line)
            samples.append((int(a[0]),int(a[1]),values[-1],a[-1]=='true',values))
        if len(samples)<34:raise ValueError('missing support hand '+name)
        states=[a[1] for n,a in enumerate(samples) if n==0 or samples[n-1][1]!=a[1]]
        if name=='interrupted':
            if states[-1]!=1 or (not custom and states!=[1]):raise ValueError('support hand after cancellation')
        elif states!=[1,0,2,1]:raise ValueError('double release '+name+' '+str(states))
        held=[k for k,mask,error,valid,_ in samples if mask and valid and error<.35]
        if not custom:
            if any(not v[3] for v in samples):raise ValueError('arm and sleeve differ')
            if name!='interrupted' and max(v[4][3] for v in samples)-min(v[4][3] for v in samples)<1.1:
                raise ValueError('support arm remains fixed')
        if name!='interrupted':
            pickup=[k for k,m,d,v,_ in samples if m==2 and d<.35 and v]
            stow=[k for k,m,d,v,_ in samples if m==1 and d<.35 and v]
            if len(pickup)<2 or len(stow)<2:raise ValueError('no hand contact '+name)
            views[name]=dict(stow=stow[len(stow)//2],lift=pickup[(2*len(pickup))//3],handoff=states,
                             touches=len(held),observed=len(samples))
        else:
            views[name]=dict(handoff=states,observed=len(samples))
    return views

def verify_run(key,kind,options,has):
    if kind=='pressure':
        has(key,'PRESSURE rounds=480 blasts=10 marked=24','stress kept all 24 blocks',
            'PRESSURE rounds=480 blasts=10 marked=0 volume=0 drops=0','all stressed cover recovered')
    if kind=='cover':
        has(key,'cut held before deadline','recovered after 600t','all packs recovered')
    if kind=='balance':
        has(key,'player slow matches preset','sticky-ally staggered','scatter-ally staggered','protected both waves')
    if kind=='spider':
        has(key,'live side switch','spider dealt','shooter=true','owner return does not rearm','empty-hand reclaim')
    if kind=='botimpact':
        has(key,'real bot seats','one blast per arena launch','ARENA impact=2 first=6 flight=26 loss=0.0',
            *(f'settled bot on target {i}' for i in range(5)),*(f'arena collision {i}' for i in range(5)))
    if kind=='impact':
        has(key,'one airborne detonation on body 0','one airborne detonation on body 1',
            'moving target at start of segment','single explosion per launch','game frames',
            *(name+' one impact' for name in ('short-direct','short-bank','two-faces','switch','moving','roll','nearest','shield-off')),
            *(name+' preserved timer and shielding' for name in ('cover','shield','invulnerable','switch-back')))
    if kind=='range':
        has(key,'nano bounce on ally','direct protection independently off','explosions independently off',
            'other pack unchanged','TaCZ ignore='+str('ignore' in options).lower())
    if kind=='salvo':
        has(key,*(f'spent exactly once {i} ticks=' for i in range(8)))
    if kind=='network' and 'transfers' in options:
        has(key,'target left team after wall','shield reversed banked shot',
            'PLAYER impact=34 flight=26 hits=0 retired A/B=true/true',
            'PLAYER impact=35 flight=11 hits=1 retired A/B=true/true',
            'PLAYER impact=36 flight=7 hits=1 retired A/B=true/true',phase='dedicated')
        for side in ('viewer-return','viewer-bravo'):
            has(key,'client bank=true reflected=true','client bank=true reflected=false',
                'client bank=false reflected=false',*(f'step={step} impact retired' for step in (34,35,36)),phase=side)
    if kind=='upgrade6':
        has(key,'alpha.6 saved cross-chunk RF2 bench and dual Nano GL',phase='table6')
        has(key,'alpha.6 bench still present, initially locked, prior gun intact',
            'activated inherited bench from neighboring chunk with one core',phase='retrofit7')
        has(key,'migrated bench reopened with refits and no extra charge',phase='restore7')
    if kind=='station':
        has(key,'3x3 comparator core recipe','one crafted core','all 7 native categories exclude components',
            'owning a core gives no access','all refit requests rejected by locked station',
            'live use charged once and left other bench locked','repeated interaction did not consume a second core',
            'client entry state false','client entry state true','refit screen false','refit screen true',
            'independent adjacent menus','PHOTO station-tool','PHOTO station-pair',phase='station')
        has(key,'core survived server restart only on upgraded table','PHOTO station-reload',
            'recovered tables=1 cores=1 at BlockPos{x=0','recovered tables=1 cores=1 at BlockPos{x=1',
            'recovered tables=1 cores=0','new table at old address starts locked',
            'adventure edit denied without consuming','creative requires a core and keeps it',
            'offhand installs on second half','non-RF2 table left untouched',phase='restation')
    if kind=='bench':has(key,'no native TaCZ fuse route')
    if kind=='network' and 'transfers' in options:
        has(key,'B first opened a locked bench','A paid one core while B kept the same open menu',phase='dedicated')
        has(key,'B locked before upgrade','B cannot click locked area','B received bench model and tab without reopening',phase='viewer-bravo')
    if kind=='travel':
        has(key,'all displaced shots detonated once',*('no added client motion '+k for k in TRAVEL),
            *('visible marker near contact '+k for k in TRAVEL))
    if kind=='rack':
        has(key,'only selected copies and materials changed','empty hotbar cell ignored',
            'all 37 inventory hit boxes','no location tooltip 1','no location tooltip 3',
            'hover reaches unselected gun 1','hover reaches unselected gun 3','no extra page',
            'rack server slot=21 fuse=true guide=false','rack server slot=40 fuse=false guide=true',
            *('rack server slot='+i+' fuse=false guide=false' for i in ('0','2','8')))
    if kind=='rotor':
        has(key,'ROTOR TEST legacy=false','six live shots drained drum','three-round refill after six shots',
            'dry trigger refused','nine triggers nine debits','CREATIVE remaining=4',
            'original launcher still empty after switch','both modules retained on rotor test')
    if kind in ('drums','hands'):
        for mode in ('empty','tactical','third','interrupted','limited'):
            has(key,'server start '+mode,'reload outcome '+mode,'reserve unchanged except feed '+mode,
                'original launcher held '+mode,'independent parts '+mode,'frames '+mode)
            if mode!='interrupted':has(key,'feed timed after seating '+mode)

    if kind in ('guide','guide4'):
        has(key,'six live shots, six explosions','FORECAST samples=256','no hint for hidden first contact over cover',
            'second wall cuts only the visible direction','no prediction after projectile life','empty sky beyond range',
            'unknown chunks remain unloaded','no marker against the camera','reject non-finite input')
        for scene in ('wall','floor','corner'):
            for kit in ('module','both'):
                label=scene+'-'+kit
                has(key,'visibility '+label,'contact and outgoing samples match '+label,'fuse and range bounds '+label)
        if kind=='guide':
            has(key,'active sight suppressed by real cover',*('visibility '+n for n in
                ('bare','fuse','direct','hip','contact','off','third','hidden','restored','long-module','long-both','cover')))
    if kind=='modules':
        has(key,'UI round trip, one of each part, same NBT, offhand unchanged','module exact bill',
            'cross-part tickets cannot spend another item','full inventory rollback for both parts',
            'physical offhand transfer','dual restoration without new tags','no native TaCZ module route','creative dual refit',
            'return to original crafting page','native satchel selected')
    if kind=='carry':
        has(key,'alpha.3 saved four launchers, two with fuses','old launchers intact, two modules added','all four combinations persisted')
    if kind=='ward' and 'jei' in options:
        has(key,'JEI one crafting recipe for short fuse','JEI one crafting recipe for trajectory module',
            'JEI one crafting recipe for refit core','JEI refit recipe visible','JEI lookup minecraft:crafting results=1')
    if kind=='network' and 'transfers' in options:
        has(key,'server recorded module on A only','module saved across reconnect','module followed the physical swap',
            'same-name spares still original after duplicate requests','same-name spares still original after reconnect',phase='dedicated')
        for view in ('viewer-alpha','viewer-bravo','viewer-return'):
            has(key,'local test profile matches server player',phase=view)
        for view in ('viewer-alpha','viewer-bravo'):
            has(key,'selected duplicate in bag','switch invalidates both old offers',
                'rapid rack round trip bound to main hand',phase=view)
        has(key,'A received server sight profile after duplicate install Flight[speed=2.5',phase='viewer-alpha')
        has(key,'no private profile on B before handoff','local guide after transfer B Flight[speed=2.5',phase='viewer-bravo')
        has(key,'local guide after transfer A','remote reload sent from A',
            'step=33 reload settled with three rounds',phase='viewer-return')
        has(key,'remote reload three applied once',phase='dedicated')
        has(key,"other player's empty gun visible",'remote drum handoff 1021 contacts=',
            'step=33 left hand observed at both stages','PHOTO observer-stow','PHOTO observer-lift',phase='viewer-bravo')
    if kind in ('batch','batchsmall'):
        has(key,'old quote ignored, retained rows cannot submit','typing kept focus through quote',
            'no submit while blank','no submit above 16','no submit for zero',
            'MATERIALS count=16 maximum=13','input Enter finishes editing only','one confirmation per quote',
            '13 timed and 1 contact, 12 converted once','empty creative inventory produced 16',
            'no false last timed handover in creative','creative fit and make without costs',
            'creative merge limited to room','stock limits survive mode switch','no conversion on mode change','unchanged screen and angle, fresh preview 1 CONVERT',
            'unchanged screen and angle, fresh preview 3 REMOVE','unchanged screen and angle, fresh preview 4 MAKE',
            'remaining 1 / 51 / 51 displayed with quantity clamped to one','batch input and confirm remain in place 5')
    if kind in ('ward','compact','pocket'):
        has(key,'made a fuse, stayed on its live recipe','fitted model stays visible, removal priced',
            'last pack offers inline switch under the bill','switch preserves original controls and materials',
            'same refit screen after action 5','same refit screen after action 7','same refit screen after action 12')
    if kind=='handover':
        has(key,'fresh two-pack quote without clicking continue','old invoice ignored during repeat',
            'confirmed launcher kept in view for inverse action 3','confirmed launcher kept in view for inverse action 5',
            'second click blocked on fresh REMOVE offer','second click blocked on fresh FIT offer',
            'second click blocked on fresh CONVERT offer','rapid repeated clicks guarded after successful repricing')
    if kind=='dense':
        has(key,'two columns seven entries and total 768','two columns seven entries and total 1024',
            'six additional materials charged once including 768 iron','six unlimited materials grant only requested result')
    if kind=='bench':
        has(key,'largest affordable batch frees a main slot','space capped by partial stack',
            'max disabled with zero room','creative and survival quotes never cross',
            'creative does not require a loose fuse','creative removal restores launcher and returns real fuse',
            'creative unlimited ingredients, output stored, no false handover')
    if kind=='loadout':
        has(key,'close icon cancels without switching','key release stays open','offhand included',
            'category stays anchored 2','category stays anchored 4','pack independently folded','keyboard folds spiders',
            'inventory reorder cannot confirm a different row','mouse up preserves independent fold state',
            'hand item hides HUD and blocks selector','mounted tap throws exactly one contact')
        if 'ap' in options:
            has(key,'AP and RF2 share B by default','fresh AP B opened shop, RF2 selection unchanged',
                'AP moved, RF2 keeps B','AP keeps B, RF2 moved to side button','rebound mouse hold')
    if kind in ('prices','rapid'):
        has(key,'custom module cost on fused offhand','reload retains module','module refunded and recrafted at the new price',
            'fixed timed input and custom amount','live edits invalidate old bill without touching parts',
            'detach ignores current recipe','previous price still active')
    if kind=='network' and 'transfers' in options:
        has(key,'next pair ready without leaving or refreshing','shared table repriced in place 27',
            'shared table repriced in place 28','live launcher after confirmation 1',
            'live launcher after confirmation 2','live launcher after confirmation 7',phase='viewer-bravo')
        for peer in ('viewer-return','viewer-bravo'):
            has(key,'materials retained while quote in flight','newest keystroke supersedes 12 at shared table',
                'independent two-pack bill','quantity retained across peer reply',phase=peer)

def compare(root,parent,candidate=None):
    """Record every earlier JAR entry, including class files, without distributing the earlier binary."""
    def hash_file(p):return sha256(p.read_bytes()).hexdigest()
    def table(jar):
        with ZipFile(jar) as z:
            if z.testzip() or len(z.namelist())!=len(set(z.namelist())):raise ValueError(jar.name)
            return {n:sha256(z.read(n)).hexdigest() for n in z.namelist()}
    old=hash_file(parent)
    if old!=json.loads((root/('validation-'+PARENT)/'refits.json').read_text('utf8'))['sha256']:
        raise ValueError('Supply the untouched '+PARENT+' JAR')
    jar=root/f'RF2-Armory-{VERSION}.jar'
    previous=table(parent);active=table(jar)
    # Both station states share the original weapon assets. No firearm retuning.
    for k in previous:
        if '/animations/' in k or '/geo_models/gun/' in k or '/data/guns/' in k:
            if active.get(k)!=previous[k]:raise ValueError('Unexpected weapon change '+k)
    changes=sorted(n for n in previous.keys()|active.keys() if previous.get(n)!=active.get(n))
    out=root/('validation-'+VERSION)
    out.mkdir(exist_ok=True)
    record=dict(previous=old,sha256=hash_file(jar),previousEntries=previous,changed=changes)
    (out/'changes.json').write_text(json.dumps(record,ensure_ascii=False,indent=2)+'\n',encoding='utf8',newline='\n')
    print(len(changes),'new or changed entries since',PARENT)
    if candidate is None:
        return
    label='1.2.0-alpha.8'
    candidate_hash=hash_file(candidate)
    if candidate_hash!=json.loads((root/('validation-'+label)/'refits.json').read_text('utf8'))['sha256']:
        raise ValueError('Supply the untouched '+label+' JAR')
    prior=table(candidate)
    changed=sorted(n for n in prior.keys()|active.keys() if prior.get(n)!=active.get(n))
    if changed!=['META-INF/mods.toml','packs/rf2_armory/assets/rf2/gunpack_info.json']:
        raise ValueError('Unexpected release changes')
    with ZipFile(candidate) as last, ZipFile(jar) as final:
        for name in changed:
            expected=last.read(name).replace(label.encode(),VERSION.encode()).replace(b'2026-12-30',b'2026-12-31')
            if expected!=final.read(name):
                raise ValueError('Unexpected metadata change in '+name)
    stable=dict(previous=candidate_hash,sha256=hash_file(jar),changes=changed,previousEntries=prior)
    (out/'stable.json').write_text(json.dumps(stable,ensure_ascii=False,indent=2)+'\n',encoding='utf8',newline='\n')
    print(len(changed),'metadata entries updated since',label)

if __name__=='__main__':
    import argparse
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('parent',type=Path)
    parser.add_argument('candidate',type=Path,nargs='?',help='Verify the final release against the alpha.8 build')
    args=parser.parse_args()
    compare(Path(__file__).resolve().parents[1],args.parent,args.candidate)
