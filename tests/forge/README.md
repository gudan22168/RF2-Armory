# RF2 本地 Forge 回归测试

这些源码只用于一次性测试世界。正式构建不会编译它们。探针会修改测试角色、方块、队伍、对局状态和配置，结束时退出测试游戏。请用 `run.py` 新建隔离目录，不要把 `qa.jar` 装进常用客户端或服务器。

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
