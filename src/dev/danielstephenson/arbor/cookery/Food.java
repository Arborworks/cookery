package dev.danielstephenson.arbor.cookery;

import dev.danielstephenson.arbor.api.ItemSpec;
import dev.danielstephenson.arbor.api.RecipeSpec;

/**
 * One food of the config file: how it looks and what eating it does ({@link #item}) and how it is crafted
 * ({@link #recipe}). Both are Arbor's own validated descriptions.
 *
 * @param id     the short name, as written in the file ({@code salmon_roll}); the item and recipe id are {@code cookery:<id>}
 * @param name   the display name
 * @param item   the item description (food, remainder, effects, head texture)
 * @param recipe the shaped recipe that crafts it
 */
record Food(String id, String name, ItemSpec item, RecipeSpec recipe) {
    static final String MOD = "cookery";

    String fullId() {
        return MOD + ":" + id;
    }
}
