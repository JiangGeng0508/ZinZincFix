# 功能详情与验证说明

Minecraft 1.21.1 / NeoForge 21.1.265+ 整合包兼容补丁。

## 1.2.5 Replay 回放菜单弹窗层级

ReforgedPlayMod 0.3 的 jGui 按逻辑层顺序绘制界面，但所有层共用相同的绘制深度。录像时间戳名称的下划线使用略靠前的字体效果深度，导致后画的重命名、删除和编辑弹窗背景无法遮住它。补丁仅在 jGui 屏幕的逐层绘制入口组合对应的深度偏移，并在每层结束后刷新缓冲、恢复变换；保留原有布局、下划线、输入分发和弹窗操作。

visuals.replayGuiLayers 默认开启，修改后重启生效，独立于录制恢复与暂停菜单按钮开关。隔离对照验证见 [Replay 回归](../tests/replay/README.md)。

## 1.2.4 Offgrid 重叠方块动画

Hands-On Delight 的切菜板交互保留 Offgrid 层身份，场景、界面、摄像机与点击反算使用同一位移；服务端会话在后续操作中继续读取该层，而非同坐标的主方块。Touch'n Motion 沿用自身的扫描、IK、可达性和仲裁，为命中的附加层提供正确的方块状态与接触点，并区分同格内的接触目标。Fancy World Animations 接收附加层的预测和同步更新，分别保存、反转及绘制每层动画。

三个开关为 compatibility.offgridDelight、compatibility.offgridTouch、compatibility.offgridFwa，默认开启，修改后重启。适配 Offgrid 1.0.7+1.21.1、Hands-On Delight 1.8.0 / Diegesis 1.0.0-beta.19.4、Touch'n Motion 1.0.5，以及 FWA 元数据版本 1.3.10（实例文件名为 fwa+1.21.1-neoforge-1.3.4.jar）。Diegesis 协议按格保存工作站会话；同格内不同工作站不能同时合并为一个会话。验证范围见 [Offgrid 回归](../tests/offgrid/README.md)。

## 1.2.3 Voxy 异常节点请求批次恢复

Voxy 的异步节点管理线程遇到负数或超过缓冲区容量的请求计数时，原本会直接退出，并在下一次提交工作时导致客户端闪退。补丁丢弃整批异常请求，沿用原有批次释放及工作量结算，后续正常请求继续处理。只有已确认包含 96 帧请求超时重试的 Voxy 0.2.20-beta+neoforge 分支才启用；未处理的请求由原着色器重新提交。不会截断计数后继续读取异常负载。

`compatibility.voxyRequestBatches` 默认开启，修改后重启生效。现有日志不足以确定原生内存头部失效的成因；此次修复覆盖该输入的恢复处理。验证范围和命令见 [Voxy 批次回归](../tests/voxy/README.md)。

## 1.1.17 Punchy 钓鱼竿与鱼线

安装 Punchy 时，手持钓鱼竿会将该竿和双手交给 Minecraft 原版渲染，使鱼线挂点与鱼竿使用相同的手部变换。其他物品仍使用 Punchy 动画。可在渲染与界面配置中关闭 `visuals.punchyFishingLine`。

验证见 [动画兼容测试](../tests/animations/README.md)。

面向可选模组的 Mixin（包括 accessor）按 NeoForge 已发现的模组 ID 判断是否启用；目标模组缺失时跳过，不加载其类。客户端加载失败保护独立启用，保护游戏事件入口及资源恢复失败后的错误界面。Coremod 同样检查模组 ID，缺少 Moonlight 时不向原版制图台添加 tick 方法，缺少 Deployer / Fluid Logistics 时不向 Create 添加取物方法。Northstar 冰块冲突补丁仅在 Northstar 和 Spelunkery 同时存在时修改优先级。抓钩模型注册已有 `addon_gancho` 存在检查。验证方法见 [可选模组检查](../tests/optionalmods/README.md)。

## 1.1.16 Hands-On Delight 砧板切割数量

Hands-On Delight 1.7.2 的交互砧板完成一组切割动作时，最多连续处理 16 份原料。ZinZincFix 将这项数量改为可配置，默认处理 1 份。每份原料沿用原配方的产物、切割位置和工具耐久消耗。

在「模组 → ZinZincFix → 配置 → 游戏功能 → Hands-On Delight 每刀处理数量」设置 1–16，或编辑实例目录的 `config/zinzincfix-patches.toml`，在 `[gameplay]` 下设置 `handsOnCuttingBatchSize`。设为 16 可使用原批量，重启后生效。多人联机由运行世界的服务端配置决定，单人游戏使用本实例配置。

## 1.1.15 Multi Mine 方块续挖

Multi Mine 1.21.1.1NF 会通过反射缓存 `MultiPlayerGameMode` 中第一个值大于 0 且小于 1 的浮点字段。首次点击时，原版挖掘进度为 0。Simulated Coasters 0.1.6 注入的静态常量 `CREATIVE_CURVED_TRACK_DIG_PER_TICK` 为 `0.125`，会被误选为进度字段。

补丁直接读写原版的 `destroyProgress`，只在按住挖掘且事件位置与原版当前目标一致时同步。Multi Mine 继续处理缓存、联机同步、黑名单和裂纹恢复时间。游戏功能中的 `gameplay.multiMine` 开关默认开启，修改后重启生效。验证见 [Multi Mine 回归](../tests/multimine/README.md)。

## 1.1.14 Carry On / ParCool 搬运姿势

安装 EMF Compat: Carry On 和 ParCool 3.4 后，补丁使用 EMF Compat 的搬运判定来取消 ParCool 的起招和继续事件。已经开始的动作沿用 ParCool 自身的结束及同步流程。搬运时清除跑酷的残留动画和镜头效果，蓄力跳、落地翻滚和闪避的附加效果也会停用。放下后动作可以立即再次触发。

在「模组 → ZinZincFix → 配置 → 游戏功能」中可切换该功能，也可以设置 `gameplay.carryOnParkour` 后重启。验证见 [Carry On / ParCool 回归](../tests/carryon-parcool/README.md)。

## 1.1.13 补丁开关

在「模组 → ZinZincFix → 配置」中选择功能并保存，重启游戏生效。专用服务器编辑本实例的 `config/zinzincfix-patches.toml` 后重启。配置按游戏功能、模组兼容、渲染与界面、性能优化、加载保护、启动前工具分组。初始值均为 `true`，需要可选模组的补丁会继续检查模组及接口版本。

例如，`gameplay.createFoodPlacement` 控制石头等建材的放置修复，`gameplay.ccModernPickaxe` 控制工具等级修复，`compatibility.hydraulicPress` 控制液压机加热配方渲染修复。关闭 `gameplay.worldPlayTime` 会暂停累计并隐藏选档界面的总时长，再次开启会从已有记录继续累计。

两个启动前开关由同版本的 `zinzincfix-prelaunch.jar` 在启动器调用时读取。关闭 Xaero 依赖同步会撤销工具写入的标准覆盖组合，其他自定义覆盖会保留。关闭 CustomSkinLoader 保护会撤销此前安装的保护代码，再次开启会重新应用。工具修改文件前会备份原件。

## 1.1.12 跨存档累计游玩时间

