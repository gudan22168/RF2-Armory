# RF2 本地 Forge 回归测试

这些源码只用于一次性测试世界。正式构建不会编译它们。探针会修改测试角色、方块、队伍、对局状态和配置，结束时退出测试游戏。请用 `run.py` 新建隔离目录，不要把 `qa.jar` 装进常用客户端或服务器。

## 1.2.0 Nano GL 弹跳命中

本版使用 60 组针对性实机复测。实际命令覆盖范围见 `tools/field_ui_check.py` 中的 `REQUIRED`。沿用此前的通用测试工具，下面也保留可选的其他场景。旧版本的结果只用于核对文件变化和对照图，不计入本版实测。本轮包含 51 组改装、命中及升级验证和 9 组基础玩法与联动回归。使用同一测试根目录即可，收集器也支持将补测场景放入它的 `extras` 子目录。

打开项目根目录，使用 Python 3.11、`requirements-1.0.0.txt` 中的依赖、JDK 17 和一份能正常启动的 1.20.1 合并式 Forge 47.4.29 实例。编译时需要 TaCZ 1.2.0-hotfix、Yes Steve Model 2.5.2 和 JEI 15.x Forge 1.20.1 的 JAR 提供接口。游戏运行时 YSM 和 JEI 均为可选项。仅制作实机视频时还需要 PyAV 12 和 libx264。下文路径均为示例。

### 用已导出的资源编译

```powershell
$mc = 'E:\Minecraft\.minecraft'
$jdk = 'C:\Java\jdk-17'
$deps = 'D:\RF2-test-libs'
$lab = 'D:\RF2-tests'
$previous = "$deps\RF2-Armory-1.1.0-beta.6.jar"
$parentBuild = "$deps\RF2-Armory-1.2.0-alpha.7.jar"
$candidate8 = "$deps\RF2-Armory-1.2.0-alpha.8.jar"
$stable10 = "$deps\RF2-Armory-1.0.0.jar"
$public11 = "$deps\RF2-Armory-1.1.0-beta.5.jar"
$protocol12 = "$deps\RF2-Armory-1.2.0-alpha.6.jar"
$legacyBuild = "$deps\RF2-Armory-1.2.0-alpha.3.jar"
$server = 'D:\Forge-1.20.1-47.4.29'
$runner = 'tests\forge\run.py'
$dedicated = 'tests\forge\dedicated.py'
$common = @('--minecraft', $mc, '--jdk', $jdk, '--tacz', "$deps\tacz.jar", '--work', $lab)
$cs = @("$deps\lrtactical.jar", "$deps\taczcsbot-1.2.26.jar")
$ap = @("$deps\lrtactical.jar", "$deps\tacz_armory-1.8.83.jar")
$teams = @("$deps\architectury.jar", "$deps\ftb-library.jar", "$deps\ftb-teams-forge-2001.3.2.jar")
$holes = "$deps\holes.jar"
$chunks = "$deps\ftb-chunks.jar"
$jei = "$deps\jei.jar"
New-Item -ItemType Directory -Force -Path $lab | Out-Null
python -B -X utf8 RF2_Reticles\build.py $mc "$deps\tacz.jar" --ysm "$deps\ysm.jar" --jei $jei --javac "$jdk\bin\javac.exe" --profile 1.20.1-Forge_47.4.29 --lint
python -B -X utf8 tools\field_release_check.py
python -B -X utf8 tools\field_review.py --check
python -B -X utf8 tools\field_refit_report.py --check
```

第二行检查会校验本版存档证据、完整 JAR、四个生产与建模目录的文件摘要，并重新执行枪包、语言、模型、连杆和几何检查。后两行核对离线验收页、内嵌截图与检查报告。它们不会启动游戏或写入常用实例。修改源码后旧验收记录会失效。请把新版本的复测结果存到独立版本目录。

