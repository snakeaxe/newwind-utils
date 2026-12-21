package newwindutils.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.client.input.MouseButtonEvent;
import newwindutils.client.WardrobeModel.Slot;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.world.item.*;
import java.util.*;

/** Separate player preview; never added to the world or used as live equipment. */
public class WardrobeScreen extends MenuScreen {
    private final Screen parent;private final Map<WardrobeModel.Slot,ItemStack> imported=new EnumMap<>(WardrobeModel.Slot.class);
    private RemotePlayer stand;private int tab,page;private String notice="";
    public WardrobeScreen(Screen parent){super(Component.literal("Wardrobe"));this.parent=parent;}
    private NewwindUtilsConfig config(){return NewwindUtilsConfigManager.get();}
    private int panelWidth(){return Math.min(600,width-28);}
    private int panelHeight(){return Math.min(360,height-24);}
    private int ox(){return (width-panelWidth())/2;}
    private int oy(){return (height-panelHeight())/2;}
    private int bottom(){return oy()+panelHeight();}
    private final EnumMap<Slot,ItemStack> icons=new EnumMap<>(Slot.class);
    private final EnumMap<Slot,Button> slots=new EnumMap<>(Slot.class);
    private final Map<Button,Integer> drawerControls=new LinkedHashMap<>();
    private List<FormattedCharSequence> lines=List.of();
    private WardrobeStats.Defense defense;
    private double hp;
    private Button arrow;
    private boolean details;
    private float slide,from;
    private long started;
    private boolean compact(){return panelHeight()<285;}
    private int top(){return oy()+(compact()?47:57);}
    private int floor(){return bottom()-(compact()?74:86);}
    private int bodyHeight(){return floor()-top();}
    private int rightWidth(){return Math.min(266,(panelWidth()-28)/2);}
    private int right(){return ox()+panelWidth()-10-rightWidth();}
    private int textCount(){return Math.max(1,(bodyHeight()-29)/12);}
    private int slotsPerPage(){return bodyHeight()>=186?6:bodyHeight()>=116?3:2;}
    private boolean open(){return details || tab!=0;}
    private void rebuild(){clearWidgets();init();}
    private void save(){NewwindUtilsConfigManager.save();}
    private void toggleDrawer(){
        from=slide;
        details=!details;
        started=System.nanoTime();
        page=0;
        rebuild();
    }
    private Button control(String label,int x,int y,int w,int h,Runnable action,boolean selected,String tooltip){
        var b=addRenderableWidget(ArmoryTheme.button(label,x,y,w,h,action,selected));
        if(tooltip!=null)b.setTooltip(Tooltip.create(Component.literal(tooltip)));
        return b;
    }
    private void drawerButton(String label,int offset,int y,int w,int h,Runnable action,boolean active,String hint){
        Button b=control(label,right()+offset,y,w,h,action,false,hint);
        b.active=active;
        drawerControls.put(b,offset);
    }
    private void pick(Slot slot){minecraft.gui.setScreen(new Picker(this,slot));}
    private void cycle(Slot slot){
        var piece=config().wardrobe.get(slot.name());
        var entry=WardrobeModel.entry(piece);
        if(entry==null || entry.upgrades().isEmpty())return;
        int next=Math.floorMod(piece.upgrade()+2,entry.upgrades().size()+1)-1;
        config().wardrobe.put(slot.name(),new WardrobeModel.Piece(piece.key(),next));
        save();rebuild();
    }
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean twice){
        if(event.isRightMouse()){
            for(var s:slots.entrySet())if(s.getValue().isMouseOver(event.x(),event.y())){
                cycle(s.getKey());return true;
            }
        }
        return super.mouseClicked(event,twice);
    }
    private void equipmentRows(){
        int count=slotsPerPage(),pages=(Slot.values().length+count-1)/count;
        page=Math.floorMod(page,pages);
        int area=bodyHeight()-(pages>1?22:0);
        int row=Math.min(38,area/count),h=(row-2)/2;
        for(int i=page*count;i<Math.min(Slot.values().length,(page+1)*count);i++){
            var slot=Slot.values()[i];
            var piece=config().wardrobe.get(slot.name());
            var entry=WardrobeModel.entry(piece);
            var up=WardrobeModel.upgrade(piece);
            int y=top()+(area-row*count)/2+(i%count)*row;
            String label=entry==null?slot.label+" (empty)":entry.name();
            String upgrade=up==null?"No upgrade":up.name();
            drawerButton(label,0,y,rightWidth(),h,()->pick(slot),true,slot.label+" · "+label);
            drawerButton(upgrade,0,y+h,rightWidth(),h,()->cycle(slot),entry!=null&&!entry.upgrades().isEmpty(),
                    up==null?"Click to cycle upgrades":up.name()+"\n"+up.costText()+"\n"+up.details());
        }
        pager(pages);
    }
    private void pager(int pages){
        page=Math.floorMod(page,pages);
        if(pages<=1)return;
        int y=floor()-18,w=rightWidth();
        drawerButton("<",0,y,26,18,()->{page--;rebuild();},true,"Previous page");
        drawerButton((page+1)+" / "+pages,29,y,w-58,18,()->{},false,null);
        drawerButton(">",w-26,y,26,18,()->{page++;rebuild();},true,"Next page");
    }
    @Override protected void init(){
        if(minecraft.level!=null && minecraft.player!=null && (stand==null || stand.level()!=minecraft.level))
            stand=WardrobePreview.player(minecraft.level,minecraft.player.getGameProfile());
        refreshStand();
        slots.clear();drawerControls.clear();
        int bw=(panelWidth()-32)/3;
        for(int i=0;i<3;i++){
            int index=i,x=ox()+12+i*(bw+4);
            control(new String[]{"Loadout","Effects","On-hit"}[i],x,oy()+(compact()?24:32),bw,compact()?18:20,
                    ()->{tab=index;page=0;started=0;rebuild();},tab==i,null);
            Runnable action=switch(i){
                case 0->()->{importWorn();page=0;save();rebuild();};
                case 1->this::openHealthOptions;
                default->this::onClose;
            };
            String label=new String[]{"Use worn gear","Options / clear","Back"}[i];
            control(label,x,bottom()-28,bw,20,action,false,label);
        }
        if(tab==0)equipmentRows();
        else {lines=text();pager(Math.max(1,(lines.size()+textCount()-1)/textCount()));}
        for(Slot slot:Slot.values()){
            var piece=config().wardrobe.get(slot.name());
            var entry=WardrobeModel.entry(piece);
            var upgrade=WardrobeModel.upgrade(piece);
            String hint=slot.label+" · "+(entry==null?"Empty":entry.name());
            if(entry!=null && !entry.upgrades().isEmpty()){
                hint+="\n"+(upgrade==null?"No upgrade":upgrade.name())+"\nRight-click to cycle upgrades";
            }
            var b=control("",0,0,22,22,()->pick(slot),upgrade!=null,hint+"\nClick to choose gear");
            slots.put(slot,b);
        }
        arrow=tab==0?control(details?">":"<",0,0,18,18,this::toggleDrawer,details,
                details?"Hide item names and upgrades":"Show item names and upgrades"):null;
        positionControls();
    }
    private int previewWidth,slotSize;
    private void positionControls(){
        float t=started==0?1:Math.min(1,(System.nanoTime()-started)/180_000_000f);
        slide=from+((open()?1:0)-from)*t*t*(3-2*t);
        if(t>=1){slide=open()?1:0;started=0;}
        previewWidth=panelWidth()-20-Math.round((rightWidth()+8)*slide);
        int cx=ox()+10+previewWidth/2,cy=top()+bodyHeight()/2;
        slotSize=Math.min(38,Math.min((bodyHeight()-16)/4,previewWidth/6));
        int gap=Math.clamp((bodyHeight()-4*slotSize-6)/3,2,9);
        int offset=Math.min(previewWidth/2-slotSize-5,bodyHeight()/2+6);
        for(var s:slots.entrySet()){
            Slot slot=s.getKey();Button b=s.getValue();
            boolean armor=slot!=Slot.HAND && slot!=Slot.OFFHAND;
            int row=armor?slot.ordinal():slot==Slot.HAND?0:1;
            int y=cy-(4*slotSize+3*gap)/2+(slotSize+gap)*row;
            if(!armor)y+=tab==0?(slotSize+gap)/2:slotSize+gap;
            b.setWidth(slotSize);b.setHeight(slotSize);
            b.setPosition(armor?cx-offset-slotSize:cx+offset,y);
        }
        if(arrow!=null){
            var hand=slots.get(Slot.OFFHAND);
            arrow.setPosition(hand.getX()+(slotSize-18)/2,Math.min(floor()-19,hand.getY()+slotSize+gap+2));
        }
        for(var control:drawerControls.entrySet()){
            var b=control.getKey();
            b.setVisible(open() && slide>=1);
            b.setX(right()+control.getValue());
        }
    }

    private List<FormattedCharSequence> text(){
        List<String> values=new ArrayList<>();var c=config();
        if(tab==1){
            values.add("LOADOUT EFFECTS");
            for(var slot:WardrobeModel.Slot.values()){
                var piece=c.wardrobe.get(slot.name());var entry=WardrobeModel.entry(piece);if(entry==null)continue;
                values.add(slot.label+": "+entry.name());
                var effects=WardrobeModel.effects(piece);if(effects.isEmpty())values.add("No custom passive effects listed.");else for(String effect:effects)values.add("  "+effect);
            }
        }else values.addAll(WardrobeModel.onHit(c.wardrobe,c));
        List<FormattedCharSequence> lines=new ArrayList<>();for(String value:values)lines.addAll(font.split(Component.literal(value),rightWidth()-4));return lines;
    }
    private static EquipmentSlot equipment(WardrobeModel.Slot slot){return switch(slot){case HEAD->EquipmentSlot.HEAD;case CHEST->EquipmentSlot.CHEST;case LEGS->EquipmentSlot.LEGS;case FEET->EquipmentSlot.FEET;case HAND->EquipmentSlot.MAINHAND;case OFFHAND->EquipmentSlot.OFFHAND;};}
    private ItemStack stack(WardrobeModel.Slot slot){
        var piece=config().wardrobe.get(slot.name());var entry=WardrobeModel.entry(piece);if(entry==null)return ItemStack.EMPTY;
        var captured=imported.get(slot);if(captured!=null)return captured.copy();
        if(minecraft.player!=null)for(int i=0;i<minecraft.player.getInventory().getContainerSize();i++){
            ItemStack own=minecraft.player.getInventory().getItem(i);var match=ItemCatalog.find(own);
            if(match!=null && match.id().equals(entry.id()) && (!entry.id().equals("mysafir") ||
                    equipment(slot)==minecraft.player.getEquipmentSlotForItem(own)))return own.copyWithCount(1);
        }
        // The wiki shows Mysafir's iron helmet form. Other forms use the matching
        // iron armor for preview until we can read an actual stack from the player.
        var result=entry.id().equals("mysafir") && slot!=Slot.HAND && slot!=Slot.OFFHAND
                ? new ItemStack(emptyIcon(slot))
                : new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(entry.materialId())).orElse(Items.AIR));
        if(!result.isEmpty())result.set(DataComponents.CUSTOM_NAME,Component.literal(entry.name()));return result;
    }
    private void refreshStand(){
        for(Slot slot:Slot.values()){
            var item=stack(slot);
            icons.put(slot,item);
            if(stand!=null)stand.setItemSlot(equipment(slot),item.copy());
        }
        var gear=new EnumMap<EquipmentSlot,ItemStack>(EquipmentSlot.class);
        icons.forEach((slot,item)->gear.put(equipment(slot),item));
        defense=WardrobeStats.defense(gear);
        hp=WardrobeModel.health(config().wardrobe,config()).hp();
    }
    private void importWorn(){
        if(minecraft.player==null)return;
        notice="";
        for(var slot:WardrobeModel.Slot.values()){
            var item=minecraft.player.getItemBySlot(equipment(slot));
            if(item.isEmpty()){config().wardrobe.remove(slot.name());imported.remove(slot);continue;}
            var entry=ItemCatalog.find(item);String key=entry==null?"vanilla:"+BuiltInRegistries.ITEM.getKey(item.getItem()):entry.id();
            int upgrade=entry==null?-1:ItemCatalog.heldState(item,entry).upgradeIndex();
            var lore=item.get(DataComponents.LORE);
            if(entry!=null && lore!=null)upgrade=WardrobeModel.wornUpgrade(entry,lore.lines().stream().map(Component::getString).toList(),upgrade);
            config().wardrobe.put(slot.name(),new WardrobeModel.Piece(key,upgrade));imported.put(slot,item.copyWithCount(1));
            if(entry==null && item.has(DataComponents.CUSTOM_NAME))notice="Some imported gear is unidentified; custom effects may be missing.";
        }
    }
    private void select(WardrobeModel.Slot slot,ItemCatalog.Entry entry){select(slot,entry,-1);}
    private void select(WardrobeModel.Slot slot,ItemCatalog.Entry entry,int upgrade){imported.remove(slot);if(entry==null)config().wardrobe.remove(slot.name());else config().wardrobe.put(slot.name(),new WardrobeModel.Piece(entry.id(),upgrade));page=0;save();rebuild();}
    private void openHealthOptions(){var c=config();minecraft.gui.setScreen(new SimpleSettingsScreen(this,"Wardrobe options","Armor percentages always use the normal 10-heart baseline.",()->List.of(
        SimpleSettingsScreen.action(()->"Upgrade health units: "+(c.wardrobeUpgradeFlatHp?"flat HP":"percentage points"),()->c.wardrobeUpgradeFlatHp=!c.wardrobeUpgradeFlatHp),
        SimpleSettingsScreen.action(()->"Clear wardrobe loadout",()->{c.wardrobe.clear();imported.clear();notice="";})
    )));}
    @Override public void onClose(){save();minecraft.gui.setScreen(parent);}
    private void sprite(GuiGraphicsExtractor g,String id,int x,int y){
        g.blitSprite(GuiPipeline.TEXTURED,Identifier.withDefaultNamespace(id),x,y,9,9);
    }
    private void summary(GuiGraphicsExtractor g){
        int y=floor()+5,x=ox()+17,w=panelWidth()-34,room=bottom()-32-y;
        g.fill(ox()+10,y-1,ox()+panelWidth()-10,bottom()-32,0xFF241B2C);
        int hearts=WardrobeStats.heartIcons(hp),rows=(hearts+9)/10;
        float scale=Math.min(1,Math.min(w/408f,room/(13f+rows*9)));
        g.pose().pushMatrix();g.pose().translate(x,y+1);g.pose().scale(scale,scale);
        int col=(int)(w/scale/3);
        g.text(font,String.format(Locale.US,"%.1f HP / %.1f hearts",hp,hp/2),0,0,0xFFFFA5AC,false);
        for(int i=0;i<hearts;i++){
            int xx=(i%10)*8,yy=12+(i/10)*9;
            sprite(g,"hud/heart/container",xx,yy);
            sprite(g,hp-i*2>=2?"hud/heart/full":"hud/heart/half",xx,yy);
        }
        g.text(font,String.format(Locale.US,"Armor: %.1f",defense.armor()),col,0,0xFFD5E5F5,false);
        for(int i=0;i<10;i++)sprite(g,defense.armor()>=i*2+2?"hud/armor_full":defense.armor()>i*2?"hud/armor_half":"hud/armor_empty",col+i*8,12);
        g.text(font,String.format(Locale.US,"Toughness: %.1f",defense.toughness()),col*2,0,0xFF9CCBF5,false);
        g.text(font,String.format(Locale.US,"Knockback: %.0f%%",defense.knockback()*100),col*2,12,0xFFBDD1E5,false);
        g.pose().popMatrix();
    }
    private static Item emptyIcon(Slot slot){
        return switch(slot){
            case HEAD->Items.IRON_HELMET;
            case CHEST->Items.IRON_CHESTPLATE;
            case LEGS->Items.IRON_LEGGINGS;
            case FEET->Items.IRON_BOOTS;
            case HAND->Items.IRON_SWORD;
            case OFFHAND->Items.SHIELD;
        };
    }
    private static Item badge(String name){
        if(name.contains("goldenapple") || name.contains("food"))return Items.GOLDEN_APPLE;
        if(name.contains("bind"))return Items.COBWEB;
        if(name.contains("longer") || name.contains("duration") || name.contains("cooldown"))return Items.CLOCK;
        if(name.contains("firework"))return Items.FIREWORK_ROCKET;
        if(name.contains("fire") || name.contains("burn") || name.contains("lava"))return Items.BLAZE_POWDER;
        if(name.contains("water") || name.contains("depth"))return Items.NAUTILUS_SHELL;
        if(name.contains("frost") || name.contains("ice") || name.contains("freeze"))return Items.BLUE_ICE;
        if(name.contains("vision") || name.contains("blind") || name.contains("invisible"))return Items.ENDER_EYE;
        if(name.contains("jump") || name.contains("leap"))return Items.RABBIT_FOOT;
        if(name.contains("speed") || name.contains("fall"))return Items.FEATHER;
        if(name.contains("strength") || name.contains("damage"))return Items.DIAMOND_SWORD;
        if(name.contains("immunity") || name.contains("resistance"))return Items.SHIELD;
        if(name.contains("mending") || name.contains("xp"))return Items.EXPERIENCE_BOTTLE;
        if(name.contains("durability"))return Items.ANVIL;
        if(name.contains("poison"))return Items.SPIDER_EYE;
        if(name.contains("wither"))return Items.WITHER_ROSE;
        return Items.NETHER_STAR;
    }
    private void itemAt(GuiGraphicsExtractor g,ItemStack stack,int x,int y,int size){
        g.pose().pushMatrix();g.pose().translate(x,y);g.pose().scale(size/16f,size/16f);
        g.fakeItem(stack,0,0);g.pose().popMatrix();
    }
    private void drawSlots(GuiGraphicsExtractor g){
        for(var pair:slots.entrySet()){
            Slot slot=pair.getKey();var b=pair.getValue();var item=icons.get(slot);
            int x=b.getX(),y=b.getY();
            itemAt(g,item.isEmpty()?emptyIcon(slot).getDefaultInstance():item,x+3,y+3,slotSize-6);
            if(item.isEmpty())g.fill(x+2,y+2,x+slotSize-2,y+slotSize-2,0xA01B1224);
            var up=WardrobeModel.upgrade(config().wardrobe.get(slot.name()));
            if(up==null)continue;
            int size=slotSize>=30?12:9;
            int bx=x+slotSize-size,by=y+slotSize-size;
            g.fill(bx-1,by-1,bx+size+1,by+size+1,0xFF170F20);
            g.outline(bx-1,by-1,size+2,size+2,ArmoryTheme.GOLD);
            String name=ItemCatalog.normalize(up.name());
            if(name.contains("healthpool") || name.contains("regeneration") || name.contains("healing")){
                g.blitSprite(GuiPipeline.TEXTURED,Identifier.withDefaultNamespace("hud/heart/full"),bx,by,size,size);
            }else itemAt(g,badge(name).getDefaultInstance(),bx,by,size);
        }
    }
    private void preview(GuiGraphicsExtractor g){
        int x=ox()+10,y=top(),h=bodyHeight(),cx=x+previewWidth/2,base=floor()-6;
        g.fill(x,y,x+previewWidth,floor(),0xFF211829);
        g.outline(x,y,previewWidth,h,0xFF62486D);
        int r=Math.min(previewWidth/2-slotSize-7,h/2);
        for(int i=0;i<3;i++){
            int w=r-i*r/5;
            g.fill(cx-w,y+4+i*5,cx+w,base,0x202F2042);
        }
        int rim=Math.max(14,r*3/4);
        g.fill(cx-rim,base,cx+rim,base+3,0xFF594755);
        g.fill(cx-rim+4,base-2,cx+rim-4,base,0xFF806D77);
        g.fill(cx-rim,base+2,cx+rim,base+3,ArmoryTheme.GOLD);
        if(stand!=null){
            int half=slots.get(Slot.HAND).getX()-cx-1;
            int size=Math.max(8,Math.min((int)((h-10)/2.08), (int)(half/1.07)));
            EntityPortraitWidget.extractEntityInInventoryFollowsMouse(g,cx-half,y+1,cx+half,base+1,size,0.0625F,0F,standRenderState(stand));
        }
        if(slide>0 && x+previewWidth+8<ox()+panelWidth()-10){
            int edge=x+previewWidth+8;
            g.fill(edge,y,ox()+panelWidth()-10,floor(),0xFF231A2A);
            if(tab!=0){
                g.enableScissor(right(),y,right()+rightWidth(),floor());
                int count=textCount(),start=page*count;
                for(int i=start;i<Math.min(lines.size(),start+count);i++)
                    g.text(font,lines.get(i),right()+2,y+5+(i-start)*12,0xFFDCE8F6,false);
                g.disableScissor();
            }else if(slide<1){
                // Animate the same labels inside the moving panel without live click targets.
                g.enableScissor(edge,y,ox()+panelWidth()-10,floor());
                for(var b:drawerControls.keySet()){
                    int bx=edge+drawerControls.get(b);
                    g.outline(bx,b.getY(),b.getWidth(),b.getHeight(),ArmoryTheme.GOLD);
                    g.centeredText(font,font.plainSubstrByWidth(b.getMessage().getString(),b.getWidth()-8),
                            bx+b.getWidth()/2,b.getY()+(b.getHeight()-8)/2,ArmoryTheme.LIGHT);
                }
                g.disableScissor();
            }
        }
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g){int x=g.mouseX(),y=g.mouseY();float tick=g.partialTicks();
        positionControls();
        ArmoryTheme.panel(g,ox(),oy(),panelWidth(),panelHeight());
        int titleY=oy()+(compact()?9:13),half=font.width(title)/2;
        g.centeredText(font,title,width/2,titleY,ArmoryTheme.LIGHT);
        g.fill(ox()+30,titleY+5,width/2-half-14,titleY+6,ArmoryTheme.GOLD);
        g.fill(width/2+half+14,titleY+5,ox()+panelWidth()-30,titleY+6,ArmoryTheme.GOLD);
        preview(g);summary(g);
        super.extractRenderState(g);
        drawSlots(g);
        if(x>=ox()+10 && x<ox()+panelWidth()-10 && y>=floor()+4 && y<bottom()-32)
            g.setComponentTooltipForNextFrame(font,List.of(
                Component.literal("Full health for this loadout. Each row holds 10 hearts."),
                Component.literal("Defense uses item attributes or the catalog base material."),
                Component.literal("Unknown server modifiers and buffs are excluded.")),x,y);
        if(!notice.isEmpty() && Math.abs(x-ox()-10-previewWidth/2)<previewWidth/5 && y>=top() && y<floor())
            g.setComponentTooltipForNextFrame(font,List.of(Component.literal(notice)),x,y);
    }

    @Override public void extractBackground(GuiGraphicsExtractor g){int x=g.mouseX(),y=g.mouseY();float tick=g.partialTicks();g.fill(0,0,width,height,0x990A0710);}
    private static class Picker extends MenuScreen {
        private final WardrobeScreen parent;private final WardrobeModel.Slot slot;private String query="";private int page;
        private final List<Button> results=new ArrayList<>();private Button pageLabel;
        Picker(WardrobeScreen parent,WardrobeModel.Slot slot){super(Component.literal("Choose "+slot.label));this.parent=parent;this.slot=slot;}
        private Button button(String text,int x,int y,int w,Runnable run){return addRenderableWidget(MenuTheme.builder(Component.literal(font.plainSubstrByWidth(text,w-8)),b->run.run()).bounds(x,y,w,18).build());}
        private int rows(){return Math.max(1,(height-116)/22);}
        @Override protected void init(){results.clear();int w=Math.min(420,width-24),x=(width-w)/2;
            EditBox search=new EditBox(font,x,34,w,20,title);search.setHint(Component.literal("Name, lore or upgrade effect"));search.setValue(query);search.setResponder(v->{query=v;page=0;refresh();});addRenderableWidget(search);
            button("<",x,height-54,40,()->{page--;refresh();});pageLabel=button("",x+44,height-54,w-88,()->{});pageLabel.active=false;button(">",x+w-40,height-54,40,()->{page++;refresh();});
            button("Empty slot",x,height-28,(w-6)/2,()->{parent.select(slot,null);onClose();});button("Back",x+(w+6)/2,height-28,(w-6)/2,this::onClose);refresh();
        }
        private void refresh(){for(var b:results)removeWidget(b);results.clear();var choices=WardrobeModel.options(slot,query);int count=rows(),pages=Math.max(1,(choices.size()+count-1)/count);page=Math.floorMod(page,pages);if(pageLabel!=null)pageLabel.setMessage(Component.literal((page+1)+" / "+pages));int w=Math.min(420,width-24),x=(width-w)/2;
            for(int i=page*count;i<Math.min(choices.size(),(page+1)*count);i++){var entry=choices.get(i);Button result=button((ItemCatalog.upgradeOnlyMatch(entry,query)?"[Upgrade] ":"")+entry.name()+" / "+entry.category(),x,62+(i%count)*22,w,()->{parent.select(slot,entry,ItemCatalog.firstMatchingUpgrade(entry,query));onClose();});
                var hints=ItemCatalog.searchHints(entry,query);if(!hints.isEmpty())result.setTooltip(Tooltip.create(Component.literal(String.join(" / ",hints))));results.add(result);}
        }
        @Override public void onClose(){minecraft.gui.setScreen(parent);}
        @Override public void extractRenderState(GuiGraphicsExtractor g){int x=g.mouseX(),y=g.mouseY();float tick=g.partialTicks();super.extractRenderState(g);g.centeredText(font,title,width/2,13,0xFFFFFFFF);}
    }
    /** Front-facing render state for the mannequin (rotation scale 0 keeps it from following the cursor). */
    private static EntityRenderState standRenderState(RemotePlayer stand){
        EntityRenderState state=net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(stand).createRenderState(stand,1F);
        state.shadowPieces.clear();
        state.outlineColor=0;
        if(state instanceof LivingEntityRenderState living){
            living.boundingBoxWidth/=living.scale;
            living.boundingBoxHeight/=living.scale;
            living.eyeHeight/=living.scale;
            living.scale=1F;
        }
        return state;
    }
}
