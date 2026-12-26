# RF2 Armory 1.0.0 · 工程说明

1.0.0 是首个正式版。14 把枪均使用重绘的准星。武器声音通过独立合成生成，磁轨枪采用快速下滑的电磁扫频。蜘蛛炸弹换用六角螺栓和内收的连杆，目标头部被埋住时能扑向露出的躯干或腿。挂载盘只显示随身携带的物品。沿用 0.6.2 的数值、配方和网络协议 9。游戏操作见 `RF2-Armory-1.0.0-说明.txt`，实测范围见 `RF2-Armory-1.0.0-检查报告.md`。

只想调数值时请直接打开 `RF2-Armory-1.0.0-整合包编辑器.html`，把导出的 `rf2-armory.json` 放入实例的 `config` 目录。用法、示例、字段与边界见 `RF2-Armory-1.0.0-配置指南.md`。

## 工程布局

| 位置 | 用途 |
|---|---|
| `RF2_Armory` | TaCZ 导出资源，包含模型、动画、音效、脚本、枪械数据、军械台和合成配方。 |
| `RF2_Reticles/src` | Java 17 附属模组，处理物品、输入、网络同步、伤害、弹道和渲染。 |
| `RF2_Reticles/resources` | Forge 及 Mixin 配置、投掷物的物品与手持模型、贴图、状态图标、音效和本地化。 |
| `RF2_Reticles/PrecisionArt.java` 与 `hud` | 构建镜具和准星图层所需的代码及图像。 |
| `RF2_Reticles/field_world.py` | 从第一人称关键帧提取第三人称机构动作，在构建时生成临时的 FieldTracks.java。 |
| `RF2_Reticles/spider_mesh.py` | 构建时展开蜘蛛骨架、裁切并封闭伏地模型，生成两款共享的 SpiderMesh.java。 |
| `RF2_Workshop` | 20 个带内嵌贴图的可编辑 Blockbench 工程。14 把独立枪械和军械台各一份，6 种投掷物共用 5 份。动作另存于 animations 或 Java。 |
| `RF2_Reticles/resources/rf2-tuning.json` | 服务器和编辑器共用的字段、边界和默认值。 |
| `tools` | 模型与配方生成、结构和引用检查、安装包生成。 |
| `validation-1.0.0` | 版本对应的验证摘要和逐刻弹道。不会随模组加载。 |
| `RF2-Armory-1.0.0-速查.html` | 离线材料计算和 Nano GL 实测轨迹。安装包内文件名为 `军械台速查.html`。 |

## 在 Windows 构建

