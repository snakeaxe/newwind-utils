package newwindutils.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.net.URI;
import java.util.*;
import java.util.stream.Collectors;

import static newwindutils.client.LunarUi.*;

/**
 * Lunar-style wiki: categories in the sidebar, one scrolling item list, and the selected item's details on the right.
 * Items are drawn as real item stacks, so they use whatever resource pack the player has on; an item the player
 * carries is drawn from their own copy.
 */
public class ItemBrowserScreen extends Screen {
    private static final int ROW_H=24,CAT_H=14,ICON_BOX=36;
    private static final String ALL="All";

    private final Screen parent;
    private final ItemCatalog.Entry dropKey;
    private String query="",category=ALL,notice="";
    private ItemCatalog.Entry selected;
    private List<ItemCatalog.Entry> matches=List.of();
    private final Map<String,ItemStack> icons=new HashMap<>();
    private final Map<String,Long> counts=new HashMap<>();
    private List<String> categories=List.of();
    private EditBox search;
    private double listScroll,catScroll,detailScroll;
    private int detailContentH;
    /** Wide windows show list and details side by side; narrow ones show one at a time ({@code stacked} = details). */
    private boolean split,stacked;
    // Window, sidebar, list column and detail pane.
    private int wx,wy,ww,wh,sideW,lx,lw,dx,dw;

    public ItemBrowserScreen(Screen parent){this(parent,null);}
    public static void openKeys(Screen parent){var s=new ItemBrowserScreen(parent);s.category="Keys";net.minecraft.client.Minecraft.getInstance().gui.setScreen(s);}
    public static void openDrops(Screen parent,ItemCatalog.Entry key){net.minecraft.client.Minecraft.getInstance().gui.setScreen(new ItemBrowserScreen(parent,key));}
    private ItemBrowserScreen(Screen parent,ItemCatalog.Entry key){
        super(Component.literal(key==null?"Newwind wiki":"Drops: "+key.name()));
        this.parent=parent;dropKey=key;
    }

    /** Category names, sorted, with "All" first. */
    static List<String> categories(){
        List<String> result=new ArrayList<>();result.add(ALL);
        ItemCatalog.all().stream().map(ItemCatalog.Entry::category).distinct().sorted().forEach(result::add);
        return List.copyOf(result);
    }

    @Override protected void init(){
        ww=Math.min(width-16,Math.min(620,Math.max(320,(int)(width*0.9))));
        wh=Math.min(height-16,Math.min(370,Math.max(200,(int)(height*0.86))));
        wx=(width-ww)/2;wy=(height-wh)/2;
        sideW=Math.max(90,Math.min(124,ww/5));
        int contentX=wx+sideW+10,contentW=wx+ww-10-contentX;
        split=contentW>=380;if(split)stacked=false;
        if(split){dw=Math.max(180,(int)(contentW*0.46));lx=contentX;lw=contentW-dw-8;dx=lx+lw+8;}
        else{lx=contentX;lw=contentW;dx=contentX;dw=contentW;}
        categories=categories();
        counts.clear();
        for(var e:baseItems())counts.merge(e.category(),1L,Long::sum);
        counts.put(ALL,(long)baseItems().size());
        int heldW=font.width("Held item")+12;
        search=new EditBox(font,lx+7,wy+14,lw-heldW-16,10,Component.literal("Search items"));
        search.setBordered(false);search.setMaxLength(100);
        search.setHint(Component.literal("Name, effect or upgrade..."));
        search.setValue(query);
        search.setResponder(v->{query=v;listScroll=0;refresh();});
        addRenderableWidget(search);
        refresh();
    }

