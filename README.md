<img src="media/icon.png" width="128" align="right" alt="RF2 Armory">

# RF2 Armory

**Minecraft Java 1.20.1 · Forge 47.x · Java 17 · TaCZ**

Build an armory, choose a throwable and take 14 sci-fi firearms into survival. Switch a NICW between rifle rounds and grenades, bank a Nano GL shot around a corner or leave a spider bomb watching a doorway.

[Download 1.0.0](https://github.com/gudan22168/RF2-Armory/releases/tag/v1.0.0) · [Installation in Chinese](RF2-Armory-1.0.0-说明.txt) · [Build notes](README-1.0.0.md) · [Test results](RF2-Armory-1.0.0-检查报告.md)

## [Public beta · 1.1.0-beta.5](https://github.com/gudan22168/RF2-Armory/releases/tag/v1.1.0-beta.5)

Railgun bots now warn only the player they are aiming at. Quieter weapon handling and softer distant gunfire leave room for nearby footsteps. With the optional Forge port, rifles can punch through thin cover and heavy weapons leave temporary firing holes.

[Installation and optional integrations](README-1.1.0-beta.5.md) cover FTB Teams, TACZ CS Bot, Armory Protocol and BLOCK-HOLES for Forge. Install the same beta on client and server. The beta uses protocol 10. RF2 still works with just Forge and TaCZ. Choose at most **one** bot mod.

[Server configuration](RF2-Armory-1.1.0-beta.5-配置指南.md) · [Validation report](RF2-Armory-1.1.0-beta.5-检查报告.md) · [Change log](CHANGELOG.md)

| Rail gun | Spider Bomb · Hunter |
| --- | --- |
| ![A blue rail beam in the firing range](media/rail.png) | ![A teal-striped spider bomb with its legs extended](media/hunter.png) |
| **Equip wheel** | **Sniper scope** |
| ![Two spider bombs available in the equipment wheel](media/wheel.png) | ![A red illuminated 5x sniper optic](media/sniper.png) |

## Install

1. Install [Timeless and Classics Zero Guns 1.2.0-hotfix](https://www.curseforge.com/minecraft/mc-mods/timeless-and-classics-zero/files/9623132) on a Minecraft 1.20.1 Forge profile. JEI and Yes Steve Model are optional.
2. Close the game. Remove earlier RF2 Armory or RF2 Reticles JARs. Put `RF2-Armory-1.0.0.jar` in `mods` on both the client and server. The TaCZ pack is inside the JAR.
3. Craft the RF2 workbench and use it to make a gun and compatible ammunition. Guns come unloaded.

| Left | Middle | Right |
| --- | --- | --- |
| Iron ingot | Iron ingot | Iron ingot |
| Redstone dust | Crafting table | Redstone dust |
| Iron ingot | | Iron ingot |

## Controls

| Action | Default input |
| --- | --- |
| Change firing mode | TaCZ fire selector on supported weapons |
| Equip a throwable | Hold **B** with a gun or empty hand, point or scroll, then release. **Esc** cancels. |
| Quick throw | Tap **B** while holding a single RF2 gun. Rebind it in Controls → RF2 Armory. |
| Throw directly | Right-click the held item. The equipped type stays saved. |
| Retrieve a spider bomb | Right-click your own idle device with an empty main hand. Leave room in another inventory slot. |

The teal Hunter attacks hostile mobs. The red PvP model can also attack eligible players. Neither attacks its owner or teammates. A spider bomb that cannot reach the target's head can strike the exposed body. Solid cover blocks a leap. Breaking a device shorts it out.

## Modpacks and development

Server overrides live in `config/rf2-armory.json`. Use the offline editor in the release ZIP to tune 16 weapon profiles, projectile and throwable properties and all 30 workbench recipes. The [configuration guide](RF2-Armory-1.0.0-配置指南.md) lists the available settings. The ZIP also includes an offline material calculator with measured grenade trajectories.

The repository contains Java sources, game assets and 20 editable Blockbench projects. See [the build guide](README-1.0.0.md) for the exact toolchain. A stock build uses the checked-in assets. The optional generators draw the reticles and synthesize the weapon sounds without external game files.

## 中文

**[公开测试版 1.1.0-beta.5](https://github.com/gudan22168/RF2-Armory/releases/tag/v1.1.0-beta.5)** 磁轨枪机器人只向被瞄准的人发出两段提示。切枪声更轻，远处连射声平滑减弱。选装弹孔联动后，步枪更容易打穿薄掩体，重武器可开出临时射击孔。联机需要双端同版。两个机器人模组二选一。详见[测试版安装说明](RF2-Armory-1.1.0-beta.5-说明.txt)、[联动配置](RF2-Armory-1.1.0-beta.5-配置指南.md)和[实测报告](RF2-Armory-1.1.0-beta.5-检查报告.md)。以下保留 1.0.0 正式版资料。

RF2 军械库为 TaCZ 加入 14 把枪、10 种弹药、6 种投掷物和军械台。客户端与服务端都安装同版 JAR。枪包已经内置，升级时移出旧版即可。单持 RF2 枪械时长按 **B** 选择投掷物，短按快投。直接拿着投掷物时按右键使用。青纹蜘蛛猎怪，红纹蜘蛛还会攻击允许交战的玩家。主手空着时，右键能收回自己部署的待机蜘蛛。

[安装说明](RF2-Armory-1.0.0-说明.txt) · [整合包指南](RF2-Armory-1.0.0-配置指南.md) · [编译和模型说明](README-1.0.0.md) · [实测报告](RF2-Armory-1.0.0-检查报告.md)

RF2 Armory is an independent fan project inspired by *Red Faction II*. It is unaffiliated with the original game and its rights holders, Mojang, Microsoft or the TaCZ team. Original names and marks belong to their respective owners. [All rights reserved](LICENSE).
