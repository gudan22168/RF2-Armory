"""The RF2 survival tuning pass, applied last to all 16 TaCZ profiles.
Capacities, mode identifiers, branch-specific magazines and reload timings
are deliberately left alone. Distances are measured in Minecraft blocks.
"""
from field_rig import DATA,ASSETS,read,write

# Base damage (per complete shot for scatter), armor bypass, head multiplier,
# and the distance curve. Keep the first point equal to base damage.
HITS={
    'pistol':(6.2,0,1.5,[(16,6.2),(35,4.4),(None,3)]),
    'machine_pistol':(4.65,0,1.45,[(14,4.65),(30,3.5),(None,2.5)]),
    'nano_mp':(3.55,0,1.4,[(12,3.55),(28,2.85),(None,2.05)]),
    'silenced_smg':(4.25,.07,1.4,[(17,4.25),(35,3.25),(None,2.45)]),
    'nicw':(5.95,.14,1.5,[(28,5.95),(55,5.1),(None,3.9)]),
    'assault_rifle':(6.6,.17,1.55,[(34,6.6),(64,5.65),(None,4.8)]),
    'hmg':(7.4,.22,1.38,[(36,7.4),(72,6.4),(None,5.2)]),
    'precision_rifle':(10.8,.21,1.72,[(50,10.8),(90,9.6),(None,8)]),
    'sniper_rifle':(22,.26,1.84,[(75,22),(125,20),(None,17)]),
    'railgun':(28,.33,1.25,[]),
    'shotgun':(25.2,.025,1.18,[(8,25.2),(16,15.3),(28,8.1),(None,4.5)]),
    'shotgun_fire':(14,0,1.13,[(8,14),(16,10.5),(28,6.3),(None,3.5)]),
}
# Direct component, area component, blast radius.
SPLASH={'nicw_gl':(3,15,2.85),'nano_gl':(4,21.5,3.25),'wasp':(7,32,3.9),'mkap97':(5,18.75,2.8)}
COST={
    'pistol':dict(iron_ingot=5,copper_ingot=2,leather=1),
    'machine_pistol':dict(iron_ingot=8,copper_ingot=3,redstone=2,leather=1),
    'nano_mp':dict(iron_ingot=12,copper_ingot=5,redstone=5,quartz=2),
    'silenced_smg':dict(iron_ingot=11,copper_ingot=5,black_wool=1,redstone=3),
    'shotgun':dict(iron_ingot=9,copper_ingot=4,redstone=1),
    'assault_rifle':dict(iron_ingot=13,copper_ingot=6,redstone=3),
    'nicw':dict(iron_ingot=17,copper_ingot=7,redstone=5,glass_pane=2,gold_ingot=2),
    'precision_rifle':dict(iron_ingot=15,copper_ingot=6,spyglass=1,redstone=4,gold_ingot=2),
    'sniper_rifle':dict(iron_ingot=19,copper_ingot=7,spyglass=1,redstone=5,diamond=1),
    'hmg':dict(iron_ingot=22,copper_ingot=9,chain=2,redstone=5,diamond=1),
    'mkap97':dict(iron_ingot=16,copper_ingot=8,slime_ball=2,gold_ingot=3,redstone=5),
    'nano_gl':dict(iron_ingot=20,copper_ingot=8,slime_ball=2,redstone=6,ender_pearl=1,diamond=1),
    'wasp':dict(iron_ingot=25,copper_ingot=11,gold_ingot=3,redstone_block=1,diamond=2),
    'railgun':dict(netherite_scrap=1,diamond=3,copper_block=3,redstone_block=2,spyglass=1,iron_ingot=18),
}
SUPPLIES={
    'light':(32,dict(copper_ingot=5,gunpowder=1)),
    'nicw_rifle':(48,dict(copper_ingot=10,gunpowder=4)),
    'heavy_belt':(33,dict(copper_ingot=7,iron_ingot=1,gunpowder=3)),
    'sniper_round':(12,dict(copper_ingot=6,iron_ingot=2,gunpowder=3)),
    'buckshot':(16,dict(copper_ingot=5,gunpowder=3,iron_nugget=8)),
    'incendiary_12g':(8,dict(copper_ingot=3,gunpowder=2,iron_nugget=4,blaze_powder=1)),
    'ap_charge':(15,dict(iron_ingot=3,gunpowder=4,slime_ball=1)),
    'nicw_grenade':(3,dict(iron_ingot=2,copper_ingot=3,gunpowder=4)),
    'wasp_rocket':(3,dict(iron_ingot=4,copper_ingot=5,gunpowder=7,redstone=2)),
    'rail_cell':(6,dict(copper_ingot=5,iron_ingot=1,redstone=4,amethyst_shard=1)),
}
SPIDER_COST=(2,dict(iron_ingot=3,copper_ingot=3,redstone=4,gunpowder=3,spider_eye=1))
THROWS={
    'frag_grenade':(2,dict(iron_ingot=1,copper_ingot=1,gunpowder=2)),
    'fire_grenade':(2,dict(iron_ingot=1,gunpowder=2,magma_block=1)),
    'shock_grenade':(2,dict(copper_ingot=3,redstone=3,amethyst_shard=1)),
    'satchel':(2,dict(iron_ingot=2,gunpowder=4,redstone=1,slime_ball=1)),
    'spider_bomb':SPIDER_COST,
    'spider_bomb_pvp':SPIDER_COST,
}

def save_recipe(group,key,parts,result):
    if not 0<len(parts)<=6 or not all(0<n<=64 for n in parts.values()):
        raise ValueError(key)
    materials=[{'item':{'item':'minecraft:'+k},'count':n} for k,n in parts.items()]
    write(DATA/f'recipes/{group}/{key}.json',dict(type='tacz:gun_smith_table_crafting',materials=materials,result=result))

def build():
    for key in (*HITS,*SPLASH):
        path=DATA/f'data/guns/{key}.json'
        doc=read(path)
        b=doc['bullet']
        if key in HITS:
            dmg,ignore,head,curve=HITS[key]
            b['damage']=dmg
            x=b['extra_damage']
            x.update(armor_ignore=ignore,head_shot_multiplier=head)
            if curve:x['damage_adjust']=[dict(distance=r or 'infinite',damage=n) for r,n in curve]
            else:x.pop('damage_adjust',None)
        else:
            dmg,blast,radius=SPLASH[key]
            b['damage']=dmg
            b['explosion'].update(damage=blast,radius=radius)
        write(path,doc)
    for key,parts in COST.items():
        save_recipe('gun',key,parts,read(DATA/f'recipes/gun/{key}.json')['result'])
    for key,(n,parts) in SUPPLIES.items():
        result=read(DATA/f'recipes/ammo/{key}.json')['result']
        result['count']=n
        save_recipe('ammo',key,parts,result)
    for key,(n,parts) in THROWS.items():
        result=dict(type='custom',group='rf2:ammo',item=dict(item='rf2_reticles:'+key,count=n))
        save_recipe('ammo',key,parts,result)
    for code,zh in [('zh_cn',True),('en_us',False)]:
        f=ASSETS/f'lang/{code}.json'
        L=read(f)
        L['pack.rf2.desc']='RF2 军械台、14 种枪械、7 种投掷物及配套弹药。' if zh else 'RF2 workbench, 14 guns, 7 throwables and ammunition.'
        L['rf2.tab.ammo']='弹药与投掷物' if zh else 'Ammo & throwables'
        L['rf2.gun.nano_gl.rebound']='Nano GL · 弹跳引信' if zh else 'Nano GL · Bounce'
        write(f,L)
    import field_flavor
    field_flavor.build()
if __name__=='__main__':build()