安装 World Play Time 后，单人游戏选档界面会在标题下显示「本实例总游玩时间」。首次打开选档界面或直接启动本地世界时，补丁汇总已有存档中各玩家的 `minecraft:play_time`。备份目录和压缩包位于 `saves` 外时会自动跳过。如果 `saves` 中也放了世界副本，可在首次导入前创建 UTF-8 文件 `config/zinzincfix-playtime-exclude.txt`，每行填写一个要跳过的存档文件夹原名。排除项只影响导入，今后在该世界新玩的时间仍会累计。

之后每次进入本地世界都从玩家进档时的原版统计值开始计算增量。单人暂停会停表，向局域网开放时按本地世界中各玩家的游玩时间相加。连接外部服务器的时间由 World Play Time 单独记录。复制、恢复或删除世界后都沿用同一份总数。

累计数据保存在实例目录的 `data/zinzincfix/playtime.json` 中，以 64 位整数记录游戏刻。每 1200 个服务端游戏刻及正常退档时写入，使用文件锁和原子替换。备份或迁移整合包实例时可一并保留这个文件。

测试环境及复现步骤见[跨存档计时验证](../tests/playtime/README.md)。

## 1.1.11 液压机配方与方块放置

DnDesires 的液压机在加热和超级加热配方中绘制烈焰人燃烧室。Create Better FPS 1.1.5 的共用顶点提交方法仍调用 `VertexBufferWriter.push`。补丁检查已加载的 Sodium 接口，在旧签名缺失且新签名存在时，将该调用改为 `sodium$push`。JEI 以及 EMI 的 JEI 桥接页面均沿用原配方、热量条件和动画。

Create: Food 3.1.0 在方块交互阶段把点击的方块和手持物品作为两个输入尝试匹配工作台配方。两块石头正好匹配石质压力板，底块便被替换。在通用展示加工入口，补丁用被点击方块的食物组件、`c:foods` 标签、蛋糕类型以及 Create: Food 自己的展示注册表判断是否继续匹配。容器、餐盘等专有处理和食物排除配置继续使用模组自身的逻辑。

复测环境与结果见[液压机和方块放置验证](../tests/press-placement/README.md)。

## 1.1.10：Veil / Sodium 0.8.14 水流渲染

Sodium 0.8.14-beta.2 把 `ModelQuadView` 的接口方法改成了 `sodium$getTexV`、`sodium$getFaceNormal` 等带前缀的名称。Sable 2.0.6 内嵌的 Veil 4.3.2 仍按旧接口编写 `DefaultFluidRendererMixin`：注入点还指向 `getTexV(I)F`，回调体也仍调用 `getFaceNormal()I`。`writeQuad` 找不到注入目标时会直接导致客户端启动失败；即使只修注入点，回调也会在渲染水流时抛出 `NoSuchMethodError`。

补丁同时改写这两处，并且只处理 `DefaultFluidRendererMixin.bufferNormal` 中精确匹配的那一个注入目标和一个 `ModelQuadView.getFaceNormal` 调用。其他 Veil Sodium Mixin、Sodium 自身字节码和第三方 JAR 都不修改。启用条件是 `veil` 与 `sodium` 同时存在，并优先读取 Sodium 实际的 `ModelQuadView` 类确认存在 `sodium$getTexV(I)F`；读不到时退回版本比较，无法确认版本则不启用。关闭任一条件时 Coremod 返回原 `ClassNode`。

字节码定向验证见 [Veil / Sodium 回归](../tests/veilsodium/README.md)。真实实例中进入世界后的水流与光影渲染仍需在完整整合包中确认。

## 1.1.7：Last World Panorama / Iris 与清聊天指令

Last World Panorama 创建 1024×1024 临时目标拍摄六面全景，但 Iris 的默认管线和光影管线都从主渲染目标获取缓冲与尺寸，把世界绘制切回原主目标，导致临时目标只剩清屏雾色。关闭光影仍会触发默认管线，单独安装 Sodium 没有这个问题。

拍摄每一面时暂时将主渲染目标指向 Panorama 的原临时缓冲，让 Iris 的颜色、深度和尺寸一致；绘制结束或异常时恢复原对象，原模组继续负责六面读取、保存、贴图加载、相机和窗口恢复。继续沿用 Seamless 退出回调排队补丁，不修改玩家配置和原模组 JAR。范围及验证见 [全景截图验证](../tests/panorama/README.md)。

新增客户端指令 `/clearchat` 和 `/zinzincfix clearchat`，调用原版 F3+D 的 `ChatComponent.clearMessages(false)`。清除收到的消息、显示行和待删除消息，保留按上箭头可访问的已发送输入历史，后续消息正常显示。执行不发送到服务器、不需要管理员权限，也不额外添加清理提示。脑损伤效果保留 Oreganized 原有贴图和等级强度。

## 1.1.6：Fresh Animations 独立眉毛

Fresh Animations 的村民、灾厄村民等模型使用独立的 `brow`、`left_brow`、`right_brow` 部件，这些名字不会匹配原有眼部和嘴部规则。现在保留自定义眉毛分支，按所属头部局部坐标绑定到物理头部，沿用原 UV；眉毛随头部运动，不增加碰撞体和质量，会话结束后恢复活体模型。

位于眼部子树内的眉毛也单独分类，避免重复提取，并支持只关闭眉毛的最终画面对照。验证覆盖八种成年生物和幼年村民，眼部与嘴部继续分别检查。范围及结果见 [Ragdoll 验证](../tests/ragdoll/README.md)。

## 1.1.5：Fresh Animations 独立嘴部

羊和村民的嘴部是独立平面，位于自定义头部或脸部子节点中。兼容层现在保留 `mouth`、`jaw`、`lip`、`tongue` 分支，与眼白、瞳孔一起按头部局部坐标绑定，沿用原 UV，并排除在碰撞体和质量计算之外。村民的完整脸部方块位于名为 `nose` 的部件中，按这个脸部坐标定位，不把小鼻子作为整个头部。

眼部和嘴部分别进行最终渲染像素对照，保证关闭嘴部网格的对照不会同时隐藏眼睛。猪的原有立体鼻嘴继续由原版骨架渲染。验证范围见 [Ragdoll 验证](../tests/ragdoll/README.md)。

## 1.1.4：Fresh Animations 的独立眼部绑定补修

猪和羊的 Fresh Animations 眼白、瞳孔位于自定义 `head2` 的子节点，使用生物主贴图。`head2` 挂在身体下，其默认变换继承了身体的 90° 旋转。此前按整个模型空间保存眼部几何，虽保留了网格和 UV，却让眼部平面仍横向放置并远离原版物理头部，实际渲染不可见。

现在按眼部所属的自定义头部局部坐标迁移，抵消身体等父级变换，并按主头部方块的范围映射到原版头部表面。主头部范围不包含鼻子、帽子等额外方块，避免复合头部拉伸眼睛。保留眼部 UV、原版骨架和碰撞体；眼睛继续跟随 Ragdoll 的头部运动，结束兼容会话后恢复活体 Fresh 模型。

验证补充了实际 Ragdoll 渲染器的头部近景与像素对照，覆盖成年 / 幼年猪、未剪毛 / 剪毛羊；对照绘制时仅关闭眼部网格，用以确认眼白和瞳孔真正出现在最终画面中，而不只检查网格数。范围及结果见 [Ragdoll 验证](../tests/ragdoll/README.md)。

## 1.1.3：Replay 录制按钮与 Spatial GUI

