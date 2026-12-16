package newwindutils.client;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import newwindutils.client.dungeons.DungeonStatsClient;

public final class DungeonBackgroundSettings {
    public static void open(Screen parent){
        var c=DungeonStatsClient.config();
        Minecraft.getInstance().gui.setScreen(new SimpleSettingsScreen(parent,"Dungeon HUD background","Drag sliders or double-click a value to type a number.",()->List.of(
            SimpleSettingsScreen.action(()->"Background: "+(c.hudBackgroundEnabled?"ON":"OFF"),()->{c.hudBackgroundEnabled=!c.hudBackgroundEnabled;DungeonStatsClient.saveConfig();}),
            SimpleSettingsScreen.number("Opacity",()->c.hudBackgroundOpacity,v->{c.hudBackgroundOpacity=(int)v;DungeonStatsClient.saveConfig();},0,255,1),
            SimpleSettingsScreen.number("Red",()->c.hudBackgroundRed,v->{c.hudBackgroundRed=(int)v;DungeonStatsClient.saveConfig();},0,255,1),
            SimpleSettingsScreen.number("Green",()->c.hudBackgroundGreen,v->{c.hudBackgroundGreen=(int)v;DungeonStatsClient.saveConfig();},0,255,1),
            SimpleSettingsScreen.number("Blue",()->c.hudBackgroundBlue,v->{c.hudBackgroundBlue=(int)v;DungeonStatsClient.saveConfig();},0,255,1)
        )));
    }
}
