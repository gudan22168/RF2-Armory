"""Data, table tabs, translations and gunpack metadata."""
from copy import deepcopy
from dataclasses import dataclass
import json
from field_rig import DATA, ASSETS, IDS, NAMES, read,write
from field_balance import COST,SUPPLIES
from field_flavor import GUNS
VERSION='1.1.0-beta.5'

@dataclass(frozen=True)
class Spec:
    name:str
    group:str
    capacity:int
    ammo:str
    modes:tuple
    rate:int
    weight:float
    duration:float
    feed:float
    damage:float
    speed:int
    aim:float
    kick:float
    zoom:float

specs=[
    Spec('RF2 突击步枪','rifle',48,'308',('burst','auto'),390,4.2,3.12,1.86,9,315,.123,.69,1.36),
    Spec('消音冲锋枪','smg',64,'9mm',('semi','auto'),795,3.12,2.96,2.02,5.8,214,.30,.33,1.23),
    Spec('狙击步枪','sniper',6,'338',('semi',),32,5.7,3.23,1.87,31,420,.012,1.94,5),
    Spec('重机枪','mg',99,'762x54',('auto',),490,7.8,4.55,3.66,10,335,.31,.85,1.29),
    Spec('Nano GL 纳米榴弹发射器','rpg',6,'40mm',('semi','auto'),56,5.8,2.62,2.05,5,29,.38,1.23,1.23),
    Spec('WASP 火箭筒','rpg',6,'rpg_rocket',('semi',),40,8.6,2.86,2.08,12,54,.23,2.22,1.15)
]
def recipe(costs,result):
    return dict(type='tacz:gun_smith_table_crafting',materials=[
        dict(item=dict(item='minecraft:'+k),count=n) for k,n in costs.items()],result=result)
def both(n):return dict(empty=n,tactical=n)
def export(i):
    k=IDS[i]
    s=specs[i]
    d=read(DATA/'data/guns/precision_rifle.json')
    d.update(ammo='tacz:'+s.ammo,ammo_amount=s.capacity,fire_mode=list(s.modes),
             rpm=s.rate,weight=s.weight,draw_time=[.42,.36,.48,.57,.47,.56][i],
             aim_time=[.21,.16,.34,.35,.29,.34][i],force_aim_exit_on_reload=True)
    if i==0:d['burst_data']=dict(continuous_shoot=False,count=3,bpm=720,min_interval=.39)
    d['reload'].update(feed=both(s.feed),cooldown=both(s.duration))
    p=d['bullet']
    p.update(life=[1.4,.98,1.9,1.7,9,6][i],damage=s.damage,speed=s.speed,
             gravity=[.10,.14,.045,.11,.065,.014][i],friction=[.012,.02,.004,.013,.009,.004][i],
             pierce=[1,0,3,1,0,0][i],tracer_count_interval=[3,-1,0,4,-1,-1][i])
    p['extra_damage']=dict(armor_ignore=[.21,.12,.39,.26,0,0][i],head_shot_multiplier=[1.56,1.42,1.93,1.42,1,1][i])
    if i>=4:
        p['explosion']=dict(explode=True,damage=27 if i==4 else 48,radius=3.45 if i==4 else 4.25,
                            knockback=True,destroy_block=True,delay=30)
    kick=s.kick
    recovery=[.18,.115,.53,.246,.33,.51][i]
    d['recoil']=dict(pitch=[dict(time=0,value=[round(kick*.72,3),kick]),dict(time=recovery,value=[0,0])],
                    yaw=[dict(time=0,value=[round(-kick*.29,3),round(kick*.29,3)]),dict(time=round(recovery*.81,3),value=[0,0])])
    stand=[1.37,1.66,2.65,2.46,1.17,1.53][i]
    d['inaccuracy']=dict(stand=stand,move=round(stand*1.63,2),sneak=round(stand*.66,2),
                         lie=round(stand*.38,2),aim=s.aim)
    if i in (3,5):d.update(can_slide=False,movement_speed=dict(base=0,aim=-.27,reload=-.14))
    write(DATA/f'data/guns/{k}.json',d)
    write(DATA/f'index/guns/{k}.json',dict(name='rf2.gun.'+k,tooltip='rf2.gun.'+k+'.desc',
          display='rf2:'+k,data='rf2:'+k,type=s.group,sort=10+i))
    # Keep the underlying weapon types for TaCZ and JEI. Its workbench
    # shows seven category buttons, so share one local tab for the two MGs.
    category='rf2:machine_guns' if s.group in ('smg','mg') else 'tacz:'+s.group
    write(DATA/f'recipes/gun/{k}.json',recipe(COST[k],dict(type='gun',id='rf2:'+k,group=category)))
    disp=read(ASSETS/'display/guns/shotgun.json')
    for a in ('model','texture','hud','slot','animation'):disp[a]=disp[a].replace('shotgun',k)
    disp.update(iron_zoom=s.zoom,model_fov=60,zoom_model_fov=54,show_crosshair=i!=2)
    disp['sounds'].update(shoot=f'rf2:{k}/fire',shoot_3p=f'rf2:{k}/fire')
    if i==1:
        disp.pop('muzzle_flash')
    else:
        disp['muzzle_flash'].update(scale=[.38,0,.66,.44,.23,.69][i],smoke_particle_count=[2,0,4,3,2,5][i])
    if i==4:
        # A short white trace at the most recent positions, only on this
        # launcher. Do not inherit 50 ticks of opaque smoke from the ammo.
        disp['ammo']=dict(particle=dict(name="minecraft:end_rod",delta=[0,0,0],
                                        speed=0,life_time=3,count=1))
    if i>=4:
        disp.pop('shell')
    else:
        disp['shell'].update(initial_velocity=[[ -5.42,2.71,-1.41],[-3.93,1.82,-1.14],[-5.33,2.28,-1.14],[5.01,2.66,-1.08]][i])
    write(ASSETS/f'display/guns/{k}.json',disp)

