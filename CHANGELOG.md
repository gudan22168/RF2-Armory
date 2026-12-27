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
