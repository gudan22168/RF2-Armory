"""Build the inventory items, captions and cues used by the shared slot."""
from field_grenades import A,KEYS,NAMES,build as models
from field_rig import read
from PIL import Image, ImageDraw
import json

def localize():
    lines={
        'item.rf2_reticles.satchel':('炸药包','Satchel Charge'),
        'entity.rf2_reticles.satchel':('炸药包','Satchel Charge'),
        'key.categories.rf2_reticles':('RF2 军械库','RF2 Armory'),
        'subtitles.rf2_reticles.spring':('蜘蛛炸弹收腿蓄力','Spider bomb winds up'),
        'entity.rf2_reticles.grenade':('手雷','Grenade'),
        'effect.rf2_reticles.disoriented':('电击干扰','Disoriented'),
        'key.rf2_reticles.cast':('快速投掷 / 长按选择挂载','Quick throw / hold to equip'),
        'message.rf2_reticles.empty':('%s 已用完，长按 %s 更换','Out of %s. Hold %s to switch.'),
        'message.rf2_reticles.no_stock':('背包里没有可挂载的投掷物','No throwables to equip.'),
        'message.rf2_reticles.holdgun':('手持投掷物或单持 RF2 枪械时可快投','Hold a throwable or a single RF2 gun to quick throw.'),
        'message.rf2_reticles.selected':('已挂载  %s','Equipped  %s'),
        'subtitles.rf2_reticles.pin':('手雷拔销','Pin pulled'),
        'subtitles.rf2_reticles.arc':('电弧噼啪作响','Electric arc crackles'),
        'subtitles.rf2_reticles.select':('切换投掷物','Throwable equipped')}
    for k,n in zip(KEYS,NAMES):lines['item.rf2_reticles.'+k]=n
    lines.update({
        'item.rf2_reticles.spider_bomb':('蜘蛛炸弹·猎怪型','Spider Bomb · Hunter'),
        'item.rf2_reticles.spider_bomb_pvp':('蜘蛛炸弹·对战型','Spider Bomb · PvP'),
        'entity.rf2_reticles.spider_bomb':('蜘蛛炸弹','Spider Bomb'),
        'item.rf2_reticles.spider_bomb.desc':('安静伏击路过的怪物，飞扑自爆时不会伤及玩家。','Lies in wait and leaps at monsters, sparing all players.'),
        'item.rf2_reticles.spider_bomb_pvp.desc':('除了怪物，红纹蜘蛛还会扑向敌对玩家。','The red-striped spider hunts both monsters and enemy players.'),
        'screen.rf2_reticles.hunter':('猎怪型','Hunter'),
        'screen.rf2_reticles.duel':('对战型','PvP'),
        'screen.rf2_reticles.hunt_targets':('仅怪物','Monsters only'),
        'screen.rf2_reticles.duel_targets':('怪物和敌对玩家','Monsters and hostile players'),
        'screen.rf2_reticles.spider':('蜘蛛炸弹','Spider Bomb'),
        'item.rf2_reticles.frag_grenade.desc':('破片横扫周围，找一面结实的墙躲好。','Take shelter behind a solid wall when the fragments fly.'),
        'item.rf2_reticles.fire_grenade.desc':('炸开一团烈焰，落进水里便会熄灭。','A burst of flame that water can quench.'),
        'item.rf2_reticles.shock_grenade.desc':('蓝光扰乱方向，让地面上的追兵踉跄失足。','A blue flash scrambles direction and makes pursuers stumble.'),
        'item.rf2_reticles.satchel.desc':('能贴在墙上的定时炸药，贴牢后便开始倒计时。','A timed charge that starts ticking the moment it sticks.'),
        'screen.rf2_reticles.controls':('鼠标或滚轮选择   /   松开挂载   /   Esc 取消','Move or scroll   /   Release to equip   /   Esc to cancel'),
        'screen.rf2_reticles.loadout':('投掷物挂载','EQUIP THROWABLE'),
    })
    # Append the original satchel sound subtitles after the shared item names
    # so a clean model rebuild and a data-only refresh are byte-identical.
    lines.update({
        'subtitles.rf2_reticles.cast':('投掷物出手','Throwable released'),
        'subtitles.rf2_reticles.attach':('炸药包贴附','Satchel attached'),
        'subtitles.rf2_reticles.skip':('投掷物反弹','Projectile bounces'),
        'message.rf2_reticles.no_room':('背包已满，先腾出一格再回收。','Free an inventory slot to retrieve the spider bomb.'),
        'message.rf2_reticles.throw_blocked':('空间不足，挪一步再投掷。','Too little room to throw. Move a step and try again.'),
        'screen.rf2_reticles.frag_grenade':('破片手雷','Frag'),
        'screen.rf2_reticles.fire_grenade':('燃烧手雷','Incendiary'),
        'screen.rf2_reticles.shock_grenade':('电击手雷','Shock'),
        'screen.rf2_reticles.satchel':('炸药包','Satchel'),
        'mode.rf2_reticles.nano_gl.impact':('直击','Impact'),
        'mode.rf2_reticles.nano_gl.rebound':('弹跳','Bounce'),
        'mode.rf2_reticles.mkap97.bounce':('散射弹跳','Scatter'),
        'mode.rf2_reticles.mkap97.sticky':('延时黏附','Sticky'),
        'mode.rf2_reticles.nicw.rifle':('步枪','Rifle'),
        'mode.rf2_reticles.nicw.launcher':('榴弹','Grenade'),
        'mode.rf2_reticles.assault_rifle.burst':('三连发','Burst ×3'),
        'mode.rf2_reticles.assault_rifle.auto':('全自动','Auto'),
        'mode.rf2_reticles.silenced_smg.semi':('单发','Semi-auto'),
        'mode.rf2_reticles.silenced_smg.auto':('全自动','Auto'),
    })
    for j,code in enumerate(('zh_cn','en_us')):
        path=A/f'lang/{code}.json'
        # Keep the language files byte-identical on Windows and on POSIX.
        path.parent.mkdir(parents=True,exist_ok=True)
        entries={k:v[j] for k,v in lines.items()}
        path.write_text(json.dumps(entries,ensure_ascii=False,indent=2)+'\n',encoding='utf8',newline='\n')

def build(data=False):
    localize()
    if not data:
        models(True)
        import field_spider
        field_spider.build()
        # A small native icon for effects in the inventory.
        tex=A/'textures/mob_effect'
        tex.mkdir(exist_ok=True,parents=True)
        img=Image.new('RGBA',(18,18));d=ImageDraw.Draw(img)
        d.rounded_rectangle((1,1,16,16),radius=4,fill='#17263f',outline='#4197d7')
        d.polygon([(10,3),(5,10),(9,10),(7,15),(14,7),(10,7),(13,3)],fill='#89efff')
        img.save(tex/'disoriented.png')
    sounds=read(A/'sounds.json')
    for k in ('cast','attach','skip','pin','arc','select','spring'):
        sounds[k]=dict(sounds=['rf2_reticles:'+k],subtitle='subtitles.rf2_reticles.'+k)
    (A/'sounds.json').write_text(json.dumps(sounds,ensure_ascii=False,indent=2)+'\n','utf8',newline='\n')

if __name__=='__main__':
    build()
