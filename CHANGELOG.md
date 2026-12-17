# Changelog

## 0.1.0 (2026-12-17)

- First port of the Medieval-Cookery plugin by Dan's Plugins, written from its documentation: foods with a shaped crafting recipe,
  defined by the server owner in `config/cookery/recipes.properties` (the five foods of the plugin are written on first start).
- Foods are the game's own components (food, consumable, use remainder, consume effects) on a stand-in item, so vanilla clients eat
  them with no mod. Unlike the plugin, eating works: the hunger, the effects and the item left behind (`afterEatItem`).
- A bad line of the file is skipped and logged with its line number; the other lines and the server are not affected.
- `/cookery` (list), `/cookery info <food>`, `/cookery give <player> <food> [count]` (operators).
- A warning in the log for a food whose craft makes more of its leftover item than it uses (duplication).
- No importer for the plugin's `recipes.yml`; the file format is new (see the README).
