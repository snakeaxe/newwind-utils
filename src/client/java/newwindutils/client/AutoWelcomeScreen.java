package newwindutils.client;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class AutoWelcomeScreen extends MenuScreen {
    private final Screen parent;
    private String draft;private boolean enabled;private boolean readable;private String error="";
    public AutoWelcomeScreen(Screen parent){super(Component.literal("Auto Welcome Back"));this.parent=parent;var c=NewwindUtilsConfigManager.get();draft=c.autoWelcomeMessage==null?"WB {player}":c.autoWelcomeMessage;enabled=c.autoWelcomeEnabled;readable=c.readableObscuraJoins;}
    @Override protected void init(){
        int w=Math.min(380,width-24),x=(width-w)/2;
        addRenderableWidget(MenuTheme.builder(Component.literal("Enabled: "+(enabled?"ON":"OFF")),b->{enabled=!enabled;b.setMessage(Component.literal("Enabled: "+(enabled?"ON":"OFF")));}).bounds(x,42,w,20).build());
        EditBox input=new EditBox(font,x,73,w,20,Component.literal("Welcome message"));input.setMaxLength(240);input.setValue(draft);input.setResponder(v->{draft=v;error="";});addRenderableWidget(input);
        addRenderableWidget(MenuTheme.builder(Component.literal("Whitelist / blacklist..."),b->minecraft.gui.setScreen(new WelcomeListsScreen(this))).bounds(x,99,w,20).build());
        addRenderableWidget(MenuTheme.builder(Component.literal("Readable Obscura joins & leaves: "+(readable?"ON":"OFF")),b->{readable=!readable;b.setMessage(Component.literal("Readable Obscura joins & leaves: "+(readable?"ON":"OFF")));}).bounds(x,123,w,20).build());
        addRenderableWidget(MenuTheme.builder(Component.literal("Timing / cooldown..."),b->openTiming()).bounds(x,147,w,20).build());
        addRenderableWidget(MenuTheme.builder(Component.literal("Save"),b->{if(!WelcomeQueue.valid(draft)){error="Include {player}; use plain chat text, not a command.";return;}var c=NewwindUtilsConfigManager.get();c.autoWelcomeEnabled=enabled;c.readableObscuraJoins=readable;c.autoWelcomeMessage=draft.trim();AutoWelcome.clear();NewwindUtilsConfigManager.save();onClose();}).bounds(x,height-30,(w-6)/2,20).build());
        addRenderableWidget(MenuTheme.builder(Component.literal("Cancel"),b->onClose()).bounds(x+(w+6)/2,height-30,(w-6)/2,20).build());
    }
    @Override public void onClose(){minecraft.gui.setScreen(parent);}
    private void openTiming(){
        var c=NewwindUtilsConfigManager.get();
        minecraft.gui.setScreen(new SimpleSettingsScreen(this,"Auto Welcome timing","Seconds. Drag sliders or double-click to type a number.",()->java.util.List.of(
            SimpleSettingsScreen.number("Delay after join",()->c.welcomeJoinDelaySeconds,v->c.welcomeJoinDelaySeconds=(int)Math.round(v),0,WelcomeQueue.MAX_JOIN_DELAY_SECONDS,1),
            SimpleSettingsScreen.number("Between welcomes",()->c.welcomeCooldownSeconds,v->c.welcomeCooldownSeconds=(int)Math.round(v),1,WelcomeQueue.MAX_COOLDOWN_SECONDS,1)
        )));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g){int x=g.mouseX(),y=g.mouseY();float tick=g.partialTicks();super.extractRenderState(g);g.centeredText(font,title,width/2,15,0xFFFFFFFF);
        var c=NewwindUtilsConfigManager.get();
        String[] lines={"Preview: "+WelcomeQueue.render(draft,"ExamplePlayer"),c.welcomeJoinDelaySeconds+"s join delay; "+c.welcomeCooldownSeconds+"s between welcomes.","Use {player} for the joining player's name."};
        for(int i=0;i<lines.length;i++)if(174+i*13<height-49)g.centeredText(font,font.plainSubstrByWidth(lines[i],width-24),width/2,174+i*13,0xFFCCCCCC);
        if(!error.isEmpty())g.centeredText(font,font.plainSubstrByWidth(error,width-24),width/2,height-43,0xFFFFAAAA);
    }
}
