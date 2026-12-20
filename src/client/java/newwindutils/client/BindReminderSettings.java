package newwindutils.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.*;
public final class BindReminderSettings {
    private BindReminderSettings(){}
    public static void open(Screen parent){var c=NewwindUtilsConfigManager.get();Minecraft.getInstance().gui.setScreen(new SimpleSettingsScreen(parent,"Bind & effect reminders","Short prompts for expiring binds, status effects and custom timers.",()->{
        List<SimpleSettingsScreen.Row> rows=new ArrayList<>();
        rows.add(SimpleSettingsScreen.action(()->"Reminders: "+(c.bindRemindersEnabled?"ON":"OFF"),()->c.bindRemindersEnabled=!c.bindRemindersEnabled));
        rows.add(SimpleSettingsScreen.action(()->"Appearance / live preview",()->Minecraft.getInstance().gui.setScreen(new ReminderAppearanceScreen(Minecraft.getInstance().gui.screen()))));
        rows.add(SimpleSettingsScreen.number("Seconds before expiry",()->c.bindReminderLeadSeconds,v->c.bindReminderLeadSeconds=v,0,5,0.1));
        rows.add(SimpleSettingsScreen.number("Popup duration (seconds)",()->c.bindReminderPopupSeconds,v->c.bindReminderPopupSeconds=v,0.4,2,0.1));
        rows.add(SimpleSettingsScreen.number("Screen height (%)",()->c.bindReminderYPercent,v->c.bindReminderYPercent=(int)Math.round(v),15,75,1));
        for(var kind:EffectKind.values())if(kind!=EffectKind.OTHER)rows.add(SimpleSettingsScreen.action(()->kind.label+": "+(c.bindReminderRules.get(kind.id).enabled?"ON":"OFF"),()->Minecraft.getInstance().gui.setScreen(new Editor(Minecraft.getInstance().gui.screen(),kind))));
        rows.add(SimpleSettingsScreen.action(()->"Status / arrow effect reminders",()->Minecraft.getInstance().gui.setScreen(new StatusPicker(Minecraft.getInstance().gui.screen()))));
        rows.add(SimpleSettingsScreen.action(()->"Test popup",BindReminders::preview));return rows;
    }));}
    private record Choice(String id,String label){}
    private static class StatusPicker extends MenuScreen {
        private final Screen parent;private String query="";private int page;private final List<Button> results=new ArrayList<>();private Button pageLabel;
        StatusPicker(Screen parent){super(Component.literal("Status / arrow effect reminders"));this.parent=parent;}
        private Button button(String text,int x,int y,int w,Runnable action){return addRenderableWidget(MenuTheme.builder(Component.literal(font.plainSubstrByWidth(text,w-8)),b->action.run()).bounds(x,y,w,20).build());}
        private int rows(){return Math.max(1,(height-124)/24);}
        @Override protected void init(){
            results.clear();int w=Math.min(400,width-24),x=(width-w)/2;
            EditBox search=new EditBox(font,x,40,w,20,title);search.setMaxLength(80);search.setHint(Component.literal("Search Poison, Wither, Slowness..."));search.setValue(query);search.setResponder(v->{query=v;page=0;refresh();});addRenderableWidget(search);
            button("<",x,height-54,40,()->{page--;refresh();});pageLabel=button("",x+44,height-54,w-88,()->{});pageLabel.active=false;button(">",x+w-40,height-54,40,()->{page++;refresh();});button("Back",x,height-28,w,this::onClose);refresh();
        }
        private void refresh(){
            for(var button:results)removeWidget(button);results.clear();var c=NewwindUtilsConfigManager.get();List<Choice> all=new ArrayList<>();
            net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.stream().forEach(effect->{String id="status:"+net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getKey(effect);String label=effect.getDisplayName().getString();if(ItemCatalog.normalize(label+" "+id).contains(ItemCatalog.normalize(query)))all.add(new Choice(id,label));});
            all.sort(java.util.Comparator.comparingInt((Choice value)->value.id().endsWith(":poison")?0:value.id().endsWith(":wither")?1:2).thenComparing(Choice::label));
            int count=rows(),pages=Math.max(1,(all.size()+count-1)/count);page=Math.floorMod(page,pages);if(pageLabel!=null)pageLabel.setMessage(Component.literal((page+1)+" / "+pages));int w=Math.min(400,width-24),x=(width-w)/2;
            for(int i=page*count;i<Math.min(all.size(),(page+1)*count);i++){var value=all.get(i);var rule=c.bindReminderRules.get(value.id());results.add(button(value.label()+": "+(rule!=null && rule.enabled?"ON":"OFF"),x,70+(i%count)*24,w,()->minecraft.gui.setScreen(new Editor(this,value.id(),value.label()))));}
        }
        @Override public void onClose(){minecraft.gui.setScreen(parent);}
        @Override public void extractRenderState(GuiGraphicsExtractor g){int x=g.mouseX(),y=g.mouseY();float tick=g.partialTicks();super.extractRenderState(g);g.centeredText(font,title,width/2,12,0xFFFFFFFF);g.centeredText(font,"Uses the tracked effect regardless of weapon source",width/2,27,0xFFBBBBBB);}
    }
    private static class Editor extends MenuScreen {
        private final Screen parent;private final String key;private final BindReminderRule draft;
        Editor(Screen parent,EffectKind kind){this(parent,kind.id,kind.label);}
        Editor(Screen parent,String key,String label){super(Component.literal(label+" reminder"));this.parent=parent;this.key=key;var saved=NewwindUtilsConfigManager.get().bindReminderRules.get(key);draft=saved==null?new BindReminderRule(false,"Refresh {effect} on {player}"):saved.copy();}
        @Override protected void init(){
            int w=Math.min(360,width-24),x=(width-w)/2;EditBox text=new EditBox(font,x,58,w,20,title);text.setMaxLength(80);text.setValue(draft.message);text.setResponder(v->draft.message=v);addRenderableWidget(text);
            addRenderableWidget(MenuTheme.builder(Component.literal("Enabled: "+(draft.enabled?"ON":"OFF")),b->{draft.enabled=!draft.enabled;clearWidgets();init();}).bounds(x,86,w,20).build());
            addRenderableWidget(MenuTheme.builder(Component.literal("Save"),b->{draft.clamp();NewwindUtilsConfigManager.get().bindReminderRules.put(key,draft);NewwindUtilsConfigManager.save();onClose();}).bounds(x,height-54,(w-6)/2,20).build());
            addRenderableWidget(MenuTheme.builder(Component.literal("Cancel"),b->onClose()).bounds(x+(w+6)/2,height-54,(w-6)/2,20).build());
        }
        @Override public void onClose(){minecraft.gui.setScreen(parent);}
        @Override public void extractRenderState(GuiGraphicsExtractor g){int x=g.mouseX(),y=g.mouseY();float tick=g.partialTicks();super.extractRenderState(g);g.centeredText(font,title,width/2,16,0xFFFFFFFF);g.centeredText(font,"Use {player} and {effect}; {bind} also works",width/2,35,0xFFBBBBBB);}
    }
}
