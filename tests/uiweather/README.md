# 暂停菜单、物理遮雨与退出截图测试

JDK 21 / Minecraft 1.21.1 / NeoForge 21.1.265 的隔离客户端，测试发布 JAR。使用整合包中的 Replay 0.3、Spatial GUI 1.12.0-hotfix、Sable 2.0.6、Sable Cool Rain 1.0.1、CoolRain 1.0.2、EnhancedVisuals 1.8.34、Seamless Loading Screen 2.2.1、Last World Panorama 1.0.0 及必要前置。

1.1.7 额外检查收到的聊天记录、显示行和发送历史，通过真实客户端命令分发器执行两种清聊天指令；新增 Panorama 像素内容、主目标恢复及可控绘制失败检查。Iris / Sodium / 光影的运行方式和范围见 [全景截图验证](../panorama/README.md)。使用 `-PcompatPatchJar=<保留的发布 JAR>` 可指定对照版；`-PcompatBaseline` 跳过新指令检查。

```powershell
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/uiweather/smoke.gradle '-PcompatMods=E:\App\PCL\.minecraft\versions\Aeronautics\mods' `
  -PcompatMode=ui runClient
```

`compatMode` 可选 `ui`、`rain`、`exit`、`absent`、`visuals`。添加 `-PcompatBaseline` 移除补丁进行对照。每次运行创建独立的 `build/uiweather-smoke/<mode>/<baseline|patched>/<timestamp>` 游戏目录，不操作用户存档。

- **菜单**：真实单人录制、Spatial GUI 暂停菜单捕获。检查录制按钮处于原生菜单控件中，绘制仅发生在 Spatial GUI 捕获层；鼠标分派、原生状态与标签、停止后的禁用、重新开始、退出按钮的位置及宽度变化、菜单重新初始化、minimal mode 原生警告弹窗。未修复版复现原生菜单中没有这两个按钮；保留前后截图。
- **雨水**：在真实客户端 Sable 容器分配子世界及其原生 plot/chunk，加载屋顶状态，使用真实 Sable 雨水高度方法与真实 EnhancedVisuals RainHandler。检查石质屋顶、旋转 25 度、移动 20 格、移走屋顶、火把与流体规则、原版屋顶和晴天；统计新增的原生雨滴对象并验证遮雨时计时器重置。未修复版在四种物理遮雨状态仍新增雨滴。该测试直接提供客户端子世界状态以固定几何，不测试服务器物理模拟、音频或视觉淡出观感。
- **退出**：单人世界使用原生退出按钮，实际 Seamless 截图任务和 Panorama 六面拍摄。恢复 F3 后让截图帧启用实际 GPU 计时器，未修复版复现报告的 `Current profile not ended`；补丁版返回标题界面、退出回调恰好一次、尺寸恢复、Seamless 截图可读取，六张 1024×1024 全景图完整保存。
- **缺席**：没有 Replay、Sable、Seamless 时仍可到达标题界面；`visuals` 单独加载 EnhancedVisuals / CreativeCore 并实例化 RainHandler，验证雨水补丁不引入 Sable 或 Replay 的强制依赖。

开发客户端会重新编译原版 `LevelLoadingScreen`，其合成 lambda 的名称及捕获参数顺序与 Seamless 原 JAR 的选择器不同。`prepare_seamless.py` 只在 `build/` 中生成测试副本，修改该加载进度配色注入的唯一方法选择器；截图、退出、渲染回调和其余所有 JAR 条目保持原字节。对照版与补丁版使用同一适配副本。这个适配不会放入正式补丁或修改整合包模组。

验证结果见 [更新记录](../../CHANGELOG.md)。未在完整整合包中复测。
