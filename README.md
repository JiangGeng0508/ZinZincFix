# ZinZincFix

Minecraft 1.21.1 / NeoForge 21.1.265+ 整合包兼容与性能补丁。对应模组未安装时，自动跳过相关补丁。

当前版本：**1.2.5**。源码与反馈：[GitHub](https://github.com/JiangGeng0508/ZinZincFix) · [问题反馈](https://github.com/JiangGeng0508/ZinZincFix/issues) · [更新记录](CHANGELOG.md)。

## 构建与安装

使用 JDK 21 构建：

```powershell
.\gradlew.bat build
```

Linux / macOS 使用 `./gradlew build`。

- `build/libs/zinzincfix-1.2.5.jar`：放入 `mods`，替换旧版 Mod JAR。
- `build/libs/zinzincfix-prelaunch.jar`：独立启动前工具，通过启动器调用；接入方法见 [功能详情](docs/features.md)，不要放入 `mods`。
- `build/libs/zinzincfix-1.2.5-sources.jar`：Mod 源码。
- `build/distributions/zinzincfix-1.2.5-sources.zip`：完整项目源码，包含 prelaunch、构建脚本、文档和测试。

## 许可证

项目自有内容使用 **GNU Affero General Public License v3（AGPLv3）**，SPDX 标识为 `AGPL-3.0-only`。完整条款见 [LICENSE](LICENSE)，第三方版权与许可见 [NOTICE.md](NOTICE.md)；正式 JAR 内附相应声明。

## 功能

在「模组 → ZinZincFix → 配置」中可以逐项切换补丁，也可以编辑实例目录下的 `config/zinzincfix-patches.toml`。所有开关默认开启，修改后重启对应的客户端或专用服务器生效。

- **EMF Compat / Carry On / ParCool**：搬运方块或实体期间停用跑酷动作，保留 EMF Compat 的搬运姿势，放下后恢复。
- **Multi Mine / Simulated Coasters**：修复挖到一半松手或换方块后无法正确续挖的问题。
- **Hands-On Delight**：砧板每次完成切割默认处理 1 份原料，可设为 1–16。
- **Offgrid / Hands-On Delight / Touch'n Motion / FWA**：修复同格附加层的切菜板交互与界面定位、按钮和门的接触动画，以及各层独立的方块动画。

- **World Play Time** 在选档界面显示本实例所有本地存档的累计游玩时间，删档后仍保留。
- **DnDesires / Create Better FPS / Sodium**：修复液压机加热及超级加热配方在 JEI、EMI 中的燃烧室绘制。
- **Create: Food**：修复放置石头、磨制黑石和木板时误将底块合成为压力板的问题，保留展示食物的加工交互。
- **Oreganized / FWA / Punchy / Touch'n Motion**：保留铅制方块触发时的平滑动画，隐藏重复的第一人称手部；铅制拉杆和铅门沿用 Touch'n Motion 的被动吸附，扩展为双手。使用钓鱼竿时让 Punchy 沿用原版双手与竿的变换，保持鱼线连接在竿上。
- **Replay**：未开启录制时不提示恢复录像；恢复提示使用正常保存时的右上角“录像名称／X／完成”面板，可改名恢复或放弃。
- **Replay 回放菜单**：修复列表时间戳名称的下划线穿透重命名、删除、编辑等弹窗的问题。
- **Ji AFK Cinematic / Replay**：跳过无原版移动输入的摄像机玩家，避免回放期间活动监控闪退，正常游戏仍使用原生 AFK 检测。
- **Replay / Spatial GUI**：暂停、继续、开始和停止录制按钮随暂停菜单一起变换，保留原生录制操作。
- **Veil / Sodium**：适配 Sodium 0.8.14 的 `ModelQuadView` 重命名，修复进入世界时水流渲染 Mixin 注入崩溃，其他 Veil Sodium 补丁保持不变。
- **EnhancedVisuals / Sable**：物理屋顶遮雨时停止新增屏幕雨滴，屋顶移动或旋转后实时更新。
- **Seamless Loading Screen / Last World Panorama**：退出世界时保留截图与全景图，避免绘制帧内递归退出导致 GPU 计时器崩溃。
- **Last World Panorama / Iris**：修复六面截图只有纯雾色的问题，兼容关闭与开启光影的拍摄，拍摄结束或失败后恢复原渲染目标。
- **Iris / Sable Ragdolls**：修复开启光影后生物遗体因顶点数组绑定失效而在部分视角消失的问题。
- **CC: Modern**：修复缺少 CC: Terminals 时镐子挖掘标签加载失败，恢复石头和矿石的工具等级判定及掉落。
- **清空聊天记录**：客户端指令 `/clearchat` 或 `/zinzincfix clearchat`，与 F3+D 一样清理聊天显示，保留已发送的输入历史，无需管理员权限。
- **EnhancedVisuals / Replay**：用录像中的原玩家身份识别自己投掷的风弹，保留“忽略自己的风弹”配置在回放中的效果。
- **Tree Physics / Create: Garnished**：混合树冠完整进入物理树，Fancy 模式下剔除对应叶片之间的内部接触面。
- **Sable Ragdolls / EMF / TimeScaleLib**：修复死亡闪退及 Fresh Animations 下的骨架错位、蓝色占位部件，将 Fresh 的独立眼白、瞳孔、嘴部和眉毛绑定到物理头部，保留羊毛层下的面部。
- **FTB Essentials / Give Me Kit**：工具包跨存档持久化，自动导入已有工具包，保留物品组件与设置。
- **XaeroPlus**：移除中键自动平移，恢复 Xaero 原版地图拖拽。
- **Xaero 玩家位置**：启动前自动同步小地图依赖覆盖，适配模组启用与禁用。
- **CustomSkinLoader**：避免依赖检查失败时提前退出，使原始错误界面正常显示。
- **客户端启动保护**：阻止加载失败后的配置连锁崩溃，修复资源恢复失败后的黑屏。
- **KubeJS Create**：兼容新旧流体及产物格式，修复序列配方解析失败。
- **PowerfulJS**：适配 Create 注液器与 Farmer's Delight 炉灶接口。
- **SodiumDynamicLights**：修正资源重载监听器的注册时机。
- **Create Grappling Hooks**：修复抓钩发射器模型加载崩溃。
- **配置回调保护**：修复 Wakes、TaCZ、AppleSkin、CoroUtil、Curios、ForgeEndertech、CreateCardboardThings 和 Particular 提前读取配置的问题。
- **Northstar / Spelunkery**：修复冰块 Mixin 冲突。
- **Ponderer / Create Simulated**：兼容思索缩放与鼠标坐标反算。
- **Deployer / Fluid Logistics**：修复仪表中键取物及覆盖方法冲突。
- **Moonlight / Supplementaries**：恢复制图台自定义槽位图标轮换。
- **Simulated Coasters**：优化旧版船体扫描，并兼容新版原生优化。
- **AliveCombat**：缓存交互方法查询，减少重复反射。
- **Subtle Effects**：减少环境粒子的重复群系与光照查询。

详细原理、适用条件、构建安装与验证记录见 [功能详情](docs/features.md)。启动前工具的接入说明也在该文档中。
