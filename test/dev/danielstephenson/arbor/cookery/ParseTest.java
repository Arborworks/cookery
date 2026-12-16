package dev.danielstephenson.arbor.cookery;

import java.util.List;

/** Plain checks: reading the recipes file, good lines and every kind of bad line. */
public final class ParseTest {
    static int failures;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "ok   " : "FAIL ") + what);
        if (!ok) {
            failures++;
        }
    }

    static Parsed parse(String... lines) {
        return RecipeFile.parse(List.of(lines));
    }

    static boolean refused(String line, String messagePart) {
        Parsed p = parse(line);
        boolean ok = p.foods().isEmpty() && p.errors().size() == 1 && p.errors().get(0).contains(messagePart)
                && p.errors().get(0).startsWith("line 1: ") && p.errors().get(0).endsWith("(line skipped)");
        if (!ok) {
            System.out.println("     got foods=" + p.foods().size() + " errors=" + p.errors());
        }
        return ok;
    }

    public static void main(String[] args) {
        // the shipped default file reads clean
        Parsed d = RecipeFile.parse(List.of(DefaultRecipes.TEXT.split("\n")));
        check(d.errors().isEmpty() && d.warnings().isEmpty(), "the default file has no errors or warnings: " + d.errors() + d.warnings());
        check(d.foods().size() == 5, "the default file has the 5 foods of the plugin");
        Food salmon = d.foods().get(0);
        check(salmon.id().equals("salmon_roll") && salmon.fullId().equals("cookery:salmon_roll"), "ids are cookery:<id>");
        check(salmon.recipe().pattern().equals(List.of("KWK", "WRW", "KWK")), "pattern rows");
        check(salmon.recipe().key().get('R').equals("minecraft:salmon") && salmon.recipe().key().get('K').equals("minecraft:dried_kelp"),
                "ingredients get the minecraft: namespace");
        Food beet = d.foods().get(1);
        check(beet.recipe().pattern().equals(List.of("BBB", "GGG", " W ")), "'.' is an empty slot");

        // good lines
        Parsed p = parse("# comment", "", "  ! also a comment",
                "tea = name=Herbal Tea; pattern=H/B; H=#minecraft:leaves; B=glass_bottle; drink=true; afterEatItem=glass_bottle; "
                        + "effect=regeneration,5,1; effect=minecraft:speed,30,0,0.5; count=2");
        check(p.errors().isEmpty() && p.foods().size() == 1, "a good line after comments: " + p.errors());
        Food tea = p.foods().get(0);
        check(tea.recipe().count() == 2 && tea.recipe().key().get('H').equals("#minecraft:leaves"), "count and a tag ingredient");
        check(tea.item().food().drink() && tea.item().food().remainder().equals("minecraft:glass_bottle"), "drink and remainder");
        check(tea.item().food().effects().size() == 2 && tea.item().food().effects().get(0).id().equals("minecraft:regeneration")
                && tea.item().food().effects().get(0).amplifier() == 1 && tea.item().food().effects().get(1).chance() == 0.5f, "effects");

        // bad lines are skipped, good ones around them stay, nothing throws
        Parsed mix = parse("good = name=A; pattern=X; X=stick", "bad", "also_good = name=B; pattern=X; X=stick");
        check(mix.foods().size() == 2 && mix.errors().size() == 1, "a bad line does not stop the others");
        check(mix.errors().get(0).startsWith("line 2: "), "the message names the line number");
        Parsed dup = parse("a = name=A; pattern=X; X=stick", "a = name=B; pattern=X; X=stone");
        check(dup.foods().size() == 1 && dup.foods().get(0).name().equals("A") && dup.errors().get(0).contains("already used"),
                "a repeated id keeps the first");

        check(refused("no equals sign", "no '='"), "no '=' refused");
        check(refused("Bad-Id = name=A; pattern=X; X=stick", "the id 'Bad-Id'"), "a bad id refused");
        check(refused("a = pattern=X; X=stick", "name is required"), "missing name refused");
        check(refused("a = name=A; X=stick", "pattern is required"), "missing pattern refused");
        check(refused("a = name=A; pattern=XY/Z; X=stick; Y=stick; Z=stick", "same width"), "uneven rows refused");
        check(refused("a = name=A; pattern=XXXX; X=stick", "1 to 3 characters"), "a pattern wider than 3 refused");
        check(refused("a = name=A; pattern=X/X/X/X; X=stick", "1 to 3 rows"), "a pattern taller than 3 refused");
        check(refused("a = name=A; pattern=XY; X=stick", "no Y=<item>"), "a symbol without an ingredient refused");
        check(refused("a = name=A; pattern=X; X=stick; Y=stone", "Y is not used"), "an unused ingredient refused");
        check(refused("a = name=A; pattern=X; X=stick; X=stone", "given twice"), "a symbol given twice refused");
        check(refused("a = name=A; pattern=X; X=Not An Item", "not an item id"), "a bad item id refused");
        check(refused("a = name=A; pattern=.; X=stick", "no pattern") || refused("a = name=A; pattern=.; X=stick", "all empty")
                || refused("a = name=A; pattern=.; X=stick", "is not used"), "an empty pattern refused");
        check(refused("a = name=A; pattern=X; X=stick; nutrition=lots", "nutrition must be a whole number"), "bad nutrition refused");
        check(refused("a = name=A; pattern=X; X=stick; nutrition=99", "nutrition must be 0 to 20"), "nutrition range refused");
        check(refused("a = name=A; pattern=X; X=stick; saturation=-1", "saturation must be"), "negative saturation refused");
        check(refused("a = name=A; pattern=X; X=stick; count=100", "count must be 1 to 99"), "count range refused");
        check(refused("a = name=A; pattern=X; X=stick; eatSeconds=0", "eatSeconds must be"), "zero eating time refused");
        check(refused("a = name=A; pattern=X; X=stick; alwaysEdible=maybe", "true or false"), "bad boolean refused");
        check(refused("a = name=A; pattern=X; X=stick; effect=speed,30", "effect,seconds,amplifier"), "short effect refused");
        check(refused("a = name=A; pattern=X; X=stick; effect=speed,x,0", "not a number"), "bad effect number refused");
        check(refused("a = name=A; pattern=X; X=stick; effect=speed,0,0", "seconds >= 1"), "zero-second effect refused (Arbor's message)");
        check(refused("a = name=A; pattern=X; X=stick; colour=red", "unknown field 'colour'"), "unknown field refused");
        check(refused("a = name=A; name=B; pattern=X; X=stick", "given twice"), "a repeated field refused");
        check(refused("a = name=A; pattern=X; X=#minecraft:logs; afterEatItem=#minecraft:logs", "not an item id"), "a tag as remainder refused");
        check(refused("a = name=A; pattern=X; X=stick; textureBase64=not base64!", "base64"), "bad texture refused");
        check(refused("a = name=A; pattern=X; X=stick; standIn=nope nope", "not an item id"), "bad stand-in refused");
        check(refused("a = name=; pattern=X; X=stick", "name is required"), "empty name refused");
        check(refused("a = name=A; pattern=X; ??=stick", "?"), "a bad symbol refused or a stray part named");
        check(refused("a = name=A; pattern=X; X", "not name=value"), "a part without '=' refused");

        // a huge or odd file never throws
        List<String> many = new java.util.ArrayList<>();
        for (int i = 0; i < 2000; i++) {
            many.add(i % 2 == 0 ? "f" + i + " = name=N; pattern=X; X=stick" : "garbage ;;; = = " + i);
        }
        Parsed big = RecipeFile.parse(many);
        check(big.foods().size() == 1000 && big.errors().size() == 1000, "2000 mixed lines: 1000 foods, 1000 skipped");

        if (failures > 0) {
            System.out.println(failures + " FAILED");
            System.exit(1);
        }
        System.out.println("ParseTest: all ok");
    }
}
