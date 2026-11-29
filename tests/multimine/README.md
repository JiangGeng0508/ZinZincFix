# Multi Mine 回归

使用 Minecraft 1.21.1、NeoForge 21.1.265、Multi Mine 1.21.1.1NF 和 Aeronautics 中的 Simulated Coasters 0.1.6。

```powershell
.\gradlew.bat --offline --no-configuration-cache -I tests/multimine/smoke.gradle `
    '-PmultiMineMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' build multiMineProbeJar
```

把探针 `build/multimine-smoke/multimine-probe.jar` 放入独立实例的 `mods`，在实例根目录创建空文件 `.multimine-smoke`。探针创建平坦世界，通过原版客户端挖掘入口以不同进度挖两块石头。检查实际挖掘进度、Multi Mine 缓存、中断后方块裂纹仍然存在，以及切回两块石头时各自恢复的进度。成功时打印 `MULTIMINE PASS`。

整合包对照中，1.1.14 首次点击就选中 Simulated Coasters 的静态常量。石头实际进度为 `0.35555556`，缓存只有 `0.125`。在含 Simulated Coasters 的实例加 `-DmultiMineSmoke.coasterHold=true` 可额外模拟轨道模组在原版没有目标时发出的持续挖掘事件。
