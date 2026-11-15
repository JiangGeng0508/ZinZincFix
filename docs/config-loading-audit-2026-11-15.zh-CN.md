# 配置连锁崩溃排查与 1.0.10 修复（2026-11-15）

后续更新：本报告记录 1.0.10 的调查状态。报告中的 PowerfulJS / Create 注液器启动错误已在 1.0.11 通过实际 API 适配解决，见 [后续验证](../tests/powerfuljs/README.md)。

## 结论

这几次的 `Cannot get config value before config is loaded.` 是模组启动失败后的第二次异常。更新 / 新增模组容易引入缺少依赖、Mixin 不匹配等原始错误，随后不同客户端回调先后读取未加载配置，造成“修完一个又出现一个”的现象。已有局部补丁无法覆盖不断变化的事件订阅者。

1.0.10 在客户端游戏事件总线加入统一的加载失败保护，并补齐 Particular 绕过事件总线的直接声音路径。它保留原始加载错误，不会让不兼容的模组组合变成可用组合，也不通过默认值掩盖未完成的初始化。

## 本次证据

来源：`E:/App/PCL/.minecraft/versions/Aeronautics/`，Minecraft 1.21.1、NeoForge 21.1.265、FML 4.0.45。实例安装的是 ZinZincFix 1.0.8；本次代码以仓库 1.0.9 为基础，生成 1.0.10。

| 崩溃报告时间 | 直接触发位置 | 路径 |
| --- | --- | --- |
| 16:00:19 | Screenshot Viewer 1.3.4 `ScreenshotViewer.onScreenPostInit:102` | `Screen.init` → 游戏事件总线 → 配置读取 |
| 16:01:38 | RMH 1.1.2 `ModClientForgeEvents.onClientTick:37` | `ClientTickEvent.Pre` → 游戏事件总线 → 配置读取 |
| 16:03:04、16:05:42 | Particular 1.6.1 `ScreenShake.onSound:31` | 菜单音乐 → `SoundEngine.play` → Particular Mixin → 配置读取 |

最新 `logs/latest.log` 的原始失败发生在 **16:05:15**：Create 构造时，`powerfuljs.mixins.json:create.SpoutMixin` 预处理失败；PowerfulJS 2.4.0 引用了缺失的 `com.simibubi.create.foundation.fluid.FluidIngredient`。16:05:17 加载器报告 `Mod Construction, 1 errors found`。Particular 的配置崩溃发生在 16:05:42。

实际安装的 Create JAR 含 `FluidIngredientOld.class`，不含 `FluidIngredient.class`。这说明当前安装字节码与 PowerfulJS 的引用不匹配；不能仅凭文件名推断标准发行版也存在同一问题，更不能把引用盲目替换成 `Old`，因为方法签名及语义尚未验证。需要匹配该整合包 Create 构建的 PowerfulJS / 相关兼容版本。本次没有修改第三方 JAR、禁用模组、配置或存档。

15:59:10 的较早 FML 报告另有 GrandTeleport 非法版本号和 Xaero 精确版本依赖错误，它们也不是配置文件内容错误，应按原始加载报告分别处理。

NeoForge `CommonModLoader.begin()` 的顺序是：模组构造 → 注册初始化 → CLIENT / COMMON 配置加载。前两步失败会直接跳过配置加载。`ModConfigSpec.ConfigValue.getRaw()` 此时抛错是正确行为，删除 TOML 或把某开关改为 false 不会恢复中断的生命周期。

## 共同入口为什么仍在运行

NeoForge 以 `BusBuilder.startShutdown()` 创建 `EVENT_BUS`，正常只在 `ClientModLoader.completeModLoading()` 的成功分支启动它。失败分支返回加载错误界面，不启动总线。

