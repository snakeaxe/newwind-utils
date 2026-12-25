package newwindutils.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import newwindutils.client.WardrobeModel.Slot;
import java.util.*;

/**
 * Saved gear sets, drawn like a vanilla container so the player's resource pack restyles it.
 * The previewed player is separate: never added to the world or used as live equipment.
 */
public class WardrobeScreen extends Screen {
    private static final Identifier INVENTORY=Identifier.withDefaultNamespace("textures/gui/container/inventory.png");
    private static final int HEIGHT=214,TAB_W=27,TAB_H=28,LABEL=0xFF404040,EFFECT_H=33;

    private final Screen parent;
    private final EnumMap<Slot,Captured> captured=new EnumMap<>(Slot.class);
    private RemotePlayer stand;
    private String notice="";
    private long noticeUntil;
    private double effectScroll;

    /** A real worn stack, shown for as long as the slot still holds the same item. */
    private record Captured(String key,ItemStack stack){}
    /** Everything drawn for one set, worked out once per change instead of every frame. */
    private record View(WardrobeSet set,Map<Slot,ItemStack> items,WardrobeModel.Health health,WardrobeStats.Defense defense){
        ItemStack icon(){
            for(Slot slot:List.of(Slot.CHEST,Slot.HEAD,Slot.LEGS,Slot.FEET,Slot.HAND,Slot.OFFHAND))if(!items.get(slot).isEmpty())return items.get(slot);
            return ItemStack.EMPTY;
        }
    }
    private List<View> views=List.of();
    private List<WardrobeSet.Effect> effects=List.of();
    private List<String> onHit=List.of();

    // Panel, preview box, right-hand column and effect area.
    private int px,py,pw,boxX,boxY,boxW,boxH,rx,rw,fxTop,fxBottom;

    public WardrobeScreen(Screen parent){super(Component.literal("Wardrobe"));this.parent=parent;}
    private static NewwindUtilsConfig config(){return NewwindUtilsConfigManager.get();}
    private View view(){return views.get(config().wardrobeSelected);}

    // ---------------------------------------------------------------- layout and data

    @Override protected void init(){
        pw=Math.min(380,width-8);px=(width-pw)/2;py=(height-HEIGHT)/2+TAB_H;
        boxX=px+28;boxY=py+19;boxW=Math.clamp(92-(380-pw),48,92);boxH=130;
        rx=boxX+boxW+27;rw=px+pw-8-rx;
        if(minecraft.level!=null && minecraft.player!=null && (stand==null || stand.level()!=minecraft.level))
            stand=WardrobePreview.player(minecraft.level,minecraft.player.getGameProfile());
        int bw=(pw-26)/3,by=py+HEIGHT-TAB_H-27;
        button("Save worn gear",px+8,by,bw,"Saves what you're wearing and holding as a new set",this::saveWorn).active=minecraft.player!=null;
        button("Edit set",px+13+bw,by,bw,"Rename, copy, clear or delete this set",()->minecraft.gui.setScreen(new Editor(this)));
        button("Share set",px+18+2*bw,by,bw,"Copies a code for this set. Friends right-click the + tab to add it.",this::share);
        refresh();
    }
    private Button button(String label,int x,int y,int w,String tooltip,Runnable action){
        return addRenderableWidget(Button.builder(Component.literal(label),b->action.run()).bounds(x,y,w,20)
                .tooltip(Tooltip.create(Component.literal(tooltip))).build());
    }
    /** Saves, then recalculates every set. */
    private void changed(){NewwindUtilsConfigManager.save();effectScroll=0;refresh();}
    private void refresh(){
        var c=config();
        List<View> next=new ArrayList<>();
        for(var set:c.wardrobeSets){
            var items=new EnumMap<Slot,ItemStack>(Slot.class);
            var gear=new EnumMap<EquipmentSlot,ItemStack>(EquipmentSlot.class);
            for(Slot slot:Slot.values()){var item=stack(set,slot);items.put(slot,item);gear.put(equipment(slot),item);}
            next.add(new View(set,items,WardrobeModel.health(set.gear,c),WardrobeStats.defense(gear)));
        }
        views=next;
        effects=WardrobeSet.effects(c.wardrobe);
        onHit=WardrobeModel.onHit(c.wardrobe,c);
        if(stand!=null)view().items().forEach((slot,item)->stand.setItemSlot(equipment(slot),item.copy()));
        int rows=(int)Math.ceil(heartCount()/10.0);
        fxTop=py+18+Math.max(34,9+(rows-1)*heartRow(rows)+6);
        fxBottom=py+HEIGHT-TAB_H-31;
    }
    private int heartCount(){return WardrobeStats.heartIcons(view().health().hp());}
    /** Vanilla squeezes heart rows together as they pile up. */
    private static int heartRow(int rows){return Math.max(10-Math.max(0,rows-3),3);}

