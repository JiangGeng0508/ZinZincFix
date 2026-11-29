# Oreganized 动画兼容验证

补丁针对 Oreganized 的铅门、铅活板门和坚固拉杆：

- 在 FWA 删除现有动画前跳过状态未变的压力/复位更新，保留真正的开启、关闭、反转和方块移除处理。
- 通过 Punchy 的公开 API，在 Oreganized 的原生推动状态期间隐藏手部、袖子、手臂盔甲和持物绘制；状态结束后恢复。
- 手持钓鱼竿时通过 Punchy 的公开 API 将双手与鱼竿交给原版绘制，避免 Punchy 的手部 / 鱼竿变换与鱼线挂点脱节；其他物品继续使用 Punchy。
- 让 Touch'n Motion 的铅制拉杆 / 铅门接触扩展到双手，沿用原模组的被动目标选择、接触解算、过渡和松手；不将推动作为外部手臂占用，不在动画完成后写入固定角度。
- 铅门虽不支持原版单击开门，仍可用压力推动，因此允许其进入原生 `DoorHold` 路径；原版铁门仍不进入该路径。
- 双手吸附拉杆时沿用原模组的双手身体伸展解算，不因自己新增的另一只手而关闭前倾与脚部支撑；切换回原版拉杆后清除新增的旧手部接触点。
- Oreganized 新版的主手事件已绘制双手，副手事件只取消绘制，防止副手持物时重复绘制一对手。

所有 mixin 仅在客户端加载，目标模组缺失时可启动。推动检测使用 Oreganized 自身同步的玩家状态，支持远端玩家；保留了旧版 `IDoorProgressHolder` 接口的读取回退，但本次验证以 5.4.5 为准。

1.0.20 还跳过安装 Touch'n Motion 时 Oreganized 的第三人称固定推手角度；未安装时保留原姿势。铅活板门没有原生 TNM 接触入口，本补丁不新增其吸附；第一人称保留原双手绘制。

## 运行

测试加载原始 JAR 和实际打包的补丁，创建 `build/animation-smoke/` 下的隔离平坦世界，不使用整合包的配置或玩家存档。

```powershell
$modsArgument = '-PanimationMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods'

# 本机已缓存 Minecraft 产物和 assets；跳过下载任务进行离线验证。
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets -I tests/animations/smoke.gradle '-Pneo_version=21.1.265' $modsArgument runClient

# 不加载补丁，断言原始故障仍然出现。
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets -I tests/animations/smoke.gradle '-Pneo_version=21.1.265' $modsArgument -PanimationBaseline runClient

# 所有目标模组缺失，补丁应到达主菜单。
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets -I tests/animations/smoke.gradle '-Pneo_version=21.1.265' -PanimationAbsent runClient

# 保留 Oreganized / FWA / Punchy，不安装 Touch'n Motion。
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets -I tests/animations/smoke.gradle $modsArgument -PanimationNoTnm runClient

# 实际 EMF / Fresh Animations / FA Player 渲染截图。
.\gradlew.bat --offline --no-configuration-cache -x createMinecraftArtifacts -x downloadAssets -I tests/animations/smoke.gradle $modsArgument '-PanimationPacks=E:/App/PCL/.minecraft/versions/Aeronautics/resourcepacks' -PanimationVisual runClient
```

首次配置没有本地缓存时去掉 `--offline`、两个 `-x` 参数，并确保 NeoForge Maven 可访问。运行中的 Punchy 3.2b 要求 NeoForge ≥ 21.1.229，因此验证使用 21.1.265；1.0.19 正式补丁继承 1.0.18 的 NeoForge 21.1.265+ 依赖。

## 覆盖

使用 Minecraft 1.21.1、NeoForge 21.1.265、Oreganized 5.4.5、FWA 1.3.4、Punchy 3.2b、Touch'n Motion 1.0.5、EMF Compat Core 2.4.0、EMF 3.3.12、ETF 7.2.7、Blueprint 8.2.0。

