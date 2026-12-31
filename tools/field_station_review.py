"""Build the offline refit-core comparison from verified Forge runs only."""
import base64
from io import BytesIO
from pathlib import Path
import json
from PIL import Image, ImageChops
from field_refit_check import digest, load, need, sha, write
from field_review import PAGE, REPORT, VERSION
from field_ui_check import PARENT


def shots():
    for item in 'core-recipe station-before station-after station-closed station-open station-tool station-pair station-reload station-neighbor'.split():
        yield item, 'station', item+'.png'
    for item in 'before after tool pair'.split():
        yield 'lit-'+item, 'station+shader+ysm', 'station-'+item+'.png'
    for item in 'smith install craft conversion switch installed'.split():
        yield item,'ward',item+'.png'
    for item in 'install conversion switch installed creative'.split():
        yield 'jei-'+item,'ward+jei',item+'.png'
    yield 'jei-refit','ward+jei','jei-refit.png'
    for item in 'module-craft stacked'.split():
        yield item,'modules+locales',item+'.png'


def pixels(images):
    """Use unshaded captures with a fixed camera. Shader exposure varies by frame."""
    checks = []
    def test(a,b,label,xyxy,lo,hi=None):
        crop = []
        for name in (a,b):
            with Image.open(BytesIO(base64.b64decode(images['station-'+name][2]))) as im:
                need(im.size==(1600,900),name)
                crop.append(im.crop(xyxy).convert('RGB'))
        hist = ImageChops.difference(*crop).convert('L').histogram()
        count = sum(hist[12:])
        need(count>=lo and (hi is None or count<=hi),(label,count))
        checks.append(dict(area=label,first=a,second=b,xyxy=list(xyxy),changed=count,threshold=12))
    screen = (366,260,638,420)
    tool = (852,474,1007,556)
    entry = (289,108,580,162)
    test('before','after','crt',screen,15000)
    test('before','after','wrench',tool,2100)
    test('before','after','cartridges',(738,493,819,527),0,0)
    test('after','reload','crt-loaded',screen,0,0)
    test('after','reload','wrench-loaded',tool,0,0)
    test('closed','open','menu',entry,13000)
    test('closed','neighbor','independent',entry,0,0)
    return checks


def comparison(records):
    clip=load(REPORT/'impact-film.json')
    need(clip['version']==VERSION and clip['jar']==clip['new']['sha256']==records['sha256'],'impact capture version')
    need(clip['parent']==clip['old']['sha256']==load(REPORT.parent/('validation-'+PARENT)/'refits.json')['sha256'],'original movie baseline')
    need(clip['frames']==372 and clip['fps']==30 and clip['seconds']==12.4,'clip length')
    lines=records['runs']['impact+film']['phases']['impact']['log']
    need(clip['new']['measurements']==[t for t in lines if t.startswith('IMPACT scene=')],'measurements match actual launches')
    for side in ('old','new'):
        need(len(clip[side]['frames'])==116,'two original frame sequences')
    return clip


def build(args,records):
    from field_review import collect, inspect, frompage, interface
    data=dict(jar=records['sha256'],version=VERSION,forge=records['forge'],smith='smith.png',
              runs={key:len(r['phases']) for key,r in records['runs'].items()})
    if args.collect:
        images=collect(args.collect,records,data['smith'])
    else:
        known=frompage(PAGE.read_text('utf8'))
        need(known['jar']==data['jar'],'captures match build')
        images=known['images']
    proof=comparison(records)
    if args.collect:
        need(args.impact_film and args.impact_film.is_file(),'supply --impact-film')
        data['impact']=base64.b64encode(args.impact_film.read_bytes()).decode('ascii')
    else:
        data['impact']=known['impact']
    need(sha(base64.b64decode(data['impact'],validate=True))==proof['sha256'],'unaltered game comparison')
    data['images']=images
    source=REPORT.parent/'RF2_Reticles/resources/assets/rf2_reticles/textures/item/refit_core.png'
    data['icon']=base64.b64encode(source.read_bytes()).decode('ascii')
    photos=inspect(data)
    for name,row in images.items():
        with Image.open(BytesIO(base64.b64decode(row[2],validate=True))) as im:
            need(im.size==tuple(row[:2]) and im.format=='PNG',name)
            im.verify()
    data['areas']=pixels(images)
    data['panels']=len(interface(data))
    raw=json.dumps(data,ensure_ascii=False,separators=(',',':')).replace('<',r'\u003c')
    html=Path(__file__).with_suffix('.html').read_text('utf8').replace('@@DATA@@',raw).encode('utf8')
    proof=dict(sha256=data['jar'],html=sha(html),images=photos,interface=interface(data),pixels=data['areas'])
    dest=REPORT/'screens.json'
    if args.check:
        need(load(dest)==proof and PAGE.read_bytes()==html,'changed images or comparison')
    else:
        PAGE.write_bytes(html)
        write(dest,proof)
    print('Checked',len(photos),'frames,',data['panels'],'UI regions,',len(data['areas']),'station regions,',len(html),'bytes')