要验证可再生成性，在单独项目副本里运行 `python -B -X utf8 tools\build_field.py`，再用相同编译命令重建 JAR。生成器会写回建模与游戏资源。核对时保留原本的 OGG。为避免覆盖手工改动，先单独保存编辑中的 Blockbench 文件。

### 本版实机复测

每条命令单独启动临时游戏。窗口无需手动操作。涉及举枪的用例需要游戏有焦点，否则 TaCZ 会退出瞄准。录制只读当前游戏的帧缓冲区。除双客户端用例外，请逐条运行并核对退出码。

```powershell
python -B -X utf8 $runner impact7 @common --film --jar $parentBuild
python -B -X utf8 $runner impact @common --film
python -B -X utf8 $runner botimpact @common --extra @cs
python -B -X utf8 $runner botimpact @common --extra @ap
python -B -X utf8 $runner range @common --ignore
python -B -X utf8 $runner upgrade @common --stable $stable10
python -B -X utf8 $runner upgrade11 @common --stable $public11
python -B -X utf8 $runner upgrade6 @common --stable $protocol12
python -B -X utf8 $runner station @common
python -B -X utf8 $runner travel @common
python -B -X utf8 $runner drums @common
python -B -X utf8 $runner rotor @common
python -B -X utf8 $runner hands @common
python -B -X utf8 $runner hands @common --extra "$deps\ysm.jar" "$deps\cloth-config.jar"
python -B -X utf8 $runner rack @common
python -B -X utf8 $runner guide @common
python -B -X utf8 $runner guide4 @common
$bliss = "$deps\Bliss_v2.1.2_(Chocapic13_Shaders_edit).zip"
python -B -X utf8 $runner station @common --shader $bliss --extra "$deps\ysm.jar" "$deps\oculus.jar" "$deps\embeddium.jar" "$deps\cloth-config.jar"
python -B -X utf8 $runner guide @common --shader $bliss --extra "$deps\ysm.jar" "$deps\oculus.jar" "$deps\embeddium.jar" "$deps\cloth-config.jar"
python -B -X utf8 $runner drums @common --shader $bliss --extra "$deps\ysm.jar" "$deps\oculus.jar" "$deps\embeddium.jar" "$deps\cloth-config.jar"
python -B -X utf8 $runner rotor @common --shader $bliss --extra "$deps\ysm.jar" "$deps\oculus.jar" "$deps\embeddium.jar" "$deps\cloth-config.jar"
python -B -X utf8 $runner modules @common --locales
python -B -X utf8 $runner carry @common --stable $legacyBuild
python -B -X utf8 $dedicated oldclient @common --server $server --stable $protocol12
python -B -X utf8 $dedicated oldserver @common --server $server --stable $protocol12
python -B -X utf8 $runner batchsmall @common --extra $jei
python -B -X utf8 $runner ward @common --extra $jei
python -B -X utf8 $runner handover @common --extra $jei
python -B -X utf8 $runner pocket @common --locales
python -B -X utf8 $runner loadout @common --locales --extra @cs
python -B -X utf8 $runner loadout @common --extra @ap
$solo = @('batch','bench','ward','compact','loadout','prices','rapid','bank','twins','fuse','contact','panels','dense','corner','fuse4','fuse10','fuse120','range','salvo','kit','balance','falling')
foreach ($caseName in $solo) {
    python -B -X utf8 $runner $caseName @common
    if ($LASTEXITCODE -ne 0) { throw $caseName }
}
foreach ($caseName in 'modes','spider') {
    python -B -X utf8 $runner $caseName @common --extra @cs @teams
    if ($LASTEXITCODE -ne 0) { throw $caseName }
    python -B -X utf8 $runner $caseName @common --extra @ap @teams
    if ($LASTEXITCODE -ne 0) { throw $caseName }
}
foreach ($caseName in 'cover','pressure') {
    python -B -X utf8 $runner $caseName @common --extra $holes
    if ($LASTEXITCODE -ne 0) { throw $caseName }
}
python -B -X utf8 $dedicated network @common --server $server --transfers --delay
python -B -X utf8 $dedicated network @common --server $server --transfers --extra @teams
```