ReforgedPlayMod 0.3 的两个暂停菜单录制按钮原本位于独立的 jGui 面板中，Spatial GUI 变换暂停菜单时无法让它们一起移动。补丁将按钮加入原生 Screen 的渲染、输入与旁白控件集合，录制行随退出按钮的位置和宽度更新，重新初始化菜单时重新建立控件。

按钮仍调用 Replay 原有的回调，保留暂停 / 继续、开始 / 停止、剪切标记、分段标记和状态更新；不重写录制逻辑。仅给原 jGui 面板设置弹窗父容器，不将录制面板加入其绘制层，保留 minimal mode 的原生警告弹窗。补丁只需 `reforgedplaymod`，未启用 Spatial GUI 时也使用正常暂停菜单控件。

## 1.1.3：EnhancedVisuals 的物理遮雨判定

EnhancedVisuals 1.8.34 仅查询原版高度图判断是否淋雨，因此 Sable 2.0.6 的物理屋顶已经挡住雨水与 CoolRain 雨声时，仍会添加屏幕雨滴。补丁在 EnhancedVisuals 两处淋雨查询中补充 Sable 原生雨水渲染器的物理子世界高度，沿用同一套坐标变换、挡雨方块和流体规则，实时响应屋顶移动及旋转。

保留原版淋雨结果与 EnhancedVisuals 原有的计时器重置、角度、数量及淡出流程。遮雨后停止新增雨滴，已有雨滴按原模组淡出。只在 EnhancedVisuals 与提供该雨水高度接口的 Sable 同时存在时启用，无需 Replay，也不强制依赖 CoolRain。

## 1.1.3：退出截图与全景图冲突

`crash-2026-11-24_22.11.31-client.txt` 中，Seamless Loading Screen 2.2.1 在 GameRenderer 的绘制过程中执行退出回调，Last World Panorama 1.0.0 随即调用 `forceSetScreen`，递归启动 `runTick`，导致 GPU 计时器报 `Current profile not ended`。

补丁保留 Seamless 的截图、世界图标更新、尺寸恢复和回调清理，将截图完成后的退出回调捕获并加入 Minecraft 客户端任务队列。下一次正常帧会在 GPU 计时开始前处理任务，使全景拍摄和原版退出在当前绘制帧结束后执行。使用始终排队的 `tell()`，避免客户端线程上的 `execute()` 立即执行。仅两种模组同时存在时启用；FREEZE 模式的直接退出路径保留原样。

这三项的隔离验证及开发环境适配说明见 [菜单、雨水与退出测试](../tests/uiweather/README.md)。未在完整整合包中复测。

## 1.1.2：Tree Physics / Create: Garnished 树冠兼容

Create: Garnished 0.26-april-foods 的五种树叶本身已使用原版 `LeavesBlock` 并进入 `minecraft:leaves` 标签。Tree Physics 2.4 的树冠遍历还要求相邻叶片属于同一分组；原分组缺少 Garnished，而其自然树木会混用果实叶和普通叶，导致果实叶及其外侧的部分普通叶在物理化后留在世界中。

通过 Tree Physics 原生资源合并补全四组关系：栗子 / 橡树、榛子 / 白桦、松子 / 云杉、普通 / 开花杏仁。保留原来的距离递增、不同树种区分、玩家放置叶片判定和物理组装逻辑。缺少对应模组时，分组中的未知方块会被原生加载器跳过。

客户端另在叶片面剔除入口处理五种 Garnished 叶片与同组叶片的邻接面，原版和 Sodium 的 Fancy 路径均可使用；树冠外表面仍绘制，不合并其他树种或修改纹理。该补丁仅在发现 `creategarnished` 时启用。这里的 Fancy 指视频设置的树叶品质；资源包另加且未标记为可剔除面的繁茂叶片模型不在此修改范围内。验证见 [树冠回归测试](../tests/tree/README.md)。

## 1.1.2：Fresh Animations 眼部与 Ragdoll

Fresh Animations 使用单独的眼白、瞳孔面，而不只是原版头部贴图。现有 EMF 兼容会话切回原版骨架时移除了这些自定义子部件。会话现在捕获中性模型姿态下的眼部网格，按原模型坐标及 UV 映射至原版头部，随 Ragdoll 头部运动；仅用原版头部网格计算碰撞体、质量与部件关系。资源包在活体上的动画状态、网格、层级和变体仍在会话结束时完整恢复。

原生提取、动画姿态、幼体变换、重叠会话、死亡 / 物理化 / 重放渲染及资源重载验证见 [Ragdoll 回归](../tests/ragdoll/README.md)。

## 1.1.2：FTB Essentials 工具包跨存档

FTB Essentials 2101.1.10 原来将工具包存入各世界的 `ftbessentials/data.snbt`，新世界没有该文件时还会跳过工具包加载。补丁将工具包定义持久化到当前游戏实例的 `config/zinzincfix/ftbessentials-kits.nbt`，同一实例中的单人存档均可读取；专用服务器使用自己的配置目录。`givemekit` 及工具包编辑命令沿用原模组，权限和玩家领取冷却记录维持原逻辑。

新世界也会显式加载共享工具包，创建、覆盖和删除立即写入共享文件。首次进入单人世界时，自动从 `saves/*/ftbessentials/data.snbt` 导入旧工具包；后续打开旧世界时继续合并尚未导入的定义。原文件不修改，已有共享定义优先，重名的不同旧定义保存在共享文件的 `conflicts` 中；删除记录阻止旧世界的快照重新引入已删工具包，显式重建同名工具包会清除删除记录。

共享文件原子写入，写前备份上一版为 `.nbt.bak`。存储保留原始 NBT，而不是每次把当前世界能识别的物品重新序列化，因此缺少某个物品或动态注册项的世界不会清空共享数据；不可读文件会保留，拒绝覆盖。补丁仅在发现 `ftbessentials` 时启用。验证见 [跨存档工具包回归](../tests/kits/README.md)。

## 1.1.1：Ji AFK Cinematic / Replay 输入兼容

修复 `crash-2026-11-24_18.29.58-client.txt` 中 Ji AFK Cinematic 2.4.0-beta.1.1 的 `GameplayActivityMonitor.tick` 空指针。ReforgedPlayMod 0.3 的 `CameraEntity` 继承 `LocalPlayer`，其原版移动输入可能为空；活动监控原本仅检查玩家与世界是否存在，随后无条件读取 `player.input.getMoveVector()`。

无输入时调用原生监控重置并跳过该次采样；AFK 的上下文同步也将无输入玩家视为不可用，通过原生生命周期退出 / 重置，防止回放被当作普通游戏挂机。实际 Minecraft 玩家和 Replay 摄像机均保持原样。恢复正常玩家输入后，原生上下文与活动监控继续工作，达到原配置的待机时间才触发动画，活动后正常退出。补丁仅在客户端发现 `ji_afk_cinematic` 时启用。验证见 [AFK / Replay 回归测试](../tests/afk/README.md)。

## 1.1.1：EnhancedVisuals / Replay 风弹来源

EnhancedVisuals 1.8.34 的 `ignoreSelfWindCharge` 默认忽略自己投掷的风弹，但其 `ExplosionHandler` 使用 `wind.getOwner() == player` 判断。Replay 的摄像机拥有独立的合成 UUID 和实体 ID；录像中的投掷者是原玩家的 `RemotePlayer`，两者不同，导致回放中产生正常游玩时没有的耳鸣与灰尘。

