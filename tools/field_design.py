"""Build an offline, illustrated field guide to the RF2 refits. Run after the Forge captures."""
from base64 import b64encode
from pathlib import Path
from html import escape as h
import json
import re

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'RF2_Armory/assets/rf2'
ART = ROOT / 'media/refits'
VERSION = json.loads((ASSETS/'gunpack_info.json').read_text('utf8'))['version']
NAME = 'RF2-Armory-' + VERSION + '-武器设计与改装准则'
MANUAL = 'https://www.videogamemanual.com/PS2/Red%20Faction%20II%20%28USA%29.pdf#page='
REF = {
    'steam': ('Steam 发行页', 'https://store.steampowered.com/app/20550/Red_Faction_II/'),
    **{str(n): ('原版说明书 · PDF '+ str(n) +' 页', MANUAL+str(n)) for n in (15,28,29,30,32)}
}
# Name, visual evidence from local reference views, role in this port, guardrail.
GUNS = [
    ('nano_gl', 'Nano GL', '纳米榴弹发射器', '大块橙黄前罩与弹鼓相接，细尾托在后面收住重量。', '让弹跳弹绕过遮挡，或直接命中眼前目标。', '保留橙色前罩的整面轮廓。状态留在枪背的小窗，侧板留给结构和接缝。'),
    ('mkap97', 'MKAP-97', '反步兵榴弹发射器', '深色锥头和绿色上下机体围出一道空隙。', '一次覆盖多点，黏附弹在通道里分波起效。', '别把空隙填成方盒。若压窄散布，就要少覆盖一部分通道。'),
    ('wasp', 'WASP', '火箭筒', '粗直筒身从头贯到肩部，外壳偏黄褐。', '端起重武器，向开阔方向打出一枚火箭。', '保住筒口和肩部的比例，别让外置小枪、镜架淹没主筒。本包按 PC 实录保留现有开火方式。'),
    ('railgun', '磁轨枪', '穿透与预警', '枪口是两条分开的长轨，后部骨架透空。冷色亮线沿能量通道走。', '透过遮挡发现目标，抓住一次射击机会。', '两条轨之间必须看得见空隙。束光从轨心出来，敌方视角能读到来向，保留射后空档。'),
    ('nicw', 'NICW', '复合步枪', '蓝灰色阶梯机匣、细长枪管，下方有第二条结构线和少量红色状态点。', '用步枪持续交火，遇到掩体后的人再动用榴弹。', '让枪口、枪下结构和两套弹量分别可读。保留一次切换的明确反馈。'),
    ('shotgun', 'RF2 霰弹枪', '近身与点燃', '前护罩宽厚，顶部顺着弧线收拢。红光藏在凸起内部。', '普通霰弹近身止敌，燃烧弹延续压制。', '弧面优先。光从凹槽里透出，空出准星下缘。两套弹量各自结算。'),
    ('nano_mp', 'Nano MP', '纳米冲锋手枪', '细红线沿深色外框折返，握把前有透空，双管前端很短。', '保持灵活，近身倾泻火力。', '不要在顶面竖起新准具。改动后用小目标复测腰射、举枪和双持，中心点上下都应留白。'),
    ('pistol', '制式手枪', '常用副武器', '短而平的上机匣压在方形扳机护圈上，握把有明显斜度。', '瞄准、射击和收枪都直接。', '握把与套筒保持主次。让单持、双持都能认出同一把短枪。'),
    ('machine_pistol', '冲锋手枪', '紧凑火力', '直弹匣和枪头下方的开口护圈，把紧凑外形分成上下两层。', '用短距离连射填补换枪的空档。', '保住短机匣和直弹匣的对比。枪口延伸不能让它变成另一把消音冲锋枪。'),
    ('silenced_smg', '消音冲锋枪', '单发与持续射击', '消音筒细长，暗色护罩与低矮枪托接成一体。', '点一下打一发，副模式按住持续射击。', '优先保留筒体长度和低矮轮廓，检查切枪声是否比实际开火更抢耳。'),
    ('assault_rifle', '突击步枪', '中距离主武器', '弧形弹匣、长枪管和透空枪托一眼可辨。', '三连发与全自动之间选择节奏。', '弧匣和枪托不应被护壳包住。改变连发节奏时，要让另一档仍有理由使用。'),
    ('precision_rifle', '精准步枪', '持续精确射击', '深色窄前段、浅色边线和纵向开口构成一个拉长的框架。', '在连续射击之间快速校正下一发。', '让枪身线条指向目标，保留轻便的瞄准信息。用连续跟枪验证，别照搬狙击镜的视野遮罩。'),
    ('sniper_rifle', '狙击步枪', '远距选点', '极细的长枪管、分离的瞄具和浅色枪托组成三段。', '找到一个窗口，瞄准后只打一发。', '现代化处理留给刻线、留白与文字层级。侧视仍应认出长管和镜筒。'),
    ('hmg', '重机枪', '持续压制', '粗前段、外露供弹和伸出的支撑结构，把重量放到枪口一侧。', '用持续火力压住一条通道。', '保住供弹动作和前部重量感。若提高机动，就得重新考虑持续射击的代价。'),
]
NOTES = [
    ('先问这把枪解决什么问题', '发行页把主角 Alias 定位为爆破专家，并把可破坏场景、多种专用武器和双持放在同一套玩法里。', '走廊、拐角和掩体就是区分武器的试题。让改件改变玩家何时动手、打哪里、愿意冒什么险。', ['steam']),
    ('副开火改变处理局面的办法', '原版说明书中，NICW 可以在步枪与榴弹之间切换，霰弹枪能换用燃烧弹，Nano GL 则有碰撞引爆与计时弹。MKAP-97 还可以用黏附弹封路。', '先写出两种用法各自最适合的局面。若新档只让原打法更强，保留原装的理由就消失了。', ['28','29','32']),
    ('威力要给对手留下线索', '说明书把磁轨枪的高威胁和漫长装填放在一起介绍。原作 HUD 也把武器弹量、手雷信息分区。', '进攻方需要看懂自己能否再打，防守方需要看懂危险来自哪里。用枪口、状态灯、短音效和可见的间隔分别表达。', ['28','15']),
    ('先读轮廓，再读细节', '对照项目内的原作侧视参考，Nano GL 的橙黄外壳、磁轨枪分开的双轨、Nano MP 的透空框架都能在小图中辨认。普通制式装备更少发光，纳米武器才常用细线或局部亮点。', '先涂黑剪影，再看拐角和留空，最后加小面积发光。枪背给持枪人看，外侧给旁人看，真正需要瞄准的信息留到视线里。', []),
]
GATES = [
    ('用途', '能否各举一个更愿意带原装、改装的房间或距离？'),
    ('轮廓', '缩成背包图标、盖住颜色后，还认得枪型和原来的空隙吗？'),
    ('功能', '这个开关、灯或窗口是否有明确用途，是否能用现有结构承载？'),
    ('视线', '小窗口和常用视野下，腰射、举枪、换弹、检视都看得清目标吗？'),
    ('反馈', '背后、斜前方和被击中者各能看见需要的信息吗？颜色之外有形状提示吗？'),
    ('拆装', '更名、余弹、模式、堆叠、同款两把枪、存档与重登都能正确往返吗？'),
    ('多人', '别人能看见变化吗？队友保护、换边、回合结束和损毁是否符合预期？'),
    ('成本', '对比改前改后面数、材质占用和多实体场景，能说明新增结构值在哪里吗？'),
]
CASES = [
    ('Nano GL  ·  弹道解算模块','举枪时预判第一次反弹。装短引信后，方向线也按新的时间截止。','需要材料和举枪时间。虚线只提示方向，散布、移动目标和第二次碰撞仍由玩家判断。','原灯条两端各亮一枚琥珀菱形，对应准星里的首跳标志。上沿双箭头只代表短引信。'),
    ('Nano GL  ·  短延时引信','没撞到敌人时，缩短首跳后的等待，适合封住较近的路口。两种引信打到敌人都会立刻爆炸。','同一发弹更早结束行程，远处目标可能够不到。直击、反弹力度、伤害沿用原设。','枪顶原窗略微抬高，双箭头提示短延时。侧板不开第二块屏，右下角只在弹跳模式提示。'),
    ('炸药包  ·  接触型','贴牢后等待合格目标碰到包体，能在路口留守。','能被有效直击直接损毁，无法回收或返料。定时型可依靠倒计时主动施压，仍不受直击损毁。','保留红壳和灯条，用凸起压板、向下箭头替代计时刻度。颜色相近时也能读出触发方式。'),
]
def image(path):
    return 'data:image/png;base64,'+b64encode(path.read_bytes()).decode('ascii')
