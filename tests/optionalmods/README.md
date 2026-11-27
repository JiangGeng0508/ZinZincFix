# 可选模组与依赖覆盖检查

Mixin plugin 使用加载阶段的 `LoadingModList`，避免在 Mixin 准备时使用尚未初始化的运行期 `ModList` 或主动加载目标模组类。未登记的 Mixin 包默认禁用。两份可选模组 Mixin 配置共享 plugin，覆盖客户端配置补丁、性能补丁和双端 Coasters 补丁。`zinzincfix.lifecycle.mixins.json` 独立应用于客户端 NeoForge，不依赖可选模组；专用服务端不应用它。

Coremod 的 Nashorn 沙箱不允许直接引用 `LoadingModList`。Plugin 在配置加载时发布已发现模组的状态，转换器执行时通过 `ASMAPI.getSystemPropertyFlag` 检查；尚未发布时默认为禁用。Coremods 7.0.3 的该 API 会把 `coremod.<key>` 的值作为第二个系统属性名解析，代码同时写入对应的名称和布尔值。

| 补丁 | 启用条件 |
| --- | --- |
| Wakes、TaCZ、AppleSkin、CoroUtil、Curios、ForgeEndertech、CreateCardboardThings、Particular | 各自模组 ID 存在 |
| 加载失败后的游戏事件保护 | 客户端，无可选模组要求 |
| AliveCombat、Subtle Effects | `alivecombat` / `subtle_effects` 存在 |
| Ji AFK Cinematic 空输入保护 | `ji_afk_cinematic` 存在 |
| EnhancedVisuals 风弹归属 | `enhancedvisuals` 和 `reforgedplaymod` 同时存在 |
| Last World Panorama 截图目标 | 客户端，`lastworldpanorama` 存在；不强制依赖 Iris |
| 清聊天指令 | 客户端，无可选模组要求 |
| Garnished 树叶相邻面剔除 | 客户端，`creategarnished` 存在 |
| FTB Essentials 共享工具包 | `ftbessentials` 存在，单人 / 专用服务端 |
| Simulated Coasters | `simulatedcoasters` 存在 |
| 抓钩模型注册 | `addon_gancho` 存在 |
| Northstar 冰块优先级 | `northstar` 和 `spelunkery` 同时存在 |
| Ponderer 缩放、Simulated 反算 | `ponderer` / `simulated` 各自存在 |
| PowerfulJS 注液器流体接口 | `powerfuljs`、`create` 同时存在，且实际 Create 使用 `SizedFluidIngredient` API |
| Create 取物转发方法 | `create` 存在，且 `deployer` / `fluidlogistics` 至少一个存在 |
| Deployer 注入、Fluid Logistics 覆盖注解 | `create` 和各自模组同时存在 |
| 原版制图台转发方法、Moonlight 图标 tick | `moonlight` 存在 |
| Xaero FML 依赖覆盖 | 启动前同步脚本确认玩家位置和小地图两个顶层模组都启用 |

依赖版本检查早于 JAR / Mixin 加载，因此 Xaero 覆盖必须在启动前同步。现使用独立 Java 工具接入 PCL 启动前命令，每次启动自动同步；安装与历史手动脚本说明见 [功能详情](../../docs/features.md)。

```powershell
python -m pip install -r tools/requirements.txt
python -m unittest discover -s tests/optionalmods -p 'test_*.py' -v
$env:JAVA_HOME = 'C:/Program Files/Java/jdk-21'
.\gradlew.bat build
.\gradlew.bat --no-configuration-cache -I tests/configload/smoke.gradle -PconfigAbsent runClient runServer
```

Python 测试覆盖四种存在组合、inline / table / dotted TOML 写法、空配置、禁用 JAR、文件名与元数据 ID 不符、保留其他覆盖及重复执行。客户端缺失测试主动加载原版制图台，检查没有新增 `containerTick`，专用服务端验证未引入客户端依赖。

原始字节码 fixture 现在同时声明真实目标模组 ID，并生成仅当前模式启用的空 `@Mod` 入口；不依靠类路径上碰巧有类绕过存在检查。配置、Ponder、取物 / 图标和 Coasters 测试的操作方法见各自 README。所有 fixture 与入口只进入测试产物。

## 2026-11-14 / 1.0.9 验证记录

- 无目标模组：客户端 / 服务端加载通过，客户端原版制图台没有新增方法。
- 取物 / 图标：both、left、right、absent 的客户端 / 服务端全部通过；各 42 项取物断言，客户端图标断言分别为 11、7、6 项。absent 还检查 Create 未新增五参数取物方法及制图台未新增 tick 方法。
- 配置生命周期：443 项原始字节码对照通过；故意注册失败后到达实际错误界面，派发五轮事件后没有二次配置异常。
- 思索缩放：both / ponderer 各 124 项、simulated 20 项数值断言通过。
- Coasters：存在时 95 项行为 / 查询次数断言通过，缺失时服务端加载通过。
- AliveCombat / Subtle Effects：16,577 项原始字节码对照通过。使用禁用 JAR 的隔离副本运行，未重新启用整合包中的模组。
- Xaero：四项 Python 测试通过（存在组合与 TOML 格式在子测试中覆盖）；实际实例仅移除残留的 Xaero 覆盖，其他配置经 TOML 对照确认未改变，原配置已备份。

日志为 `build/optional-*.log`。这些是隔离、无玩家世界的加载与行为回归；没有在完整整合包中测试游戏内交互或正常图形退出。