    /** The items this screen can ever show: everything, or only a key's drops. */
    private List<ItemCatalog.Entry> baseItems(){
        if(dropKey==null)return ItemCatalog.all();
        return KeyDrops.items(dropKey.id());
    }
    private void refresh(){
        Set<String> allowed=dropKey==null?null:baseItems().stream().map(ItemCatalog.Entry::id).collect(Collectors.toSet());
        matches=ItemCatalog.search(query,category).stream().filter(e->allowed==null||allowed.contains(e.id())).toList();
        if(selected==null&&!matches.isEmpty()&&split)select(matches.get(0));
    }
    private void select(ItemCatalog.Entry e){selected=e;detailScroll=0;notice="";}

    // ---------------------------------------------------------------- icons

    /** The player's own copy when they carry it (exact model, trim and enchantments), else the base item. Empty before registries bind. */
    private ItemStack icon(ItemCatalog.Entry entry){
        var cached=icons.get(entry.id());if(cached!=null)return cached;
        ItemStack stack=ItemStack.EMPTY;
        try{
            if(minecraft.player!=null){
                var inv=minecraft.player.getInventory();
                for(int i=0;i<inv.getContainerSize();i++){
                    var s=inv.getItem(i);var match=ItemCatalog.find(s);
                    if(match!=null&&match.id().equals(entry.id())){stack=s.copyWithCount(1);break;}
                }
            }
            if(stack.isEmpty())stack=new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(entry.materialId())).orElse(Items.BOOK));
        }catch(RuntimeException e){return ItemStack.EMPTY;}
        icons.put(entry.id(),stack);
        return stack;
    }
    private void drawIcon(GuiGraphicsExtractor g,ItemCatalog.Entry e,int x,int y,float scale){
        var stack=icon(e);
        if(stack.isEmpty()){int s=Math.round(16*scale);round(g,x,y,s,s,ACCENT_SOFT);centered(g,e.name().substring(0,1),x+s/2,y+s/2-4,TEXT);return;}
        if(scale==1){g.fakeItem(stack,x,y);return;}
        var pose=g.pose();pose.pushMatrix();pose.translate(x,y);pose.scale(scale,scale);g.fakeItem(stack,0,0);pose.popMatrix();
    }

    // ---------------------------------------------------------------- layout helpers

    private int catTop(){return wy+40+(dropKey!=null?18:0);}
    private int catBottom(){return wy+wh-10;}
    private double maxCatScroll(){return Math.max(0,categories.size()*CAT_H-(catBottom()-catTop()));}
    private int listTop(){return wy+32;}
    private int listBottom(){return wy+wh-22;}
    private double maxListScroll(){return Math.max(0,matches.size()*ROW_H-(listBottom()-listTop()));}
    private int detailTop(){return stacked?wy+30:wy+10;}
    private boolean listVisible(){return split||!stacked;}
    private boolean detailVisible(){return split||stacked;}
    private int detailButtonsY(){return wy+wh-28;}
    private int detailBottom(){return detailButtonsY()-(selected!=null&&KeyDrops.isKey(selected)?24:6);}
    private int heldX(){return lx+lw-font.width("Held item")-12;}

    private static int categoryColor(String category){
        return switch(category){
            case "Legendaries","Legendary Components"->0x55E0A33C;
            case "Mythicals"->0x55B5434A;
            case "Gods","Demigods"->ACCENT_SOFT;
            default->0x22FFFFFF;
        };
    }
    private static int categoryText(String category){
        return switch(category){
            case "Legendaries","Legendary Components"->0xFFFFD88A;
            case "Mythicals"->0xFFFFB3B8;
            case "Gods","Demigods"->0xFFD8FFE8;
            default->MUTED;
        };
    }

    // ---------------------------------------------------------------- drawing

    @Override public void extractBackground(GuiGraphicsExtractor g,int mouseX,int mouseY,float tick){g.fill(0,0,width,height,0x77050509);}

    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float tick){
        round(g,wx,wy,ww,wh,WINDOW);
        drawSidebar(g,mouseX,mouseY);
        search.setVisible(listVisible());
        if(listVisible())drawList(g,mouseX,mouseY);
        if(stacked){
            boolean hover=inside(mouseX,mouseY,lx,wy+10,70,16);
            round(g,lx,wy+10,70,16,hover?ROW_HOVER:ROW);
            text(g,"‹ Back",lx+8,wy+14,TEXT);
        }
        if(detailVisible())drawDetail(g,mouseX,mouseY);
        super.extractRenderState(g,mouseX,mouseY,tick);
        if(detailVisible()&&selected!=null&&!icon(selected).isEmpty()&&inside(mouseX,mouseY,dx+8,detailTop()+8-(int)detailScroll,ICON_BOX,ICON_BOX)
                &&inside(mouseX,mouseY,dx,detailTop(),dw,detailBottom()-detailTop()))
            g.setTooltipForNextFrame(font,icon(selected),mouseX,mouseY);
    }

    private void drawSidebar(GuiGraphicsExtractor g,int mouseX,int mouseY){
        round(g,wx,wy,sideW,wh,SIDEBAR);
        g.text(font,Component.literal("NEWWIND").withStyle(s->s.withBold(true)),wx+12,wy+12,TEXT,false);
        g.text(font,Component.literal("WIKI").withStyle(s->s.withBold(true)),wx+12,wy+22,ACCENT,false);
        if(dropKey!=null){
            int by=wy+38;boolean hover=inside(mouseX,mouseY,wx+6,by,sideW-12,14);
            round(g,wx+6,by,sideW-12,14,hover?ROW_HOVER:ROW);
            text(g,fit("‹ Back to "+dropKey.name(),sideW-24),wx+12,by+3,TEXT);
        }
        int top=catTop(),bottom=catBottom();
        catScroll=Math.max(0,Math.min(maxCatScroll(),catScroll));
        g.enableScissor(wx,top,wx+sideW,bottom);
        int y=top-(int)Math.round(catScroll);
        for(String cat:categories){
            long count=counts.getOrDefault(cat,0L);
            boolean sel=cat.equals(category),hover=inside(mouseX,mouseY,wx+6,y,sideW-12,CAT_H-1)&&inside(mouseX,mouseY,wx,top,sideW,bottom-top);
            if(sel)round(g,wx+6,y,sideW-12,CAT_H-1,ACCENT_SOFT);else if(hover)round(g,wx+6,y,sideW-12,CAT_H-1,ROW);
            String n=Long.toString(count);
            int color=count==0?FAINT:sel?0xFFFFFFFF:hover?TEXT:MUTED;
            text(g,fit(cat.equals(ALL)?"All items":cat,sideW-30-font.width(n)),wx+12,y+3,color);
            text(g,n,wx+sideW-12-font.width(n),y+3,sel?0xFFD8FFE8:FAINT);
            y+=CAT_H;
        }
        g.disableScissor();
        scrollbar(g,wx+sideW-4,top,bottom,catScroll,maxCatScroll());
    }

    private void drawList(GuiGraphicsExtractor g,int mouseX,int mouseY){
        round(g,lx,wy+10,lw,16,search.isFocused()?ROW_HOVER:ROW);
        int hx=heldX(),hw=lx+lw-2-hx;boolean heldHover=inside(mouseX,mouseY,hx,wy+12,hw,12);
        round(g,hx,wy+12,hw,12,heldHover?ACCENT_HOVER:ACCENT_SOFT);
        centered(g,"Held item",hx+hw/2,wy+14,0xFFFFFFFF);

        int top=listTop(),bottom=listBottom();
        listScroll=Math.max(0,Math.min(maxListScroll(),listScroll));
        g.enableScissor(lx,top,lx+lw,bottom);
        int y=top-(int)Math.round(listScroll);
        boolean inView=inside(mouseX,mouseY,lx,top,lw,bottom-top);
        for(var e:matches){
            if(y+ROW_H>=top&&y<=bottom)drawRow(g,e,y,inView&&inside(mouseX,mouseY,lx,y,lw-6,ROW_H-2));
            y+=ROW_H;
        }
        g.disableScissor();
        if(matches.isEmpty())centered(g,query.isBlank()?"Nothing here yet":"No items match \""+fit(query,lw-90)+"\"",lx+lw/2,top+30,FAINT);
        scrollbar(g,lx+lw-3,top,bottom,listScroll,maxListScroll());

        String status=!ItemCatalog.error.isEmpty()?"Catalog error: "+ItemCatalog.error
                :!notice.isEmpty()?notice
                :dropKey!=null?(baseItems().isEmpty()?"No drops documented in this wiki snapshot":matches.size()+" listed drops · odds not published")
                :matches.size()+" items"+(category.equals(ALL)?"":" · "+category);
        text(g,fit(status,lw-4),lx+2,wy+wh-16,notice.isEmpty()?FAINT:0xFFFFD88A);
    }
    private void drawRow(GuiGraphicsExtractor g,ItemCatalog.Entry e,int y,boolean hover){
        int w=lw-6;boolean sel=e==selected;
        round(g,lx,y,w,ROW_H-2,sel?ACCENT_SOFT:hover?ROW_HOVER:ROW);
        if(sel)g.outline(lx,y,w,ROW_H-2,ACCENT);
        round(g,lx+3,y+2,18,18,0x40000000);
        drawIcon(g,e,lx+4,y+3,1);
        String chip=e.material();int chipW=Math.min(w/3,font.width(chip)+8);
        int textW=w-30-chipW-6;
        text(g,fit(e.name(),textW),lx+26,y+3,TEXT);
        int up=ItemCatalog.firstMatchingUpgrade(e,query);
        String sub=up>=0&&!query.isBlank()?"via upgrade: "+e.upgrades().get(up).name():!e.effects().isEmpty()?e.effects().get(0):e.type();
        text(g,fit(sub,textW),lx+26,y+13,up>=0&&!query.isBlank()?ACCENT_HOVER:MUTED);
        int cx=lx+w-4-chipW;
        round(g,cx,y+6,chipW,10,0x22FFFFFF);
        text(g,fit(chip,chipW-6),cx+4,y+7,MUTED);
    }

    private void drawDetail(GuiGraphicsExtractor g,int mouseX,int mouseY){
        if(split)g.fill(dx-5,wy+10,dx-4,wy+wh-10,0x14FFFFFF);
        if(selected==null){centered(g,"Pick an item to see its details",dx+dw/2,wy+wh/2-4,FAINT);return;}
        var e=selected;int top=detailTop(),bottom=detailBottom();
        detailScroll=Math.max(0,Math.min(Math.max(0,detailContentH-(bottom-top)),detailScroll));
        g.enableScissor(dx,top,dx+dw,bottom);
        int x=dx+8,w=dw-16,y=top+8-(int)Math.round(detailScroll),start=y;

        round(g,x,y,ICON_BOX,ICON_BOX,0x50000000);
        drawIcon(g,e,x+2,y+2,2);
        int tx=x+ICON_BOX+8,tw=w-ICON_BOX-8;
        g.text(font,Component.literal(fit(e.name(),tw)).withStyle(s->s.withBold(true)),tx,y+4,0xFFFFFFFF,false);
        String type=fit(e.type(),tw-6);int typeW=font.width(type)+8;
        round(g,tx,y+16,typeW,11,categoryColor(e.category()));
        text(g,type,tx+4,y+18,categoryText(e.category()));
        text(g,fit(e.material(),tw),tx,y+30,FAINT);
        y+=ICON_BOX+8;

        if(e.baseSharpness()>0||e.baseUnbreaking()>0){
            int half=(w-4)/2;
            stat(g,x,y,half,"Sharpness",e.baseSharpness());
            stat(g,x+half+4,y,w-half-4,"Unbreaking",e.baseUnbreaking());
            y+=30;
        }
        if(!e.summary().isBlank())y=wrap(g,e.summary(),x,y,w,MUTED)+4;
        for(String effect:e.effects())y=wrap(g,"• "+effect,x,y,w,TEXT)+1;
        if(!e.effects().isEmpty())y+=4;

        if(!e.upgrades().isEmpty()){
            heading(g,"UPGRADES",x,y);y+=13;
            int match=ItemCatalog.firstMatchingUpgrade(e,query);
            for(int i=0;i<e.upgrades().size();i++){
                var u=e.upgrades().get(i);
                List<FormattedCharSequence> cost=font.split(Component.literal(u.costText()+(u.details().isBlank()?"":" · "+u.details())),w-12);
                int h=14+cost.size()*10;
                round(g,x,y,w,h,i==match&&!query.isBlank()?ACCENT_FAINT:ROW);
                if(i==match&&!query.isBlank())g.fill(x,y,x+2,y+h,ACCENT);
                text(g,fit(u.name(),w-12),x+6,y+3,TEXT);
                for(int l=0;l<cost.size();l++)g.text(font,cost.get(l),x+6,y+13+l*10,MUTED,false);
                y+=h+3;
            }
            y+=3;
        }
        if(e.baseSharpness()>0||e.baseUnbreaking()>0){
            heading(g,"COST TO MAX",x,y);y+=13;
            if(e.baseSharpness()>0)y=wrap(g,"Sharpness "+e.baseSharpness()+" → 30: "+quote(UpgradeCosts.Operation.SHARPEN,e.baseSharpness(),30),x,y,w,MUTED)+3;
            y=wrap(g,"Unbreaking "+e.baseUnbreaking()+" → 20: "+quote(UpgradeCosts.Operation.REINFORCE,e.baseUnbreaking(),20),x,y,w,MUTED)+3;
        }
        detailContentH=y-start+8;
        g.disableScissor();
        scrollbar(g,dx+dw-3,top,bottom,detailScroll,Math.max(0,detailContentH-(bottom-top)));

        if(KeyDrops.isKey(e)){
            int ky=detailButtonsY()-20;
            detailButton(g,dx+8,ky,dw-16,"View all drops ("+KeyDrops.items(e.id()).size()+")",true,mouseX,mouseY);
        }
        int by=detailButtonsY(),bw=(dw-16-4)/2;
        detailButton(g,dx+8,by,bw,"Costs",true,mouseX,mouseY);
        detailButton(g,dx+12+bw,by,dw-16-4-bw,"Wiki ↗",false,mouseX,mouseY);
    }
    private void stat(GuiGraphicsExtractor g,int x,int y,int w,String label,int value){
        round(g,x,y,w,26,ROW);
        text(g,label,x+6,y+3,FAINT);
        g.text(font,Component.literal(Integer.toString(value)).withStyle(s->s.withBold(true)),x+6,y+14,TEXT,false);
    }
    private void heading(GuiGraphicsExtractor g,String s,int x,int y){g.text(font,Component.literal(s).withStyle(st->st.withBold(true)),x,y,ACCENT,false);}
    private int wrap(GuiGraphicsExtractor g,String s,int x,int y,int w,int color){
        for(var line:font.split(Component.literal(s),Math.max(1,w))){g.text(font,line,x,y,color,false);y+=10;}
        return y;
    }
    private void detailButton(GuiGraphicsExtractor g,int x,int y,int w,String label,boolean primary,int mouseX,int mouseY){
        boolean hover=inside(mouseX,mouseY,x,y,w,18);
        round(g,x,y,w,18,primary?(hover?ACCENT_HOVER:ACCENT):(hover?0x33FFFFFF:0x1CFFFFFF));
        centered(g,fit(label,w-6),x+w/2,y+5,0xFFFFFFFF);
    }
    private static void scrollbar(GuiGraphicsExtractor g,int x,int top,int bottom,double scroll,double max){
        if(max<=0)return;
        int vh=bottom-top,thumb=Math.max(18,(int)(vh*vh/(double)(vh+max)));
        int ty=top+(int)((vh-thumb)*scroll/max);
        g.fill(x,top,x+2,bottom,0x22FFFFFF);g.fill(x,ty,x+2,ty+thumb,0x88FFFFFF);
    }
    private static String quote(UpgradeCosts.Operation op,int from,int to){
        if(from>=to)return "already maxed";
        var plan=UpgradeCosts.levels(op,from,to,NewwindUtilsConfigManager.get());
        if(!plan.complete())return "cost unavailable for some levels";
        return plan.materials().entrySet().stream().map(m->m.getValue()+"× "+m.getKey()).collect(Collectors.joining(" + "));
    }

    // ---------------------------------------------------------------- input

    @Override public boolean mouseClicked(MouseButtonEvent event,boolean doubleClick){
        double x=event.x(),y=event.y();
        if(event.button()!=0)return super.mouseClicked(event,doubleClick);
        if(super.mouseClicked(event,doubleClick))return true;
        setFocused(null);search.setFocused(false);
        if(stacked&&inside(x,y,lx,wy+10,70,16)){stacked=false;return true;}
        if(dropKey!=null&&inside(x,y,wx+6,wy+38,sideW-12,14)){minecraft.gui.setScreen(parent);return true;}
        if(inside(x,y,wx,catTop(),sideW,catBottom()-catTop())){
            int i=(int)((y-catTop()+catScroll)/CAT_H);
            if(i>=0&&i<categories.size()){category=categories.get(i);listScroll=0;selected=null;stacked=false;refresh();}
            return true;
        }
        if(stacked)return selected!=null&&clickDetail(x,y);
        if(inside(x,y,heldX(),wy+12,lx+lw-2-heldX(),12)){lookUpHeld();return true;}
        if(inside(x,y,lx,wy+10,lw,16)){setFocused(search);search.setFocused(true);return true;}
        if(inside(x,y,lx,listTop(),lw-6,listBottom()-listTop())){
            int i=(int)((y-listTop()+listScroll)/ROW_H);
            if(i>=0&&i<matches.size()){
                var e=matches.get(i);
                select(e);if(!split)stacked=true;
            }
            return true;
        }
        if(split&&selected!=null)return clickDetail(x,y);
        return false;
    }
    private boolean clickDetail(double x,double y){
        var e=selected;
        if(KeyDrops.isKey(e)&&inside(x,y,dx+8,detailButtonsY()-20,dw-16,18)){openDrops(this,e);return true;}
        int by=detailButtonsY(),bw=(dw-16-4)/2;
        if(!inside(x,y,dx+8,by,dw-16,18))return false;
        if(x<dx+8+bw)minecraft.gui.setScreen(new CostCalculatorScreen(this,e));
        else ConfirmLinkScreen.confirmLinkNow(this,URI.create(e.source()));
        return true;
    }
    private void lookUpHeld(){
        var entry=minecraft.player==null?null:ItemCatalog.find(minecraft.player.getMainHandItem());
        if(entry==null){notice="The item in your hand isn't in the wiki.";return;}
        query="";search.setValue("");category=ALL;refresh();
        int i=matches.indexOf(entry);
        select(entry);if(!split)stacked=true;
        if(i>=0)listScroll=Math.max(0,i*ROW_H-(listBottom()-listTop())/2.0);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(vertical==0)return super.mouseScrolled(x,y,horizontal,vertical);
        if(x<wx+sideW)catScroll-=vertical*CAT_H*2;
        else if(stacked||split&&x>=dx-4)detailScroll-=vertical*22;
        else listScroll-=vertical*ROW_H*1.5;
        return true;
    }
    @Override public void onClose(){if(stacked){stacked=false;return;}minecraft.gui.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
