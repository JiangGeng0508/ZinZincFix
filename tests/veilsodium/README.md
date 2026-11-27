# Veil / Sodium 0.8.14 四边形 API 回归

Minecraft 1.21.1 / NeoForge 21.1.265。读取 Aeronautics 实例中的原始 Sable 2.0.6（内嵌 Veil 4.3.2）和 Sodium 0.8.14-beta.2 JAR，不修改第三方 JAR。

```powershell
.\gradlew.bat --no-configuration-cache -I tests/veilsodium/smoke.gradle `
  '-PveilSodiumMods=E:\App\PCL\.minecraft\versions\Aeronautics\mods' veilSodiumTest
```

测试直接执行 `src/main/resources/coremods/veil_sodium_0814.js`，对真实的 `DefaultFluidRendererMixin` 类运行转换器，并验证：

- Veil / Sodium 任一标志关闭时，class 保持不变。
- 启用后只有一个 `@Inject` 目标从 `getTexV(I)F` 改为 `sodium$getTexV(I)F`。
- 回调中的 `getFaceNormal()I` 同步改为 `sodium$getFaceNormal()I`。
- 修改后的两个方法都真实存在于 Sodium 0.8.14 的 `ModelQuadView`，且 Sodium 的 `writeQuad` 同样调用新名称。
- 除这两个方法外没有残留的 `ModelQuadView` 旧 API 引用。

这是字节码级定向测试，不加载完整客户端或世界；进入存档后的水面渲染仍需在完整实例中确认。
