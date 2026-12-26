# 妖精魔法书 · 1.0.0-r1

Minecraft Java 1.20.1 / Forge / Java 17。模组 ID 为 `fairy_spellbook`，当前处于首次发布前的开发阶段。见[更新日志](CHANGELOG.md)和[审计记录](docs/AUDIT.md)。

模组作者：星海境。

运行依赖 **Touhou Little Maid（车万女仆本体）**、**Iron's Spells 'n Spellbooks（铁魔法）** 以及它们各自的前置。不需要安装或构建 Touhou Little Maid: Spell。多人联调时，客户端和服务端使用同一份构建。

## 万法女仆联动（可选）

使用本次同步更新的万法女仆时，智能施法按以下规则处理。万法工程仅新增 6 条智能施法默认标记，不需要为本模组添加 Java 代码。两者互不作为前置。

|法术|万法默认标记|行为|
|---|---|---|
|妖精盛宴、冰之妖精|`SUMMON`|在女仆附近生成，驯服给主人，临时召唤记录归施法女仆；玩家专属的野生琪露诺遭遇不由女仆触发。|
|妖精祝福|`OWNER_BUFF`|默认给主人施放，结算时复核友方关系。|
|生命联结|`SELF_BUFF`|以女仆为中心，在 32 格内寻找同主妖精；没有需要联结的目标时女仆不施放。|
|冻符「完美冻结」|`DEFAULT`|范围攻击。女仆的攻击目标须在 20 格内且不是友军。|
|生灵颂歌|仅玩家|目录按 `DEFAULT` 占位；妖精魔法书通过可选 Mixin 在万法选法时排除，并在法术自身检查施法者。|

妖精魔法书将临时召唤物注册为 `fairy_spellbook:summoned_fairy` 和 `fairy_spellbook:summoned_cirno`，使用铁魔法 `IMagicSummon` 接口响应召回。永久妖精和野生琪露诺不实现该接口。玩家专用限制不依赖万法；若没有万法或选法钩子不可用，法术自身仍会拒绝非玩家施法。

生灵颂歌期间，玩家与 32 格内的己方女仆按相同规则获得铁魔法属性：每只歌唱妖精按法术等级提供法力恢复 +30% / 40% / 50%（乘算总值）、冷却缩减 +5% / 10% / 15%（加算）。万法会读取冷却缩减；当前万法的铁魔法施法不扣法力，此次没有新增耗蓝机制。冷却缩减由铁魔法公式结算，不等于直接按同一百分比缩短剩余冷却。

## 施法配置

妖精使用自己的 `config/fairy_spellbook-common.toml`。`casting.spellBlacklist` 对读卷轴、实际施法和妖精盛宴抽选生效。默认仅禁用 `irons_spellbooks:spectral_hammer`。允许完整法术 ID、以 `regex:` 开头的整串正则，或空数组 `[]`。例如：

```toml
[casting]
spellBlacklist = ["irons_spellbooks:spectral_hammer", "regex:example:ice_.*"]
```

配置加载和重载时编译规则，无效正则会记入日志并跳过。`fairyFeast` 各随机池支持已注册的扩展法术 ID；未注册的条目会跳过。默认池不再列出 MaidSpell 的 7 个专属法术，这些法术并非妖精魔法书自带的 6 个法术。

## 开发接口

- `api.CombatHealth`：自定义实体可提供实际战斗生命和上限；普通实体沿用原版生命和死亡判断。
- `api.FairySuppressionZone`：在服务端主线程调用 `refresh(owner, radius)` 续期、`release(owner)` 撤销。各世界独立，超过 40 tick 未刷新即失效。未登记区域时不限制妖精；该表不读取其他模组的私有状态。
- `data.FairyAlliance`：解析队伍、主人、弹射物及召唤物的归属。女仆属性通过本体及铁魔法 API 注册。

以上类均在 `cn.blockforge.generated.fairyspellbook` 下。复用部分按 MIT 署名，见 [许可证](LICENSE)。

## 从源码构建

安装 JDK 17，在项目根目录运行以下命令。仓库自带 Gradle 8.8 Wrapper，不需要预装 Gradle、准备 `libs` 或下载万法源码。首次构建需要联网下载 Gradle 和 Maven 依赖，缓存完整后可追加 `--offline`。

| 环境 | 构建并测试 | 只运行测试 |
| --- | --- | --- |
| Windows PowerShell | `.\gradlew.bat clean build` | `.\gradlew.bat test` |
| Linux / macOS | `./gradlew clean build` | `./gradlew test` |

构建使用 ForgeGradle 6.0.53、Forge 47.4.2 和 Parchment 2023.08.20。版本配置见 `gradle.properties`。重混淆后的安装包位于 `build/libs/`，测试报告位于 `build/reports/tests/test/index.html`。
