package newwindutils.client;
import java.net.URI;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
public final class ItemDetailScreen extends MenuScreen {
    private final Screen parent;private final ItemCatalog.Entry entry;private ItemStack icon;private String notice="";private int x,y,w,h,page;private double scroll;private List<String> abilities=List.of();
    public ItemDetailScreen(Screen parent,ItemCatalog.Entry entry){super(Component.literal(entry.name()));this.parent=parent;this.entry=entry;}
    private Button button(String text,int bx,int by,int bw,Runnable action){return addRenderableWidget(MenuTheme.builder(Component.literal(text),b->action.run()).bounds(bx,by,bw,20).build());}
    @Override protected void init(){
        w=Math.min(560,width-20);h=Math.min(350,height-20);x=(width-w)/2;y=(height-h)/2;
        icon=new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(entry.materialId())).orElse(Items.BOOK));
        if(minecraft.player!=null)for(int i=0;i<minecraft.player.getInventory().getContainerSize();i++){var stack=minecraft.player.getInventory().getItem(i);var match=ItemCatalog.find(stack);if(match!=null&&match.id().equals(entry.id())){icon=stack.copyWithCount(1);break;}}
        abilities=new ArrayList<>();if(!entry.summary().isBlank())abilities.add(entry.summary());for(String effect:entry.effects())abilities.add("• "+effect);
        int footer=y+h-30,bw=(w-38)/4;
        button("Identify held",x+10,footer,bw,()->{if(minecraft.player!=null){notice=CatalogIdentity.register(minecraft.player.getMainHandItem(),entry,NewwindUtilsConfigManager.get());NewwindUtilsConfigManager.save();}});
        button("Costs",x+16+bw,footer,bw,()->minecraft.gui.setScreen(new CostCalculatorScreen(this,entry)));
        addRenderableWidget(MenuTheme.builder(Component.literal("Wiki"),ConfirmLinkScreen.confirmLink(this,URI.create(entry.source()))).bounds(x+22+2*bw,footer,bw,20).build());
        button("Back",x+28+3*bw,footer,bw,this::onClose);
        int count=Math.max(1,(entry.upgrades().size()+1)/2);
        button("<",x+12,y+h-57,24,()->page=Math.floorMod(page-1,count));
        button(">",x+w/2-36,y+h-57,24,()->page=(page+1)%count);
        if(KeyDrops.isKey(entry))button("View all drops ("+KeyDrops.items(entry.id()).size()+")",x+w/2+6,y+h-57,w/2-18,()->ItemBrowserScreen.openDrops(this,entry));
    }
    private void text(GuiGraphicsExtractor g,String s,int tx,int ty,int max,int color){g.text(font,font.plainSubstrByWidth(s,Math.max(1,max)),tx,ty,color,false);}
    private void wrapped(GuiGraphicsExtractor g,String s,int tx,int ty,int max,int rows,int color,int mx,int my){var lines=font.split(Component.literal(s),Math.max(1,max));for(int i=0;i<Math.min(rows,lines.size());i++)g.text(font,lines.get(i),tx,ty+i*11,color,false);if(lines.size()>rows && mx>=tx&&mx<tx+max&&my+scroll>=ty&&my+scroll<ty+rows*11)g.setComponentTooltipForNextFrame(font,List.of(Component.literal(s)),mx,my);}
    private String quote(UpgradeCosts.Operation op,int from,int to){if(from>=to)return "Already at target";var plan=UpgradeCosts.levels(op,from,to,NewwindUtilsConfigManager.get());if(!plan.complete())return "Cost unavailable for some levels";return plan.materials().entrySet().stream().map(e->e.getValue()+" × "+e.getKey()).collect(java.util.stream.Collectors.joining(" + "));}
    @Override public void extractRenderState(GuiGraphicsExtractor g){int mx=g.mouseX(),my=g.mouseY();float tick=g.partialTicks();
        MenuTheme.panel(g,x,y,w,h);MenuTheme.heading(g,entry.name().toUpperCase(Locale.ROOT),width/2,y+11,w-40);
        g.centeredText(font,font.plainSubstrByWidth(entry.type()+" • "+entry.material(),w-32),width/2,y+29,MenuTheme.MUTED);
        g.fill(x+12,y+43,x+w-12,y+44,MenuTheme.EDGE);
        g.enableScissor(x+8,y+48,x+w-8,y+h-62);var body=g.pose();body.pushMatrix();body.translate(0,(float)-scroll);
        int top=y+52,hero=96,left=x+12,right=left+hero+12,rw=w-36-hero;
        MenuTheme.tile(g,left,top,hero,hero,false);var pose=g.pose();pose.pushMatrix();pose.translate(left+8,top+8);float size=(hero-16)/16F;pose.scale(size,size);g.fakeItem(icon,0,0);pose.popMatrix();
        int half=(rw-6)/2;MenuTheme.tile(g,right,top,half,24,false);MenuTheme.tile(g,right+half+6,top,half,24,false);
        text(g,"Sharpness "+entry.baseSharpness(),right+6,top+8,half-12,MenuTheme.TEXT);text(g,"Unbreaking "+entry.baseUnbreaking(),right+half+12,top+8,half-12,MenuTheme.TEXT);
        MenuTheme.tile(g,right,top+30,rw,hero-30,false);wrapped(g,String.join("\n",abilities),right+7,top+37,rw-14,Math.max(1,(hero-42)/11),MenuTheme.TEXT,mx,my);
        int lower=top+hero+12,pw=(w-30)/2,ph=y+Math.max(350,h)-64-lower;
        MenuTheme.tile(g,left,lower,pw,Math.max(30,ph),false);MenuTheme.tile(g,left+pw+6,lower,pw,Math.max(30,ph),false);
        text(g,"UPGRADES",left+8,lower+8,pw-16,MenuTheme.ACCENT);text(g,"COST TO MAX",left+pw+14,lower+8,pw-16,MenuTheme.ACCENT);
        if(entry.upgrades().isEmpty())wrapped(g,"No upgrade recipe listed.",left+8,lower+25,pw-16,2,MenuTheme.MUTED,mx,my);
        else for(int i=page*2;i<Math.min(entry.upgrades().size(),page*2+2);i++){var u=entry.upgrades().get(i);int uy=lower+25+(i%2)*48;MenuTheme.tile(g,left+5,uy-3,pw-10,44,false);wrapped(g,u.name(),left+10,uy,pw-20,1,MenuTheme.TEXT,mx,my);wrapped(g,u.costText()+(u.details().isBlank()?"":"\n"+u.details()),left+10,uy+13,pw-20,2,MenuTheme.MUTED,mx,my);}
        int qx=left+pw+14;wrapped(g,"Sharpness "+entry.baseSharpness()+" → 30\n"+quote(UpgradeCosts.Operation.SHARPEN,entry.baseSharpness(),30),qx,lower+25,pw-16,3,MenuTheme.TEXT,mx,my);
        if(ph>80)wrapped(g,"Unbreaking "+entry.baseUnbreaking()+" → 20\n"+quote(UpgradeCosts.Operation.REINFORCE,entry.baseUnbreaking(),20),qx,lower+65,pw-16,3,MenuTheme.TEXT,mx,my);
        body.popMatrix();g.disableScissor();
        if(!entry.upgrades().isEmpty())g.centeredText(font,(page+1)+" / "+Math.max(1,(entry.upgrades().size()+1)/2),left+pw/2,y+h-51,MenuTheme.MUTED);
        if(h<350 && !KeyDrops.isKey(entry))text(g,"Scroll to see more",x+w/2+12,y+h-51,w/2-24,MenuTheme.MUTED);
        if(!notice.isEmpty())g.setComponentTooltipForNextFrame(font,List.of(Component.literal(notice)),mx,my);
        super.extractRenderState(g);
    }
    @Override public boolean mouseScrolled(double mx,double my,double horizontal,double vertical){if(mx>=x&&mx<x+w&&my>=y+48&&my<y+h-62){scroll=Math.max(0,Math.min(Math.max(0,350-h),scroll-vertical*22));return true;}return super.mouseScrolled(mx,my,horizontal,vertical);}
    @Override public void onClose(){minecraft.gui.setScreen(parent);}
}
