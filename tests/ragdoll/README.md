# Ragdoll / EMF / TimeScaleLib 兼容验证

原始模组组合：Sable 2.0.6、Sable Ragdolls 0.8.1、Ragdoll Corpse 0.4.0、TimeScaleLib 1.3.0、EMF 3.3.12、ETF 7.2.7。资源包为 Fresh Animations 1.10.4 与 FA Player 1.1。测试在 `build/ragdoll-smoke/` 创建独立客户端配置、资源包副本与平坦测试世界，不使用玩家世界。

```powershell
$env:JAVA_HOME = 'C:/Program Files/Java/jdk-21'
$mods = '-PragdollMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods'
$packs = '-PragdollPacks=E:/App/PCL/.minecraft/versions/Aeronautics/resourcepacks'

# Fresh Animations：真实生物死亡、物理部件、模型重放、重载和玩家死亡
.\gradlew.bat --no-configuration-cache -I tests/ragdoll/smoke.gradle $mods $packs runClient

# 同一模组组合，不加载自定义动画资源包
.\gradlew.bat --no-configuration-cache -I tests/ragdoll/smoke.gradle $mods $packs -PragdollVanilla runClient

# 保留 build/libs/zinzincfix-1.0.17.jar，复现原始异常与无效会话
.\gradlew.bat --no-configuration-cache -I tests/ragdoll/smoke.gradle $mods $packs -PragdollBaseline runClient

# 目标模组全部缺失
.\gradlew.bat --no-configuration-cache -I tests/ragdoll/smoke.gradle $mods $packs -PragdollAbsent runClient
```

时间插值检查通过实际 ETF / EMF 上下文挂载玩家 ragdoll、生物 ragdoll 和普通箱子方块实体，调用合并后的 TimeScaleLib 包装器，验证原始 partial tick 值及调用参数；普通玩家与生物继续走实体分支。基线必须观察到确切的 `ClassCastException`。

模型检查使用实际资源加载后的僵尸、猪、鸡和村民模型，与直接构建的原版模型按部件名对照成年 / 幼年骨架与动画姿态。检查临时变体为 0、重叠会话顺序关闭后仍保留当前骨架、结束后原变体和部件状态恢复；空叶节点不输出占位肢体，旧空部件不调用玻璃绘制。

测试随后用真实服务器玩家伤害杀死四种生物，观察原模组的提取、网络同步、物理组装及重放渲染；实际资源重载后再检查渲染，最后杀死测试玩家并观察 Ragdoll Corpse 的玩家尸体渲染。截图为测试客户端目录下的 `mobs.png`、`mobs-reloaded.png` 和 `player-death.png`。

客户端在断言完成后终止隔离进程，未验证正常图形退出。测试只加载上述目标模组及内嵌依赖，不将其他整合包渲染扩展计入覆盖范围。

## 验证记录

| 场景 | 结果 |
| --- | --- |
| Fresh Animations / FA Player | 3,579 项检查通过；3,106 次生物部件渲染、36 次玩家尸体部件渲染；重载后仍正常 |
| 同一模组组合，无动画资源包 | 3,301 项检查通过；3,162 次生物部件渲染、36 次玩家尸体部件渲染；重载后仍正常 |
| 1.0.17 基线 | 复现方块实体 `ClassCastException`、无效 EMF 骨架会话、空叶节点和玻璃占位绘制 |
| 目标模组全部缺失 | 当前补丁正常到达主菜单，兼容会话标志未启用 |

检查数含逐帧渲染断言，随帧率和运行时长变化。日志为 `build/ragdoll-analysis/{fresh,vanilla,baseline,absent}-client.log`；Fresh 环境的三张截图已检查。

2026-11-24 / 1.1.2：1.1.1 对照版复现独立眼白 / 瞳孔网格丢失（僵尸 4、猪 4、鸡 2、村民 4 个面）。补丁版的 14 个面全部保留，位置及 UV 与原 Fresh 模型一致；原版骨架、碰撞尺寸和幼体变换仍逐项匹配。最终轮次通过 5,149 项检查，实际死亡、物理化、重放、资源重载和玩家尸体渲染通过，截图已检查。新增对照参数为 `-PragdollEyesBaseline`，日志为 `eyes-{baseline,final}-client.log`。

补查马的复合头部：眼部绑定到实际头部子节点，沿用原碰撞骨架。包括马在内的五种模型共 18 个眼部面全部保留，位置 / UV、成年 / 幼体及重叠会话验证通过；这一轮完整回归通过 5,179 项检查，日志为 `eyes-composite-client.log`。无动画资源包的实际死亡 / 渲染回归通过 4,906 项检查，日志为 `eyes-vanilla-client.log`。
