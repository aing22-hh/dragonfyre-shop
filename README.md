# BlackSmith

An original Minecraft Forge 1.20.1 shop and item-upgrade mod for Cisco's
Dragonfyre pack and other modpacks. It provides a searchable, category-based
GUI shop and a smithing screen for upgrading weapons, armor, and tagged relics.
Both systems use a configurable scoreboard objective as currency.

## Using the shop

For multiplayer, install a compatible BlackSmith jar on the server and on
every client. This release uses network protocol 16; jars using a different
protocol are not compatible.
The CurseForge 3B Beta export does not include BlackSmith, so add
`dragonfyreshop-1.1.9.jar` to the `mods` folder on the server and every client.

- Run `/shop` to open the shop.
- Press Left Alt to open it. Rebind the key in **Options > Controls > Key
  Binds > BlackSmith Shop**.
- The shop discovers every item registered by mods loaded in the current game.
  Categories are grouped by mod ID; search matches item names and registry IDs.
- Click an item to buy one copy. Items and currency are validated by the server.
- Prices start at 200 Coins, modded armor, swords, shields, and bows cost 5,000 Coins, and
  craftable modded ores/raw materials cost 100 Coins.
- Items with `gem` in their registry ID cost 1,500 Coins and remain available in the shop.
- Apotheosis Adventure gems are generated as valid gem ItemStacks when purchased.
- Uncraftable or boss-drop modded weapons, armor, and Curios equipment cost
  1,500 Coins. Other uncraftable or boss-drop items cost 200 Coins.
- Add boss-drop items to the `dragonfyreshop:boss_drops` item tag in a datapack
  at `data/dragonfyreshop/tags/items/boss_drops.json` to apply those prices
  even when an item has a recipe. Items explicitly tagged
  `dragonfyreshop:not_for_sale` remain hidden from the shop.
- Operators can run `/shop reload` after editing its catalog.
- Run `/upgrade` to open the smithing screen. Upgradeable items in your
  inventory are listed automatically; select one to see its next rank,
  attribute bonus, material recipe, and coin cost.
- Press K to open the smithing screen. Rebind the key in **Options > Controls >
  Key Binds > BlackSmith Smithy**.
- Each rank adds 50% of each positive item-provided attribute value, including
  original attack damage, attack speed/range, critical stats, knockback, armor,
  and accessory stats when exposed as equipment attributes. The smithy lists
  the attributes it will improve for the selected item.
- Relics use the `dragonfyreshop:relics` item tag, so modpacks can include
  accessories from any installed mod without a hard dependency. Only
  attribute-based passives can be detected generically; custom scripted
  passives need a mod-specific integration.
- Curios is an optional integration. Curio accessories in the player's slots
  and inventory are checked against the available slot types, and their
  Curios-specific attribute modifiers are included in smithy bonuses.
- The mod creates the `dragonfyre_coins` scoreboard objective on server start.
- Each player receives 1,000 starting coins once, on their first join.
- Killing a regular monster awards 100 Coins. Killing an entity tagged
  `forge:bosses` or `dragonfyreshop:bosses` awards a random 400-500 Coins.
  Add modded bosses to the `dragonfyreshop:bosses` entity-type tag in a datapack
  at `data/dragonfyreshop/tags/entity_types/bosses.json` if they are not in the
  Forge boss tag.
- The shop displays the balance as **Coins**. Give yourself currency with:

  ```mcfunction
  /scoreboard players add @p dragonfyre_coins 1000
  ```

On the first server start, the mod creates
`config/dragonfyre-shop.json`. Every registered item is available for the
configured `defaultPrice`. Add entries to `offers` to override the price or
purchase count for individual registry IDs. `currencyObjective` must be 1-16
characters:

```json
{
  "currencyObjective": "dragonfyre_coins",
  "defaultPrice": 200,
  "moddedEquipmentPrice": 5000,
  "uncraftableEquipmentPrice": 1500,
  "moddedOrePrice": 100,
  "offers": [
    { "item": "minecraft:diamond", "price": 100, "count": 1 },
    { "item": "modid:some_item", "price": 25, "count": 4 }
  ]
}
```

The server validates each item, checks the player's scoreboard balance and
inventory space, and only then completes the purchase. Missing items and
duplicate price overrides are reported in the server log and omitted. Only
items registered by mods installed in the running instance can be listed.

## Upgrade recipes

On first start, the mod creates `config/dragonfyre-upgrades.json`. The defaults
allow up to Rank 100, costing 10 Coins and 10 iron ingots per upgrade. Replace
the material entries with any registered item IDs from the modpack:

```json
{
  "maxRank": 100,
  "coinCost": 10,
  "materials": {
    "weapon": [
      { "item": "minecraft:iron_ingot", "count": 10 },
      { "item": "modid:weapon_upgrade_material", "count": 1 }
    ],
    "armor": [
      { "item": "minecraft:iron_ingot", "count": 10 }
    ],
    "relic": [
      { "item": "minecraft:echo_shard", "count": 2 }
    ]
  }
}
```

Material counts and coin costs are fixed per upgrade, regardless of current
rank. Add relic IDs to the `dragonfyreshop:relics` item tag in a
datapack at `data/dragonfyreshop/tags/items/relics.json`. `/shop reload`
reloads both shop and upgrade configurations. Each item type supports up to
four material entries in its recipe.

The server validates every upgrade before consuming materials or currency.

## Building

Requires Java 17 and Gradle 8.1.1 or later in the Gradle 8.x line.

```sh
./gradlew build
```

The mod jar is written to `build/libs/`.
