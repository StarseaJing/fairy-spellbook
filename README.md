
# 妖精魔法书 · Minecraft 1.21.1 NeoForge

运行环境为 Java 21、Minecraft Java 1.21.1、NeoForge 21.1。需要 Touhou Little Maid、Iron's Spells 'n Spellbooks 及其前置。构建和回归验证使用 NeoForge 21.1.268、车万女仆 1.5.4 和铁魔法 3.16.5。万法皆通女仆为可选联动。

## 构建与测试

在 Java 21 环境中运行以下命令。Windows 使用 `.\gradlew.bat`。

```sh
./gradlew build
./gradlew stagewrightTestNeoforge
```

安装包在 `build/libs/`，Stagewright 报告在 `build/reports/tests/stagewrightTestNeoforge/`。回归包含专用服和集成客户端场景，运行客户端场景需要图形环境。

构建脚本参考 [Touhou Little Maid: Spell 的 1.21 NeoForge 分支](https://github.com/Gardelll/Touhou-Little-Maid-Spell/tree/1.21-neoforge)。
