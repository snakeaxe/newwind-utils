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

        // Troll tab: kill/death detection and /like and /dislike scheduling.
        assert TrollFeatures.outcome("Alpha was slain by Me", "Me") == TrollFeatures.Outcome.WIN;
        assert TrollFeatures.outcome("Me was shot by Alpha using [Bow]", "Me") == TrollFeatures.Outcome.LOSE;
        assert TrollFeatures.outcome("Me fell from a high place", "Me") == null;
        assert TrollFeatures.outcome("Alpha was slain by Bravo", "Me") == null;
        assert TrollFeatures.outcome("[VIP] Alpha got obliterated by [MVP] Me with their Hammer of Doom", "Me") == TrollFeatures.Outcome.WIN;
        assert TrollFeatures.outcome("☠ Me was turned to dust by Alpha (4.5 hearts left)", "me") == TrollFeatures.Outcome.LOSE;
        assert TrollFeatures.outcome("Alpha: I got killed by Me lol", "Me") == null;
        assert TrollFeatures.outcome("<Alpha> slain by Me", "Me") == null;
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
        System.out.println("Daily commands, reminders, backups, dungeon and item identity checks passed.");
    }
}