def common():
    for k,ammo in [('heavy_belt','762x54'),('sniper_round','338'),('wasp_rocket','rpg_rocket')]:
        n,costs=SUPPLIES[k]
        write(DATA/f'recipes/ammo/{k}.json',recipe(costs,dict(type='ammo',group='rf2:ammo',id='tacz:'+ammo,count=n)))
    tabs=read(DATA/'data/blocks/armory.json')
    tabs['tabs']=[x for x in tabs['tabs'] if x['id'] not in {'tacz:smg','tacz:mg','rf2:machine_guns'}]
    pos=next(j for j,x in enumerate(tabs['tabs']) if x['id']=='rf2:ammo')
    tabs['tabs'].insert(pos,dict(id='rf2:machine_guns',name='rf2.tab.machine_guns',
        icon=dict(item='tacz:modern_kinetic_gun',nbt=dict(GunId='rf2:hmg'))))
    write(DATA/'data/blocks/armory.json',tabs)
    for code,zh in [('zh_cn',True),('en_us',False)]:
        file=ASSETS/f'lang/{code}.json'
        lang=read(file)
        for tab in ('rf2.tab.smg','rf2.tab.mg'):lang.pop(tab,None)
        for k,n,s in zip(IDS,NAMES,specs):
            lang['rf2.gun.'+k]=s.name if zh else n
            lang['rf2.gun.'+k+'.desc']=GUNS[k][0 if zh else 1]
        for k,a,b in [
            ('rf2.tab.machine_guns','冲锋枪与机枪','SMGs & machine guns'),
            ('rf2.gun.nano_gl.impact','Nano GL · 直击引爆','Nano GL · Impact'),
            ('rf2.gun.assault_rifle.burst','突击步枪 · 三连发','Assault Rifle · Three-round burst'),
            ('rf2.gun.assault_rifle.auto','突击步枪 · 全自动','Assault Rifle · Automatic'),
            ('rf2.gun.silenced_smg.semi','消音冲锋枪 · 单发','Silenced SMG · Semi-auto'),
            ('rf2.gun.silenced_smg.auto','消音冲锋枪 · 全自动','Silenced SMG · Automatic')]:
            lang[k]=a if zh else b
        write(file,lang)
    file=ASSETS/'gunpack_info.json'
    p=read(file);p.update(version=VERSION,date='2026-12-27')
    # This manifest is versioned with LF endings in the signed-off resources.
    # Keep it byte-identical when regenerating under Windows.
    file.write_text(json.dumps(p,ensure_ascii=False,indent=2)+'\n',encoding='utf8',newline='\n')

if __name__=='__main__':
    for i in range(6):export(i)
    common()
