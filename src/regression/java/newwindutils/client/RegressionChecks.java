package newwindutils.client;

import java.nio.file.Files;
import newwindutils.client.dungeons.StatsData;

public final class RegressionChecks {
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
        System.out.println("Daily commands, reminders, backups and dungeon checks passed.");
    }
}
