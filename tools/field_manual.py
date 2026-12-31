"""Regenerate the offline Chinese field guide from this pack and measured server traces."""
from pathlib import Path
from base64 import b64encode
from hashlib import sha256
import json

root=Path(__file__).resolve().parents[1]
data=root/'RF2_Armory/data/rf2'
assets=root/'RF2_Armory/assets/rf2'

def read(f):
    return json.loads(f.read_text('utf8'))

lang=read(assets/'lang/zh_cn.json')
names={p.stem:lang['rf2.gun.'+p.stem] for p in (data/'data/guns').glob('*.json')}
names.update(dict(mkap97='MKAP-97',nicw='NICW',nano_mp='Nano MP',nano_gl='Nano GL',shotgun_fire='燃烧霰弹'))
names.update(spider_bomb='蜘蛛炸弹·猎怪型',spider_bomb_pvp='蜘蛛炸弹·对战型')
names.update(dict(ap_charge='MKAP-97 微型榴弹',buckshot='12 号霰弹',fire_grenade='燃烧手雷',frag_grenade='破片手雷',heavy_belt='7.62×54',incendiary_12g='12 号燃烧霰弹',light='9 mm',nicw_grenade='40 mm 榴弹',nicw_rifle='.308',rail_cell='磁轨能量弹',satchel='炸药包',shock_grenade='电击手雷',sniper_round='.338',wasp_rocket='RPG-7 火箭弹'))
names.update(trajectory_module='弹道解算模块',short_fuse='短延时引信',satchel_contact='接触型炸药包')
material=dict(stone_pressure_plate='石质压力板',spider_eye='蜘蛛眼',amethyst_shard='紫水晶碎片',black_dye='黑色染料',black_wool='黑色羊毛',blaze_powder='烈焰粉',chain='锁链',copper_block='铜块',copper_ingot='铜锭',diamond='钻石',emerald='绿宝石',ender_pearl='末影珍珠',glass_pane='玻璃板',gold_ingot='金锭',green_dye='绿色染料',gunpowder='火药',iron_ingot='铁锭',iron_nugget='铁粒',leather='皮革',lime_dye='黄绿色染料',magma_block='岩浆块',netherite_ingot='下界合金锭',netherite_scrap='下界合金碎片',quartz='下界石英',redstone='红石粉',redstone_block='红石块',slime_ball='黏液球',spyglass='望远镜')
order='pistol machine_pistol nano_mp silenced_smg shotgun assault_rifle nicw precision_rifle sniper_rifle hmg mkap97 nano_gl wasp railgun'.split()
ammo='light nicw_rifle heavy_belt buckshot incendiary_12g sniper_round ap_charge nicw_grenade wasp_rocket rail_cell frag_grenade fire_grenade shock_grenade satchel spider_bomb spider_bomb_pvp short_fuse trajectory_module'.split()

def catalog(include_core=False):
    items=[]
    uses={}
    for k in ammo+order:
        group='gun' if k in order else 'ammo'
        recipe=read(data/f'recipes/{group}/{k}.json')
        raw=recipe['result']
        qty=raw.get('count',raw.get('item',{}).get('count',1))
        parts={}
        for r in recipe['materials']:
            assert r['item']['item'].startswith('minecraft:')
            label=material[r['item']['item'][10:]]
            parts[label]=parts.get(label,0)+r['count']
        item=dict(id=k,name=names[k],group=raw['type'],qty=qty,parts=parts)
        if k in ('short_fuse','trajectory_module'):
            item['group']='part'
            icon=root/f'RF2_Reticles/resources/assets/rf2_reticles/textures/item/{k}.png'
            item['pic']='data:image/png;base64,'+b64encode(icon.read_bytes()).decode()
        if group=='ammo' and raw['type']=='ammo':
            uses[raw['id']]=k
            slot=assets/f'textures/ammo/slot/{k}.png'
            if slot.is_file():
                item['pic']='data:image/png;base64,'+b64encode(slot.read_bytes()).decode()
        if group=='gun':
            pic=(assets/f'textures/gun/slot/{k}.png').read_bytes()
            item['pic']='data:image/png;base64,'+b64encode(pic).decode()
            item['rounds']=[]
            for profile in [k]+{'shotgun':['shotgun_fire'],'nicw':['nicw_gl']}.get(k,[]):
                gun=read(data/f'data/guns/{profile}.json')
                item['rounds'].append([uses[gun['ammo']],gun['ammo_amount']])
        items.append(item)
    assert len(uses)==10 and len(items)==32
    extras=read(root/'RF2_Reticles/resources/rf2-tuning.json')['conversion']
    contact=dict(id='satchel_contact',name=names['satchel_contact'],group='custom',qty=1,
                 parts={'定时型炸药包':1,**{material[k[10:]]:n for k,n in extras.items()}})
    ordered=items[len(ammo):]+items[:len(ammo)]
    ordered.insert(next(i for i,it in enumerate(ordered) if it['id']=='satchel')+1,contact)
    if include_core:
        rec=read(data/'recipes/refit_core.json')
        costs={}
        for token in ''.join(rec['pattern']):
            if token==' ':continue
            key=rec['key'][token]['item'][10:]
            label='红石比较器' if key=='comparator' else material[key]
            costs[label]=costs.get(label,0)+1
        icon=root/'RF2_Reticles/resources/assets/rf2_reticles/textures/item/refit_core.png'
        ordered.append(dict(id='refit_core',name='RF2 改装核心',group='core',qty=1,parts=costs,
                       pic='data:image/png;base64,'+b64encode(icon.read_bytes()).decode()))
        contact['group']='part'
    return ordered

def build():
    version=read(assets/'gunpack_info.json')['version']
    charts=read(root/f'validation-{version}/traces.json')
    jar=root/f'RF2-Armory-{version}.jar'
    if jar.is_file() and charts[version]['sha256']!=sha256(jar.read_bytes()).hexdigest():
        raise ValueError('Test trajectories do not match the built JAR. Re-run the range before publishing.')
    shots={}
    for k in ['0.3.0',version]:
        rows=charts[k]['rows']
        for track in rows:
            angle=str(track['angle'])
            assert len(track['samples'])==38
            # No averaging. For repeated angles show the first of the shots in each version.
            shots.setdefault(angle,{}).setdefault(k,track['samples'])
    assert len(shots)==10 and all(len(v)==2 for v in shots.values())
    for sample in charts['matched']:
        key=str(sample['angle'])
        assert len(sample['standard'])==38 and sample['short']==sample['standard'][:20]
        for mode in ['standard','short']:
            shots[key].setdefault(mode,sample[mode])
    assert all('short' in row for row in shots.values())
    materialized=dict(catalog=catalog(include_core=True),shots=shots)
    source=Path(__file__).with_suffix('.html').read_text('utf8')
    assert source.count('%%RF2_JSON%%')==1
    source=source.replace('%%VERSION%%',version)
    payload=json.dumps(materialized,ensure_ascii=False,separators=(',',':')).replace('<',r'\u003c')
    rendered=source.replace('%%RF2_JSON%%',payload)
    out=root/f'RF2-Armory-{version}-速查.html'
    out.write_text(rendered,'utf8',newline='\n')
    print(out.name,len(rendered.encode('utf8')),'bytes')
if __name__=='__main__':
    build()
