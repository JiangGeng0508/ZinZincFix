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

模型检查使用实际资源加载后的僵尸、猪、羊、鸡和村民模型，与直接构建的原版模型按部件名对照成年 / 幼年骨架与动画姿态。检查临时变体为 0、重叠会话顺序关闭后仍保留当前骨架、结束后原变体和部件状态恢复；空叶节点不输出占位肢体，旧空部件不调用玻璃绘制。

测试随后用真实服务器玩家伤害杀死五种生物，观察原模组的提取、网络同步、物理组装及重放渲染；实际资源重载后再检查渲染，最后杀死测试玩家并观察 Ragdoll Corpse 的玩家尸体渲染。截图为测试客户端目录下的 `mobs.png`、`mobs-reloaded.png` 和 `player-death.png`。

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

## 1.1.4：猪、羊的眼部可见性补查

此前的网格数、UV 和旧模型空间坐标检查未能证明眼睛在最终画面中可见。Fresh 的猪 / 羊 `head2` 位于身体下，默认继承 90° 旋转；1.1.3 的眼部虽然进入提取网格，但仍横向摆放并远离原版头部。新的绑定使用自定义头部局部坐标，抵消这条父级变换链，并按主头部方块映射位置。

新增 `-PragdollEyeProbe` 检查猪、羊眼白和瞳孔的原 UV、朝向、位于头部正面之外且处于脸部轮廓内、关闭会话后活体模型恢复。随后通过真正的 `MobRagdollPartBlockEntityRenderer.renderReplay` 绘制头部到 256×256 帧缓冲，保留羊毛层；对照绘制仅取消眼部 `EyeCube.compile`，比较最终像素。包含成年 / 幼年猪、未剪毛 / 剪毛羊六种场景，并保存近景及隐藏眼部的对照 PNG。

```powershell
# 当前补丁：78 项眼部几何与最终画面检查
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/ragdoll/smoke.gradle $mods $packs -PragdollEyeProbe runClient

# 保留旧 1.1.3 JAR，要求六种场景都没有可见眼部像素
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/ragdoll/smoke.gradle $mods $packs -PragdollEyeProbe `
  '-PragdollPatchJar=build/libs/zinzincfix-1.1.3.jar' -PragdollEyeMissingExpected runClient
```

眼部近景在独立的 `build/ragdoll-smoke/eyes/<timestamp>/` 目录生成。1.1.3 六种场景新增眼部可见像素均为 0；补丁版分别为猪成年 676、猪幼年 1,764、羊成年（未剪毛 / 剪毛）702、羊幼年（未剪毛 / 剪毛）1,806，78 项检查通过，PNG 已查看。计数仅用于同一渲染配置的可见性对照，不是性能指标。

完整回归扩展为僵尸、猪、羊、鸡、村民的真实死亡、物理组装、模型重放及资源重载，同时保留马的复合头部与幼体骨架检查。测试限制仍是上述模组组合，完整整合包需要复测。

测试在生物死亡事件后，将本隔离世界的生物尸体保留时间延长到 12,000 tick，避免原生 5 秒清理先于资源重载完成。测试使用原生身份 / 生命周期接口，不更改正式补丁的尸体寿命或物理行为。

最终完整回归：Fresh Animations 3,627 项、无动画资源包 4,538 项检查通过，五种生物真实死亡、物理组装及资源重载后重放正常；玩家尸体渲染通过，目标模组缺席加载通过。日志分别为 `build/ragdoll-eyes-full-fresh.log`、`build/ragdoll-eyes-vanilla.log`、`build/ragdoll-eyes-absent.log`，眼部对照日志为 `build/ragdoll-eye-pixels-{baseline,final}.log`。

## 1.1.5：独立嘴部

`-PragdollMouthProbe` 验证羊和村民的单独 `mouth` 平面进入头部，保留 UV、朝外法线和活体状态恢复，再使用真正的 Ragdoll 头部渲染器对照关闭 / 保留嘴部的像素。包含成年 / 幼年羊（未剪毛、剪毛）和村民六种场景；同一轮继续运行 78 项眼部检查。独立的嘴部抑制不会关闭眼部。

```powershell
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/ragdoll/smoke.gradle $mods $packs -PragdollMouthProbe runClient

