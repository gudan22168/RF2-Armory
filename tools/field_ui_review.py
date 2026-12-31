"""Bind the workbench comparison to original captures of two specific local builds."""
import base64
import json
import re
from pathlib import Path
from field_refit_check import ROOT, LOCALES, load, write, digest, sha, need
from field_ui_check import PARENT,VERSION,measurements,TRAVEL,travel,spin_data,rotation,handoff,observer

BASE='RF2-Armory-'+VERSION
FOLDER=ROOT/('validation-'+VERSION)
PAGE=ROOT/(BASE+'-实机验收.html')
SOURCES=(
    ('network+delay80+transfers','observer-stow observer-lift',''),
    ('network+ftb+transfers','observer-stow observer-lift','party-'),
    ('rack','rack-main rack-hotbar rack-bag rack-fitted rack-offhand rack-first',''),
    ('travel','move-hover move-left move-right move-up move-down move-diagonal move-forward move-walk',''),
    ('guide','wall-module wall-both floor-module floor-both corner-module corner-both bare fuse direct hip contact off third hidden restored long-module long-both cover',''),
    ('guide+shader+ysm','wall-both long-both','bliss-'),
    ('guide4','wall-module wall-both floor-module floor-both corner-module corner-both','fast-'),
    ('modules+locales','module-smith module-craft module-fit module-only stack-fuse stacked module-remove fuse-retained restacked remove-fuse guide-retained stock-restored',''),
    ('batch','twelve typing shortfall twelve-done infinite creative-repeat free-fit free-make room room-full mode-change',''),
    ('batchsmall+jei','twelve infinite twelve-done','small-'),
    ('ward','stock short sight creative install inspect conversion craft crafted installed switch switched missing smith',''),
    ('compact','install conversion switch','small-'),
    ('ward+jei','install conversion installed switch','jei-'),
    ('handover+jei','same identical keep half removed',''),
    ('loadout+bot+locales','loadout folded depleted remap contact-held',''),
    ('dense','dense-stock dense-infinite dense-after dense-free-after',''),
    ('panels','devices','')
)
COMPARISONS=['rotor-mid','rotor-after','rotor-half','rotor-last','hand-stow','hand-lift',
             'rack-hotbar','rack-bag','rack-offhand','move-left','move-right','move-diagonal']
DRUM_FRAMES={
    'exchange':('empty',22), 'fresh':('empty',32),
    'retained':('tactical',18), 'refilled':('tactical',37),
    'limited':('limited',30), 'interrupted':('interrupted',81),
    'drum-third':('third',27), 'lit-exchange':('empty',19)
}

def drum_shots():
    records=load(FOLDER/'refits.json')['runs']
    for key,(clip,frame) in DRUM_FRAMES.items():
        run='drums+shader+ysm' if key.startswith('lit-') else 'drums'
        log=records[run]['phases']['drums']['log']
        frames=[int(row.split()[2]) for row in log if row.startswith('FRAME '+clip+' ')]
        closest=min(frames,key=lambda k:abs(k-frame))
        need(abs(closest-frame)<=(5 if key.startswith('lit-') else 2),'frame missing '+key)
        yield key,run,'drums/'+clip+'-'+str(closest)+'.png'

def action_shots():
    runs=load(FOLDER/'refits.json')['runs']
    for run in ['rotor','rotor+shader+ysm']:
        raw=runs[run]['phases']['rotor']['log']
        turn=rotation(raw)['turns']
        if run=='rotor':
            for key,i,stage in [('rotor-ready',0,'start'),('rotor-mid',0,'middle'),('rotor-after',0,'end'),
                                ('rotor-half',2,'end'),('rotor-last',5,'middle'),('rotor-empty',5,'end'),
                                ('rotor-partial',6,'start'),('rotor-third',7,'middle')]:
                yield key,run,'rotor/frame-'+str(turn[i][stage])+'.png'
        else:
            yield 'lit-rotor',run,'rotor/frame-'+str(turn[2]['middle'])+'.png'
    for run in ['hands','hands+ysm']:
        custom='ysm'in run
        gestures=handoff(runs[run]['phases']['hands']['log'],custom)
        for scene,stage,suffix in [('empty','stow','stow'),('empty','lift','lift'),('tactical','stow','keep'),('limited','lift','side')]:
            yield ('ysm-' if custom else 'hand-')+suffix,run,'drums/'+scene+'-'+str(gestures[scene][stage])+'.png'

