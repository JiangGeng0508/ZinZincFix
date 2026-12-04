# Offgrid 交互与动画兼容回归

测试使用实例中的原始模组与正式打包的 ZinZincFix，在 build/offgrid-smoke 下创建隔离平坦世界，不读取玩家存档或整合包配置。

版本：Minecraft 1.21.1、NeoForge 21.1.265、Offgrid 1.0.7+1.21.1、Hands-On Delight 1.8.0、Diegesis 1.0.0-beta.19.4、Farmer's Delight 1.3.4、Touch'n Motion 1.0.5、EMF Compat Core 2.4.0、Supplementaries 4.1.4、SuppSquared 1.2.18。FWA 的实际模组元数据为 **1.3.10**，不要根据实例 JAR 文件名中的 1.3.4 判断其 API 版本。

## 运行

~~~powershell
$env:JAVA_HOME = 'C:/Program Files/Java/jdk-21'
$modsArgument = '-PoffgridMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods'
./gradlew.bat --offline --no-configuration-cache -I tests/offgrid/smoke.gradle $modsArgument runClient
./gradlew.bat --offline --no-configuration-cache -I tests/offgrid/smoke.gradle $modsArgument -PoffgridMode=baseline runClient
./gradlew.bat --offline --no-configuration-cache -I tests/offgrid/smoke.gradle $modsArgument -PoffgridMode=disabled runClient
./gradlew.bat --offline --no-configuration-cache -I tests/offgrid/smoke.gradle $modsArgument -PoffgridMode=absent runClient
~~~

需要本机已缓存 Minecraft 产物和 assets；首次运行没有缓存时去掉 --offline。测试编译使用相同的已安装原始 JAR，正式 build.gradle 则使用对应的 Modrinth 固定版本作为 compileOnly API；这些依赖不会打入补丁。

## 覆盖与限制

- 真实的 suppsquared:copper_plaque、supplementaries:stick 与切菜板附加层；原生 Hands-On 使用入口、方块实体、场景矩阵与 UI 点位变换。
- 原生服务端 StationManager 打开附加层、后续 tick 保持会话、移除该层后关闭会话，以及作用域释放。
- 真实射线识别按钮附加层，调用原生 ButtonPress.collect 生成被动接触候选，保留正常的 IK 与可达性检查。
- Offgrid CellSync 触发 FWA 两个同格按钮的独立动画，反向切换只影响对应层；客户端预测与相同状态的服务端回声不重复启动动画。
- 原生 FWA 渲染入口实际绘制附加层，并检查包含相机旋转的完整矩阵只应用一次位移；静态模型隐藏仅影响正在动画的层。
- baseline 不加载补丁、disabled 关闭三个兼容开关，分别确认原始故障仍可观察；absent 不加载目标模组，检查正式补丁能到达主菜单。

本回归不是完整整合包的长时间游玩测试，不验证真实鼠标操作的手感、多人远端动画观感、Sable 移动结构上的组合变换或所有第三方交互方块。Diegesis 原协议只为一个坐标保留一个工作站会话，本补丁拒绝将同格内不同层的已有会话混用，不扩展该协议为多工作站会话。

## 2026-12-04 结果

| 模式 | 结果 |
| --- | --- |
| 正式补丁 patched | 47 项检查通过，包含两层实际 FWA 渲染及服务端会话生命周期 |
| 原始模组 baseline | 37 项对照检查通过，原始目标识别、位移和动画故障仍可观察 |
| 三个开关关闭 disabled | 37 项对照检查通过，兼容开关确实退出补丁路径 |
| 目标模组缺失 absent | 正式补丁正常到达主菜单 |
| 完整构建 | build 成功；正式 JAR 不包含依赖模组或回归测试类 |

patched 的渲染矩阵断言随真实渲染帧逐次执行，总检查数可能随帧率略有变化。日志为 build/offgrid-inspect/patched-final.log、baseline.log、disabled.log、absent.log 和 build-final.log。隔离组合中仍有上游模组的可选类缺失提示与字幕缺失日志；这些不是本补丁的断言或 Mixin 注入失败。
