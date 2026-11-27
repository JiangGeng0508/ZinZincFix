# 启动前依赖同步与 Bootstrap 错误页回归

独立工具运行于 Java 21+，内置 NightConfig TOML 和 ASM；`CslStartupGuard` 单独编译为 Java 8，以兼容 Universal bootstrap 的原有 class 版本。工具 / 测试类不进入普通 ZinZincFix Mod JAR。

```powershell
.\gradlew.bat prelaunchJar
python -m unittest discover -s tests/prelaunch -p 'test_*.py' -v

$mods = '-PlaunchMods=E:\App\PCL\.minecraft\versions\Aeronautics\mods'
.\gradlew.bat --no-configuration-cache -I tests/prelaunch/smoke.gradle $mods -PlaunchError runClient
.\gradlew.bat --no-configuration-cache -I tests/prelaunch/smoke.gradle $mods runClient
```

单元 / 文件测试覆盖四种模组存在组合、inline / table / dotted TOML、注释与其他覆盖保留、备份原始字节、BOM、禁用后重新启用、重复执行、损坏配置和自定义覆盖拒绝，以及 PCL 安装器保留原备份命令、开启等待和重复安装。Windows 默认使用已安装的 JDK 21，可用 `PRELAUNCH_TEST_JAVA` 指定测试 Java。

运行文件测试前可将环境变量 `CSL_TEST_JAR` 指向 CustomSkinLoader Universal JAR，以验证关闭、开启、再次关闭保护的循环。测试使用临时副本，逐个检查其他归档条目的内容。Xaero 测试验证关闭同步时移除标准覆盖，并保留用户的自定义覆盖。

两个真实客户端测试使用原始世界地图 1.47.0、小地图 26.6.0、玩家位置 1.0.0 和 CustomSkinLoader Universal 15.1。仅在隔离实例中修补 Universal 早期服务，Common JAR 与其他资源字节保持原样。启动器服务从实际 `mods` 文件夹发现，因此 probe / bootstrap 副本放到隔离实例的物理 mods 目录；一般 Mod / Mixin 在依赖失败时会被排除，不能用它们观察此错误阶段。

服务层 probe 在原版渲染帧结束后观察真实页面，连续三帧后截图并退出自己的进程：

- 错误模式故意保留依赖不匹配，检查 `LoadingErrorScreen` 实际渲染，并显示玩家位置要求小地图 26.4.2、实际为 26.6.0 的原始错误；不会因皮肤接口缺类提前结束。
- 正常模式启用覆盖，检查标题页渲染；确认资源管理器仍实现原始 CustomSkinLoader `IFakeIResourceManager$V1` 接口，保证正常皮肤转换未被禁用。

2026-11-20：四项文件 / 安装测试及两种客户端模式均通过。截图位于 `build/launch-smoke/{error,healthy}/outcome.png`，日志为 `build/xaero-dependency-analysis/{unit,error-screen,healthy-screen}.log`。未载入用户世界。

实际安装改变 `config/fml.toml`、现有备份脚本的启动前调用和 PCL 命令参数，并为 CustomSkinLoader Universal 的 `TransformationService.transformers()` 增加错误状态判断。所有相关原文件先备份到 `zinzincfix-backups/prelaunch/`；此早期 bootstrap 补丁是必须在普通 Mod 加载之前生效的例外。嵌入 Common JAR 及其他 class 不被替换；非 NeoForge 和没有致命依赖错误的情况保留原路径。
