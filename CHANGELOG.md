# 1.2.0 · Armory Refits & Nano GL · 2026-12-31

Minecraft Java 1.20.1 · Forge 47.x · Java 17 · TaCZ 1.2.0-hotfix

**Upgrade an RF2 workbench.** Craft an RF2 Refit Core at a regular crafting table and use it on either half of the bench. Look for the wrench, the new terminal screen and the **Refit** tab in the upper left. Anyone using that bench can use its refits.

- **Nano GL** now bounces off terrain and detonates on a valid target, including after a bank shot or while rolling. Protected teammates deflect it. If it misses, the fuse still counts from the first bounce.
- **Trajectory Module** shows the first predicted bounce and outgoing direction while aiming. Fit it alongside the **Short Fuse** to cut the default delay from 1.9 s to 1.0 s. Both parts can be removed and reused independently. Pick the exact launcher by its inventory slot.
- **Contact Satchels** can be converted from timed charges in batches of 1–16. They arm on a surface, fall and reattach if it disappears, and can be disabled by a direct hit. You cannot trigger your own. Standard satchels keep their timer.
- **Loadout and handling** get a dedicated creative tab, an inventory-only throwable list, a clearer Nano MP sightline and a rotating Nano GL drum with new reloads. Hold **B** to choose a throwable. Tap **B** with one RF2 gun to throw it.

Upgrading from 1.0.0 also brings configurable team protection, quieter weapon handling and target-only railgun alerts. FTB Teams, bot support and the compatible BLOCK-HOLES Forge port are optional. Install at most one of TACZ CS Bot and TACZ CS Armory Protocol.

Back up your world, configs and any edited gun pack. Replace the old RF2 JAR on **both client and server**. This release uses protocol 13. The gun pack is included. Existing workbenches can still craft standard equipment before you install a core.

## 中文更新说明

**在普通工作台合成 RF2 改装核心，手持核心右键军械台任意一半。** 台面会多一把扳手，终端画面随之改变。打开这台军械台，左上角就能进入「改装」。同一台的使用者共享解锁。

- **Nano GL** 弹跳弹撞墙、碰地仍会反弹。正面击中敌人、借墙反弹命中或贴地滚到敌人脚下，都会立即爆炸。受保护的队友会挡回榴弹。没打中时，从第一次反弹开始计时。
- **弹道解算模块** 在举枪时标出预计首跳位置和反弹方向。可同时安装**短延时引信**，把默认延时从 1.9 秒缩短至 1 秒。两个改件可单独拆回。同名枪按背包位置选取。
- **接触型炸药包** 可由定时包一次改造 1～16 个。贴附后等待目标触碰，支撑消失会掉落并重新贴附。本人不会触发，直接命中可将其打坏。原装定时包仍按原方式倒计时。
- **操作与外观** 新增 RF2 创造标签页，挂载列表只显示现有投掷物。长按 B 选择，单持一把 RF2 枪时短按 B 快投。Nano MP 举枪时让出准星中心，Nano GL 弹鼓随射击转位，并更新了换弹动作。

从 1.0.0 升级还会获得可配置的友军保护、更轻的切枪声和只向目标玩家播放的磁轨枪瞄准预警。FTB Teams、机器人和兼容的 BLOCK-HOLES Forge 移植版均为选装。两款机器人模组只能选装其中一款。

升级前请备份存档、配置和手动修改过的枪包。客户端与服务端同步替换旧版 RF2 JAR，本版使用协议 13。枪包已内置。旧军械台仍可制作常规装备，安装核心后即可改装。

# 1.1.0-beta.5 · Public beta · 2026-12-27

This update includes the beta.3 cover work and the beta.4 audio pass. The previous public beta was beta.2. [Setup, optional mods and known limits](README-1.1.0-beta.5.md)

- A railgun bot warns only its intended player. The new cue has a short pause and a final confirmation. The complete 550 ms sound replaces the prototype chirp. Overlapping locks merge per target.
- Quieter draw and stow sounds cover all 16 firearm profiles. Six automatic weapons have a smoother falloff beyond six blocks. Footsteps and local shots stay at their original levels.
- With the optional BLOCK-HOLES Forge port, rifle fire penetrates thin cover more effectively. Heavy weapons can carve temporary openings. Protected matches always retain whole blocks.
- Protocol 10 and the existing weapon and recipe settings carry forward. Update both sides together.

本次公开测试包含 beta.3 到 beta.5 的改动。磁轨枪锁定音仅提示目标玩家，切枪和远处连射更轻。选装弹孔移植版后，步枪穿透和重武器开孔能力提升。客户端与服务端请同步升级。

# 1.1.0-beta.4 · Development build · 2026-12-27

- Railgun bots now send a short warning to the player they can see and target. Overlapping locks share a single cue. Six quiet ticks allow a fresh warning.
- All 16 firearm profiles use quiet handling sounds. The existing inspection, reload, and firing recordings are unchanged.
- Distant automatic fire from six RF2 weapons fades more smoothly. Local shots, nearby gunfire within six blocks, and vanilla footsteps keep their normal levels.
- Added a sound asset regression check and localized the new subtitle in all ten supported languages.

