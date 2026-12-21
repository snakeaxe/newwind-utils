package newwindutils.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;

public class FeatureMenuScreen extends MenuScreen {
    private final Screen parent;
    private FeatureMenuModel.Tab tab=FeatureMenuModel.Tab.FEATURES;
    private FeatureMenuModel.Layout layout;
    private double scroll;
    private boolean draggingBar;
    public FeatureMenuScreen(Screen parent){super(Component.literal("Newwind Utils"));this.parent=parent;}
    static List<String> featureNames(){return FeatureMenuModel.all().stream().map(FeatureMenuModel.Card::title).toList();}
    private void rebuild(){clearWidgets();init();}
    private void open(String id){switch(id){
        case "dungeons"->newwindutils.client.dungeons.DungeonStatsClient.open(this);
        case "dailies"->DailiesScreen.open(this);
        case "welcome"->minecraft.gui.setScreen(new AutoWelcomeScreen(this));
        case "turkey"->TurkeyAlerts.open(this);
        case "auctions"->AuctionReminders.open(this);
        case "effects"->OpponentEffectSettings.open(this);
        case "reminders"->BindReminderSettings.open(this);
        case "wardrobe"->minecraft.gui.setScreen(new WardrobeScreen(this));
        case "items"->minecraft.gui.setScreen(new ItemBrowserScreen(this));
        case "keys"->ItemBrowserScreen.openKeys(this);
        case "target"->minecraft.gui.setScreen(new NewwindUtilsConfigScreen(this));
        case "self"->NewwindUtilsConfigScreen.openSelf(this);
    }}
    @Override protected void init(){
        layout=FeatureMenuModel.layout(width,height,tab);var cards=FeatureMenuModel.cards(tab);scroll=layout.clampScroll(scroll,cards.size());
        int tabWidth=(layout.width()-32-6*(FeatureMenuModel.Tab.values().length-1))/FeatureMenuModel.Tab.values().length;
        for(var value:FeatureMenuModel.Tab.values()){
            int x=layout.x()+16+value.ordinal()*(tabWidth+6);
            addRenderableWidget(new TabButton(x,layout.y()+52,tabWidth,value,()->{tab=value;scroll=0;rebuild();}));
        }
        for(int i=0;i<cards.size();i++){
            int x=layout.viewX()+(i%layout.columns())*(layout.cardWidth()+layout.gap());
            int y=layout.viewY()+(i/layout.columns())*(layout.cardHeight()+layout.gap())-(int)Math.round(scroll);
            if(y+layout.cardHeight()>layout.viewY() && y<layout.viewY()+layout.viewHeight())addRenderableWidget(new Card(x,y,cards.get(i)));
        }
        addRenderableWidget(MenuTheme.builder(Component.literal("Done"),b->onClose()).bounds(layout.x()+layout.width()-100,layout.y()+layout.height()-28,84,20).build());
    }
    private void scrollTo(double value){double next=layout.clampScroll(value,FeatureMenuModel.cards(tab).size());if(next!=scroll){scroll=next;rebuild();}}
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(layout.inView(x,y) && vertical!=0){scrollTo(scroll-vertical*32);return true;}return super.mouseScrolled(x,y,horizontal,vertical);
    }
    private boolean barHit(double x,double y){return layout.maxScroll(FeatureMenuModel.cards(tab).size())>0 && x>=layout.x()+layout.width()-20 && x<layout.x()+layout.width()-8 && y>=layout.viewY() && y<layout.viewY()+layout.viewHeight();}
    private void dragBar(double y){int cards=FeatureMenuModel.cards(tab).size();double max=layout.maxScroll(cards);double thumb=Math.max(22,layout.viewHeight()*(double)layout.viewHeight()/layout.totalHeight(cards));scrollTo((y-layout.viewY()-thumb/2)/(layout.viewHeight()-thumb)*max);}
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean doubleClick){if(event.isLeftMouse() && barHit(event.x(),event.y())){draggingBar=true;dragBar(event.y());return true;}return super.mouseClicked(event,doubleClick);}
    @Override public boolean mouseDragged(MouseButtonEvent event,double dx,double dy){if(draggingBar){dragBar(event.y());return true;}return super.mouseDragged(event,dx,dy);}
    @Override public boolean mouseReleased(MouseButtonEvent event){if(draggingBar){draggingBar=false;return true;}return super.mouseReleased(event);}
    @Override public boolean keyPressed(KeyEvent event){
        if(event.key()==InputConstants.KEY_PAGEDOWN){scrollTo(scroll+layout.viewHeight());return true;}
        if(event.key()==InputConstants.KEY_PAGEUP){scrollTo(scroll-layout.viewHeight());return true;}
        if(event.key()==InputConstants.KEY_HOME){scrollTo(0);return true;}
        if(event.key()==InputConstants.KEY_END){scrollTo(layout.maxScroll(FeatureMenuModel.cards(tab).size()));return true;}
        return super.keyPressed(event);
    }
    @Override public void onClose(){minecraft.gui.setScreen(parent);}
    @Override public void extractRenderState(GuiGraphicsExtractor g){int x=g.mouseX(),y=g.mouseY();float tick=g.partialTicks();
        g.fill(0,0,width,height,0x80000000);
        MenuTheme.panel(g,layout.x(),layout.y(),layout.width(),layout.height());
        g.fill(layout.x()+16,layout.y()+15,layout.x()+19,layout.y()+34,MenuTheme.ACCENT);
        g.text(font,"NEWWIND UTILS",layout.x()+27,layout.y()+15,0xFFF0F5FF,false);
        String hint=switch(tab){case FEATURES->"Explore and plan";case SETTINGS->"HUDs and preferences";};
        g.text(font,hint,layout.x()+27,layout.y()+29,0xFF8D9DB1,false);
        super.extractRenderState(g);
        int cards=FeatureMenuModel.cards(tab).size();double max=layout.maxScroll(cards);
        if(max>0){int bx=layout.x()+layout.width()-15,vy=layout.viewY(),vh=layout.viewHeight();int thumb=Math.max(22,(int)(vh*(double)vh/layout.totalHeight(cards)));int top=vy+(int)((vh-thumb)*scroll/max);
            g.fill(bx,vy,bx+3,vy+vh,0xFF202D3D);g.fill(bx,top,bx+3,top+thumb,0xFF7193B8);
        }
        g.text(font,max>0?"Scroll to browse":"Menu key: M",layout.x()+16,layout.y()+layout.height()-22,0xFF8193A9,false);
    }
    private abstract class Clickable extends AbstractWidget {
        private final Runnable action;
        Clickable(int x,int y,int w,int h,String text,Runnable action){super(x,y,w,h,Component.literal(text));this.action=action;}
        @Override public void onClick(MouseButtonEvent event,boolean doubleClick){action.run();}
        @Override public boolean keyPressed(KeyEvent event){if(event.key()==InputConstants.KEY_RETURN || event.key()==InputConstants.KEY_SPACE || event.key()==InputConstants.KEY_NUMPADENTER){playDownSound(minecraft.getSoundManager());action.run();return true;}return super.keyPressed(event);}
        @Override protected void updateWidgetNarration(NarrationElementOutput output){defaultButtonNarrationText(output);}
    }
    private final class TabButton extends Clickable {
        private final FeatureMenuModel.Tab value;
        TabButton(int x,int y,int w,FeatureMenuModel.Tab value,Runnable action){super(x,y,w,22,value.label,action);this.value=value;}
        @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g){int mx=g.mouseX(),my=g.mouseY();float tick=g.partialTicks();boolean selected=value==tab;
            g.fill(getX(),getY(),getRight(),getBottom(),selected?0xFF4D3265:(isHovered()||isFocused())?0xFF382B49:0xFF211E2C);
            if(selected)g.fill(getX(),getBottom()-2,getRight(),getBottom(),MenuTheme.ACCENT);
            g.centeredText(font,value.label,getX()+getWidth()/2,getY()+8,selected?0xFFF4F8FF:0xFF9BACBF);
        }
    }
    private final class Card extends Clickable {
        private final FeatureMenuModel.Card data;private final ItemStack icon;
        Card(int x,int y,FeatureMenuModel.Card data){super(x,y,layout.cardWidth(),layout.cardHeight(),data.title(),()->open(data.id()));this.data=data;
            icon=new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(data.icon())).orElse(Items.BOOK));
            setTooltip(Tooltip.create(Component.literal(data.description())));
        }
        @Override public boolean isMouseOver(double x,double y){return layout.inView(x,y) && super.isMouseOver(x,y);}
        @Override public boolean mouseClicked(MouseButtonEvent event,boolean doubleClick){return layout.inView(event.x(),event.y()) && super.mouseClicked(event,doubleClick);}
        @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g){int mx=g.mouseX(),my=g.mouseY();float tick=g.partialTicks();
            g.enableScissor(layout.viewX(),layout.viewY(),layout.viewX()+layout.viewWidth(),layout.viewY()+layout.viewHeight());
            boolean hover=isFocused() || isHovered() && layout.inView(mx,my);
            g.fill(getX(),getY(),getRight(),getBottom(),hover?0xFF3C2C50:0xFF211E2C);
            g.outline(getX(),getY(),getWidth(),getHeight(),hover?data.accent():0xFF62516F);
            g.fill(getX()+1,getY()+1,getX()+3,getBottom()-1,data.accent());
            var pose=g.pose();pose.pushMatrix();pose.translate(getX()+12,getY()+7);pose.scale(1.2F,1.2F);g.fakeItem(icon,0,0);pose.popMatrix();
            g.text(font,font.plainSubstrByWidth(data.title(),getWidth()-24),getX()+13,getY()+getHeight()-30,0xFFF2F6FF,false);
            g.text(font,font.plainSubstrByWidth(data.subtitle(),getWidth()-24),getX()+13,getY()+getHeight()-16,0xFFB4A8C4,false);
            g.disableScissor();
        }
    }
}