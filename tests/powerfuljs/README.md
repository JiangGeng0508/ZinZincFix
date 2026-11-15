# PowerfulJS / Create 注液器接口兼容验证

修复版本：ZinZincFix 1.0.11。目标原始模组：PowerfulJS 2.4.0、Create 6.0.10、KubeJS 2101.7.2-build.381、Rhino 2101.2.8-build.91。Create 自带 Flywheel 1.0.6、Ponder 1.0.82、Registrate，由 NeoForge 按正常内嵌依赖规则加载。

## 原因与改动

`SpoutMixin.lambda$pjs$getRunningRecipe$1` 中的原始两次调用为：

```text
FillingRecipe.getRequiredFluid() -> com.simibubi.create.foundation.fluid.FluidIngredient
FluidIngredient.test(FluidStack) -> boolean
```

Create 6.0.10 的返回类型已变为 NeoForge `SizedFluidIngredient`，旧类不再存在；Mixin 在预处理方法调用时就会抛出 `ClassNotFoundException`，尚未运行任何注液器。`FluidIngredientOld` 是旧 JSON 格式的 codec，不提供旧对象 API，不能替换类名了事。

补丁改为 `getRequiredFluid().ingredient().test(stack)`。已读取官方 Create 6.0.6 的原始字节码确认，旧 `test` 只检查流体 / 组件 / 标签，不检查所需量；新 `SizedFluidIngredient.test` 会检查数量。因此不能简单把所有旧类引用改成 Sized 类型，否则注液器运行时余量小于配方量会改变配方查询结果。

Plugin 直接读取已发现 Create JAR 的 `FillingRecipe.class` 方法签名，不在 Mixin 准备阶段加载 Create 类。Coremod 只修改 PowerfulJS `SpoutMixin` 中已确认的 getter / predicate 调用对，保留原注解、Shadow、其他方法、配方缓存和进度接口。发现部分匹配的未知结构时明确报错，避免半套转换。双方缺失任一、Create 仍用旧 API 或 PowerfulJS 已无旧调用时跳过。

## 运行方法

使用 Java 21，在仓库根目录运行。所有配置、日志、测试结构与测试世界均位于 `build/powerfuljs-smoke/`，不使用玩家实例的配置、脚本或世界。

```powershell
$env:JAVA_HOME = 'C:/Program Files/Java/jdk-21'
.\gradlew.bat build

# 真实原始模组构造、注册与 Mixin 加载；使用本次发布 JAR
.\gradlew.bat --no-configuration-cache -I tests/powerfuljs/smoke.gradle '-PpowerfulMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' runClient

# 启动隔离专用 GameTest 服务器，放置真实机器并测试配方查询
.\gradlew.bat --no-configuration-cache -I tests/powerfuljs/smoke.gradle '-PpowerfulMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' -PpowerfulGameTests runGameTestServer

# 需要保留 1.0.10 发布产物 build/libs/zinzincfix-1.0.10.jar（提交 b1967f1）
.\gradlew.bat --no-configuration-cache -I tests/powerfuljs/smoke.gradle '-PpowerfulMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' -PpowerfulBaseline runClient

# 分别检查缺少 Create、缺少 PowerfulJS、双方都缺少；客户端与专用服务端
foreach ($mode in @('powerful', 'create', 'absent')) {
    .\gradlew.bat --no-configuration-cache -I tests/powerfuljs/smoke.gradle '-PpowerfulMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' "-PpowerfulMode=$mode" runClient runServer
}
```

基线使用旧补丁保留加载错误界面，但不会修改 PowerfulJS。测试必须观察到异常链中确切的旧流体类缺失，才能报告基线复现成功；其他错误不会算通过。

## 已验证结果

- 基线：原始 Create / PowerfulJS 组合复现同一 `SpoutMixin` 缺类崩溃。
- 新版客户端：原始模组构造、注册及 common setup 通过；主动加载注液器、搅拌器、辊压机、机械手、磨粉机、切石机、合成器、粉碎轮控制器，检查注液器的 PowerfulJS 方法存在。
- 新版专用 GameTest 服务器：真实注液器和置物台 **38 项检查通过**。覆盖单流体、流体标签、数据组件；1 / 249 / 250 / 1000 mB；错误流体、空罐、错误组件、错误物品；多候选配方筛选、缓存复读、空闲状态和进度读写。1 mB 对 250 mB 配方的检查专门阻止错误使用数量敏感匹配。
- 测试临时替换隔离服务器的配方列表并在 finally 中恢复；未修改 Create 实际消耗流体的加工逻辑。它验证 PowerfulJS 查询和控制接口，不冒充完整自动化产线的加工测试。
- 单方存在 / 双方缺失：客户端、专用服务端验证兼容标志未启用且模组正常构造 / 注册。
- Create 6.0.6：旧接口检测正确，原始 PowerfulJS Mixin 仍可加载；测试夹具的限制见下节。

关键输出：

