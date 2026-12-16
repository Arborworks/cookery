package dev.danielstephenson.arbor.cookery;

/** The file written on first start: the five foods of the original plugin, with food values of this port. */
final class DefaultRecipes {
    private DefaultRecipes() { }

    static final String TEXT = """
            # Cookery recipes: one food per line, 'id = field; field; ...'. Bad lines are skipped and logged.
            # Edit, then restart the server (recipes are read at start).
            # name            what the item is called (required)
            # pattern         rows split by '/', up to 3 x 3; '.' is an empty slot (required)
            # A=item          one letter or digit is an ingredient of the pattern: K=dried_kelp, W=minecraft:wheat, P=#minecraft:planks
            # count           how many one craft makes (1 to 99, default 1)
            # nutrition       hunger points restored (0 to 20, default 4);  saturation: default 0.6 x nutrition
            # eatSeconds      how long eating takes (default 1.6);  alwaysEdible=true: edible with a full hunger bar;  drink=true
            # afterEatItem    the item left behind after eating (a bowl)
            # hungerDecrease  ticks of the Saturation effect after eating (the original plugin's field)
            # effect          effect,seconds,amplifier[,chance] after eating, repeatable: effect=speed,30,0
            # textureBase64   player head texture (the 'value' of a skin's profile); without it the item looks like standIn
            # standIn         the real item, default paper (not placeable); the food has its own name, values and recipe
            salmon_roll = name=Salmon Roll; pattern=KWK/WRW/KWK; K=dried_kelp; W=wheat; R=salmon; nutrition=7; saturation=8.4
            beet_salad = name=Beet Salad; pattern=BBB/GGG/.W.; B=beetroot; G=short_grass; W=bowl; nutrition=6; saturation=7.2; afterEatItem=bowl
            bowl_of_rice = name=Bowl of Rice; pattern=WWW/WWW/.B.; W=wheat; B=bowl; nutrition=6; saturation=6; hungerDecrease=200; afterEatItem=bowl
            steak_sandwich = name=Steak Sandwich; pattern=.B./.S./.B.; B=bread; S=cooked_beef; nutrition=10; saturation=12.8
            salted_herring = name=Salted Herring; pattern=.B./BCB/.B.; B=bone_meal; C=cod; nutrition=5; saturation=6
            """;
}
