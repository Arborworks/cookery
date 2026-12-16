package dev.danielstephenson.arbor.cookery;

import java.util.List;

/**
 * What reading the recipes file gave: the foods that are good, one message per bad line (those lines are skipped) and
 * warnings about foods that are kept but look wrong (see {@link Balance}).
 */
record Parsed(List<Food> foods, List<String> errors, List<String> warnings) {
    Parsed {
        foods = List.copyOf(foods);
        errors = List.copyOf(errors);
        warnings = List.copyOf(warnings);
    }
}
