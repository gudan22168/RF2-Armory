# RF2 Armory 1.1.0-beta.5

Minecraft Java 1.20.1 · Forge 47.4.29 · Java 17 · TaCZ 1.2.0-hotfix

This public beta makes firefights easier to read by ear. If a bot sights you with a railgun, you hear a short electronic signal, a pause and a final confirmation. Everyone in earshot can still hear the shot.

## Multiplayer audio since beta.2

- **Personal railgun warning.** Only a visible human target in range hears the cue. Simultaneous and overlapping locks share one warning per player. After six quiet server ticks, another lock can sound. Bots aiming at other bots stay silent. A warning signals an aim attempt. Getting behind cover can still interrupt it.
- **Timing.** The two notes and pause form one 550 ms sound. With the default `railAimTicks = 18`, the cue can finish before the shot. Very short custom aim times may overlap its tail. The warning does not delay the shot or change accuracy.
- **Quieter handling.** All 14 firearms and both alternate displays use softer draw and stow sounds. Reload and inspection sounds are unchanged.
- **Distance.** Machine pistol, Nano MP, silenced SMG, assault rifle, NICW rifle and HMG shots fade more smoothly beyond six blocks. Your own shots, nearby gunfire, vanilla footsteps and other gun packs retain their existing levels. No extra key or audio setting is needed.

The weapon damage values, explosion radii, recipes, team rules and network protocol are unchanged from beta.2. The cover improvements below require a separate installation of the compatible BLOCK-HOLES Forge port.

## Shooting through cover with the optional port

- Kinetic rounds spend energy along their path. A rifle burst can cut through a single concrete block, while a steel barrier takes more work. Two layers consume more energy than one. Other TaCZ gun packs retain their own penetration values.
- Direct WASP and Nano GL hits carve a temporary opening through single-layer concrete. The NICW launcher and MKAP-97 can deepen a crater with repeated hits. A charge must be close to the surface. Blast damage resolves before the hole opens. A second shot can use the opening.
- The railgun leaves a narrow channel in up to two solid blocks. Its existing beam range and targeting stay the same.
- Edit `[ballistics]` in `<world>/serverconfig/rf2-combat.toml`. Defaults are `impactBoost = 1.0`, `blastCutScale = 1.0` and `railTraceBlocks = 2`. Set all three to zero for beta.2 cover behavior. All of these changes require the port. Normal play with TaCZ alone is supported.

