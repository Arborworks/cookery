package dev.danielstephenson.arbor.cookery;

import dev.danielstephenson.arbor.api.ItemSpec;
import java.util.List;

/** Plain checks: the food values of the item descriptions, the duplication check and the command text. */
public final class FoodTest {
    static int failures;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "ok   " : "FAIL ") + what);
        if (!ok) {
            failures++;
        }
    }

    static Food one(String line) {
        Parsed p = RecipeFile.parse(List.of(line));
        if (p.foods().size() != 1) {
            throw new AssertionError("not parsed: " + p.errors());
        }
        return p.foods().get(0);
    }

    public static void main(String[] args) {
        Food plain = one("a = name=Plain; pattern=X; X=stick");
        ItemSpec.Food f = plain.item().food();
        check(f.nutrition() == 4 && Math.abs(f.saturation() - 2.4f) < 0.001f, "defaults: nutrition 4, saturation 0.6 x nutrition");
        check(f.seconds() == ItemSpec.Food.DEFAULT_SECONDS && !f.alwaysEdible() && !f.drink(), "defaults: 1.6 s, only when hungry, eaten");
        check(f.remainder() == null && f.effects().isEmpty(), "defaults: no remainder, no effects");
        check(plain.item().standIn().equals("minecraft:paper") && plain.item().model() == null && plain.item().profileTexture() == null,
                "default look: a paper without a head");
        check("Plain".equals(plain.item().name()), "the display name is the item_name");

        Food full = one("b = name=Feast; pattern=XX/XX; X=bread; nutrition=10; saturation=12.8; eatSeconds=3.2; alwaysEdible=true; "
                + "afterEatItem=bowl; hungerDecrease=45; standIn=minecraft:dried_kelp; textureBase64=eyJ0ZXh0dXJlcyI6e319");
        f = full.item().food();
        check(f.nutrition() == 10 && f.saturation() == 12.8f && f.seconds() == 3.2f && f.alwaysEdible(), "values are taken as written");
        check("minecraft:bowl".equals(f.remainder()), "afterEatItem is the use remainder");
        check(f.effects().size() == 1 && f.effects().get(0).id().equals("minecraft:saturation") && f.effects().get(0).seconds() == 3,
                "hungerDecrease=45 ticks is a 3 s Saturation effect (rounded up)");
        check(one("c = name=C; pattern=X; X=stick; hungerDecrease=1").item().food().effects().get(0).seconds() == 1, "1 tick is 1 s (the least)");
        check(full.item().standIn().equals("minecraft:dried_kelp"), "standIn is used");
        check("minecraft:player_head".equals(full.item().model()) && "eyJ0ZXh0dXJlcyI6e319".equals(full.item().profileTexture()),
                "a texture gives the player head look");

        // duplication through the remainder
        check(Balance.check(one("a = name=A; pattern=.W./.B.; W=wheat; B=bowl; afterEatItem=bowl")) == null,
                "a bowl used and returned: balanced");
        check(Balance.check(one("a = name=A; pattern=X; X=wheat")) == null, "no remainder: nothing to check");
        String w = Balance.check(one("a = name=A; pattern=W/B; W=wheat; B=bowl; afterEatItem=bowl; count=3"));
        check(w != null && w.contains("returns 3 x minecraft:bowl") && w.contains("uses 1"), "3 foods from 1 bowl: warned: " + w);
        w = Balance.check(one("a = name=A; pattern=W; W=wheat; afterEatItem=bowl"));
        check(w != null && w.contains("uses 0"), "a remainder that is no ingredient: warned");
        check(Balance.check(one("a = name=A; pattern=BB; B=bowl; afterEatItem=bowl; count=2")) == null, "2 bowls in, 2 foods out: balanced");
        Parsed p = RecipeFile.parse(List.of("a = name=A; pattern=W/B; W=wheat; B=bowl; afterEatItem=bowl; count=3"));
        check(p.foods().size() == 1 && p.warnings().size() == 1 && p.errors().isEmpty(), "a warned food is still loaded");

        // command text
        List<String> info = Describe.info(one("a = name=Pie; pattern=WW./.B.; W=wheat; B=bowl; nutrition=6; saturation=7.2; afterEatItem=bowl; "
                + "effect=speed,30,0,0.5"));
        check(info.get(0).equals("Pie (a)") && info.contains("  [WW.]") && info.contains("  [.B.]") && info.contains("  W = wheat"), "info draws the pattern");
        check(info.contains("Eating: 6 hunger, 7.2 saturation, 1.6 s") && info.contains("Leaves behind: bowl"), "info names the values and the remainder");
        check(info.contains("Effect: speed 1 for 30 s (50% chance)"), "info names effects");
        check(Describe.list(List.of()).get(0).contains("no foods"), "an empty list says so");
        List<String> list = Describe.list(RecipeFile.parse(List.of(DefaultRecipes.TEXT.split("\n"))).foods());
        check(list.size() == 6 && list.get(1).equals("- salmon_roll: Salmon Roll (7 hunger)"), "the list names every food");

        if (failures > 0) {
            System.out.println(failures + " FAILED");
            System.exit(1);
        }
        System.out.println("FoodTest: all ok");
    }
}
