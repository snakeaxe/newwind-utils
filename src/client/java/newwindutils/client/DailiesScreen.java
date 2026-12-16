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
                    "Give daily kudos: " + (c.giveDailyKudos ? "On" : "Off"),
                    "Sends /like SnakeAxe on Newwind when eligible. " + Dailies.status("like"),
                    () -> c.giveDailyKudos = !c.giveDailyKudos)),
            SimpleSettingsScreen.action(() -> "Daily: " + Dailies.status("daily"), () -> {}),
            SimpleSettingsScreen.action(() -> "Retry paused cooldowns", Dailies::retryPaused)
        )));
    }
}
