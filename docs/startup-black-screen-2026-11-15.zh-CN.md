# Aeronautics 启动黑屏排查

输入：`E:/App/PCL/.minecraft/versions/Aeronautics/logs/latest.log`，2026-11-15 21:34–21:35，已安装 ZinZincFix 1.0.11。

## 故障链

1. 21:34:14：1.0.11 的 PowerfulJS 注液器接口修复已执行。
2. 随后 PowerfulJS 2.4.0 的 `farmers_delight.StoveMixin` 应用失败：`@Shadow field INVENTORY_SLOT_COUNT was not located`。Farmer's Delight 1.3.4 的炉灶状态迁移到了父类；不仅槽位常量，库存、两组进度和配方查询字段都不再位于原类。
3. 21:34:51：注册阶段报告 11 个错误，包含多处未绑定注册值。不能把所有后续未绑定值都认定为独立根因；炉灶 Mixin 是本次确认并复现的首个阻断点。
4. 模组资源包没有正常加入。资源加载 / 恢复阶段出现 WATUT `particle.json`、EnhancedVisuals `position_tex_col_smooth.json` 等错误；不能据此认定这些文件从原 JAR 中丢失。
5. 21:35:07：Reimagined Intro 仍启动，音频资源不可用，之后没有“动画完成”日志。无新崩溃报告不代表模组加载成功。

## 为什么没有错误界面

Minecraft 正常在资源加载成功后调用 `onResourceLoadFinished()`：先设置 `gameLoadFinished=true`，再经 `buildInitialScreens()` 调用 NeoForge `ClientModLoader.completeModLoading()`。即使模组加载失败，后者也能生成崩溃报告并打开 LoadingErrorScreen。

资源恢复再次失败时，原版改走 `abortResourcePackRecovery()`：清掉覆盖层，打开 TitleScreen，未完成上述步骤。`GameRenderer.render()` 只在存在覆盖层，或 `gameLoadFinished=true` 时绘制界面。因此屏幕对象虽然已创建，却永远不显示；帧缓冲停留在最后画面，整合包表现为黑屏。

Reimagined Intro 将标题页替换为 IntroScreen，并清除覆盖层；它的播放进度来自时钟 / render，不依赖被 ZinZincFix 保护的游戏事件总线。图片直接从 JAR 读取，不能把全部动画停滞归因于资源包缺失。阻断点是 Minecraft 的渲染开关。

用 1.0.11 在隔离客户端复现注册失败和两次着色器加载失败：普通和 Intro 两种情况都出现无覆盖层、启动标记为 false、连续 30 帧不显示错误页。补丁后两种情况均能实际渲染错误页，并显示原始异常。

## 1.0.12 的修复

- 仅当首次启动未完成且 ModLoader 已有致命错误，接管资源恢复失败回退。设置与正常错误界面相同的渲染开关，调用 NeoForge 原有 `completeModLoading` 错误处理。没有重新开启失败后的事件总线，也没有添加通用超时或吞掉原始异常。
- PowerfulJS 旧炉灶字段读取改为父类 accessor。库存 / 进度 / 配方查询共享原始状态，槽位数来自实际库存。继续保留 StoveMixin 的行为和目标类，不向其他炉灶类型添加 PowerfulJS 接口。
- 通过发现阶段读取 StoveBlockEntity 的父类判断 API，不在 Mixin 准备时加载第三方类；缺少任一模组或使用旧父类结构时不启用。

## 验证与限制

真实 Farmer's Delight 1.3.4 / PowerfulJS 2.4.0 / Create 6.0.10 组合完成注册，专用 GameTest 服务器通过炉灶 29 项与注液器 38 项检查。炉灶测试把脚本进度设为完成前一刻，再调用真实烹饪 tick，验证物品确实加工完成。

启动测试方法、截图和 Intro 测试夹具说明见 [启动回归](../tests/startup/README.md)；旧版与可选组合见 [PowerfulJS 回归](../tests/powerfuljs/README.md)。修复针对已确认的兼容冲突及错误显示路径；没有运行完整 Aeronautics 客户端，也没有宣称日志中的其他兼容问题全部消失。PowerfulJS / ProbeJS 自动补全 API 问题仍是独立范围。