def moving(records):
    old=load(FOLDER/'previous-motion.json')
    baseline=load(ROOT/('validation-'+PARENT)/'refits.json')
    oldhash=baseline['sha256']
    need(old['sha256']==oldhash and oldhash!=records['sha256'],'earlier build')
    for key in ('hands','rotor'):
        phase=old['runs'][key]['phases'][key]
        need(phase['checks'] and phase['sha256']==oldhash and 'PASS' in phase['log'],'earlier '+key)
    need('ROTOR TEST legacy=true' in old['runs']['rotor']['phases']['rotor']['log'],'baseline mechanism')
    before=travel(baseline['runs']['travel']['phases']['travel']['log'])
    current=travel(records['runs']['travel']['phases']['travel']['log'])
    axes=TRAVEL[1:7]
    def mean(table,field):return sum(table[name][field] for name in axes)/len(axes)
    return dict(samples={name:dict(previous=before[name],current=current[name]) for name in TRAVEL},
                before=mean(before,'visible'),now=mean(current,'visible'),sameEye=mean(current,'sameEye'))

def shots():
    yield from action_shots()
    yield from drum_shots()
    for run,names,prefix in SOURCES:
        for leaf in names.split():
            yield prefix+leaf,run,leaf+'.png'
    for locale in sorted(LOCALES):
        for topic in ('guide','unfit'):
            name=topic+'-'+locale
            yield name,'modules+locales',name+'.png'
        for topic in ('install','convert','handover','list'):
            name=topic+'-'+locale
            yield name,'loadout+bot+locales' if topic=='list' else 'pocket+locales',name+'.png'

def summary(records):
    runs=records['runs']
    logs=[probe for run in runs.values() for probe in run['phases'].values()]
    lag=[]
    delayed=runs['network+delay80+transfers']['phases']
    for side in ['dedicated','viewer-bravo']:
        line=next(row for row in delayed[side]['log'] if 'DELAYED count=' in row)
        lag.append(round(float(re.search(r'medianMs=([\d.]+)',line)[1]),2))
    return dict(jar=records['sha256'],version=VERSION,previous=PARENT,forge=records['forge'],
                tacz=records['dependencies']['tacz']['version'],cases=sorted(runs),
                logCount=len(logs),lag=lag,retries=sum(p.get('timeoutRetries',0) for p in logs),
                earlier=len(records['earlier']),warnings=sum(p.get('jeiTableWarnings',0) for p in logs),
                flights={k:measurements(runs[k]['phases'],runs[k]['case']) for k in ('guide','guide4','guide+shader+ysm')},
                rotors={k:rotation(runs[k]['phases']['rotor']['log']) for k in ('rotor','rotor+shader+ysm')},
                observers={k:observer(v['phases']['viewer-bravo']['log']) for k,v in runs.items() if k.startswith('network+')},
                grip={k:handoff(runs[k]['phases']['hands']['log'],'ysm' in k) for k in ('hands','hands+ysm')},
                locales=sorted(LOCALES),motion=moving(records))

