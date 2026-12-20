package newwindutils.client;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
public final class WelcomeListsScreen extends MenuScreen {
    private final Screen parent;private boolean only;private String allow,block,error="";
    public WelcomeListsScreen(Screen parent){super(Component.literal("Welcome player lists"));this.parent=parent;var c=NewwindUtilsConfigManager.get();only=c.welcomeWhitelistOnly;allow=c.welcomeWhitelist==null?"":c.welcomeWhitelist;block=c.welcomeBlacklist==null?"":c.welcomeBlacklist;}
    @Override protected void init(){int w=Math.min(380,width-24),x=(width-w)/2;
        addRenderableWidget(MenuTheme.builder(Component.literal(only?"Mode: Whitelist only":"Mode: Everyone except blacklist"),b->{only=!only;b.setMessage(Component.literal(only?"Mode: Whitelist only":"Mode: Everyone except blacklist"));}).bounds(x,38,w,20).build());
        EditBox a=new EditBox(font,x,80,w,20,Component.literal("Whitelist"));a.setMaxLength(2048);a.setValue(allow);a.setResponder(v->allow=v);addRenderableWidget(a);
        EditBox b=new EditBox(font,x,123,w,20,Component.literal("Blacklist"));b.setMaxLength(2048);b.setValue(block);b.setResponder(v->block=v);addRenderableWidget(b);
        addRenderableWidget(MenuTheme.builder(Component.literal("Save lists"),v->{if(!WelcomeNames.valid(allow)||!WelcomeNames.valid(block)){error="Use usernames separated by commas or spaces.";return;}var c=NewwindUtilsConfigManager.get();c.welcomeWhitelistOnly=only;c.welcomeWhitelist=allow;c.welcomeBlacklist=block;AutoWelcome.clear();NewwindUtilsConfigManager.save();onClose();}).bounds(x,height-28,(w-6)/2,20).build());
        addRenderableWidget(MenuTheme.builder(Component.literal("Cancel"),v->onClose()).bounds(x+(w+6)/2,height-28,(w-6)/2,20).build());
    }
    @Override public void onClose(){minecraft.gui.setScreen(parent);}
    @Override public void extractRenderState(GuiGraphicsExtractor g){int x=g.mouseX(),y=g.mouseY();float t=g.partialTicks();super.extractRenderState(g);g.centeredText(font,title,width/2,14,0xFFFFFFFF);int left=(width-Math.min(380,width-24))/2;g.text(font,"Whitelist (only these usernames)",left,67,0xFFCCCCCC,false);g.text(font,"Blacklist (always skipped)",left,110,0xFFCCCCCC,false);g.centeredText(font,font.plainSubstrByWidth(error.isEmpty()?"Names ignore case. Blacklist takes priority.":error,width-24),width/2,156,0xFFCCCCCC);}
}
