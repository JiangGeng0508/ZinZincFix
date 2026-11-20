# SodiumDynamicLights 注册时机回归

Minecraft 1.21.1 / NeoForge 21.1.265，原始 `sodiumdynamiclights-neoforge-1.0.10-1.21.1.jar`（元数据 1.0.9）、Sodium 0.8.13，可选 ModernFix 5.27.27，以及发布补丁。测试实例位于 `build/dynamic-smoke/`，不修改整合包、第三方 JAR 或用户资源包。

```powershell
$mods = '-PdynamicMods=E:\App\PCL\.minecraft\versions\Aeronautics\mods'
.\gradlew.bat --no-configuration-cache -I tests/dynamiclights/smoke.gradle $mods -PdynamicModernFix -PdynamicBaseline runClient
.\gradlew.bat --no-configuration-cache -I tests/dynamiclights/smoke.gradle $mods -PdynamicModernFix runClient
.\gradlew.bat --no-configuration-cache -I tests/dynamiclights/smoke.gradle $mods runClient
.\gradlew.bat --no-configuration-cache -I tests/dynamiclights/smoke.gradle $mods -PdynamicAbsent runClient
```

不裁剪或改写原始模组 class / Mixin 配置。观察用的测试 Mixin 记录初始化、实际监听器加入资源管理器、旧 `registerClient` 路径及原始 `ItemLightSources.load` 的次数和线程。带 ModernFix 的基线保留其原有安全转发及错误日志。

测试资源包为钻石添加亮度 11 的物品光源定义，并启用水下熄灭。基线确认在 worker 线程直接注册，首次重载没有执行物品光源加载，首次进入标题页时钻石亮度仍为 0。

修复版确认：

- 原始初始化在主线程执行一次，原始匿名监听器在首轮重载前注册一次，不经过晚期直接注册入口。
- 第一次加载实际执行原始 `ItemLightSources.load`，钻石亮度为 11，水下亮度为 0，默认实体光源处理器存在。
- 运行中把测试资源包的钻石亮度改为 4，调用真实 `Minecraft.reloadResourcePacks()`，验证原始加载方法再次执行、亮度更新为 4，初始化与注册没有重复。
- 移除 ModernFix 后同样通过上述行为检查，确保修复不依赖它的错误线程转发。
- 未安装 SodiumDynamicLights 时，发布 JAR 正常进入标题页。

日志为 `build/dynamiclights-analysis/{baseline-modernfix,patched-modernfix,patched-standalone,absent}.log`；实际 Mixin 变换后的 class 在对应实例的 `.mixin.out` 下。通过后只终止自己的临时测试进程，有 180 秒超时保护。

此测试验证注册时机、首次资源加载、重载和光源数据规则，没有载入真实世界，不验证完整整合包的 GPU 光照画面、所有实体 / 方块实体或其他模组主动调用 SodiumDynamicLights 注册 API 的行为。

2026-11-20：原始版本在 ModernFix 下复现错误线程提示及首次光源数据缺失；修复版有 / 无 ModernFix 均通过首次加载、重载、光源规则和初始化次数检查。缺少 SodiumDynamicLights 的客户端加载检查及构建也通过。
