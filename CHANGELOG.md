# 更新记录

## 1.1.0 — 2026-11-24

- 自有项目内容正式采用 GNU Affero General Public License v3（`AGPL-3.0-only`），补全第三方声明，正式 JAR 附带许可证正文。
- 移除 NeoForge MDK 示例配置与注释，补全项目名称、作者、源码与问题反馈地址、Maven 发布信息；元数据配置移至 `src/main/metadata/`。
- 构建同时生成 Mod、独立 prelaunch 工具、Mod 源码 JAR 和包含构建脚本、prelaunch、文档及测试的完整项目源码归档；CI 保存构建产物并运行启动前同步测试。
- 修正 Touch'n Motion 适配：铅制拉杆和铅门使用被动双手接触，保留原生身体伸展、占用仲裁和松手流程；移除固定推手角度和外部双臂占用。
- 保留 1.0.19 的 Oreganized / FWA / Punchy 兼容以及此前 Ragdoll / EMF / TimeScaleLib、启动保护、配方与性能修复。

详细功能和适用条件见 [功能详情](docs/features.md)，专项验证记录见 `tests/` 下各 README。

本版验证：JDK 21 构建、正式 JAR / 源码归档 / Maven 元数据校验通过；prelaunch 与依赖同步共 8 项 Python 测试通过；打包的 1.1.0 在隔离客户端通过 26 项被动接触和 33 项动画兼容检查。未在完整整合包中复测。