| 用例 | 看什么 |
| --- | --- |
| `botimpact` | 两款机器人各跑一轮。固定实际对局成员，等 5 刻并确认 TaCZ 判定箱与靶位一致。逐刻推进真实弹丸，验证玩家对 Bot、Bot 对 Bot、队友挡回和弹跳后换边。 |
| `impact7`、`impact` | 同一初速、靶位和坐标，前者只用 alpha.7 复现原问题。后者验证正面、借墙、短引信、同刻第二次反弹、遮挡、移动目标、贴地、前后靶、友伤开关和换边。 |
| `range`、`range --ignore` | 两种 TaCZ 友军设置下，队友能挡回弹丸。原有直击、爆炸、持续效果、投掷物和其他枪包的保护规则分别检查。 |
| `salvo` | MKAP-97 两档共八组，发射后清空手持物，检查起爆数量、时序和错峰。 |
| `upgrade6` | 先用原版 alpha.6 放置跨区块军械台，保存双改发射器，再用本版打开该世界，升级原台，最后第三次进入同一世界核验。 |
| `station`、`restation` | 使用真实合成网格制作核心，未升级时检验隐藏入口、改装请求拒绝、常规配方隔离，安装后核对同屏两台、重复使用、保存重进和两半掉落。后半段由脚本自动重进同一存档。 |
| `travel` | 主视角使用实际方向键和 TaCZ 射击请求，记录悬停、六方向创造飞行、地面步行，比较可见菱形、实际碰撞和同起点的方向误差。 |
| `drums`、`drums --shader` | 录制空鼓、半仓、第三人称、切枪打断和少量备弹，逐刻核对装填、备弹、改件和所持武器。第一人称空鼓自然脱落，第三人称交接时只出现一个鼓。 |
| `rotor`、`rotor --shader` | 观察客户端转盘、弹底和外罩的实际变换。六发直击打空，装入三发备弹再打空。空扣后切到第二把枪，在创造模式发射两次，再换回原枪。 |
| `hands`、`hands --extra` | 五组镜头观察玩家左手与弹鼓的交接，核验中断和归位。YSM 使用其自带模型。 |
| `rack` | 真实军械台同时携带五把名称和物品数据相同的 Nano GL。点格子改装背包与副手，验证服务端逐格数据、空格无效、箭头可切换，检查 37 个位置和悬停无位置气泡。 |
| `guide`、`guide4` | 在真实瞄准画面记录首跳预估，再让 TaCZ 开火。保留每发原始散布，用实际初速复算首跳及首段反弹。额外检查遮挡、第二次碰撞、未知区块、计时截断、配置和相机状态。256 次测量仅涵盖单次解算。 |
| `guide --shader` | 使用 Bliss 2.1.2、Oculus 1.8.0、Embeddium 0.3.31、YSM 2.5.2 和 Cloth Config 11.1.136。检查激活的光影、六发实射和远近两张对照。只复制一份渲染器，不使用现有的模型或角色配置。 |
| `modules` | 安装核心后打开常规制造，确认两件模块均已移出，然后进入改装页。按两种顺序装拆，核对十种语言、退款、满背包、过期确认和副手。 |
| `carry` | 使用 alpha.3 保存四把枪，在新版本补装模块并重进同一存档。 |
| `oldclient`、`oldserver` | 使用 alpha.6 分别充当客户端和服务端，确认协议 12 与 13 双向拒绝。 |
| `network` | 原版队伍与 FTB Teams 各一轮。两名临时玩家初次进入和重连时核对客户端身份与本地独立服分配的 UUID。FTB Teams 无法识别本地玩家时，该轮不通过。两端快速切到同名备用枪再选回主手，检查旧报价失效与备用枪数据。随后执行改装，断线重进，交换武器。仅服务端修改弹速为 25，验证接枪端使用每刻 2.5 格。随后两端分别核对队友挡回、弹跳后退队、正面命中和弹体同步移除。 |
| `batch`、`batchsmall`、`dense` | 六项自定义辅料、输入 12，退格、全选、无效数字、过期回复与重复确认。创造空背包、叠放上限、切换模式后重新预览。 |
| `ward`、`compact`、`pocket` | 28 格创造栏与搜索去重、实际工作台入口、操作与返回、变更背包同步、常用和紧凑尺寸。JEI 额外检查每种枪、两个改件的独立分类、核心合成及实际查配方界面。 |
| `handover`、`loadout` | 同一页面连续改完两批、切换前后都拦截连点、保持预览角度、旧回复、副手余量、改绑、空挂载、缺货、库存重排、手持状态和换挂。另测同名、同余弹、同模式两把枪只装到第二格，原位拆卸后引信数量也要一致。装有 Armory Protocol 时先复现默认 B 打开配装，再仅在临时测试进程内分别改绑配装键和 RF2 键。 |
| `bench`、`prices`、`rapid` | 服务器预览与确认、配方重载、不足材料与无空间回滚、枪名和模式保持。 |
| `twins`、`fuse*`、`bank`、`corner`、`lanes` | 两枪交替、首碰计时、12 组轨迹、两处拐角目标和上下双轨实机录像。 |
| `contact`、`falling`、`panels` | 六面贴附、穿越与擦边、主动攻击、掉落中重启、不同视距的包体。 |
| `upgrade` | 先用 1.0.0 生成旧存档和自定义伤害配置，备份后升级并检查自定义数值、友军碰撞和穿透。 |
| `upgrade11` | 用 1.1.0-beta.5 的生存存档验证贴墙定时包、枪名、余弹、模式与挂载，备份后升级并安装引信，再次重启后拆回。 |
| `kit`、`sightline` | 霰弹枪两套余弹、两种待机蜘蛛回收、Nano MP 双持和举枪中心。 |


