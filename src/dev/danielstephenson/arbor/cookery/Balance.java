package dev.danielstephenson.arbor.cookery;

import dev.danielstephenson.arbor.api.RecipeSpec;

/**
 * Duplication check for remainder items. A food that leaves an item behind (a bowl) hands that item back once per
 * eaten food. A recipe that crafts {@code count} foods from fewer of that item would turn one bowl into several: not
 * wrong enough to refuse (the owner may want a bowl factory), but loud enough to log.
 */
final class Balance {
    private Balance() { }

    /** How many of the given item the recipe uses up (shaped: the slots whose key is that item). */
    static int used(RecipeSpec recipe, String itemId) {
        int n = 0;
        for (String row : recipe.pattern()) {
            for (char c : row.toCharArray()) {
                if (c != ' ' && itemId.equals(recipe.key().get(c))) {
                    n++;
                }
            }
        }
        return n;
    }

    /** A warning when eating everything one craft makes returns more of the remainder than the craft used, else null. */
    static String check(Food food) {
        var f = food.item().food();
        if (f == null || f.remainder() == null) {
            return null;
        }
        int back = food.recipe().count();
        int in = used(food.recipe(), f.remainder());
        if (back > in) {
            return food.id() + ": one craft makes " + back + " and eating them returns " + back + " x " + f.remainder()
                    + ", but the craft uses " + in + " (the extra items appear from nothing)";
        }
        return null;
    }
}
