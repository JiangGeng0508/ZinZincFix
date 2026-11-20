# KubeJS Create 配方兼容验证

目标组合：Create 6.0.10、KubeJS Create 2101.3.1-build.18、KubeJS 2101.7.2-build.381、Rhino 2101.2.8-build.91。原始 JAR 从指定目录读取，所有脚本、配置、临时世界和日志位于 `build/create-recipes-smoke/`，不使用玩家世界。

```powershell
$env:JAVA_HOME = 'C:/Program Files/Java/jdk-21'
.\gradlew.bat --no-configuration-cache -I tests/create-recipes/smoke.gradle '-PrecipeMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' runServer

# 保留 build/libs/zinzincfix-1.0.16.jar，复现原始组件的确切错误
.\gradlew.bat --no-configuration-cache -I tests/create-recipes/smoke.gradle '-PrecipeMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' -PrecipeBaseline runServer
```

测试运行真实 NeoForge 专用服务器及 KubeJS 配方加载，修改原生 `create:sequenced_assembly/sturdy_sheet` 的输入以强制重新写回嵌套配方，检查注液步骤仍使用 500 mB 熔岩。额外脚本创建旧流体标签、旧 fluid_stack / item 产物、新格式和 `Fluid.of` 配方，检查实际注册的配方存在，匹配正确流体且仍要求足够数量。

直接使用补丁后的 KubeJS 组件 codec 验证新旧流体、标签、组件和产物的读取 / 写回，检查流体量、匹配行为、物品数和概率，未知类型仍须报错。正常启动和随后的一次实际资源重载各执行完整检查；服务器正常保存并退出。基线只有观察到确切的 `minecraft:fluid_tag` 未注册错误才通过。

此处只加载上述目标模组和 Create 内嵌依赖，不将其他整合包配方或游戏内整条产线加工计入验证。

2026-11-20 验证：1.0.16 基线复现 `minecraft:fluid_tag` 未注册和旧产物对象缺少 `id` 的错误；1.0.17 首次加载及资源重载共 **86 项检查通过**，各新增 4 条、修改 1 条配方，失败配方为 0，未出现配方解析回退。日志为 `build/recipe-smoke-baseline.log` 和 `build/recipe-smoke-patched.log`。