在带 `--transfers` 的最后两个阶段，给重连后的 A 一把空的 Nano GL 和 3 发备弹。B 通过普通玩家渲染确认可见后，A 发起原生换弹。B 独立记录左手与鼓体的接触、袖口、交接次数和最终弹量。初始空鼓允许使用静态缓存。旁观实机画面在 `viewerB/observer-stow.png` 与 `viewerB/observer-lift.png`，分辨率为 800 × 480。延迟与 FTB 小队分两轮执行。延迟组观察者也拿着一把 Nano GL。FTB 组观察者空手，从另一侧核对。

### 可选的扩展回归

上表中的其他延时、录像、重启和旧服迁移均可单独运行。下列扩展场景不属于本版的 60 组实测。两种 Bot 分别运行，避免同服加载。

```powershell
foreach ($caseName in 'arsenal','tactics') {
    python -B -X utf8 $runner $caseName @common --extra @cs @teams
    if ($LASTEXITCODE -ne 0) { throw $caseName }
    python -B -X utf8 $runner $caseName @common --extra @ap @teams
    if ($LASTEXITCODE -ne 0) { throw $caseName }
}
foreach ($caseName in 'perforation','saved','angles','breach') {
    python -B -X utf8 $runner $caseName @common --extra $holes
    if ($LASTEXITCODE -ne 0) { throw $caseName }
}
python -B -X utf8 $runner live @common --ignore --extra @cs @teams
python -B -X utf8 $runner pilot @common --extra @ap @teams
python -B -X utf8 $runner pair @common --extra @cs @teams $holes $chunks
python -B -X utf8 $runner pair @common --extra @ap @teams
python -B -X utf8 $runner wall @common --settings tests\forge\editor-settings.toml --extra @cs @teams $holes
python -B -X utf8 $runner wall @common --settings tests\forge\editor-settings.toml --extra @ap @teams $holes
```

