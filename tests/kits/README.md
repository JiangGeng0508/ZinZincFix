# FTB Essentials 跨存档工具包回归

Minecraft 1.21.1 / NeoForge 21.1.265，原始 FTB Essentials 2101.1.10、FTB Library 2101.1.40、Architectury 和打包后的 ZinZincFix。隔离目录为 `build/kit-smoke/present/`；seed 模式会重置这个测试目录，其他模式保留跨进程状态，不修改整合包存档或配置。

```powershell
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/kits/smoke.gradle '-PkitMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' -PkitPhase=seed runServer
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/kits/smoke.gradle '-PkitMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' -PkitPhase=second runServer
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/kits/smoke.gradle '-PkitMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' -PkitPhase=return runServer
```

三轮真正启动新服务端进程，按 kit-a → 全新 kit-b → 原 kit-a 的顺序加载存档，使用原始 `FTBEWorldData.load`、`KitManager.load/addKit/deleteKit/save` 及原始物品 NBT 编解码：

- 导入旧 SNBT 工具包且原文件不变，创建后立即持久化并保留上版备份。
- 新进程、新世界没有本地工具包文件时，也能读取共享工具包；物品数量、自定义名称、耐久、冷却及 auto-grant 标记完整保留。
- 删除与覆盖立即持久化，回到旧存档不会复活已删定义或覆盖共享新版本；旧重名版本归档，显式重建清除删除记录。
- 原始未知物品数据跨世界、普通保存和其他工具包编辑后仍保留；损坏共享文件保留，不被新写入覆盖。
- 用真实旧存档目录及原始 SNBT 解析器检查首次导入扫描，旧文件与无关世界数据不变。扫描在专用测试服中直接调用，未用单人界面触发该条件分支。

`givemekit` 仍使用原模组的工具包查询与领取逻辑，本测试验证其使用的数据和存档生命周期；没有修改权限、领取历史或冷却实现。日志位于 `build/kit-analysis/`；预期的未知物品与损坏文件诊断保留在日志中。

2026-11-24：最终三轮分别通过 14 / 12 / 10 项检查；创建、重启后新存档读取、删除 / 覆盖和返回旧存档均通过，目录迁移、原数据保留及未知物品数据保留通过。日志为 `final-{seed,second,return}-server.log`。
