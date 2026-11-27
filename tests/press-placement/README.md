# 液压机和方块放置验证

Minecraft 1.21.1，NeoForge 21.1.265，Create 6.0.10，DnDesires 2.3a-BETA，Create Better FPS 1.1.5，Create: Food 3.1.0，JEI 19.76.1.481。

## 独立 JEI 客户端

用 JDK 21 构建补丁与测试模组。`pressMods` 指向含 JEI JAR 的目录。

```powershell
.\gradlew.bat --no-configuration-cache -I tests/press-placement/smoke.gradle `
  '-PpressMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' build pressPlacementProbeJar
```

在独立的 NeoForge 测试实例中放入上列模组、Sodium、mezz_config 0.7.1、构建生成的 ZinZincFix 和 `build/press-placement/press-placement-probe.jar`，以 JVM 参数 `-DpressPlacementSmoke=true` 启动。探针新建平坦世界，通过 JEI 的 `showRecipes` 逐条打开液压机配方，并核对屏幕可见配方及其 `HydraulicCategory.draw` 返回的实际配方对象。成功后控制台输出 `PRESS PLACEMENT PASS`，客户端保存世界并退出。

放置测试使用服务端玩家的 `gameMode.useItemOn`。每次点击后分别检查底块、上方方块和手中数量，另外检查工作台配方实际合成的物品。

## 2026-11-27 结果

| 测试环境 | 液压机 | 放置及食物交互 |
| --- | --- | --- |
| Aeronautics，T204 副本，1.1.10，EMI 1.1.24 桥接 JEI，Sodium 0.8.14-beta.2 | 11 页中 10 页抛出 `NoSuchMethodError`，免加热的圆石页正常 | 石头、磨制黑石、橡木木板分别变成对应压力板，圆石叠放正常 |
| 同一整合包副本，1.1.11 | 11 页全部打开，绘制错误为 0 | 14 种建材叠放、创造副手、蓝色染料点击白色羊毛、工作台压力板和甜浆果加工奶油蛋糕通过 |
| 独立 JEI，1.1.11，分别使用 Sodium 0.8.13 和 0.8.14-beta.2 | 两次运行各有 11 页完成实际绘制 | 两次运行均通过同组放置及加工检查 |

整合包复现时对世界写入调用栈采样，压力板替换来自 `BlockFoodConversion.tryTransform`。液压机日志中的调用链依次经过 `JemiWidget`、`HydraulicCategory`、`AnimatedBlazeBurner` 和 `SodiumByteBuffer.flush`。在该实例中静态检查还发现 Iceberg 1.3.2 和 TaCZ 内嵌的 Simple Bedrock Model 也有对旧顶点写入方法的引用；本次运行没有对这两个模组的专用渲染场景作验证。