在解压后包含上述目录的根目录使用 PowerShell。Python 3.11、JDK 17、已完成安装的 Minecraft 1.20.1 Forge 47.x 客户端库、TaCZ 1.2.0-hotfix 以及 Yes Steve Model 2.5.2 用于编译。提供 YSM JAR 是为了编译可选兼容类，运行时不强制安装。下例请将路径改为本机文件。

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements-1.0.0.txt
$mc = 'E:\Minecraft\.minecraft'
$tacz = 'E:\dependencies\tacz.jar'
$ysm = 'E:\dependencies\ysm.jar'
$javac = 'C:\Program Files\Java\jdk-17\bin\javac.exe'
.\.venv\Scripts\python.exe -X utf8 RF2_Reticles\build.py $mc $tacz --javac $javac --ysm $ysm --profile '1.20.1-Forge_47.4.29' --lint
.\.venv\Scripts\python.exe -X utf8 tools\field_spider_check.py audit\spider.json --views audit\poses.png
.\.venv\Scripts\python.exe -X utf8 tools\field_linkage_check.py audit\linkage.json
.\.venv\Scripts\python.exe -X utf8 tools\check_field_geometry.py
.\.venv\Scripts\python.exe -X utf8 tools\field_workshop_check.py audit\workshop.json
.\.venv\Scripts\python.exe -X utf8 tools\check_armory.py audit\pack.json
.\.venv\Scripts\python.exe -X utf8 tools\field_tuning.py
.\.venv\Scripts\python.exe -X utf8 tools\field_locale_check.py
.\.venv\Scripts\python.exe -X utf8 tools\field_editor.py
.\.venv\Scripts\python.exe -X utf8 tools\field_config_guide.py
.\.venv\Scripts\python.exe -X utf8 tools\field_manual.py
.\.venv\Scripts\python.exe -X utf8 tools\field_release_check.py
.\.venv\Scripts\python.exe -X utf8 tools\package_armory.py
```

`--profile` 的值是 `.minecraft/versions` 中的文件夹名。分离版配置 `1.20.1-forge-47.4.16` 也可以直接使用。构建只读取已经安装的库，不会安装到游戏。输出在工程根目录。同一版本的 JAR 和 ZIP 会在校验后更新，保留历史版本文件。

## 资源维护

普通编译直接使用现有的模型、贴图和音效。只有要重新生成时才执行下面对应的命令。完整生成会覆盖六把后期枪械和六种投掷物的导出模型、BBModel、图标、弹药与相关数据，还会应用本版平衡表。请先另存手工修改。

```powershell
# 仅同步平衡参数与配方
.\.venv\Scripts\python.exe -X utf8 tools\field_balance.py
# 同步枪械数据、动作、军械台与语言，保留模型贴图
.\.venv\Scripts\python.exe -X utf8 tools\build_field.py --data-only
# 完整生成
.\.venv\Scripts\python.exe -X utf8 tools\build_field.py
```

- 改动默认平衡后执行 `python tools/field_tuning.py --write` 更新字段表，再构建 JAR。仅调整玩法默认值时编辑 `field_tuning.fields()`。枪械默认值读取 TaCZ 源 JSON。更新配方时同步检查物品堆叠上限。运行 `field_editor.py` 和 `field_config_guide.py` 重新生成编辑器与字段表。
- 简体中文与英文的生成逻辑见 `field_flavor.py` 和 `field_throwables.py`。其他语言直接随包提供。修改文案时同步维护两个命名空间下所有语言的 JSON，在 `field_locale_check.py` 中核对键、占位符、字幕与短标签。
- `field_models.py` 与 `field_detail.py` 定义六把枪的主体与细节。`field_rig.py` 剔除同骨骼遮挡面，打包纹理后导出模型。`field_tracks.py` 负责手位、射击、检视和换弹。改动弹匣、拉栓、供弹盖或弹链后，检查装填时间，并重新编译 Java。
- `field_pack.py` 生成基础数据。`field_balance.py` 最后对 16 个射击配置应用近远伤害、护甲、爆炸及 30 个配方，便于集中维护。`field_satchel.py` 生成炸药包。`field_grenades.py` 生成三种手雷的分体模型、合并展示模型、编辑源和贴图。`field_throwables.py` 维护声音事件、提示、按键、状态图标和物品名称。
- `field_flavor.py` 维护双语短介绍和模式文案。`field_spider.py` 维护两色共享的骨架、外壳、色带和眼灯。`field_spring.py` 仅用于手动重新合成扑击前的短音，普通重建请使用仓库内成品。
- `field_manual.py` 读取军械台配方、枪械弹种、弹匣容量、图标和 `validation-1.0.0/traces.json`。后者存放两版各 12 发 Nano GL 弹跳记录。每组 `samples` 均从第一次碰撞开始，依次为每个服务端刻相对首次触地点的水平距离和垂直位移，单位为格。为了避免混用旧实测值，构建了不同内容的 JAR 后请重新采样并更新版本与校验值，再重新生成速查表。
- 默认保留随附的 OGG。加 `--sounds` 时，`field_foley.py` 使用振荡器、滤波噪声与短混响生成 52 个效果音。普通构建无需任何游戏录像、原声或其他游戏的数据目录。生成部分模型上的图案需要 Windows 的 Arial Bold 字体。
- `field_sights.py` 从线段和圆弧绘制 14 组瞄准图形。动态光学瞄镜由 `PrecisionArt.java` 生成。编译器只收录清单中的 28 张准星。Blockbench 工程保留在源码内，不随游戏加载。

### 蜘蛛炸弹模型

在 Blockbench 打开 `RF2_Workshop/spider_bomb.bbmodel`。模型含 28 个立方体和 13 个网格。青色为默认预览，运行时将识别带和眼灯的 UV 水平移 32 像素切换为红色。三条腿分别在 Shoulder_R、Shoulder_L、Shoulder_B 下。内杆、螺栓、横托、爪刃必须同属对应的 Claw 分组。运行时复用右腿网格，另外两条腿跟随各自的肩部朝向。若手改腿部，请同步改三组。保留同名分组、支点、四边面绕序和矩形 UV。贴图须同时写入内嵌 PNG 和 `RF2_Reticles/resources/assets/rf2_reticles/textures/item/spider_bomb.png`。

直接构建会读取当前 BBModel。要长期保留程序生成的改动，可修改 `tools/field_spider.py` 并运行它，注意该命令会重写工程和贴图。改动连接件时，请同步调整 `field_linkage_check.py` 中选取的内部点。检查覆盖三条腿各 1,989 组姿态，并验证每根横杆两端的八个角点均藏入关节和爪刃。检查会逐段测算相交余量，避免把弯爪两端之间的空隙算成实体。

## 验证数据

`field_workshop_check.py` 检查 20 份源模型的纹理、面、UV、UUID 和分组引用。`check_field_geometry.py` 另行检查六把新枪及四种投掷物的几何连通性。`field_spider_check.py` 对两种配色分别检查 23 个姿势。伏地网格单独检查切面、外露顶点、法线、纹理坐标和高度。`check_armory.py` 比对游戏模型、资源和 JAR。

`field_release_check.py` 只用于确认原版可重复构建。它比对当前 JAR、包内资源、军械台配方、实测摘要和速查表。二次开发时应先更新版本和对应的实测数据。`validation-1.0.0` 是本次实机验证的快照。复编译不会重新运行游戏测试，修改数值或代码后需要重新实测再引用。

| 摘要 | 数据内容 |
|---|---|
| `verification.json`、`pack.json` | 测试使用的构建及导出文件数、JAR 校验与资源检查 |
| `gameplay.json` | 遮挡、协同、挂载、整合包、存档和联机测试摘要 |
| `reticles.json`、`sounds.json` | 准星指向对照与 54 段 OGG 的采样率、峰值、长度和文件摘要 |
| `cover.json`、`performance.json` | 潜伏碰撞高度、支撑变化、低顶及 12 只同屏测试，帧间隔单位为毫秒 |
| `recipes.json` | 30 份军械台配方与 0.6.2 的对照 |
| `tbank.json`、`traces.json` | Nano GL 实测摘要与逐刻弹跳轨迹 |
| `workshop.json`、`spider.json`、`linkage.json` | 编辑工程、姿势与三条腿各 1,989 组关节采样 |
| `guide.json`、`editor.json`、`text.json` | 离线速查、配置编辑器和十种语言校验 |

## 逻辑与回归检查

1. `FieldKit` 用服务端库存、持枪状态、手、栏位、维度及冷却验证请求。拔销开始后仍需在离手时校验并扣除物品。投掷成功后六类共用冷却。包内通道版本为 9，客户端和服务端需同步更新。
2. `FieldClient` 和 `LoadoutScreen` 区分短按、长按和取消，保存物品类型。直接拿着投掷物时隐藏挂载栏和轮盘。可选项、切换与确认共用实时库存，关盘时复查。选择某一类型后不得自动改用背包里的其他物品。动作同步只发起始和取消，手雷实体生成时接管渲染，手中模型随即隐藏。第一人称和第三人称分别由 `GrenadeView` 与 `GrenadePose` 控制。
3. `Grenade` 使用统一投掷实体，按类型计算引信、两条遮挡采样线和效果。手雷在空中计时，炸药包仅在贴上方块后计时。电击只改变当刻的移动向量和方向标志，结束时无需恢复玩家键位文件。`Stagger` 在服务端检查普通地面怪的侧方和退路，默认最多干预 6 刻，不清除目标。
4. `RailRound` 保留发射时的命中列表。玩家命中默认在广播后 3 刻触发，生物即时处理。等待中的弹体设置已判定标记，防止区块重载后二次判定。`RailBeam` 区分射手与远端观察者，在接近视点时绘制前缘。远端光束接受深度测试，镜内本地特效另由 `RailLensBeam` 处理。
5. `APBounce` 按入射方向处理 Nano GL 的法向和切向速度，限制首跳，并用剩余步长检测连续接触。MKAP-97 单独处理弹跳与黏附。改变主副模式后检查同一组弹药是否只扣一次。
6. `nicw_gl` 和 `shotgun_fire` 是两种内部模式。为旧存档保留这两个枪械 ID，JEI 显示与反查合并到主枪。
7. 同版本反复开发时，TaCZ 可能沿用该版本先前导出的资源。发布验证要同时核对 JAR 内 `packs/rf2_armory` 和新测试实例的 `tacz/rf2_armory`。旧版升级测试应保留上次导出的文件及存档，直接更换 JAR。
8. `SpiderBomb` 在服务端保存主人、变体和伏地状态。投掷时在 `positionForThrow` 检查原点。只有位置受阻时才尝试修正。玩家宽 0.60 格，蜘蛛展开时宽 0.62 格，单轴纠偏量上限为 0.0101 格。爬行时最多上移 0.031 格以避开地板。先试单轴，再试墙角。每个候选位置都用完整碰撞箱复查，速度、投掷方向和冷却长度沿用原值。只有世界接受实体后才扣除物品和开始冷却。同步字节的位 0–2 描述阶段，位 3 区分两种配色，其余位描述埋深。0 为完全展开，1–5 为渐进下沉，6 表示只收腿。脚底留在碰撞面上。客户端根据同一状态展现折腿、步态、出土和飞扑。扫描和伤害共用目标筛选，发射后仍检查主人、队伍和 PvP 状态。读档时已着地的设备回到待机，不延续半途的攻击。修改网络枚举要保留旧顺序，必要时提升协议号。
9. 默认按眼部计算扑击。只有目标头部无法容纳整个碰撞箱时，才尝试身高的 60%、40%、22%。起跳和命中分别检查视线，飞行途中继续检查碰撞。持续卡位时临时放弃该目标的地面路径，仍可直接扑击或改追其他敌人。修改寻路或引爆时，至少验证遮挡、低顶、临时封墙、横向闪避、同队、主人的近距离安全、旁观玩家与服务器关闭 PvP。射碎只出短路效果。两种配色的属性、伤害、速度、默认配方和动作应相同。

10. `SpiderVolley` 在服务端为每个活目标保留短期记录，记录当前准备扑击的实体和下一次可命中的时间。蓄力前、离地前、真正接触时分别复核。默认命中后留 13 刻，其他来源伤害按目标当前的受伤保护单独判断。飞行中错失目标、临时阻挡、主体破坏或目标死亡时不继续占用机会。弱引用和预约超时避免长期持有实体。没有对目标写入自定义标签，也不改动受伤计时器。
11. 修改伏地外壳时应同步复核 `SpiderView` 和 `spider_mesh.py` 的折叠角与支点。完全入土才选用预裁切网格。出入土、追击、手持和物品栏仍使用完整动态骨架。玻璃下方、台阶边缘、浅水、薄地毯、挖掉支撑方块以及上方存在阻挡都需要复查。
12. 回收走原版实体交互。服务端检查主手是否为空、主人、待机状态、接触地面、视线和交互范围。优先合并原物品，空位跳过主手。成功后移除实体，库存满时保留实体。0.5.1 只保存了类型和主人，无法复原当时的物品标签或识别创造模式来源。新版将一件原物品或免费投放标志写入实体存档。
13. `ArmoryRules` 读取独立配置并验证。TaCZ 的资源管理器读取枪械数据时，`ArmoryData` 仅修改指定 RF2 副本，供索引和联网缓存共同使用。`ArmoryRecipes` 在序列化器读取时替换选中的配方。不要直接改写 TaCZ 已导出的副本。客户端用网络包中的弹跳系数和前导刻数，切枪脚本用另一种模式的弹匣容量。修改这些字段后需在房主和空白客户端上复测。