### 独立服务端与双客户端

使用已经由服主接受 EULA 的 Forge 服务端安装。脚本复用运行库，自己在临时目录建立纯测试世界。只绑定本机回环地址。不要把临时服务端配置用于公网。每次都先启动独立进程，再让两名脚本角色加入。脚本不会读取真实登录令牌。最后一对用例要求两个方向都由 RF2 的通道明确拒绝入服。

```powershell
python -B -X utf8 $dedicated network @common --server $server
python -B -X utf8 $dedicated network @common --server $server --delay
python -B -X utf8 $dedicated network @common --server $server --extra @teams
python -B -X utf8 $dedicated network @common --server $server --extra @cs @teams
python -B -X utf8 $dedicated network @common --server $server --extra @ap @teams
python -B -X utf8 $dedicated network @common --server $server --transfers --delay
python -B -X utf8 $dedicated network @common --server $server --transfers --extra @teams
```

- `--delay` 在 B 登录之后分别给两个方向的游戏消息增加 80 ms，记录两个方向的实际中位数。
- `--transfers` 补测未升级入口、A 安装与 B 已开窗口同步、离线主人、箭离弦后换队和共用军械台分批改造。B 用换来的枪测试两种受控入射速度，复核友方碰撞、爆炸范围内零击退、近远靶各受伤一次。A 确认改包后立即关页，B 再处理自己的另一半。两端都重发同一确认并复核实际扣料。
- `pair` 使用内置服对局与两个客户端，补测友军四组开关、投射物真实命中和受保护区域。先等包体贴附，再测 TaCZ 上一刻命中框校正后的直击。

### 可选性能测试

```powershell
python -B -X utf8 $runner crowdcheck @common
python -B -X utf8 $runner crowd @common
```

第一条是短试跑。第二条需要约 37 分钟，建议单独运行。5 个布局分别预热，再测 3 轮静止和 3 轮穿行，每轮 1,200 刻。4 个非空布局各测一次拆地重贴。保留 `solo/timings.csv` 和日志，核对服务器完整刻与实际完成的渲染帧。客户端帧率与独立服务端连接延迟属于不同测试。

### 收集本版结果

本版图片来自本版完整通过的场景，仅保留当前 JAR 对应的画面。此前版本的记录留在各自验证目录。

运行目录由脚本打印。只用目标 JAR 完整通过的场景生成记录。保持原始截图。使用新的独立目录生成模型和 JAR。下列命令中的 `$independentProject` 指向该目录。`$bank` 和 `$fuse` 指向本轮对应的测试目录。`$previous` 用于核对既有音效，`$parentBuild` 对照命中改动前的 alpha.7，`$candidate8` 用来验证相对 alpha.8 只变更版本信息。离线重验已保存证据无需旧 JAR。

1. 将实拍选帧原样放入 `media/refits/`。`station` 取 station-before 和 station-after，`ward` 取 smith、install、conversion、stock、short、sight。`panels` 取 devices。`guide` 取 wall-module、wall-both 分别存为 guided、stacked。`rack` 取 rack-bag 存为 rack。`drums` 取最接近第 22 帧的 empty 图存为 exchange。`hands` 使用 `field_ui_check.handoff` 返回的 limited/lift 帧存为 hand-side，带延迟的 `viewerB/observer-stow.png` 存为 observer。所有图片沿用 PNG 格式。
2. 在 `validation-1.2.0` 保存当前静态报告。依次运行 tools 下的 check_armory、field_locale_check、field_workshop_check、field_spider_check、field_linkage_check，并分别传入 pack.json、locale.json、workshop.json、spider.json、linkage.json 的输出路径。另运行 check_field_geometry.py。
3. 先收集实测结果，让设计页读取本版拐角数据，再生成文档和浏览器证据。仅收集记录不会执行最终验收。浏览器测试需要 Node.js、Playwright 和本机 Chromium 内核浏览器。将 `RF2_BROWSER` 设为相应可执行文件。脚本只访问临时配置下的本地页面。

