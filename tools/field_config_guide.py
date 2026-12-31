"""Generate the Chinese tuning reference from Forge's accepted fields."""
from field_tuning import ROOT,DATA,SCHEMA,rules,read
import json

TITLES=dict(damage='基础伤害',rpm='射速',ammo_amount='弹匣容量',armor_ignore='护甲穿透率',
            headshot='爆头倍率',speed='初速',blast_radius='爆炸半径',blast_damage='爆炸伤害',
            burst_bpm='连发组内射速',radius='范围',fuse_ticks='引信',burn_seconds='最长燃烧',
            duration_ticks='最长干扰',slow_level='玩家缓慢等级',stagger_ticks='怪物踉跄',detect='警戒半径',reach='起跳距离',
            spacing_ticks='同目标命中间隔',rebound='法向反弹系数',bounce_ticks='首次反弹后引信',
            sticky_ticks='黏附延时',scatter_ticks='散射基础延时',wave_gap_ticks='集中命中两波间隔',lead_ticks='玩家受击前导',
            grenade_ticks='手雷冷却',device_ticks='蜘蛛与炸药冷却')
UNITS=dict(damage='点',rpm='RPM',ammo_amount='发',headshot='倍',speed='格/秒',blast_damage='点',
           blast_radius='格',burst_bpm='RPM',radius='格',slow_level='级',burn_seconds='秒',detect='格',reach='格')
def unit(k):return UNITS.get(k,'刻' if k.endswith('_ticks') else '比例')
def limits(k,v):
    s='整数 ' if v['integer'] else ''
    return f"{s}{v['min']}–{v['max']} {unit(k)}"
