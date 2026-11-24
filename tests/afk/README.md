# AFK Cinematic / Replay 回归

Minecraft 1.21.1 / NeoForge 21.1.265，原始 Ji AFK Cinematic 2.4.0-beta.1.1、ReforgedPlayMod 0.3 和打包后的 ZinZincFix。每次在 `build/afk-smoke/{patched,baseline,absent}/时间戳/` 创建隔离实例，不修改整合包配置、存档或录像。

```powershell
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/afk/smoke.gradle '-PafkMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' runClient

# 不加载补丁，复现报告中的原始空指针（预期失败）
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/afk/smoke.gradle '-PafkMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' -PafkBaseline runClient

# 无 AFK 和 Replay 时，发布 JAR 能正常进入标题页
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/afk/smoke.gradle '-PafkMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' -PafkAbsent runClient

# 单独安装 EnhancedVisuals / CreativeCore，检查缺少 Replay 时跳过风弹兼容
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/afk/smoke.gradle '-PafkMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' -PafkAbsent -PafkVisualsOnly runClient
```

测试创建平坦世界，通过原始录制连接保存真实录像，再由 Replay 打开录像。登录包路径可能给摄像机重新设置 KeyboardInput，因此测试明确将真实 `CameraEntity.input` 置空，以复现报告中的状态；之后使用正常客户端 tick 与 AFK 监听器运行 180 帧。

18 项检查覆盖正常键盘移动、活动计时、无输入时的原生监控重置与 `NO_WORLD` 上下文、Replay 摄像机移动、退出回放后恢复玩家输入，以及待机延迟后触发 AFK 动画和移动后退出。短延迟（40 tick）只写入测试进程的配置，不改变用户设置；通过轮次观察到等待 77 个玩家 tick 后触发。

2026-11-24：补丁版通过 18 项检查；不加载补丁的对照版复现相同的 `GameplayActivityMonitor.java:49` 空指针；缺少 AFK 与 Replay 时，发布 JAR 正常进入标题页。单独安装 EnhancedVisuals / CreativeCore、缺少 Replay 的模式也通过，风弹兼容正确跳过。

日志位于 `build/afk-analysis/`，隔离实例保存 `replay-camera.png` 与 `afk-cinematic.png`，截图已检查。测试不加载完整整合包，不能代替真实录像和其他模组组合的复测。
