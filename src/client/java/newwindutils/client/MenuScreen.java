package newwindutils.client;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
/** Shared visual shell. Input coordinates and existing menu behavior stay native. */
public abstract class MenuScreen extends Screen {
    protected MenuScreen(Component title){super(title);}
    @Override public void extractBackground(GuiGraphicsExtractor g){int x=g.mouseX(),y=g.mouseY();float tick=g.partialTicks();
        g.fill(0,0,width,height,0x880A0710);
        if(!(this instanceof ItemBrowserScreen || this instanceof ItemDetailScreen || this instanceof FeatureMenuScreen || this instanceof SimpleSettingsScreen))MenuTheme.panel(g,5,5,width-10,height-10);
    }
}
