package dev.danielstephenson.arbor.cookery;

import dev.danielstephenson.arbor.api.ItemSpec;
import dev.danielstephenson.arbor.api.RecipeSpec;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Reads {@code config/cookery/recipes.properties}. One food per line, a bad line is skipped with a message that
 * names the line, nothing else is affected:
 *
 * <pre>
 * salmon_roll = name=Salmon Roll; pattern=KWK/WRW/KWK; K=dried_kelp; W=wheat; R=salmon; nutrition=6; saturation=7.2
 * </pre>
 *
 * <p>{@code id = field; field; ...}. Blank lines and lines starting with {@code #} are ignored. A one-character
 * field name is an ingredient symbol of the pattern; the others are listed in {@link #FIELDS}.
 */
final class RecipeFile {
    static final String FIELDS = "name, pattern, count, nutrition, saturation, eatSeconds, alwaysEdible, drink, afterEatItem, "
            + "hungerDecrease, effect, textureBase64, standIn";
    private static final Pattern ID = Pattern.compile("[a-z0-9_]{1,40}");
    private static final Pattern ITEM = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Set<String> NAMED = Set.of("name", "pattern", "count", "nutrition", "saturation", "eatseconds",
            "alwaysedible", "drink", "aftereatitem", "hungerdecrease", "effect", "texturebase64", "standin");

    private RecipeFile() { }

    /** The field as the file spells it (eatseconds becomes eatSeconds), for messages. */
    private static String shown(String key) {
        for (String f : FIELDS.split(", ")) {
            if (f.equalsIgnoreCase(key)) {
                return f;
            }
        }
        return key;
    }

    static Parsed parse(List<String> lines) {
        List<Food> foods = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("!")) {
                continue;
            }
            try {
                Food food = parseLine(line);
                if (!seen.add(food.id())) {
                    throw new BadLine("the id " + food.id() + " is already used by an earlier line");
                }
                foods.add(food);
                String w = Balance.check(food);
                if (w != null) {
                    warnings.add("line " + (i + 1) + ": " + w);
                }
            } catch (BadLine e) {
                errors.add("line " + (i + 1) + ": " + e.getMessage() + " (line skipped)");
            }
        }
        return new Parsed(foods, errors, warnings);
    }

    private static Food parseLine(String line) {
        int eq = line.indexOf('=');
        if (eq < 0) {
            throw new BadLine("expected 'id = name=...; pattern=...; ...' but there is no '='");
        }
        String id = line.substring(0, eq).strip();
        if (!ID.matcher(id).matches()) {
            throw new BadLine("the id '" + id + "' must be 1 to 40 of a-z 0-9 _");
        }
        Map<String, String> fields = new LinkedHashMap<>();
        Map<Character, String> keys = new LinkedHashMap<>();
        List<String> effects = new ArrayList<>();
        for (String part : line.substring(eq + 1).split(";")) {
            String p = part.strip();
            if (p.isEmpty()) {
                continue;
            }
            int e = p.indexOf('=');
            if (e <= 0) {
                throw new BadLine("'" + p + "' is not name=value");
            }
            String k = p.substring(0, e).strip();
            String v = p.substring(e + 1).strip();
            if (k.length() == 1) {
                char c = k.charAt(0);
                if (!Character.isLetterOrDigit(c) || c > 127) {
                    throw new BadLine("the symbol '" + k + "' must be a letter or digit");
                }
                if (keys.put(c, itemId(v, true)) != null) {
                    throw new BadLine("the symbol " + k + " is given twice");
                }
                continue;
            }
            String lk = k.toLowerCase(java.util.Locale.ROOT);
            if (!NAMED.contains(lk)) {
                throw new BadLine("unknown field '" + k + "' (fields: " + FIELDS + "; a one-character name is an ingredient)");
            }
            if (lk.equals("effect")) {
                effects.add(v);
            } else if (fields.put(lk, v) != null) {
                throw new BadLine("the field " + k + " is given twice");
            }
        }
        String name = fields.get("name");
        if (name == null || name.isEmpty() || name.length() > 64) {
            throw new BadLine("name is required (1 to 64 characters)");
        }
        String pattern = fields.get("pattern");
        if (pattern == null) {
            throw new BadLine("pattern is required, like pattern=KWK/WRW/KWK ('.' is an empty slot)");
        }
        List<String> rows = rows(pattern);
        Set<Character> used = new HashSet<>();
        for (String row : rows) {
            for (char c : row.toCharArray()) {
                if (c != ' ') {
                    used.add(c);
                    if (!keys.containsKey(c)) {
                        throw new BadLine("the pattern uses " + c + " but the line has no " + c + "=<item>");
                    }
                }
            }
        }
        for (char c : keys.keySet()) {
            if (!used.contains(c)) {
                throw new BadLine("the symbol " + c + " is not used in the pattern");
            }
        }
        int count = integer(fields, "count", 1, 1, 99);
        int nutrition = integer(fields, "nutrition", 4, 0, 20);
        float saturation = number(fields, "saturation", nutrition * 0.6f, 0f, 100f);
        float seconds = number(fields, "eatseconds", ItemSpec.Food.DEFAULT_SECONDS, 0.05f, 3600f);
        boolean always = bool(fields, "alwaysedible");
        boolean drink = bool(fields, "drink");
        String standIn = fields.containsKey("standin") ? itemId(fields.get("standin"), false) : "minecraft:paper";
        try {
            ItemSpec item = ItemSpec.stand(standIn).name(name).food(nutrition, saturation).eatSeconds(seconds);
            if (always) {
                item = item.alwaysEdible();
            }
            if (drink) {
                item = item.drink();
            }
            if (fields.containsKey("aftereatitem")) {
                item = item.useRemainder(itemId(fields.get("aftereatitem"), false));
            }
            if (fields.containsKey("hungerdecrease")) {
                int ticks = integer(fields, "hungerdecrease", 1, 1, 20_000_000);
                item = item.consumeEffect("minecraft:saturation", Math.max(1, (ticks + 19) / 20), 0);
            }
            for (String e : effects) {
                item = effect(item, e);
            }
            if (fields.containsKey("texturebase64")) {
                item = item.model("minecraft:player_head").profileTexture(fields.get("texturebase64"));
            }
            RecipeSpec recipe = RecipeSpec.shaped(Food.MOD + ":" + id, count, rows.toArray(String[]::new));
            for (var e : keys.entrySet()) {
                recipe = recipe.key(e.getKey(), e.getValue());
            }
            return new Food(id, name, item, recipe.checked());
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw new BadLine(e.getMessage());
        }
    }

    /** {@code speed,30,0} or {@code speed,30,0,0.5}: effect, seconds, amplifier (0 is level I), optional chance. */
    private static ItemSpec effect(ItemSpec item, String text) {
        String[] f = text.split(",");
        if (f.length < 3 || f.length > 4) {
            throw new BadLine("effect=" + text + " must be effect,seconds,amplifier[,chance] like effect=speed,30,0");
        }
        try {
            int seconds = Integer.parseInt(f[1].strip());
            int amp = Integer.parseInt(f[2].strip());
            float chance = f.length == 4 ? Float.parseFloat(f[3].strip()) : 1f;
            return item.consumeEffect(itemId(f[0].strip(), false), seconds, amp, chance);
        } catch (NumberFormatException e) {
            throw new BadLine("effect=" + text + " has a number that is not a number");
        }
    }

    /** Pattern rows split at '/', '.' becomes the empty slot. */
    static List<String> rows(String pattern) {
        String[] parts = pattern.split("/", -1);
        if (parts.length < 1 || parts.length > 3) {
            throw new BadLine("the pattern needs 1 to 3 rows split by '/': " + pattern);
        }
        List<String> rows = new ArrayList<>();
        for (String p : parts) {
            if (p.isEmpty() || p.length() > 3 || p.length() != parts[0].length()) {
                throw new BadLine("pattern rows must be 1 to 3 characters, all the same width: " + pattern);
            }
            rows.add(p.replace('.', ' '));
        }
        return rows;
    }

    /** An item id; no namespace means minecraft:. With {@code tagOk} a leading # (an item tag) is allowed. */
    static String itemId(String text, boolean tagOk) {
        String t = text.strip().toLowerCase(java.util.Locale.ROOT);
        boolean tag = t.startsWith("#");
        if (tag) {
            t = t.substring(1);
        }
        if (!t.contains(":")) {
            t = "minecraft:" + t;
        }
        if (!ITEM.matcher(t).matches() || (tag && !tagOk)) {
            throw new BadLine("'" + text + "' is not an item id like wheat or minecraft:wheat" + (tagOk ? " (or a #tag)" : ""));
        }
        return tag ? "#" + t : t;
    }

    private static int integer(Map<String, String> f, String key, int def, int min, int max) {
        String v = f.get(key);
        if (v == null) {
            return def;
        }
        try {
            int n = Integer.parseInt(v);
            if (n < min || n > max) {
                throw new BadLine(shown(key) + " must be " + min + " to " + max + ", not " + v);
            }
            return n;
        } catch (NumberFormatException e) {
            throw new BadLine(shown(key) + " must be a whole number, not '" + v + "'");
        }
    }

    private static float number(Map<String, String> f, String key, float def, float min, float max) {
        String v = f.get(key);
        if (v == null) {
            return def;
        }
        try {
            float n = Float.parseFloat(v);
            if (!(n >= min && n <= max)) {
                throw new BadLine(shown(key) + " must be " + min + " to " + max + ", not " + v);
            }
            return n;
        } catch (NumberFormatException e) {
            throw new BadLine(shown(key) + " must be a number, not '" + v + "'");
        }
    }

    private static boolean bool(Map<String, String> f, String key) {
        String v = f.get(key);
        if (v == null) {
            return false;
        }
        if (v.equalsIgnoreCase("true") || v.equalsIgnoreCase("false")) {
            return Boolean.parseBoolean(v);
        }
        throw new BadLine(shown(key) + " must be true or false, not '" + v + "'");
    }

    /** A message for one bad line. */
    static final class BadLine extends RuntimeException {
        private static final long serialVersionUID = 1L;

        BadLine(String message) {
            super(message);
        }
    }
}
