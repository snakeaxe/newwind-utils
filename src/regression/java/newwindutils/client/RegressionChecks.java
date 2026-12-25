package newwindutils.client;

import java.nio.file.Files;
import newwindutils.client.dungeons.StatsData;

public final class RegressionChecks {
    private static String id(ItemCatalog.Entry entry) { return entry == null ? "none" : entry.id(); }

    public static void main(String[] args) throws Exception {
        String server = "play.newwindserver.com:25565";
        assert !DailyCooldown.shouldRun("vote", server, "", true, false);
        assert DailyCooldown.shouldRun("vote", server, "", false, true);
        assert !DailyCooldown.shouldRun("vote", "newwind.com.example.org", "", true, true);
        assert !DailyCooldown.shouldRun("like", server, "", true, true);
        assert DailyCooldown.serverCommand("vote").equals("vote auto");
        assert !DailyCooldown.shouldRun("daily", server, "", false, true);
        assert DailyCooldown.shouldRun("daily", server, "", true, false);
        assert DailyCooldown.remaining("vote", "Vote on cooldown 2h 3m") == 7380;
        assert DailyCooldown.remaining("vote", "Vote auto is on cooldown 23h 59m 1s") == 86341;
        assert DailyCooldown.remaining("daily", "Vote on cooldown 2h") == -1;

        var reminder = new AuctionReminderLogic.Entry("id", server, "item", "seller", 60000, 1);
        reminder.alerted = true;
        assert AuctionReminderLogic.refresh(reminder, new AuctionReminderLogic.Duration(70, 1), 0, 90);
        assert reminder.alerted;
        assert AuctionReminderLogic.refresh(reminder, new AuctionReminderLogic.Duration(180, 1), 0, 90);
        assert !reminder.alerted && reminder.due(91000, 90);
        assert !AuctionReminderLogic.refresh(reminder, new AuctionReminderLogic.Duration(180, 1), 500, 90);

        // Hidden Obscura leaves: exactly one recent tab removal names the player; two at once stay hidden.
        var tab = new TabJoinMatcher();
        var a = java.util.UUID.randomUUID(); var b = java.util.UUID.randomUUID(); var c = java.util.UUID.randomUUID();
        tab.observe(java.util.Map.of(a, "Alpha", b, "Bravo", c, "Charlie"), 0);
        tab.observe(java.util.Map.of(b, "Bravo", c, "Charlie"), 20000);
        assert "Alpha".equals(tab.matchLeave(20500));
        assert tab.matchLeave(20600) == null;
        tab.observe(java.util.Map.of(), 30000);
        assert tab.matchLeave(30100) == null;
        tab.observe(java.util.Map.of(a, "Alpha"), 40000);
        tab.observe(java.util.Map.of(), 50000);
        assert tab.matchLeave(54000) == null;
        assert ReadableJoins.hiddenLeave("##### left the game") && !ReadableJoins.hiddenLeave("Alpha left the game");

        // Night alerts: phases, time left, and carrying a world's time forward from another dimension.
        assert !WorldClock.night(12999) && WorldClock.night(13000) && WorldClock.night(24000 * 5 + 22999) && !WorldClock.night(23000);
        assert WorldClock.untilChange(12000, 1) == 50000 && WorldClock.untilChange(23500, 1) == 13500 * 50L;
        assert WorldClock.untilChange(22000, 2) == 25000 && WorldClock.untilChange(22000, 0) == -1;
        assert WorldClock.difference(23990, 24010) == 20 && WorldClock.difference(5, 23995) == 10;
        var clock = new WorldClock();
        clock.observe(12000, 1, 500000, 1000);
        assert clock.ticksAt(61000, -1) == 13200; // 60s at 20 TPS
        assert clock.ticksAt(61000, 500900) == 12900; // the server lagged at 15 TPS
        assert clock.ticksAt(61000, 7) == 13200 && clock.ticksAt(61000, 900000) == 13200; // another world's game time
        assert WorldClock.seasonal("newwind:snowy_world_2026") && WorldClock.seasonal("newwind:easter_world_2025");
        assert !WorldClock.seasonal("newwind:prisma_world") && !WorldClock.seasonal("minecraft:overworld");
        assert WorldClock.name("newwind:snowy_world_2026").equals("Snowy World");

        // HUD colors: defaults pass through, choices replace them, popup fades still scale opacity.
        var colors = new HudColors();
        assert colors.text(0xFFFFCE70) == 0xFFFFCE70 && colors.background(0xB0101620) == 0xB0101620;
        colors.text = 0x112233; colors.textOpacity = 128; colors.background = 0x445566; colors.backgroundOpacity = 0;
        assert colors.text(0xFFFFCE70) == 0x80112233 && colors.text(0x80FFCE70) == 0x40112233 && colors.background(0xB0101620) == 0x00445566;
        for (int rgb : new int[]{0, 0xFFFFFF, 0xFF0000, 0x00FF00, 0x0000FF, 0x7F7F7F, 0x2FBF71, 0xB58CFF, 0xFF70DC, 0x010203}) {
            float[] hsv = HudColors.toHsv(rgb);
            assert HudColors.fromHsv(hsv[0], hsv[1], hsv[2]) == rgb && HudColors.parse(HudColors.hex(rgb)) == rgb;
        }
        assert HudColors.parse("#12") == -1 && HudColors.parse("red") == -1 && HudColors.parse("ff8800") == 0xFF8800;

        // Area radius: item upgrades, which radius wins, and measuring from hits and particles.
        for (var spec : AreaLogic.all()) {
            var entry = ItemCatalog.byId(spec.id());
            assert entry != null : spec.id();
            for (String up : new String[]{spec.sizeUpgrade(), spec.needs()})
                assert up == null || entry.upgrades().stream().anyMatch(u -> u.name().equals(up)) : spec.id() + " " + up;
        }
        var scythe = AreaLogic.spec("valentines_cupids_scythe");
        assert AreaLogic.key(scythe, "damagesallnearbymobs|").equals("valentines_cupids_scythe");
        String big = AreaLogic.key(scythe, "damagesallnearbymobs|increasedradius|");
        assert big.equals("valentines_cupids_scythe+") && AreaLogic.ofKey(big) == scythe;
        assert AreaLogic.key(AreaLogic.spec("halloween_bat_wings"), "increaseshealthpoolby40|") == null;
        var manual = new java.util.HashMap<String, Double>(); var seen = new java.util.HashMap<String, AreaLogic.Seen>();
        assert AreaLogic.radius(big, manual, seen).equals(new AreaLogic.Radius(8, true));
        assert AreaLogic.radius("halloween_horn_of_omigos", manual, seen).equals(new AreaLogic.Radius(10, false));
        assert !AreaLogic.hit(seen, big, 3) && seen.isEmpty();
        for (int i = 0; i < AreaLogic.HITS_NEEDED; i++) assert AreaLogic.hit(seen, big, 5 + i * 0.2);
        assert AreaLogic.radius(big, manual, seen).equals(new AreaLogic.Radius(6.5, false));
        manual.put(big, 12.0);
        assert AreaLogic.radius(big, manual, seen).equals(new AreaLogic.Radius(12, false));
        var points = new java.util.ArrayList<AreaLogic.Point>();
        assert AreaLogic.fit(points) == null;
        for (int i = 0; i < 100; i++) points.add(new AreaLogic.Point("snow", 100 + 6 * Math.cos(i * Math.PI / 50), 64, -20 + 6 * Math.sin(i * Math.PI / 50), 0, i));
        points.add(new AreaLogic.Point("crit", 500, 64, 500, 0, 1));
        var cloud = AreaLogic.fit(points);
        var spread = new java.util.ArrayList<AreaLogic.Point>();
        spread.add(new AreaLogic.Point("dragon_breath", 0, 64, 0, 3, 1));
        assert AreaLogic.fit(spread) == null;
        spread.add(new AreaLogic.Point("dragon_breath", 0, 64, 0, 3, 2));
        assert AreaLogic.fit(spread).radius() == 3;
        assert AreaLogic.live(2, 4, null) == 2 && AreaLogic.live(2, 4, 6.0) == 3 && AreaLogic.live(4, 0, 6.0) == 6;
        assert Double.isInfinite(AreaLogic.mismatch(0, 2, 3.85)) && Double.isInfinite(AreaLogic.mismatch(1.5, 2, 1.9));
        assert AreaLogic.mismatch(0.2, 2, 1.93) < AreaLogic.mismatch(0.2, 3.85, 1.93);
        assert AreaLogic.poolReach(4, 4) == 4 && AreaLogic.poolReach(1, 4) == 1.6;
        assert AreaLogic.key(AreaLogic.spec("heliast"), "shootsdragonbreath|largerpools|").equals("heliast+");
        assert Math.abs(cloud.x() - 100) < 0.01 && Math.abs(cloud.z() + 20) < 0.01 && Math.abs(cloud.radius() - 6) < 0.01;

        // Troll tab: kill/death detection and /like and /dislike scheduling.
        var troll = new NewwindUtilsConfig();
        assert TrollVotes.commands(troll).isEmpty();
        troll.trollLikeEnabled = true; troll.trollDislikeEnabled = true;
        troll.trollLikeList = "Alpha, Bravo"; troll.trollDislikeList = "alpha, Charlie";
        assert TrollVotes.commands(troll).equals(java.util.List.of("dislike alpha", "dislike charlie", "like bravo"));
        assert TrollVotes.cooldownSeconds("You can like again in 23h 59m 10s") == 86350;
        assert TrollVotes.cooldownSeconds("You must wait 11 hours 2 minutes before disliking again.") == 39720;
        assert TrollVotes.cooldownSeconds("You liked Alpha!") == -1;
        assert TrollVotes.cooldownSeconds("Cooldown: 1d") == 86400;

        // Cost screen: "Tier N" upgrades stack (runes); other upgrades are pick-one.
        var ing = new ItemCatalog.Ingredient("Dragon Egg", 32);
        java.util.List<ItemCatalog.Upgrade> tiers = java.util.List.of(
                new ItemCatalog.Upgrade("Tier 1", "32 x Dragon Egg", java.util.List.of(ing), ""),
                new ItemCatalog.Upgrade("Tier 2", "64 x Dragon Egg", java.util.List.of(new ItemCatalog.Ingredient("Dragon Egg", 64)), ""),
                new ItemCatalog.Upgrade("Tier 3", "96 x Dragon Egg", java.util.List.of(new ItemCatalog.Ingredient("Dragon Egg", 96)), ""));
        var rune = new ItemCatalog.Entry("rune", "Rune", "Runes", "Rune", "Paper", "minecraft:paper", "", null, "", 0, 0, tiers, false, "", true);
        assert CostCalculatorScreen.isTiered(rune);
        assert CostCalculatorScreen.tierPlan(rune, 1, 3).materials().equals(java.util.Map.of("Dragon Egg", 160L));
        assert CostCalculatorScreen.tierPlan(rune, 0, 3).materials().get("Dragon Egg") == 192L;
        assert CostCalculatorScreen.tierPlan(rune, 3, 3).materials().isEmpty() && CostCalculatorScreen.tierPlan(rune, 3, 3).complete();
        var picks = new ItemCatalog.Entry("god", "God", "Legendaries", "Legendary God", "Shears", "minecraft:shears", "", null, "", 12, 10,
                java.util.List.of(new ItemCatalog.Upgrade("Increased Bind Time", "2 x Heart of the Ocean", java.util.List.of(new ItemCatalog.Ingredient("Heart of the Ocean", 2)), "")), false, "", true);
        assert !CostCalculatorScreen.isTiered(picks);
        var levels = UpgradeCosts.levels(UpgradeCosts.Operation.SHARPEN, 18, 30, new NewwindUtilsConfig());
        assert levels.complete() && levels.materials().get("Ember") == 180L && levels.materials().get("Dragon Egg") == 900L;
        assert UpgradeCosts.eggEquivalent(levels.materials(), new NewwindUtilsConfig()).equals("Currency equivalent: 14 stegg + 49 degg");
        assert !UpgradeCosts.levels(UpgradeCosts.Operation.SHARPEN, 5, 30, new NewwindUtilsConfig()).complete();

        var dir = Files.createTempDirectory("newwind-check");


        var file = dir.resolve("stats.json");
        try {
            JsonFiles.write(file, "broken");
            JsonFiles.preserve(file);
            JsonFiles.write(file, "{}");
            try (var backups = Files.newDirectoryStream(dir, "*.bak")) {
                assert Files.readString(backups.iterator().next()).equals("broken");
            }
            var stats = StatsData.load(file);
            var original = stats.startRun(1, "test");
            assert stats.startRun(1, "test") == original;
            stats.resetAll();
            assert stats.startRun(1, "test") != original;
            stats.save(file);
            assert StatsData.load(file).currentRun == null;
        } finally {
            try (var files = Files.newDirectoryStream(dir)) {
                for (var entry : files) Files.delete(entry);
            }
            Files.delete(dir);
        }
        // Held-item identity: lore mechanics beat the vanilla "Diamond Sword" name, renames and lookalike effects.
        String sword = "minecraft:diamond_sword";
        assert id(ItemCatalog.identify(sword, "Diamond Sword", "Diamond Sword",
                java.util.List.of("- Christmas Spirit Heals You", "Upgraded: Increased Critical Damage"))).equals("snowy_tsarloch");
        assert id(ItemCatalog.identify(sword, "Diamond Sword", "My Cool Blade", java.util.List.of("- Christmas Spirit Heals You"))).equals("snowy_tsarloch");
        assert id(ItemCatalog.identify(sword, "Diamond Sword", "Tsarloch", java.util.List.of())).equals("snowy_tsarloch");
        assert id(ItemCatalog.identify(sword, "Diamond Sword", "Tsarloch", java.util.List.of("- Binds the Enemy"))).equals("stasis");
        assert id(ItemCatalog.identify(sword, "Diamond Sword", "Diamond Sword", java.util.List.of("- Freezes the Enemy", "- Binds the Enemy"))).equals("polaris");
        assert id(ItemCatalog.identify(sword, "Diamond Sword", "Diamond Sword", java.util.List.of())).equals("sharpened_vanilla");
        assert ItemCatalog.identify(sword, "Diamond Sword", "Diamond Sword", java.util.List.of("- Some Unknown Mechanic")) == null;
        // Wardrobe sets: old loadouts migrate, codes round-trip, and comparisons know what is better.
        var config = new NewwindUtilsConfig();
        config.wardrobe.put("FEET", new WardrobeModel.Piece("celerior", -1));
        config.clamp();
        assert config.wardrobeSets.size() == 1 && config.wardrobeSets.get(0).gear == config.wardrobe && config.wardrobe.containsKey("FEET");
        var tank = new WardrobeSet("Main; PvP");
        assert tank.name.equals("Main PvP");
        tank.gear.put("HEAD", new WardrobeModel.Piece("veil_of_light", 0));
        tank.gear.put("CHEST", new WardrobeModel.Piece("orochis_forgemail", -1));
        tank.gear.put("LEGS", new WardrobeModel.Piece("voidsteel_leggings", 0));
        tank.gear.put("FEET", new WardrobeModel.Piece("snowy_slippers", -1));
        tank.gear.put("HAND", new WardrobeModel.Piece("vanilla:minecraft:iron_sword", -1));
        for (var piece : tank.gear.values()) assert WardrobeModel.entry(piece) != null : piece;
        assert Math.abs(WardrobeModel.health(tank.gear, config).hp() - 54) < 0.001;
        var shared = WardrobeSet.parse("look at this " + tank.code());
        assert shared != null && shared.name.equals(tank.name) && shared.gear.equals(tank.gear) && tank.code().length() <= 256;
        assert WardrobeSet.parse("nwset:x;celerior,-1;;;;;") == null; // boots in the helmet slot
        assert WardrobeSet.parse("nwset:x;;;;celerior,9;;") == null && WardrobeSet.parse("hello") == null;
        var changes = WardrobeSet.compare(tank.gear, java.util.Map.of("FEET", new WardrobeModel.Piece("celerior", -1)));
        assert changes.contains(new WardrobeSet.Change("Damage taken: -40% -> 0%", -1)) : changes;
        assert changes.contains(new WardrobeSet.Change("Loses blindness immunity", -1)) : changes;
        assert changes.stream().noneMatch(change -> change.text().contains("Speed")) : changes;
        System.out.println("Daily commands, reminders, backups, dungeon and item identity checks passed.");
    }
}
