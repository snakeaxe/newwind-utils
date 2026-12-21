package newwindutils.client;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
public final class DailiesScreen {
    public static void open(Screen parent) {
        var c = NewwindUtilsConfigManager.get();
        Minecraft.getInstance().gui.setScreen(new SimpleSettingsScreen(parent, "Dailies",
                "Daily rewards on this server. Cooldowns come from chat.", () -> List.of(
            new SimpleSettingsScreen.Row(() -> "Auto /daily: " + (c.autoDaily ? "On" : "Off"), () -> {
                c.autoDaily = !c.autoDaily;
                c.dailiesServer = Dailies.server();
            }, null, new SimpleSettingsScreen.SideButton(
                    "Auto /vote auto: " + (c.autoVote ? "On" : "Off"),
                    "Sends /vote auto every 24 hours when off cooldown. Needs max rank. " + Dailies.status("vote"),
                    () -> {
                        c.autoVote = !c.autoVote;
                        c.dailiesServer = Dailies.server();
                    })),
            SimpleSettingsScreen.action(() -> "Daily: " + Dailies.status("daily"), () -> {}),
            SimpleSettingsScreen.action(() -> "Vote: " + Dailies.status("vote"), () -> {}),
            SimpleSettingsScreen.action(() -> "Retry paused cooldowns", Dailies::retryPaused)
        )));
    }
}
