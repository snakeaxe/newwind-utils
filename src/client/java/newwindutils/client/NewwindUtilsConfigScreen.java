package newwindutils.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import java.util.Locale;
import java.util.function.DoubleSupplier;
import java.util.function.DoubleConsumer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public class NewwindUtilsConfigScreen extends MenuScreen implements HudPreview.Editing {
    private static final int ROW_HEIGHT = 24;
    private static final int TOP = 46;
    private static final int BOTTOM_RESERVED = 62;

    private final Screen parent;
    private int page = 0;
    enum Section { SIMPLE("Simple"), ADVANCED("Advanced"), BINDS("Show Binds");
        final String label;Section(String label){this.label=label;}
    }
    private Section section=Section.SIMPLE;
    private final boolean selfPage;
    private final HudPreview.State preview = new HudPreview.State();
    private EditorLayout editorLayout;

    public static void openSelf(Screen parent){net.minecraft.client.Minecraft.getInstance().gui.setScreen(new NewwindUtilsConfigScreen(parent,true));}
    public NewwindUtilsConfigScreen(Screen parent) { this(parent,false); }
    private NewwindUtilsConfigScreen(Screen parent,boolean selfPage) {
        super(Component.literal(selfPage?"NewwindUTILS - Self HUD":"NewwindUTILS"));
        this.parent=parent;
        this.selfPage=selfPage;
    }
    record EditorLayout(int controlsX,int controlsWidth,int controlsTop,int rows,
                        int previewX,int previewY,int previewWidth,int previewHeight) {}
    static EditorLayout layoutFor(int width,int height) {
        boolean side=width>=440 || height<220;
        int cw=side?Math.min(240,(width-36)/2):width-24;
        int px=side?12+cw+12:12;
        int py=side?42:92;
        int pw=side?width-px-12:width-24;
        int ph=side?Math.max(64,height-108):Math.max(40,Math.min(90,height-186));
        int top=side?94:py+ph+8;
        int rows=Math.max(1,(height-64-top)/24);
        return new EditorLayout(12,cw,top,rows,px,py,pw,ph);
    }

    @Override
    protected void init() {
        super.init();
        NewwindUtilsConfig config=NewwindUtilsConfigManager.get();
        editorLayout=layoutFor(width,height);
        EditorLayout l=editorLayout;
        // The mode selector is always the first control, outside pagination.
        if(selfPage) addPlainButton("< Back to menu",l.controlsX(),42,l.controlsWidth(),this::onClose);
        else addPlainButton("Target HUD: "+config.targetHudMode.label(),l.controlsX(),42,l.controlsWidth(),()->{
            config.targetHudMode=config.targetHudMode.next();page=0;persistAndRefresh();rebuild();
        });
        int tabWidth=(l.controlsWidth()-8)/3;
        for(Section value:Section.values()){
            Button tab=addPlainButton(value.label,l.controlsX()+value.ordinal()*(tabWidth+4),66,tabWidth,()->{section=value;page=0;rebuild();});tab.active=section!=value;
        }
        List<Entry> entries=entriesFor(buildEntries(config),section);
        int pages=Math.max(1,(entries.size()+l.rows()-1)/l.rows());
        page=Math.max(0,Math.min(page,pages-1));
        for(int i=page*l.rows();i<Math.min(entries.size(),(page+1)*l.rows());i++) {
            Entry entry=entries.get(i);
            int y=l.controlsTop()+(i%l.rows())*24;
            if(entry.number()!=null) addRenderableWidget(new SettingSlider(this,l.controlsX(),y,l.controlsWidth(),entry.number()));
            else addPlainButton(entry.label().get(),l.controlsX(),y,l.controlsWidth(),()->{
                entry.forward().run();persistAndRefresh();rebuild();
            });
        }
        if(pages>1) {
            int bw=(l.controlsWidth()-8)/3;
            addPlainButton("< Prev",l.controlsX(),height-54,bw,()->{page=(page-1+pages)%pages;rebuild();});
            Button label=addPlainButton((page+1)+" / "+pages,l.controlsX()+bw+4,height-54,bw,()->{});label.active=false;
            addPlainButton("Next >",l.controlsX()+2*(bw+4),height-54,bw,()->{page=(page+1)%pages;rebuild();});
        }
        int pw=(l.previewWidth()-18)/2;
        addPlainButton("Full screen",l.previewX()+6,l.previewY()+l.previewHeight()-26,pw,
                ()->minecraft.gui.setScreen(new HudPreview.FullScreen(this,selfPage,preview)));
        addPlainButton("Animate: "+onOff(preview.animated),l.previewX()+12+pw,l.previewY()+l.previewHeight()-26,pw,
                ()->{preview.toggle();rebuild();});
        int bw=(width-28)/2;
        addPlainButton("Reset look",12,height-28,bw,()->{resetAppearance(config,selfPage);persistAndRefresh();rebuild();});
        addPlainButton("Done",16+bw,height-28,bw,this::onClose);
    }

    private List<Entry> buildEntries(NewwindUtilsConfig c) {
        return buildEntries(c,selfPage,
                ()->minecraft.gui.setScreen(new NewwindUtilsConfigScreen(this,true)),
                ()->{});
    }
    static List<Entry> buildEntries(NewwindUtilsConfig c,boolean selfPage,Runnable openSelf,Runnable openItems) {
        List<Entry> list=new ArrayList<>();
        if(selfPage) {
            list.add(toggle(()->"Show Self HUD: "+onOff(c.showSelfHud),()->c.showSelfHud=!c.showSelfHud));
            list.add(number("Self HUD X",()->c.selfHudX,v->c.selfHudX=(int)Math.round(v),-1,5000,1));
            list.add(number("Self HUD Y",()->c.selfHudY,v->c.selfHudY=(int)Math.round(v),0,5000,1));
            list.add(number("HUD Scale",()->c.hudScale,v->c.hudScale=(float)v,0.5,3,0.05));
            addEffectToggles(list,c,true);
            addPanelColors(list,c);
            list.add(detail(toggle(()->"Raw cooldown details: "+onOff(c.showRawSelfCooldowns),()->c.showRawSelfCooldowns=!c.showRawSelfCooldowns)));
            list.add(detail(toggle(()->"Server Cooldowns: "+onOff(c.showServerCooldowns),()->c.showServerCooldowns=!c.showServerCooldowns)));
            return list;
        }
        if(c.targetHudMode.showsScreen()) {
            list.add(number("HUD X",()->c.hudX,v->c.hudX=(int)Math.round(v),0,5000,1));
            list.add(number("HUD Y",()->c.hudY,v->c.hudY=(int)Math.round(v),0,5000,1));
            list.add(number("HUD Scale",()->c.hudScale,v->c.hudScale=(float)v,0.5,3,0.05));
            list.add(detail(number("Name Scale",()->c.nameScale,v->c.nameScale=(float)v,0.75,3,0.05)));
            list.add(toggle(()->"Show Heads: "+onOff(c.showPlayerHeads),()->c.showPlayerHeads=!c.showPlayerHeads));
            if(c.showPlayerHeads) list.add(detail(number("Head Size",()->c.headSize,v->c.headSize=(int)Math.round(v),12,48,1)));
            list.add(detail(number("Card Spacing",()->c.targetCardSpacing,v->c.targetCardSpacing=(int)Math.round(v),0,30,1)));
            list.add(toggle(()->"Display Mode: "+c.timerDisplayMode.label(),()->c.timerDisplayMode=c.timerDisplayMode.next()));
            if(c.timerDisplayMode.showsBar()) {
                list.add(detail(number("Bar Width",()->c.barWidth,v->c.barWidth=(int)Math.round(v),40,300,1)));
                list.add(detail(number("Bar Height",()->c.barHeight,v->c.barHeight=(int)Math.round(v),2,20,1)));
                list.add(detail(toggle(()->"Time-Based Bar Colors: "+onOff(c.colorBarsByRemainingTime),()->c.colorBarsByRemainingTime=!c.colorBarsByRemainingTime)));
            }
            addPanelColors(list,c);
        }
        if(c.targetHudMode.showsNametag()) {
            list.add(number("Nametag Height",()->c.nametagHeight,v->c.nametagHeight=v,0.05,8,0.05));
            list.add(number("Nametag Size",()->c.nametagScale,v->c.nametagScale=(float)v,0.5,3,0.05));
            list.add(toggle(()->"Above-head display: "+c.nametagContent.label(),()->c.nametagContent=c.nametagContent.next()));
            if(c.nametagContent!=NewwindUtilsConfig.NametagContent.TEXT){
                list.add(detail(number("Icon Size",()->c.nametagIconSize,v->c.nametagIconSize=(int)Math.round(v),8,40,1)));
                list.add(detail(number("Icon Spacing",()->c.nametagIconSpacing,v->c.nametagIconSpacing=(int)Math.round(v),0,16,1)));
                list.add(detail(number("Icons Per Row",()->c.nametagIconsPerRow,v->c.nametagIconsPerRow=(int)Math.round(v),1,8,1)));
                list.add(detail(toggle(()->"Icon countdowns: "+onOff(c.nametagIconSeconds),()->c.nametagIconSeconds=!c.nametagIconSeconds)));
                list.add(detail(toggle(()->"Shrink icons with timer: "+onOff(c.nametagIconShrink),()->c.nametagIconShrink=!c.nametagIconShrink)));
                if(c.nametagIconShrink)list.add(detail(number("Minimum Icon Scale",()->c.nametagIconMinimum,v->c.nametagIconMinimum=(float)v,0.2,1,0.05)));
            }
            if(c.nametagContent==NewwindUtilsConfig.NametagContent.TEXT){
            list.add(toggle(()->"Layout: "+c.nametagLayout.label(),()->c.nametagLayout=c.nametagLayout.next()));
            if(c.nametagLayout==NewwindUtilsConfig.NametagLayout.STACKED)
                list.add(detail(number("Line Spacing",()->c.nametagLineSpacing,v->c.nametagLineSpacing=(int)Math.round(v),0,12,1)));
            }
            list.add(detail(number("Decimal Places",()->c.nametagDecimals,v->c.nametagDecimals=(int)Math.round(v),0,2,1)));
            list.add(detail(toggle(()->"Time-Based Text Colors: "+onOff(c.nametagTimeColors),()->c.nametagTimeColors=!c.nametagTimeColors)));
            if(!c.nametagTimeColors) {
                list.add(toggle(()->"Text Color: "+c.nametagColor.label(),()->c.nametagColor=c.nametagColor.next()));
                if(c.nametagColor==NewwindUtilsConfig.NametagColor.CUSTOM) {
                    list.add(detail(number("Text Red",()->c.nametagColorR,v->c.nametagColorR=(int)Math.round(v),0,255,1)));
                    list.add(detail(number("Text Green",()->c.nametagColorG,v->c.nametagColorG=(int)Math.round(v),0,255,1)));
                    list.add(detail(number("Text Blue",()->c.nametagColorB,v->c.nametagColorB=(int)Math.round(v),0,255,1)));
                }
            }
            list.add(detail(toggle(()->"Bold Text: "+onOff(c.nametagBold),()->c.nametagBold=!c.nametagBold)));
            list.add(detail(toggle(()->"Text Shadow: "+onOff(c.nametagShadow),()->c.nametagShadow=!c.nametagShadow)));
            list.add(toggle(()->"Background: "+onOff(c.nametagBackground),()->c.nametagBackground=!c.nametagBackground));
            if(c.nametagBackground) list.add(detail(number("Background Opacity",()->c.nametagBackgroundOpacity,v->c.nametagBackgroundOpacity=(int)Math.round(v),0,255,1)));
        }
        addEffectToggles(list,c,false);
        list.add(toggle(()->"Opponent status effects: "+onOff(c.showOpponentEffects),()->c.showOpponentEffects=!c.showOpponentEffects));
        list.add(detail(toggle(()->"Opponent effect settings",()->OpponentEffectSettings.open(net.minecraft.client.Minecraft.getInstance().gui.screen()))));
        list.add(number("Max Players Shown",()->c.maxTargetsShown,v->c.maxTargetsShown=(int)Math.round(v),1,8,1));
        list.add(detail(toggle(()->"Only Self Effects: "+onOff(c.showOnlySelfTimers),()->c.showOnlySelfTimers=!c.showOnlySelfTimers)));
        return list;
    }
    private static void addEffectToggles(List<Entry> list,NewwindUtilsConfig c,boolean self){
        for(EffectKind kind:EffectKind.values()){
            Entry entry=toggle(()->"Show "+kind.label+": "+onOff(kind.visible(c,self)),()->{
            var hidden=self?c.hiddenSelfEffects:c.hiddenTargetEffects;
            if(!hidden.remove(kind.id))hidden.add(kind.id);
            });
            list.add(new Entry(entry.label(),entry.forward(),null,false,kind!=EffectKind.OTHER));
        }
    }
    private static Entry toggle(LabelSupplier label,Runnable action) { return new Entry(label,action,null); }
    private static void addPanelColors(List<Entry> list,NewwindUtilsConfig c) {
        list.add(toggle(()->"Color Preset: "+c.colorPreset.label(),()->c.colorPreset=c.colorPreset.next()));
        if(c.colorPreset==NewwindUtilsConfig.HudColorPreset.CUSTOM) {
            list.add(detail(number("Custom Red",()->c.customColorR,v->c.customColorR=(int)Math.round(v),0,255,1)));
            list.add(detail(number("Custom Green",()->c.customColorG,v->c.customColorG=(int)Math.round(v),0,255,1)));
            list.add(detail(number("Custom Blue",()->c.customColorB,v->c.customColorB=(int)Math.round(v),0,255,1)));
        }
        list.add(detail(toggle(()->"Outline: "+onOff(c.showOutline),()->c.showOutline=!c.showOutline)));
        list.add(detail(toggle(()->"Text Shadow: "+onOff(c.shadowText),()->c.shadowText=!c.shadowText)));
    }
    static void resetAppearance(NewwindUtilsConfig c,boolean selfPage) {
        NewwindUtilsConfig d=new NewwindUtilsConfig();
        if(!selfPage && c.targetHudMode.showsNametag()) {
            c.nametagContent=d.nametagContent;c.nametagIconSize=d.nametagIconSize;c.nametagIconSpacing=d.nametagIconSpacing;c.nametagIconsPerRow=d.nametagIconsPerRow;
            c.nametagIconSeconds=d.nametagIconSeconds;c.nametagIconShrink=d.nametagIconShrink;c.nametagIconMinimum=d.nametagIconMinimum;
            c.nametagHeight=d.nametagHeight;c.nametagScale=d.nametagScale;c.nametagLineSpacing=d.nametagLineSpacing;
            c.nametagDecimals=d.nametagDecimals;c.nametagShadow=d.nametagShadow;c.nametagBold=d.nametagBold;
            c.nametagBackground=d.nametagBackground;c.nametagBackgroundOpacity=d.nametagBackgroundOpacity;
            c.nametagTimeColors=d.nametagTimeColors;c.nametagLayout=d.nametagLayout;c.nametagColor=d.nametagColor;
            c.nametagColorR=d.nametagColorR;c.nametagColorG=d.nametagColorG;c.nametagColorB=d.nametagColorB;
        }
        if(selfPage || c.targetHudMode.showsScreen()) {
            c.hudScale=d.hudScale;c.timerDisplayMode=d.timerDisplayMode;c.colorPreset=d.colorPreset;
            c.customColorR=d.customColorR;c.customColorG=d.customColorG;c.customColorB=d.customColorB;
            c.showOutline=d.showOutline;c.shadowText=d.shadowText;
            if(selfPage) {c.selfHudX=d.selfHudX;c.selfHudY=d.selfHudY;c.showSelfHud=d.showSelfHud;}
            else {c.hudX=d.hudX;c.hudY=d.hudY;c.nameScale=d.nameScale;c.headSize=d.headSize;
                c.showPlayerHeads=d.showPlayerHeads;c.targetCardSpacing=d.targetCardSpacing;c.barWidth=d.barWidth;
                c.barHeight=d.barHeight;c.colorBarsByRemainingTime=d.colorBarsByRemainingTime;}
        }
    }

    private Button addPlainButton(String text, int x, int y, int width, Runnable action) {
        Button button = MenuTheme.builder(
                Component.literal(text),
                b -> action.run()
        ).bounds(x, y, width, 20).build();
        this.addRenderableWidget(button);
        return button;
    }

    private static void persistAndRefresh() {
        NewwindUtilsConfigManager.get().clamp();
        NewwindUtilsConfigManager.save();
        NewwindUtilsClient.refreshWeaponRegistry();
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    private static String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(parent);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {int mouseX=graphics.mouseX(),mouseY=graphics.mouseY();float partialTick=graphics.partialTicks();
        if(editorLayout!=null) {
            var l=editorLayout;
            HudPreview.drawPanel(graphics,minecraft,l.previewX(),l.previewY(),l.previewWidth(),l.previewHeight(),
                    NewwindUtilsConfigManager.get(),selfPage,preview);
        }
        super.extractRenderState(graphics);
        graphics.centeredText(font,title,width/2,12,0xFFFFFFFF);
        graphics.centeredText(font,"Drag sliders; double-click for an exact value",width/2,27,0xFFBBBBBB);
    }

    @FunctionalInterface
    interface LabelSupplier {
        String get();
    }

    private static Entry number(String label, DoubleSupplier getter, DoubleConsumer setter,
                                double min, double max, double step) {
        return new Entry(() -> label, null, new NumericSetting(label, getter, setter, min, max, step));
    }

    record NumericSetting(String label, DoubleSupplier getter, DoubleConsumer setter,
                                  double min, double max, double step) {
        double normalize(double value) {
            return Math.max(min, Math.min(max, Math.round(value / step) * step));
        }
        String formatted() {
            double number = getter.getAsDouble();
            if (label.equals("Self HUD X") && number == -1) return "Right edge";
            return step >= 1 ? Long.toString(Math.round(number)) : String.format(Locale.US, "%.2f", number);
        }
    }

    static class SettingSlider extends AbstractSliderButton {
        @Override public void extractWidgetRenderState(GuiGraphicsExtractor g){int mx=g.mouseX(),my=g.mouseY();float tick=g.partialTicks();
            MenuTheme.tile(g,getX(),getY(),getWidth(),getHeight(),(isHovered()||isFocused()));
            int fill=(int)Math.round(Math.max(0,Math.min(1,value))*(getWidth()-4));
            g.fill(getX()+2,getY()+getHeight()-4,getX()+2+fill,getY()+getHeight()-2,MenuTheme.ACCENT);
            var font=net.minecraft.client.Minecraft.getInstance().font;
            g.centeredText(font,font.plainSubstrByWidth(getMessage().getString(),getWidth()-10),getX()+getWidth()/2,getY()+6,MenuTheme.TEXT);
        }
        private final Screen parent;
        private final NumericSetting setting;
        private double beforeClick;
        SettingSlider(Screen parent, int x, int y, int width, NumericSetting setting) {
            super(x, y, width, 20, Component.empty(),
                    (setting.getter().getAsDouble() - setting.min()) / (setting.max() - setting.min()));
            this.parent = parent;
            this.setting = setting;
            updateMessage();
        }
        @Override protected void updateMessage() {
            if (setting != null) setMessage(Component.literal(setting.label() + ": " + setting.formatted()));
        }
        @Override protected void applyValue() {
            setting.setter().accept(setting.normalize(setting.min() + value * (setting.max() - setting.min())));
        }
        @Override public void onClick(MouseButtonEvent event, boolean doubleClick) {
            if (doubleClick) {
                setting.setter().accept(beforeClick);
                persistAndRefresh();
                net.minecraft.client.Minecraft.getInstance().gui.setScreen(new NumberInputScreen(parent, setting));
                return;
            }
            beforeClick = setting.getter().getAsDouble();
            super.onClick(event, false);
        }
        @Override public void onRelease(MouseButtonEvent event) {
            super.onRelease(event);
            persistAndRefresh();
        }
        @Override public boolean keyPressed(KeyEvent event) {
            boolean handled = super.keyPressed(event);
            if (handled) persistAndRefresh();
            return handled;
        }
    }

    private static class NumberInputScreen extends MenuScreen implements HudPreview.Editing {
        private final Screen parent;
        private final NumericSetting setting;
        private EditBox input;
        private String error = "";
        NumberInputScreen(Screen parent, NumericSetting setting) {
            super(Component.literal(setting.label()));
            this.parent = parent;
            this.setting = setting;
        }
        @Override protected void init() {
            input = new EditBox(font, width / 2 - 100, height / 2 - 25, 200, 20, title);
            input.setMaxLength(32);
            input.setValue(Double.toString(setting.getter().getAsDouble()));
            addRenderableWidget(input);
            setInitialFocus(input);
            addRenderableWidget(MenuTheme.builder(Component.literal("Save"), b -> {
                try {
                    double number = Double.parseDouble(input.getValue().trim());
                    if (!Double.isFinite(number) || number < setting.min() || number > setting.max()) {
                        error = "Enter a number from " + setting.min() + " to " + setting.max();
                        return;
                    }
                    setting.setter().accept(setting.normalize(number));
                    persistAndRefresh();
                    onClose();
                } catch (NumberFormatException e) { error = "Enter a valid number"; }
            }).bounds(width / 2 - 100, height / 2 + 5, 96, 20).build());
            addRenderableWidget(MenuTheme.builder(Component.literal("Cancel"), b -> onClose())
                    .bounds(width / 2 + 4, height / 2 + 5, 96, 20).build());
        }
        @Override public void onClose() { minecraft.gui.setScreen(parent); }
        @Override public void extractRenderState(GuiGraphicsExtractor graphics) {int x=graphics.mouseX(),y=graphics.mouseY();float partialTick=graphics.partialTicks();
            super.extractRenderState(graphics);
            graphics.centeredText(font, title, width / 2, height / 2 - 55, 0xFFFFFFFF);
            graphics.centeredText(font, error, width / 2, height / 2 + 35, 0xFFFF7777);
        }
    }

    static List<Entry> entriesFor(List<Entry> entries,Section section){
        return entries.stream().filter(e->section==Section.BINDS?e.bindControl():!e.bindControl()&&e.advanced()==(section==Section.ADVANCED)).toList();
    }
    private static Entry detail(Entry e){return new Entry(e.label(),e.forward(),e.number(),true,e.bindControl());}
    record Entry(LabelSupplier label, Runnable forward, NumericSetting number, boolean advanced, boolean bindControl) {
        Entry(LabelSupplier label,Runnable forward,NumericSetting number){this(label,forward,number,false,false);}
    }

}
