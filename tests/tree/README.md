# Garnished / Tree Physics 回归

Minecraft 1.21.1 / NeoForge 21.1.265，原始 Tree Physics 2.4、Sable 2.0.6、Create 6.0.10、Create: Garnished 0.26-april-foods 与 Patchouli 93；Sodium 模式另加载原始 Sodium 0.8.13。打包的 ZinZincFix 由 `localRuntime` 加载，不改写第三方 JAR。每轮在 `build/tree-smoke/{baseline,patched}/时间戳/` 创建独立实例，不修改整合包存档、配置或资源包。

```powershell
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/tree/smoke.gradle '-PtreeMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' -PtreeBaseline runServer
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/tree/smoke.gradle '-PtreeMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' runServer

# 原版渲染入口，以及 Sodium Fancy / Fast 渲染入口
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/tree/smoke.gradle '-PtreeMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' runClient
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/tree/smoke.gradle '-PtreeMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' -PtreeSodium runClient
```

服务端用原模组的配置特征分别生成栗子、榛子、松子和杏仁树，保持其所在区块加载并等待 20 个正常服务端 tick，使生成后的叶片距离更新完成，再记录每种叶片数量并执行 Tree Physics 原生检测与真实 Sable 物理组装。检查分组双向关系、不同树种区分、树冠完整检测、物理子世界中每种叶片数量，以及原世界无残留。

未加载补丁的早期立即砍伐对照复现 17 个遗留叶块。最终对照也等待正常叶片更新，仍有 14 个叶块未进入物理树；该轮通过 34 项检查。除果实叶外，也包含被异类果实叶阻断的普通叶。

2026-11-24：补丁服务端通过 45 项检查，四种实际生成树的 257 个叶块按各自方块类型完整组装，原世界无残留。

客户端直接检查 `Block.shouldRenderFace` 和 Sodium 的真实 `BlockOcclusionCache.shouldDrawSide`，覆盖六个方向、同一果实叶、同组混合叶的双向邻接、空气外表面、实心邻居、不相关树种、原版 Fancy 叶片以及 Sodium Fast 模式。Sable 2.0.6 的 `SubLevelMeshBuilder` 也使用 `Block.shouldRenderFace` 判断其物理树网格的方向面，因此修复覆盖普通世界及物理树的共用入口。Sodium 对照和补丁版各通过 252 项检查，Fancy 树叶仍使用原生透明裁切渲染层。

DevLaunch 会将 Sodium 外层引导 JAR 当成同 ID 的实际模组，导致其嵌入实现被忽略。测试提取并直接加载原始嵌入 Sodium / Fabric API JAR；外层平台与驱动辅助类保持原始字节码，放入仅测试使用的库 JAR，省去重复模组声明和候选定位服务。未修改渲染类或第三方 Mixin，生产 JAR 不包含这些测试库。

日志位于 `build/tree-analysis/`。服务端生成树和物理组装为真实行为；客户端检查的是原渲染剔除入口，未涵盖完整整合包、光影及资源包额外的繁茂叶片模型。原 Garnished JAR 含一份无关的非法 `pound_cake0` 配方，隔离日志保留其解析错误；测试不修改或屏蔽该配方。
