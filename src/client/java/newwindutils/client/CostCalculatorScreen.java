package newwindutils.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static newwindutils.client.LunarUi.*;

/**
 * "Max out" cost plan: Sharpness, Unbreaking and the upgrade each get a row with a tick box, a start value and a target,
 * and the grand total adds up every ticked row. The start comes from the held item, the base item, or custom numbers.
 * Upgrades are pick-one, except "Tier N" upgrades (runes), which stack: going from tier 2 to 5 pays tiers 3, 4 and 5.
 */
public class CostCalculatorScreen extends Screen {
    enum Source { HELD("Held item"), BASE("Base"), CUSTOM("Custom"); final String label; Source(String l){label=l;} }
    private record Hit(int x,int y,int w,int h,Runnable action){}

    static final int SHARP_MAX=30,UNB_MAX=20;
    private static final int ROW_H=22,OPTION_H=18,OR_H=9;
    private static final int GOLD_TEXT=0xFFFFD88A,GOLD_SOFT=0x40E0A33C;
    private static final Pattern TIER=Pattern.compile("(?i)tier\\s*\\d+");

    private final Screen parent;
    private final ItemCatalog.Entry entry;
    private final ItemCatalog.HeldState held;
    private final boolean tiered,showSharp,showUnb,showUp;
    private Source source;
    private int sharpFrom,sharpTo,unbFrom,unbTo;
    /** Pick-one: index of the upgrade the item has (-1 none) and of the one wanted. Tiered: tier levels, 0 = no tier. */
    private int upFrom,upTo;
    private boolean useSharp=true,useUnb=true,useUp=true;
    private double scroll;
    private int contentH;
    private final List<Hit> hits=new ArrayList<>();
    private final Map<String,ItemStack> icons=new HashMap<>();
    private int wx,wy,ww,wh;

    public CostCalculatorScreen(Screen parent,ItemCatalog.Entry entry){
        super(Component.literal("Costs: "+entry.name()));
        this.parent=parent;this.entry=entry;
        var client=Minecraft.getInstance();
        var match=client.player==null?null:ItemCatalog.find(client.player.getMainHandItem());
        held=match!=null&&match.id().equals(entry.id())?ItemCatalog.heldState(client.player.getMainHandItem(),entry):null;
        tiered=isTiered(entry);
        showSharp=entry.baseSharpness()>0||held!=null&&held.sharpness()>0;
        showUnb=entry.baseUnbreaking()>0||held!=null&&held.unbreaking()>0;
        showUp=!entry.upgrades().isEmpty();
        if(held!=null)applyHeld();else applyBase();
    }

    /** True when every upgrade is named "Tier N": those stack instead of replacing each other. */
    static boolean isTiered(ItemCatalog.Entry e){
        return !e.upgrades().isEmpty()&&e.upgrades().stream().allMatch(u->TIER.matcher(u.name().trim()).matches());
    }
    /** Materials for raising a tiered upgrade from tier {@code from} to tier {@code to} (each tier's recipe, summed). */
    static UpgradeCosts.Plan tierPlan(ItemCatalog.Entry e,int from,int to){
        Map<String,Long> costs=new LinkedHashMap<>();boolean complete=true;
        for(int i=Math.max(0,from);i<Math.min(to,e.upgrades().size());i++){
            var u=e.upgrades().get(i);
            if(u.ingredients().isEmpty())complete=false;
            for(var ing:u.ingredients())if(ing.amount()>0)costs.merge(ing.item(),ing.amount(),Long::sum);
        }
        return new UpgradeCosts.Plan(costs,complete,0,"");
    }

    // ---------------------------------------------------------------- start values

    private int sharpCap(){return Math.max(SHARP_MAX,Math.max(entry.baseSharpness(),held==null?0:held.sharpness()));}
    private int unbCap(){return Math.max(UNB_MAX,Math.max(entry.baseUnbreaking(),held==null?0:held.unbreaking()));}
    private int tierCount(){return entry.upgrades().size();}
    private int baseUp(){return tiered?0:-1;}

