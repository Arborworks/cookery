package dev.danielstephenson.arbor.cookery;

import dev.danielstephenson.arbor.api.ItemSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The text of {@code /cookery}: plain lines, so a vanilla client and the console read them the same. */
final class Describe {
    private Describe() { }

    static List<String> list(List<Food> foods) {
        List<String> out = new ArrayList<>();
        if (foods.isEmpty()) {
            out.add("Cookery: no foods are defined (see config/cookery/recipes.properties).");
            return out;
        }
        out.add("Cookery: " + foods.size() + " food" + (foods.size() == 1 ? "" : "s") + ". /cookery info <food> shows the recipe.");
        for (Food f : foods) {
            ItemSpec.Food e = f.item().food();
            out.add("- " + f.id() + ": " + f.name() + " (" + e.nutrition() + " hunger)");
        }
        return out;
    }

    static List<String> info(Food f) {
        ItemSpec.Food e = f.item().food();
        List<String> out = new ArrayList<>();
        out.add(f.name() + " (" + f.id() + ")");
        out.add("Crafting" + (f.recipe().count() > 1 ? " (makes " + f.recipe().count() + ")" : "") + ":");
        for (String row : f.recipe().pattern()) {
            out.add("  [" + row.replace(' ', '.') + "]");
        }
        for (Map.Entry<Character, String> k : new java.util.TreeMap<>(f.recipe().key()).entrySet()) {
            out.add("  " + k.getKey() + " = " + k.getValue().replace("minecraft:", ""));
        }
        out.add("Eating: " + e.nutrition() + " hunger, " + trim(e.saturation()) + " saturation, " + trim(e.seconds()) + " s"
                + (e.alwaysEdible() ? ", edible when full" : "") + (e.drink() ? ", drunk" : ""));
        if (e.remainder() != null) {
            out.add("Leaves behind: " + e.remainder().replace("minecraft:", ""));
        }
        for (ItemSpec.Effect x : e.effects()) {
            out.add("Effect: " + x.id().replace("minecraft:", "") + " " + (x.amplifier() + 1) + " for " + x.seconds() + " s"
                    + (x.chance() < 1f ? " (" + trim(x.chance() * 100) + "% chance)" : ""));
        }
        return out;
    }

    private static String trim(float v) {
        return v == Math.rint(v) ? Integer.toString((int) v) : String.format(java.util.Locale.ROOT, "%.1f", v);
    }
}