ReplayStudio 会将登录实体 ID 改写为 -2，不能用 `FullReplaySender.actualID` 识别投掷者。补丁仅在该风弹归属比较处使用回放连接保留的录像登录玩家 UUID，并确认投掷者仍是当前回放世界中的对应玩家。只改变这个局部比较的结果，不修改风弹的真实 owner；关闭忽略自己风弹的配置后继续显示特效，其他玩家、未知来源的风弹和普通爆炸沿用原行为。仅在 EnhancedVisuals 与 ReforgedPlayMod 同时存在时启用。验证见 [风弹回放测试](../tests/wind/README.md)。

## 1.1.0：正式项目配置与 AGPLv3

项目自有内容采用 GNU Affero General Public License v3（`AGPL-3.0-only`），许可证正文见 [LICENSE](../LICENSE)，第三方许可见 [NOTICE.md](../NOTICE.md)。构建配置与 Mod 元数据完成正式化，元数据源位于 `src/main/metadata/`；构建输出包含正式 Mod、独立 prelaunch 和完整项目源码归档。该版本同时包含下述 Touch'n Motion 被动双手吸附修正与此前兼容补丁，更新记录见 [CHANGELOG.md](../CHANGELOG.md)。

## 启动前依赖同步与错误界面保护（2026-11-20）

Xaero 玩家位置模组重新启用后，旧的手动依赖覆盖不会自行恢复。新增独立启动前工具 `build/libs/zinzincfix-prelaunch.jar`，使用 Java 21+ 和内置 TOML / ASM 库，不需要 Python 或游戏运行期类。每次启动按启用的顶层 JAR 元数据同步 Xaero 依赖覆盖；禁用玩家位置或小地图时移除对应覆盖，重新启用后恢复。保留其他配置、注释和覆盖，修改前备份，重复执行不重写未变化的文件。

此次无错误界面退出还来自 CustomSkinLoader 15.1 的 bootstrap：NeoForge 因依赖失败排除运行时模组后，它仍给原版类注入对运行时接口的引用，触发 `IFakeIResourceManager$V1` 缺类错误。普通 Mod / Mixin 来不及介入此阶段，因此启动前工具备份并为 Universal JAR 的早期转换服务添加状态检查；仅在 NeoForge 已有加载错误时保留原版类，使原始错误页可以打开。正常加载仍执行原有皮肤转换，嵌入的 Common JAR 不变。

安装器接入 PCL 实例已有的 `kubejs/backup_modlist.bat`，保留其备份命令，开启等待并接收启动器的 `{java}java.exe` 参数。工具安装在 `kubejs/zinzincfix/`，不要放入 `mods`。实际实例已安装；日志为 `logs/zinzincfix-prelaunch.log`，备份位于 `zinzincfix-backups/prelaunch/`。

```powershell
.\gradlew.bat prelaunchJar
python tools/install_prelaunch.py 'E:/App/PCL/.minecraft/versions/Aeronautics' --java 'C:/Program Files/Java/jdk-25/bin/java.exe'
```

自定义启动器可在启动 Java 游戏进程前执行同一工具并等待完成。此项是启动前工具，不依赖普通 ZinZincFix JAR 在依赖排序前运行。验证见 [启动前测试](../tests/prelaunch/README.md)。

## 1.0.20：Touch'n Motion 被动双手吸附

纠正 1.0.19 将推动状态当作外部双臂占用、在动画结束后写入固定角度的问题。铅制拉杆和铅门现在使用 Touch'n Motion 的被动接触流程：无需点击或推动，靠近目标且双方可达时双手吸附；拉杆状态变化、目标选择、过渡、占用仲裁和松手仍由原模组处理。铅门虽不能原版单击开启，但可通过压力推动，因此允许其进入原生门把接触流程。拉杆的另一只手不再被视为外部占用，身体伸展使用原模组的双手解算，继续保留前倾与脚部支撑。

另一只手不可达或被其他姿势占用时保留可用手的原生接触；原版拉杆、木门和铁门的目标规则不变；双扇门已有各自接触目标时也不合并。切换回原版拉杆时清除新增手部的旧接触点，避免继续指向旧铅制拉杆。

安装 Touch'n Motion 时跳过 Oreganized 的第三人称固定推手姿势，避免长按推动重新覆盖吸附。铅活板门没有 Touch'n Motion 原生接触入口，本补丁不新增吸附动画；第一人称继续保留 Oreganized 的双手绘制及 Punchy 去重。验证见 [动画兼容测试](../tests/animations/README.md)。

## 1.0.19：Oreganized 铅制交互动画兼容

继承 1.0.18 的全部修复，新增 Oreganized 5.4.5 / FWA 1.3.4 / Punchy 3.2b / Touch'n Motion 1.0.5 的动画适配。铅门、铅活板门和坚固拉杆的同状态压力更新不再中断正在播放的 FWA 动画；实际开启、关闭、反转和移除继续沿用 FWA 处理。

推动期间通过 Punchy 公开 API 隐藏重复的手部及持物绘制，副手事件不再重复绘制 Oreganized 已经绘制的双手。该版本对 Touch'n Motion 的固定角度处理已在 1.0.20 中替换为被动双手吸附。目标模组缺失时由现有可选 Mixin 插件跳过。验证见 [动画兼容测试](../tests/animations/README.md)。

## 1.0.18：Ragdoll 死亡渲染与 Fresh Animations 兼容

修复 `crash-2026-11-20_22.18.03-client.txt` 中的死亡闪退：TimeScaleLib 1.3.0 的 EMF 时间插值包装器把 `EMFEntity` 无条件转换为原版 `Entity`，但 EMF 3.3.12 / ETF 7.2.7 也会向此接口提供方块实体，包括 Sable Ragdolls 0.8.1 的玩家尸体部件。Coremod 只替换这一处类型转换，让方块实体走原包装器的空实体分支，继续使用原始 partial tick；普通实体保留原有时间缩放处理。

Sable Ragdolls 的生物提取 / 重放路径原本临时切换到 EMF 保存的原版骨架，以匹配物理部件。旧代码还要求 `startOfRenderRunnable` 字段，而当前 EMF 已改为根节点的 `oneTimeRunnable`，因此兼容会话没有生效。新会话保存各部件的模型变体、网格、层级、姿态、缩放、可见性、纹理与动画状态，在提取 / 渲染期间使用原版骨架，并阻止该根节点注册到 ragdoll 方块实体的变体上下文；结束后恢复原始状态。模型与渲染层共享部件时按引用计数恢复，支持原渲染器的顺序关闭方式。

提取幼年模型时跳过 EMF 注入的额外模型根字段，让模型继续通过原本的头部 / 身体入口计算幼年缩放。

空且没有子节点的模型部件不再生成物理肢体，同时取消缺失网格时的淡蓝色染色玻璃占位绘制，覆盖旧或尚未完成同步的空部件。Fresh Animations 的正常活体模型继续使用其原有变体与动画。新状态适配只在实际 EMF API 符合时启用；旧渲染回调 API 保留原模组处理。验证方法见 [Ragdoll 测试](../tests/ragdoll/README.md)。

## 1.0.17：KubeJS Create 配方格式兼容

修复 KubeJS Create 2101.3.1-build.18 使用仅支持新格式的流体 / 产物 codec，而 Create 6.0.10 自身同时接受旧格式导致的解析差异。原生坚固板序列配方中的嵌套注液步骤在 KubeJS 读取时出现 `minecraft:fluid_tag` 未注册错误；其他附属模组的 `fluid_stack` 和旧 `item` 产物对象也产生同类回退警告。