```text
POWERFUL BASELINE PASS: original SpoutMixin reproduced missing Create FluidIngredient
POWERFUL LOAD PASS: both; original mods constructed and registered
POWERFUL SPOUT PASS: 38 checks on a real spout/depot, recipes, fluids, components and progress
All 1 required tests passed :)
```

本次日志在 `build/powerfuljs-analysis/`：`baseline.log`、`patched-client.log`、`gametest.log`、`optional-{powerful,create,absent}.log`、`legacy-fixture-client.log`。GameTest 服务器正常完成保存并退出；客户端和仅加载检查在断言后终止隔离进程，不验证正常原生图形关闭。

## 旧版与其他边界

旧版验证使用官方 [Create 6.0.6](https://cdn.modrinth.com/data/LNytGWDc/versions/tS7ygzAE/create-1.21.1-6.0.6.jar)。可传入：

```powershell
.\gradlew.bat --no-configuration-cache -I tests/powerfuljs/smoke.gradle '-PpowerfulMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' '-PpowerfulCreateJar=build/powerfuljs-analysis/create-1.21.1-6.0.6.jar' runClient
```

Create 6.0.6 的 `TestCommandMixin` 在当前开发映射下找不到旧 `TestCommand.runTest`。完整原 JAR 的首次尝试因此失败（`legacy-client.log`）；旧版测试任务生成隔离副本，仅移除该条无关的测试命令 Mixin，所有目标 class 字节码保持不变。该调整不进入发布补丁，也不修改下载文件。不能将该测试报告为旧版 Create 的全部功能通过。

完整整合包还记录了独立的 `PowerfulJSProbePlugin` 初始化错误：PowerfulJS 2.4.0 的自动补全扩展使用旧 `probejs.lang.*` API，ProbeJS 8.0.3 已改为新的文档 API。本次处理的是 Create 启动冲突，不迁移这套独立的开发工具扩展；上述运行环境不加载 ProbeJS，不能据此声称该扩展也兼容或完整整合包已完全无错误。

## 1.0.12：Farmer's Delight 炉灶迁移

新增 `-PpowerfulStove` 加入原始 Farmer's Delight 1.3.4。使用 1.0.11 基线，检查异常链中确切的 `@Shadow field INVENTORY_SLOT_COUNT`，其他失败不能冒充成功复现。

```powershell
$mods = '-PpowerfulMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods'
.\gradlew.bat --no-configuration-cache -I tests/powerfuljs/smoke.gradle $mods -PpowerfulMode=powerful -PpowerfulStove -PpowerfulBaseline '-PpowerfulBaselineJar=build/libs/zinzincfix-1.0.11.jar' runClient
.\gradlew.bat --no-configuration-cache -I tests/powerfuljs/smoke.gradle $mods -PpowerfulStove runClient
.\gradlew.bat --no-configuration-cache -I tests/powerfuljs/smoke.gradle $mods -PpowerfulStove -PpowerfulGameTests runGameTestServer

# 旧版完整原始 JAR，不修改 Mixin 元数据 / 字节码
.\gradlew.bat --no-configuration-cache -I tests/powerfuljs/smoke.gradle $mods -PpowerfulMode=powerful -PpowerfulStove '-PpowerfulStoveJar=build/intro-analysis/FarmersDelight-1.21.1-1.2.11a.jar' -PpowerfulGameTests runGameTestServer

# 只有 Farmer's Delight、只有 PowerfulJS、双方缺失，均检查客户端和服务端
.\gradlew.bat --no-configuration-cache -I tests/powerfuljs/smoke.gradle $mods -PpowerfulMode=absent -PpowerfulStove runClient runServer
.\gradlew.bat --no-configuration-cache -I tests/powerfuljs/smoke.gradle $mods -PpowerfulMode=powerful runClient runServer
.\gradlew.bat --no-configuration-cache -I tests/powerfuljs/smoke.gradle $mods -PpowerfulMode=absent runClient runServer
```

旧版下载：[Farmer's Delight 1.2.11a](https://cdn.modrinth.com/data/R2OftAxM/versions/rOESN0jP/FarmersDelight-1.21.1-1.2.11a.jar)。新版父类检测为 true，旧版为 false；两者都执行同一组真实炉灶功能测试。

炉灶 **29 项检查**：槽位数等于实际库存；读出的进度 / 总时长数组必须与原模组对象相同；空闲与运行状态；每个槽位的真实配方、缓存复读、物品变更和空槽；脚本进度写入后调用真实烹饪 tick，所有槽位实际加工完成；完成后缓存不残留旧配方。临时配方列表在 finally 中恢复。

新版三模组组合同时运行炉灶 29 项和注液器 38 项，两项 GameTest 均通过。旧炉灶测试不加载 Create，因此注液器用例直接返回，只有炉灶执行功能断言。可选模组检查确认兼容标志没有错误启用。测试日志在 `build/intro-analysis/stove-*.txt`、`optional-*.txt`；完整整合包黑屏的机制与客户端错误页检查见 [启动回归](../startup/README.md)。
