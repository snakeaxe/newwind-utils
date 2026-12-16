package newwindutils.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import java.util.*;
public final class OpponentEffectSettings {
    private OpponentEffectSettings(){}
    public static void open(Screen parent){var c=NewwindUtilsConfigManager.get();Minecraft.getInstance().gui.setScreen(new SimpleSettingsScreen(parent,"Opponent status effects","~ means a hit-based estimate; server updates and clears take priority.",()->List.of(
        SimpleSettingsScreen.action(()->"Show opponent effects: "+(c.showOpponentEffects?"ON":"OFF"),()->c.showOpponentEffects=!c.showOpponentEffects),
        SimpleSettingsScreen.action(()->"Estimate arrow / weapon effects: "+(c.estimateOpponentEffects?"ON":"OFF"),()->c.estimateOpponentEffects=!c.estimateOpponentEffects)
    )));}
}