Coremod 将 KubeJS Create 的两个 codec 引用改为 Create 自带的完整兼容 codec：流体改用 `CreateCodecs.SIZED_FLUID_INGREDIENT`，产物改用 `ProcessingOutput.CODEC`。读取新旧格式，写回当前格式；沿用原始流体标签、数量、组件、物品数量和概率，不修改配方脚本或第三方 JAR。仅检测到 KubeJS Create 且实际 Create 使用 SizedFluidIngredient API 时启用，已采用完整 codec 的代码不重复修改。验证见 [Create 配方测试](../tests/create-recipes/README.md)。

## 1.0.16：Simulated Coasters 0.1.6 扫描兼容

修复 `crash-2026-11-20_17.25.11-server.txt` 中的服务器 tick 崩溃：旧版 ZinZincFix 的区段扫描优化要求两个扫描入口各包含一次 `hasOnlyAir()` 调用，而 Simulated Coasters 0.1.6 已把判断和 palette 过滤移到共享 `skipSection()`，导致旧 Mixin 找不到注入位置。

补丁在 Mixin 准备阶段读取已发现 JAR 的扫描器字节码，只在旧方法签名、静态入口和两个直接空气检查均匹配、且入口没有原生 palette 过滤时启用优化。0.1.6 使用自身已优化的实现；0.1.5 保留原有补丁及严格的两处注入检查。无需移除过山车模组或修改世界，不依赖版本号判断。扫描结果和读取量验证见 [过山车扫描测试](../tests/coasters/README.md)。

## 1.0.15：SodiumDynamicLights 资源重载注册时机

修复 SodiumDynamicLights 文件名版本 1.0.10（模组元数据为 1.0.9）在并行 `FMLClientSetupEvent` 中直接注册资源重载监听器的问题。这会触发 ModernFix 的错误线程提示，并使光源资源定义错过首次加载；仅把调用排到主线程仍然晚于首轮监听器收集。

补丁将原有初始化移到 `RegisterClientReloadListenersEvent`，通过事件注册原始物品光源监听器，在首次资源重载开始前完成注册；客户端 setup 不再重复调用初始化。继续使用原版资源解析、实体光源处理器和水下检查，之后的资源包重载正常执行。不屏蔽 ModernFix 检查，不修改第三方 JAR，不新增运行时依赖。仅客户端安装 SodiumDynamicLights 时启用。

原始 JAR 的首次加载与重载验证见 [动态光源测试](../tests/dynamiclights/README.md)。

## 1.0.14：恢复 Xaero 原版地图拖拽

移除 XaeroPlus 2.37.2 的中键自动平移：原实现按鼠标相对按下位置的偏移，每帧持续移动地图，鼠标停住后也不会停止。补丁在 Mixin 准备前只移除 `panMouseButtonClick` 和 `panMapOnRender` 两个注入，让世界地图继续使用 Xaero 1.47.0 原有的左键按住拖拽逻辑。

没有关闭整个“WorldMap UI Additions”设置。绘图、维度切换等增强保留；`panMouseButtonRelease` 同时处理绘图的 Esc / Enter，因此保留此方法。原版拖拽的坐标、缩放、松开处理和键盘导航不被重写。仅 XaeroPlus 与世界地图都存在且两个目标注入结构匹配时启用，不修改第三方 JAR。验证见 [Xaero 拖拽测试](../tests/xaero/README.md)。

## 1.0.13：Replay 未录制缓存与恢复提示

修复 ReforgedPlayMod 0.3（ReplayMod 2.6.18 移植版）关闭自动开始录制、也未手动开始录制时，强制退出后仍提示恢复录像的问题。Replay 在等待录制时仍缓存网络数据，正常退出才过滤整段未录制的内容；补丁在录制控制器创建时持久化等待 / 自动开始状态，手动开始或恢复录制时在异步标记写入前持久化已开始状态。录制过再暂停、停止的录像仍保留恢复入口，不使用当前配置或 `duration=0` 判断旧录像。

已有缓存中明确包含从零开始的剪切标记、且从未结束剪切的录像也会跳过提示。未知、损坏、已有存档或包含编辑源文件的缓存保留恢复提示。未录制缓存移到 Replay 原有的 `.mcpr.del` 暂存目录，由其正常清理流程处理。

1.1.1 起，需要恢复的录像直接复用正常退出世界时的 `GuiSavingReplay`，仅调整恢复相关文本，采用“录像名称／X／完成”布局。保留或修改名称后点击完成，调用原生恢复并沿用正常保存的名称校验与重名处理；点击 X 清空名称后完成则放弃恢复。面板位于右上角，菜单仍可操作，切换菜单后不会跳回旧界面；多个提示沿用 Replay 的纵向堆叠布局。名称预览只读 JSON 或已有 ZIP 的元数据，不打开会消费临时改动的 ReplayFile。

仅客户端发现 `reforgedplaymod` 时启用，无新增运行时前置，不修改第三方 JAR 或录制配置。隔离验证见 [Replay 恢复测试](../tests/replay/README.md)。

## 1.0.12：启动黑屏与 PowerfulJS 炉灶接口兼容

修复模组加载失败后，资源加载重试再次失败时卡在黑屏或最后一帧的问题。原版 `abortResourcePackRecovery()` 清除加载覆盖层并打开标题页，却没有设置 `gameLoadFinished`；渲染器因此不再绘制任何普通界面，NeoForge 的错误页也没有创建。Reimagined Intro 可以在此时开始计时，但其界面同样无法渲染。

补丁仅在首次启动尚未完成、且加载器已有致命错误时接管该回退：允许界面渲染，并调用 NeoForge 原有错误页 / 崩溃报告流程。正常启动、开场动画、加载完成后的资源重载不受影响；失败后的事件总线保护继续生效。

同时修复此次日志的首个故障：PowerfulJS 2.4.0 的 `StoveMixin` 引用 Farmer's Delight 旧炉灶字段，而 1.3.4 已把状态移到 `AbstractStoveBlockEntity` 并重命名。补丁将旧字段读取转到父类 accessor，槽位数取实际库存大小，保留炉灶的 PowerfulJS 配方缓存、进度控制及真实烹饪状态。不禁用该 Mixin，不复制状态，不修改第三方 JAR，也不向其他炉灶类型添加 PowerfulJS 行为。

新版 API 按实际父类结构检测，旧版保持原路径。真实炉灶通过 29 项 GameTest，原有注液器通过 38 项回归。启动故障基线、开场动画、旧版与可选模组验证见 [启动测试](../tests/startup/README.md)、[炉灶测试](../tests/powerfuljs/README.md) 和 [排查报告](startup-black-screen-2026-11-15.zh-CN.md)。

## 1.0.11：PowerfulJS / Create 注液器接口兼容

修复 PowerfulJS 2.4.0 与 Create 6.0.10 组合的 `SpoutMixin` 启动失败。PowerfulJS 仍引用旧的 Create `FluidIngredient`，当前 `FillingRecipe.getRequiredFluid()` 已返回 NeoForge `SizedFluidIngredient`。

Coremod 在 Mixin 准备前适配这两个调用，并使用 `ingredient().test(stack)` 保留原先只匹配流体、不检查剩余数量的运行配方查询。进度接口、配方筛选、缓存及 Create 实际加工逻辑保持原样。不会把引用改到仅用于读取旧配方格式的 `FluidIngredientOld`。

