package dev.danielstephenson.arbor.cookery;

import dev.danielstephenson.arbor.api.ArborMod;
import dev.danielstephenson.arbor.api.ArgType;
import dev.danielstephenson.arbor.api.CommandSender;
import dev.danielstephenson.arbor.api.ItemHandle;
import dev.danielstephenson.arbor.api.ModContext;
import dev.danielstephenson.arbor.api.ModLogger;
import dev.danielstephenson.arbor.api.Player;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cookery: foods and their crafting recipes from {@code config/cookery/recipes.properties} (a port of the
 * Medieval-Cookery plugin). The foods are vanilla components on a stand-in item (food, consumable, use remainder,
 * consume effects), so a vanilla client eats them natively. Nothing is stored by the mod: without it the items stay
 * valid and edible.
 */
public final class Cookery implements ArborMod {
    private ModContext ctx;
    private ModLogger log;
    private final Map<String, Food> foods = new LinkedHashMap<>();
    private final Map<String, ItemHandle> items = new LinkedHashMap<>();

    @Override
    public String id() {
        return Food.MOD;
    }

    @Override
    public String name() {
        return "Cookery";
    }

    @Override
    public void onLoad(ModContext context) {
        this.ctx = context;
        this.log = context.logger();
        Path file = context.config().file().resolveSibling("cookery").resolve("recipes.properties");
        Parsed parsed = RecipeFile.parse(readLines(file));
        for (String e : parsed.errors()) {
            log.warn("recipes.properties " + e);
        }
        for (String w : parsed.warnings()) {
            log.warn("recipes.properties " + w);
        }
        for (Food f : parsed.foods()) {
            try {
                items.put(f.id(), context.content().item(f.fullId(), f.item()));
                context.content().recipe(f.fullId(), f.recipe());
                foods.put(f.id(), f);
            } catch (RuntimeException e) {
                log.warn("recipes.properties: " + f.id() + " was not added (" + e.getMessage() + ")");
                items.remove(f.id());
            }
        }
        registerCommands();
        log.info("loaded: /cookery, " + foods.size() + " foods, " + parsed.errors().size() + " bad lines skipped (game "
                + context.gameVersion() + ")");
    }

    /** The lines of the file; a missing file is written with the default foods first. An unreadable one gives no foods and is left alone. */
    private List<String> readLines(Path file) {
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, DefaultRecipes.TEXT, StandardCharsets.UTF_8);
                log.info("wrote the default recipes to " + file);
            }
            return Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            log.warn("cannot read " + file + " (" + e + "): no foods are defined; the file is left as it is");
            return List.of();
        }
    }

    private void registerCommands() {
        ctx.commands().command("cookery")
                .literal("list", c -> c.executes(this::list))
                .literal("info", c -> c.argument("food", ArgType.WORD).suggests((s, partial) -> List.copyOf(foods.keySet()))
                        .executes(this::info))
                .literal("give", c -> c.permission("cookery.admin", 2).argument("player", ArgType.PLAYER)
                        .argument("food", ArgType.WORD).suggests((s, partial) -> List.copyOf(foods.keySet()))
                        .optionalArgument("count", ArgType.INTEGER).executes(this::give))
                .executes(this::list);
    }

    private void list(CommandSender s) {
        Describe.list(List.copyOf(foods.values())).forEach(s::reply);
    }

    private void info(CommandSender s) {
        Food f = foods.get(s.args().string("food").toLowerCase(java.util.Locale.ROOT));
        if (f == null) {
            s.reply("No food called " + s.args().string("food") + ". /cookery list shows them.");
            return;
        }
        Describe.info(f).forEach(s::reply);
    }

    private void give(CommandSender s) {
        Food f = foods.get(s.args().string("food").toLowerCase(java.util.Locale.ROOT));
        if (f == null) {
            s.reply("No food called " + s.args().string("food") + ". /cookery list shows them.");
            return;
        }
        int count = s.args().has("count") ? s.args().integer("count") : 1;
        if (count < 1 || count > 64) {
            s.reply("The count must be between 1 and 64.");
            return;
        }
        Player p = s.args().player("player");
        if (items.get(f.id()).give(p, count)) {
            s.reply("Gave " + count + " x " + f.name() + " to " + p.name());
        } else {
            s.reply("The game refused to give " + f.name());
        }
    }
}