测试调用真实客户端的动画入口，对三种铅制交互方块分别检查开启、连续 20 次同状态更新、关闭/反转、移除，另检查原版活板门行为。随后调用原始坚固拉杆方块实体的 `use`/`tick`，通过实际压力累积激活拉杆，检查原始更新路径与推动状态。

第一人称检查 Punchy 钓鱼竿双手委托、推门期间的双手归属及皮肤/袖子/盔甲隐藏和恢复；调用原始 Oreganized 主手与副手渲染事件，通过玩家渲染器计数，确认副手持物时只绘制两只手。

第三人称在真实客户端世界放置铅制拉杆和铅门，使用真实远端玩家视线与原生 `ButtonPress.collect` / `DoorHold.collect`，检查左右站位、未互动的双手接触、拉杆状态改变后的目标角度、原版单手、占用仲裁及无目标。随后执行原生 `InteractionRuntime.modelPose` 与手部渲染阶段，等待原生时钟推进，检查双手所有权、状态跟随、移除后的松手，以及 Oreganized 合并后的模型注入不会再次强制固定角度。

视觉模式加载 Fresh Animations 1.10.4 / FA Player 1.1，使用正常实体渲染路径，截图保存在 `build/animation-smoke/visual-{patched,baseline}/screenshots/lead-*.png`，分别为未开启、开启、推动和松手。截图显示离散帧，不能证明完整动画的观感。

本次未覆盖完整整合包、自定义动画资源包、真实鼠标长按输入和正常图形退出；断言完成后终止隔离测试进程。

## 1.1.17 验证结果（2026-11-28）

补丁模式与未打补丁对照分别通过 34 项检查。新增检查确认 Punchy 的运行时 API 仅在补丁模式下将钓鱼竿登记为交给原版双手绘制的物品；本次没有执行真实抛竿的画面检查。

1.0.19 合并包的重新验证日志为 `build/animation-analysis/1.0.19-client.log` 和 `1.0.19-absent.log`；最初动画补丁的对照结果来自 GitHub 旧模板目录下的 `build/animation-analysis/{patched,baseline,absent}-client.log`。1.0.19 基于 Gitea 目录的完整 1.0.18 代码构建。

## 1.0.20 验证结果（2026-11-23）

| 场景 | 结果 |
| --- | --- |
| 补丁 + Fresh Animations / FA Player | 26 项被动接触检查、33 项 FWA / Punchy / 手部去重检查通过；5 张实际渲染截图已检查 |
| 实际渲染状态 | 未互动和推动期间双手的原生 `ButtonPress` 权重约为 1，原生身体伸展有效；移开视线后双手权重为 0，身体伸展释放 |
| 同一原始模组组合，无补丁 | 24 项被动接触对照、33 项动画对照通过；铅制拉杆仍单手，铅门不进入接触流程，推动仍强制固定角度 |
| Oreganized / FWA / Punchy，不安装 TNM | 原模组固定推手姿势保留 |
| 全部目标模组缺失 | 正式补丁正常到达主菜单 |

日志为 `build/animation-analysis/lead-{visual-patched,baseline,no-tnm,absent}-client.log`。身体伸展依赖 EMF 的真实帧号，因此其验证在正常渲染的视觉场景中完成；同步调用手部阶段的数值测试不伪造 EMF 帧号。未在完整整合包中验证，也未通过真实鼠标长按验证动画观感；第一人称与原生压力路径按上述入口检查。

## 1.0.19 历史验证结果（2026-11-23）

以下为旧固定角度方案的记录；1.0.20 已替换相关断言，使用被动接触测试，不能将旧结果视为当前吸附效果的证据。

| 场景 | 结果 |
| --- | --- |
| 原模组组合 + 补丁 | 37 项检查通过，原生压力触发路径保留动画，主/副手合计绘制 2 只手 |
| 同一组合，无补丁 | 35 项对照检查通过，复现动画中断、未隐藏 Punchy 和主/副手合计绘制 4 只手 |
| 所有目标模组缺失 | 打包补丁正常到达主菜单 |
| 正式构建 | 1.0.19 以 NeoForge 21.1.265 编译打包通过；保留 1.0.18 的全部 67 个归档文件，新增 5 个动画补丁类，测试代码未进入正式 JAR |