    private void applyHeld(){
        if(held==null)return;
        source=Source.HELD;
        sharpFrom=held.sharpness();unbFrom=held.unbreaking();
        upFrom=tiered?held.upgradeIndex()+1:held.upgradeIndex();
        resetTargets();
    }
    private void applyBase(){
        source=Source.BASE;
        sharpFrom=entry.baseSharpness();unbFrom=entry.baseUnbreaking();upFrom=baseUp();
        resetTargets();
    }
    private void resetTargets(){
        sharpTo=Math.max(sharpFrom,SHARP_MAX);unbTo=Math.max(unbFrom,UNB_MAX);
        upTo=tiered?tierCount():Math.max(0,upFrom);
        clampAll();
    }
    private void clampAll(){
        sharpFrom=clamp(sharpFrom,0,sharpCap());sharpTo=clamp(sharpTo,sharpFrom,sharpCap());
        unbFrom=clamp(unbFrom,0,unbCap());unbTo=clamp(unbTo,unbFrom,unbCap());
        if(tiered){upFrom=clamp(upFrom,0,tierCount());upTo=clamp(upTo,upFrom,tierCount());}
        else{upFrom=clamp(upFrom,-1,tierCount()-1);upTo=clamp(upTo,0,Math.max(0,tierCount()-1));}
    }
    private static int clamp(int v,int min,int max){return Math.max(min,Math.min(max,v));}
    /** Any change to a start value makes the start "Custom". */
    private void editStart(Runnable change){change.run();source=Source.CUSTOM;clampAll();}

    // ---------------------------------------------------------------- plans

    private UpgradeCosts.Plan sharpPlan(){return UpgradeCosts.levels(UpgradeCosts.Operation.SHARPEN,sharpFrom,sharpTo,NewwindUtilsConfigManager.get());}
    private UpgradeCosts.Plan unbPlan(){return UpgradeCosts.levels(UpgradeCosts.Operation.REINFORCE,unbFrom,unbTo,NewwindUtilsConfigManager.get());}
    private UpgradeCosts.Plan upPlan(){return tiered?tierPlan(entry,upFrom,upTo):UpgradeCosts.ability(entry,upTo,upFrom);}
    private List<UpgradeCosts.Plan> tickedPlans(){
        List<UpgradeCosts.Plan> out=new ArrayList<>();
        if(showSharp&&useSharp)out.add(sharpPlan());
        if(showUnb&&useUnb)out.add(unbPlan());
        if(showUp&&useUp)out.add(upPlan());
        return out;
    }
    private static String costText(UpgradeCosts.Plan p){
        String mats=p.materials().entrySet().stream().map(e->e.getValue()+" "+e.getKey()).collect(Collectors.joining(" · "));
        if(mats.isEmpty())return p.complete()?"Nothing to pay":"No published cost";
        return p.complete()?mats:mats+" + unpriced levels";
    }

    // ---------------------------------------------------------------- icons

