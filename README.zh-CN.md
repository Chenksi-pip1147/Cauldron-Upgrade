[English](./README.md) | **简体中文**

# 炼药锅升级 1.0.0

适用于 Minecraft Java 版 1.21.1、NeoForge 21.1.216 及同分支后续版本、Java 21。模组 ID 为 `cauldron_upgrade`。

## 安装

把 `CauldronUpgrade-1.21.1-1.0.0.jar` 放进当前游戏实例的 `mods` 文件夹。多人游戏需服务端和客户端都安装。启动后所有基础功能立即启用。可选安装 JEI 查看配方，或安装 Jade 查看锅内药水效果、时长和染色水颜色。

**与共鸣之心（`soul_resonance`）互斥**。即使共鸣之心关闭了炼药锅优化，NeoForge 也会阻止两个模组共同加载。请在独立游戏实例里使用。独立版采用自己的注册 ID、配置和数据包，没有自动转换旧存档物品、流体和配方的功能。请保留原存档和整合包，避免直接移除共鸣之心后进入旧存档。

## 快速使用

- 创造模式物品栏“炼药锅升级”中有炼药棒、药水桶和药水配方编辑器。
- 对空锅使用普通药水瓶，每锅最多装三瓶。不同效果或不同持续时间的药水混装会蒸发。普通箭每支消耗 25 mB，满锅可制作 40 支药箭。玻璃瓶可分装，满锅可用桶取走。接触药水流体的生物会获得适用效果，持续型效果单次最多施加 10 秒。
- 对装水的锅使用染料可以反复混色。未染色的皮革装备每件消耗 250 mB 染色水。染色水支持瓶装、桶装、流动和再次收集。
- 在工作台从右上到左下斜放三根烈焰棒，左上角放玻璃，合成炼药棒。再与烈焰粉合成，最多存 9 份，超出的烈焰粉留在合成格中。
- 炼药前加满普通水，按顺序逐个丢入单件材料。瞄准锅内，手持装好燃料的炼药棒长按右键 5 秒。中断会重置搅拌进度。在炼制完成前不能取走混合液。

### 内置配方

| 成品 | 材料顺序，每项 1 个 | 炼药棒额外消耗 |
| --- | --- | --- |
| 力量 I，3 分钟 | 下界疣 → 烈焰粉 → 烈焰粉 → 萤石粉 | 1 份 |
| 力量 I，8 分钟 | 下界疣 → 烈焰粉 → 红石粉 → 烈焰粉 | 2 份 |
| 发光 I、急迫 II、力量 I，各 3 分钟 | 下界疣 → 烈焰粉 → 下界疣 → 糖 → 牛排 → 金粒 → 发酵蛛眼 | 1 份 |

## 独立配置

在模组列表选择“炼药锅升级”并打开配置界面，也可编辑 `config/cauldron_upgrade-common.toml` 中的 `[cauldron_upgrade]`。保存后重启游戏或对应服务器生效。多人游戏的实际规则由服务器决定。

| 键 | 默认值 | 用途 |
| --- | --- | --- |
| `failure_chance` | 25 | 单件错投时触发销毁的百分比 |
| `break_chance_min` | 15 | 触发销毁时摧毁炼药锅的概率下限 |
| `break_chance_max` | 25 | 概率上限，界面留空或在 TOML 写成 `""` 可固定使用下限 |
| `batch_loss_percent` | 50 | 批量投入时随机销毁的数量占比，向上取整，至少 1 个 |
| `drop_iron` | true | 炼药失败导致锅损毁时掉落 1 至 3 个铁锭 |
| `all_fluids` | false | 额外允许其他模组注册的满锅流体流出，开启前有风险提示 |
| `blocked_spills` | [] | 打碎满锅时禁止流出的流体 ID 列表，也可填写原版流体 |

百分比均为 0 至 100 的整数。默认打破满锅时，水、熔岩、药水和染色水可流出。禁用列表只作用于打破时的流出行为。

## 药水配方编辑器

单人存档所有者或具有 2 级及以上命令权限的玩家输入 `/srldev` 开启编辑权限，再次输入可关闭。未开启时物品提示显示红色“不可使用”。重新登录后需要重新开启。正常炼药无需编辑权限。

1. 在创造模式物品栏获取编辑器，也可用 `/give @s cauldron_upgrade:potion_recipe_editor`。手持编辑器右键打开。
2. 新增、修改或删除配方。可搜索物品或从背包选取样本。搜索默认忽略数据组件，背包默认携带，可手动切换和编辑。匹配时只检查已填写的组件。
3. 保存后执行 `/srlreload` 使修改生效。编辑器会把已保存、未重载的操作列为待加载内容。

发行版把编辑器修改写入当前存档的 `datapacks/cauldron_upgrade_recipes/`，不会改写 JAR。开发环境仅在检测到独立工程标记 `cauldron_upgrade.project` 时才直接编辑工程资源。

手写数据包可在 `data/<命名空间>/recipe/cauldron_brewing/<名称>.json` 添加配方。材料按数组顺序匹配，可写物品 ID，也可写带 `id` 和 `components` 的对象。结果可包含多个效果，`duration` 单位为游戏刻，省略时为 1，`amplifier` 从 0 开始，`blaze_powder` 的范围为 0 到 9。

```json
{
  "type": "cauldron_upgrade:cauldron_brewing",
  "ingredients": ["minecraft:nether_wart", "minecraft:blaze_powder", "minecraft:blaze_powder", "minecraft:glowstone_dust"],
  "blaze_powder": 1,
  "result": { "effects": [{ "id": "minecraft:strength", "duration": 3600 }] }
}
```

## 开源许可

《炼药锅升级》采用 [MIT 许可证](LICENSE)。Copyright (c) 2026 Chenksi。第三方依赖和构建工具各自沿用原有许可证。

## 从源码构建

使用 JDK 21，在独立工程根目录执行 `gradlew.bat build`（Linux 或 macOS 运行 `sh gradlew build`）。首次运行需要下载 Gradle、NeoForge 与编译依赖。产物位于 `build/libs/`。

如需使用本机已有编译依赖，可运行 `gradlew.bat build -PjadeJar="D:/libs/Jade-1.21.1-NeoForge-15.10.6.jar" -PjeiJar="D:/libs/jei-1.21.1-common-api-19.21.0.247.jar"`，将路径替换为自己的文件路径。这两个依赖均只用于编译，不会打包进成品。
