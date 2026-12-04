# Dragonfyre Shop

An original Minecraft Forge 1.20.1 shop mod for Cisco's Dragonfyre modpack. It provides a searchable, category-based GUI shop and uses scoreboard points as currency.

## Features

- `/shop` opens the store.
- Automatically discovers registered items from **all mods installed and loaded** in the current instance; categories are grouped by mod ID. No static item list or dependency on every pack mod is needed.
- Search by item display name or registry ID; scroll through categories and products.
- Click an item to buy one copy. Purchases are checked and charged on the server.
- Default currency scoreboard objective: `dragonfyre_coins`.
- Default price: 10 points per item (configurable).

## Currency setup

The mod creates the `dragonfyre_coins` dummy objective when the server starts. Give yourself currency with:

```mcfunction
/scoreboard players add @p dragonfyre_coins 1000
```

Change `currencyObjective` or `defaultItemPrice` in `config/dragonfyreshop-common.toml` to customize the objective and default price.

## Build

Requires Java 17 and Gradle. Run `gradle build`; the jar is produced in `build/libs/`.

## Compatibility notes

The shop can only list items that are registered by mods actually installed in the running Minecraft instance. The complete Cisco modpack item catalog cannot be bundled here because modpack releases may contain different mods and versions. Install this mod alongside the pack to discover its items dynamically.