# 旧 1.1.4 对照：嘴部像素应为 0，眼部仍然可见
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/ragdoll/smoke.gradle $mods $packs -PragdollMouthProbe -PragdollMouthMissingExpected `
  '-PragdollPatchJar=build/libs/zinzincfix-1.1.4.jar' runClient
```

嘴部专项 16 项、眼部 78 项检查通过；嘴部在成年场景新增 702 个可见像素，幼年场景新增 1,806 个可见像素。六种近景位于测试目录的 `*-mouth.png`，对照文件为 `*-mouth-without-mouth.png`。嘴部正常使用生物主贴图；猪的原有立体鼻嘴保留。新添加的嘴部网格与眼部一样，不改变物理骨架、碰撞尺寸和质量。

1.1.4 对照通过 12 项缺失嘴部检查，六种嘴部可见像素均为 0，眼部 78 项检查继续通过。1.1.5 的 Fresh 完整回归 4,480 项、无资源包回归 4,619 项通过，含实际死亡、资源重载及玩家尸体渲染。原版马的 `upper_mouth` 等部件不作为新增的 CEM 嘴部，避免重复迁移；测试只计入 `EMF_` 自定义部件。日志为 `build/ragdoll-mouth-baseline.log`、`build/ragdoll-face-{mouth,fresh,vanilla,absent}.log`。

## 1.1.6：独立眉毛

`-PragdollBrowProbe` 使用 Fresh 的八种成年模型（村民、掠夺者、卫道士、唤魔者、女巫、劫掠兽、幻术师、僵尸村民），检查原眉毛网格加载、原 UV、朝外法线和会话结束后的活体恢复。随后用真实 Ragdoll 头部渲染器比较保留 / 仅隐藏眉毛的最终像素，另检查幼年村民。眉毛关闭对照保留眼睛和嘴部；可同时添加 `-PragdollMouthProbe`，同一轮继续执行眼部检查。

```powershell
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/ragdoll/smoke.gradle $mods $packs -PragdollBrowProbe -PragdollMouthProbe runClient

# 旧 1.1.5 对照：九种场景均无新增的独立眉毛像素，眼部仍可见
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets `
  -I tests/ragdoll/smoke.gradle $mods $packs -PragdollBrowProbe -PragdollBrowMissingExpected `
  '-PragdollPatchJar=build/libs/zinzincfix-1.1.5.jar' runClient
```

眉毛专项 41 项、嘴部 16 项、眼部 78 项通过。九种眉毛近景及仅隐藏眉毛的对照均已查看，位于 `build/ragdoll-smoke/eyes/<timestamp>/*-brows*.png`。成年村民 / 女巫新增 1,040 个可见眉毛像素，掠夺者 / 卫道士 / 唤魔者 1,716，劫掠兽 5,778，幻术师 1,452，僵尸村民 1,120，幼年村民 2,688。1.1.5 对照的这九种场景眉毛像素均为 0，25 项缺失对照及 78 项眼部检查通过。

旧版已经保留某些位于 `eyes` 子树内的眉毛；本版将其独立分类，不代表所有生物的眉毛此前均丢失。仍沿用中性模型姿态和原版碰撞骨架，不重放活体眉毛动画。专项日志为 `build/ragdoll-brow-{patched,baseline}.log`。

1.1.6 的 Fresh 完整回归通过 4,387 项检查（3,533 次生物部件渲染、36 次玩家尸体渲染），无动画资源包回归通过 4,561 项（4,351 次生物部件渲染、36 次玩家尸体渲染），含五种生物真实死亡、物理组装和资源重载后的重放；Fresh 的三张完整回归截图已查看。目标模组全部缺失时正常到达主菜单，兼容会话未启用。完整回归日志为 `build/ragdoll-brows-{fresh,vanilla,absent}.log`。完整整合包尚未复测。