仅 Create / PowerfulJS 都存在、实际 Create 方法返回新类型、PowerfulJS 仍有旧调用时转换；客户端与服务端适用，不修改第三方 JAR。旧 API 和已经迁移的新代码不重复转换。

原始组合已复现相同缺类崩溃；修复后真实模组构造 / 注册通过，隔离 GameTest 世界中的注液器 / 置物台通过 38 项配方、流体、标签、数据组件和进度检查。旧版 Create 与缺少模组的验证、开发映射适配及 ProbeJS 扩展边界见 [PowerfulJS 测试说明](../tests/powerfuljs/README.md)。

## 1.0.10：客户端加载失败后的配置连锁崩溃

2026-11-15 的四份客户端崩溃先后指向 Screenshot Viewer 1.3.4、RMH 1.1.2、Particular 1.6.1。它们读取配置前，模组加载已经失败，CLIENT / COMMON 配置未能加载；删除配置文件或逐个移除最后报错的模组不能解决这条链路。

- 在客户端 `NeoForge.EVENT_BUS` 创建时安装统一保护。加载器报告致命错误后，游戏事件不再调用模组监听器；再次调用 `start()` 也无法重新打开失败后的派发。覆盖普通和分阶段 `post`，不依赖具体模组名称。
- 加载仍正常时完整转发事件，保留 Placebo 等模组的早期自定义事件。正常加载完成后走快速路径；仅有警告不会阻止派发。模组生命周期总线、专用服务端和其他独立总线不受此保护影响。
- Particular 的声音抖动通过 Mixin 直接进入 `SoundEngine`，绕过事件总线。额外在 `ScreenShake.onSound/update` 入口检查 COMMON 配置；未加载时清空残留抖动和偏移，加载后保留原有声音筛选、强度和镜头计算。播放声音本身继续执行。

没有全局捕获配置异常、返回默认配置或提前读取 TOML。此次原始问题是 **PowerfulJS 2.4.0 引用当前 Create JAR 不存在的 `com.simibubi.create.foundation.fluid.FluidIngredient`**；后续 1.0.11 已加入上述接口适配。配置保护本身不替代原始兼容问题的修复。

保护的边界是“加载失败后的游戏事件”及已确认的直接回调；任意模组在构造函数、静态初始化或其他直接 Mixin 路径提前读取配置，仍应修复其调用时机，不能保证未来所有模组都不会再犯同类错误。原因、验证和边界见 [本次排查报告](config-loading-audit-2026-11-15.zh-CN.md) 与 [回归测试](../tests/configload/README.md)。

## Create Grappling Hooks 模型加载修复

针对 `crash-2026-11-09_21.55.29-client.txt` 中的物品渲染崩溃：

- 触发物品：`addon_gancho:plunger_launcher_test`。
- 涉及版本：Create Grappling Hooks 1.2.0、Create Simulated 1.3.2、Flywheel 1.0.6、Ponder 1.0.82。
- 原因：抓钩模组在 `FMLClientSetupEvent` 中初始化 `AddonPartialModels`，可能晚于首次资源加载时 Flywheel 收集模型的时机。烘焙结果缺少对应条目，`PartialModel.get()` 返回 `null`，随后在 `BakedModelBuffererImpl.bufferModel()` 中触发空指针异常。

补丁在 `ModelEvent.RegisterAdditional` 中显式注册以下三个 standalone 模型，让它们参与首次加载和后续资源重载：

```text
addon_gancho:item/plunger_launcher/plunger_tether
addon_gancho:item/plunger_launcher/tether_spool
addon_gancho:item/plunger_launcher/spool_joint
```

使用原模组提供的模型资源，保留其外观和渲染逻辑。仅客户端安装了 `addon_gancho` 时启用，无需新增前置模组；服务端不加载此修复类。

## Wakes 配置加载修复

针对 `crash-2026-11-09_21.28.59-client.txt`，修复 Wakes 1.4.1 在首次客户端 tick 中抛出的 `ExceptionInInitializerError`。

游戏加载期间还没有世界，`WakeClientTicker.onClientTick()` 会调用 `WakeHandler.kill()`。这个清理调用也会触发 `WakeHandler` 的静态初始化，提前读取尚未加载的 `wakeResolution` 配置，导致 `Cannot get config value before config is loaded`，并使该类初始化永久失败。

补丁仅在 `WakesConfig.CLIENT_SPEC.isLoaded()` 为假时跳过 Wakes 的客户端 tick；配置就绪后继续执行原始逻辑，包括进入世界时初始化水波、退出世界时清理实例。Mixin 仅在客户端应用，未安装 Wakes 时自动跳过。

## 客户端配置未加载时的回调保护

针对 `crash-2026-11-12_15.02.25-client.txt`，1.0.5 修复 TaCZ 1.2.0 在客户端 tick 中无条件读取趴下 / 瞄准配置的问题，并修复排查中确认的四个模组入口：

- TaCZ：客户端配置为空或尚未加载时，跳过趴下、瞄准 tick，并清除对应手柄按下状态。
- AppleSkin 3.0.9：配置加载前跳过 HUD 闪烁动画 tick。
- CoroUtil 1.21.0-1.3.9：在正常模组加载结束前保留首次配置同步标记；加载失败时不提前消费该标记。
- Curios 9.5.1：先判断是否为生存 / 创造背包界面，再读取按钮配置，避免加载错误界面触发读取。
- ForgeEndertech 12.1.4.0：先判断世界是否存在，再读取调试快捷键配置。

所有修复仅在客户端应用，未安装对应模组时自动跳过；配置就绪后执行原有逻辑。没有全局吞异常或把未加载配置替换为默认值，也不需要新增运行时前置。

此次原始启动失败是 Create 6.0.10 注册进度时访问未绑定的 `create:chocolate_bucket`，导致后续 CLIENT / COMMON 配置没有加载。上述补丁修复之后的配置异常，**不代表 Create 的注册错误已修复**。

已扫描整合包的 352 个顶层 JAR 及内嵌依赖（总计 590 个 JAR），并复核 tick、界面、输入和静态初始化候选。结果和仍需关注的路径见 [配置加载排查报告](config-loading-audit-2026-11-12.zh-CN.md)，实际字节码对照测试及验证边界见 [配置生命周期测试](../tests/configload/README.md)。

## 18:15 启动失败与纸板唱片机配置修复

1.0.8 针对 `crash-2026-11-12_18.15.46-client.txt` 修复两个已复现的问题：

- 原始启动失败：1.0.7 为 `FactoryPanelBlock` 添加了继承方法转发入口，Fluid Logistics 1.3.2 的 `getCloneItemStack` 因此成为实际覆盖方法，但没有其 Mixin 配置要求的 `@Overwrite` 注解。Coremod 为这一个方法补齐注解，保留方法字节码和严格检查，同时保留 Deployer 的自定义取物注入。客户端与服务端都应用。
- 后续客户端崩溃：CreateCardboardThings 1.21.1-1.0.2 在每次播放声音时先读取 COMMON 配置，包括菜单音乐；配置尚未加载时就会崩溃。补丁在其 `onPlaySound` 入口检查 `Config.SPEC.isLoaded()`，未就绪时暂缓该模组处理，声音事件原样继续；加载后恢复原唱片机逻辑，退出世界时的清理不受影响。未安装该模组时自动跳过。

