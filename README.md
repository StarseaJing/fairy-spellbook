
# 妖精魔法书 · Minecraft 1.21.1 NeoForge

运行环境为 Java 21、Minecraft Java 1.21.1、NeoForge 21.1。需要 Touhou Little Maid、Iron's Spells 'n Spellbooks 及其前置。构建和回归验证使用 NeoForge 21.1.268、车万女仆 1.5.4、铁魔法 4.0.0、Skillcasting 1.21.1-1.0.0、Iron's Lib 1.21.1-2.5.1 和 GeckoLib 4.9.6。通用 JAR 在启动时选择对应的铁魔法适配，已验证 3.16.5 和 4.0.0。铁魔法 4.x 需要 Skillcasting。万法皆通女仆为可选联动。

## 构建通用 JAR

分别在旧版适配分支（`neoforge-1.21.1`）和 4.x 适配分支（`neoforge-1.21.1-iron4`）构建 JAR。在 4.x 工程中向 `universalJar` 传入旧版构建产物。

复建 1.0.3 正式版时，旧版适配使用 [9e7f42f](https://github.com/StarseaJing/fairy-spellbook/commit/9e7f42f621243f5d76e3e6207035695b315ce95a)，4.x 使用 `v1.0.3-neoforge-1.21.1` 标签。

复建 1.0.3 手部蓄力补充版时，旧版适配使用 [2b09b40](https://github.com/StarseaJing/fairy-spellbook/commit/2b09b40b43a62eb9e1e3b0183c1018c6f836df8a)，4.x 使用 [82d6384](https://github.com/StarseaJing/fairy-spellbook/commit/82d63849b1659ee53a3f5211ca95cce30f47a0ae)。

```sh
./gradlew universalJar -PlegacyModJar="/path/to/iron3/build/libs/fairy_spellbook-1.21.1-neoforge-1.0.4.jar"
```

安装 `build/libs/` 下文件名带 `-universal` 的 JAR。这个 JAR 自带两套适配代码，搭配当前整合包对应的铁魔法及其前置使用。

## 构建与测试

在 Java 21 环境中运行以下命令。Windows 使用 `.\gradlew.bat`。

```sh
./gradlew build
./gradlew stagewrightTestNeoforge
```

安装包在 `build/libs/`，Stagewright 报告在 `build/reports/tests/stagewrightTestNeoforge/`。回归包含专用服和集成客户端场景，运行客户端场景需要图形环境。

构建脚本参考 [Touhou Little Maid: Spell 的 1.21 NeoForge 分支](https://github.com/Gardelll/Touhou-Little-Maid-Spell/tree/1.21-neoforge)。