```powershell
$val = 'validation-1.2.0'
$web = '../ui-check'
python -B -X utf8 tools/field_ui_check.py $parentBuild $candidate8
python -B -X utf8 tools/field_refit_check.py --collect $lab --previous $previous --regenerated $independentProject --collect-only
if ($LASTEXITCODE -ne 0) { throw 'collect' }
python -B -X utf8 tools/field_range_traces.py "$bank/bank.log" "$fuse/fuse.log"
foreach ($tool in 'field_manual','field_editor','field_config_guide','field_design') {
    python -B -X utf8 "tools/$tool.py"
}
foreach ($page in 'editor','guide','design') {
    node tests/browser/verify.cjs $page $web
    if ($LASTEXITCODE -ne 0) { throw $page }
    Copy-Item -LiteralPath "$web/$page.json" -Destination "$val/$page.json"
}
python -B -X utf8 tools/field_refit_check.py
if ($LASTEXITCODE -ne 0) { throw 'verify' }
# $before 与 $after 分别指向 impact7、impact 打印的测试子目录。
$movie = '../Nano-GL-1.2.0.mp4'
python -B -X utf8 tests/forge/film_impact.py $before $after $movie
if ($LASTEXITCODE -ne 0) { throw 'impact film' }
python -B -X utf8 tools/field_review.py --collect $lab --impact-film $movie
node tests/browser/verify.cjs review $web
if ($LASTEXITCODE -ne 0) { throw 'review' }
Copy-Item -LiteralPath "$web/review.json" -Destination "$val/review.json"
python -B -X utf8 tools/field_refit_report.py
```

本版验收页由 `tools/field_station_review.py` 和同名 HTML 模板生成。读取完整通过的 `station`、`station+shader+ysm`、`ward`、`ward+jei`、`modules+locales` 记录，按日志内容与版本匹配 27 张 PNG。实机对照页保留原图字节，能离线查看和复核。检查 7 处军械台区域以及 20 处改装界面，未用光影的亮度变化作为差异依据。

对照片只使用两轮 Forge 帧缓冲区图像。两边从同一发射刻对齐，两个镜头都先按 0.25 倍速回放，随后恢复原速。画面注明的失血量取自服务端日志。测试用尸壳固定位置，发射向量由探针指定，碰撞、反弹、爆炸和受伤由游戏运行。脚本使用 Windows 自带的微软雅黑和 Consolas 字体。离线核查只读取已经嵌入页面的视频及文件摘要。

### 可选的升级实录

使用单独的测试目录录制，只读取隔离游戏自己的帧缓冲区。默认每客户端刻保留一帧，不录系统声音。录制流程在升级后实际制作并装上解算模块，同时核对选中的枪、背包与服务端材料。第一次启动采集操作过程，第二次启动复核持久化。两次都通过之后再执行编码。

```powershell
$filmLab = 'D:\RF2-test-film'
New-Item -ItemType Directory -Force -Path $filmLab | Out-Null
python -B -X utf8 $runner station --film --minecraft $mc --jdk $jdk --tacz "$deps\tacz.jar" --work $filmLab
# $recorded 指向本条命令打印的 RF2-forge-xxxxxxxx 目录
python -B -X utf8 tests/forge/film_station.py $recorded ../station.mp4 --proof ../station-film.json
```

`station-film.json` 包含版本、JAR 与成片摘要、源帧数量、各段首尾帧名和摘要。源帧仅供本次编码，源码包和安装包不含录制目录。

### 本地打包

在项目根目录运行下列命令，先核对编译与验收记录，再打出安装包和源码包。只需安装包时可省略 `--source`。默认输出到源码根目录，也可以像下例指定输出目录。

```powershell
python -B -X utf8 tools/package_armory.py --source --output ../dist
```

