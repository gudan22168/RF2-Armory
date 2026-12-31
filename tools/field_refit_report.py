"""Write the reader-facing first refit report from the checked local records."""
from pathlib import Path
from statistics import median
import re
import sys
from field_refit_check import ROOT, load, digest, need, verify
from field_review import NAME, REPORT, VERSION, PAGE, summary

def log(data,scenario,phase=None):
    return [s for k,p in data["runs"][scenario]["phases"].items() if not phase or k==phase for s in p["log"]]

def table(rows):
    text=[]
    for i,(n,spacing) in enumerate([(0,0),(64,1),(64,2),(256,1),(256,2)]):
        for name,label in [('still','站定'),('cross','穿行'),('settled','重贴后')]:
            values=[r for r in rows if r['layout']==i and r['condition']==name]
            if not values:continue
            def mid(key):return median(r[key] for r in values)
            count=f'{n} 包，中心距 {spacing} 格' if n else '空场'
            text.append(f"| {count} | {label} | {len(values)} | {mid('p50'):.3f} | {mid('p95'):.3f} | {mid('fps'):.2f} | {mid('frameP95'):.2f} | {mid('frameP99'):.2f} |")
    return '\n'.join(text)

def launches(r):
    rows=[]
    for line in log(r,'twins'):
        match=re.fullmatch(r'twin (\d+) slot=(\d+) part=(\w+) direct=(\w+) fired=(\d+) first=(-?\d+) burst=(\d+) duration=(\d+)',line)
        if not match:continue
        index,slot,part,direct,start,contact,burst,elapsed=match.groups()
        name='Alpha' if slot=='0' else 'Bravo'
        mode='直击' if direct=='true' else '弹跳'
        part='短延时' if part=='true' else '原装'
        if direct=='true':contact='—'
        rows.append(f'| {int(index)+1} | {name} | {mode} | {part} | {start} | {contact} | {burst} | {elapsed} |')
    need(len(rows)==6,'twin shot table')
    return '\n'.join(rows)

def return_shots(data):
    rows=[]
    for case,label in [('network+delay80+transfers','原版队伍，B 双向各加 80 ms'),('network+ftb+transfers','FTB Teams')]:
        lines=log(data,case,'dedicated')
        for phase,kind in [(30,'较快'),(31,'较慢')]:
            row=next(s for s in lines if s.startswith(f'RETURN phase={phase} '))
            vector=re.search(r'blast=\(([^)]+)\)',row)
            need(vector is not None,'return position')
            _,_,z=map(float,vector[1].split(','))
            near,far=map(float,row.split(' damage=')[1].split()[0].split('/'))
            distance=float(row.split(' distanceToA=')[1].split()[0])
            need((near>0)==(phase==31) and (far>0)==(phase==30), 'control health')
            need(phase!=31 or distance<3.25,'protected player in range')
            rows.append(f'| {label} | {kind} | {z:.2f} | {distance:.2f} | {near:.2f} | {far:.2f} | 0 |')
    return '\n'.join(rows)

