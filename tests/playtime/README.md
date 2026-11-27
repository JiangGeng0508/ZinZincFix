# 跨存档计时验证

Minecraft 1.21.1，NeoForge 21.1.265，World Play Time 1.2.2。

```powershell
.\gradlew.bat --offline --no-configuration-cache -I tests/playtime/smoke.gradle build checkPlaytimeStore playtimeProbeJar
```

`checkPlaytimeStore` 使用临时目录验证空实例、首次写入失败后重试、累计文件损坏后修复，以及两个 JVM 同时提交增量。两进程各写入 50 次后，总数增加 100 刻。

客户端测试使用空的独立游戏目录。在里面创建空文件 `.playtime-smoke`，将构建出的 ZinZincFix 和 `build/playtime-smoke/playtime-probe.jar` 放入该目录的 `mods`。使用同一玩家 UUID，依次以以下 JVM 参数启动，各阶段成功时会打印 `PLAYTIME PASS` 并退出。

1. `-DplaytimeSmoke=absent`。仅安装补丁与探针，创建一次性世界，确认选档界面与实例目录中都没有累计记录。
2. `-DplaytimeSmoke=seed`。加入 World Play Time。探针准备含两名玩家的历史存档和一个被排除的副本，直接进入新世界，验证历史总数超过 32 位整数上限、真实暂停停表、1200 刻检查点写入。正常退档后，磁盘增量须与该世界保存的原版统计逐刻相等。
3. `-DplaytimeSmoke=restore`。重启客户端，移出两个已计入的世界，核对选档界面总数。将备份改名恢复并把玩家统计回滚至 12 刻，再进档、游玩和退出，验证总量只增加回滚后新玩的时间。

2026-11-27 的英文及简体中文客户端均通过导入和恢复测试。选档界面实际渲染后，探针在 320 × 240 GUI 尺寸下检查了本地化文本、宽度和搜索框边界。

配置界面回归使用装有 World Play Time、含一次性 `saves/session` 存档及 `.playtime-smoke` 标记的独立实例。使用同一实例依次以 `-DpatchScreenSmoke=default`、`disabled`、`restored` 启动。探针操作 NeoForge 的实际开关并保存，检查停用后的世界选择界面、进出世界后计时文件的修改时间，以及再次启动后的总时长显示。