安装包只有一份模组 JAR，安装时取出它即可。其余文件是说明、配置示例和离线参考页。源码包另含可编辑的模型、测试代码、实机验收页、校验清单及各版本的历史测试记录。两包都附文件校验表，不收录一次性测试世界或第三方依赖。自行修改前可先解压源码，在全新的目录重建同一个版本，核对打包和回归测试所用的 JAR 是否相同。

---

# 旧版本用例和其他对照测试

## 运行环境

Windows、Python 3.11、JDK 17、已正常启动过的 Minecraft Java 1.20.1 合并式 Forge 47.4.29 客户端配置。启动器须已准备相应资源和 SRG 客户端库。脚本只读取指定客户端的库、版本描述和资源。测试使用新建的临时游戏目录、本机测试身份和一块 y=0 的超平坦场地。双客户端只在 127.0.0.1 上运行。无需输入账号或访问令牌。可选模组由测试者另行提供。

在源码根目录构建 RF2 后，设置下面的路径。`--work` 指向已经存在的工作目录，程序会在其中另建随机子目录。省略该参数则用系统临时目录。用短路径可以减少 Windows 的命令行长度问题。

```powershell
$mc = 'E:\Minecraft\.minecraft'
$jdk = 'C:\Java\jdk-17'
$deps = 'D:\RF2-test-libs'
$runner = 'tests\forge\run.py'
$common = @('--minecraft', $mc, '--jdk', $jdk, '--tacz', "$deps\tacz.jar", '--work', 'D:\RF2-tests')
$cs = @("$deps\lrtactical.jar", "$deps\taczcsbot-1.2.26.jar")
$ap = @("$deps\lrtactical.jar", "$deps\tacz_armory-1.8.83.jar")
$teams = @("$deps\architectury.jar", "$deps\ftb-library.jar", "$deps\ftb-teams-forge-2001.3.2.jar")
$holes = "$deps\holes.jar"
$chunks = "$deps\ftb-chunks.jar"
python -X utf8 $runner oldport @common --jar "$deps\RF2-Armory-1.1.0-beta.2.jar" --extra $holes
python -X utf8 $runner stockport @common --extra $holes
python -X utf8 $runner perforation @common --extra $holes
python -X utf8 $runner breach @common --extra $holes
python -X utf8 $runner angles @common --extra $holes
python -X utf8 $runner pressure @common --extra $holes
python -X utf8 $runner close @common --extra $holes
python -X utf8 $runner olddrill @common --jar "$deps\RF2-Armory-1.1.0-beta.2.jar" --extra $holes
python -X utf8 $runner drill @common --extra $holes
python -X utf8 $runner gallery @common --extra $holes
python -X utf8 $runner baseline @common --jar "$deps\RF2-Armory-1.1.0-beta.1.jar"
python -X utf8 $runner balance @common
python -X utf8 $runner balanceoff @common
python -X utf8 $runner salvo @common
python -X utf8 $runner range @common
python -X utf8 $runner live @common --ignore --extra @cs @teams
python -X utf8 $runner pilot @common --extra @ap @teams
python -X utf8 $runner wall @common --extra @ap @teams $holes --settings tests\forge\editor-settings.toml
python -X utf8 $runner pair @common --extra @cs @teams $holes $chunks
python -X utf8 $runner saved @common --extra $holes
python -X utf8 $runner upgrade @common --stable "$deps\RF2-Armory-1.0.0.jar"
```

`--profile` 默认使用 `1.20.1-Forge_47.4.29`。`--jar` 可指定其他本地构建。不要混装两款 CS 模组。`--ignore` 用于开启 TaCZ 的 IgnoreTeamFriendlyFire，便于和默认值对照。`editor-settings.toml` 是故意改过数值的测试夹具，日常配置请使用安装包的默认示例。

## 场景与判据

