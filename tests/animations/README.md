# Oreganized 动画兼容验证

补丁针对 Oreganized 的铅门、铅活板门和坚固拉杆：

- 在 FWA 删除现有动画前跳过状态未变的压力/复位更新，保留真正的开启、关闭、反转和方块移除处理。
- 通过 Punchy 的公开 API，在 Oreganized 的原生推动状态期间隐藏手部、袖子、手臂盔甲和持物绘制；状态结束后恢复。
- 让 Touch'n Motion 将推动视为双手占用，在其 EMF 姿势处理之后恢复 Oreganized 的双手姿势，再复制到袖子和盔甲。
- Oreganized 新版的主手事件已绘制双手，副手事件只取消绘制，防止副手持物时重复绘制一对手。

所有 mixin 仅在客户端加载，目标模组缺失时可启动。推动检测使用 Oreganized 自身同步的玩家状态，支持远端玩家；保留了旧版 `IDoorProgressHolder` 接口的读取回退，但本次验证以 5.4.5 为准。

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
```

首次配置没有本地缓存时去掉 `--offline`、两个 `-x` 参数，并确保 NeoForge Maven 可访问。运行中的 Punchy 3.2b 要求 NeoForge ≥ 21.1.229，因此验证使用 21.1.265；1.0.19 正式补丁继承 1.0.18 的 NeoForge 21.1.265+ 依赖。

## 覆盖

使用 Minecraft 1.21.1、NeoForge 21.1.265、Oreganized 5.4.5、FWA 1.3.4、Punchy 3.2b、Touch'n Motion 1.0.5、EMF Compat Core 2.4.0、EMF 3.3.12、ETF 7.2.7、Blueprint 8.2.0。

测试调用真实客户端的动画入口，对三种铅制交互方块分别检查开启、连续 20 次同状态更新、关闭/反转、移除，另检查原版活板门行为。随后调用原始坚固拉杆方块实体的 `use`/`tick`，通过实际压力累积激活拉杆，检查原始更新路径与推动状态。

第一人称检查 Punchy 双手归属、皮肤/袖子/盔甲的隐藏和恢复；调用原始 Oreganized 主手与副手渲染事件，通过玩家渲染器计数，确认副手持物时只绘制两只手。第三人称调用实际合并后的 Touch'n Motion 姿势处理，检查本地和远端玩家双手角度，以及远端状态过期不会受本地玩家状态影响。

本次未覆盖完整整合包、自定义动画资源包、真实鼠标长按输入和正常图形退出；断言完成后终止隔离测试进程。

1.0.19 合并包的重新验证日志为 `build/animation-analysis/1.0.19-client.log` 和 `1.0.19-absent.log`；最初动画补丁的对照结果来自 GitHub 旧模板目录下的 `build/animation-analysis/{patched,baseline,absent}-client.log`。1.0.19 基于 Gitea 目录的完整 1.0.18 代码构建。

## 验证结果（2026-11-23）

| 场景 | 结果 |
| --- | --- |
| 原模组组合 + 补丁 | 37 项检查通过，原生压力触发路径保留动画，主/副手合计绘制 2 只手 |
| 同一组合，无补丁 | 35 项对照检查通过，复现动画中断、未隐藏 Punchy 和主/副手合计绘制 4 只手 |
| 所有目标模组缺失 | 打包补丁正常到达主菜单 |
| 正式构建 | 1.0.19 以 NeoForge 21.1.265 编译打包通过；保留 1.0.18 的全部 67 个归档文件，新增 5 个动画补丁类，测试代码未进入正式 JAR |
