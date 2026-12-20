package newwindutils.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.List;
import java.util.function.*;

/** Shared paged settings controls. */
class SimpleSettingsScreen extends MenuScreen {
    record SideButton(String label, String tooltip, Runnable action) {}
    record Row(Supplier<String> label, Runnable action, NewwindUtilsConfigScreen.NumericSetting number, SideButton side) {
        Row(Supplier<String> label, Runnable action, NewwindUtilsConfigScreen.NumericSetting number) {
            this(label, action, number, null);
        }
    }
    static Row number(String label,DoubleSupplier getter,DoubleConsumer setter,double min,double max,double step){
        return new Row(()->label,null,new NewwindUtilsConfigScreen.NumericSetting(label,getter,setter,min,max,step));
    }
    static Row action(Supplier<String> label,Runnable action){return new Row(label,action,null);}
    private final Screen parent;
    private final String subtitle;
    private final Supplier<List<Row>> rows;
    private int page;
    SimpleSettingsScreen(Screen parent,String title,String subtitle,Supplier<List<Row>> rows){
        super(Component.literal(title));this.parent=parent;this.subtitle=subtitle;this.rows=rows;
    }
    @Override protected void init(){
        List<Row> values=rows.get();int count=Math.max(1,(height-112)/24),pages=Math.max(1,(values.size()+count-1)/count);
        page=Math.max(0,Math.min(page,pages-1));int w=Math.min(360,width-24),x=(width-w)/2;
        for(int i=page*count;i<Math.min(values.size(),(page+1)*count);i++){
            Row row=values.get(i);int y=50+(i%count)*24;
            if(row.number()!=null)addRenderableWidget(new NewwindUtilsConfigScreen.SettingSlider(this,x,y,w,row.number()));
            else {
                SideButton side = row.side();
                int sideWidth = side == null ? 0 : Math.min(w / 2, font.width(side.label()) + 16);
                int mainWidth = side == null ? w : w - sideWidth - 4;
                addRenderableWidget(MenuTheme.builder(Component.literal(font.plainSubstrByWidth(row.label().get(), mainWidth - 10)),
                        b -> applyAction(row.action())).bounds(x, y, mainWidth, 20).build());
                if (side != null) {
                    addRenderableWidget(MenuTheme.builder(Component.literal(side.label()), b -> applyAction(side.action()))
                            .bounds(x + w - sideWidth, y, sideWidth, 20)
                            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(side.tooltip()))).build());
                }
            }
        }
        if(pages>1){
            addRenderableWidget(MenuTheme.builder(Component.literal("<"),b->{page=(page-1+pages)%pages;clearWidgets();init();}).bounds(width/2-100,height-54,60,20).build());
            Button label=addRenderableWidget(MenuTheme.builder(Component.literal((page+1)+" / "+pages),b->{}).bounds(width/2-36,height-54,72,20).build());label.active=false;
            addRenderableWidget(MenuTheme.builder(Component.literal(">"),b->{page=(page+1)%pages;clearWidgets();init();}).bounds(width/2+40,height-54,60,20).build());
        }
        addRenderableWidget(MenuTheme.builder(Component.literal("Done"),b->onClose()).bounds(width/2-100,height-28,200,20).build());
    }
    private void applyAction(Runnable action) {
        action.run();
        persist();
        clearWidgets();
        init();
    }
    static void persist(){NewwindUtilsConfigManager.save();NewwindUtilsClient.refreshWeaponRegistry();}
    @Override public void onClose(){persist();minecraft.gui.setScreen(parent);}
    @Override public void extractRenderState(GuiGraphicsExtractor g){int x=g.mouseX(),y=g.mouseY();float partialTick=g.partialTicks();
        MenuTheme.panel(g,(width-Math.min(384,width-12))/2,5,Math.min(384,width-12),height-10);
        super.extractRenderState(g);g.centeredText(font,title,width/2,12,0xFFFFFFFF);
        g.centeredText(font,font.plainSubstrByWidth(subtitle,width-20),width/2,31,0xFFBBBBBB);
    }
}
