# LagGoggles Reborn

Minecraft 1.12.2 的 Tick / 渲染耗时分析器。沿用 `laggoggles` 模组 ID、`Insert` 快捷键和旧版服务器配置；不要与原版 LagGoggles 同时安装。**不需要 TickCentral**，也不需要给目标 Cleanroom 实例额外安装一份 Mixin。

## 使用

- `Insert` 打开菜单，可在按键绑定里修改。鼠标滚轮调整时长，选择 **WORLD** 或 **FPS**。
- **WORLD** 在服务端记录实体、方块实体、随机刻、计划刻和 Forge 订阅者。除世界的正常更新外，也识别模组加速器直接调用的 tick 方法；热力图的区块颜色表示区块内被采样方块的合计，不是整区块 tick 耗时。
- **FPS** 在客户端记录实体与方块实体渲染、客户端事件及实际世界渲染帧数。数字是 CPU 端执行时间，不是显卡执行时间。查看排行、按类型汇总，或在世界中显示颜色与耗时。叠层显示上次结果，不会持续采集。
- `/laggoggles start 15` 在服务端采集 15 秒；`/laggoggles dump` 把最近一次 WORLD 结果输出到聊天或服务端控制台。非管理员看到的对象由服务器权限和距离限制决定；双击传送需要 `FULL` 权限。
- 只安装客户端时可分析本地 FPS；要取远程 WORLD 数据，服务器也必须安装。服务器端可单独用命令分析。

## 构建

```powershell
# 用 JDK 25 启动 Gradle；RFG 为产物使用 Java 8 字节码。
.\gradlew.bat build
# 可选：用实例实际的 JVM 再跑同一套回归，不启动游戏。
.\gradlew.bat testTargetJvm
```

上游：Terminator_NL 的 LagGoggles。
