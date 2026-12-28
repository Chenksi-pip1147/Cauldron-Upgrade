**English** | [简体中文](./README.zh-CN.md)

# Cauldron Upgrade 1.0.0

Brew potions by stirring ingredients in a cauldron, make tipped arrows, and mix dyes for leather armor. You can also create custom brewing recipes in-game.

**Requirements**

Minecraft Java Edition 1.20.1 · Forge 47.4.32 · Java 17

**Mod ID** `cauldron_upgrade`

## Installation

Place `CauldronUpgrade-1.20.1-1.0.0.jar` in your Minecraft instance’s `mods` folder. For multiplayer, install the mod on the server and on every client. All core features are enabled on startup.

Two optional mods add in-game information.

- **JEI** shows brewing recipes.
- **Jade** shows the effects and durations of potions in a cauldron, as well as the color of dyed water.

## Getting started

The **Cauldron Upgrade** tab in the Creative inventory contains the **Brewing Rod**, **Potion Bucket**, and **Potion Recipe Editor**.

### Store potions and make tipped arrows

Right-click an empty cauldron with a regular potion bottle. A cauldron holds up to three bottles. **Mixing potions with different effects or durations causes the contents to evaporate.**

- Right-click a potion-filled cauldron with arrows to make tipped arrows. Each arrow uses 25 mB, so a full cauldron makes 40 tipped arrows.
- Use glass bottles to draw individual portions. You can also use a bucket to collect the entire contents of a full cauldron.
- Creatures that touch potion fluid receive any effects they are susceptible to. Each application of a timed effect lasts up to 10 seconds.

### Dye leather armor

Right-click a water-filled cauldron with dye. Add more dyes to mix colors, then right-click with a piece of undyed leather armor to dye it. Each piece uses 250 mB of dyed water.

You can collect dyed water in bottles or buckets. It retains its color as it flows and when you collect it again.

### Brew a potion

1. **Load the Brewing Rod.** Combine it with blaze powder in a crafting table. You can load multiple pieces at once, up to 9 in total.
2. **Fill the cauldron** to the brim with plain water.
3. **Drop in the ingredients one at a time**, in the order shown in the recipe. The water changes color each time it accepts an ingredient.
4. **Stir for 5 seconds.** Hold the loaded Brewing Rod, aim at the cauldron, and hold down the right mouse button. Interrupting the process resets your progress. You cannot draw out the mixture until brewing is complete.

### Built-in recipes

The mod includes three recipes. You can add your own, edit the existing ones, or suggest new recipes to the author.

The last column shows how much blaze powder the rod consumes **in addition to** any blaze powder you drop into the cauldron.

| Result | Ingredients in order, one item per step | Blaze powder used by rod |
| --- | --- | ---: |
| Strength I (3 min) | Nether Wart → Blaze Powder → Blaze Powder → Glowstone Dust | 1 |
| Strength I (8 min) | Nether Wart → Blaze Powder → Redstone Dust → Blaze Powder | 2 |
| Glowing I, Haste II, and Strength I (3 min each) | Nether Wart → Blaze Powder → Nether Wart → Sugar → Steak → Gold Nugget → Fermented Spider Eye | 1 |

## Configuration

Select **Cauldron Upgrade** in the Mods menu and open its configuration screen, or edit the `[cauldron_upgrade]` section of `config/cauldron_upgrade-common.toml`.

Save your changes and restart the game or server to apply them. In multiplayer, the server’s settings determine the rules.

| Setting | Default | Description |
| --- | --- | --- |
| `failure_chance` | `25` | Percentage chance that a single incorrect ingredient is destroyed. |
| `break_chance_min` | `15` | Minimum percentage chance that the cauldron breaks when ingredients are destroyed. |
| `break_chance_max` | `25` | Maximum break chance. Leave this field blank to use the minimum as a fixed probability. |
| `batch_loss_percent` | `50` | Percentage of items destroyed when you drop in multiple items at once. Items are chosen at random, and the count is rounded up. At least one item is destroyed, even at 0%. |
| `drop_iron` | `true` | A cauldron destroyed by a brewing failure drops 1–3 iron ingots. |
| `all_fluids` | `false` | Allows full cauldrons to spill fluids registered by other mods. The configuration screen displays a warning before you enable this option. |
| `blocked_spills` | `[]` | List of fluid IDs that cannot spill when a full cauldron breaks. You can include vanilla fluids. |

All percentages must be whole numbers from 0 to 100. By default, breaking a full cauldron spills water, lava, potion fluid, or dyed water. The blocklist applies only to spills caused by breaking a cauldron.

## Potion Recipe Editor

In single-player, the world owner can run `/srldev` to enable editing. On a server, players need command permission level 2 or higher. Run the command again to disable editing.

When editing is disabled, the editor’s tooltip shows **Unavailable** in red. You need to re-enable editing each time you log in. Brewing potions requires no special permissions.

1. **Open the editor.** Find it in the Creative inventory or run `/give @s cauldron_upgrade:potion_recipe_editor`. Right-click while holding it.
2. **Add, edit, or delete recipes.** Search for an item or select a sample from your inventory. Search results ignore NBT tags by default. Inventory samples include them by default. You can toggle component matching and edit the components. Only the components you specify are checked.
3. **Save and reload.** Run `/srlreload` to apply saved changes. Until then, the editor lists them under **Pending**.

In a release build, the editor saves changes to `datapacks/cauldron_upgrade_recipes/` in the current world’s save folder. The JAR stays unchanged. In a development environment, the editor writes directly to project resources only when it finds the standalone project marker `cauldron_upgrade.project`.

### Write a recipe in a data pack

Create a JSON file at `data/<namespace>/recipes/cauldron_brewing/<name>.json`.

- `ingredients` lists the items in the order they must enter the cauldron. Use an item ID or an object with `id` and `components`. Repeat an item ID for each separate addition. On 1.20.1, `components` accepts an `nbt` field in SNBT format, for example `{"id":"minecraft:stick","components":{"nbt":"{CustomModelData:42}"}}`.
- `blaze_powder` specifies how much blaze powder the rod consumes, from 0 to 9.
- `result.effects` can contain multiple effects. Each effect’s `duration` is measured in game ticks and defaults to 1 tick. An `amplifier` of 0 gives level I, 1 gives level II, and so on.

This recipe brews Strength I for 3 minutes.

```json
{
  "type": "cauldron_upgrade:cauldron_brewing",
  "ingredients": ["minecraft:nether_wart", "minecraft:blaze_powder", "minecraft:blaze_powder", "minecraft:glowstone_dust"],
  "blaze_powder": 1,
  "result": { "effects": [{ "id": "minecraft:strength", "duration": 3600 }] }
}
```

## Building from source

Use JDK 17 and run the appropriate command from the standalone project’s root directory.

| Platform | Command |
| --- | --- |
| Windows | `gradlew.bat build renameJar` |
| Linux or macOS | `sh gradlew build renameJar` |

The first build downloads Gradle, Forge, and the required build dependencies. The resulting JAR is in `build/libs/`.

If you already have the Jade and JEI API JARs locally, you can pass their paths to Gradle. Replace the example paths with your own.

```bat
gradlew.bat build renameJar -PjadeJar="D:/libs/Jade-1.20.1-Forge-11.13.4.jar" -PjeiJar="D:/libs/jei-1.20.1-forge-15.75.0.244.jar"
```

Both dependencies are used only at compile time and are excluded from the final JAR.
