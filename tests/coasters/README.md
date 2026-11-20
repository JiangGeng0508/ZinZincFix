# Simulated Coasters 扫描回归测试

使用 Java 21，在仓库根目录运行：

```powershell
.\gradlew.bat build
.\gradlew.bat --no-configuration-cache -I tests/coasters/smoke.gradle '-PcoastersJar=E:/App/PCL/.minecraft/versions/Aeronautics/mods/simulatedcoasters-0.1.5.jar' runServer
.\gradlew.bat --no-configuration-cache -I tests/coasters/smoke.gradle '-PcoastersJar=E:/App/PCL/.minecraft/versions/Aeronautics/mods/simulatedcoasters-0.1.6.jar' -PcoastersNative runServer
.\gradlew.bat --no-configuration-cache -I tests/coasters/smoke.gradle -PcoastersAbsent runServer
```

将 `coastersJar` 换成对应原版 JAR 路径；0.1.6 使用 `coastersNative` 期待保留原生 palette 过滤，0.1.5 则期待应用旧版扫描优化。测试使用 `build/libs` 下本次构建的发布 JAR；原模组中只有 `CoasterCartPlotScan` 及其结果 record 的字节码被复制到测试资源。测试模组与 plot / holder 适配器不会打包进 ZinZincFix。

测试均在 NeoForge 加载阶段结束，成功时输出 `COASTERS PRESENT PASS` 或 `COASTERS ABSENT PASS` 并退出，不打开或生成玩家世界。隔离运行目录位于 `build/coasters-smoke`。缺少可选模组的测试不需要 `coastersJar`。成功时还写入 `coasters-pass.txt`，Gradle 会检查这份完成标记；原版服务器在加载失败后可能退出 0，不能只凭进程退出码判断测试通过。

有目标类的测试验证实际 Mixin 已加载，并通过独立类加载器加载同一份未转换字节码作为基线，比较：

- 数量、代表位置、完整位置列表及顺序；回调位置与顺序。
- 空 plot、未加载区块、空区段、不含目标的非空区段。
- 负坐标、多区块、同一方块的多个状态、全区段均为目标。
- 立即放置 / 移除、palette 保留旧状态、替换区段、全局 palette。
- 32 组随机布局，以及回调中新增后续扫描位置的方块。
- 原始与补丁代码的实际方块读取量。

区段使用真实 `LevelChunkSection` 和 `PalettedContainer`；扫描用的 chunk 覆盖了所有访问方法，测试用 `Unsafe.allocateInstance` 避开必须依赖真实世界的 chunk 构造器。此做法仅在测试代码中使用。

在 128 个非空区段、只有一个区段包含目标的布局中，两种入口均应输出：

```text
524288 -> 4096 block reads (99.21875% fewer)
```

该结果说明补丁确实省去了无关区段的逐方块读取；不是通用的速度倍数或整合包帧率提升。测试未加载完整 Sable / Create 模组栈，真实船体操作及整合包兼容性仍需游戏内复测。

0.1.6 已在共享 `skipSection` 中做 palette 过滤，两个扫描入口不再直接调用 `hasOnlyAir`。1.0.16 在 Mixin 准备前检查实际字节码，仅对匹配旧结构的扫描器启用旧优化，保留 `require/expect/allow=2`；0.1.6 不应用这一个 Mixin，原生优化下两种入口均为 `4096 -> 4096` 次方块读取。

复现旧补丁的失败（预期 Mixin 验证失败，不能作为成功测试）：

```powershell
.\gradlew.bat --no-configuration-cache -I tests/coasters/smoke.gradle '-PcoastersJar=E:/App/PCL/.minecraft/versions/Aeronautics/mods/simulatedcoasters-0.1.6.jar' -PcoastersNative '-PcoastersPatch=D:/WorkSpace/Gitea/ZinZincFix/build/libs/zinzincfix-1.0.15.jar' runServer
```

日志在 `build/coasters-analysis/`。旧版回归可使用原始 0.1.5 JAR；本次环境已升级到 0.1.6，旧版验证使用此前测试资源中保存的、未转换的 0.1.5 扫描器及结果 record 字节码，重新装入只含这两个 class 的临时 JAR。没有从新版本反编译源码伪造旧实现。

2026-11-20：旧补丁 + 0.1.6 已复现两处注入均未命中的错误。1.0.16 的 0.1.6 / 0.1.5 扫描对照各通过 95 项断言，新版原生过滤、旧版优化效果均保留；缺少 Simulated Coasters / Sable 的服务端加载与构建也通过。
