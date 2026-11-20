# Xaero 中键自动平移回归

Minecraft 1.21.1 / NeoForge 21.1.265，原始 XaeroPlus 2.37.2、世界地图 1.47.0、小地图 26.6.0 JAR，以及打包后的 ZinZincFix。每个模式使用 `build/xaero-smoke/<mode>` 下的独立实例。

```powershell
$mods = '-PxaeroMods=E:\App\PCL\.minecraft\versions\Aeronautics\mods'
.\gradlew.bat --no-configuration-cache -I tests/xaero/smoke.gradle $mods -PxaeroMode=baseline runClient
.\gradlew.bat --no-configuration-cache -I tests/xaero/smoke.gradle $mods runClient
.\gradlew.bat --no-configuration-cache -I tests/xaero/smoke.gradle $mods -PxaeroMode=maponly runClient
.\gradlew.bat --no-configuration-cache -I tests/xaero/smoke.gradle $mods -PxaeroMode=absent runClient
```

加载第三方完整 JAR，不裁剪 class 或 Mixin 配置。原始 XaeroPlus JAR 将 Minecraft 依赖声明为 `[1.21,1.21.1)`；测试只在自己的 `config/fml.toml` 中用依赖覆盖解除这个约束，保留加载顺序。小地图和世界地图内嵌的相同 XaeroLib 由 NeoForge 正常选择，编译期另解压内嵌库。整合包及第三方 JAR 不被修改。

进入标题页后主动加载真实 `GuiMap`，确保其原始 Mixin 和打包后 Coremod 实际应用：

- `baseline` 不加载补丁，确认原始两个自动平移回调都存在；在真实 `GuiMap` 对象上设置按下位置偏移，保持当前鼠标位置不变，连续调用原始每帧回调，验证相机持续移动。
- `patched` 确认两个自动平移回调没有合并到目标类，同时绘图点击、Esc / Enter 释放处理、其他 UI 初始化注入及原版鼠标按下 / 松开 / 渲染方法均保留。
- `maponly` 检查没有 XaeroPlus 时原版地图能正常加载，原版输入及渲染入口仍存在。
- `absent` 检查没有任何 Xaero 模组时，发布补丁可以正常进入标题页。

日志保存为 `build/xaero-analysis/{baseline,patched,maponly,absent}.log`，实际变换后 class 在对应实例的 `.mixin.out` 下。测试进程通过后只终止自己，有 180 秒超时保护。

测试没有载入真实世界，不覆盖地图生成、完整整合包的鼠标事件组合、Vivecraft 或实际绘图操作。补丁恢复当前版本 Xaero 原本的左键按住拖拽，没有新增中键直接拖拽，也不重写原版松开后的动画。

2026-11-20：`baseline` 复现持续移动；`patched`、`maponly`、`absent` 的原始 JAR 客户端加载检查均通过，构建成功。
