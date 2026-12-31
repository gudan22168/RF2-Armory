"""Generate the offline server settings UI from the Forge registration, without a second set of defaults."""
from pathlib import Path
import json
import re

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / 'RF2_Reticles/src/rf2/reticles/CombatConfig.java'
SECTIONS = {
    "friendlyProtection": ("友军保护", "只影响 RF2 武器。队友仍会挡弹，穿透、反弹、黏附和引信照常工作。"),
    "satchel": ("接触型炸药包", "触发条件只影响接触型，原装定时型照常倒计时。"),
    "teams": ("阵营判定", "同局看当前阵营。有人在场外时，按 FTB 小队和原版队伍判断。"),
    "bots": ("机器人", "两种 CS 模组任选其一。磁轨枪限制只作用于机器人，关闭战术选择后仍有效。"),
    "ballistics": ("掩体与弹孔", "需要另装 Forge 弹孔移植版。对局地图始终保留方块，私人领地和出生点仍受保护。"),
}
FIELDS = {
    "gunHits": ("枪械直击", "保护队友免受直击伤害与冲击。"),
    "explosions": ("爆炸伤害", "保护队友免受爆炸、投掷物伤害与爆炸击退。"),
    "effects": ("负面效果", "拦截新的点燃、电击、错向、减速、虚弱与踉跄。"),
    "spiders": ("蜘蛛炸弹", "对战型跳过友军，友方装置免受友军攻击。主人换边仍会停用蜘蛛。"),
    "monstersOnly": ("仅敌对怪物触发", "开启后玩家和对局机器人不会触发面板。直接打坏仍按枪械保护判断。"),
    "ftbTeams": ("FTB Teams", "识别同一个小队的成员。未安装时沿用原版队伍。"),
    "matchTeams": ("对局优先", "识别当前参战者。关闭后不再使用对局身份分配额外装备。"),
    "tactics": ("战术选用", "按距离、掩体、敌群和友军位置选择模式与投掷时机。"),
    "grenadesPerLife": ("手雷配额", "每次重生后的可用数量，0 表示禁用。", "枚"),
    "spidersPerLife": ("对战型蜘蛛配额", "每次重生后的可用数量，0 表示禁用。", "枚"),
    "railAimTicks": ("磁轨枪瞄准", "稳定看见目标后才能开火。重新发现目标时重新计时。", "刻"),
    "railCooldownTicks": ("磁轨枪冷却", "开火后的最短冷却，之后还需要重新瞄准。", "刻"),
    "railSpreadDegrees": ("磁轨枪额外散布", "数值越大，机器人越难精确命中。", "°"),
    "allowWholeBlockBreak": ("允许整块破坏", "仅限允许建造的非对局区域，普通子弹可打碎方块并产生掉落。"),
    "allGunPacks": ("所有 TaCZ 枪包", "开启后，其他枪包也遵循整块破坏设置。以下三项仅作用于 RF2。"),
    "impactBoost": ("子弹开孔增强", "1 为按武器调校的开孔深度与口径。0 恢复弹孔模组原值。对人伤害不变。", "倍"),
    "blastCutScale": ("爆炸开孔", "火箭、榴弹、MKAP-97 与炸药包在近处掩体留下可恢复缺口。0 关闭。", "倍"),
    "railTraceBlocks": ("磁轨枪贯穿痕迹", "沿光束最多留下几格细孔。0 关闭。原有射程和命中判定不变。", "格"),
}

def schema():
    text = SOURCE.read_text("utf-8")
    groups, names = [], []
    # Read all keys in order, and fail the build if the authoring UI falls behind.
    for match in re.finditer(r'\.push\("(\w+)"\)|\.define(?:InRange)?\("(\w+)",\s*([^\)]+)\)', text):
        section, key, literal = match.groups()
        if section:
            title, hint = SECTIONS[section]
            groups.append(dict(id=section, title=title, hint=hint, fields=[]))
            continue
        nums = json.loads("[" + literal + "]")
        label, hint, *unit = FIELDS[key]
        spec = dict(key=key, title=label, hint=hint, value=nums[0])
        if type(nums[0]) is not bool:
            assert len(nums)==3 and len(unit)==1
            spec.update(min=nums[1], max=nums[2], integer=type(nums[0]) is int, unit=unit[0])
        groups[-1]["fields"].append(spec)
        names.append(key)
    if names != list(FIELDS) or [s['id'] for s in groups] != list(SECTIONS) or len(names)!=text.count('.define'):
        raise ValueError("Update the combat editor to match the server settings")
    return groups

def defaults_toml():
    lines=["# RF2 Armory · Minecraft Forge 1.20.1", "# <world>/serverconfig/rf2-combat.toml"]
    for section in schema():
        lines.extend(["", "# "+section["hint"], "["+section["id"]+"]"])
        for option in section["fields"]:
            limits=(f' {option["min"]}–{option["max"]} {option["unit"]}' if "min" in option else "")
            lines.extend(["# "+option["hint"]+limits,option["key"]+" = "+json.dumps(option["value"])])
    return "\n".join(lines)+"\n"

def reference():
    text = ["| 选项 | 默认值 | 作用 |", "| --- | --- | --- |"]
    for group in schema():
        for row in group["fields"]:
            val=json.dumps(row["value"])
            limits=f' 范围 {row["min"]}～{row["max"]} {row["unit"]}。' if "min" in row else ""
            text.append(f'| `{group["id"]}.{row["key"]}` | `{val}` | {row["hint"]}{limits} |')
    return "\n".join(text)

def dialog():
    payload=json.dumps(schema(),ensure_ascii=False,separators=(',',':')).replace('<',r'\u003c')
    return Path(__file__).with_suffix('.html').read_text('utf8').replace('%%COMBAT_SPEC%%',payload)
