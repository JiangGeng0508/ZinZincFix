# Carry On / ParCool 回归

使用 Minecraft 1.21.1、NeoForge 21.1.265、Carry On 2.2.6.13、ParCool 3.4.3.3、EMF Compat: Carry On 2.2.0、EMF Compat: ParCool 1.0.1 和所需的 EMF、ETF、EMF Compat Core。

```powershell
.\gradlew.bat --offline --no-configuration-cache -I tests/carryon-parcool/smoke.gradle `
    '-PcarryMods=E:/App/PCL/.minecraft/versions/Aeronautics/mods' build carryParkourProbeJar
```

在含上述模组、ZinZincFix 和 `build/carry-parkour-smoke/carry-parkour-probe.jar` 的独立客户端目录中添加空文件 `.carry-parkour-smoke`。探针创建平坦世界，让 ParCool 进入匍匐，再用 Carry On 的正常服务端流程先搬箱子、再搬猪。验证客户端收到真实搬运状态后，当前动作走原生结束事件，各动作的起招及继续事件均被拦截，旧的跑酷 Animator 被清除，蓄力跳不产生额外速度。每次放下后都检查动作可以重新触发。

另在独立实例设置 `[gameplay]` 下的 `carryOnParkour = false`，并传入 `-DcarryParkourSmoke.disabled=true`，验证关闭该开关可以恢复原先的跑酷行为。控制台成功时显示 `CARRY PARKOUR PASS`。