    private ItemStack materialIcon(String name){
        var cached=icons.get(name);if(cached!=null)return cached;
        ItemStack stack;
        try{
            String look=name.equalsIgnoreCase("Gold Coin")?"Newwind Gold Coin":name;
            var match=ItemCatalog.all().stream().filter(e->e.name().equalsIgnoreCase(look)).findFirst();
            String id=match.map(ItemCatalog.Entry::materialId).orElse("minecraft:paper");
            stack=new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(Items.PAPER));
        }catch(RuntimeException e){return ItemStack.EMPTY;}
        icons.put(name,stack);return stack;
    }
    private ItemStack entryIcon(){
        var cached=icons.get("\u0000entry");if(cached!=null)return cached;
        ItemStack stack=ItemStack.EMPTY;
        try{
            var p=minecraft.player;
            if(p!=null&&held!=null)stack=p.getMainHandItem().copyWithCount(1);
            if(stack.isEmpty())stack=new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(entry.materialId())).orElse(Items.BOOK));
        }catch(RuntimeException e){return ItemStack.EMPTY;}
        icons.put("\u0000entry",stack);return stack;
    }
    private void icon(GuiGraphicsExtractor g,ItemStack stack,String fallback,int x,int y){
        if(stack.isEmpty()){round(g,x,y,16,16,ACCENT_SOFT);centered(g,fallback.isEmpty()?"?":fallback.substring(0,1),x+8,y+4,TEXT);}
        else g.fakeItem(stack,x,y);
    }

    // ---------------------------------------------------------------- layout

    @Override protected void init(){
        ww=Math.min(width-16,Math.min(600,Math.max(320,(int)(width*0.9))));
        wh=Math.min(height-16,Math.min(380,Math.max(200,(int)(height*0.88))));
        wx=(width-ww)/2;wy=(height-wh)/2;
    }
    private int bodyTop(){return wy+60;}
    private int totalY(){return wy+wh-26;}
    private int bodyBottom(){return totalY()-6;}

    // ---------------------------------------------------------------- drawing

    @Override public void extractBackground(GuiGraphicsExtractor g,int mouseX,int mouseY,float tick){g.fill(0,0,width,height,0x77050509);}

    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float tick){
        hits.clear();
        round(g,wx,wy,ww,wh,WINDOW);
        drawHeader(g,mx,my);
        drawSourceLine(g,mx,my);

        int top=bodyTop(),bottom=bodyBottom(),bx=wx+10,bw=ww-20;
        scroll=Math.max(0,Math.min(Math.max(0,contentH-(bottom-top)),scroll));
        g.enableScissor(wx,top,wx+ww,bottom);
        int y=top-(int)Math.round(scroll),start=y;
        boolean inBody=inside(mx,my,wx,top,ww,bottom-top);

        if(!showSharp&&!showUnb&&!showUp){
            centered(g,"No upgrade costs are listed for this item.",wx+ww/2,y+20,FAINT);y+=40;
        }else{
            if(showSharp||showUnb||tiered){
                text(g,"NOW",bx+106,y,FAINT);text(g,"TARGET",bx+172,y,FAINT);y+=11;
            }
            if(showSharp){y+=levelRow(g,bx,y,bw,"Sharpness",useSharp,()->useSharp=!useSharp,sharpFrom,entry.baseSharpness(),sharpTo,
                    v->editStart(()->sharpFrom=v),v->{sharpTo=v;clampAll();},quick(sharpFrom,sharpTo,new int[]{20},Math.max(SHARP_MAX,sharpFrom)),sharpPlan(),mx,my,inBody)+3;}
            if(showUnb){y+=levelRow(g,bx,y,bw,"Unbreaking",useUnb,()->useUnb=!useUnb,unbFrom,entry.baseUnbreaking(),unbTo,
                    v->editStart(()->unbFrom=v),v->{unbTo=v;clampAll();},quick(unbFrom,unbTo,new int[]{10},Math.max(UNB_MAX,unbFrom)),unbPlan(),mx,my,inBody)+3;}
            if(showUp){
                if(tiered){y+=levelRow(g,bx,y,bw,"Tier",useUp,()->useUp=!useUp,upFrom,0,upTo,
                        v->editStart(()->upFrom=v),v->{upTo=v;clampAll();},quick(upFrom,upTo,new int[0],tierCount()),upPlan(),mx,my,inBody)+3;}
                else y=upgradeBlock(g,bx,y,bw,mx,my,inBody)+3;
            }
            y=grandTotal(g,bx,y+3,bw);
        }
        contentH=y-start+4;
        g.disableScissor();
        double max=Math.max(0,contentH-(bottom-top));
        if(max>0){
            int vh=bottom-top,thumb=Math.max(18,(int)(vh*vh/(double)(vh+max))),ty=top+(int)((vh-thumb)*scroll/max);
            g.fill(wx+ww-5,top,wx+ww-3,bottom,0x22FFFFFF);g.fill(wx+ww-5,ty,wx+ww-3,ty+thumb,0x88FFFFFF);
        }
        drawTotalBar(g);
        super.extractRenderState(g,mx,my,tick);
    }

    private void drawHeader(GuiGraphicsExtractor g,int mx,int my){
        boolean backHover=inside(mx,my,wx+10,wy+12,16,16);
        round(g,wx+10,wy+12,16,16,backHover?ROW_HOVER:ROW);
        centered(g,"‹",wx+18,wy+16,TEXT);
        hit(wx+10,wy+12,16,16,this::onClose);
        round(g,wx+32,wy+10,20,20,0x50000000);
        icon(g,entryIcon(),entry.name(),wx+34,wy+12);
        // Source tabs on the right; the name gets whatever room is left.
        int segW=4;for(Source s:Source.values())segW+=font.width(s.label)+12+2;
        int sx=wx+ww-10-segW;
        g.text(font,Component.literal(fit("Max out "+entry.name(),sx-wx-70)).withStyle(s->s.withBold(true)),wx+58,wy+11,0xFFFFFFFF,false);
        text(g,fit(entry.type(),sx-wx-70),wx+58,wy+22,FAINT);
        round(g,sx,wy+12,segW,16,0x66000000);
        int ox=sx+2;
        for(Source s:Source.values()){
            int ow=font.width(s.label)+12;boolean on=source==s,disabled=s==Source.HELD&&held==null;
            boolean hover=!disabled&&inside(mx,my,ox,wy+13,ow,14);
            if(on)round(g,ox,wy+13,ow,14,ACCENT);else if(hover)round(g,ox,wy+13,ow,14,ROW_HOVER);
            centered(g,s.label,ox+ow/2,wy+16,on?0xFFFFFFFF:disabled?0xFF4F5A54:MUTED);
            if(!disabled)hit(ox,wy+13,ow,14,()->{switch(s){case HELD->applyHeld();case BASE->applyBase();case CUSTOM->source=Source.CUSTOM;}});
            ox+=ow+2;
        }
    }

    private String describe(int sharp,int unb,int up){
        List<String> parts=new ArrayList<>();
        if(showSharp)parts.add("Sharpness "+sharp);
        if(showUnb)parts.add("Unbreaking "+unb);
        if(showUp)parts.add(tiered?(up<=0?"no tier":"Tier "+up):(up<0?"no upgrade":entry.upgrades().get(up).name()));
        return String.join(" · ",parts);
    }
    private void drawSourceLine(GuiGraphicsExtractor g,int mx,int my){
        int y=wy+38,x=wx+10,w=ww-20;
        round(g,x,y,w,16,0x40000000);
        String badge;int badgeBg,badgeText;String info;
        switch(source){
            case HELD->{badge="READ FROM HAND";badgeBg=ACCENT_SOFT;badgeText=0xFFD8FFE8;info=describe(held.sharpness(),held.unbreaking(),tiered?held.upgradeIndex()+1:held.upgradeIndex());}
            case BASE->{badge="BASE ITEM";badgeBg=0x22FFFFFF;badgeText=MUTED;info=describe(entry.baseSharpness(),entry.baseUnbreaking(),baseUp());}
            default->{badge="CUSTOM START";badgeBg=GOLD_SOFT;badgeText=GOLD_TEXT;info="Base is "+describe(entry.baseSharpness(),entry.baseUnbreaking(),baseUp());}
        }
        int bwid=font.width(badge)+8;
        round(g,x+4,y+3,bwid,10,badgeBg);
        text(g,badge,x+8,y+4,badgeText);
        int right=x+w-6;
        if(source==Source.CUSTOM){
            String reset="Reset";int rw=font.width(reset);
            boolean hover=inside(mx,my,right-rw,y+2,rw,12);
            text(g,reset,right-rw,y+4,hover?ACCENT_HOVER:ACCENT);
            g.fill(right-rw,y+13,right,y+14,hover?ACCENT_HOVER:ACCENT);
            hit(right-rw-2,y,rw+4,16,()->{if(held!=null)applyHeld();else applyBase();});
            right-=rw+8;
        }
        text(g,fit(info,right-(x+bwid+12)),x+bwid+12,y+4,MUTED);
    }

    /** Quick target chips: +N (5 for levels, 1 for tiers), tier marks above the start, and MAX. */
    /** {@code step} chips (+5 / +1) add to the target, so they are never shown as the selected one. */
    private record Chip(String label,int value,boolean step){}
    private static List<Chip> quick(int from,int to,int[] marks,int max){
        List<Chip> chips=new ArrayList<>();
        int step=max<=10?1:5;
        chips.add(new Chip("+"+step,Math.min(max,to+step),true));
        for(int m:marks)if(m>from&&m<max)chips.add(new Chip(Integer.toString(m),m,false));
        chips.add(new Chip("MAX",max,false));
        return chips;
    }

    /** Draws one level row and returns its height: the cost moves to a second line when it doesn't fit beside the controls. */
    private int levelRow(GuiGraphicsExtractor g,int x,int y,int w,String name,boolean on,Runnable toggle,
                          int from,int base,int to,java.util.function.IntConsumer setFrom,java.util.function.IntConsumer setTo,
                          List<Chip> chips,UpgradeCosts.Plan plan,int mx,int my,boolean inBody){
        int chipsEnd=x+166+56;for(Chip c:chips)chipsEnd+=font.width(c.label())+8+3;
        String cost=costText(plan);int room=x+w-8-(chipsEnd+5);
        boolean twoLines=font.width(cost)>room;
        int h=twoLines?ROW_H+10:ROW_H;
        round(g,x,y,w,h,on?0x1C2FBF71:ROW);
        checkbox(g,x+8,y+5,on);
        text(g,name,x+24,y+7,on?TEXT:FAINT);
        hitBody(x,y,92,h,toggle);
        // NOW stepper (grey); gold outline when a custom start differs from the base item.
        int sx=x+100;
        stepButton(g,sx,y+4,"-",mx,my,()->setFrom.accept(from-1),inBody);
        valueBox(g,sx+14,y+4,Integer.toString(from),false,source==Source.CUSTOM&&from!=base);
        stepButton(g,sx+37,y+4,"+",mx,my,()->setFrom.accept(from+1),inBody);
        text(g,"→",sx+54,y+7,FAINT);
        int tx=x+166;
        stepButton(g,tx,y+4,"-",mx,my,()->setTo.accept(to-1),inBody);
        valueBox(g,tx+14,y+4,Integer.toString(to),true,false);
        stepButton(g,tx+37,y+4,"+",mx,my,()->setTo.accept(to+1),inBody);
        int cx=tx+56;
        for(Chip c:chips){
            int cw=font.width(c.label())+8;boolean sel=!c.step()&&c.value()==to,dead=c.step()&&c.value()==to,hover=!dead&&inside(mx,my,cx,y+5,cw,12);
            round(g,cx,y+5,cw,12,sel?ACCENT:hover?0x33FFFFFF:0x18FFFFFF);
            text(g,c.label(),cx+4,y+7,sel?0xFFFFFFFF:dead?0xFF4F5A54:MUTED);
            int v=c.value();hitBody(cx,y+5,cw,12,()->setTo.accept(v));
            cx+=cw+3;
        }
        int color=on?(plan.complete()?MUTED:GOLD_TEXT):FAINT;
        if(twoLines){String c2=fit(cost,w-32);text(g,c2,x+24,y+ROW_H-3,color);}
        else text(g,cost,x+w-8-font.width(cost),y+7,color);
        return h;
    }

    private int upgradeBlock(GuiGraphicsExtractor g,int x,int y,int w,int mx,int my,boolean inBody){
        var ups=entry.upgrades();
        int n=ups.size(),h=22+n*OPTION_H+(n-1)*OR_H+6;
        round(g,x,y,w,h,useUp?0x1C2FBF71:ROW);
        checkbox(g,x+8,y+5,useUp);
        text(g,"Upgrade",x+24,y+7,useUp?TEXT:FAINT);
        hitBody(x,y,92,20,()->useUp=!useUp);
        if(source==Source.HELD){
            text(g,n>1?"pick the one you want":"",x+100,y+7,FAINT);
        }else{
            // "Has:" picker for the upgrade the item already has: click the left half for previous, right for next.
            text(g,"Has:",x+100,y+7,FAINT);
            int px=x+100+font.width("Has:")+6,pw=Math.min(w-(px-x)-10,170);
            String cur=upFrom<0?"None":ups.get(upFrom).name();
            boolean lh=inside(mx,my,px,y+4,pw/2,14),rh=inside(mx,my,px+pw/2,y+4,pw-pw/2,14);
            round(g,px,y+4,pw,14,0x66000000);
            text(g,"‹",px+4,y+7,lh?TEXT:FAINT);text(g,"›",px+pw-8,y+7,rh?TEXT:FAINT);
            centered(g,fit(cur,pw-24),px+pw/2,y+7,upFrom!=-1?GOLD_TEXT:TEXT);
            hitBody(px,y+4,pw/2,14,()->editStart(()->upFrom=upFrom<=-1?n-1:upFrom-1));
            hitBody(px+pw/2,y+4,pw-pw/2,14,()->editStart(()->upFrom=upFrom>=n-1?-1:upFrom+1));
        }
        int oy=y+22;
        for(int i=0;i<n;i++){
            if(i>0){
                int ly=oy+OR_H/2;String or="or";int ow=font.width(or);
                g.fill(x+12,ly,x+w/2-ow/2-6,ly+1,0x1AFFFFFF);g.fill(x+w/2+ow/2+6,ly,x+w-12,ly+1,0x1AFFFFFF);
                text(g,or,x+w/2-ow/2,ly-4,FAINT);
                oy+=OR_H;
            }
            var u=ups.get(i);boolean sel=i==upTo,has=i==upFrom;
            boolean hover=inside(mx,my,x+8,oy,w-16,OPTION_H-2);
            int ox=x+8,ow=w-16;
            round(g,ox,oy,ow,OPTION_H-2,sel?0x302FBF71:hover?0x22FFFFFF:0x30000000);
            if(sel)g.outline(ox,oy,ow,OPTION_H-2,useUp?ACCENT:0x882FBF71);
            radio(g,ox+6,oy+3,sel);
            String cost=has?"nothing to pay":u.costText();
            int cw=Math.min(ow/2,font.width(cost));
            String costFit=fit(cost,cw);
            text(g,costFit,ox+ow-6-font.width(costFit),oy+4,MUTED);
            int nx=ox+20,avail=ox+ow-6-cw-8-nx;
            String badge=has?"YOU HAVE THIS":sel&&upFrom>=0?"REPLACES YOURS":"";
            int badgeW=badge.isEmpty()?0:font.width(badge)+6;
            String nm=fit(u.name(),Math.max(10,avail-(badgeW>0?badgeW+6:0)));
            g.text(font,Component.literal(nm).withStyle(s->s.withBold(true)),nx,oy+4,useUp?TEXT:FAINT,false);
            if(badgeW>0&&avail-badgeW-6>font.width(nm)){
                int bx=nx+font.width(Component.literal(nm).withStyle(s->s.withBold(true)))+6;
                round(g,bx,oy+3,badgeW,10,has?ACCENT_SOFT:0x22FFFFFF);
                text(g,badge,bx+3,oy+4,has?0xFFD8FFE8:MUTED);
            }
            int idx=i;hitBody(ox,oy,ow,OPTION_H-2,()->upTo=idx);
            oy+=OPTION_H;
        }
        return y+h;
    }

    private int grandTotal(GuiGraphicsExtractor g,int x,int y,int w){
        g.text(font,Component.literal("GRAND TOTAL").withStyle(s->s.withBold(true)),x+2,y,ACCENT,false);
        y+=12;
        var plans=tickedPlans();
        Map<String,Long> total=new LinkedHashMap<>();boolean complete=true;
        for(var p:plans){complete&=p.complete();p.materials().forEach((k,v)->total.merge(k,v,Long::sum));}
        if(total.isEmpty()){
            text(g,plans.isEmpty()?"Tick a row to add it to the total.":complete?"Nothing to pay.":"No published cost for the ticked rows.",x+2,y+2,FAINT);
            y+=14;
        }else{
            int cols=Math.max(1,Math.min(4,w/150)),cw=(w-(cols-1)*6)/cols,i=0;
            for(var e:total.entrySet()){
                int cx=x+(i%cols)*(cw+6),cy=y+(i/cols)*24;
                round(g,cx,cy,cw,20,ROW);
                icon(g,materialIcon(e.getKey()),e.getKey(),cx+3,cy+2);
                String amount=String.format(Locale.ROOT,"%,d",e.getValue());
                int aw=font.width(Component.literal(amount).withStyle(s->s.withBold(true)));
                text(g,fit(e.getKey(),cw-30-aw),cx+23,cy+6,TEXT);
                g.text(font,Component.literal(amount).withStyle(s->s.withBold(true)),cx+cw-6-aw,cy+6,0xFFFFFFFF,false);
                i++;
            }
            y+=((total.size()+cols-1)/cols)*24;
        }
        if(!complete){text(g,fit("Some levels have no published cost, so this is only part of the total.",w-4),x+2,y,GOLD_TEXT);y+=12;}
        if(showUp&&!tiered&&useUp&&upFrom>=0&&upTo!=upFrom){text(g,fit("Upgrades show the full recipe. Removing the old upgrade doesn't refund anything.",w-4),x+2,y,FAINT);y+=12;}
        return y;
    }

    private void drawTotalBar(GuiGraphicsExtractor g){
        int x=wx+10,y=totalY(),w=ww-20;
        Map<String,Long> total=new LinkedHashMap<>();
        for(var p:tickedPlans())p.materials().forEach((k,v)->total.merge(k,v,Long::sum));
        String eq=UpgradeCosts.eggEquivalent(total,NewwindUtilsConfigManager.get()).replaceFirst("^Currency equivalent: ","");
        if(eq.isEmpty()){
            round(g,x,y,w,18,ROW);
            text(g,"No Ember or Dragon Eggs needed",x+8,y+5,FAINT);
            return;
        }
        round(g,x,y,w,18,ACCENT_SOFT);g.outline(x,y,w,18,ACCENT);
        text(g,"Ember + eggs in currency",x+8,y+5,TEXT);
        var value=Component.literal(eq).withStyle(s->s.withBold(true));
        g.text(font,value,x+w-8-font.width(value),y+5,0xFFFFFFFF,false);
    }

    // ---------------------------------------------------------------- small controls

    private void checkbox(GuiGraphicsExtractor g,int x,int y,boolean on){
        if(on){round(g,x,y,11,11,ACCENT);int c=0xFFFFFFFF;g.fill(x+2,y+5,x+4,y+7,c);g.fill(x+4,y+7,x+5,y+9,c);g.fill(x+5,y+6,x+6,y+8,c);g.fill(x+6,y+4,x+7,y+7,c);g.fill(x+7,y+3,x+8,y+5,c);g.fill(x+8,y+2,x+9,y+4,c);}
        else{g.outline(x,y,11,11,MUTED);}
    }
    private void radio(GuiGraphicsExtractor g,int x,int y,boolean on){
        round(g,x,y,10,10,on?ACCENT:MUTED);
        round(g,x+1,y+1,8,8,on?0xFFFFFFFF:0xFF1A221D);
        if(on)round(g,x+3,y+3,4,4,ACCENT);
    }
    private void stepButton(GuiGraphicsExtractor g,int x,int y,String label,int mx,int my,Runnable action,boolean inBody){
        boolean hover=inBody&&inside(mx,my,x,y,13,14);
        round(g,x,y,13,14,hover?0x33FFFFFF:0x18FFFFFF);
        centered(g,label,x+7,y+3,hover?0xFFFFFFFF:MUTED);
        hitBody(x,y,13,14,action);
    }
    private void valueBox(GuiGraphicsExtractor g,int x,int y,String value,boolean target,boolean edited){
        round(g,x,y,22,14,target?ACCENT:0x30FFFFFF);
        if(edited)g.outline(x,y,22,14,BADGE);
        var v=Component.literal(value).withStyle(s->s.withBold(target));
        g.text(font,v,x+11-font.width(v)/2,y+3,target?0xFFFFFFFF:0xFFDFE8E2,false);
    }

    private void hit(int x,int y,int w,int h,Runnable action){hits.add(new Hit(x,y,w,h,action));}
    /** Body controls only count where the scrolled body is visible. */
    private void hitBody(int x,int y,int w,int h,Runnable action){
        int top=bodyTop(),bottom=bodyBottom();
        int y0=Math.max(y,top),y1=Math.min(y+h,bottom);
        if(y1>y0)hits.add(new Hit(x,y0,w,y1-y0,action));
    }

    // ---------------------------------------------------------------- input

    @Override public boolean mouseClicked(MouseButtonEvent event,boolean doubleClick){
        if(event.button()==InputConstants.MOUSE_BUTTON_LEFT){
            double x=event.x(),y=event.y();
            for(int i=hits.size()-1;i>=0;i--){
                var h=hits.get(i);
                if(inside(x,y,h.x(),h.y(),h.w(),h.h())){h.action().run();return true;}
            }
        }
        return super.mouseClicked(event,doubleClick);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(vertical!=0){scroll-=vertical*20;return true;}
        return super.mouseScrolled(x,y,horizontal,vertical);
    }
    @Override public void onClose(){minecraft.gui.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
