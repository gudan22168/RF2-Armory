"""One ruleset shared by the Forge loader, the offline editor and the checks."""
from pathlib import Path
import json,sys
ROOT=Path(__file__).resolve().parents[1]
DATA=ROOT/'RF2_Armory/data/rf2'
SCHEMA=ROOT/'RF2_Reticles/resources/rf2-tuning.json'
def read(p):return json.loads(p.read_text('utf8'))
def val(default,low,high,integer=False):
    return dict(base=default,min=low,max=high,integer=integer)
def gun(path,low,high,integer=False):
    return dict(path=path,min=low,max=high,integer=integer)
def fields():
    return {
        'frag_grenade':dict(damage=val(18.5,0.1,500),radius=val(4.85,1.5,12),fuse_ticks=val(56,2,400,True)),
        'fire_grenade':dict(damage=val(8.5,0.1,500),radius=val(4.15,1.5,12),fuse_ticks=val(20,2,400,True),burn_seconds=val(6,0,60,True)),
        'shock_grenade':dict(radius=val(5.7,1.5,12),fuse_ticks=val(31,2,400,True),duration_ticks=val(96,4,600,True),slow_level=val(1,0,3,True),stagger_ticks=val(6,0,14,True)),
        'satchel':dict(damage=val(24,0.1,500),radius=val(3.25,1,12),fuse_ticks=val(70,2,600,True)),
        'spider_bomb':dict(damage=val(18,0.1,500),radius=val(3.35,1.1,12),detect=val(11.5,2,18),reach=val(3.65,1.5,5),spacing_ticks=val(13,10,60,True)),
        'nano_gl':dict(rebound=val(.64,.05,.92),bounce_ticks=val(38,4,120,True)),
        'mkap97':dict(sticky_ticks=val(24,2,180,True),scatter_ticks=val(14,2,120,True),wave_gap_ticks=val(12,0,20,True)),
        'railgun':dict(lead_ticks=val(3,1,10,True)),
        'throw':dict(grenade_ticks=val(13,6,200,True),device_ticks=val(17,6,200,True)),
    }
def pick(obj,path):
    for token in path.split('.'):
        if token not in obj:return None
        obj=obj[token]
    return obj
def rules():
    props={'damage':gun('bullet.damage',.05,1000),'rpm':gun('rpm',10,1200,True),
        'ammo_amount':gun('ammo_amount',1,250,True),'headshot':gun('bullet.extra_damage.head_shot_multiplier',0,10),
        'armor_ignore':gun('bullet.extra_damage.armor_ignore',0,1),
        'speed':gun('bullet.speed',5,500),'blast_damage':gun('bullet.explosion.damage',.1,500),
        'blast_radius':gun('bullet.explosion.radius',.5,12),'burst_bpm':gun('burst_data.bpm',60,1200,True)}
    guns={}
    for f in sorted((DATA/'data/guns').glob('*.json')):
        src=read(f)
        guns[f.stem]={k:v for k,rule in props.items() if (v:=pick(src,rule['path'])) is not None and not(k=='speed' and f.stem=='railgun')}
        assert all(props[k]['min']<=v<=props[k]['max'] for k,v in guns[f.stem].items())
    recipes={}
    # Supply limits from the reference TaCZ release. Never exceed the actual stack.
    limits={'tacz:12g':36,'tacz:762x54':60,'tacz:9mm':60,'tacz:40mm':6,'tacz:308':48,'tacz:338':30,'tacz:rpg_rocket':6}
    for f in (DATA/'index/ammo').glob('*.json'):
        limits['rf2:'+f.stem]=read(f)['stack_size']
    for f in sorted((DATA/'recipes').glob('*/*.json')):
        r=read(f)['result']
        limit=1 if r['type']=='gun' or f.stem in ('short_fuse','trajectory_module') else 16 if r['type']=='custom' else limits[r['id']]
        assert r.get('item',r).get('count',1)<=limit
        recipes[f.parent.name+'/'+f.stem]=limit
    recipes['refit/satchel_contact']=1
    assert len(guns)==16 and len(recipes)==33
    return dict(version=1,parameters=props,guns=guns,recipes=recipes,field=fields(),
                conversion={'minecraft:stone_pressure_plate':1,'minecraft:redstone':1})
if __name__=='__main__':
    d=rules()
    if '--write' in sys.argv:SCHEMA.write_text(json.dumps(d,ensure_ascii=False,indent=2)+'\n','utf8',newline='\n')
    assert d==read(SCHEMA),'Rules mismatch, run field_tuning.py --write before building.'
    print('Validated',sum(map(len,d['guns'].values())),'gun settings,',len(d['recipes']),'workbench recipes and',sum(map(len,d['field'].values())),'gameplay settings.')