实际 Placebo 9.9.4 的构造函数字节码在调用 `PlaceboConfig.load()` 前执行了 `NeoForge.EVENT_BUS.start()`。因此失败后总线可能仍在调用模组监听器。不能简单删除此调用：Placebo 等模组有在加载期间派发自定义事件的用途，应保留健康加载时的这些事件。

Particular 的声音注入不经过这个总线。其 `onSound()` 先读取 `screenShake`，再检查是否为相对声音，菜单音乐因此也会访问未加载的 COMMON 配置。仅关闭事件派发不足以修复本次全部堆栈。

## 实现

- `NeoForgeMixin` 在客户端的 `NeoForge.EVENT_BUS` 静态构造时包装总线，早于任何模组构造函数，避免依赖 ZinZincFix 构造顺序。
- `LoadingGuardEventBus` 在派发前检查 `ModLoader.hasErrors()`。一旦失败便锁定失败状态，直接返回原始事件，不修改其取消标记或声音内容。两个 `post` 重载都受保护；`start()` 只转发到底层，不能解除失败状态。
- 健康状态下，注册 / 注销、优先级、取消事件、早期自定义事件和异常均沿用原总线。没有 catch 监听器异常，也没有干预配置系统。
- `ClientModLoaderMixin` 只在 NeoForge 成功分支原本启动总线的位置记录加载成功。此后事件走快速路径，不再反复扫描加载问题列表。警告不是致命错误。
- 游戏总线的包装仅在客户端应用；模组生命周期总线、独立总线和专用服务端保持原行为。
- Particular 存在时，`ScreenShakeMixin` 在 `onSound/update` 入口检查其真实 COMMON spec。未就绪则清除残留抖动及镜头偏移，配置加载后执行完整原方法。没有取消原版声音播放。

原有 Wakes、TaCZ、AppleSkin 等局部保护继续保留：它们还覆盖配置暂未加载、直接调用和卸载再挂载等情况，不能用“全局加载成功”替代各自配置的可用性判断。

## 验证

使用 Java 21 与本次发布 JAR，在仓库 `build/config-smoke/` 隔离运行。测试程序不读取整合包配置，不进入玩家世界。

- 531 项正常检查通过：包含原有目标模组、Particular 原始字节码对照，以及事件总线注册 / 注销、优先级、取消、分阶段派发、异常传播。
- 构造失败和注册失败均到达真实 `LoadingErrorScreen`。总线在失败前已提前启动，失败后连续五轮 `start` / tick / screen / sound / custom 事件不再调用监听器；独立总线仍派发。
- 失败后还直接调用 Particular，以及通过真实 `SoundManager.play()` 播放菜单音乐，覆盖绕过游戏事件总线的路径。原始未修改的 Particular 方法仍能复现配置异常，确认没有全局替换配置读取。
- 完成正常客户端资源加载和生命周期，并主动添加一条警告；成功分支释放保护，事件继续派发。
- 缺少可选模组时检查客户端 / 专用服务端加载，以及仅客户端包装游戏总线。

命令、Curios 的开发映射适配、日志和退出方式见 [配置生命周期测试](../tests/configload/README.md)。测试以无存档进程终止结束，不验证正常原生关闭或完整整合包世界内交互。本次没有重新进行全量模组扫描。

## 能保证和不能保证的范围

对这次观察到的“原始加载失败 → 游戏事件回调 → 未加载配置”链路，保护不依赖触发模组列表，新增同类事件订阅者也会被阻止。Particular 的直接声音 / 镜头路径另有配置检查。

这不能保证任意第三方代码永远不会提前读取配置：构造函数、静态初始化、独立线程或其他直接 Mixin 路径可能在加载器尚未记录错误前执行。若配置错误本身就是第一处启动失败，应修复该模组初始化时序。也不应把 SERVER 配置提前加载成默认值来伪装成功。

当前 PowerfulJS / Create 的原始兼容错误仍须处理。修复的效果是阻止后续配置异常覆盖它，让真正需要处理的启动问题稳定可见。
