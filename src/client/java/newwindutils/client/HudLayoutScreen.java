package newwindutils.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import newwindutils.client.dungeons.DungeonStatsClient;
import newwindutils.client.dungeons.ModConfig;
import newwindutils.client.dungeons.StatsHud;

import java.util.ArrayList;
import java.util.List;

import static newwindutils.client.LunarUi.*;

/**
 * Lunar-style HUD editor: every enabled HUD is drawn with sample data inside a dashed box.
 * Drag to move, scroll to resize, right-click for settings, R to reset the selected box.
 */
public class HudLayoutScreen extends Screen implements HudPreview.Editing {
    private static final int SNAP=4,MODS_W=76,MODS_H=22;
    /** Fade speed of the centre button, in alpha per millisecond (about 150 ms for a full fade). */
    private static final float FADE_PER_MS=1/150F;
    private final Screen parent;
    private final HudPreview.State preview=new HudPreview.State();
    private final List<Element> elements=new ArrayList<>();
    private Element selected,dragging;
    private double grabX,grabY;
    private boolean snapX,snapY;
    private int modsX,modsY;
    private float modsAlpha=1;
    private long lastFrame;

    public HudLayoutScreen(Screen parent){
        super(Component.literal("Edit HUD layout"));
        this.parent=parent;
        preview.toggle();
        elements.add(new SelfElement());
        elements.add(new DungeonElement());
        elements.add(new AuctionElement());
        elements.add(new AuctionPopupElement());
        elements.add(new NightTimerElement());
        elements.add(new NightPopupElement());
        elements.add(new ReminderElement());
    }

    @Override protected void init(){modsX=width/2-MODS_W/2;modsY=height/2-MODS_H/2;}