同次日志中 WATUT 的 `minecraft:shaders/core/particle.json` 缺失发生在模组构造失败后、资源恢复到 vanilla 的阶段，不能据此判断原模组资源缺失。本次未修改 WATUT 或资源包；完整整合包重新启动后仍需确认资源加载成功。

保留原始严格覆盖设置的测试已复现 1.0.7 的异常，1.0.8 通过组合及单模组测试。配置测试覆盖原始唱片机回调的异常、菜单/唱片/普通声音、配置开关、卸载与重新挂载，以及注册失败后通过真实事件总线播放菜单音乐。测试范围见 [配置生命周期测试](../tests/configload/README.md) 和 [功能覆盖测试](../tests/overrides/README.md)。

## Northstar / Spelunkery 冰块兼容修复

针对 `crash-2026-11-10_09.28.47-client.txt` 中的启动崩溃，涉及 Northstar 0.6.6+1.21.1 和 Spelunkery 1.21.1-0.4.4。

Spelunkery 的 `IceMixin` 以优先级 1000 替换了 `IceBlock.melt()`；Northstar 的 `IceBlockMixin` 同样使用优先级 1000，向其中的 `DimensionType.ultraWarm()` 调用注入温度判断。Mixin 不允许此类注入修改相同或更高优先级的其他 Mixin 合并方法，因此在游戏 Bootstrap 阶段抛出 `InvalidInjectionException`。Northstar 配置中的 `priority: 1200` 只控制配置顺序，不是 Mixin 类的优先级。

补丁通过 NeoForge 自带的 Coremod，在 Mixin 读取 Northstar 的 `IceBlockMixin` 前，将该类默认的 1000 优先级调整为 1100。保留 Northstar 的温度、密封和破冰逻辑，以及 Spelunkery 的盐块融冰逻辑；无需新增前置，也不修改原模组 JAR。若该类已有非 1000 的显式优先级，则保持不变。

此修复适用于客户端和服务端。仅 Northstar 与 Spelunkery 同时存在时调整优先级；单独安装任一模组时跳过。

## Ponderer / Create Simulated 思索缩放兼容

1.0.6 修复 Ponderer 1.11.0 与 Create Simulated 1.3.2 同时安装时，首次打开铜桶等物品思索触发的 `interpolateScaleFactor (0/1) succeeded` 崩溃。双方原本都独占重定向 `PonderScene.scaleFactor` 的读取。

补丁通过 NeoForge Coremod 将 Ponderer 的缩放 `@Redirect` 转换为 `@ModifyExpressionValue`：接收 Simulated 插值后的结果，再执行原有的缩放覆盖与用户缩放；原来的自由预览、旋转、平移和视图偏移代码保留。同时让 Simulated 在 `screenToScene` 中也使用动画缩放，使绘制与鼠标反算使用相同的比例。没有降低注入成功次数要求，也不依赖修改原模组 JAR。

仅存在对应目标类时转换；单独安装任一模组也可使用，无新增前置。当前验证版本为 Ponder 1.0.82、Ponderer 1.11.0、Simulated 1.3.2；升级后需重新验证字节码结构。

已使用原始场景与双方 Mixin 字节码复现冲突，并验证组合缩放、缩放覆盖、冻结预览、鼠标反算，以及单模组和无模组环境。测试范围见 [思索兼容测试](../tests/ponder/README.md)。整合包 Mixin 扫描结果见 [全量排查报告](mixin-conflict-audit-2026-11-12.zh-CN.md)，其中的两组功能覆盖问题已在 1.0.7 修复。

## Deployer / Fluid Logistics 仪表取物兼容

1.0.7 修复 Deployer 0.1.3 的 `FactoryPanelBlock.getCloneItemStack` 被 Fluid Logistics 1.3.2 覆盖的问题。Deployer 自定义面板的中键取物原本可能返回普通仪表。

Coremod 将 Deployer 的隐式方法覆盖改成可取消的 HEAD 注入：命中激活的 `AbstractPanelBehaviour` 时返回其原有 `getItem()` 结果；其余情况继续执行 Fluid Logistics 的资源仪表取物和回退逻辑。原方法的局部变量同步后移，避免占用新增回调参数的位置。

Create 6.0.10 的该五参数方法来自父类，Mixin 不能直接向继承方法注入，因此补丁在 `FactoryPanelBlock` 缺少此方法时补上等价的父类转发入口。已有具体实现时不添加。单独安装 Deployer、Fluid Logistics 或两者都不安装时也保留对应行为。此修复适用于客户端和服务端。

## Moonlight / Supplementaries 制图台图标兼容

1.0.7 修复 Moonlight 3.8.2 的 `containerTick` 被 Supplementaries 4.0.2 覆盖的问题，恢复通过 `CartographyTableHelper.addSlotIcon` 注册的自定义槽位图标轮换。

Coremod 将 Moonlight 的隐式覆盖改成 TAIL 注入，保留 `hasCustomIcons()` 条件和原来的两个槽位更新；Supplementaries 的图标更新仍在原方法中执行。Moonlight 注入不再重复调用父类。若原版制图台只有继承的 `containerTick`，补上等价父类转发入口以支持单独安装 Moonlight。

两处补丁不改写原模组 JAR、不新增前置，也不调整双方优先级。原始覆盖方法及相关辅助方法的回归测试见 [功能覆盖兼容测试](../tests/overrides/README.md)。

## Xaero 玩家位置模组依赖版本修复

针对 `crash-2026-11-10_10.31.14-fml.txt`：`xaeros_playerposition` 1.0.0 将小地图的可选依赖版本锁定为 `[26.4.2]`，而整合包使用 26.6.0。可选依赖在已安装时仍需满足版本要求，因此 NeoForge 在加载模组前就会终止启动。XaeroPlus 2.37.2 同时要求小地图 26.6.0，单独降级小地图会产生新的版本冲突。

此问题通过整合包客户端的 `config/fml.toml` 修复。在原配置中，将空的 `dependencyOverrides = {}` 替换为：

```toml
dependencyOverrides = { xaeros_playerposition = ["-xaerominimap", "+xaerominimap"] }
```

`-xaerominimap` 解除玩家位置模组对小地图的依赖约束，`+xaerominimap` 保持它在小地图之后加载。此条目只适用于两个模组都启用的实例；玩家位置或小地图模组被移除 / 禁用时必须删除 `xaeros_playerposition` 条目，否则 NeoForge 会报告未知覆盖目标或依赖。保留其他模组的依赖覆盖。

可在启动前或每次调整模组后运行同步脚本（Python 3.11+）：

```powershell
python -m pip install -r tools/requirements.txt
python tools/sync_xaero_dependency.py 'E:/App/PCL/.minecraft/versions/Aeronautics'
```

脚本读取启用的顶层 `.jar` 中的模组元数据，以模组 ID 判断，忽略 `.jar.disabled` 等禁用文件；双方都存在时添加覆盖，否则移除。修改前自动备份 `fml.toml`，保留其他覆盖和注释；`--dry-run` 仅预览。这是历史手动维护方式；现推荐上述独立 Java 启动前工具，实际 PCL 实例已经接入自动同步。

该配置独立于普通 ZinZincFix JAR。整合包分发应同时包含启动前工具、备份脚本中的调用及 PCL 的启动前命令 / 等待设置；仅更新普通补丁 JAR 不会接入早期依赖同步。当前验证范围是玩家位置 1.0.0、小地图 26.6.0、世界地图 1.47.0、XaeroPlus 2.37.2。