def links(keys, html):
    parts=[]
    for k in keys:
        label,url=REF[k]
        if html:
            parts.append('<a href="'+url+'" target="_blank" rel="noreferrer">'+h(label)+' ↗</a>')
        else:
            parts.append('['+label+']('+url+')')
    return '　'.join(parts)
def markdown():
    lines=['# RF2 Armory 的武器设计与改装准则','',
           '适用版本 '+VERSION+' · 创作笔记 · Minecraft 1.20.1 / Forge / TaCZ','',
           '先让人认出这把枪，再让人看懂改了哪里。装上改件后，要多一个有用的选择，也要留下愿意换回原装的场合。','',
           '## 从原作能读出什么','',
           '下列玩法依据发行资料和 PS2 说明书。形态观察来自本地原作模型与用户提供的实机参考。设计判断属于本项目。不同平台的副开火有差异时，本包沿用已核对的 PC 实机表现。','']
    for title,observe,choice,keys in NOTES:
        lines += ['### '+title,'',observe+links(keys,False),'','落到 RF2 Armory，'+choice,'']
    lines+=['## 如何识别已升级的军械台','',
            '普通工作台合成 RF2 改装核心。右键安装后，桌面弹药与弹匣之间多出一把小扳手。终端沿用原来的显示区域，把枪械示意图换成扳手、引信和解算线路。桌子并排时，第一眼从扳手认出哪一台能改装，走近再看屏幕。','',
            '只有升级过的台子显示左上角入口。常规页保留枪械、弹药与投掷物，零件的制作和装拆都在改装页。','']
    lines+=['## 第一批改件的取舍','']
    for title,gain,cost,shape in CASES:
        lines += ['### '+title,'',gain+cost,'',shape,'']
    lines+=['默认 38 刻缩至 20 刻。以相同初速向下 45° 射向平地，首次碰撞至引爆前最后一帧服务端采样的水平距离为 14.33 格和 9.84 格。首碰后的前 20 个采样点重合。在同一个贴墙拐角测试两组靶位，20 发里有 3 发碰到目标提前起爆。第一组两种引信都越过了近靶。第二组短引信 5 次都伤到近靶，原装 5 次都伤到远靶。以上都是固定条件样本。','',
            '## 逐把检查','',
            '| 枪型 | 轮廓线索 | 本包用途 | 改装边界 |','| --- | --- | --- | --- |']
    for _,title,_,outline,role,rule in GUNS:
        lines.append('| '+' | '.join((title,outline,role,rule))+' |')
    lines+=['','## 每件改装交付前','']+['- [ ] **'+label+'**　'+item for label,item in GATES]
    lines+=['','## 下一件怎么起稿','',
            '用一个有转角和直道的房间做对照。先写「我带它是因为____，在____我会换回原装」。沿用已有外壳、按钮或刻度，只改能解释这个取舍的部分，再验证持枪、旁观、挨打三种视角。未通过就先删掉多余的结构。','',
            '反例是给所有枪加同一块侧屏、整圈灯带和抬高的缺口瞄具。它们会同时改变侧影、遮住中心，还不告诉玩家该换哪一种打法。','']
    return '\n'.join(lines)

