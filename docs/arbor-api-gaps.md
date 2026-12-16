# Arbor API gaps found while porting Medieval-Cookery

Things the port cannot do, or does by a workaround, because Arbor 0.8.0 has no public API for them.

1. **Checking item and effect ids.** Nothing tells a mod whether `minecraft:wheet` is an item or `minecraft:spede` an effect. The
   parser checks only the shape of an id; a typo passes and the game (not the mod) rejects the recipe or effect when it loads. A
   `Content.isItem(String)` / `Server.hasEffect(String)` would let the mod refuse the line with a clear message.
2. **Recipes are fixed at load.** `Content.recipe` takes effect at server start or `/reload`, and there is no way to remove one. So
   the recipes file is read once; edits need a restart.
3. **Virtual items as ingredients.** The game's ingredients match by item only, so a food cannot be an ingredient of another recipe
   (its stand-in would match). Recipes can only use vanilla items and tags.
4. **Placement of a head.** The original plugin's foods are player heads. Here the food is a paper with the head model and the
   skin (`item_model` + `profile`), so it cannot be placed. A food whose stand-in is a placeable block (`standIn=minecraft:player_head`)
   could be placed as a block, and the block-place event does not say which item was placed, so it cannot be cancelled by the mod.
5. **Crafting from a test client.** `scripts/join_bot.py` has no cue that clicks crafting-table slots, so the server test checks
   the recipe through the console (`recipe give`) and hands out the result with `/cookery give`. The crafted stack is built by the game
   from the recipe data pack, and is proven the same in the Arbor tests of recipes.
6. **Removing the mod leaves messages.** Without the mod the game logs a "Missing data pack arbor/cookery" warning and one
   "Tried to load unrecognized recipe" error per recipe and player (once). The foods themselves stay valid and edible.
7. **Fractional config numbers and a config folder.** `ModConfig` has no `getDouble` and no per-mod folder, so the recipes file is
   read with `java.nio` beside `config/cookery.properties`.
8. **Effects with a duration in ticks.** `consumeEffect` takes whole seconds (at least 1), so the plugin's `hungerDecrease` ticks are
   rounded up to seconds.