EXAMPLE={
    'version':1,
    'guns':{'pistol':{'damage':7.75,'rpm':300}},
    'recipes':{'ammo/spider_bomb':{'count':3,'materials':{'minecraft:iron_ingot':4,
        'minecraft:copper_ingot':3,'minecraft:redstone':4,'minecraft:gunpowder':3,'minecraft:spider_eye':1}}},
    'field':{'spider_bomb':{'damage':14,'spacing_ticks':16},'nano_gl':{'rebound':0.55}}
}
REFIT_EXAMPLE={'version': 1, 'field': {'nano_gl': {'bounce_ticks': 30}}, 'recipes': {'ammo/trajectory_module': {'materials': {'minecraft:copper_ingot': 2, 'minecraft:amethyst_shard': 2, 'minecraft:redstone': 2}}, 'ammo/short_fuse': {'materials': {'minecraft:copper_ingot': 2, 'minecraft:quartz': 1, 'minecraft:redstone': 1}}, 'refit/satchel_contact': {'materials': {'minecraft:stone_pressure_plate': 1, 'minecraft:redstone': 2}}}}
def build():
    from field_combat import reference
    schema=rules()
    assert schema==read(SCHEMA)
    version=read(ROOT/'RF2_Armory/assets/rf2/gunpack_info.json')['version']
    doc="""# RF2 Armory VERSION · 整合包配置指南

只改数值或配方时，用浏览器打开安装包里的 `整合包编辑器.html`。页面可以离线运行，不访问游戏目录。未填写的项目沿用本版内置参数。

## 友军保护、战术和物理破坏

打开「阵营与联动」可导入或导出独立的 `rf2-combat.toml`。武器和配方的 JSON 与这份 TOML 分开保存。导入前请保留原件，导出会重新生成格式。按默认设置可以直接游玩。

- 已有世界使用 `<存档>/serverconfig/rf2-combat.toml`。专用服务器通常使用 `world/serverconfig/rf2-combat.toml`。退出世界或关闭服务端后替换，重进或重启生效。
- 整合包可以把新世界的初始值放进 `defaultconfigs/rf2-combat.toml`。原有世界继续使用各自的文件。
- 每秒 20 刻时，默认的磁轨枪瞄准需 0.9 秒，冷却至少 3.5 秒。只有两种适配机器人的射击会附加散布，玩家的精准度保持原样。
- 对局中途换边或感染后，原先部署的蜘蛛和对局内的接触包会停用。已飞出的弹药按命中时的关系结算。服务器 PvP 禁令与复活保护仍然生效。

### 接触型炸药包的触发规则

世界配置文件内的 `[satchel]` 分组有一项 `monstersOnly`，默认为 `false`。设为 `true` 时仅由敌对怪物触发，玩家与两款受支持的对局 Bot 都不能触发。只限制触发者，爆炸伤害仍按爆炸保护判定。所有情况下放置者本人都不会触发，定时包照常计时。对局填充机器人需参与当前对局。

常规模式下，队友能否踩响跟随 `friendlyProtection.explosions`，能否直接打坏跟随 `friendlyProtection.gunHits`。保护开着时队友不能执行相应操作。服务器 PvP、原版队伍和对局的额外限制仍然有效。

### 调整掩体

需要在两端安装兼容的 Forge BLOCK-HOLES。只装 RF2 和 TaCZ 时，下列设置不产生额外弹孔。更换版本时保留原世界配置，Forge 会补上缺失的新项。

- 想让点射更容易压穿掩体，可以先把 `impactBoost` 从 1.0 提到 1.2。它调节普通弹的开孔能力和孔径，倍率不直接等于穿透格数。力量沿弹道消耗，木板比铁块更容易贯穿。
- 希望缩小爆炸缺口时，可把 `blastCutScale` 调到 0.7。它只影响贴近掩体的爆炸。修改此值不会放大爆炸伤害或引爆范围。新孔在当次爆炸伤害结算后形成，便于后续火力打入。
- `railTraceBlocks` 只限制磁轨枪沿途留下贯穿孔的方块数。磁轨枪本身的穿墙判定和射程不变。
- 三项都设为 0 可恢复旧版弹孔表现。仅 RF2 使用上述增强。即使开启 `allGunPacks`，其他枪包也沿用原开孔能力。
- 默认不整块拆除掩体。对局地图始终保留方块。按默认 20 TPS 计算，测试的移植版会在最后一次有效破坏约 30 秒后修复弹孔。

COMBAT_OPTIONS

## 第一次改数值

1. 备份已有的 `config/rf2-armory.json`。用编辑器的“导入配置”载入这份文件。首次使用可以从默认值开始。
2. 在左侧搜索名称或 ID。试着把制式手枪的基础伤害从 6.2 改为 7.75。距离图会同步显示各段的基础伤害。可单项还原、重置一组或撤销。
3. 点“预览 JSON”核对改动，再点“导出配置”。把下载的文件命名为 `rf2-armory.json`，放到下表对应的目录。导出的文件只保存与默认值不同的项目。若下载后名称带有“(1)”，请去掉这个后缀。
4. 用有权限的账号执行 `/reload`，将手持枪切到另一栏再切回来，重新打开军械台。也可以退出世界后重进或重启服务端。调小弹匣前先卸弹，双模式武器两边都要卸，已经装入枪内的弹量不会批量重写。
5. 检查 `logs/latest.log` 中的 `Loaded rf2-armory.json`，再进生存模式实际装填、射击或合成。带护甲的目标、爆头、距离、扩散和受伤保护都会改变最终扣血量。

| 环境 | 要放的位置 |
|---|---|
| 单机或对局域网开放 | 房主所用实例的 `config/rf2-armory.json`。开启版本隔离时使用对应版本的实例目录。 |
| 独立服务端 | 服务端工作目录下的 `config/rf2-armory.json`。远程玩家跟随服务端数据。双方都要装 VERSION。 |
| 发布整合包 | 随整合包分发上述 config 文件。升级时保留服主自定义值。无需解包 JAR 或修改 TaCZ 的导出目录。 |

同一实例的多个世界共用这个文件。首次加载世界时会创建空模板。客户端的 `config/rf2-armory-client.toml` 记录挂载和弹道显示偏好。设置 `trajectory = "full"` 显示首跳和方向，`"contact"` 只保留首跳，`"off"` 恢复标准准星。关闭显示无需拆件。离线“军械台速查”展示原版配方和默认弹道。自定义后以实际军械台为准。

## 可直接导入的示例

这份示例只用于说明。它把手枪伤害调高四分之一，降低射速，调整猎怪型蜘蛛的用料和产量，让两款蜘蛛的伤害都降至 14，延长协同间隔，并降低 Nano GL 反弹。未写的参数保留默认值。

```json
EXAMPLE
```

## 写法与故障排查

- 用 UTF-8 纯文本 JSON，最大 128 KiB。当前格式版本为 1。除各级对象外，值都是数字。省略未改动的字段，不写注释、尾逗号、重复键、引号包住的数字或额外分组。
- 配置文件通过整体验证后生效。看到 `Rejected` 时，沿日志中的字段名检查。当前世界保留上一次成功加载的配置，第一次失败时用默认值。文件不会被纠错覆盖。将内容改为 `{}` 并重新加载可清空全部覆盖。
- 游戏会核对材料是否已注册。浏览器可以校验格式与数量，无法确认本地是否安装了对应模组。物品名使用完整小写注册 ID，例 `minecraft:iron_ingot`。此入口不接受空气、标签、物品 NBT 或多选材料。
- 本版本覆盖 TaCZ 载入的 RF2 枪械数据和 RF2 军械台配方。其他模组若再次改写同一配方，最终结果取决于加载顺序。请在实际整合包测试。发现 `Skipped incompatible RF2` 时检查自定义枪包是否改变了原结构。
- 复杂条件、普通工作台上的军械台和改装核心配方、动画、弹种、枪械行为脚本和新物品不属于这个编辑器的调整范围。源码包附带 Java、Lua、JSON、生成工具和可编辑模型。

## 枪械参数 `guns`

以枪械短 ID 为组名，例如 `pistol`。只接受该射击配置原有的字段。按下表中的范围输入，包含两端。编辑器会按所选枪械显示可用项。

| 字段 | 含义 | 范围 |
|---|---|---|
"""
    for k,v in schema['parameters'].items():
        doc+=f'| `{k}` | {TITLES[k]} | {limits(k,v)} |\n'
    doc+="""
伤害会同比缩放各距离档位，保留原来的分段位置。霰弹的基础值按一次齐射填写。爆炸伤害独立填写。MKAP-97 两种模式的微型榴弹命中后会黏附或弹跳，爆炸伤害取自 `guns.mkap97.blast_damage`。TaCZ 预留的直击数值不会叠加到此次爆炸。磁轨枪保留原来的射线判定。枪机、拉栓、蓄力和动画可能限制实际射速。NICW 和霰弹枪各有两套独立的数值和弹量，共用一把主枪的合成配方。

| 射击配置 ID | 默认参数 |
|---|---|
"""
    for name,row in schema['guns'].items():
        values='、'.join(f'{TITLES[k]} {v}' for k,v in row.items())
        doc+=f'| `{name}` | {values} |\n'
    doc+="""
## 玩法参数 `field`

正常 20 TPS 时，20 刻为 1 秒。手雷在离手后计时，定时型炸药包贴牢再开始计时。接触型贴牢后等待触碰。电击手雷的玩家缓慢等级和怪物踉跄时间可分别设置。两者设为 0 时分别关闭，不改变原有方向干扰、视野效果或生物的缓慢与虚弱。

- 电击手雷默认给玩家缓慢 I，基础移速降低 15%。持续时间与方向干扰一致，取决于距离和遮挡。完全遮挡或受友方状态保护时，两者都不施加。重复受击按原版规则合并同类效果。
- MKAP-97 每轮最多 5 发。同一轮命中同一目标或相距不超过 2 格的相邻落点时，按命中顺序把第 2、4 枚放到第二波，其他榴弹沿用原引信。默认两波间隔约 12 刻，散射基础延时仍有 0 至 2 刻的随机浮动。单枚、分开的落点及不同射手分别计时。间隔填 0 可关闭错峰。设得过短时，第二波可能还在受伤保护期内。

两款蜘蛛共用 `spider_bomb` 的战斗参数。协同间隔是预期的最短命中间距，追踪和障碍会让间隔变长。Nano GL 的弹跳仍受入射角、切向衰减和高度限制。磁轨枪的前导时间影响玩家的受击结算，生物仍即时受击。

| 分组 | 字段 | 含义 | 默认 | 范围 |
|---|---|---|---:|---|
"""
    for group,row in schema['field'].items():
        for k,v in row.items():
            doc+=f"| `{group}` | `{k}` | {TITLES[k]} | {v['base']} | {limits(k,v)} |\n"
    doc+="""
## 军械台配方 `recipes`

### 改装核心与工作台

普通工作台的合成配方为 `rf2:refit_core`，产出 `rf2_reticles:refit_core`。上、下两排各放铁锭、铜锭、铁锭，中间放红石粉、红石比较器、红石粉。要改图案或材料，用数据包覆盖 `data/rf2/recipes/refit_core.json`。游戏内使用核心升级一张 RF2 军械台，全体使用者共享这张台的入口。旧存档的未升级工作台需要安装核心，已经装在枪上的模块继续生效。

### 改装材料与产量

以下两条模块配方沿用原有 `ammo/` 配置键，实际只在已升级工作台的改装页制作。安装 JEI 后，可在独立的改装分类中查配方。

- `ammo/trajectory_module` 默认用 2 个铜锭、1 个紫水晶碎片和 2 份红石粉制作 1 个弹道解算模块。它与引信分别保存在每把 Nano GL 上。配方可以独立改价，产量固定为 1。
- `ammo/short_fuse` 默认一只需要铜锭、下界石英和红石粉各一份。改装页的「制作引信」读取当前军械台配方。每项材料请使用唯一的物品 ID。带有 NBT 或多个候选物品的材料无法在改装页结算。已装的零件按原物返还，调价不会补扣。
- `refit/satchel_contact` 是改装页的一对一转换。生存模式每包固定消耗一个 `rf2_reticles:satchel`，另收石质压力板和红石粉各一份。覆盖 `materials` 时只写附加材料，不能把原包或成品作为附加材料。数量框可直接输入 1 至 16。「最大」同时检查可用原料、合并空间和扣料后能腾出的背包格。\n- 创造模式下，改装页的材料持有量显示为 ∞，服务端跳过耗材。枪械、配方和成品存放空间仍然检查。切换游戏模式后不能沿用旧的预览。
- 以上三项每次的产量都固定为 1，省略 `count`。定时型的原制造配方 `ammo/satchel` 单独设置。确认前若物品、材料价格发生变化，需刷新预览，不能用旧报价结算。
- 解算提示采用服务端的 `guns.nano_gl.speed`、TaCZ 全局弹速倍率、`field.nano_gl.rebound` 与实际引信时间。默认显示到首次可见碰撞，再画最多 4.4 格反弹方向。遇到第二次碰撞、遮挡或引信截止时提前结束。预测只看已加载地形，最远 96 格、最多 80 刻，不计算移动目标、随机散布或最终爆点。创造飞行时使用当前视点，已去掉额外的本地飞行速度。渲染帧与实际发射的时差仍会影响落点。
- 同款武器按原版背包位置区分，预览用当前物品，确认时服务端复查格子与物品数据。选枪不会给武器添加识别标签，也没有增加服主必填项。
- `field.nano_gl.bounce_ticks` 设定原装弹跳延时。改装后的刻数取原装乘 10/19 后四舍五入。从首次反弹起计时。后续反弹不重置，途中换枪不重算。两种引信直接或反弹后碰到可受爆炸伤害的活体目标都在接触处立即起爆。受保护的队友仍会挡回弹丸，友军保护按接触时的关系判断。调 `rebound` 会同时影响两种引信的反弹。直击模式不使用这只引信。
- `field.satchel.damage` 与 `radius` 影响两种包体，`fuse_ticks` 仅用于定时型。接触型触发条件见世界配置的 `[satchel]` 分组。

| 原装刻数 | 改装后刻数 | 20 TPS 下的改装后时长 |
|---:|---:|---:|
| 4 | 2 | 0.10 秒 |
| 10 | 5 | 0.25 秒 |
| 38 | 20 | 1.00 秒 |
| 120 | 63 | 3.15 秒 |

以下 JSON 仅演示改装相关覆盖。先把现用文件导入编辑器，逐项修改或合并字段，避免覆盖自己的其余配置。

```json
REFIT_EXAMPLE
```


`materials` 会替换整张材料清单。每份配方支持 1 至 6 种不同的物品，每种 1 至 64 个。只改产量时可省略材料。枪械与标为「固定」的改件产量为一件，不能填写 `count`。其余配方的 `count` 是每批产量，取 1 到下表上限的整数。两款蜘蛛的配方各自独立。

| 配方 ID | 默认产量 | 产量上限 |
|---|---:|---:|
"""
    for name,cap in schema['recipes'].items():
        if name=='refit/satchel_contact':
            doc+='| `refit/satchel_contact` | 1 | 固定 |\n'
            continue
        result=read(DATA/'recipes'/(name+'.json'))['result']
        doc+=f"| `{name}` | {result.get('item',result).get('count',1)} | {cap if cap>1 else '固定'} |\n"
    out=ROOT/f'RF2-Armory-{version}-配置指南.md'
    out.write_text(doc.replace('VERSION',version).replace('COMBAT_OPTIONS',reference()).replace('REFIT_EXAMPLE',json.dumps(REFIT_EXAMPLE,indent=2,ensure_ascii=False)).replace('EXAMPLE',json.dumps(EXAMPLE,indent=2,ensure_ascii=False)),'utf8',newline='\n')
    print(out.name)
if __name__=='__main__':build()