[Compare the two builds on the same wall](https://github.com/gudan22168/RF2-Armory/releases/tag/v1.1.0-beta.5). The shots in each image, from left to right, are six HMG rounds, one Nano GL round and one WASP rocket.

## Balance features carried over from beta.2

- Shock grenades apply Slowness I to exposed players while their controls are disrupted. The default movement penalty is 15% and lasts up to 4.8 seconds. Existing mob effects, team checks and cover checks are unchanged.
- In both MKAP-97 modes, the second and fourth overlapping hits in one volley detonate in a second wave about 0.6 seconds later. The other charges keep their normal fuses. Scattered, isolated shots and different shooters have independent timing. Damage, armor, immunity and friendly fire are evaluated normally at each explosion.
- The server can set `field.shock_grenade.slow_level` (0–3) and `field.mkap97.wave_gap_ticks` (0–20) in `config/rf2-armory.json`. Each option accepts 0 to switch off that change. The default values are 1 and 12.

## Install and update

1. Back up your world and any edited gun packs. Shut down the game and server.
2. Install [TaCZ 1.2.0-hotfix](https://www.curseforge.com/minecraft/mc-mods/timeless-and-classics-zero/files/9623132). Move older RF2 or RF2 Reticles JARs outside `mods`.
3. Put `RF2-Armory-1.1.0-beta.5.jar` in `mods` on **both** sides. The gun pack is embedded. This version uses protocol 10. Versions 1.0.0 and 1.0.1-rc1 use protocol 9.
4. Keep the ZIP and HTML tools outside the game directory. TaCZ normally updates the exported pack on first launch. If a manually replaced copy is stuck on an old version, close the game and move just `tacz/rf2_armory` outside the instance as a backup. Check TaCZ's pack debug settings before restarting.

Craft a workbench with three iron ingots across the top, redstone dust on both sides of a crafting table in the middle, and one iron ingot in each bottom corner. New guns are unloaded. Hold **B** with a gun or empty hand to select a carried throwable. Tap **B** with a single RF2 gun to throw. Use the held throwable directly with right-click. An empty main hand can recover your own idle spider if you have inventory space.

## Optional integrations

Install each add-on and its dependencies separately. RF2 works with TaCZ alone. For multiplayer, keep the same mod versions on both sides. The listed versions are the ones tested.

| Feature | Tested implementation |
| --- | --- |
| Parties | [FTB Teams 2001.3.2](https://www.curseforge.com/minecraft/mc-mods/ftb-teams-forge/files/7499810), FTB Library 2001.2.12, Architectury API 9.2.14. FTB Chunks 2001.3.6 adds claim checks. |
| Bot matches | Choose **one** of [TACZ CS Bot 1.2.26](https://www.curseforge.com/minecraft/mc-mods/taczcsbot/files/9116377) and [TACZ CS Armory Protocol 1.8.83](https://www.curseforge.com/minecraft/mc-mods/tacz-cs-armory-protocol). Both test sets use LRTactical 0.4.4 and require Forge 47.4.20 or newer. |
| Bullet holes | [BLOCK-HOLES Forge port](https://github.com/2474052276/BLOCK-HOLES/tree/d0c9f916d2634f090404a22a646c2d980d6b3377), 1.1.0-beta.7-forge.2. Tested with a local build of this commit. Use a backup world first. This integration targets the 1.20.1 port. |

When both players share a live match, their current sides override party membership. Otherwise the server falls back to FTB Teams and vanilla allies. The standard reticle and precision scope use server contacts. Spectators, protected respawns and server PvP restrictions take priority.

By default allies still intercept bullets and trigger fuses. A penetrating shot can reach an enemy behind a teammate. Sticky rounds, delayed explosions and grenade effects check each victim at impact. Existing debuffs keep their remaining time. Switching sides or becoming infected disarms previously deployed spiders, including those already airborne.

Bots evaluate range, cover, enemy clusters and friendly positions. They can change firing mode, switch independent magazines, throw grenades and deploy the red PvP spider. The default per-life kit has two grenades and one spider. Battle royale grants no extra kit. AI railguns require visible aim, a cooldown and a fresh lock. The actual projectile and visible beam share the same aim error. Player accuracy stays unchanged.

## Server settings

The per-world file is `<world>/serverconfig/rf2-combat.toml`. A new-world template can go in `defaultconfigs`. The installer ZIP contains an annotated `rf2-combat.example.toml`. Rename a copy to `rf2-combat.toml` to use it. Back up existing files before editing. Stop the world or server, edit and restart. The offline editor exports this file independently from `config/rf2-armory.json`, which retains weapon, throwable and recipe overrides.

| Section | Defaults and behavior |
| --- | --- |
| `friendlyProtection` | `gunHits`, `explosions`, `effects` and `spiders` default to true. Direct and blast protection each include their own impulse. |
| `teams` | `ftbTeams` and `matchTeams` default to true. |
| `bots` | `tactics = true`, `grenadesPerLife = 2` and `spidersPerLife = 1`. Set either count to 0 to disable that equipment. |
| `bots` | `railAimTicks = 18`, `railCooldownTicks = 70` and `railSpreadDegrees = 1.65`. At 20 TPS the nominal lock is 0.9 seconds and the cooldown is 3.5 seconds, followed by reacquisition. These safeguards also apply with tactical selection disabled. |
| `ballistics` | `allowWholeBlockBreak = false` and `allGunPacks = false`. By default only an RF2 finishing shot is prevented from breaking a block in ordinary play. Enable `allGunPacks` to extend this policy to other TaCZ packs. |

With the port installed, a shared hole can let a following shot reach its target. The port restores partial damage after roughly 600 game ticks without further damage. A protected match map always keeps the block regardless of the whole-block switches. Spawn and claim restrictions take precedence. Outside matches, explosive terrain damage also depends on TaCZ's own settings.

## 中文说明

磁轨枪机器人瞄准你时，会先响一声，稍停后再响一记短音。多人同时锁定只提醒一次。听到预警后仍能利用掩体打断瞄准。切枪更轻，六种枪的远处枪声减弱，自己的枪声和脚步声保持原样。

[安装与玩法](https://github.com/gudan22168/RF2-Armory/blob/v1.1.0-beta.5/RF2-Armory-1.1.0-beta.5-说明.txt) · [配置指南](https://github.com/gudan22168/RF2-Armory/blob/v1.1.0-beta.5/RF2-Armory-1.1.0-beta.5-配置指南.md) · [检查报告](https://github.com/gudan22168/RF2-Armory/blob/v1.1.0-beta.5/RF2-Armory-1.1.0-beta.5-检查报告.md)

安装包内的「安装说明.txt」「军械台速查.html」「整合包编辑器.html」「整合包配置指南.md」和「检查报告.md」均可离线查阅。只需把 JAR 放入 mods 文件夹。

## Source builds

Use the checked-in assets and the Python dependencies listed in `requirements-1.0.0.txt`. Building the optional model bridge requires a Yes Steve Model 2.5.2 JAR at compile time. No bot, FTB or perforation JAR is needed to build RF2.

From the source root set `$mc` to the installed .minecraft directory, `$tacz` and `$ysm` to their respective JARs, and `$javac` to the Java 17 compiler. Use the matching Windows profile name.

```powershell
python -X utf8 RF2_Reticles\build.py $mc $tacz --javac $javac --ysm $ysm --profile '1.20.1-Forge_47.4.29' --lint
python -X utf8 tools\check_armory.py audit\pack.json
python -X utf8 tools\field_release_check.py
python -X utf8 tools\package_armory.py
```

`field_release_check.py` checks the archived beta evidence against the exact tested JAR. Custom builds need new evidence. The source tree's `tests/forge/README.md` covers isolated gameplay regression tests. The installer includes a Chinese validation report. To regenerate the included handling and warning sounds, run `python -B -X utf8 tools/field_audio.py --effects` before the build. The optional `field_audio_check.py` accepts a local beta.2 or beta.3 JAR and the new beta.5 JAR as its two arguments. Controlled test matches do not cover every public server plugin or a long-running high-population server.
