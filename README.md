<img src="media/icon.png" width="112" align="right" alt="RF2 Armory">

# RF2 Armory

**Minecraft Java 1.20.1 · Forge 47.x · Java 17 · TaCZ 1.2.0-hotfix**

Build a workbench, choose from 14 sci-fi guns and equip one of seven throwables. Send a Nano GL round around a corner, switch between rifle fire and grenades on the NICW, or leave a spider bomb watching a doorway.

[Download 1.2.0](https://github.com/gudan22168/RF2-Armory/releases/tag/v1.2.0) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/rf2-armory) · [Installation](#install) · [中文说明](RF2-Armory-1.2.0-说明.txt) · [Changelog](CHANGELOG.md)

![An upgraded RF2 workbench with a refit diagram and wrench](media/refits/station-after.png)

## Install

1. Install [TaCZ 1.2.0-hotfix](https://www.curseforge.com/minecraft/mc-mods/timeless-and-classics-zero/files/9623132) on Minecraft Java 1.20.1 with Forge. This build was tested on Forge 47.4.29.
2. Close the game and server. Back up your world, configuration and any edited gun pack. Move old RF2 Armory or RF2 Reticles JARs outside the instance.
3. Put **RF2-Armory-1.2.0.jar** into `mods` on both the client and the server. The pack is embedded. Keep the ZIP and offline tools outside `mods`. Use matching versions on both sides. Version 1.2.0 uses protocol 13.
4. Craft an RF2 workbench, then select a gun and its ammunition. New guns are unloaded. In creative mode, open the RF2 Armory tab to browse all 28 distinct items. Shared ammunition is in the TaCZ tab.

**安装**　备份存档和配置，将旧版 JAR 移出游戏目录。客户端与服务端同时安装 TaCZ 和同一份 RF2 1.2.0。枪包已内置。已有军械台可以继续制作常规装备，升级后即可改装。

## Upgrade a workbench

Craft both items on a regular crafting table. To use refits, right-click either half of an RF2 workbench with the **RF2 Refit Core**. A wrench and the terminal diagram mark an upgraded bench. Anyone using that bench can now open **Refit** in the upper left. Each bench saves its own state.

| RF2 workbench | | |
| --- | --- | --- |
| Iron ingot | Iron ingot | Iron ingot |
| Redstone dust | Crafting table | Redstone dust |
| Iron ingot | | Iron ingot |

| RF2 Refit Core | | |
| --- | --- | --- |
| Iron ingot | Copper ingot | Iron ingot |
| Redstone dust | Redstone comparator | Redstone dust |
| Iron ingot | Copper ingot | Iron ingot |

In survival, the upgrade uses one core. Mining an upgraded bench normally drops the bench and its core separately. You can reuse that core. Creative players need a core in hand and keep it after installation.

**解锁改装**　在普通工作台合成 RF2 改装核心，手持右键军械台任意一半。看到扳手和新屏幕后，打开这台军械台，从左上角进入「改装」。生存正常挖下已升级的台子会返还一枚核心。

| Pick a launcher by inventory position | Preview a refit |
| --- | --- |
| ![Five launchers in different inventory slots](media/refits/rack.png) | ![A short fuse ready to install](media/refits/install.png) |

When launchers share a name, click the gun in its inventory slot. Cyan marks the selected item. Rotate or zoom the preview and hold **Shift** to compare. **Confirm** refreshes the current page and keeps your viewing angle.

## Nano GL

In bounce mode, a round ricochets off walls and floors. It detonates immediately when it hits a valid target in flight, after a bounce or while rolling. A protected teammate deflects the round without restarting the timer. In direct mode, you can still use the wall itself as the point of impact.

| Refit | Default recipe | Effect |
| --- | --- | --- |
| Trajectory Module | 2 copper ingots, 1 amethyst shard, 2 redstone dust | Aim in first person to see the first expected bounce and a short outgoing line. |
| Short Fuse | 1 copper ingot, 1 nether quartz, 1 redstone dust | When the grenade misses, shorten the delay after the first bounce from 38 to 20 ticks, or 1.9 s to 1 s at 20 TPS. |

Craft both parts on the **Refit** page. You can install or remove either one independently. Parts stay with the selected gun when you trade it or save your world. Each removal returns the part. JEI groups both recipes under RF2 refits.

![Nano GL with the trajectory module and the short fuse installed](media/refits/stacked.png)

The amber diamond marks the predicted first surface contact. The dashed line shows up to 4.4 blocks of rebound and stops at another surface, an obstruction or the fuse limit. Moving targets and spread can change the result. Choose `"full"`, `"contact"` or `"off"` for `trajectory` in `config/rf2-armory-client.toml`. The server controls the actual flight parameters.

**弹跳模式**　榴弹借墙反弹，碰到敌人立即爆炸。青色虚线只提示反弹方向。解算模块和短延时引信可以同时安装，也可以分别拆回。同名枪按背包位置选择。

| Support hand during reload | A second player's view |
| --- | --- |
| ![Carrying the fresh drum to the gun](media/refits/hand-side.png) | ![Watching a teammate exchange the drum](media/refits/observer.png) |

Each shot empties the top chamber and turns the inner carrier 60°. The shell stays still. In first person, empty drums drop free and partial drums are stowed. In third person, the support hand carries the drum to the belt and returns with a replacement. Observers see a full spare until the server sends the new count.

## Throwables

Convert 1–16 timed charges at once on the **Refit** page. By default, one **Contact Satchel** takes one timed charge, one stone pressure plate and one redstone dust. Type the batch size or select **Max**. Conversion is permanent. When you convert your last equipped timed charge, you can switch to the new variant or keep your original selection.

A contact satchel arms on a surface. If the supporting block disappears, it drops and reattaches. You cannot trigger your own, but you can be caught in the blast. A direct hit can disable the charge without detonation. Standard timed charges keep their countdown and resist direct hits.

| Action | Default control |
| --- | --- |
| Switch firing mode | TaCZ fire selector on supported guns |
| Choose a throwable | Hold **B** and release. Click an available variant or use the arrow keys and **Enter**. |
| Quick throw | Tap **B** with a single RF2 gun. |
| Throw a held item | Right-click. Your equipped choice stays saved. |
| Recover an idle spider bomb | Right-click your own idle device with an empty main hand and a free inventory slot. |

The teal Hunter targets hostile mobs. The red PvP variant can also engage eligible players. A spider can leap at an exposed body if it cannot reach the head. Solid cover blocks a leap.

**挂载**　长按 B 后松开即可选择，列表只显示有库存的投掷物。单持一把 RF2 枪时短按 B 快投。接触包贴附后等待目标，原装定时包保留倒计时。

## Multiplayer and optional integrations

RF2 only requires Forge and TaCZ at runtime. Team protection for direct hits, explosions, status effects and spider bombs is enabled by default. Friendly bodies still block shots. Server operators can configure each rule separately in `<world>/serverconfig/rf2-combat.toml`.

- In a shared match, current sides take priority. Outside a match the server can use [FTB Teams](https://www.curseforge.com/minecraft/mc-mods/ftb-teams-forge) and vanilla allies. Delayed attacks check the relationship at impact.
- Pick at most one bot mod, [TACZ CS Bot](https://www.curseforge.com/minecraft/mc-mods/taczcsbot) or [TACZ CS Armory Protocol](https://www.curseforge.com/minecraft/mc-mods/tacz-cs-armory-protocol). Both use LRTactical. If the Armory Protocol shop and quick throw both use **B**, rebind either action in Controls.
- The compatible [BLOCK-HOLES Forge port](https://github.com/2474052276/BLOCK-HOLES/tree/d0c9f916d2634f090404a22a646c2d980d6b3377) enables temporary holes and penetration. Whole-block removal is off by default. Use a backup world when trying the port.
- JEI adds a refit category. Yes Steve Model is optional. No third-party mod, player model or shader pack is bundled.

## Modpacks and development

Edit `config/rf2-armory.json` or use the offline editor in the release ZIP. There are 16 weapon profiles, 30 regular armory recipes, two refit parts and one conversion. The core uses a vanilla shaped recipe at `rf2:refit_core`. The player ZIP includes the Chinese installation guide, recipe calculator, editor and in-game comparisons.

[Build and test](tests/forge/README.md) · [Configuration examples](examples/refits/) · [整合包配置指南](RF2-Armory-1.2.0-配置指南.md) · [武器设计与改装准则](RF2-Armory-1.2.0-武器设计与改装准则.md) · [检查报告](RF2-Armory-1.2.0-检查报告.md)

The source archive includes Java sources, native assets and 21 editable Blockbench projects. Compiling requires the TaCZ, JEI and YSM libraries. The standard build reads the included assets. Optional generators draw the reticles and synthesize weapon sounds.

[Earlier releases](https://github.com/gudan22168/RF2-Armory/releases) · [1.1.0-beta.5 notes](README-1.1.0-beta.5.md) · [1.0.0 notes](README-1.0.0.md)

RF2 Armory is an independent fan project inspired by *Red Faction II*. It is unaffiliated with the original game and its rights holders, Mojang, Microsoft or the TaCZ team. Original names and marks belong to their respective owners. [All rights reserved](LICENSE).
