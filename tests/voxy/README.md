# Voxy 节点请求批次恢复

对应 `crash-2026-12-02_19.53.32-client.txt`，Minecraft 1.21.1 / NeoForge 21.1.265，Voxy 0.2.20-beta+neoforge。本实例的 Voxy 为带有节点请求超时重试的分支；同版本号的其他构建不一定适用。

崩溃报告的首个原因位于 `AsyncNodeManager.run:237`：读取已发布批次的原生内存头部后，请求数为负数或超过分配长度。发布端本来已校验并重写该计数，因此现有日志不足以确定原生内存头部为何失效；不能据此认定 Sable、显卡或存档损坏。

补丁只在消费端头部读取后插入一次校验。正常计数原样返回；非法计数返回零，丢弃整批负载，经原有 `finally` 释放批次，并继续原有工作量扣减与后续批次处理。不会把异常计数截断到容量后继续读取负载，不捕获 `NodeManager.processRequest` 的异常。分配长度不足头部时仍保留原有异常。警告首次出现及每累计 256 批输出一次。

启用需要全部满足：已发现 `voxy`、元数据版本为 `0.2.20-beta+neoforge`、原始着色器包含已核对的 96 帧超时重试逻辑、`compatibility.voxyRequestBatches` 未关闭，以及原始消费端的头部读取和长度校验字节码完全匹配。恢复行为依赖此着色器重新提交未被 CPU 处理的请求。

## 原始字节码与原生内存回归

使用 Java 21，在仓库根目录运行：

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
.\gradlew.bat --no-configuration-cache -I tests/voxy/smoke.gradle '-PvoxyMods=E:\App\PCL\.minecraft\versions\Aeronautics\mods' voxyBatchTest
```

测试从安装 JAR 读取原始 `AsyncNodeManager.run`，只提取请求循环及其真实异常处理表；使用原始 `NodeBatchQueue`、`MemoryBuffer`、`UnsafeUtil` 和原生分配。只替换不在本测试范围内的下游网格生成器与调试配置入口。通过直接修改已发布副本的头部注入崩溃输入；这不代表已重现原始内存失效的成因。

覆盖原始负数和越界计数崩溃、补丁恢复、整批丢弃、后续正常请求、空批次、带填充的有效批次、64 位坐标顺序、64 批处理上限、所有权和原生内存释放、下游异常保留、开关关闭、转换幂等和不匹配签名跳过。默认从同一 Minecraft 安装中读取 Windows x64 的 LWJGL 3.3.3 原生库；其他环境可用 `-PvoxyNatives=<本机原生库JAR>` 指定。

## NeoForge 实际转换流水线

```powershell
.\gradlew.bat --no-configuration-cache -I tests/voxy/smoke.gradle '-PvoxyMods=E:\App\PCL\.minecraft\versions\Aeronautics\mods' -PvoxyLaunch -PvoxyMode=patched runServer
```

将 `voxyMode` 依次设为 `patched`、`disabled`、`no-retry`、`absent`。测试加载发布版 ZinZincFix JAR，通过真实模组发现、插件标志与 Coremod 沙箱处理提取出的原始请求循环。分别检查补丁生效、配置关闭、没有已确认的重试着色器，以及未发现 Voxy 的情况。测试只退出其自身的隔离进程，不进入玩家存档。

此回归不加载完整 Voxy 渲染器，不验证真实 GPU 读回、维度切换后的画面或完整整合包的长期稳定性。安装后仍需重启客户端，复测原先触发崩溃的维度切换操作。

2026-12-02 验证：原始字节码与原生内存回归通过 135 项检查；发布版 1.2.3 的 NeoForge 转换流水线在 `patched`、`disabled`、`no-retry` 三种组合各通过 6 项检查，`absent` 通过 1 项检查。日志位于 `build/voxy-batch-final.log`、`build/voxy-launch-patched-final.log` 和 `build/voxy-launch-{disabled,no-retry,absent}.log`。
