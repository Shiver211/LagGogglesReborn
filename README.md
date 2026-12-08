# LagGoggles Reborn

Minecraft 1.12.2 的 Tick / 渲染耗时分析器。LagGoggles 的重置版。**不再需要前置 TickCentral**。

## 使用

- `Insert` 打开菜单，可在按键绑定里修改。鼠标滚轮调整时长，选择 **WORLD** 或 **FPS**。
- **WORLD** 在服务端记录实体、方块实体、随机刻、计划刻和 Forge 订阅者。除世界的正常更新外，也识别模组加速器直接调用的 tick 方法；热力图的区块颜色表示区块内被采样方块的合计。
- **FPS** 在客户端记录实体与方块实体渲染、客户端事件及实际世界渲染帧数。
- **准心目标**：对准实体或方块按 `Insert`，将鼠标移到时长按钮上滚动调整，点击「监控：目标名」。开始后无需一直瞄准。屏幕顶部中央显示目标和倒计时，完成后自动打开报告，报告中可分别查看客户端逻辑、客户端渲染、服务端逻辑的次数、总耗时、单次峰值和每刻/帧均值。
- `/laggoggles start 15` 在服务端采集 15 秒；`/laggoggles dump` 把最近一次 WORLD 结果输出到聊天或服务端控制台。
- 只安装客户端时可分析本地 FPS；要取远程 WORLD 数据，服务器也必须安装。服务器端可单独用命令分析。

## 构建

```powershell
# 用 JDK 25 启动 Gradle；RFG 为产物使用 Java 8 字节码。
.\gradlew.bat build
# 可选：用实例实际的 JVM 再跑同一套回归，不启动游戏。
.\gradlew.bat testTargetJvm
```

---

# LagGoggles Reborn

A Minecraft 1.12.2 tick/render performance profiler and a reborn edition of LagGoggles. **TickCentral is no longer required.**

## Usage

- Press `Insert` to open the menu. The keybind can be changed in the Controls menu. Use the mouse wheel to adjust the duration, then choose **WORLD** or **FPS**.
- **WORLD** records entities, tile entities, random ticks, scheduled ticks, and Forge subscribers on the server. In addition to normal world updates, it detects tick methods called directly by modded tick accelerators. In the heatmap, each chunk's color represents the combined total of the sampled blocks inside that chunk.
- **FPS** records entity and tile entity rendering, client events, and actual world render frames on the client.
- **Crosshair target**: Aim at an entity or block and press `Insert`, move the mouse over the duration button and use the mouse wheel to adjust it, then click "Monitor: Target Name". It is not necessary to keep aiming at the target after profiling starts. The target name and countdown are shown in the top center of the screen. When profiling finishes, the report opens automatically; the report separately shows the client logic, client rendering, and server logic counts, total time, peak time per call, and average per tick/frame.
- Run `/laggoggles start 15` on the server to collect 15 seconds of data; run `/laggoggles dump` to output the most recent WORLD result to chat or the server console.
- With only the client installed, you can analyze local FPS. To retrieve remote WORLD data, the mod must also be installed on the server. Server-side profiling can be performed independently with commands.

## Building

```powershell
# Start Gradle with JDK 25; RFG produces Java 8 bytecode for artifacts.
.\gradlew.bat build
# Optional: run the same regression suite with the JVM from the current instance without starting the game.
.\gradlew.bat testTargetJvm
```