| 命令 | 额外依赖 | 断言或观测 |
| --- | --- | --- |
| `baseline`、`balance`、`balanceoff` | 旧版仅用于 baseline | 以相同弹道和随机种子比较旧版、新版及两项设为 0 的结果。覆盖玩家移速、完整周期、遮挡、队友、怪物及 14 组伤害和引信检查。 |
| `salvo` | 无 | 使用 TaCZ 原生扳机与 Lua 脚本。检查双模式 1、2、3、5 发的实际消耗，发射后立刻切枪，核对每枚只爆一次及第二波数量。 |
| `range` | 可选弹孔移植版 | 普通弹挡弹，狙击与磁轨贯穿，火焰、电击、炸药包、火箭、反弹、黏附、切换队伍和独立开关。 |
| `bank` | 无 | 记录 12 发 Nano GL 各 38 刻的位置，供离线速查表使用。 |
| `oldport` / `stockport` / `perforation` | 弹孔移植版 | beta.2、关闭普通弹增强、新版默认值。固定同一点，8 把枪各测木板、混凝土、磨制深板岩、铁块和双层混凝土。每组最多 96 发，记录第一处破损、贯通和墙后首次命中，0 表示本轮没有达到。 |
| `breach` / `angles` | 弹孔移植版 | 硬墙、接缝、半砖、磁轨、爆炸和保护。检查真实后续子弹、事件取消、遮挡、六个朝向和恢复。 |
| `olddrill` / `drill` | 弹孔移植版 | beta.2 和新版。使用 TaCZ 本身的开火、瞄准、散布和弹速，测 11.5 格外靶墙。实际散布会改变结果。 |
| `close` | 弹孔移植版 | 5.5 格定点瞄准。记录三款自动武器、手枪、普通和燃烧霰弹、下挂榴弹、MKAP-97 共八个射击配置的开孔。 |
| `pressure` | 弹孔移植版 | 8 条模拟火线在 180 刻内打入 480 发重机枪弹和 10 发爆炸弹，检查整块保留和最后一次射击后的恢复。耗时只包含开火当刻的服务器同步计算。 |
| `gallery` | 弹孔移植版 | 固定 6 发重机枪弹、1 发纳米榴弹、1 发 WASP，临时目录中的 `solo/gallery.png` 保存实机画面。可用 `--jar` 指定 beta.2 进行对照。 |
| `cover` / `saved` | 弹孔移植版 | 两枪包共用掩体、穿透、掉落、停火恢复。`saved` 关闭客户端再重进同一测试世界。 |
| `wall` | 一款机器人、弹孔移植版 | 出生点、混合射击、爆炸、强制保留对局方块及恢复。 |
| `tactics` / `arsenal` | 一款机器人 | 双弹匣、12 个选模场景、投掷数量、射击前有队友闯入的取消处理。 |
| `live` / `pilot` | 一款机器人 | 原生开火、换弹、短暂探头、冷却。`pilot` 统计 20 格处站定和横移各 12 发。 |
| `modes` | 一款机器人 | 构造可重复的对局状态，读取模组实际阵营、感染、保护与倒地接口。 |
| `spider` | 一款机器人 | 自然追击、击中归属、空中换边、回收。 |
| `pair` | 一款机器人与 FTB Teams | 双客户端入队、换边、准星和电击同步。再加 FTB Chunks 与弹孔移植版后检查领地与恢复。 |
| `upgrade` | 提供旧版 JAR | 启动 1.0.0 创建真实导出记录，复用同一存档换装新版，核对 7.75 伤害和导出内容。 |

退出码 0 表示所有子场景均输出 `RFTEST PASS`，且导出文件逐个匹配对应的 JAR。启动失败时查看工作目录里的场景日志、`logs/latest.log` 或崩溃报告。结果包含随机因素，请按样本报告命中次数。不要把一个样本固定写进下一轮测试的断言。

单独运行 `python -X utf8 tools\field_release_check.py` 只检查存档证据与当前构建。`validation-1.1.0-beta.3` 中的摘要保留摘要值、关键事件和检查结果，不保存完整机器日志或第三方安装包。
