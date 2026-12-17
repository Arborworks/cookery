# Cookery

Craftable foods for [Arbor](https://github.com/Arborworks/arbor) (Minecraft 26.3). A port of the
[Medieval-Cookery](https://github.com/Dans-Plugins/Medieval-Cookery) plugin by Dan's Plugins, written from its documentation.
Players need no client mod: the foods are the game's own food items, so a plain client crafts them, eats them and gets the
item left behind. Requires Arbor 0.8.0.

## Install

Put `cookery.jar` into the server's `mods/` folder and restart. On the first start `config/cookery/recipes.properties` is written
with five foods (Salmon Roll, Beet Salad, Bowl of Rice, Steak Sandwich, Salted Herring). Edit it and restart (recipes are read at start).

## Recipes file

One food per line: `id = field; field; ...`. A line starting with `#` is a comment. A bad line is skipped and logged
(`line 7: the pattern uses G but the line has no G=<item> (line skipped)`); the other lines and the server are not affected.

```
beet_salad = name=Beet Salad; pattern=BBB/GGG/.W.; B=beetroot; G=short_grass; W=bowl; nutrition=6; afterEatItem=bowl
```

| Field | Meaning |
| --- | --- |
| `name` | Display name (required). |
| `pattern` | 1 to 3 rows of 1 to 3 characters, split by `/`; `.` is an empty slot (required). |
| `A=item` | One letter or digit is an ingredient: `K=dried_kelp`, `W=minecraft:wheat`, `P=#minecraft:planks` (a tag). |
| `count` | How many one craft makes (1 to 99, default 1). |
| `nutrition`, `saturation` | Hunger points (0 to 20, default 4) and saturation (default 0.6 x nutrition). |
| `eatSeconds`, `alwaysEdible`, `drink` | Eating time (default 1.6), edible when full, drunk. |
| `afterEatItem` | The item left behind after eating, such as `bowl`. |
| `hungerDecrease` | The plugin's field: ticks of the Saturation effect after eating. |
| `effect` | `effect,seconds,amplifier[,chance]`, repeatable: `effect=speed,30,0`. |
| `textureBase64` | A player head texture (the `value` of a skin profile): the food then looks like that head. |
| `standIn` | The real item, default `paper` (never placeable). |

Ingredients are vanilla items and tags only (the game matches ingredients by item). The mod cannot check that an item id exists:
a mistyped ingredient is an error. Arbor releases after 0.8.0 log such a recipe and leave it out; on Arbor 0.8.0 the server does not start at all, so check every id before saving the file. Without `textureBase64` the food looks like its stand-in.

## Commands

| Command | What it does |
| --- | --- |
| `/cookery` or `/cookery list` | The foods. |
| `/cookery info <food>` | The recipe drawn as a grid, hunger, saturation, effects and what is left behind. |
| `/cookery give <player> <food> [count]` | Operators (`cookery.admin`, level 2): hand out a food. |

## Safety

- **Duplication.** The leftover item comes back once per eaten food. A food whose craft makes more of it than it uses
  (3 foods from 1 bowl, 3 bowls back) is logged as a warning at start. It is still loaded: the owner decides.
- **Removing the mod.** Foods are ordinary papers with the game's food components, so they stay valid and edible without the mod.
  The game logs a "Missing data pack" warning and one "unrecognized recipe" error per recipe once; they are harmless.
- The mod stores nothing of its own. An unreadable recipes file is left untouched and gives no foods.

## Differences from the plugin

The plugin's foods were player heads that could not be eaten (`hungerDecrease` and `afterEatItem` were read and never used). Here
eating works. The file is `recipes.properties` in a one-line format, not `recipes.yml`; there is no importer. See `docs/arbor-api-gaps.md`.

## Checks

`scripts/unit-test.sh` (parsing, food values, duplication check; no game) and `./check.sh` (builds, then runs
`scripts/run-cookery-test.sh` on a real 26.3 server). See `CHANGELOG.md`.