已使用上述四个原始 JAR，在 Minecraft 1.21.1 / NeoForge 21.1.265 的隔离客户端中通过加载测试，并检查小地图边框、玩家追踪和世界地图的 Mixin 已应用，玩家追踪反射接口初始化成功。完整整合包及多人游戏中的头像显示仍需游戏内复测。

## Simulated Coasters 船体扫描优化

针对 Simulated Coasters 0.1.5 / Sable 2.0.6 的持续 tick 热点：`CoasterCartPlotScan.scanBearingCells()` 在物理回调中扫描船体的每个非空区段，每个区段逐个检查 4096 个方块，即使整个区段都没有目标 bearing 或 rivet。

补丁在 `scanBearingCells()` 和 `forEachBearingWorldCell()` 的区段过滤处增加 Minecraft 自带的 `LevelChunkSection.maybeHas()` 检查，先查询区段的方块状态 palette；确认不含目标方块时跳过整个区段。可能含有目标时继续执行原扫描，保留数量、代表位置、结果顺序以及回调行为。

每次都检查当前 palette，不跨 tick 缓存结果，因此无需为放置、拆除、组装、区块替换添加缓存失效钩子。palette 可能保留已被移除的状态，此时只会多做一次原扫描，不会漏掉新放置的目标。若目标遍布所有区段或 palette 保留大量旧状态，收益会降低。

此 Mixin 适用于客户端与服务端，未安装 Simulated Coasters 时自动跳过；无需新增前置，不修改原模组 JAR。1.0.16 起按实际扫描器字节码判断适用范围：0.1.5 保留此优化，0.1.6 使用其原生 palette 过滤；其他实现仅在旧扫描结构匹配时应用。

已用 0.1.5 JAR 中的原始扫描字节码、真实 Minecraft 区段 / palette，在 NeoForge 21.1.265 中对发布 JAR 做对照测试：覆盖空区段、负坐标、多区块、多种目标状态、即时增删、旧 palette 条目、全局 palette、区段替换、32 组随机布局和回调内修改。测试使用轻量 plot / holder 适配器，不依赖完整 Sable 世界。128 个非空区段中只有 1 个含目标的场景，两种扫描入口的方块读取均从 **524,288 次降至 4,096 次（减少 99.22%）**；这是该测试场景的读取量变化，不是整合包 FPS / MSPT 收益。完整整合包和实际船体仍需游戏内复测。

复现命令与测试范围见 [扫描回归测试](../tests/coasters/README.md)。

## AliveCombat 交互方法查询优化

针对 AliveCombat 1.6.0 的 `PassHandler.declaresMethod()`：准星拾取和交互判断会反复沿继承链反射查找方法，未找到时逐层创建 `NoSuchMethodException`。

补丁按运行时类、基类、方法名和参数类型缓存判断结果，包含未声明方法的结果。第一次查询仍调用原实现；原实现抛出的异常不缓存。缓存命中时不构造查询键或复制参数数组；首次写入复制参数数组，避免调用方后续修改污染缓存。缓存使用 `ClassValue`，不保存玩家、方块实例或世界对象，并支持并发读取。

不改变父类查找顺序、方法重载及基类声明判断，仅客户端安装 AliveCombat 时应用，无新增运行时依赖。

## Subtle Effects 环境粒子查询优化

针对 Subtle Effects 1.15.1 的两条客户端路径：

- `FireflyManager.tick()`：在原有配置、玩家入服等待、维度和季节检查之后，提前检查原逻辑必须满足的时间与光照条件。白天有天空光或方块光高于 5 的候选，不再继续查询群系和高度。保留原来的浮点时间计算和夜晚边界；提前返回之前没有消费随机数。
- `BiomeEffectsManager.tick()`：一次调用中，多个已注册粒子会重复查询同一个候选位置的群系。补丁在该次调用的局部变量中复用查询结果，表面位置的另一次群系查询仍独立执行。结果不跨调用、tick 或世界缓存，配置读取与随机数调用顺序保留。

补丁保留原粒子密度、声音、触发概率和 tick 频率，不需要降低特效配置。仅在客户端存在目标模组时启用。

新增补丁使用原版 AliveCombat / Subtle Effects JAR 进行字节码对照测试，检查交互判断、粒子/声音输出、随机数序列、配置变化以及实际 Mixin 注入。具体命令、验证结果与范围见 [客户端性能补丁测试](../tests/performance/README.md)。完整整合包中的 FPS、帧时间和分配速率收益需要同场景复测。

## 构建与安装

在仓库根目录使用 Java 21 工具链：

```powershell
.\gradlew.bat build
```

将 `build/libs/zinzincfix-1.1.7.jar` 放入整合包的 `mods` 文件夹，替换旧版 ZinZincFix，然后重启游戏。目录中只保留一个 ZinZincFix 版本。此版本包含上述兼容修复与性能补丁；使用 Northstar / Spelunkery、Simulated Coasters、Tree Physics 或仪表取物兼容修复的专用服务端也应安装此补丁，客户端配置保护、制图台图标、树叶面剔除以及 AliveCombat 与 Subtle Effects 的优化仅在客户端应用。

## 游戏内复测

1. 完全退出并重新启动客户端，确认首次资源加载完成后，将 `addon_gancho:plunger_launcher_test` 放入快捷栏不再崩溃。
2. 检查快捷栏、背包、主副手和第三人称下的发射器模型，并检查同样使用这些模型的 `addon_gancho:grapple_swing`。
3. 使用 `F3+T` 重载资源，再次检查以上物品。
4. 检查启动过程不再出现 Wakes 配置未加载异常；进入世界游泳或划船，确认水波效果正常，退出并重新进入世界后再次检查。
5. 同时安装 Northstar 和 Spelunkery 启动，确认不再出现 `IceBlockMixin` 的优先级冲突；检查盐块相邻冰块的融化，以及 Northstar 高温环境和密封区域中的冰块融化、破坏行为。
6. 使用相同船体、实体数量与位置，对比 Simulated Coasters 的 tick 耗时；检查 coaster cart / rivet 的放置、拆除、重复限制、组装和解体行为，确认不会漏检目标方块。
7. 检查 AliveCombat 准星拾取、穿过无碰撞方块的攻击、可交互方块及主副手工具的交互判断，与原版行为一致。
8. 在白天、夜晚、洞穴及有方块光源的位置检查萤火虫，在花林等群系检查粒子；切换配置、世界与维度后再次确认，并用相同路线录制帧时间与 JFR 分配采样。
9. 启动后检查 TaCZ 按住 / 切换瞄准和趴下、键盘与手柄输入，AppleSkin 食物闪烁，Curios 生存 / 创造背包按钮，以及 ForgeEndertech 调试快捷键。若仍有加载失败，优先检查日志中的原始注册错误。
10. 打开铜桶及其他思索，检查播放、暂停、拖动进度、用户缩放和自由预览；缩放动画中检查方块高亮位置。此版本需要完全重启游戏才会生效。
11. 在同一仪表方块的不同槽位安装 Deployer 自定义面板、Fluid Logistics 资源仪表和普通仪表，逐个中键取物；再切换激活状态并替换面板检查。
12. 打开制图台，检查 Supplementaries 原有图标轮换和 Moonlight 注册的自定义图标都继续更新；有其他模组修改制图台时一起复测显示效果。
13. 确认启动日志不再出现 Fluid Logistics 的 `@Overwrite is required` 错误；检查菜单音乐和纸板唱片机声音，退出世界后再次进入检查唱片机。