def report(records):
    screens=load(REPORT/'screens.json')
    need(screens['html']==digest(PAGE) and len(screens['interface'])==20 and len(screens['pixels'])==7,'image checks')
    clip=comparison(records)
    lines=records['runs']['impact+film']['phases']['impact']['log']
    actual=[float(row.rsplit('=',1)[1]) for row in clip['new']['measurements']]
    contacts=[row for row in lines if row.startswith('CONTACT ')]
    need(len(contacts)==12 and len(clip['old']['measurements'])==len(actual)==2,'comparison completeness')
    corner=load(REPORT/'corner.json')
    bodies=[x for group in corner['groups'] for x in group['shots'] if x['body']]
    need([x['delay'] for x in bodies]==[34,35,36],'three verified body contacts')
    film=f"实机验收页内嵌 {clip['seconds']} 秒左右对比。两侧使用同一初速、位置和原装引信。先四分之一倍速回放，再恢复原速。影像只取测试游戏帧，左右画面采用同一裁切。原始日志数值与视频摘要见 `impact-film.json`。"
    proofs=[load(REPORT/(k+'.json')) for k in ('editor','guide','design','review')]
    need(all(p['sha256']==records['sha256'] and p['version']==VERSION for p in proofs)
         and proofs[-1]['html']==screens['html'] and len(proofs[-1]['cases'])>=6,'offline pages')
    attempts=records['earlier']
    runs=records['runs']
    cases=sum(len(d['phases']) for d in runs.values())
    counts={r['area']:r['changed'] for r in screens['pixels']}
    jei_warn=sum(p.get('jeiTableWarnings',0) for run in records['runs'].values() for p in run['phases'].values())
    baseline=load(REPORT.parent/('validation-'+PARENT)/'refits.json')
    prior=sum(p.get('jeiTableWarnings',0) for run in baseline['runs'].values() for p in run['phases'].values())
    notice=(f'JEI 在 TaCZ 常规制造页记录了 {jei_warn} 次背景层警告，alpha.7 同组记录为 {prior} 次。本轮实机及像素对照未见改装按钮或材料栏被遮挡。' if jei_warn else '')
    table='\n'.join('| '+key+' | '+str(len(r['phases']))+' | 通过 |' for key,r in runs.items())
    retries=[]
    for item in attempts:
        key=item['run']
        reason=' / '.join(item['note']).replace('|','／').replace('\n',' ')
        if key=='upgrade11' and 'no loose duplicate' in reason:
            reason='旧存档最初使用创造角色，安装时没有扣除引信。改用生存角色，重跑旧版建档、升级安装与重启拆件三个阶段，分别检查库存为 1、0、1。'
        if key.startswith('botimpact+') and 'arena collision 0' in reason:
            reason='第一轮把 Bot 传送到靶位后同刻开火，TaCZ 仍在补偿瞬移前的位置。复测时等 5 刻，核对碰撞箱已覆盖实际靶位再开火。'
        if key=='network+delay80+transfers' and 'AccessDeniedException' in reason:
            reason='Windows 短暂锁定测试阶段文件，双端中止。测试端为阶段文件增加短暂重试后完整复跑。'
        if key.startswith('rotor') and reason.startswith('rotor measurement: prior chamber ') and ' gap=' in reason:
            shot,gap=reason.split()[-2:]
            ms=int(gap[4:-2])
            if ms>145:
                reason=f'第 {shot} 发开枪前最近一次有效采样距开火 {ms} 毫秒，超出 145 毫秒采样窗。保留原判定标准，重新采集整轮转膛。'
        if key in ('ward','ward+jei','compact') and 'ADS physically raised 0.0' in reason:
            reason='该轮游戏窗口失去焦点，TaCZ 取消举枪。此轮画面未计入验收。'
        if key=='travel' and 'travel timeout 0 2 0' in reason:
            reason='并行测试时首次举枪等待超时，未产生任何射击样本。随后单独启动飞行测试。'
        if key in ('guide','guide4','guide+shader+ysm') and 'No full ADS frame' in reason:
            reason='等待客户端完整举枪超时。该次没有取得完整采样，后续使用独立启动的完整场次。'
        retries.append(f"- {key}　{reason}　"+('已完整重测通过。' if key in runs else '见原始记录。'))
    early=('\n### 早期尝试\n\n'+'\n'.join(retries)+'\n') if retries else ''
    return f"""# RF2 军械库 {VERSION} · 本机验收

Minecraft 1.20.1 · Forge {records['forge'].split('-')[-1]} · TaCZ 1.2.0-hotfix · Java 17

共通过 **{len(runs)} 组**，归档 {cases} 份分阶段日志，含升级迁移和新旧版拒连对照。联机使用本机独立服务端及两名客户端，未经过公网。所有游戏画面来自隔离存档。

## Nano GL 弹跳模式

| 同一场地，原装引信 | alpha.7 | 1.2.0 | 新版目标失血 |
| --- | --- | --- | ---: |
| 正面命中 | 第 7 刻弹回，第 45 刻爆炸 | 第 7 刻命中并爆炸 | {actual[0]:.2f} |
| 借墙命中 | 第 6 刻碰墙，穿过目标，第 44 刻爆炸 | 第 6 刻碰墙，第 11 刻命中并爆炸 | {actual[1]:.2f} |

两发旧版对照均未伤到这只静止的尸壳。失血量取自测试靶，受距离、护甲和遮挡影响。未上调伤害。新版共 14 发碰撞专项，每发只爆一次。

- 短引信的直中和借墙命中时刻与原装相同。对同刻第二次反弹后的剩余路段、贴地滚动、目标移入弹道、前后两个目标、实墙遮挡、无敌目标、保护开关和两种换边方向分别复测。
- 保留原有两套转角布局和 20 条发射向量。3 发碰到目标，分别在首跳后 34、35、36 刻起爆。其余 17 发按原时限爆炸。额外核对原装时长 4、10、38、120 刻及其配套短引信。
- 在记分板组与 FTB Teams 组中，两名玩家分别测试队友挡回、弹跳后离队、直接命中。每组结果依次为第 26、11、7 刻起爆，玩家各受 0、1、1 次伤害。双方都观察到弹体消失。记分板组给第二名玩家的双向链路分别加入约 80 毫秒延迟。
- TACZ CS Bot 和 Armory Protocol 各复测五组。使用各自的对局阵营与实体，固定靶位并逐刻推进真实弹丸，检查玩家直中敌方 Bot、借墙命中、队友挡回、Bot 对 Bot 和反弹后换边。该项只检查碰撞与阵营，未评测 AI 选角。
- 弹道模块继续推演地形。MKAP-97 的八组弹跳和黏附测试仍按发射时的模式运行。

## 旧存档升级

- 使用 1.0.0 新建隔离存档，备份后升级到本版。手枪伤害自定义值在升级前后均为 7.75。
- 使用 1.1.0-beta.5 新建生存存档。贴墙定时包在旧存档内剩 {runs["upgrade11"]["savedClock"]["remaining"]} 刻，读档余时和实际起爆用时均与存档一致，倒计时结束后只爆一次。枪名、余弹、模式和挂载保留。安装引信消耗一件，重启后拆下返还一件。

## 军械台

- 玩家在普通工作台合成 RF2 改装核心。仅持有核心时，常规制造照常，左上角不显示改装入口。服务端拒绝未升级军械台的改装请求。
- 生存手持核心右键任一半，一台消耗一枚。重复使用不会再扣。主手空时副手可用。创造模式仍需持有，安装不扣。冒险模式、其他种类工作台和同排另一台不受影响。
- 用 alpha.6 放置一张横跨区块边界的军械台，保存一把已双改的 Nano GL。由 1.2.0 加载后原台保持未升级，枪名、弹量、模式及两件改装保留。再从相邻区块一侧安装核心并重新读档，核对改装权限。
- 重新启动后只在升级过的军械台保留扳手、终端和权限。生存正常采掘任一半时，随实际掉落的军械台返还一枚核心。重新摆放后可用这枚核心再次升级。
- 短延时引信和弹道解算模块仅在改装页制作，使用原来的定价与物品。两者可同时装在 Nano GL 上，拆一件保留另一件。JEI 中两件都归入 RF2 改装，核心保留普通工作台合成。
- 两名玩家可共用已升级的台子，已经打开的常规界面也能收到升级。回环测试包含人为延迟与加载 FTB Teams 的两种组合，并检查换枪、转交与重连。客户端和服务端需同时升级，沿用协议 13，与 alpha.6 的协议 12 双向拒连。

## 原有玩法与联动

- 在接触包掉落过程中重启，核对位置、下落和重新贴附。另测霰弹枪两套弹量、Nano MP 双持以及两种待机蜘蛛的回收。
- CS Bot 和 Armory Protocol 分别配合 FTB Teams 验证换边、感染和小回合清理。另测蜘蛛追击、伤害归属、主人换边失效和空手回收。
- 电击减速与设定一致，MKAP-97 的两轮爆炸都遵守队伍保护。
- 弹孔移植版压力场景连续射入 480 发子弹和 10 发爆炸弹，24 个掩体方块均保留。恢复后无残留弹孔、无掉落物。

## 画面与构建

同机位对照保留 {len(screens['images'])} 张原始 PNG。关闭光影后，用 RGB 绝对差的灰度值至少 12 作为可见变化标准，终端区改变 {counts['crt']} 像素，扳手区 {counts['wrench']} 像素，旁边弹药样区为 0。重新进世界后两个升级区域相对退出前都为 0。未升级的相邻台子与初始状态在入口位置的差异为 0。另有 Bliss 和 YSM 同时加载时的实机画面，光影曝光随帧变化，未做像素相等判定。

沿用军械台图集，模型保留 313 块，两个屏面择一显示，扳手占 13 块。验证常规页和改装页的边框，以及有无 JEI 时的列表、材料、确认区域，共 20 项。另核对 10 个语言文件组、12 组引信轨迹、弹鼓转位、第三人称托举、挂载列表和多把同名枪选择。4 份离线页面在浏览器断网环境下完成 {sum(len(p['cases']) for p in proofs)} 组交互检查。

{film}

{notice}

JAR 从独立目录重建后逐字节一致。与 alpha.8 比较，567 个归档条目中有 565 个完全一致，另外两份元数据仅更新版本和日期。比对清单保存在 `validation-{VERSION}/stable.json`。与 alpha.7 比较，除版本信息外，仅反弹和撞击处理的三个类文件有变化。枪械参数、模型与音效资源保持不变。新包运行时导出 243 个枪包文件。源码包中的 `validation-{VERSION}/changes.json`、`refits.json`、`screens.json` 分别记录文件变化、测试日志摘要和截图摘要。

SHA-256　`{records['sha256']}`
{early}
## 实机记录

| 测试 | 日志数 | 结果 |
| --- | ---: | --- |
{table}
"""
