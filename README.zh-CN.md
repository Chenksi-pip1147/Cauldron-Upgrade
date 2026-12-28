[English](./README.md) | **简体中文**

# 炼药锅升级 1.0.0

适用于 Minecraft Java 版 1.20.1、Forge 47.4.32、Java 17。模组 ID 为 `cauldron_upgrade`。

## 安装

把 `CauldronUpgrade-1.20.1-1.0.0.jar` 放进当前游戏实例的 `mods` 文件夹。多人游戏需服务端和客户端都安装。启动后所有基础功能立即启用。可选安装 JEI 查看配方，或安装 Jade 查看锅内药水效果、时长和染色水颜色。

## 快速使用

- 创造模式物品栏“炼药锅升级”中有炼药棒、药水桶和药水配方编辑器。
- 对空锅使用普通药水瓶，每锅最多装三瓶。不同效果或不同持续时间的药水混装会蒸发。使用箭右键药水炼药锅可以制作药箭，每支箭消耗 25 mB，满锅可制作 40 支药箭。玻璃瓶可分装，满锅可用桶取走。接触药水流体的生物会获得适用效果，持续型效果单次最多施加 10 秒。
- 对装水的锅使用染料可以反复混色。未染色的皮革装备每件消耗 250 mB 染色水染色。染色水支持瓶装、桶装、流动和再次收集。
- 炼药棒用于搅拌药水炼药，根据配方消耗烈焰粉。需要在工作台中通过合成来填装烈焰粉，最多存 9 份，支持批量装填。
- 炼药前加满普通水，按顺序逐个丢入单件材料，如果丢人材料正确，水会发生变化。投入完成后手持装好烈焰粉的炼药棒长按右键炼药锅 5 秒。中断会重置搅拌进度。在炼制完成前不能取走混合液。

### 内置配方

目前只有三个内置配方，玩家可根据需求自己添加或更改，也可向作者提出创意。

| 成品                     | 材料顺序，每项 1 个                          | 炼药棒额外消耗 |
| ---------------------- | ------------------------------------ | ------- |
| 力量 I，3 分钟              | 下界疣 → 烈焰粉 → 烈焰粉 → 萤石粉                | 1 份     |
| 力量 I，8 分钟              | 下界疣 → 烈焰粉 → 红石粉 → 烈焰粉                | 2 份     |
| 发光 I、急迫 II、力量 I，各 3 分钟 | 下界疣 → 烈焰粉 → 下界疣 → 糖 → 牛排 → 金粒 → 发酵蛛眼 | 1 份     |

## 独立配置

在模组列表选择“炼药锅升级”并打开配置界面，也可编辑 `config/cauldron_upgrade-common.toml` 中的 `[cauldron_upgrade]`。保存后重启游戏或对应服务器生效。多人游戏的实际规则由服务器决定。

| 键                    | 默认值   | 用途                                     |
| -------------------- | ----- | -------------------------------------- |
| `failure_chance`     | 25    | 单件错投时触发销毁的百分比                          |
| `break_chance_min`   | 15    | 触发销毁时摧毁炼药锅的概率下限                        |
| `break_chance_max`   | 25    | 概率上限，可不填，如果不填则以下限作为单一概率                |
| `batch_loss_percent` | 50    | 批量投入时随机销毁的数量占比，向上取整，至少销毁 1 个物品（即使设置为0） |
| `drop_iron`          | true  | 炼药失败导致锅损毁时掉落 1 至 3 个铁锭                 |
| `all_fluids`         | false | 额外允许其他模组注册的满锅流体流出，开启前有风险提示             |
| `blocked_spills`     | []    | 打碎满锅时禁止流出的流体 ID 列表，也可填写原版流体            |

百分比均为 0 至 100 的整数。默认打破满锅时，水、熔岩、药水和染色水可流出。禁用列表只作用于打破时的流出行为。

## 药水配方编辑器

单人存档所有者或具有 2 级及以上命令权限的玩家输入 `/srldev` 开启编辑权限，再次输入可关闭。未开启时物品提示显示红色“不可使用”。重新登录后需要重新开启。正常炼药无需编辑权限。

1. 在创造模式物品栏获取编辑器，也可用 `/give @s cauldron_upgrade:potion_recipe_editor`。手持编辑器右键打开。
2. 新增、修改或删除配方。可搜索物品或从背包选取样本。搜索默认忽略 NBT 标签，背包默认携带，可手动切换和编辑。匹配时只检查已填写的组件。
3. 保存后执行 `/srlreload` 使修改生效。编辑器会把已保存、未重载的操作列为待加载内容。

发行版把编辑器修改写入当前存档的 `datapacks/cauldron_upgrade_recipes/`，不会改写 JAR。开发环境仅在检测到独立工程标记 `cauldron_upgrade.project` 时才直接编辑工程资源。

手写数据包可在 `data/<命名空间>/recipes/cauldron_brewing/<名称>.json` 添加配方。材料按数组顺序匹配，可写物品 ID，也可写带 `id` 和 `components` 的对象。在 1.20.1 中，`components` 使用 `nbt` 字段填写 SNBT，例如 `{"id":"minecraft:stick","components":{"nbt":"{CustomModelData:42}"}}`。结果可包含多个效果，`duration` 单位为游戏刻，省略时为 1，`amplifier` 从 0 开始，`blaze_powder` 的范围为 0 到 9。

```json
{
  "type": "cauldron_upgrade:cauldron_brewing",
  "ingredients": ["minecraft:nether_wart", "minecraft:blaze_powder", "minecraft:blaze_powder", "minecraft:glowstone_dust"],
  "blaze_powder": 1,
  "result": { "effects": [{ "id": "minecraft:strength", "duration": 3600 }] }
}
```

## 从源码构建

使用 JDK 17，在独立工程根目录执行 `gradlew.bat build renameJar`（Linux 或 macOS 运行 `sh gradlew build renameJar`）。首次运行需要下载 Gradle、Forge 与编译依赖。产物位于 `build/libs/`。

如需使用本机已有编译依赖，可运行 `gradlew.bat build renameJar -PjadeJar="D:/libs/Jade-1.20.1-Forge-11.13.4.jar" -PjeiJar="D:/libs/jei-1.20.1-forge-15.75.0.244.jar"`，将路径替换为自己的文件路径。这两个依赖均只用于编译，不会打包进成品。