def results(data):
    info=summary(data)
    runs=data['runs']
    pack=load(REPORT/'pack.json')
    checks=pack['tests']
    projects=load(REPORT/'workshop.json')
    snaps=load(REPORT/'screens.json')
    trajectories=load(REPORT/'traces.json')
    diagram=load(REPORT/'corner.json')
    need(snaps['html']==digest(PAGE),'review file')
    need(len(snaps['interface'])==14 and not any(t['changedPixels'] for t in snaps['interface']),'workbench layout')
    pages=[load(REPORT/(s+'.json')) for s in ('editor','guide','design','review')]
    need(all(p['sha256']==data['sha256'] for p in pages) and pages[-1]['html']==snaps['html'],'page proof')
    tests=sum(len(p['cases']) for p in pages)
    samples=info['performance']
    ticks=sum(x['ticks'] for x in samples)
    peak=max(x['max'] for x in samples)
    worst=max(x['p95'] for x in samples)
    frames=sum(x['frameCount'] for x in samples)
    late=sum(x['slow'] for x in samples)
    names={'tacz':'TaCZ','jei':'JEI','yes_steve_model':'Yes Steve Model','ftbteams':'FTB Teams','ftbchunks':'FTB Chunks',
           'ftblibrary':'FTB Library','architectury':'Architectury','visceral_block_holes':'BLOCK-HOLES Forge',
           'lrtactical':'LesRaisins Tactical Equipments','taczcsbot':'TACZ CS Bot','tacz_armory':'Armory Protocol'}
    deps='、'.join(names.get(k,k)+' '+item['version'] for k,item in sorted(data['dependencies'].items()))
    changes=[r for r in trajectories['matched'] if r['angle']==45][0]
    far,near=[changes[k][-1][0] for k in ['standard','short']]
    cover=[]
    for i,group in enumerate(diagram['groups'],1):
        for short in [False,True]:
            hits=[s['damage'] for s in group['shots'] if s['short']==short]
            a,b=[sum(row[k]>0 for row in hits) for k in range(2)]
            cover.append(f"| {i} | {'短延时' if short else '原装'} | {a} / {len(hits)} | {b} / {len(hits)} |")
    statuses=[]
    for row in data['earlier']:
        reasons={
            "ADS physically raised":"窗口失焦，举枪进度停在零",
            "scoreboard TaCZ safe":"贴地同刻的命中框与显示位置不同步",
            "host HUD client contact":"换队后过早读取 HUD",
            "drag took effect":"脚本松开鼠标中断拖动",
            "B short return shot":"测试脚本用手枪替换了 B 的发射器",
            "one hostile damage":"较快的一发越过唯一的近靶",
        }
        issue=next((v for k,v in reasons.items() if k in row['note'][0]),row['note'][0])
        status="通过" if row['run'] in runs else "尚未通过"
        statuses.append(f"| `{row['run']}` | {issue} | {status} |")
    need(all(item["run"] in runs for item in data["earlier"]),"missing retest")
    mk=load(REPORT/'rebuild.json')
    flight=next(x for x in log(data,'fuse') if x.startswith('matched id=25 '))
    launch,start,end=map(int,re.search(r'launch=(\d+) contact=(\d+) burst=(\d+)',flight).groups())
    sec1=next(x for x in log(data,'upgrade11') if x.startswith('Legacy11 ')).split('remaining=')[-1]
    sec2=next(x for x in log(data,'upgrade11') if x.startswith('OLDLOADED ')).split('remaining=')[1].split(' ')[0]
    return f"""# RF2 军械库 {VERSION} · 本地验收

2026-12-30　Minecraft Java 1.20.1 · Forge 47.4.29 · Java 17

同一份候选 JAR 的 {len(runs)} 组场景有通过记录，涉及 {info['logCount']} 份日志摘要。另有 {tests} 项离线页面检查。第三方模组按场景组合安装。测试覆盖本机单人、局域网双客户端及本机独立服，未进行公网异地联机。没有使用玩家常用存档或私人人物模型。

**JAR SHA-256**　`{data['sha256']}`

这份报告中的实际步骤可在源码的 `tests/forge/README.md` 查阅。离线实机验收页有 {len(snaps['images'])} 张原尺寸画面、逐轮表格和可下载的逐刻数据。已归档的验证记录位于源码包的 `validation-{VERSION}`。

## 1　界面与物品

- **制造和改装**　改装页引用 TaCZ 已有的两张界面材质。实测从军械台进出，旋转、缩放、重置、确认和返回。原配方仍被选中，扣料数量刷新。采用普通背包与副手供料的用例也通过。
- **实机画面对照**　1,600 × 900，界面缩放 3。对齐两页相差的 3 个纵向像素后，预览边框、缩放按钮、滚动箭头、材料与确认框等 8 处取样的 RGB 值逐像素一致。另把安装页、改包页各自与启用 JEI 的同页对比，两页的选择区、材料区、操作区共 6 处均相同。坐标见 `screens.json`，比较范围排除了动态模型和所在世界。
- **创造页和 JEI**　「RF2 军械库」中有 14 把枪、3 种专属弹药、7 种投掷物、引信与台子，合计 26 项。搜索结果中相同 26 项各一份。TaCZ 其他分类中没有重复的 RF2 条目。7 种通用弹药继续由 TaCZ 提供。JEI 的枪支列表有 14 个唯一枪种，引信配方能查到一次。
- **挂载**　长按、松手后保持打开、分类独立折叠、改绑鼠标、库存清空、行重排、取消和手持状态都在游戏内检查。副手有旧款、自动选择或挂着其他投掷物时不弹换挂。改完最后两包，退出保留定时型 ×0。主动换挂后为接触型 ×4。旧确认迟到不会覆盖新选择。
- **语言**　简中、繁中、英、日、韩、德、法、西、葡、俄，每种检查 169 项。每种均在可布局宽度 320 的窗口保存了安装、改造、换挂和列表画面。长词会缩小，仍建议由母语玩家复核表达。
- **资源**　JAR 共 {checks['entries']} 个条目，内置枪包 240 个文件。静态检查报告 {len(pack['errors'])} 个错误、{len(pack['notes'])} 条提示。保留上版 57 个 OGG 及声音映射，按字节比较一致。此结论不包含这次未重录的主观音量测试。

## 2　两把枪，一只引信

`twins` 使用两个实际物品和一次军械台制作。Alpha 起始 3 发，Bravo 起始 5 发。前两发后，把同一只引信拆下移到 Bravo。每发出膛后切换原枪模式，并将原枪换到副手或作为掉落物放到世界中。两把枪最终剩余 0 和 2 发，零件拆回背包后合计 1 只。

| 发次 | 枪 | 模式 | 引信 | 发射刻 | 首次有效弹跳刻 | 引爆刻 | 实际间隔 |
| ---: | --- | --- | --- | ---: | ---: | ---: | ---: |
{launches(data)}

弹跳间隔从首次有效碰撞起算，直击间隔从出膛起算。6 发都只结算一次。独立的长飞行对照中，短引信弹出膛后飞行了 {start-launch} 刻才首碰，又过 {end-start} 刻才爆炸。实体首碰、贴地滑行、二次碰墙、取消的碰撞分别验证。服务器设为 4、10、38、120 刻时，短延时对应 2、5、20、63 刻。

12 组成对轨迹的前 20 个采样点全部重合。以向下 45° 的固定初速样本为例，从首碰到爆炸前最后一次采样的水平距离，原装约 {far:.2f} 格，短引信约 {near:.2f} 格。距离受发射角度、墙面、各种碰撞和服务器配置影响。

| 转角布局 | 引信 | 近靶扣血次数 | 远靶扣血次数 |
| --- | --- | ---: | ---: |
{chr(10).join(cover)}

同一拐角换两组固定尸壳靶位。每组采用五个略有不同的初速度，各发射一对。第一组两者都越过最近的靶，第二组出现近远分工。这个测试只说明特定角度和距离下的取舍。

## 3　接触型炸药包与材料结算

| 操作 | 实测 |
| --- | --- |
| 制造、预览、取消 | 一份材料对应一只短引信。改名、移物、已移除的工作台和过期确认均不会扣料。 |
| 满包拆件 | 无空间时不掉落、不复制。腾出位置后正常返还。 |
| 批量改造 | 4 改 1、4 改 2、16 改 16、叠入已有堆栈和先扣料腾格均按预览结算。材料少一份或空间不足时整批拒绝。 |
| 改包与重载 | 覆盖引信材料、接触包附加材料和全局弹跳时间。实时调价会令旧预览失效，已装零件仍可拆下。尝试覆盖固定原包的配置被拒绝。 |
| 表面与触发 | 地、顶和四面墙均按实际表面贴牢。飞行中、刚撞到表面、擦过八角空隙、隔实体墙、本人、被动生物和掉落物不触发。跨过压板的快速目标能触发。主人踩在上面不妨碍其他目标触发，主人仍可能受爆炸伤害。 |
| 直击和重贴 | 近战、箭和 TaCZ 直击能无爆炸损毁接触包，附近爆炸不会连锁。定时包仍按默认 70 刻计时。连续两次失去支撑、下落中退出重进、重新贴附、只在新位置起爆均有记录。 |

直击与爆炸保护的四组开关组合分别在原版队伍、FTB 小队和两种 Bot 的场景下检查。下表以常规模式、允许 PvP 和原版队伍允许友伤为前提。放置者本人不会触发。仅怪物开关启用时，玩家与对局 Bot 不能踩响。

| 直击保护 | 爆炸保护 | 队友直接命中包体 | 队友触碰 |
| --- | --- | --- | --- |
| 开 | 开 | 保留 | 不触发 |
| 开 | 关 | 保留 | 触发 |
| 关 | 开 | 损毁 | 不触发 |
| 关 | 关 | 损毁 | 触发 |

## 4　联机与旧档

- **服务端**　{info['local']} 组本机独立服正常入服记录。基础环境、FTB Teams、分别接入两种 Bot、延迟和换队用例分开跑。另有两组内置服双端对照。协议 10 与 11 混用时，两个方向都在登录阶段被拒绝。
- **库存**　同名、同模式且余弹相同的两把枪，选择第二格后仅该格装上引信。两人共用同一台，重复提交后各自只安装一次。A 连发两次拆卸确认并马上断开，重进后身上仅一只。在两组双向换枪复测中，B 每次都用 A 的枪发射两枚弹跳弹。弹丸碰到受保护的 A 并反弹，A 无伤且没有位移。B 随后自己拆卸。补测同时改包，A 确认后关页，B 独立改完两批并手动换挂。两边数量与各自材料逐项核对。
- **同步**　空中换枪和 B 较晚进入视野时，两个客户端均看到弹跳物消失并且服务端只结算一次。7 种投掷物各用手持和持枪投出，两个客户端均核对类型。两端都看到接触包掉落并重新贴附。
- **离线与对局**　A 离线后，B 仍享有当前队伍保护。箭在空中时 B 离队，命中按新关系结算。对局中按当前阵营、局外按小队。换边、同刻换回、感染、小回合结束和卸载后重新加载均检查。对局状态由测试程序调用联动接口构造，未覆盖所有第三方地图规则。
- **模拟延迟**　B 端进入游戏后，分别在两个方向加入 80 ms 队列。实测两个方向增加的中位数为 {info['lag'][0]:.2f} 和 {info['lag'][1]:.2f} ms。这是本机消息延迟，未验证跨地区延迟、抖动、丢包与第三方代理。
- **升级**　从 1.1.0-beta.6 生成的隔离测试存档升级。旧六款物品、挂载、枪名、模式和余弹保留，旧枪按原装处理。墙上旧定时包退出前剩 {sec1} 刻，读取时剩 {sec2} 刻，又过 {sec2} 刻起爆，标识与贴附方向一致。新接触包、原装与已装引信的枪也经过再次重启。备份与回退需同时保留旧 JAR、配置和旧世界。
- **旧功能**　Nano MP 举枪进度 1.0，双持左右手分别扣弹。霰弹枪两组弹量从 5 / 3 到 4 / 2。MKAP-97 分波、电击减速开关、两款蜘蛛回收、磁轨枪 Bot 的射击间隔、对局弹孔恢复与领地保护均回归。YSM 仅覆盖加载后的武器与回收流程，未载入私人皮肤或光影。

### 换枪后的弹跳与伤害

这里用换来的枪初始化真实 TaCZ 弹丸，固定最后一段的入射速度与位置，独立检查碰撞与伤害。两次都在首次接触 A 后 20 刻起爆。A 位于 Z = 5.5。原近靶位于 Z = 6.8，增加的远靶位于 Z = 11.6。下表距离从 A 的脚底坐标量到爆点，扣血使用测试怪物实际生命值的差。

| 环境 | 入射 | 爆点 Z | 距 A / 格 | 近靶扣血 | 远靶扣血 | A 扣血 |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
{return_shots(data)}

近靶在较快一发中没有受伤。保留它、增加远靶后证实室外平地上较快的一发滚得更远。第二发的爆点距 A 小于 3.25 格，玩家在爆炸范围内受保护。每次有且只有一个靶收到一次伤害事件。初速由测试固定，不代表另一种可选射击模式。

本轮用到的依赖包括 {deps}。完整版本及校验值见 `refits.json` 的 dependencies。它们不随包分发。

## 5　模型与性能

- {len(projects)} 份可编辑模型，检查 {sum(x['elements'] for x in projects.values()):,} 个元素，其中 {sum(x['cubes'] for x in projects.values()):,} 个立方体、{sum(x['meshes'] for x in projects.values())} 个网格，共 {sum(x['faces'] for x in projects.values()):,} 个建模面。另测六把枪与六件物品的连通性、蜘蛛动作与连杆接点。面数指模型记录，不等于每帧 GPU 实际提交量。
- Nano GL 的全部可切换结构由 328 个方块、1,755 面增至 333 个方块、1,780 面。沿用 512 × 512 图集与单一材质，短引信和原装显示互斥。定时包 44 个方块、224 面，接触包 39 个方块、199 面。已贴牢的接触包超过 8 格使用 6 个方块、15 面的简化网格。
- 独立副本重新生成枪包与模型后，{len(mk['files'])} 份生产和建模文件逐个一致，JDK 17 带 lint 重编译与候选 JAR 的 SHA-256 相同。测试探针不会进入模组。

**性能环境**　Intel Core i5-13600KF / {info['device']}。内置服，渲染和模拟距离各 5 区块，关闭垂直同步，240 FPS 上限。未开光影。固定地图预热后，放置者分别站定、沿相同路径穿行。随后整排移除支撑，另测重贴后的静止阶段。

| 布置 | 状态 | 轮次 | 服务端 P50 毫秒 | 服务端 P95 毫秒 | 平均 FPS | 帧间隔 P95 毫秒 | 帧间隔 P99 毫秒 |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
{table(samples)}

上表同一条件按列取各轮中位数。每轮 1,200 刻，约 60 秒。记录覆盖 {ticks:,} 个服务端刻和 {frames:,} 帧。耗时最高的一轮 P95 为 {worst:.3f} 毫秒，全样本最慢单刻 {peak:.3f} 毫秒。帧间隔超过 33.33 毫秒共 {late} 次。采样不含切换布置、成排移除支撑和引爆阶段。

移除支撑的 640 个接触包全部重新贴住，布置数量不变。四组阵列分别让合格目标逐个触发，共 640 次，无漏触发或重复引爆。上述结论只适用于这组机器与场地。没有人为设置铺设数量上限。逐刻原始记录在 `timings.csv.gz`。

## 6　复测与已知限制

- **重试**　最终采用的独立服记录中，首次入服前超时重试 {info['retries']} 次。内置服访客额外尝试连接 {info['reconnect']} 次。成功入服后的正常断开与用例要求的主动重登没有计为超时。
- **JEI**　测试记录里有 {info['warnings']} 条底层 GunSmithTableScreen 的背景提醒。改装层主动挡住原制造层。带 JEI 与基础客户端的材料、选项和确认区域均可见，实际点击和返回通过。其他界面模组和材质包仍需按包验证。
- **较早的失败**　多客户端并行时，失去焦点的客户端无法保持举枪。改成独占窗口录制。录制脚本先前在拖动开头释放了缩放按钮，现先完成缩放再按下。早期目标放置脚本在贴地的同一刻强制射击，TaCZ 会用上一刻位置修正命中框。复测改为贴稳后等两个世界刻，核对命中与目标实体编号。换队后也留出两轮 HUD 同步时间。补测双向交换时，测试脚本曾在验完直击后把 B 的手枪当成交换物。现保留原枪，服务端和两名玩家都核对对方的枪名和安装状态。最初仅设近靶时，较快的一发未击中它，详见上面的双靶对照。
- 网络条件、其他模组组合、真实玩家长时间游玩和历史存档中的自定义数据仍可能带来差异。这里没有在玩家实际存档试升级，也没有发布到任何平台。

下面保留 {len(statuses)} 条早期失败记录。每个用例都已经复测通过。原始错误和复测数据分别保存在 `refits.json` 的 `earlier` 和 `runs` 中。

| 用例 | 当时未通过的检查 | 本次复测 |
| --- | --- | --- |

{chr(10).join(statuses)}
"""

def main():
    if VERSION=='1.2.0':
        from field_station_review import report
        body=report(verify(resources=False))
    else:
        body=results(verify(resources=False))
    doc=ROOT/(NAME+'-检查报告.md')
    if '--check' in sys.argv:
        need(doc.read_bytes()==body.encode('utf8'),'report changed')
    else:doc.write_bytes(body.encode('utf8'))
    print(doc.name,len(body))
if __name__=='__main__':main()
