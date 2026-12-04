# Replay 录像恢复回归

Minecraft 1.21.1 / NeoForge 21.1.265，原始 ReforgedPlayMod 0.3 JAR 和打包后的 ZinZincFix。隔离实例位于 `build/replay-smoke/`，不修改整合包配置、存档或录像。测试启动会重置这个实例的录像目录；`replayRestart` 模式保留上一轮强制退出留下的缓存。

```powershell
$replay = (Get-ChildItem 'E:\App\PCL\.minecraft\versions\Aeronautics\mods' -Filter 'reforgedplaymod*.jar').FullName
.\gradlew.bat --no-configuration-cache -I tests/replay/smoke.gradle "-PreplayJar=$replay" runClient

# 真正强制终止隔离进程后，在新进程的自动启动扫描中检查恢复提示
.\gradlew.bat --no-configuration-cache -I tests/replay/smoke.gradle "-PreplayJar=$replay" -PreplaySeed runClient
.\gradlew.bat --no-configuration-cache -I tests/replay/smoke.gradle "-PreplayJar=$replay" -PreplayRestart runClient

# 没有 Replay 时，发布 JAR 能正常进入标题页
.\gradlew.bat --no-configuration-cache -I tests/replay/smoke.gradle "-PreplayJar=$replay" -PreplayAbsent runClient
```

普通模式使用原始 `PacketListener`、`GuiRecordingControls` 和 `ReplayFilesService.initialScan`，没有重写第三方 class 或 Mixin 配置。只解压内嵌的 lwjgl-utils 到测试编译路径，运行时仍由原 JAR 的 Jar-in-Jar 加载。

检查内容：

- 等待录制、未写出初始剪切标记、补丁安装前只有 `_RM_START_CUT@0` 的缓存不出现恢复面板。
- 手动开始后立即强制退出的状态：人为阻塞原录像写入执行器，使 `_RM_END_CUT` 尚未保存；同步开始标记仍保留恢复入口。录制后暂停和自动录制也保留恢复入口。
- 损坏的剪切标记保留恢复提示。跳过的缓存移入 `.mcpr.del`，重扫不再次提示。
- 多个提示使用正常保存时的原生 `GuiSavingReplay`；检查恢复标题、130×20 名称框、20×20 X 和 150×20 完成按钮，以及与正常保存面板一致的最小尺寸。
- 编辑名称为 `recovered-auto` 后完成，实际调用原始恢复并生成改名的 `.mcpr`；内部状态文件不进入录像 ZIP。其他缓存通过 X 清空名称后完成，移至 `.mcpr.del`；切换标题页后不会跳回旧页面。
- 真实帧渲染后检查面板右上角位置、宽度和高度，通过 Replay 的 `MouseCallback`（其 `MouseHandler` Mixin 使用的同一入口）点击 X / 完成，并检查面板外点击不改变菜单。

普通模式先复制正在写入的真实临时目录，再关闭源文件，用副本模拟中断并检查多个条件。`replaySeed` 则在原始录制对象与输出流仍打开时直接终止自己的测试进程，不执行 `channelInactive`、`close` 或正常退出流程；下一轮由 Replay 自己的启动任务扫描遗留缓存。强制终止不涉及用户的游戏进程。

日志可保存到 `build/replay-analysis/smoke-{present,seed,restart,absent}.log`。截图为 `build/replay-smoke/present/outcome.png`。测试没有载入完整整合包或真实世界，不验证全部网络包、渲染导出及整包其他 UI 模组的组合行为。

2026-11-24：原生名称／X／完成布局通过 55 项断言，干净截图已检查；恢复预览不会消费临时目录，改名恢复、放弃与重扫均通过。强制终止与新进程自动扫描验证通过；AFK 专项的缺少 AFK / Replay 模式也确认发布 JAR 能正常进入标题页。恢复面板使用独立绘制层级，标题页标语不会盖住文字。

## 回放菜单弹窗层级

LayerChecks 使用原始 Replay JAR 的 GuiReplayViewer、异步录像列表和真实弹窗。测试在自己的录像目录生成 12 个带时间戳名称的最小 MCPR 文件，通过原生鼠标入口选择列表并点击重命名、删除和编辑按钮，另加一个原生嵌套确认弹窗。

每个弹窗渲染后保存一对截图：保留背景列表下划线，以及仅在测试中移除这些下划线。比较弹窗不透明内区的像素；补丁启用时应完全相同，原始版本及关闭开关时应检测到穿透差异。另检查无弹窗时下划线实际可见、鼠标选择和按钮响应正常、取消后 12 个录像文件均保留。测试不使用用户录像，也不验证录像播放、视频导出或完整整合包中的所有界面模组。

~~~powershell
$mods = 'E:/App/PCL/.minecraft/versions/Aeronautics/mods'
$replay = (Get-ChildItem $mods -Filter 'reforgedplaymod*.jar').FullName
# replayApiMods 只替换主工程可选 API 的编译依赖，便于使用原始安装包离线编译。
./gradlew.bat --offline --no-configuration-cache -I tests/replay/smoke.gradle "-PreplayJar=$replay" "-PreplayApiMods=$mods" -PreplayLayers=patched runClient
# 对照模式：baseline（不加载补丁）、disabled（加载补丁但关闭本项）、absent（不加载 Replay）。
~~~

各模式分别使用 build/replay-smoke/layers/<mode>/，截图文件名包括 list、rename、delete、edit 和 nested；underlined / plain 表示背景列表是否带下划线。普通恢复测试仍使用原来的 present / absent 目录和参数。

2026-12-04（1.2.5）：patched、baseline、disabled 各通过 24 项检查。四类弹窗内区受背景下划线影响的像素如下；patched 的重命名和编辑截图已人工检查。

| 模式 | 重命名 | 删除 | 编辑 | 嵌套弹窗 |
| --- | ---: | ---: | ---: | ---: |
| 原始版本 | 1364 | 1356 | 1368 | 1384 |
| 补丁启用 | 0 | 0 | 0 | 0 |
| 关闭开关 | 1364 | 1356 | 1368 | 1384 |

缺少 Replay 时正常启动；原有恢复测试仍通过 55 项检查，完整构建和 JAR 内容检查通过。日志为 build/replay-inspect/ 下的 baseline.log、patched.log、disabled.log、absent-build.log、recovery.log。