def build():
    assert len(GUNS)==len(set(k for k,*_ in GUNS))==14
    panels=[]
    for i,(key,title,role,outline,play,rule) in enumerate(GUNS):
        panels.append(f'''<article class="gun" id="g-{key}" data-idx="{i}">
        <div class="profile"><span class="serial">{i+1:02d}</span><img src="{image(ASSETS/'textures/gun/slot'/(key+'.png'))}" alt="{h(title)} 物品图"></div>
        <div class="labels"><small>{h(role)}</small><h3>{h(title)}</h3></div>
        <div class="details"><p>{h(outline)}</p><p><b>用途</b>{h(play)}</p><p><b>保留</b>{h(rule)}</p></div></article>''')
    notes=''.join(f'<article class="note"><span class="number">{i:02d}</span><div><h3>{h(title)}</h3><p>{h(obs)}</p><p class="source">{links(keys,True) or "观察依据 · 本地原作侧视参考与实机反馈"}</p><p class="take">{h(pick)}</p></div></article>' for i,(title,obs,pick,keys) in enumerate(NOTES,1))
    gates=''.join(f'<label><input type="checkbox" name="c{i}"><span><b>{h(key)}</b>{h(msg)}</span></label>' for i,(key,msg) in enumerate(GATES,1))
    demos=''.join(f'<article><h3>{h(name)}</h3><dl><dt>换来</dt><dd>{h(gain)}</dd><dt>代价</dt><dd>{h(cost)}</dd><dt>外观</dt><dd>{h(look)}</dd></dl></article>' for name,gain,cost,look in CASES)
    args=dict(VERSION=VERSION,CARDS='\n'.join(panels),NOTES=notes,CHECKS=gates,DEMOS=demos)
    proof=json.loads((ROOT/('validation-'+VERSION)/'corner.json').read_text('utf8'))
    assert [g['hits'] for g in proof['groups']]==[[[0,5],[0,5]],[[0,5],[5,0]]]
    args['RANGE']=json.dumps(proof['groups'],separators=(',',':'))
    for name in ('nano_stock','nano_short','stock','short','sight','guided','stacked','devices','smith','install','conversion'):
        args[name]=image(ART/(name+'.png'))
    src=Path(__file__).with_suffix('.html').read_text('utf8')
    content=re.sub(r'@@(\w+)@@',lambda m:args[m[1]],src)
    assert '@@' not in content
    for ext,data in [('html',content),('md',markdown())]:
        f=ROOT/(NAME+'.'+ext)
        f.write_text(data,encoding='utf8',newline='\n')
        print(f.name,f.stat().st_size)
if __name__=='__main__':
    build()