# 1.1.0-beta.3 · Development build · 2026-12-26

- Tuned material penetration for RF2 kinetic rounds on the optional Forge port. Non-RF2 ballistics stay unchanged.
- Added recoverable craters for RF2 launchers and charges, plus narrow rail traces. Explosions finish damage processing before a crater opens.
- Added three independent world options and editor controls. Set all three to zero for beta.2 behavior.
- Extended Forge coverage to include physical penetration, controlled and natural spread, wall recovery, blast cancellation, claim checks and synchronized two-client masks.

# 1.1.0-beta.2 · Public beta · 2026-12-26

This is the first public 1.1 beta. It includes the optional integrations and railgun fixes described below for beta.1 and 1.0.1-rc1.

- Shock grenades slow exposed players by 15% for the disorientation period. Mob effects and control mapping are unchanged.
- Overlapping MKAP-97 charges in the same volley detonate in two waves, about 12 ticks apart, in both firing modes. Single hits and the first wave retain their original fuses.
- Added server overrides for both changes, including independent opt-outs, to the offline editor.
- Added Forge tests for old and new damage, alternate settings, partial magazines, switching weapons in flight and changing teams between explosions.

# 1.1.0-beta.1 · Development build · 2026-12-26

- Added server-side protection for RF2 direct hits, blasts, status effects and spider bombs. All four settings default to on. Friendly bodies still intercept projectiles and trigger fuses. Delayed attacks evaluate each victim at impact.
- Added optional FTB Teams membership, live TACZ CS Bot and Armory Protocol factions, and synchronized reticle contacts. A shared match takes priority over party membership. Changing sides or becoming infected disarms previously deployed spiders.
- Bots use range, cover, clusters and nearby teammates to choose modes, manage dual magazines and spend a limited supply of grenades and PvP spiders. Bot railguns wait for a visible target, cool down between shots and aim less accurately. Player railgun accuracy stays unchanged.
- Added optional support for the Forge BLOCK-HOLES port. By default, RF2 rounds can perforate cover while keeping the block. Protected match maps keep whole blocks even when destruction is enabled elsewhere. Private FTB claims and spawn protections take precedence.
- Added 14 world settings to the offline editor and remeasured Nano GL trajectories. Existing balance and crafting overrides remain in the original JSON file.
- Includes the third-person muzzle fixes from 1.0.1-rc1. Client and server must both use network protocol 10. The required game dependency remains TaCZ. Optional mods are distributed separately.

# 1.0.1-rc1 · Development build

- The third-person rail beam and muzzle flash now start at the rendered barrel. The rifle kicks back along the rails. Turning, moving away or swapping items leaves the previous trail in world space.
- The rail gun now renders on TaCZ’s two-handed rifle rig when the player selects a left main hand.
- Damage, penetration, first-person recoil, gun data, recipes and network protocol 9 are unchanged.

# 1.0.0 · 2026-12-26

RF2 Armory 1.0.0 is the first stable release for Minecraft Java 1.20.1 and Forge 47.x. It includes 14 firearms, 6 throwables, a survival workbench, 30 workbench recipes and 10 languages.

## Install

Use Java 17 and [TaCZ 1.2.0-hotfix](https://www.curseforge.com/minecraft/mc-mods/timeless-and-classics-zero/files/9623132). Put **RF2-Armory-1.0.0.jar** in `mods` on both client and server. Remove older RF2 JARs first. The gun pack is embedded.

- **JAR** is the mod. JEI and Yes Steve Model are optional.
- **ZIP** includes the same JAR, a Chinese offline recipe planner, a tuning editor and guides. Extract it outside the game.
- **Source** includes the Forge code, exported assets, generators and 20 editable Blockbench projects.

## Changes from 0.6.2

- Spider bombs can hit an exposed body if the target's head is stuck in a block. They wait or route around solid cover. Nearby spiders stagger attacks on the same target.
- Both models have recessed hex bolts and narrower crossbars that meet the claw from the inside.
- Holding a throwable hides the equipment HUD. Hold **B** with a gun to select from carried items. Tap **B** for a quick throw.
- All 14 reticles were redrawn. 52 weapon and field effects were synthesized, including the railgun's new electromagnetic sweep.

## 简体中文

首个正式版。将 JAR 装到客户端和服务端的 `mods`，保留 TaCZ，先移出旧版 RF2 文件。ZIP 内有同一个 JAR、离线速查、配置编辑器和中文说明。不要将整个 ZIP 放入游戏。

蜘蛛炸弹优先扑脸，目标头部被埋住时会改扑露出的身体。螺栓和横杆已重做。直接拿着投掷物时隐藏挂载功能，轮盘只显示有库存的种类。重新绘制 14 组准星，磁轨枪使用新的电磁扫频声。0.6.2 的配方和默认数值保持不变。

JAR SHA-256 `07ae98c3601404014ff5bd93c507e8aed7bad8096301d1b1e25c86c02874f2b4`
