# 首次启动资源恢复失败回归

Java 21 / Minecraft 1.21.1 / NeoForge 21.1.265，使用打包后的补丁。隔离实例位于 `build/startup-smoke/`，不会修改整合包。

测试模组在真实 `RegisterEvent` 中抛出故障；在原版着色器加载完成后模拟缺失模组着色器，第一次和恢复重载各失败一次。选中一个空资源包以触发真实的资源包回退流程，不直接调用待测补丁。每次启动重置测试实例的资源包选项。

```powershell
# 1.0.11 基线必须保存在 build/libs 中
.\gradlew.bat --no-configuration-cache -I tests/startup/smoke.gradle -PstartupBaseline runClient
.\gradlew.bat --no-configuration-cache -I tests/startup/smoke.gradle runClient

# 带真实开场动画代码的基线 / 修复 / 健康启动
$intro = '-PstartupIntro=E:/App/PCL/.minecraft/versions/Aeronautics/mods/reimagined-intro-neoforge-1.21.1-3.0.0.jar'
.\gradlew.bat --no-configuration-cache -I tests/startup/smoke.gradle $intro -PstartupBaseline runClient
.\gradlew.bat --no-configuration-cache -I tests/startup/smoke.gradle $intro runClient
.\gradlew.bat --no-configuration-cache -I tests/startup/smoke.gradle $intro -PstartupHealthy runClient

# 只有注册失败、资源仍可加载的普通错误路径
.\gradlew.bat --no-configuration-cache -I tests/startup/smoke.gradle -PstartupNormalFailure runClient
```

基线必须观察到两次着色器失败、连续 30 帧无覆盖层且 `gameLoadFinished=false`、没有错误页。此时屏幕对象为 TitleScreen 或 IntroScreen，但实际帧缓冲停在加载界面。隔离环境保留红色背景；整合包的黑色背景不是断言前提。

修复后必须观察到真实 `LoadingErrorScreen.render()` 至少完成三次，原始注册异常仍在加载器中，启动标记允许绘制，动画没有抢走错误页。不是仅检查 screen 对象存在。成功时写出 `outcome.png`，已人工查看基线和修复截图。健康启动等待动画自然完成并稳定到标题页，不通过跳过动画来通过测试。

Reimagined Intro 3.0.0 的 class 字节码为 Java 21，但 Mixin 元数据写着 `JAVA_25`。测试只在临时 JAR 副本中将该元数据改为 `JAVA_21`；全部 class 与资产保持原样。带 Intro 时不启用 `mixin.debug.countInjections`，因为其可选的不同 Logo 方法签名注入设置了 `require=0`、未设置 `expect=0`，强制计数会把正常的可选注入当成失败。发布补丁不修改上述元数据或注入配置。

测试进程在通过断言后退出，有 180 秒超时保护。日志保存在 `build/intro-analysis/startup-*.txt`。这验证已确认的“模组致命错误 + 资源重试失败”路径；不保证处理 GPU 驱动故障、线程死锁或所有模组直接渲染注入。未运行完整 Aeronautics 整合包。
