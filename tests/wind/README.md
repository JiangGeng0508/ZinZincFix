# EnhancedVisuals / Replay 风弹回归

Minecraft 1.21.1 / NeoForge 21.1.265，原始 ReforgedPlayMod 0.3、EnhancedVisuals 1.8.34、CreativeCore 2.13.54 与打包的 ZinZincFix。每轮使用 `build/wind-smoke/{baseline,patched}/时间戳/` 的独立实例，不修改整合包。

```powershell
# 原版对照：确认正常游玩没有爆炸特效，实际回放出现灰尘和耳鸣状态
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/wind/smoke.gradle '-PwindMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' -PwindBaseline runClient

# 使用发布 JAR，验证实际回放及来源 / 配置边界
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/wind/smoke.gradle '-PwindMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' runClient
```

测试创建平坦世界，通过真实物品交互向脚下投掷风弹，由原录制连接保存录像，再由 Replay 打开并通过原网络包调用 EnhancedVisuals。观察原 handler 的来源与 owner，并检查属于爆炸 handler 的视觉对象数量和 `SoundMuteHandler.isMuting`；不将其他待机视觉效果计入爆炸效果。

对照版复现：正常玩家 / owner 都为实体 1，爆炸视觉 0、耳鸣状态关闭；回放摄像机为 -1789435，owner 是实体 1 的 RemotePlayer，产生 22 个爆炸视觉对象并进入耳鸣状态。回放登录实体 ID 被改写为 -2，但连接的登录 UUID 与投掷者一致。补丁版还直接调用原 handler 检查自己风弹、真实 owner 未被修改、关闭 ignore-self 配置、其他玩家、无 owner、无 source 和普通爆炸。

2026-11-24：补丁版通过 12 项检查，真实回放中爆炸视觉 0、耳鸣状态关闭；各来源和配置边界均通过。Replay 专项的最终恢复测试验证了仅 Replay、没有 EnhancedVisuals 时的加载；AFK 专项的 `afkAbsent / afkVisualsOnly` 模式验证了仅 EnhancedVisuals、没有 Replay 时的加载。

日志位于 `build/wind-analysis/{baseline,patched}-client.log`。耳鸣以原模组的声音抑制状态与调用路径验证，未通过人工听音验证；测试不加载完整整合包，也不覆盖所有旧录像、损坏包及渲染导出组合。
