package newwindutils.client;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ReminderAppearanceScreen extends MenuScreen {
    private final Screen parent;private int page;
    public ReminderAppearanceScreen(Screen parent){super(Component.literal("Reminder appearance"));this.parent=parent;}
    private NewwindUtilsConfig c(){return NewwindUtilsConfigManager.get();}
    private int panelWidth(){return Math.min(640,width-24);}
    private int panelHeight(){return Math.min(390,height-24);}
    private int x(){return (width-panelWidth())/2;}
    private int y(){return (height-panelHeight())/2;}
    private int controls(){return (panelWidth()-36)*3/5;}
    private int count(){return Math.max(1,(panelHeight()-100)/24);}
    private void rebuild(){clearWidgets();init();}
    private Button button(String label,int x,int y,int w,Runnable run){return addRenderableWidget(MenuTheme.builder(Component.literal(font.plainSubstrByWidth(label,w-8)),b->run.run()).bounds(x,y,w,20).build());}
    private void save(){NewwindUtilsConfigManager.save();}
    private List<SimpleSettingsScreen.Row> rows(){var c=c();return List.of(
        SimpleSettingsScreen.number("Text size",()->c.bindReminderScale,v->c.bindReminderScale=v,0.5,3,0.05),
        SimpleSettingsScreen.action(()->"Font: "+fontLabel(c.bindReminderFont),()->fonts()),
        SimpleSettingsScreen.action(()->"Bold: "+(c.bindReminderBold?"ON":"OFF"),()->c.bindReminderBold=!c.bindReminderBold),
        SimpleSettingsScreen.action(()->"Italic: "+(c.bindReminderItalic?"ON":"OFF"),()->c.bindReminderItalic=!c.bindReminderItalic),
        SimpleSettingsScreen.action(()->"Text shadow: "+(c.bindReminderShadow?"ON":"OFF"),()->c.bindReminderShadow=!c.bindReminderShadow),
        SimpleSettingsScreen.number("Text red",()->(c.bindReminderColor>>16)&255,v->c.bindReminderColor=(c.bindReminderColor&0x00FFFF)|((int)Math.round(v)<<16),0,255,1),
        SimpleSettingsScreen.number("Text green",()->(c.bindReminderColor>>8)&255,v->c.bindReminderColor=(c.bindReminderColor&0xFF00FF)|((int)Math.round(v)<<8),0,255,1),
        SimpleSettingsScreen.number("Text blue",()->c.bindReminderColor&255,v->c.bindReminderColor=(c.bindReminderColor&0xFFFF00)|(int)Math.round(v),0,255,1),
        SimpleSettingsScreen.number("Text opacity",()->c.bindReminderTextOpacity,v->c.bindReminderTextOpacity=(int)Math.round(v),0,255,1),
        SimpleSettingsScreen.number("Background red",()->(c.bindReminderBackgroundColor>>16)&255,v->c.bindReminderBackgroundColor=(c.bindReminderBackgroundColor&0x00FFFF)|((int)Math.round(v)<<16),0,255,1),
        SimpleSettingsScreen.number("Background green",()->(c.bindReminderBackgroundColor>>8)&255,v->c.bindReminderBackgroundColor=(c.bindReminderBackgroundColor&0xFF00FF)|((int)Math.round(v)<<8),0,255,1),
        SimpleSettingsScreen.number("Background blue",()->(c.bindReminderBackgroundColor>>0)&255,v->c.bindReminderBackgroundColor=(c.bindReminderBackgroundColor&0xFFFF00)|((int)Math.round(v)<<0),0,255,1),
        SimpleSettingsScreen.number("Background opacity (0 = off)",()->c.bindReminderBackgroundOpacity,v->c.bindReminderBackgroundOpacity=(int)Math.round(v),0,255,1),
        SimpleSettingsScreen.action(()->"Color presets",()->colors()),
        SimpleSettingsScreen.action(()->"Test fading popup in game",()->{save();BindReminders.preview();}),
        SimpleSettingsScreen.action(()->"Reset appearance",()->{c.bindReminderScale=1.2;c.bindReminderColor=0xFFF1C9;c.bindReminderFont="minecraft:default";c.bindReminderBold=false;c.bindReminderItalic=false;c.bindReminderShadow=true;c.bindReminderBackgroundOpacity=75;c.bindReminderBackgroundColor=0x08111C;c.bindReminderTextOpacity=255;})
    );}
    @Override protected void init(){
        var rows=rows();int count=count(),pages=(rows.size()+count-1)/count;page=Math.floorMod(page,pages);
        for(int i=page*count;i<Math.min(rows.size(),(page+1)*count);i++){
            var row=rows.get(i);int yy=y()+44+(i%count)*24;
            if(row.number()!=null)addRenderableWidget(new NewwindUtilsConfigScreen.SettingSlider(this,x()+12,yy,controls(),row.number()));
            else button(row.label().get(),x()+12,yy,controls(),()->{row.action().run();save();rebuild();});
        }
        int by=y()+panelHeight()-50;
        button("<",x()+12,by,30,()->{page--;rebuild();});
        Button label=button((page+1)+" / "+pages,x()+46,by,controls()-68,()->{});label.active=false;
        button(">",x()+controls()-18,by,30,()->{page++;rebuild();});
        button("Done",x()+panelWidth()/2-60,y()+panelHeight()-25,120,this::onClose);
    }
    private static String fontLabel(String id){return switch(id){case "minecraft:default"->"Minecraft default";case "minecraft:uniform"->"Unicode";case "minecraft:alt"->"Enchanting symbols";case "minecraft:illageralt"->"Illager symbols";default->id;};}
    private void fonts(){
        var client=Minecraft.getInstance();Set<String> ids=new TreeSet<>();ids.add("minecraft:default");ids.add("minecraft:uniform");
        client.getResourceManager().listResources("font",id->id.getPath().endsWith(".json") && !id.getPath().contains("/include/")).keySet().forEach(id->{String path=id.getPath();ids.add(id.getNamespace()+":"+path.substring(5,path.length()-5));});
        client.gui.setScreen(new SimpleSettingsScreen(this,"Reminder font","Fonts supplied by Minecraft and enabled resource packs.",()->{
            List<SimpleSettingsScreen.Row> rows=new ArrayList<>();for(String id:ids)rows.add(SimpleSettingsScreen.action(()->fontLabel(id)+(id.equals(c().bindReminderFont)?" (selected)":""),()->{c().bindReminderFont=id;save();client.gui.setScreen(this);}));return rows;
        }));
    }
    private void colors(){
        String[] names={"Warm white","White","Red","Gold","Green","Cyan","Blue","Pink"};int[] values={0xFFF1C9,0xFFFFFF,0xFF5555,0xFFCC55,0x55FF88,0x55FFFF,0x6699FF,0xFF88DD};
        Minecraft.getInstance().gui.setScreen(new SimpleSettingsScreen(this,"Reminder color","Choose a preset, or use RGB sliders for an exact color.",()->{
            List<SimpleSettingsScreen.Row> rows=new ArrayList<>();for(int i=0;i<names.length;i++){int index=i;rows.add(SimpleSettingsScreen.action(()->names[index],()->{c().bindReminderColor=values[index];save();Minecraft.getInstance().gui.setScreen(this);}));}return rows;
        }));
    }
    @Override public void onClose(){save();minecraft.gui.setScreen(parent);}
    @Override public void extractRenderState(GuiGraphicsExtractor g){int mx=g.mouseX(),my=g.mouseY();float tick=g.partialTicks();
        g.fill(x(),y(),x()+panelWidth(),y()+panelHeight(),0xF00B1420);g.outline(x(),y(),panelWidth(),panelHeight(),0xFF314B68);
        g.centeredText(font,title,width/2,y()+10,0xFFFFFFFF);
        int px=x()+controls()+24,pw=panelWidth()-controls()-36,py=y()+44,ph=panelHeight()-100;
        g.fill(px,py,px+pw,py+ph,0xFF17283B);g.centeredText(font,"Fitted preview",px+pw/2,py+9,0xFFBDD1E5);
        ReminderAppearance.draw(g,font,c(),List.of("Bind ExamplePlayer","Refresh Poison"),px+pw/2F,py+ph/2F,pw-12,Math.max(20,ph/2-6),1);
        super.extractRenderState(g);
    }
}
