package newwindutils.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.net.URI;
import java.util.*;

/** Compact, category-first wiki browser. */
public class ItemBrowserScreen extends MenuScreen {
    private final Screen parent;
    private final ItemCatalog.Entry dropKey;
    private String query="",category="All",notice="";
    private boolean home=true;
    private int page;
    private final List<Button> resultButtons=new ArrayList<>();
    private final Map<String,ItemStack> icons=new HashMap<>();
    private List<ItemCatalog.Entry> matches=List.of();
    private Button pageLabel;
    private Panel panel;
    record Panel(int x,int y,int width,int height){}
    static Panel layout(int width,int height){int w=Math.min(440,Math.max(240,width-40)),h=Math.min(290,Math.max(190,height-32));return new Panel((width-w)/2,(height-h)/2,w,h);}
    public ItemBrowserScreen(Screen parent){this(parent,null);}
    public static void openKeys(Screen parent){var screen=new ItemBrowserScreen(parent);screen.category="Keys";screen.home=false;net.minecraft.client.Minecraft.getInstance().gui.setScreen(screen);}
    public static void openDrops(Screen parent,ItemCatalog.Entry key){net.minecraft.client.Minecraft.getInstance().gui.setScreen(new ItemBrowserScreen(parent,key));}
    private ItemBrowserScreen(Screen parent,ItemCatalog.Entry key){
        super(Component.literal(key==null?"Newwind item browser":"Drops: "+key.name()));this.parent=parent;dropKey=key;
        if(key!=null){home=false;category="All";}
    }
    private Button button(String text,int x,int y,int w,Runnable action){return addRenderableWidget(MenuTheme.builder(Component.literal(font.plainSubstrByWidth(text,w-8)),b->action.run()).bounds(x,y,w,17).build());}
    private int columns(){return panel.width()>=340?2:1;}
    static List<String> categories(){List<String> result=new ArrayList<>();result.add("All items");ItemCatalog.all().stream().map(ItemCatalog.Entry::category).distinct().sorted().forEach(result::add);return List.copyOf(result);}
    private int rows(){return Math.max(1,(panel.height()-135)/34);}
    @Override protected void init(){
        panel=layout(width,height);resultButtons.clear();icons.clear();int x=panel.x()+10,y=panel.y(),w=panel.width()-20,half=(w-6)/2;
        EditBox search=new EditBox(font,x,y+28,w,18,Component.literal("Search items"));search.setMaxLength(100);search.setHint(Component.literal("Name, lore or upgrade effect..."));search.setValue(query);search.setResponder(v->{query=v;page=0;home=dropKey==null && v.isBlank() && category.equals("All");refresh();});addRenderableWidget(search);
        button(dropKey==null?"Categories":"< Back to key",x,y+50,half,()->{if(dropKey!=null){onClose();return;}query="";home=true;category="All";page=0;clearWidgets();init();});
        button("Look up held item",x+half+6,y+50,half,()->{
            var entry=minecraft.player==null?null:ItemCatalog.find(minecraft.player.getMainHandItem());
            if(entry==null)notice="Not recognized: search its item page > Identify held item.";else minecraft.gui.setScreen(new ItemDetailScreen(this,entry));
        });
        int bottom=y+panel.height();
        button("<",x,bottom-49,42,()->{page--;refresh();});
        pageLabel=button("",x+46,bottom-49,w-92,()->{});pageLabel.active=false;
        button(">",x+w-42,bottom-49,42,()->{page++;refresh();});
        int bw=(w-6)/2;
        button("Item categories",x,bottom-25,bw,()->{home=true;category="All";page=0;refresh();});
        button(dropKey==null?"Done":"Back",x+bw+6,bottom-25,bw,this::onClose);
        refresh();
    }
    private void refresh(){
        for(Button b:resultButtons)removeWidget(b);resultButtons.clear();
        int perPage=rows()*columns(),w=(panel.width()-20-(columns()-1)*6)/columns();
        if(home){
            List<String> categories=categories();
            int pages=Math.max(1,(categories.size()+perPage-1)/perPage);page=Math.floorMod(page,pages);if(pageLabel!=null)pageLabel.setMessage(Component.literal("Categories "+(page+1)+" / "+pages));
            for(int i=page*perPage;i<Math.min(categories.size(),(page+1)*perPage);i++){
                String name=categories.get(i);long count=name.equals("All items")?ItemCatalog.all().size():ItemCatalog.all().stream().filter(e->e.category().equals(name)).count();
                int local=i%perPage;
                resultButtons.add(categoryButton(name+" ("+count+")",panel.x()+10+(local%columns())*(w+6),panel.y()+75+(local/columns())*34,w,()->{category=name.equals("All items")?"All":name;home=false;page=0;refresh();}));
            }
            matches=List.of();return;
        }
        matches=ItemCatalog.search(query,category);
        if(dropKey!=null){var ids=KeyDrops.items(dropKey.id()).stream().map(ItemCatalog.Entry::id).collect(java.util.stream.Collectors.toSet());matches=matches.stream().filter(e->ids.contains(e.id())).toList();}
        int pages=Math.max(1,(matches.size()+perPage-1)/perPage);page=Math.floorMod(page,pages);
        if(pageLabel!=null)pageLabel.setMessage(Component.literal((dropKey==null?category:"Drops")+" "+(page+1)+" / "+pages));
        for(int i=page*perPage;i<Math.min(matches.size(),(page+1)*perPage);i++){
            var entry=matches.get(i);int local=i%perPage,x=panel.x()+10+(local%columns())*(w+6),y=panel.y()+75+(local/columns())*34;
            resultButtons.add(addRenderableWidget(new ItemCard(x,y,w,entry)));
        }
    }
    private Button categoryButton(String label,int x,int y,int w,Runnable action){var b=button(label,x,y,w,action);b.setHeight(30);return b;}
    private final class ItemCard extends Button {
        private final ItemCatalog.Entry entry;
        ItemCard(int x,int y,int w,ItemCatalog.Entry entry){super(x,y,w,30,Component.literal(entry.name()),b->minecraft.gui.setScreen(new ItemDetailScreen(ItemBrowserScreen.this,entry)),DEFAULT_NARRATION);this.entry=entry;}
        @Override protected void extractContents(GuiGraphicsExtractor g){int mx=g.mouseX(),my=g.mouseY();float tick=g.partialTicks();
            MenuTheme.tile(g,getX(),getY(),getWidth(),getHeight(),(isHovered()||isFocused()));
            g.fakeItem(icon(entry),getX()+5,getY()+6);
            g.text(font,font.plainSubstrByWidth((ItemCatalog.upgradeOnlyMatch(entry,query)?"+ ":"")+entry.name(),getWidth()-32),getX()+27,getY()+5,MenuTheme.TEXT,false);
            g.text(font,font.plainSubstrByWidth(entry.material(),getWidth()-32),getX()+27,getY()+17,MenuTheme.MUTED,false);
        }
    }
    private ItemStack icon(ItemCatalog.Entry entry){return icons.computeIfAbsent(entry.id(),id->{
        // Real inventory stacks retain their exact armor trim, colors, model and enchantments.
        if(minecraft.player!=null)for(int i=0;i<minecraft.player.getInventory().getContainerSize();i++){
            ItemStack stack=minecraft.player.getInventory().getItem(i);var match=ItemCatalog.find(stack);
            if(match!=null && match.id().equals(entry.id()))return stack.copyWithCount(1);
        }
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(entry.materialId())).orElse(Items.BOOK));
    });}
    @Override public void onClose(){minecraft.gui.setScreen(parent);}
    @Override public void extractRenderState(GuiGraphicsExtractor g){int mouseX=g.mouseX(),mouseY=g.mouseY();float tick=g.partialTicks();
        MenuTheme.panel(g,panel.x(),panel.y(),panel.width(),panel.height());
        super.extractRenderState(g);g.centeredText(font,title,width/2,panel.y()+9,0xFFFFFFFF);
        if(!home)for(int i=0;i<resultButtons.size();i++){
            var entry=matches.get(page*rows()*columns()+i);Button b=resultButtons.get(i);
            if(b.isMouseOver(mouseX,mouseY)){
                List<Component> tooltip=new ArrayList<>();tooltip.add(Component.literal(entry.name()));tooltip.add(Component.literal(entry.category()+" / "+entry.material()));
                for(String hint:ItemCatalog.searchHints(entry,query))tooltip.add(Component.literal(hint));
                if(dropKey!=null)tooltip.add(Component.literal("Drop chance: not published"));
                g.setComponentTooltipForNextFrame(font,tooltip,mouseX,mouseY);
            }
        }
        String text=!ItemCatalog.error.isEmpty()?"Catalog error: "+ItemCatalog.error:!notice.isEmpty()?notice:home?"Choose a category or search above":dropKey!=null?(KeyDrops.items(dropKey.id()).isEmpty()?"No drops documented in this wiki snapshot":matches.size()+" wiki-listed drops / odds not published"):matches.size()+" items / "+category;
        g.centeredText(font,font.plainSubstrByWidth(text,panel.width()-20),width/2,panel.y()+panel.height()-62,0xFFBBBBBB);
    }
}