# Last World Panorama / Iris 截图与清聊天指令验证

Minecraft 1.21.1 / NeoForge 21.1.265，使用原始 Last World Panorama 1.0.0、Seamless Loading Screen 2.2.1、Iris 1.8.14-beta.1、Sodium 0.8.13、YACL 3.8.2。测试在 `build/uiweather-smoke/` 创建独立平坦世界和配置，未修改玩家存档、模组或光影设置。

Iris 的无光影管线在世界清屏后重新绑定主目标，导致 Panorama 的 1024×1024 临时目标只有雾色。旧版测试应看到六面仅一个采样颜色，补丁检查四个水平方向包含多种场景颜色；上、下方向内容及六面近景也人工查看。退出仍走真实暂停菜单、Seamless 截图和 Panorama 保存，保留 GPU 计时器开启场景。

```powershell
$mods = '-PcompatMods=build/panorama-analysis/mods'
# 此目录需要 tests/uiweather/README.md 中的原始目标模组和前置。
# 开启的模组可直接从整合包路径读取；禁用的 Spatial GUI 仅在测试副本中用作编译依赖。

# Iris，无光影
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/uiweather/smoke.gradle -I tests/panorama/smoke.gradle $mods -PcompatMode=exit -PpanoramaIris runClient

# Iris，开启已有光影包；测试复制该包到独立客户端
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/uiweather/smoke.gradle -I tests/panorama/smoke.gradle $mods -PcompatMode=exit -PpanoramaIris `
  '-PpanoramaShader=E:/App/PCL/.minecraft/versions/Aeronautics/shaderpacks/MakeUp-UltraFast-9.5a.zip' runClient

# 原版渲染；添加 -PpanoramaSodium 则只加载 Sodium
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/uiweather/smoke.gradle -I tests/panorama/smoke.gradle $mods -PcompatMode=exit runClient

# 旧 1.1.5 保留 Seamless 退出修复，用于复现 Iris 纯雾色截图
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/uiweather/smoke.gradle -I tests/panorama/smoke.gradle $mods -PcompatMode=exit -PpanoramaIris `
  -PcompatBaseline -PpanoramaMissingExpected '-PcompatPatchJar=build/libs/zinzincfix-1.1.5.jar' runClient

# 可选模组缺席加载
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/uiweather/smoke.gradle $mods -PcompatMode=absent runClient
```

Sodium 的 DevLaunch 适配使用其原始内嵌模组，加一个只含 bootstrap 类的 LIBRARY JAR，处理开发环境的入口差异；原模组字节未改写。Seamless 使用既有测试适配器处理开发环境中的模组枚举，不进入正式产物。

补丁模式先在一次真正的 Panorama 绘制完成后注入异常，检查主目标身份、窗口尺寸、相机当前及前一帧角度、视口和帧缓冲绑定恢复；随后真实退出再次成功拍摄六面，证明异常不影响后续操作。测试异常仅存在于隔离客户端。

清聊天检查通过 NeoForge 真实客户端命令分发器执行 `/clearchat` 和 `/zinzincfix clearchat`：检查注册与补全、无管理员权限可用、收到的消息和显示行清空、发送历史保留、执行不新增提示、随后仍能收到消息。测试暂存并恢复聊天状态。

本测试不覆盖完整 Aeronautics 整合包、所有光影包或 Sable 物理世界。正式补丁不修改脑损伤效果。

## 2026-11-25 验证结果

| 场景 | 结果 |
| --- | --- |
| 1.1.5 + Iris，无光影 | 19 项对照通过，六面均只有一种颜色，复现纯雾色 |
| 当前补丁，原版渲染 | 36 项通过，六面包含天空与地形，近景已查看 |
| 当前补丁，仅 Sodium | 38 项通过，六面包含场景，额外通过无管理员权限的指令检查 |
| 当前补丁，Iris 无光影 | 30 项通过，六面有 57～365 种采样颜色 |
| 当前补丁，Iris + MakeUp 9.5a | 36 项通过，六面有 882～3,098 种采样颜色，近景已查看 |
| 可选模组全部缺席 | 3 项通过，正常到达标题界面，无强制模组依赖 |

原版、仅 Sodium、Iris 开启光影的轮次均包含绘制后注入异常、恢复状态后再次正常退出。每种正常轮次执行两种清聊天指令，共 11 项指令检查；Sodium 轮次再补充两项无管理员权限检查。日志为 `build/panorama-{baseline-iris,patched-vanilla,patched-sodium,patched-iris,patched-shader,absent}.log`。数值只用于固定场景的内容验证，不是帧率或性能指标。
