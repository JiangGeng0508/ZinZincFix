# ZinZincFix 第三方声明

Copyright (c) 2026 zinzinc and contributors.

ZinZincFix 自有代码、文档和构建配置以 GNU Affero General Public License v3（`AGPL-3.0-only`）发布，完整条款见 [LICENSE](LICENSE)。源码位于 https://github.com/JiangGeng0508/ZinZincFix 。第三方原始内容保留各自的版权与许可证；本项目的许可声明不替换这些条款。

第三方许可证正文集中存放于 `third_party/licenses/`，并随正式 JAR 和完整源码归档分发。根目录的 `LICENSE` 声明项目自有内容的许可证；此目录布局避免 Gitea 将第三方声明作为 REUSE 的项目许可证列表展示。

| 内容 | 上游 | 许可证与声明 |
| --- | --- | --- |
| NeoForge MDK 衍生的构建配置、元数据配置及入口结构 | https://github.com/NeoForged/MDK | [MIT 原始声明](third_party/licenses/NeoForge-MDK-MIT.txt)；项目修改使用 AGPLv3 |
| Gradle Wrapper 脚本和 JAR | https://github.com/gradle/gradle | [Apache License 2.0](third_party/licenses/Gradle-Apache-2.0.txt)；脚本保留原始版权头 |
| prelaunch 内置 NightConfig core / toml 3.8.3 | https://github.com/TheElectronWill/night-config/tree/v3.8.3 | [GNU LGPLv3](third_party/licenses/NightConfig-LGPL-3.0.txt) 及其引用的 [GNU GPLv3](third_party/licenses/GPL-3.0.txt)；使用未经修改的库 |
| prelaunch 内置 ASM / ASM Tree 9.8 | https://asm.ow2.io/ | [BSD 3-Clause](third_party/licenses/ASM-BSD-3-Clause.txt)；使用未经修改的库 |

NightConfig 源码可从上述 v3.8.3 链接获取。ASM 源码位于 https://gitlab.ow2.org/asm/asm/-/tree/ASM_9_8 ，也可通过 Maven Central 的 `org.ow2.asm:asm:9.8:sources` 与 `org.ow2.asm:asm-tree:9.8:sources` 获取。构建 prelaunch 的全部项目源码和依赖版本在源码归档中提供，可修改 Gradle 依赖后重新构建。

Minecraft、NeoForge、Wakes 和各兼容目标模组不是本项目的源码或再许可对象。普通 ZinZincFix Mod JAR 不内置这些模组；测试代码、下载的原始模组及诊断资源不进入正式 Mod JAR。