    @Override public void extractBackground(GuiGraphicsExtractor g,int mouseX,int mouseY,float tick){g.fill(0,0,width,height,0x40000000);}

    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float tick){
        if(dragging!=null)moveDragged(mouseX,mouseY);
        if(snapX)g.fill(width/2,0,width/2+1,height,BADGE);
        if(snapY)g.fill(0,height/2,width,height/2+1,BADGE);
        for(Element e:elements){
            e.bounds=null;
            if(!e.visible())continue;
            e.bounds=e.draw(g);
            if(e.bounds==null)continue;
            Rect b=e.bounds;
            boolean hover=e==hovered(mouseX,mouseY);
            int x=(int)Math.floor(b.x)-2,y=(int)Math.floor(b.y)-2,w=(int)Math.ceil(b.w)+4,h=(int)Math.ceil(b.h)+4;
            g.fill(x,y,x+w,y+h,e==selected?ACCENT_TINT:hover?0x22FFFFFF:ACCENT_FAINT);
            if(e==selected)g.outline(x,y,w,h,ACCENT);else dashed(g,x,y,w,h,hover?0xFFFFFFFF:0xBBFFFFFF);
        }
        long now=System.currentTimeMillis();
        float step=lastFrame==0?1:Math.min(1,(now-lastFrame)*FADE_PER_MS);lastFrame=now;
        modsAlpha=dragging!=null?Math.max(0,modsAlpha-step):Math.min(1,modsAlpha+step);
        if(modsAlpha>0.02F)modsButton(g,mouseX,mouseY);
        for(Element e:elements){ // labels on top of every box
            if(e.bounds==null||(e!=selected&&e!=hovered(mouseX,mouseY)))continue;
            String tag=e.name+" · "+Math.round(e.scale()*100)+"%";
            int tx=(int)e.bounds.x-2,ty=(int)e.bounds.y-14;
            if(ty<0)ty=(int)(e.bounds.y+e.bounds.h)+3;
            round(g,tx,ty,font.width(tag)+8,11,ACCENT);
            text(g,tag,tx+4,ty+2,0xFFFFFFFF);
        }
        String hint="Drag to move · scroll to resize · right-click for settings · R resets the selected box · Esc to finish";
        String fitted=fit(hint,width-16);
        int hw=font.width(fitted)+12;
        round(g,width/2-hw/2,height-17,hw,13,0x99000000);
        centered(g,fitted,width/2,height-14,0xFFDDDDE6);
        if(elements.stream().noneMatch(e->e.bounds!=null))
            centered(g,"No HUDs are turned on. Enable some in NWutils.",width/2,modsY-16,TEXT);
        super.extractRenderState(g,mouseX,mouseY,tick);
    }
    /** The NWutils button sits in the middle of the screen and fades out while a HUD is being dragged. */
    private void modsButton(GuiGraphicsExtractor g,int mouseX,int mouseY){
        boolean hover=dragging==null&&modsClickable()&&inside(mouseX,mouseY,modsX,modsY,MODS_W,MODS_H);
        round(g,modsX,modsY,MODS_W,MODS_H,fade(hover?ACCENT_HOVER:ACCENT,modsAlpha));
        // Text with very low alpha is skipped by the renderer, so this simply vanishes near the end of the fade.
        g.text(font,Component.literal("NWutils").withStyle(s->s.withBold(true)),
                modsX+MODS_W/2-font.width(Component.literal("NWutils").withStyle(s->s.withBold(true)))/2,modsY+7,fade(0xFFFFFFFF,modsAlpha),false);
    }
    private boolean modsClickable(){return modsAlpha>=0.5F;}
    private static void dashed(GuiGraphicsExtractor g,int x,int y,int w,int h,int color){
        for(int i=0;i<w;i+=4){int e=Math.min(i+2,w);g.fill(x+i,y,x+e,y+1,color);g.fill(x+i,y+h-1,x+e,y+h,color);}
        for(int i=0;i<h;i+=4){int e=Math.min(i+2,h);g.fill(x,y+i,x+1,y+e,color);g.fill(x+w-1,y+i,x+w,y+e,color);}
    }

    private Element hovered(double x,double y){
        for(int i=elements.size()-1;i>=0;i--){var e=elements.get(i);if(e.bounds!=null&&e.bounds.contains(x,y))return e;}
        return null;
    }
    private void moveDragged(double mouseX,double mouseY){
        Rect b=dragging.bounds;if(b==null)return;
        double left=mouseX-grabX,top=mouseY-grabY;
        left=Math.max(0,Math.min(width-b.w,left));top=Math.max(0,Math.min(height-b.h,top));
        snapX=Math.abs(left+b.w/2-width/2.0)<=SNAP;snapY=Math.abs(top+b.h/2-height/2.0)<=SNAP;
        if(snapX)left=width/2.0-b.w/2;
        if(snapY)top=height/2.0-b.h/2;
        if(left<=SNAP)left=0;if(top<=SNAP)top=0;
        if(width-(left+b.w)<=SNAP)left=width-b.w;if(height-(top+b.h)<=SNAP)top=height-b.h;
        dragging.moveTo(left,top,b.w,b.h,width,height);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event,boolean doubleClick){
        double x=event.x(),y=event.y();
        if(event.button()==InputConstants.MOUSE_BUTTON_LEFT&&modsClickable()&&inside(x,y,modsX,modsY,MODS_W,MODS_H)){minecraft.gui.setScreen(new ModMenuScreen(this));return true;}

        Element hit=hovered(x,y);
        if(event.button()==InputConstants.MOUSE_BUTTON_RIGHT&&hit!=null){hit.openSettings(this);return true;}
        if(event.button()==InputConstants.MOUSE_BUTTON_LEFT){
            selected=hit;
            if(hit!=null){dragging=hit;grabX=x-hit.bounds.x;grabY=y-hit.bounds.y;return true;}
        }
        return super.mouseClicked(event,doubleClick);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event){
        if(dragging!=null){dragging=null;snapX=snapY=false;saveAll();return true;}
        return super.mouseReleased(event);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        Element target=hovered(x,y);if(target==null)target=selected;
        if(target!=null&&vertical!=0){target.resize(vertical>0?0.05:-0.05);saveAll();return true;}
        return super.mouseScrolled(x,y,horizontal,vertical);
    }
    @Override public boolean keyPressed(KeyEvent event){
        if(event.key()==InputConstants.KEY_R&&selected!=null){selected.reset();saveAll();return true;}
        return super.keyPressed(event);
    }
    @Override public void onClose(){saveAll();minecraft.gui.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}

    private static void saveAll(){
        NewwindUtilsConfigManager.get().clamp();
        NewwindUtilsConfigManager.save();
        DungeonStatsClient.saveConfig();
    }

    // ---------------------------------------------------------------- elements

    record Rect(double x,double y,double w,double h){
        boolean contains(double px,double py){return px>=x-2&&px<=x+w+2&&py>=y-2&&py<=y+h+2;}
    }

    private abstract static class Element {
        final String name;Rect bounds;
        Element(String name){this.name=name;}
        abstract boolean visible();
        abstract Rect draw(GuiGraphicsExtractor g);
        abstract void moveTo(double left,double top,double w,double h,int screenW,int screenH);
        abstract double scale();
        abstract void resize(double delta);
        abstract void reset();
        abstract void openSettings(Screen from);
        static double clamp(double v,double min,double max){return Math.max(min,Math.min(max,v));}
    }

    private final class SelfElement extends Element {
        SelfElement(){super("Self HUD");}
        boolean visible(){return NewwindUtilsConfigManager.get().showSelfHud;}
        Rect draw(GuiGraphicsExtractor g){
            var c=NewwindUtilsConfigManager.get();
            var timers=HudPreview.previewTimers(preview.timers(),c,true);
            if(c.selfHudStyle==NewwindUtilsConfig.SelfHudStyle.BARS){
                var sorted=SelfBarsHud.sorted(timers,0);
                var b=SelfBarsHud.place(minecraft,sorted.size(),c);
                var pose=g.pose();pose.pushMatrix();pose.translate(b.x(),b.y());pose.scale(b.scale(),b.scale());
                SelfBarsHud.drawLocal(g,minecraft,sorted,0,c);pose.popMatrix();
                return new Rect(b.x(),b.y(),b.width()*b.scale(),b.height()*b.scale());
            }
            var p=NewwindUtilsSelfHud.placement(minecraft,NewwindUtilsSelfHud.measure(minecraft,timers,0,c),c);
            NewwindUtilsSelfHud.renderSampleOnScreen(g,minecraft,timers,0,c);
            float s=p.scale();
            return new Rect(p.x()*s,p.y()*s,p.size().width()*s,p.size().height()*s);
        }
        void moveTo(double left,double top,double w,double h,int sw,int sh){
            var c=NewwindUtilsConfigManager.get();
            if(c.selfHudStyle==NewwindUtilsConfig.SelfHudStyle.BARS){c.selfBarsX=(int)Math.round(left);c.selfBarsY=(int)Math.round(top);return;}
            // Flush with the right edge keeps the original "anchor to right edge" behaviour.
            c.selfHudX=left+w>=sw-1?-1:(int)Math.round(left);
            c.selfHudY=(int)Math.round(top);
        }
        double scale(){return NewwindUtilsConfigManager.get().selfHudScale;}
        void resize(double d){var c=NewwindUtilsConfigManager.get();c.selfHudScale=(float)clamp(c.selfHudScale+d,0.5,3);}
        void reset(){var c=NewwindUtilsConfigManager.get();c.selfHudX=-1;c.selfHudY=10;c.selfBarsX=-1;c.selfBarsY=-1;c.selfHudScale=1F;}
        void openSettings(Screen from){minecraft.gui.setScreen(ModMenuScreen.settings(from,true));}
    }

    private final class DungeonElement extends Element {
        DungeonElement(){super("Dungeon stats");}
        boolean visible(){return DungeonStatsClient.config().enabled;}
        Rect draw(GuiGraphicsExtractor g){var b=StatsHud.draw(g);return new Rect(b.left(),b.top(),b.width(),b.height());}
        void moveTo(double left,double top,double w,double h,int sw,int sh){
            ModConfig c=DungeonStatsClient.config();
            boolean right=c.hudCorner!=null&&c.hudCorner.endsWith("right"),bottom=c.hudCorner!=null&&c.hudCorner.startsWith("bottom");
            c.hudX=(int)Math.round(right?sw-left-w:left);
            c.hudY=(int)Math.round(bottom?sh-top-h:top);
        }
        double scale(){return DungeonStatsClient.config().clampedScale();}
        void resize(double d){var c=DungeonStatsClient.config();c.hudScale=(float)clamp(c.clampedScale()+d,ModConfig.MIN_SCALE,ModConfig.MAX_SCALE);}
        void reset(){var c=DungeonStatsClient.config();c.hudCorner="top_left";c.hudX=4;c.hudY=4;c.hudScale=1F;}
        void openSettings(Screen from){minecraft.gui.setScreen(ModMenuScreen.page(from,"dungeons"));}
    }

    private final class AuctionElement extends Element {
        AuctionElement(){super("Auction timers");}
        boolean visible(){var c=NewwindUtilsConfigManager.get();return c.auctionRemindersEnabled&&c.auctionShowTimers;}
        Rect draw(GuiGraphicsExtractor g){float[] r=AuctionReminders.drawLayoutSample(g);return r==null?null:new Rect(r[0],r[1],r[2],r[3]);}
        void moveTo(double left,double top,double w,double h,int sw,int sh){
            var c=NewwindUtilsConfigManager.get();
            double fx=sw-8-w,fy=sh-8-h;
            c.auctionX=fx<=0?50:clamp((left-4)/fx*100,0,100);
            c.auctionY=fy<=0?0:clamp((top-4)/fy*100,0,100);
        }
        double scale(){return NewwindUtilsConfigManager.get().auctionScale;}
        void resize(double d){var c=NewwindUtilsConfigManager.get();c.auctionScale=clamp(c.auctionScale+d,0.5,3);}
        void reset(){var c=NewwindUtilsConfigManager.get();c.auctionX=50;c.auctionY=0;c.auctionScale=1;}
        void openSettings(Screen from){minecraft.gui.setScreen(ModMenuScreen.page(from,"auctions"));}
    }

    private final class AuctionPopupElement extends Element {
        AuctionPopupElement(){super("Auction popup");}
        boolean visible(){var c=NewwindUtilsConfigManager.get();return c.auctionRemindersEnabled&&c.auctionShowPopup;}
        Rect draw(GuiGraphicsExtractor g){float[] r=AuctionReminders.drawLayoutPopup(g);return r==null?null:new Rect(r[0],r[1],r[2],r[3]);}
        void moveTo(double left,double top,double w,double h,int sw,int sh){
            var c=NewwindUtilsConfigManager.get();
            double fx=sw-8-w,fy=sh-8-h;
            c.auctionPopupX=fx<=0?50:clamp((left-4)/fx*100,0,100);
            c.auctionPopupY=fy<=0?25:clamp((top-4)/fy*100,0,100);
        }
        double scale(){return NewwindUtilsConfigManager.get().auctionPopupScale;}
        void resize(double d){var c=NewwindUtilsConfigManager.get();c.auctionPopupScale=clamp(c.auctionPopupScale+d,0.5,3);}
        void reset(){var c=NewwindUtilsConfigManager.get();c.auctionPopupX=50;c.auctionPopupY=25;c.auctionPopupScale=1.4;}
        void openSettings(Screen from){minecraft.gui.setScreen(ModMenuScreen.page(from,"auctions"));}
    }

    private final class NightTimerElement extends Element {
        NightTimerElement(){super("Night timer");}
        boolean visible(){var c=NewwindUtilsConfigManager.get();return c.nightAlertsEnabled&&c.nightShowTimer;}
        Rect draw(GuiGraphicsExtractor g){float[] r=NightAlerts.drawLayoutTimer(g);return r==null?null:new Rect(r[0],r[1],r[2],r[3]);}
        void moveTo(double left,double top,double w,double h,int sw,int sh){
            var c=NewwindUtilsConfigManager.get();
            double fx=sw-8-w,fy=sh-8-h;
            c.nightX=fx<=0?0:clamp((left-4)/fx*100,0,100);
            c.nightY=fy<=0?40:clamp((top-4)/fy*100,0,100);
        }
        double scale(){return NewwindUtilsConfigManager.get().nightScale;}
        void resize(double d){var c=NewwindUtilsConfigManager.get();c.nightScale=clamp(c.nightScale+d,0.5,3);}
        void reset(){var c=NewwindUtilsConfigManager.get();c.nightX=0;c.nightY=40;c.nightScale=1;}
        void openSettings(Screen from){minecraft.gui.setScreen(ModMenuScreen.page(from,"night"));}
    }

    private final class NightPopupElement extends Element {
        NightPopupElement(){super("Night popup");}
        boolean visible(){var c=NewwindUtilsConfigManager.get();return c.nightAlertsEnabled&&c.nightPopup;}
        Rect draw(GuiGraphicsExtractor g){float[] r=NightAlerts.drawLayoutPopup(g);return r==null?null:new Rect(r[0],r[1],r[2],r[3]);}
        void moveTo(double left,double top,double w,double h,int sw,int sh){
            var c=NewwindUtilsConfigManager.get();
            double fx=sw-8-w,fy=sh-8-h;
            c.nightPopupX=fx<=0?50:clamp((left-4)/fx*100,0,100);
            c.nightPopupY=fy<=0?10:clamp((top-4)/fy*100,0,100);
        }
        double scale(){return NewwindUtilsConfigManager.get().nightPopupScale;}
        void resize(double d){var c=NewwindUtilsConfigManager.get();c.nightPopupScale=clamp(c.nightPopupScale+d,0.5,3);}
        void reset(){var c=NewwindUtilsConfigManager.get();c.nightPopupX=50;c.nightPopupY=10;c.nightPopupScale=1.4;}
        void openSettings(Screen from){minecraft.gui.setScreen(ModMenuScreen.page(from,"night"));}
    }

    /** The reminder popup is always centred horizontally, so it only moves up and down. */
    private final class ReminderElement extends Element {
        ReminderElement(){super("Bind reminder");}
        boolean visible(){return NewwindUtilsConfigManager.get().bindRemindersEnabled;}
        Rect draw(GuiGraphicsExtractor g){
            var c=NewwindUtilsConfigManager.get();
            float top=height*c.bindReminderYPercent/100F;
            float[] r=ReminderAppearance.draw(g,font,c,List.of("Bind ExamplePlayer"),width/2F,top,(int)(width*0.82),Math.max(1,height-(int)top-8),1);
            return r==null?null:new Rect(r[0],r[1],r[2],r[3]);
        }
        void moveTo(double left,double top,double w,double h,int sw,int sh){
            var c=NewwindUtilsConfigManager.get();
            // The drawn box starts a little above the text anchor.
            double anchor=top+5*ReminderAppearance.fit(c.bindReminderScale,1,1,sw,sh);
            c.bindReminderYPercent=(int)Math.round(clamp(anchor/sh*100,15,75));
        }
        double scale(){return NewwindUtilsConfigManager.get().bindReminderScale;}
        void resize(double d){var c=NewwindUtilsConfigManager.get();c.bindReminderScale=clamp(c.bindReminderScale+d,0.5,3);}
        void reset(){var c=NewwindUtilsConfigManager.get();c.bindReminderYPercent=35;c.bindReminderScale=1.2;}
        void openSettings(Screen from){minecraft.gui.setScreen(ModMenuScreen.page(from,"reminders"));}
    }
}