    private static EquipmentSlot equipment(WardrobeModel.Slot slot){return switch(slot){case HEAD->EquipmentSlot.HEAD;case CHEST->EquipmentSlot.CHEST;case LEGS->EquipmentSlot.LEGS;case FEET->EquipmentSlot.FEET;case HAND->EquipmentSlot.MAINHAND;case OFFHAND->EquipmentSlot.OFFHAND;};}
    private ItemStack stack(WardrobeSet set,Slot slot){
        var entry=WardrobeModel.entry(set.gear.get(slot.name()));if(entry==null)return ItemStack.EMPTY;
        var worn=captured.get(slot);if(worn!=null && worn.key().equals(entry.id()))return worn.stack().copy();
        try{
            if(minecraft.player!=null)for(int i=0;i<minecraft.player.getInventory().getContainerSize();i++){
                ItemStack own=minecraft.player.getInventory().getItem(i);var match=ItemCatalog.find(own);
                if(match!=null && match.id().equals(entry.id()) && (!entry.id().equals("mysafir") ||
                        equipment(slot)==minecraft.player.getEquipmentSlotForItem(own)))return own.copyWithCount(1);
            }
            // The wiki shows Mysafir's iron helmet form. Other forms use the matching
            // iron armor for preview until we can read an actual stack from the player.
            var result=entry.id().equals("mysafir")?new ItemStack(switch(slot){
                    case CHEST->Items.IRON_CHESTPLATE;
                    case LEGS->Items.IRON_LEGGINGS;
                    case FEET->Items.IRON_BOOTS;
                    default->Items.IRON_HELMET;
                }):new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(entry.materialId())).orElse(Items.AIR));
            if(!result.isEmpty())result.set(DataComponents.CUSTOM_NAME,Component.literal(entry.name()));
            return result;
        }catch(RuntimeException e){return ItemStack.EMPTY;} // Items can't be built on the title screen before a world has loaded.
    }

    // ---------------------------------------------------------------- actions

    private void say(String text){notice=text;noticeUntil=System.currentTimeMillis()+4000;}
    private void choose(int index){config().wardrobeSelected=index;changed();}
    private boolean add(WardrobeSet set){
        var sets=config().wardrobeSets;
        if(sets.size()>=WardrobeSet.MAX){say("You can save up to "+WardrobeSet.MAX+" sets. Delete one first.");return false;}
        sets.add(set);choose(sets.size()-1);
        return true;
    }
    private void saveWorn(){
        var set=new WardrobeSet("Set "+(config().wardrobeSets.size()+1));
        if(wear(set) && add(set) && notice.isEmpty())say("Saved your gear as \""+set.name+"\"");
    }
    /** Fills a set from what the player has on. False when there is nothing to copy. */
    private boolean wear(WardrobeSet set){
        if(minecraft.player==null)return false;
        notice="";
        Map<String,WardrobeModel.Piece> gear=new LinkedHashMap<>();boolean unknown=false;
        for(Slot slot:Slot.values()){
            var item=minecraft.player.getItemBySlot(equipment(slot));
            if(item.isEmpty())continue;
            var entry=ItemCatalog.find(item);String key=entry==null?"vanilla:"+BuiltInRegistries.ITEM.getKey(item.getItem()):entry.id();
            if(WardrobeModel.entry(new WardrobeModel.Piece(key,-1))==null)continue;
            int upgrade=entry==null?-1:ItemCatalog.heldState(item,entry).upgradeIndex();
            var lore=item.get(DataComponents.LORE);
            if(entry!=null && lore!=null)upgrade=WardrobeModel.wornUpgrade(entry,lore.lines().stream().map(Component::getString).toList(),upgrade);
            gear.put(slot.name(),new WardrobeModel.Piece(key,upgrade));captured.put(slot,new Captured(key,item.copyWithCount(1)));
            unknown|=entry==null && item.has(DataComponents.CUSTOM_NAME);
        }
        if(gear.isEmpty()){say("You aren't wearing or holding anything.");return false;}
        set.gear.clear();set.gear.putAll(gear);
        if(unknown)say("Some gear wasn't recognised, so its effects may be missing.");
        return true;
    }
    private void share(){
        var set=view().set();
        if(set.gear.isEmpty()){say("This set is empty.");return;}
        minecraft.keyboardHandler.setClipboard(set.code());say("Copied! Paste the code in chat or Discord.");
    }
    private void paste(){
        var set=WardrobeSet.parse(minecraft.keyboardHandler.getClipboard());
        if(set==null)say("There's no wardrobe code on your clipboard.");
        else if(add(set))say("Added \""+set.name+"\"");
    }
    private void select(Slot slot,ItemCatalog.Entry entry,int upgrade){
        captured.remove(slot);
        if(entry==null)config().wardrobe.remove(slot.name());
        else config().wardrobe.put(slot.name(),new WardrobeModel.Piece(entry.id(),upgrade));
        changed();
    }
    private void cycle(Slot slot){
        var piece=config().wardrobe.get(slot.name());var entry=WardrobeModel.entry(piece);
        if(entry==null || entry.upgrades().isEmpty())return;
        int next=Math.floorMod(piece.upgrade()+2,entry.upgrades().size()+1)-1;
        config().wardrobe.put(slot.name(),new WardrobeModel.Piece(piece.key(),next));
        changed();
    }

    // ---------------------------------------------------------------- input

    private static boolean inside(double x,double y,int left,int top,int w,int h){return x>=left && x<left+w && y>=top && y<top+h;}
    private int slotX(Slot slot){return slot==Slot.HAND||slot==Slot.OFFHAND?boxX+boxW+3:px+8;}
    private int slotY(Slot slot){return boxY-1+18*(slot==Slot.HAND?0:slot==Slot.OFFHAND?1:slot.ordinal());}
    private Slot slotAt(double x,double y){
        for(Slot slot:Slot.values())if(inside(x,y,slotX(slot),slotY(slot),18,18))return slot;
        return null;
    }
    /** Index of the tab under the cursor; the "+" tab comes right after the last set. */
    private int tabAt(double x,double y){
        if(y<py-TAB_H || y>=py || x<px)return -1;
        int i=(int)((x-px)/TAB_W);
        return i<=views.size()?i:-1;
    }
    private double maxScroll(){return Math.max(0,(boxCount()+1)/2*EFFECT_H-1-(fxBottom-fxTop));}
    /** Health, then on-hit when the set binds anything, then every other effect. */
    private boolean hasOnHit(){return !onHit.isEmpty() && !onHit.get(0).startsWith("No configured");}
    private int boxCount(){return 1+(hasOnHit()?1:0)+effects.size();}

    @Override public boolean mouseClicked(MouseButtonEvent event,boolean twice){
        double x=event.x(),y=event.y();boolean right=event.isRightMouse();
        if(!right && !event.isLeftMouse())return super.mouseClicked(event,twice);
        int tab=tabAt(x,y);
        if(tab>=0){
            click();
            if(tab<views.size())choose(tab);
            else if(right)paste();
            else add(new WardrobeSet("Set "+(views.size()+1)));
            return true;
        }
        var slot=slotAt(x,y);
        if(slot!=null){click();if(right)cycle(slot);else minecraft.gui.setScreen(new Picker(this,slot));return true;}
        return super.mouseClicked(event,twice);
    }
    private void click(){AbstractWidget.playButtonClickSound(minecraft.getSoundManager());}
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(!inside(x,y,rx,fxTop,rw,fxBottom-fxTop))return super.mouseScrolled(x,y,horizontal,vertical);
        effectScroll=Math.max(0,Math.min(maxScroll(),effectScroll-vertical*EFFECT_H));
        return true;
    }
    @Override public void onClose(){NewwindUtilsConfigManager.save();minecraft.gui.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}

    // ---------------------------------------------------------------- drawing

    static void sprite(GuiGraphicsExtractor g,String id,int x,int y,int w,int h){
        g.blitSprite(GuiPipeline.TEXTURED,Identifier.withDefaultNamespace(id),x,y,w,h);
    }
    private static void part(GuiGraphicsExtractor g,int x,int y,int w,int h,int u,int v,int uw,int vh){
        g.blit(GuiPipeline.TEXTURED,INVENTORY,x,y,(float)u,(float)v,w,h,uw,vh,256,256);
    }
    /** The inventory's own window, cut into corners, edges and an empty middle so it fits any size. */
    static void window(GuiGraphicsExtractor g,int x,int y,int w,int h){
        final int b=4,tw=176,th=166;
        part(g,x+b,y+b,w-2*b,h-2*b,80,10,12,12);
        part(g,x+b,y,w-2*b,b,b,0,tw-2*b,b);part(g,x+b,y+h-b,w-2*b,b,b,th-b,tw-2*b,b);
        part(g,x,y+b,b,h-2*b,0,b,b,th-2*b);part(g,x+w-b,y+b,b,h-2*b,tw-b,b,b,th-2*b);
        part(g,x,y,b,b,0,0,b,b);part(g,x+w-b,y,b,b,tw-b,0,b,b);
        part(g,x,y+h-b,b,b,0,th-b,b,b);part(g,x+w-b,y+h-b,b,b,tw-b,th-b,b,b);
    }
    static void inset(GuiGraphicsExtractor g,int x,int y,int w,int h){
        g.fill(x-1,y-1,x+w,y+h,0xFF373737);g.fill(x,y,x+w+1,y+h+1,0xFFFFFFFF);g.fill(x,y,x+w,y+h,0xFF000000);
    }
    private static Component line(String text,ChatFormatting color){return Component.literal(text).withStyle(color);}
    private void tooltip(GuiGraphicsExtractor g,List<Component> lines){g.setComponentTooltipForNextFrame(font,lines,g.mouseX(),g.mouseY());}

    @Override public void extractBackground(GuiGraphicsExtractor g){g.fillGradient(0,0,width,height,0xC0101010,0xD0101010);}

    @Override public void extractRenderState(GuiGraphicsExtractor g){
        for(int i=0;i<=views.size();i++)if(i!=config().wardrobeSelected)tab(g,i,false);
        window(g,px,py,pw,HEIGHT-TAB_H);
        tab(g,config().wardrobeSelected,true);
        g.text(font,font.plainSubstrByWidth(view().set().name,rx-px-14),px+8,py+7,LABEL,false);
        inset(g,boxX,boxY,boxW,boxH);
        if(stand!=null)EntityPortraitWidget.extractEntityInInventoryFollowsMouse(g,boxX,boxY,boxX+boxW,boxY+boxH,
                boxW*0.54F,0.0625F,0.025F,standRenderState(stand));
        else g.textWithWordWrap(font,Component.literal("Join a world to see your player"),boxX+6,boxY+50,boxW-12,0xFFAAAAAA);
        vitals(g);
        effectBoxes(g);
        super.extractRenderState(g);
        for(Slot slot:Slot.values())slot(g,slot);
        int tab=tabAt(g.mouseX(),g.mouseY());
        if(tab>=0)tooltip(g,tabTooltip(tab));
        if(!notice.isEmpty()){
            if(System.currentTimeMillis()>noticeUntil)notice="";
            else g.centeredText(font,notice,width/2,Math.min(height-10,py+HEIGHT-TAB_H+4),0xFFFFFFFF);
        }
    }
    private void tab(GuiGraphicsExtractor g,int i,boolean selected){
        int x=px+i*TAB_W,y=py-TAB_H;
        sprite(g,"container/creative_inventory/tab_top_"+(selected?"selected_":"unselected_")+(i==0?1:2),x,y,26,32);
        if(i==views.size()){g.centeredText(font,"+",x+13,y+13,0xFFFFFFFF);return;}
        var icon=views.get(i).icon();
        if(!icon.isEmpty())g.fakeItem(icon,x+5,y+9);
        else sprite(g,"container/slot/chestplate",x+5,y+9,16,16);
    }
    private List<Component> tabTooltip(int i){
        List<Component> lines=new ArrayList<>();
        if(i==views.size()){
            lines.add(Component.literal("New set"));
            lines.add(line("Right-click to paste a shared set",ChatFormatting.GRAY));
            return lines;
        }
        var other=views.get(i);var now=view();
        lines.add(Component.literal(other.set().name));
        if(other==now)return lines;
        lines.add(line("Compared to "+now.set().name+":",ChatFormatting.GRAY));
        List<WardrobeSet.Change> changes=new ArrayList<>();
        changes.add(WardrobeSet.number("hearts",now.health().hp()/2,other.health().hp()/2,""));
        changes.add(WardrobeSet.number("armor",now.defense().armor(),other.defense().armor(),""));
        changes.add(WardrobeSet.number("toughness",now.defense().toughness(),other.defense().toughness(),""));
        changes.add(WardrobeSet.number("knockback resistance",now.defense().knockback()*100,other.defense().knockback()*100,"%"));
        changes.removeIf(Objects::isNull);
        changes.addAll(WardrobeSet.compare(now.set().gear,other.set().gear));
        if(changes.isEmpty())lines.add(line("No difference",ChatFormatting.GRAY));
        int shown=Math.min(changes.size(),14);
        for(var change:changes.subList(0,shown))lines.add(line(change.text(),change.better()>0?ChatFormatting.GREEN:change.better()<0?ChatFormatting.RED:ChatFormatting.YELLOW));
        if(shown<changes.size())lines.add(line("and "+(changes.size()-shown)+" more",ChatFormatting.GRAY));
        return lines;
    }
    private void slot(GuiGraphicsExtractor g,Slot slot){
        int x=slotX(slot),y=slotY(slot);boolean hover=inside(g.mouseX(),g.mouseY(),x,y,18,18);
        var item=view().items().get(slot);var piece=config().wardrobe.get(slot.name());
        var entry=WardrobeModel.entry(piece);var upgrade=WardrobeModel.upgrade(piece);
        sprite(g,"container/slot",x,y,18,18);
        if(hover)sprite(g,"container/slot_highlight_back",x-3,y-3,24,24);
        if(item.isEmpty())sprite(g,"container/slot/"+switch(slot){
            case HEAD->"helmet";case CHEST->"chestplate";case LEGS->"leggings";case FEET->"boots";case HAND->"sword";case OFFHAND->"shield";
        },x+1,y+1,16,16);
        else g.fakeItem(item,x+1,y+1);
        // Marked where a stack count would be.
        if(upgrade!=null)g.text(font,"+",x+12,y+10,0xFFFFFF55,true);
        if(!hover)return;
        sprite(g,"container/slot_highlight_front",x-3,y-3,24,24);
        List<Component> lines=new ArrayList<>();
        if(entry==null)lines.add(Component.literal(slot.label));
        else{
            lines.add(line(entry.name(),ChatFormatting.GOLD));
            if(upgrade!=null)lines.add(line("Upgrade: "+upgrade.name(),ChatFormatting.GREEN));
            for(String effect:entry.effects())lines.add(line(effect,ChatFormatting.GRAY));
        }
        lines.add(line("Click to choose gear",ChatFormatting.DARK_GRAY));
        if(entry!=null && !entry.upgrades().isEmpty())lines.add(line("Right-click to change upgrade",ChatFormatting.DARK_GRAY));
        tooltip(g,lines);
    }
    /** HUD hearts and armor for the set at full health. */
    private void vitals(GuiGraphicsExtractor g){
        double hp=view().health().hp();var defense=view().defense();
        int hearts=heartCount(),step=heartRow((hearts+9)/10),armorX=rx+Math.min(94,rw-81);
        g.text(font,WardrobeSet.trim(hp/2)+" hearts",rx,py+7,LABEL,false);
        for(int i=hearts-1;i>=0;i--){
            int x=rx+i%10*8,y=py+18+i/10*step;
            sprite(g,"hud/heart/container",x,y,9,9);
            sprite(g,hp-i*2>1?"hud/heart/full":"hud/heart/half",x,y,9,9);
        }
        g.text(font,WardrobeSet.trim(defense.armor())+" armor",armorX,py+7,LABEL,false);
        for(int i=0;i<10;i++)sprite(g,defense.armor()>=i*2+2?"hud/armor_full":defense.armor()>i*2?"hud/armor_half":"hud/armor_empty",armorX+i*8,py+18,9,9);
        g.text(font,"Toughness "+WardrobeSet.trim(defense.toughness()),armorX,py+31,LABEL,false);
        if(defense.knockback()>0)g.text(font,"Knockback -"+WardrobeSet.trim(defense.knockback()*100)+"%",armorX,py+41,LABEL,false);
    }
    private void effectBoxes(GuiGraphicsExtractor g){
        double max=maxScroll();effectScroll=Math.max(0,Math.min(max,effectScroll));
        int w=(rw-(max>0?8:0)-2)/2,i=0;
        g.enableScissor(rx,fxTop,rx+rw,fxBottom);
        var health=view().health();
        List<String> parts=new ArrayList<>(health.breakdown());
        if(parts.isEmpty())parts.add("Nothing in this set changes your health");
        box(g,i++,w,"health_boost","Health",String.format(Locale.US,"%+.0f%%",health.percent())+(health.flat()==0?"":" +"+WardrobeSet.trim(health.flat())+" HP"),parts);
        if(hasOnHit())box(g,i++,w,"slowness","On hit","See times",onHit);
        for(var effect:effects)box(g,i++,w,effect.icon(),effect.title(),effect.value(),effect.sources());
        g.disableScissor();
        if(max<=0)return;
        int track=fxBottom-fxTop,thumb=Math.max(16,(int)(track*track/(track+max)));
        inset(g,rx+rw-6,fxTop+1,5,track-2);
        sprite(g,"widget/scroller",rx+rw-6,fxTop+1+(int)((track-2-thumb)*effectScroll/max),5,thumb);
    }
    private void box(GuiGraphicsExtractor g,int index,int w,String icon,String title,String value,List<String> details){
        int x=rx+index%2*(w+2),y=fxTop+index/2*EFFECT_H-(int)Math.round(effectScroll);
        if(y+EFFECT_H<fxTop || y>fxBottom)return;
        sprite(g,"container/inventory/effect_background",x,y,w,32);
        sprite(g,"mob_effect/"+icon,x+5,y+7,18,18);
        int tx=x+26,tw=w-30;
        if(value.isEmpty()){
            var lines=font.split(Component.literal(title),tw);
            for(int i=0;i<Math.min(2,lines.size());i++)g.text(font,lines.get(i),tx,y+(lines.size()==1?12:7)+i*9,0xFFFFFFFF,true);
        }else{
            g.text(font,font.plainSubstrByWidth(title,tw),tx,y+7,0xFFFFFFFF,true);
            g.text(font,font.plainSubstrByWidth(value,tw),tx,y+16,0xFFAAAAAA,true);
        }
        if(!inside(g.mouseX(),g.mouseY(),x,y,w,32) || !inside(g.mouseX(),g.mouseY(),rx,fxTop,rw,fxBottom-fxTop))return;
        List<Component> lines=new ArrayList<>();
        lines.add(Component.literal(value.isEmpty() || title.equals("On hit")?title:title+": "+value));
        for(String detail:details)for(var part:font.getSplitter().splitLines(detail,220,net.minecraft.network.chat.Style.EMPTY))lines.add(line(part.getString(Integer.MAX_VALUE),ChatFormatting.GRAY));
        tooltip(g,lines);
    }

    // ---------------------------------------------------------------- editing a set

    private static class Editor extends Screen {
        private final WardrobeScreen parent;private EditBox name;private boolean confirmDelete;
        Editor(WardrobeScreen parent){super(Component.literal("Edit set"));this.parent=parent;}
        private int left(){return (width-200)/2;}
        private int top(){return (height-206)/2;}
        private Button row(int i,String label,Runnable action){
            return addRenderableWidget(Button.builder(Component.literal(label),b->action.run()).bounds(left()+8,top()+44+i*23,184,20).build());
        }
        @Override protected void init(){
            var c=config();var set=c.wardrobeSets.get(c.wardrobeSelected);
            String typed=name==null?set.name:name.getValue();
            name=new EditBox(font,left()+8,top()+20,184,18,Component.literal("Set name"));
            name.setMaxLength(WardrobeSet.NAME_LENGTH);name.setValue(typed);addRenderableWidget(name);
            row(0,"Replace with worn gear",()->{if(parent.wear(set))parent.say("Updated \""+set.name+"\"");onClose();}).active=minecraft.player!=null;
            row(1,"Make a copy",()->{rename();parent.add(set.copy(set.name));minecraft.gui.setScreen(parent);});
            row(2,"Empty this set",()->{set.gear.clear();onClose();});
            row(3,"Health upgrades: "+(c.wardrobeUpgradeFlatHp?"flat HP":"percent"),()->{c.wardrobeUpgradeFlatHp=!c.wardrobeUpgradeFlatHp;rebuildWidgets();})
                    .setTooltip(Tooltip.create(Component.literal("How \"+10 Health Pool\" upgrades are counted, for every set")));
            row(4,confirmDelete?"Click again to delete":"Delete set",()->{
                if(!confirmDelete){confirmDelete=true;rebuildWidgets();return;}
                c.wardrobeSets.remove(c.wardrobeSelected);c.wardrobe=new LinkedHashMap<>();
                NewwindUtilsConfigManager.save();parent.notice="";minecraft.gui.setScreen(parent);
            });
            row(5,"Done",this::onClose);
        }
        private void rename(){var c=config();c.wardrobeSets.get(c.wardrobeSelected).name=WardrobeSet.cleanName(name.getValue());}
        @Override public void onClose(){rename();NewwindUtilsConfigManager.save();minecraft.gui.setScreen(parent);}
        @Override public boolean isPauseScreen(){return false;}
        @Override public void extractBackground(GuiGraphicsExtractor g){g.fillGradient(0,0,width,height,0xC0101010,0xD0101010);}
        @Override public void extractRenderState(GuiGraphicsExtractor g){
            window(g,left(),top(),200,190);
            g.text(font,title,left()+8,top()+7,LABEL,false);
            super.extractRenderState(g);
        }
    }

    // ---------------------------------------------------------------- choosing gear

    private static class Picker extends Screen {
        private final WardrobeScreen parent;private final WardrobeModel.Slot slot;private String query="";private int page;
        private final List<Button> results=new ArrayList<>();private Button pageLabel;
        Picker(WardrobeScreen parent,WardrobeModel.Slot slot){super(Component.literal("Choose "+slot.label));this.parent=parent;this.slot=slot;}
        private Button button(String text,int x,int y,int w,Runnable run){return addRenderableWidget(Button.builder(Component.literal(font.plainSubstrByWidth(text,w-8)),b->run.run()).bounds(x,y,w,18).build());}
        private int rows(){return Math.max(1,(height-116)/22);}
        @Override protected void init(){results.clear();int w=Math.min(420,width-24),x=(width-w)/2;
            EditBox search=new EditBox(font,x,34,w,20,title);search.setHint(Component.literal("Name, lore or upgrade effect"));search.setValue(query);search.setResponder(v->{query=v;page=0;refresh();});addRenderableWidget(search);
            button("<",x,height-54,40,()->{page--;refresh();});pageLabel=button("",x+44,height-54,w-88,()->{});pageLabel.active=false;button(">",x+w-40,height-54,40,()->{page++;refresh();});
            button("Empty slot",x,height-28,(w-6)/2,()->{parent.select(slot,null,-1);onClose();});button("Back",x+(w+6)/2,height-28,(w-6)/2,this::onClose);refresh();
        }
        private void refresh(){for(var b:results)removeWidget(b);results.clear();var choices=WardrobeModel.options(slot,query);int count=rows(),pages=Math.max(1,(choices.size()+count-1)/count);page=Math.floorMod(page,pages);if(pageLabel!=null)pageLabel.setMessage(Component.literal((page+1)+" / "+pages));int w=Math.min(420,width-24),x=(width-w)/2;
            for(int i=page*count;i<Math.min(choices.size(),(page+1)*count);i++){var entry=choices.get(i);Button result=button((ItemCatalog.upgradeOnlyMatch(entry,query)?"[Upgrade] ":"")+entry.name()+" / "+entry.category(),x,62+(i%count)*22,w,()->{parent.select(slot,entry,ItemCatalog.firstMatchingUpgrade(entry,query));onClose();});
                var hints=ItemCatalog.searchHints(entry,query);if(!hints.isEmpty())result.setTooltip(Tooltip.create(Component.literal(String.join(" / ",hints))));results.add(result);}
        }
        @Override public void onClose(){minecraft.gui.setScreen(parent);}
        @Override public void extractRenderState(GuiGraphicsExtractor g){int x=g.mouseX(),y=g.mouseY();float tick=g.partialTicks();super.extractRenderState(g);g.centeredText(font,title,width/2,13,0xFFFFFFFF);}
        @Override public void extractBackground(GuiGraphicsExtractor g){g.fillGradient(0,0,width,height,0xC0101010,0xD0101010);}
        @Override public boolean isPauseScreen(){return false;}
    }
    /** Fresh render state each frame; the portrait helper turns it toward the cursor. */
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
