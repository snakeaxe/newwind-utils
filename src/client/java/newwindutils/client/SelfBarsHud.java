package newwindutils.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.*;

/**
 * Self HUD "Bars" style: one slim row per bind beside the crosshair (icon, thin bar, seconds),
 * the bind ending soonest on top, flashing red in its last second.
 */
final class SelfBarsHud {
    static final int ICON=10,BAR_W=46,ROW=12;
    private static final Map<EffectKind,ItemStack> ICONS=new EnumMap<>(EffectKind.class);
    private SelfBarsHud(){}

    record Box(float x,float y,float scale,int width,int height){}

    static List<ActiveEffectTimer> sorted(List<ActiveEffectTimer> timers,long now){
        var list=new ArrayList<>(timers);
        list.sort(Comparator.comparingInt(t->t.remainingTicks(now)));
        return list;
    }
    static int width(Minecraft mc){return ICON+3+BAR_W+4+mc.font.width("00.0s");}
    static int height(int rows){return Math.max(1,rows)*ROW-2;}

    /** Screen placement. selfBarsX/Y of -1 means "beside the crosshair". */
    static Box place(Minecraft mc,int rows,NewwindUtilsConfig c){
        int w=width(mc),h=height(rows);float s=c.selfHudScale;
        float sw=mc.getWindow().getGuiScaledWidth(),sh=mc.getWindow().getGuiScaledHeight();
        float x=c.selfBarsX<0?sw/2F+14:c.selfBarsX;
        float y=c.selfBarsY<0?sh/2F-h*s/2F:c.selfBarsY;
        x=Math.max(0,Math.min(sw-w*s,x));y=Math.max(0,Math.min(sh-h*s,y));
        return new Box(x,y,s,w,h);
    }

    static void render(GuiGraphicsExtractor g,Minecraft mc,List<ActiveEffectTimer> timers,long now,NewwindUtilsConfig c){
        var list=sorted(timers,now);
        Box b=place(mc,list.size(),c);
        var pose=g.pose();pose.pushMatrix();pose.translate(b.x(),b.y());pose.scale(b.scale(),b.scale());
        drawLocal(g,mc,list,now,c);
        pose.popMatrix();
    }

    /** Draws the rows with their top-left corner at the current origin, unscaled. */
    static void drawLocal(GuiGraphicsExtractor g,Minecraft mc,List<ActiveEffectTimer> timers,long now,NewwindUtilsConfig c){
        HudColors colors=c.colors("self");
        int back=colors.background(0);
        if((back>>>24)!=0 && !timers.isEmpty())g.fill(-3,-3,width(mc)+3,height(timers.size())+3,back);
        boolean blink=(System.currentTimeMillis()/150)%2==0;
        for(int i=0;i<timers.size();i++){
            var t=timers.get(i);int y=i*ROW;
            EffectKind kind=EffectKind.ofEffect(t.effectId());
            float seconds=t.remainingSeconds(now);
            boolean ending=seconds<1F;
            ItemStack icon=icon(kind);
            if(!icon.isEmpty()){
                var pose=g.pose();pose.pushMatrix();pose.translate(0,y-1);pose.scale(ICON/16F,ICON/16F);g.fakeItem(icon,0,0);pose.popMatrix();
            }else g.fill(1,y,ICON-1,y+ICON-2,color(kind));
            int bx=ICON+3,by=y+3;
            g.fill(bx,by,bx+BAR_W,by+3,0x88000000);
            int fill=Math.round(BAR_W*Math.max(0,Math.min(1,t.progress(now))));
            g.fill(bx,by,bx+fill,by+3,ending&&blink?0xFFFF5A5A:color(kind));
            String text=String.format(Locale.US,"%.1fs",seconds);
            g.text(mc.font,text,bx+BAR_W+4,y,ending?HudColors.tint(0xFFFF7A7A,-1,colors.textOpacity):colors.text(0xFFFFFFFF),true);
        }
    }

    static int color(EffectKind kind){
        return switch(kind){case BIND->0xFFB58CFF;case GAPPLE->0xFFFFC94A;case ELYTRA->0xFF7AB8FF;case FOOD->0xFF7BD88F;case OTHER->0xFFCCCCCC;};
    }
    private static ItemStack icon(EffectKind kind){
        var cached=ICONS.get(kind);
        if(cached!=null)return cached;
        try{
            var stack=new ItemStack(switch(kind){case BIND->Items.ENDER_PEARL;case GAPPLE->Items.GOLDEN_APPLE;case ELYTRA->Items.ELYTRA;case FOOD->Items.COOKED_BEEF;case OTHER->Items.CLOCK;});
            ICONS.put(kind,stack);return stack;
        }catch(RuntimeException e){return ItemStack.EMPTY;}
    }
}