def pixel_checks(note):
    """Check visible marker alignment and the exact UI cell, independently of game state logs."""
    from io import BytesIO
    from PIL import Image
    def patch(name,box,group='images'):
        row=note[group][name]
        need(row[:2]==[1600,900],'fixed framebuffer size '+name)
        with Image.open(BytesIO(base64.b64decode(row[2],validate=True))) as im:
            return im.crop(box).convert('RGB')
    def extent(tile,test):
        points=[(x,y) for y in range(tile.height) for x in range(tile.width) if test(*tile.getpixel((x,y)))]
        need(bool(points),'no marker pixels')
        xx,yy=zip(*points)
        return (min(xx),min(yy),max(xx)+1,max(yy)+1,len(points))
    offsets={}
    for axis in ('left','right','diagonal'):
        values=[]
        for layer in ('before','images'):
            tile=patch('move-'+axis,(626,462,994,539),layer)
            x,_,right,_,n=extent(tile,lambda r,g,b:r>238 and g>226 and 173<b<234)
            need(n>50 and 15<=right-x<=22,'diamond silhouette '+axis)
            values.append((x+right)/2+626-800)
        need(max(map(abs,values))<=1,'first-person alignment '+axis)
        offsets[axis]=dict(previous=values[0],current=values[1])
    selected={}
    def pos(i):return (285+3*(144 if i==40 else 156+9*(i%9)),168+3*(161 if i<9 or i==40 else 135+8*(i//9-1)))
    for key,i in [('main',2),('hotbar',8),('bag',21),('fitted',21),('offhand',40),('first',0)]:
        name='rack-'+key
        tile=patch(name,(714,571,999,676))
        x,y,right,bottom,n=extent(tile,lambda r,g,b:r<9 and g>228 and b>225)
        left,top=pos(i)
        need((x+714,y+571,right-x,bottom-y)==(left,top,27,24) and n>=260,'one selected cell '+key)
        selected[key]=dict(slot=i,x=left,y=top)
        if key in ('hotbar','fitted'):
            hover=21 if key=='hotbar' else 40
            hx,hy=pos(hover)
            border=patch(name,(hx,hy,hx+27,hy+24))
            bright=sum(min(border.getpixel((u,v)))>244 for u in range(27) for v in range(24) if u<3 or v<3 or u>=24 or v>=21)
            need(bright>244,'white hover edge '+key)
            selected[key]['hover']=hover
    return dict(offsetX=offsets,selection=selected)

def build(args,records):
    from field_review import collect,inspect,frompage,interface
    note=summary(records)
    if args.collect:
        images=collect(args.collect,records,'smith.png')
    else:
        current=frompage(PAGE.read_text('utf8'))
        need(current['jar']==note['jar'],'previous screenshots from a different JAR')
        images=current['images']
    note.update(smith='smith.png',images=images)
    photos=inspect(note)
    # Same-position inventory frames and fresh runs of the unchanged prior binary.
    known=load(ROOT/('validation-'+PARENT)/'screens.json')
    known['images'].update(load(FOLDER/'previous-motion.json')['images'])
    before={}
    for key in COMPARISONS:
        info=known['images'][key]
        old=(ROOT/'media/refits'/PARENT/(key+'.png')).read_bytes()
        before[key]=[info['width'],info['height'],base64.b64encode(old).decode('ascii')]
    for name,row in before.items():
        need(sha(base64.b64decode(row[2],validate=True))==known['images'][name]['sha256'],'baseline '+name)
        need(images[name][:2]==row[:2],'comparison sizes '+name)
    note.update(before=before)
    note["pixels"]=pixel_checks(note)
    raw=json.dumps(note,ensure_ascii=False,separators=(',',':')).replace('<',r'\u003c')
    html=Path(__file__).with_suffix('.html').read_text('utf8').replace('@@DATA@@',raw).encode('utf8')
    proof=dict(sha256=records['sha256'],html=sha(html),images=photos,
               before={n:known['images'][n] for n in before},interface=interface(note),pixels=note["pixels"])
    dest=FOLDER/'screens.json'
    if args.check:
        need(load(dest)==proof and PAGE.read_bytes()==html,'changed screenshots or comparison')
    else:
        PAGE.write_bytes(html)
        write(dest,proof)
    print('Verified',len(photos),'current and',len(before),'earlier frames,',len(html),'bytes')

def report(records):
    info=summary(records)
    screens=load(FOLDER/'screens.json')
    need(screens['html']==digest(PAGE) and len(screens['interface'])==20,'interface checks')
    checks=[load(FOLDER/(k+'.json')) for k in ('editor','guide','design','review')]
    need(all(p['sha256']==info['jar'] for p in checks) and checks[-1]['html']==screens['html'],'page signatures')
    need(len(checks[-1]['cases'])>=6,'comparison tests')
    table='\n'.join('| '+k+' | '+str(len(v['phases']))+' | 通过 |' for k,v in records['runs'].items())
    changed=load(FOLDER/'changes.json')
    build=load(FOLDER/'rebuild.json')
    metrics=load(FOLDER/'pack.json')['tests']
    retries=(f"另有 {info['earlier']} 组未通过或中断的记录，已单独保留。" if info["earlier"] else "")
    if len(records['earlier'])==1 and records['earlier'][0]['run']=='loadout+ap' and 'hold B opens list' in str(records['earlier'][0]['note']):
        retries='另存了 Armory Protocol 默认 B 键冲突的首次失败记录。下表中的该项覆盖了冲突复现与改绑后的操作。'
    if len(records['earlier'])==1 and records['earlier'][0]['run']=='compact' and 'ADS physically raised 0.0' in str(records['earlier'][0]['note']):
        retries='首轮小窗口用例在另一测试窗口启动时失去焦点，TaCZ 退出瞄准。关闭其他测试窗口后单独重跑通过，保留了第一次中断的记录。'
    if any('remote observer B sequence= contacts=0/0' in str(r['note']) for r in records['earlier']):
        retries+='首次旁观用例在换弹前等待空鼓节点回调，静止武器可能复用渲染缓存。改用角色实际可见作为准备条件，换弹时再核验弹鼓接触。'
    if any('FAIL FTB fixture profile mismatch' in r['note'] for r in records['earlier']):
        retries+='首轮 FTB Teams 中一名临时玩家的启动身份与本地服分配的身份不一致，该轮不计入通过结果。修正后，客户端在初次加入和重连时均检查身份，重新完成选枪、换队与武器互换。'
    retries+=(f"客户端登录超时后重试 {info['retries']} 次。" if info["retries"] else "")
    flights=info['flights']
    traces=[];costs=[]
    for key,setup in (('guide','默认'),('guide4','短时测试'),('guide+shader+ysm','Bliss')):
        series=flights[key]
        for scene,title in (('wall','墙面'),('floor','地面'),('corner','墙角')):
            for item,name in (('module','仅解算'),('both','双装')):
                row=series['shots'][scene+'-'+item]
                traces.append(f"| {setup} | {title} | {name} | {row['distance']:.2f} | {int(row['predictedTick'])} / {int(row['liveTick'])} | {row['marker']:.3f} | {row['length']:.2f} | {int(row['fuse'])} |")
        sample=series['cost']
        costs.append(f"{setup}中位数 {sample['medianNs']/1000:.1f} 微秒，P95 为 {sample['p95Ns']/1000:.1f} 微秒")
    offsets=screens['pixels']['offsetX']
    motion=info['motion']
    mobile=[]
    for key,title in zip(TRAVEL,('悬停','左移','右移','上升','下降','斜飞','向前','步行')):
        sample=motion['samples'][key]
        was,now=sample['previous'],sample['current']
        mobile.append(f"| {title} | {was['visible']:.3f} | {now['visible']:.3f} | {now['sameEye']:.3f} | {now['shift']:.3f} |")
    move_rows=chr(10).join(mobile)
    rows=chr(10).join(traces)
    return f"""# RF2 军械库 {VERSION} · Nano GL 实机复测

本地测试包。Minecraft Java 1.20.1，Forge 47.4.29，TaCZ {info['tacz']}，Java 17。联机使用同机独立服和两个真实客户端，未经过异地线路。

JAR SHA-256  `{info['jar']}`

## 转膛与左手交接

- {PARENT} 第三人称沿用了第一人称的退鼓轨迹，人物一直维持握枪姿势。{VERSION} 让右臂收枪，左手托住弹鼓、收向腰边，再送上新鼓，旋紧后回握。第一人称仍允许空鼓直接脱落，有余弹时先收回旧鼓。
- 旧版逐个隐藏固定弹位。现在每次从枪管正后方移走一发，内盘、弹座和剩余弹药一起旋转 60°，到位时略微回弹。外壳保持固定。最后一发同样转动，空击不再转动。
- 普通环境记录 {info['rotors']['rotor']['frames']} 个可见帧，Bliss 与 YSM 同开时记录 {info['rotors']['rotor+shader+ysm']['frames']} 个可见帧。每轮先用生存模式打完 6 发，换入仅剩的 3 发再打空，最后切换另一把同名枪在创造模式打 2 发。每次检查初始弹位、过渡角、最终角度和外壳。扣弹后的 {sum(t["samples"] for s in info["rotors"].values() for t in s["turns"])} 个观测帧逐一核对弹数，每次转位后如果仍有弹药，还会检查是否恰好一发对正枪管。另查空击、换枪和第三人称。传感点挂在真实渲染节点上。光影投影与角落人物不参与计数。
- 首次开启光影全程截屏时，首发附近采样过疏。保留逐帧读数，只截第三发转动期间的光影画面后重新跑完整轮，表中采用复测结果。
- 空仓时，原版角色和 YSM 的有效接触采样分别为 {info['grip']['hands']['empty']['touches']} 和 {info['grip']['hands+ysm']['empty']['touches']} 帧。两者都验证了取下和装入各一次。另查半仓、侧面、备弹不足、换枪打断。YSM 只测了 2.5.2 自带模型，缺少可用左手挂点的模型仅在原位旋紧。
- 同名枪只在中栏下方的背包格里标记位置。灰色凹槽中显示枪的图标，选中亮青色，悬停只描白边。左侧只保留预览、名称和改装变化。旧版的重复栏位名和悬停编号均已移除。

## 移动解算回归

在同一块平地用相同初始高度、俯角和按键时序复测。两版各实射 8 发。六个飞行方向各 1 发，菱形到实弹首次接触点的平均距离分别为 {motion['before']:.2f} 格和 {motion['now']:.2f} 格。悬停和步行另列。这里仅验证转膛改动没有影响移动解算。

| 操作 | α.5 实际偏差 | α.6 实际偏差 | α.6 同视点偏差 | α.6 视点位移 |
| --- | ---: | ---: | ---: | ---: |
{move_rows}

单位均为格。实际偏差使用扣扳机前最后一帧的标记。同视点偏差改用服务端实际发射位置重算，保留当时的预测方向。视点位移为这两次采样的起点距离。创造飞行中服务端记录的角色速度为零。两版均跟随画面视点，保留原有重力和散布。玩家移动、网络延迟和实体阻挡仍会带来误差。

从 1600 × 900 原始游戏帧另行测量菱形的水平中心。旧版左移、右移、斜飞的横向偏移分别为 {offsets['left']['previous']:.1f}、{offsets['right']['previous']:.1f}、{offsets['diagonal']['previous']:.1f} 像素。新版分别为 {offsets['left']['current']:.1f}、{offsets['right']['current']:.1f}、{offsets['diagonal']['current']:.1f} 像素。负值表示向左。这里只测画面位置，与实弹落点距离分开统计。

## 弹鼓换装和同名枪

| 换弹场景 | 枪内起始 → 结束 | 备弹起始 → 结束 |
| --- | ---: | ---: |
| 空仓 | 0 → 6 | 12 → 6 |
| 带余弹 | 3 → 6 | 12 → 9 |
| 第三人称 | 0 → 6 | 12 → 6 |
| 装填前切枪再切回 | 2 → 2 | 12 → 12 |
| 只有两发备弹 | 0 → 2 | 2 → 0 |

- 使用原生换弹输入和生存背包，默认光照与 Bliss、YSM 组合各跑一轮。第一人称空鼓松脱时可同时看到新旧两鼓，半仓先收旧鼓。第三人称一次只显示一个鼓。六个弹底共用一个贴图区域。主视角按本地余弹与可用备弹显示，其他玩家在送入新鼓时使用满鼓示意，装填完成后按同步弹量显示。未读取其他玩家背包。
- 保留 2.05 秒装填点和 2.62 秒动作时长。弹数变化由服务端结算，录制帧和声音仅用于观察动作。
- 同一玩家持有五把名字、物品数据相同的 Nano GL。主手位于快捷栏 3，打开时已选中主手。选择快捷栏 9 和背包第 2 行第 4 格，给后者装短引信。再点副手安装解算模块。逐格比对，另外三把没有变化。点空格无效，确认后仍在同一页面。另从 6 张截图分别检出唯一的青色小格，位置与预期背包格相符。

## 两件改装可独立装拆

- 在军械台用 2 个铜锭、1 个紫水晶碎片与 2 份红石粉制作 1 个解算模块。验证了原生配方、改装页、创造模式和副手，按两种顺序双装及拆下单件，保留另一件和枪上已有数据。材料不足、背包无空间和串用其他零件的单据无法结算。
- 先在 1.2.0-alpha.3 保存四把发射器，其中两把已有短延时引信。升级后分别给一把普通枪和一把短引信枪装上模块。保存并重进，再核对四种组合。
- 服主把模块材料改为青金石，再热改为绿宝石。装好的两件都保留，拆下仍可取回模块，新制作按更新后的配方结算。
- 弹跳模式下第一人称瞄准才显示。分别核对完整提示、仅首跳和关闭，以及原装、单装引信、直击、腰射、第三人称、隐藏界面、遮挡和远处落点。提示仅使用已加载的地形，首跳最多预测 96 格或 80 刻，不显示墙后的目标或最终爆点。

## 从瞄准到首跳

每组使用同一把 Nano GL 分别以单件和双件实射。默认参数、缩短引信的服主配置和开启光影的默认参数各发射六发，均发生首跳和爆炸。预计距离按视点至首跳标记的直线计算。表中偏差是开火前的菱形与实弹首跳之间的距离，包含实际散布。首跳时间从发射开始计算，引信时间从首次反弹开始计算。双装保留相同的首跳预测，仅改变反弹后的引信时间。

| 配置 | 场景 | 改装 | 预计距离（格） | 预计 / 实测首跳刻 | 偏差（格） | 可见反弹线（格） | 引信（刻） |
| --- | --- | --- | ---: | ---: | ---: | ---: | ---: |
{rows}

另用每发的实际初速度重算，18 发首跳均在实测对应的游戏刻，首跳位置和可对齐的后续采样点误差都小于 0.001 格。实弹受散布和生物拦截影响，开火前的提示仅供判断方向。反弹线最长 4.4 格，遇到遮挡、再次碰撞或引信截止会缩短。短时测试把引信从 4 刻缩到 2 刻，三处的短引信轨迹均相应缩短。

三组各预热 64 次、采样 256 次。{'。'.join(costs)}。仅计本机固定场景下单次地形计算耗时，未含绘制和网络开销，不能换算为游戏帧率。

## 光影对照

单独加载 Bliss 2.1.2、Oculus 1.8.0、Embeddium 0.3.31 和 YSM 2.5.2。通过光影包校验值、Oculus 主世界渲染记录和实机截图交叉核对。在验收页的「弹道」里选择「光影对照」下的对应场景，可拖动分隔线查看开关光影后的同一视角。测试使用默认 YSM 模型和独立配置，未复刻私人整合包的全部环境。

## 改装页和挂载列表回归

- 确认后沿用同一张军械台和选中项目。使用服务端的新清单才能进行下一次确认。引信做好后仍选中制作，点上方引信项目即可安装。装拆后左侧保留刚生效的模型，中栏列出下一步可做的操作。
- 在同一窗口挂着定时型，先改 2 包，再改 2 包。第二次无需重新输入，最后一包才在材料下方提供换挂。期间主动重发过期回复，未覆盖现有选择。
- 在下一份清单已到达的情况下，重复点击确认并按回车。批量转换、安装及拆卸都挡住了误触，之后的正常确认仍能生效。保护间隔从提交算起，持续 6 个客户端刻。
- 生存测试按反馈场景放入 13 个定时型、1 个接触型、63 块石质压力板和 63 份红石粉。键入 12，确认后分别剩 1、13、51、51。数量自动变为 1，原位可见定时型 1 / 1 及两种辅料各 51 / 1。回车结束编辑，同一笔只会扣一次。
- 空输入、非数字、0、17 无法提交。材料不足时可改小数量或点「最大」。能先扣料腾格的背包和只有副手腾空的背包分别验证，空副手不会被强行装备。
- 无原料时，创造模式直接获得 16 个接触型。已有 13 个接触型且其他格子已满时，「最大」选 3。创造模式安装需要真实发射器，拆件会返还引信。切换游戏模式作废旧请求。
- 小窗口下，自定义配方列出原装包和六种附加材料。生存模式 12 包实际扣除 768 个铁锭和其他对应材料。创造模式输入 16 时显示 ∞ / 1024，直接得到 16 包。
- 中栏选择项目和目标枪，左侧显示弹跳延时变化。320 × 240 逻辑尺寸下检查十种语言的安装、拆下模块、改造、换挂和挂载选择器。长按 B 后松手、按键改绑、分类位置、折叠、库存耗尽和关闭均通过。分别加载 TACZ CS Bot 和 Armory Protocol 测试。
- Armory Protocol 1.8.83 默认与 RF2 共用 B。本次先在干净实例复现冲突，再把「商店 / 配装」改到 `]`，RF2 保留 B。另一组恢复商店的 B，把 RF2 改到鼠标侧键。两种分配均能打开列表，鼠标侧键短按实际投出一个接触包。本版保留各模组原键位，需要玩家在控制设置中选一种分配。
- 记录 {len(screens['images'])} 张本版原始游戏截图。离线对照另有 {len(screens['before'])} 张标明版本的旧图。20 个区域逐像素比较，原生军械台边框与操作控件、开启 JEI 前后的选项、材料和按钮区域都相符。

## 共用军械台

原版队伍和 FTB Teams 各跑一轮。第一轮为一名玩家上下行各注入 80 毫秒延迟，两端实测中位数为 {info['lag'][0]:.2f} 和 {info['lag'][1]:.2f} 毫秒。第二轮使用 FTB Teams，不额外注入延迟。

两轮都在对局环境外重新给 A 一把空的原装 Nano GL 和 3 发备弹。A 按下 TaCZ 换弹。延迟组的 B 也持有一把 Nano GL，从左前方观察 A。FTB 组的 B 空手从左后方观察。延迟组采到 {info['observers']['network+delay80+transfers']['frames']} 个角色渲染帧，FTB Teams 组采到 {info['observers']['network+ftb+transfers']['frames']} 帧。两轮均观察到旧鼓离开、换新鼓、最终锁紧各一次，取放均与手掌接触。两端和服务端最后都读到 3 发。客户端 B 只收到通常的持枪和状态同步。

改装流程中两端都先输入 12，立即改为 2，再各自确认。A 的 2 个定时包改完后立即关页，原挂载保持为零。B 改完第一批后保持同页和数量 2，第二批直接确认，用完才手动换挂。两人均重发确认请求，服务端核对包体与材料，实际只结算一次。

两名玩家各带一把同名备用枪，先选择背包第 2 行第 4 格，在它的材料清单返回前立即选回主手。确认按钮在等待期间不可用。重复提交以及重连后，两人的备用枪数据都保持原样。

A 安装两件改装并断线重连，随后与 B 互换发射器并实弹测试。只给手持解算枪的玩家同步服务端弹道参数。B 接枪前没有收到参数，接枪后和 A 一样读取到服主设置的 2.5 格/刻初速。排除了切枪后沿用上一把武器初速的问题。沿用协议 12，分别用协议 11 的旧客户端和旧服务端验证了不同协议会被拒绝连接。

## 构建与边界

从独立目录再生成并编译，四个目录共 {len(build['files'])} 个文件和 JAR 校验值相同。相对 {PARENT}，JAR 共 {len(changed['changed'])} 个条目有变动，涵盖版本信息、改装格、冗余翻译清理、弹鼓模型与动作、第三人称手臂适配。基础枪械参数、发射逻辑、引信、配方和音效逐项未变。Nano GL 保持 341 个元素，导出面从 1788 减为 1768，仍共用一张 512 × 512 图集。第一人称空仓交接时有约 0.45 秒会同时绘制两只鼓，额外复用的鼓体和发光环含 64 个元素、312 面。模型文件只有一份。面数仅为导出几何统计，无法推算帧率。试玩 JAR 不包含测试探针。

静态检查覆盖 {metrics['creativeTab']} 个创造标签项目、{metrics['profiles']} 个武器配置、{metrics['armoryRecipes']} 份配方、1 项转换、{metrics['languages']} 种语言的 {metrics['localizedEntries']} 条文本。四份离线页面合计 {sum(len(p['cases']) for p in checks)} 项浏览器检查。

本次按变更范围复测，以下仅列出本 JAR 的 {len(info['cases'])} 组、{info['logCount']} 份记录。上版的全模组压力测试与其他未列场景未计入本次。{retries}JEI 针对被改装层遮住的底层军械台记录了 {info['warnings']} 条背景提示，实际显示和点击另用实机截图及物品结算核验。

| 测试 | 记录数 | 结果 |
| --- | ---: | --- |
{table}
"""
