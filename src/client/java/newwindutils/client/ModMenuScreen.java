package newwindutils.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import newwindutils.client.dungeons.DungeonStatsClient;

import java.util.*;
import java.util.function.*;

import static newwindutils.client.LunarUi.*;

/** Lunar-style mods menu: one tile per feature, plus simple settings pages for the HUDs. */
public class ModMenuScreen extends Screen implements HudPreview.Editing {
    enum Category { ALL("All mods"), HUD("HUD"), PVP("PvP"), NEWWIND("Newwind"), TOOLS("Tools"), TROLL("Troll");
        final String label; Category(String label){this.label=label;} }
    enum Page { GRID(""), TARGET("Nametag timers"), SELF("Self HUD"), EFFECTS("Enemy effects"), REMINDERS("Bind reminders"),
        DUNGEONS("Dungeon stats"), DAILIES("Dailies"), WELCOME("Auto welcome"), TURKEY("Turkey-Chan"), AUCTIONS("Auction alerts"),
        LIKE("Auto /like"), DISLIKE("Auto /dislike"), GG("Auto GG");
        final String label; Page(String label){this.label=label;} }

    record Mod(String id,String name,String icon,Set<Category> categories,BooleanSupplier state,Runnable toggle,Consumer<ModMenuScreen> open){
        boolean openOnly(){return state==null;}
    }
    private record Tile(Mod mod,int x,int y,int w,int h){}

    private static final int TILE_H=56,GAP=6,ROW_GAP=3;

    private final Screen parent;
    private final boolean directSettings;
    private Category category=Category.ALL;
    private Page page;
    private EditBox search;
    private String filter="";
    private double scroll;
    private int wx,wy,ww,wh,sideW,mx,mw;
    private final HudPreview.State preview=new HudPreview.State();
    private List<Row> rows=List.of();
    private SliderRow dragging;
    private final Map<String,ItemStack> icons=new HashMap<>();
    private final List<EditBox> rowBoxes=new ArrayList<>();

    public ModMenuScreen(Screen parent){this(parent,Page.GRID,false);}
    /** Opens a HUD's settings page directly, e.g. from the layout editor; Back returns to {@code parent}. */
    public static ModMenuScreen settings(Screen parent,boolean self){return new ModMenuScreen(parent,self?Page.SELF:Page.TARGET,true);}
    /** Opens a mod's settings page directly by tile id; Back returns to {@code parent}. */
    public static ModMenuScreen page(Screen parent,String id){
        Page p=switch(id){case "target"->Page.TARGET;case "self"->Page.SELF;case "effects"->Page.EFFECTS;case "reminders"->Page.REMINDERS;
            case "dungeons"->Page.DUNGEONS;case "dailies"->Page.DAILIES;case "welcome"->Page.WELCOME;case "turkey"->Page.TURKEY;
            case "like"->Page.LIKE;case "dislike"->Page.DISLIKE;case "gg"->Page.GG;default->Page.AUCTIONS;};
        return new ModMenuScreen(parent,p,true);
    }
    private ModMenuScreen(Screen parent,Page page,boolean directSettings){
        super(Component.literal("NWutils"));
        this.parent=parent;this.page=page;this.directSettings=directSettings;
        preview.toggle(); // animate the sample timers
    }

    static List<Mod> mods(){
        var c=NewwindUtilsConfigManager.get();
        return List.of(
            new Mod("target","Nametag timers","minecraft:name_tag",EnumSet.of(Category.HUD,Category.PVP),()->c.targetHudEnabled,()->c.targetHudEnabled=!c.targetHudEnabled,s->s.openPage(Page.TARGET)),
            new Mod("self","Self HUD","minecraft:shield",EnumSet.of(Category.HUD,Category.PVP),()->c.showSelfHud,()->c.showSelfHud=!c.showSelfHud,s->s.openPage(Page.SELF)),
            new Mod("effects","Enemy effects","minecraft:lingering_potion",EnumSet.of(Category.HUD,Category.PVP),()->c.showOpponentEffects,()->c.showOpponentEffects=!c.showOpponentEffects,s->s.openPage(Page.EFFECTS)),
            new Mod("reminders","Bind reminders","minecraft:bell",EnumSet.of(Category.HUD,Category.PVP),()->c.bindRemindersEnabled,()->c.bindRemindersEnabled=!c.bindRemindersEnabled,s->s.openPage(Page.REMINDERS)),
            new Mod("dungeons","Dungeon stats","minecraft:chest",EnumSet.of(Category.HUD,Category.NEWWIND),()->DungeonStatsClient.config().enabled,
                    ()->{DungeonStatsClient.config().enabled=!DungeonStatsClient.config().enabled;DungeonStatsClient.saveConfig();},s->s.openPage(Page.DUNGEONS)),
            new Mod("dailies","Dailies","minecraft:clock",EnumSet.of(Category.NEWWIND),()->c.autoDaily,()->{c.autoDaily=!c.autoDaily;c.dailiesServer=Dailies.server();},s->s.openPage(Page.DAILIES)),
            new Mod("welcome","Auto welcome","minecraft:oak_sign",EnumSet.of(Category.NEWWIND),()->c.autoWelcomeEnabled,
                    ()->{c.autoWelcomeEnabled=!c.autoWelcomeEnabled;AutoWelcome.clear();},s->s.openPage(Page.WELCOME)),
            new Mod("turkey","Turkey-Chan","minecraft:feather",EnumSet.of(Category.NEWWIND),()->c.turkeyAlerts,
                    ()->{c.turkeyAlerts=!c.turkeyAlerts;if(!c.turkeyAlerts)TurkeyAlerts.clear();},s->s.openPage(Page.TURKEY)),
            new Mod("auctions","Auction alerts","minecraft:gold_ingot",EnumSet.of(Category.HUD,Category.NEWWIND),()->c.auctionRemindersEnabled,()->c.auctionRemindersEnabled=!c.auctionRemindersEnabled,s->s.openPage(Page.AUCTIONS)),
            new Mod("items","Item search","minecraft:enchanted_book",EnumSet.of(Category.TOOLS),null,null,s->s.minecraft.gui.setScreen(new ItemBrowserScreen(s))),
            new Mod("wardrobe","Wardrobe","minecraft:armor_stand",EnumSet.of(Category.TOOLS),null,null,s->s.minecraft.gui.setScreen(new WardrobeScreen(s))),
            new Mod("keys","Key drops","minecraft:tripwire_hook",EnumSet.of(Category.TOOLS),null,null,ItemBrowserScreen::openKeys),
            new Mod("like","Auto /like","minecraft:emerald",EnumSet.of(Category.TROLL),()->c.trollLikeEnabled,()->c.trollLikeEnabled=!c.trollLikeEnabled,s->s.openPage(Page.LIKE)),
            new Mod("dislike","Auto /dislike","minecraft:rotten_flesh",EnumSet.of(Category.TROLL),()->c.trollDislikeEnabled,()->c.trollDislikeEnabled=!c.trollDislikeEnabled,s->s.openPage(Page.DISLIKE)),
            new Mod("gg","Auto GG","minecraft:totem_of_undying",EnumSet.of(Category.TROLL),()->c.trollGgEnabled,()->c.trollGgEnabled=!c.trollGgEnabled,s->s.openPage(Page.GG))
        );
    }

    private void openPage(Page next){page=next;scroll=0;rebuild();}
    private void rebuild(){clearWidgets();init();}

    @Override protected void init(){
        ww=Math.min(width-16,Math.min(580,Math.max(300,(int)(width*0.86))));
        wh=Math.min(height-16,Math.min(350,Math.max(200,(int)(height*0.82))));
        wx=(width-ww)/2;wy=(height-wh)/2;
        sideW=Math.max(84,Math.min(120,ww/5));
        mx=wx+sideW+12;mw=wx+ww-12-mx;
        dragging=null;
        if(page==Page.GRID){
            search=new EditBox(font,mx+7,wy+14,mw-14,10,Component.literal("Search mods"));
            search.setBordered(false);
            search.setHint(Component.literal("Search mods..."));
            search.setValue(filter);
            search.setResponder(s->{filter=s;scroll=0;});
            addRenderableWidget(search);
        } else rows=buildRows();
    }

    // ---------------------------------------------------------------- grid

    private List<Mod> visibleMods(){
        String f=filter.trim().toLowerCase(Locale.ROOT);
        var fav=NewwindUtilsConfigManager.get().favoriteMods;
        // Favorites first, otherwise the usual order (the sort is stable).
        return mods().stream().filter(m->(category==Category.ALL||m.categories().contains(category))
                && (f.isEmpty()||m.name().toLowerCase(Locale.ROOT).contains(f)))
                .sorted(Comparator.comparingInt(m->fav.contains(m.id())?0:1)).toList();
    }
    private int gridTop(){return wy+34;}
    private int contentBottom(){return wy+wh-10;}
    private int columns(){return Math.max(2,Math.min(5,(mw+GAP)/86));}
    private double maxGridScroll(int count){int cols=columns();int rowsN=(count+cols-1)/cols;return Math.max(0,rowsN*(TILE_H+GAP)-GAP-(contentBottom()-gridTop()));}
    private List<Tile> tiles(){
        var list=visibleMods();int cols=columns(),tw=(mw-(cols-1)*GAP)/cols;
        scroll=Math.max(0,Math.min(maxGridScroll(list.size()),scroll));
        List<Tile> out=new ArrayList<>();
        for(int i=0;i<list.size();i++)out.add(new Tile(list.get(i),mx+(i%cols)*(tw+GAP),gridTop()+(i/cols)*(TILE_H+GAP)-(int)Math.round(scroll),tw,TILE_H));
        return out;
    }
    /** Item icon, or EMPTY when items cannot be built yet (e.g. on the title screen before registries bind). */
    private ItemStack icon(Mod mod){
        var cached=icons.get(mod.icon());
        if(cached!=null)return cached;
        try{
            var stack=new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(mod.icon())).orElse(Items.BOOK));
            icons.put(mod.icon(),stack);
            return stack;
        }catch(RuntimeException e){return ItemStack.EMPTY;}
    }
    private boolean inGridView(double x,double y){return inside(x,y,mx,gridTop(),mw,contentBottom()-gridTop());}

    private void drawGrid(GuiGraphicsExtractor g,int mouseX,int mouseY){
        round(g,mx,wy+10,mw,16,search!=null&&search.isFocused()?ROW_HOVER:ROW);
        var tiles=tiles();
        g.enableScissor(mx,gridTop(),mx+mw,contentBottom());
        for(Tile t:tiles)drawTile(g,t,mouseX,mouseY);
        g.disableScissor();
        if(tiles.isEmpty())centered(g,"No mods match \""+fit(filter,mw-80)+"\"",mx+mw/2,gridTop()+30,FAINT);
        double max=maxGridScroll(tiles.size());
        if(max>0){
            int vh=contentBottom()-gridTop(),bx=wx+ww-7,thumb=Math.max(18,(int)(vh*vh/(double)(vh+max)));
            int ty=gridTop()+(int)((vh-thumb)*scroll/max);
            g.fill(bx,gridTop(),bx+2,contentBottom(),0x22FFFFFF);g.fill(bx,ty,bx+2,ty+thumb,0x88FFFFFF);
        }
    }
    private void drawTile(GuiGraphicsExtractor g,Tile t,int mouseX,int mouseY){
        Mod m=t.mod();int x=t.x(),y=t.y(),w=t.w(),h=t.h();
        boolean hover=inGridView(mouseX,mouseY)&&inside(mouseX,mouseY,x,y,w,h);
        round(g,x,y,w,h,hover?ROW_HOVER:ROW);
        var stack=icon(m);
        if(!stack.isEmpty())g.fakeItem(stack,x+w/2-8,y+8);
        else{round(g,x+w/2-8,y+8,16,16,ACCENT_SOFT);centered(g,m.name().substring(0,1),x+w/2,y+12,TEXT);}
        centered(g,fit(m.name(),w-6),x+w/2,y+29,TEXT);
        int by=y+h-13,starW=16,sw=w-starW;
        boolean statusHover=hover&&inside(mouseX,mouseY,x,by,sw,13),starHover=hover&&inside(mouseX,mouseY,x+sw,by,starW,13);
        boolean on=!m.openOnly()&&m.state().getAsBoolean(),fav=NewwindUtilsConfigManager.get().favoriteMods.contains(m.id());
        int color=m.openOnly()?(statusHover?OPEN_HOVER:OPEN):on?(statusHover?GREEN_HOVER:GREEN):(statusHover?RED_HOVER:RED);
        round(g,x,by,Math.min(w,sw+2),13,color,false,true);
        int sc=starHover?0xFF3A3A48:0xFF2A2A36;
        round(g,x+sw,by,starW,13,sc,false,true);g.fill(x+sw,by,x+sw+2,by+13,sc);
        star(g,x+sw+4,by+2,fav?0xFFFFC83D:starHover?0xFFD0D2DC:0xFF7D8292);
        String label=m.openOnly()?"OPEN":on?"ENABLED":"DISABLED";
        centered(g,fit(label,sw-4),x+sw/2,by+3,0xFFFFFFFF);
    }
    private boolean clickGrid(double x,double y){
        if(!inGridView(x,y))return false;
        for(Tile t:tiles()){
            if(!inside(x,y,t.x(),t.y(),t.w(),t.h()))continue;
            Mod m=t.mod();int by=t.y()+t.h()-13,sw=t.w()-16;
            if(inside(x,y,t.x()+sw,by,16,13)){
                var fav=NewwindUtilsConfigManager.get().favoriteMods;
                if(!fav.remove(m.id()))fav.add(m.id());
                save();
            }
            else if(!m.openOnly()&&inside(x,y,t.x(),by,sw,13)){m.toggle().run();save();}
            else m.open().accept(this);
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- settings pages

    private boolean showPreview(){return (page==Page.TARGET||page==Page.SELF)&&mw>=330;}
    /** Leaves 6px on the right for a scrollbar. */
    private int rowsWidth(){return (showPreview()?(int)(mw*0.58):mw)-6;}
    private int rowsTop(){return wy+34;}
    private int rowsContentHeight(){int h=0;for(Row r:rows)h+=r.height()+ROW_GAP;return Math.max(0,h-ROW_GAP);}
    private double maxRowScroll(){return Math.max(0,rowsContentHeight()-(contentBottom()-rowsTop()));}

    private List<Row> buildRows(){
        for(EditBox box:rowBoxes)removeWidget(box);
        rowBoxes.clear();
        return switch(page){
            case GRID->List.of();
            case TARGET->hudRows(false);
            case SELF->hudRows(true);
            case EFFECTS->effectRows();
            case REMINDERS->reminderRows();
            case DUNGEONS->dungeonRows();
            case DAILIES->dailyRows();
            case WELCOME->welcomeRows();
            case TURKEY->turkeyRows();
            case AUCTIONS->auctionRows();
            case LIKE->likeRows();
            case DISLIKE->dislikeRows();
            case GG->ggRows();
        };
    }
    private List<Row> hudRows(boolean self){
        var c=NewwindUtilsConfigManager.get();
        List<Row> list=new ArrayList<>();
        var presets=new NewwindUtilsConfig.HudColorPreset[]{NewwindUtilsConfig.HudColorPreset.OCEAN,NewwindUtilsConfig.HudColorPreset.FIRE,
                NewwindUtilsConfig.HudColorPreset.POISON,NewwindUtilsConfig.HudColorPreset.GOLD,NewwindUtilsConfig.HudColorPreset.MONO};
        int[] swatches=Arrays.stream(presets).mapToInt(NewwindUtilsConfig.HudColorPreset::outlineColor).toArray();
        IntSupplier presetIndex=()->Arrays.asList(presets).indexOf(c.colorPreset);
        IntConsumer setPreset=i->c.colorPreset=presets[i];
        var kinds=EffectKind.values();
        String[] kindNames=Arrays.stream(kinds).map(ModMenuScreen::shortName).toArray(String[]::new);
        IntPredicate kindOn=i->kinds[i].visible(c,self);
        IntConsumer kindToggle=i->{var hidden=self?c.hiddenSelfEffects:c.hiddenTargetEffects;if(!hidden.remove(kinds[i].id))hidden.add(kinds[i].id);};
        if(self){
            boolean bars=c.selfHudStyle==NewwindUtilsConfig.SelfHudStyle.BARS;
            list.add(new SwitchRow("Enabled",()->c.showSelfHud,()->c.showSelfHud=!c.showSelfHud));
            list.add(new SegRow("Style",new String[]{"Bars","Classic"},()->c.selfHudStyle.ordinal(),
                    i->c.selfHudStyle=NewwindUtilsConfig.SelfHudStyle.values()[i]));
            list.add(new SliderRow("Size",0.5,3,0.05,()->c.selfHudScale,v->c.selfHudScale=(float)v,ModMenuScreen::percent));
            if(!bars)list.add(new ColorRow("Color",swatches,presetIndex,setPreset));
            list.add(new ChipRow("Show",kindNames,kindOn,kindToggle));
            list.add(new SwitchRow("Server cooldowns",()->c.showServerCooldowns,()->c.showServerCooldowns=!c.showServerCooldowns));
            if(bars)list.add(new InfoRow("Position","Drag it in Edit layout",()->""));
            list.add(new LinksRow(bars?new String[]{"Reset to default"}:new String[]{"More options ›","Reset to default"},bars
                    ?new Runnable[]{()->{c.selfBarsX=-1;c.selfBarsY=-1;c.selfHudScale=1F;c.showSelfHud=true;changed();}}
                    :new Runnable[]{()->NewwindUtilsConfigScreen.openSelf(this),
                    ()->{NewwindUtilsConfigScreen.resetAppearance(c,true);c.selfHudScale=1F;changed();}}));
            return list;
        }
        // Enemy binds: shown above nametags only in this build.
        var tagColors=new NewwindUtilsConfig.NametagColor[]{NewwindUtilsConfig.NametagColor.WHITE,NewwindUtilsConfig.NametagColor.AQUA,
                NewwindUtilsConfig.NametagColor.GOLD,NewwindUtilsConfig.NametagColor.GREEN,NewwindUtilsConfig.NametagColor.PINK,NewwindUtilsConfig.NametagColor.RED};
        list.add(new SwitchRow("Enabled",()->c.targetHudEnabled,()->c.targetHudEnabled=!c.targetHudEnabled));
        list.add(new SegRow("Style",new String[]{"Text","Icons"},()->c.nametagContent==NewwindUtilsConfig.NametagContent.TEXT?0:1,
                i->c.nametagContent=i==0?NewwindUtilsConfig.NametagContent.TEXT:NewwindUtilsConfig.NametagContent.ICONS));
        if(c.nametagContent==NewwindUtilsConfig.NametagContent.TEXT)
            list.add(new SegRow("Layout",new String[]{"Stacked","One line"},()->c.nametagLayout.ordinal(),
                    i->c.nametagLayout=NewwindUtilsConfig.NametagLayout.values()[i]));
        list.add(new SliderRow("Size",0.5,3,0.05,()->c.nametagScale,v->c.nametagScale=(float)v,ModMenuScreen::percent));
        list.add(new SliderRow("Height",0.05,3,0.05,()->c.nametagHeight,v->c.nametagHeight=v,v->String.format(Locale.US,"%.2f",v)));
        list.add(new SwitchRow("Color by time left",()->c.nametagTimeColors,()->c.nametagTimeColors=!c.nametagTimeColors));
        if(!c.nametagTimeColors)list.add(new ColorRow("Color",Arrays.stream(tagColors).mapToInt(k->k.rgb(c)).toArray(),
                ()->Arrays.asList(tagColors).indexOf(c.nametagColor),i->c.nametagColor=tagColors[i]));
        list.add(new SwitchRow("Background",()->c.nametagBackground,()->c.nametagBackground=!c.nametagBackground));
        list.add(new ChipRow("Show",kindNames,kindOn,kindToggle));
        list.add(new SliderRow("Players shown",1,8,1,()->c.maxTargetsShown,v->c.maxTargetsShown=(int)Math.round(v),v->Long.toString(Math.round(v))));
        list.add(new LinksRow(new String[]{"Reset to default"},new Runnable[]{()->{resetNametag(c);changed();}}));
        return list;
    }
    private static void resetNametag(NewwindUtilsConfig c){
        var d=new NewwindUtilsConfig();
        c.targetHudEnabled=true;c.nametagContent=d.nametagContent;c.nametagLayout=d.nametagLayout;c.nametagScale=d.nametagScale;c.nametagHeight=d.nametagHeight;
        c.nametagTimeColors=d.nametagTimeColors;c.nametagColor=d.nametagColor;c.nametagBackground=d.nametagBackground;c.maxTargetsShown=d.maxTargetsShown;
        c.hiddenTargetEffects.clear();
    }
    // ---------------------------------------------------------------- other mods' pages

    private List<Row> effectRows(){
        var c=NewwindUtilsConfigManager.get();
        return List.of(
            new SwitchRow("Enabled",()->c.showOpponentEffects,()->c.showOpponentEffects=!c.showOpponentEffects),
            new SwitchRow("Estimate arrow / weapon effects",()->c.estimateOpponentEffects,()->c.estimateOpponentEffects=!c.estimateOpponentEffects),
            new InfoRow("Shown on","Enemy nametags, next to bind timers",()->""),
            new InfoRow("~ before a time","Hit-based estimate; server updates win",()->""));
    }
    private List<Row> reminderRows(){
        var c=NewwindUtilsConfigManager.get();
        List<Row> list=new ArrayList<>();
        list.add(new SwitchRow("Enabled",()->c.bindRemindersEnabled,()->c.bindRemindersEnabled=!c.bindRemindersEnabled));
        for(var kind:EffectKind.values()){
            if(kind==EffectKind.OTHER)continue;
            list.add(new SwitchRow(kind.label,()->{var r=c.bindReminderRules.get(kind.id);return r!=null&&r.enabled;},
                    ()->{var r=c.bindReminderRules.get(kind.id);if(r!=null)r.enabled=!r.enabled;}));
        }
        list.add(new SliderRow("Warn before end",0,5,0.1,()->c.bindReminderLeadSeconds,v->c.bindReminderLeadSeconds=v,v->String.format(Locale.US,"%.1fs",v)));
        list.add(new SliderRow("Popup time",0.4,2,0.1,()->c.bindReminderPopupSeconds,v->c.bindReminderPopupSeconds=v,v->String.format(Locale.US,"%.1fs",v)));
        list.add(new SliderRow("Size",0.5,3,0.05,()->c.bindReminderScale,v->c.bindReminderScale=v,ModMenuScreen::percent));
        list.add(new ActionRow("Test popup","Test",BindReminders::preview));
        list.add(new ActionRow("Font, color & background","Open",()->minecraft.gui.setScreen(new ReminderAppearanceScreen(this))));
        list.add(new ActionRow("Messages & status effects","Open",()->BindReminderSettings.open(this)));
        return list;
    }
    private List<Row> dungeonRows(){
        var d=DungeonStatsClient.config();var stats=DungeonStatsClient.stats();
        String[] modes={"Off","Fastest","Personal best","Top 5","Next to beat"};
        return List.of(
            new SwitchRow("Enabled",()->d.enabled,()->{d.enabled=!d.enabled;DungeonStatsClient.saveConfig();}),
            new SwitchRow("Only inside dungeons",()->d.onlyInDungeons,()->{d.onlyInDungeons=!d.onlyInDungeons;DungeonStatsClient.saveConfig();}),
            new SwitchRow("Show HUD",()->stats.hudVisible,()->{stats.hudVisible=!stats.hudVisible;DungeonStatsClient.saveStats();}),
            new SwitchRow("Track runs",()->stats.tracking,()->{stats.tracking=!stats.tracking;DungeonStatsClient.saveStats();}),
            new SwitchRow("Run timer",()->d.showTimer,()->{d.showTimer=!d.showTimer;DungeonStatsClient.saveConfig();}),
            new SwitchRow("Mob counter",()->d.showMobCounter,()->{d.showMobCounter=!d.showMobCounter;DungeonStatsClient.saveConfig();}),
            new SwitchRow("All-time chests",()->d.showAllTimeChests,()->{d.showAllTimeChests=!d.showAllTimeChests;DungeonStatsClient.saveConfig();}),
            new SwitchRow("All-time rewards",()->d.showAllTimeRewards,()->{d.showAllTimeRewards=!d.showAllTimeRewards;DungeonStatsClient.saveConfig();}),
            new CycleRow("Leaderboard",modes,()->Math.max(0,newwindutils.client.dungeons.ModConfig.LEADERBOARD_MODES.indexOf(d.hudLeaderboardMode)),
                    i->{d.hudLeaderboardMode=newwindutils.client.dungeons.ModConfig.LEADERBOARD_MODES.get(i);DungeonStatsClient.saveConfig();}),
            new SwitchRow("Hide server sidebar",()->d.hideSidebar,()->{d.hideSidebar=!d.hideSidebar;DungeonStatsClient.saveConfig();}),
            new SliderRow("Size",newwindutils.client.dungeons.ModConfig.MIN_SCALE,newwindutils.client.dungeons.ModConfig.MAX_SCALE,0.05,
                    d::clampedScale,v->{d.hudScale=(float)v;DungeonStatsClient.saveConfig();},ModMenuScreen::percent),
            new ActionRow("Background","Open",()->DungeonBackgroundSettings.open(this)),
            new ActionRow("Reset all dungeon data","Reset",()->minecraft.gui.setScreen(new ConfirmScreen(ok->{
                    if(ok)DungeonStatsClient.resetAllData();minecraft.gui.setScreen(this);},
                    Component.literal("Reset all Dungeon Stats data?"),
                    Component.literal("This deletes every saved run, total, chest count and leaderboard. It can't be undone.")))));
    }
    private List<Row> dailyRows(){
        var c=NewwindUtilsConfigManager.get();
        return List.of(
            new SwitchRow("Auto /daily",()->c.autoDaily,()->{c.autoDaily=!c.autoDaily;c.dailiesServer=Dailies.server();}),
            new InfoRow("Daily","",()->Dailies.status("daily")),
            new SwitchRow("Auto /vote auto",()->c.autoVote,()->{c.autoVote=!c.autoVote;c.dailiesServer=Dailies.server();}),
            new InfoRow("Vote","Every 24h, needs max rank",()->Dailies.status("vote")),
            new ActionRow("Retry paused cooldowns","Retry",Dailies::retryPaused));
    }
    private List<Row> welcomeRows(){
        var c=NewwindUtilsConfigManager.get();
        List<Row> list=new ArrayList<>();
        list.add(new SwitchRow("Enabled",()->c.autoWelcomeEnabled,()->{c.autoWelcomeEnabled=!c.autoWelcomeEnabled;AutoWelcome.clear();}));
        list.add(new TextRow("Message","needs {player}",240,()->c.autoWelcomeMessage==null?"WB {player}":c.autoWelcomeMessage,
                WelcomeQueue::valid,v->{c.autoWelcomeMessage=v.trim();AutoWelcome.clear();}));
        list.add(new InfoRow("Preview","",()->WelcomeQueue.render(c.autoWelcomeMessage==null?"":c.autoWelcomeMessage,"ExamplePlayer")));
        list.add(new SliderRow("Delay after join",0,WelcomeQueue.MAX_JOIN_DELAY_SECONDS,1,()->c.welcomeJoinDelaySeconds,v->c.welcomeJoinDelaySeconds=(int)Math.round(v),v->Math.round(v)+"s"));
        list.add(new SliderRow("Between welcomes",1,WelcomeQueue.MAX_COOLDOWN_SECONDS,1,()->c.welcomeCooldownSeconds,v->c.welcomeCooldownSeconds=(int)Math.round(v),v->Math.round(v)+"s"));
        list.add(new SegRow("Who to welcome",new String[]{"Everyone","Whitelist"},()->c.welcomeWhitelistOnly?1:0,i->{c.welcomeWhitelistOnly=i==1;AutoWelcome.clear();}));
        if(c.welcomeWhitelistOnly)list.add(new TextRow("Whitelist","names, comma separated",2048,()->c.welcomeWhitelist==null?"":c.welcomeWhitelist,
                WelcomeNames::valid,v->{c.welcomeWhitelist=v;AutoWelcome.clear();}));
        list.add(new TextRow("Never welcome","names, comma separated",2048,()->c.welcomeBlacklist==null?"":c.welcomeBlacklist,
                WelcomeNames::valid,v->{c.welcomeBlacklist=v;AutoWelcome.clear();}));
        list.add(new SwitchRow("Readable Obscura joins & leaves",()->c.readableObscuraJoins,()->c.readableObscuraJoins=!c.readableObscuraJoins));
        return list;
    }
    private List<Row> turkeyRows(){
        var c=NewwindUtilsConfigManager.get();
        return List.of(
            new SwitchRow("Spawn alerts",()->c.turkeyAlerts,()->{c.turkeyAlerts=!c.turkeyAlerts;if(!c.turkeyAlerts)TurkeyAlerts.clear();}),
            new SwitchRow("Waypoint",()->c.turkeyWaypoint,()->c.turkeyWaypoint=!c.turkeyWaypoint),
            new ActionRow("Clear current waypoint","Clear",TurkeyAlerts::clear));
    }
    private List<Row> auctionRows(){
        var c=NewwindUtilsConfigManager.get();
        List<Row> list=new ArrayList<>();
        list.add(new SwitchRow("Enabled",()->c.auctionRemindersEnabled,()->c.auctionRemindersEnabled=!c.auctionRemindersEnabled));
        list.add(new SliderRow("Alert before end",60,120,1,()->c.auctionLeadSeconds,v->c.auctionLeadSeconds=(int)Math.round(v),v->Math.round(v)+"s"));
        list.add(new SwitchRow("Countdowns",()->c.auctionShowTimers,()->c.auctionShowTimers=!c.auctionShowTimers));
        list.add(new SwitchRow("Popup",()->c.auctionShowPopup,()->c.auctionShowPopup=!c.auctionShowPopup));
        list.add(new SliderRow("Countdown size",0.5,3,0.05,()->c.auctionScale,v->c.auctionScale=v,ModMenuScreen::percent));
        list.add(new SliderRow("Popup size",0.5,3,0.05,()->c.auctionPopupScale,v->c.auctionPopupScale=v,ModMenuScreen::percent));
        list.add(new InfoRow("Set a reminder","Open an AH auction, press Set reminder",()->""));
        for(var e:List.copyOf(c.auctionReminders))
            list.add(new ActionRow(e.name,"Cancel",()->{c.auctionReminders.remove(e);changed();}){
                @Override String value(){return AuctionReminderLogic.remaining(e.end-System.currentTimeMillis());}});
        return list;
    }

    // ---------------------------------------------------------------- troll pages

    /** Plain chat only: a troll reply may never run a command. */
    private static boolean chatText(String s){return s!=null&&!s.isBlank()&&!s.trim().startsWith("/")&&s.length()<=200;}
    private List<Row> likeRows(){
        var c=NewwindUtilsConfigManager.get();
        List<Row> list=new ArrayList<>();
        list.add(new SwitchRow("Enabled",()->c.trollLikeEnabled,()->c.trollLikeEnabled=!c.trollLikeEnabled));
        list.add(new TextRow("Like list","names, comma separated",2048,()->c.trollLikeList,WelcomeNames::valid,v->c.trollLikeList=v));
        list.add(new InfoRow("How it works","Works offline too; waits out the server cooldown",()->""));
        voteStatus(list,"like",c.trollLikeList);
        return list;
    }
    /** One row per listed player with the time until their next /like or /dislike. */
    private void voteStatus(List<Row> list,String command,String names){
        for(String n:WelcomeNames.parse(names))list.add(new InfoRow(n,"",()->TrollVotes.status(command+" "+n)));
    }
    private List<Row> dislikeRows(){
        var c=NewwindUtilsConfigManager.get();
        List<Row> list=new ArrayList<>();
        list.add(new SwitchRow("Enabled",()->c.trollDislikeEnabled,()->c.trollDislikeEnabled=!c.trollDislikeEnabled));
        list.add(new TextRow("Dislike list","names, comma separated",2048,()->c.trollDislikeList,WelcomeNames::valid,v->c.trollDislikeList=v));
        list.add(new InfoRow("How it works","A name on both lists only gets disliked",()->""));
        voteStatus(list,"dislike",c.trollDislikeList);
        return list;
    }
    private List<Row> ggRows(){
        var c=NewwindUtilsConfigManager.get();
        return List.of(
            new SwitchRow("Enabled",()->c.trollGgEnabled,()->c.trollGgEnabled=!c.trollGgEnabled),
            new TextRow("When you win","sent after you kill someone",200,()->c.trollGgWinMessage,ModMenuScreen::chatText,v->c.trollGgWinMessage=v.trim()),
            new TextRow("When you lose","sent after someone kills you",200,()->c.trollGgLoseMessage,ModMenuScreen::chatText,v->c.trollGgLoseMessage=v.trim()),
            new SliderRow("Cooldown",1,60,1,()->c.trollGgCooldownSeconds,v->c.trollGgCooldownSeconds=(int)Math.round(v),v->Math.round(v)+"s"),
            new InfoRow("How it knows","Death messages: \"X was slain by You\"",()->""));
    }

    private static String shortName(EffectKind k){
return switch(k){case BIND->"Bind";case GAPPLE->"Gap";case ELYTRA->"Elytra";case FOOD->"Food";case OTHER->"Other";};}
    private static String percent(double v){return Math.round(v*100)+"%";}

    private void drawSettings(GuiGraphicsExtractor g,int mouseX,int mouseY){
        boolean backHover=inside(mouseX,mouseY,mx,wy+10,16,16);
        round(g,mx,wy+10,16,16,backHover?ROW_HOVER:ROW);
        centered(g,"‹",mx+8,wy+14,TEXT);
        g.text(font,Component.literal(page.label).withStyle(s->s.withBold(true)),mx+24,wy+14,TEXT,false);
        int rw=rowsWidth(),top=rowsTop(),bottom=contentBottom();
        scroll=Math.max(0,Math.min(maxRowScroll(),scroll));
        for(EditBox box:rowBoxes)box.setVisible(false);
        g.enableScissor(mx,top,mx+rw,bottom);
        int y=top-(int)Math.round(scroll);
        for(Row r:rows){r.draw(g,mx,y,rw,mouseX,mouseY,inside(mouseX,mouseY,mx,top,rw,bottom-top));y+=r.height()+ROW_GAP;}
        g.disableScissor();
        double max=maxRowScroll();
        if(max>0){
            int vh=bottom-top,bx=mx+rw+2,thumb=Math.max(18,(int)(vh*vh/(double)(vh+max)));
            int ty=top+(int)((vh-thumb)*scroll/max);
            g.fill(bx,top,bx+2,bottom,0x22FFFFFF);g.fill(bx,ty,bx+2,ty+thumb,0x88FFFFFF);
        }
        if(showPreview()){
            int px=mx+rw+8,pw=mw-rw-8;
            if(page==Page.SELF)HudPreview.drawPanel(g,minecraft,px,top,pw,bottom-top,NewwindUtilsConfigManager.get(),true,preview);
            else HudPreview.drawNametagPanel(g,minecraft,px,top,pw,bottom-top,NewwindUtilsConfigManager.get(),preview);
        }
    }
    private boolean clickSettings(double x,double y){
        if(inside(x,y,mx,wy+10,16,16)){back();return true;}
        int rw=rowsWidth(),top=rowsTop();
        if(!inside(x,y,mx,top,rw,contentBottom()-top))return false;
        int ry=top-(int)Math.round(scroll);
        for(Row r:rows){
            if(inside(x,y,mx,ry,rw,r.height()))return r.click(x,y,mx,ry,rw);
            ry+=r.height()+ROW_GAP;
        }
        return false;
    }
    private void back(){if(directSettings)minecraft.gui.setScreen(parent);else openPage(Page.GRID);}

    /** Saves the config and rebuilds rows so labels and conditional rows stay current. */
    private void changed(){save();if(page!=Page.GRID)rows=buildRows();}
    private static void save(){
        NewwindUtilsConfigManager.get().clamp();
        NewwindUtilsConfigManager.save();
        NewwindUtilsClient.refreshWeaponRegistry();
    }

    // ---------------------------------------------------------------- frame

    @Override public void extractBackground(GuiGraphicsExtractor g,int mouseX,int mouseY,float tick){g.fill(0,0,width,height,0x77050509);}

    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float tick){
        round(g,wx,wy,ww,wh,WINDOW);
        round(g,wx,wy,sideW,wh,SIDEBAR);
        g.text(font,Component.literal("NEWWIND").withStyle(s->s.withBold(true)),wx+12,wy+12,TEXT,false);
        g.text(font,Component.literal("UTILS").withStyle(s->s.withBold(true)),wx+12,wy+22,ACCENT,false);

        for(Category cat:Category.values()){
            int y=wy+42+cat.ordinal()*18;
            boolean selected=category==cat;
            boolean hover=inside(mouseX,mouseY,wx+6,y,sideW-12,15);
            if(selected)round(g,wx+6,y,sideW-12,15,ACCENT_SOFT);else if(hover)round(g,wx+6,y,sideW-12,15,ROW);
            text(g,cat.label,wx+14,y+4,selected?0xFFFFFFFF:hover?TEXT:MUTED);
        }
        int ey=wy+wh-26;boolean editHover=inside(mouseX,mouseY,wx+6,ey,sideW-12,18);
        round(g,wx+6,ey,sideW-12,18,editHover?ACCENT_HOVER:ACCENT);
        String edit=font.width("Edit HUD layout")<=sideW-18?"Edit HUD layout":"Edit layout";
        centered(g,edit,wx+sideW/2,ey+5,0xFFFFFFFF);
        if(page==Page.GRID)drawGrid(g,mouseX,mouseY);else drawSettings(g,mouseX,mouseY);
        super.extractRenderState(g,mouseX,mouseY,tick);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event,boolean doubleClick){
        double x=event.x(),y=event.y();
        if(event.button()==0){
            for(Category cat:Category.values()){
                if(inside(x,y,wx+6,wy+42+cat.ordinal()*18,sideW-12,15)){category=cat;page=Page.GRID;scroll=0;rebuild();return true;}
            }
            if(inside(x,y,wx+6,wy+wh-26,sideW-12,18)){minecraft.gui.setScreen(new HudLayoutScreen(this));return true;}
            if(super.mouseClicked(event,doubleClick))return true;
            setFocused(null);
            if(page==Page.GRID?clickGrid(x,y):clickSettings(x,y))return true;
            return false;
        }
        return super.mouseClicked(event,doubleClick);
    }
    @Override public boolean mouseDragged(MouseButtonEvent event,double dx,double dy){
        if(dragging!=null){dragging.dragTo(event.x());return true;}
        return super.mouseDragged(event,dx,dy);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event){
        if(dragging!=null){dragging=null;changed();return true;}
        return super.mouseReleased(event);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(vertical!=0){scroll-=vertical*24;return true;}
        return super.mouseScrolled(x,y,horizontal,vertical);
    }
    @Override public void onClose(){
        if(page!=Page.GRID&&!directSettings){openPage(Page.GRID);return;}
        minecraft.gui.setScreen(parent);
    }
    @Override public boolean isPauseScreen(){return false;}

    // ---------------------------------------------------------------- rows

    private abstract class Row {
        final String label;
        Row(String label){this.label=label;}
        int height(){return 20;}
        void draw(GuiGraphicsExtractor g,int x,int y,int w,int mouseX,int mouseY,boolean inView){
            boolean hover=inView&&inside(mouseX,mouseY,x,y,w,height());
            round(g,x,y,w,height(),hover?ROW_HOVER:ROW);
            text(g,fit(label,labelWidth(w)),x+8,y+6,TEXT);
            drawControl(g,x,y,w,mouseX,mouseY);
        }
        int labelWidth(int w){return w-16-controlWidth(w);}
        abstract int controlWidth(int w);
        abstract void drawControl(GuiGraphicsExtractor g,int x,int y,int w,int mouseX,int mouseY);
        abstract boolean click(double mouseX,double mouseY,int x,int y,int w);
    }

    private final class SwitchRow extends Row {
        final BooleanSupplier on;final Runnable flip;
        SwitchRow(String label,BooleanSupplier on,Runnable flip){super(label);this.on=on;this.flip=flip;}
        int controlWidth(int w){return 26;}
        void drawControl(GuiGraphicsExtractor g,int x,int y,int w,int mouseX,int mouseY){toggle(g,x+w-30,y+4,on.getAsBoolean());}
        boolean click(double mouseX,double mouseY,int x,int y,int w){flip.run();changed();return true;}
    }

    private final class SegRow extends Row {
        final String[] options;final IntSupplier selected;final IntConsumer select;
        SegRow(String label,String[] options,IntSupplier selected,IntConsumer select){super(label);this.options=options;this.selected=selected;this.select=select;}
        private int optionWidth(int i){return font.width(options[i])+10;}
        int controlWidth(int w){int t=4;for(int i=0;i<options.length;i++)t+=optionWidth(i)+(i>0?2:0);return t;}
        void drawControl(GuiGraphicsExtractor g,int x,int y,int w,int mouseX,int mouseY){
            int total=controlWidth(w),sx=x+w-6-total;
            round(g,sx,y+3,total,14,0x66000000);
            int ox=sx+2,sel=selected.getAsInt();
            for(int i=0;i<options.length;i++){
                int ow=optionWidth(i);boolean hover=inside(mouseX,mouseY,ox,y+4,ow,12);
                if(i==sel)round(g,ox,y+4,ow,12,ACCENT);else if(hover)round(g,ox,y+4,ow,12,ROW_HOVER);
                centered(g,options[i],ox+ow/2,y+6,i==sel?0xFFFFFFFF:MUTED);
                ox+=ow+2;
            }
        }
        boolean click(double mouseX,double mouseY,int x,int y,int w){
            int ox=x+w-6-controlWidth(w)+2;
            for(int i=0;i<options.length;i++){int ow=optionWidth(i);if(inside(mouseX,mouseY,ox,y+2,ow,16)){select.accept(i);changed();return true;}ox+=ow+2;}
            return false;
        }
    }

    private final class SliderRow extends Row {
        final double min,max,step;final DoubleSupplier get;final DoubleConsumer set;final DoubleFunction<String> format;
        private int trackX,trackW;
        SliderRow(String label,double min,double max,double step,DoubleSupplier get,DoubleConsumer set,DoubleFunction<String> format){
            super(label);this.min=min;this.max=max;this.step=step;this.get=get;this.set=set;this.format=format;}
        int controlWidth(int w){return Math.min(90,Math.max(36,w-font.width(label)-60))+36;}
        void drawControl(GuiGraphicsExtractor g,int x,int y,int w,int mouseX,int mouseY){
            trackW=controlWidth(w)-36;trackX=x+w-8-30-trackW;
            double t=(get.getAsDouble()-min)/(max-min);t=Math.max(0,Math.min(1,t));
            int fill=(int)Math.round(t*trackW);
            g.fill(trackX,y+9,trackX+trackW,y+11,0xFF444955);
            g.fill(trackX,y+9,trackX+fill,y+11,ACCENT);
            boolean active=dragging==this||inside(mouseX,mouseY,trackX-4,y,trackW+8,20);
            round(g,trackX+fill-3,y+6,7,8,active?0xFFFFFFFF:0xFFDDDDE6);
            String v=format.apply(get.getAsDouble());
            text(g,v,x+w-8-font.width(v),y+6,0xFFC9CCD6);
        }
        boolean click(double mouseX,double mouseY,int x,int y,int w){
            trackW=controlWidth(w)-36;trackX=x+w-8-30-trackW;
            if(mouseX<trackX-4||mouseX>trackX+trackW+4)return false;
            dragging=this;dragTo(mouseX);return true;
        }
        void dragTo(double mouseX){
            double t=Math.max(0,Math.min(1,(mouseX-trackX)/Math.max(1,trackW)));
            double v=min+t*(max-min);v=Math.round(v/step)*step;
            set.accept(Math.max(min,Math.min(max,v)));
        }
    }

    private final class ColorRow extends Row {
        final int[] colors;final IntSupplier selected;final IntConsumer select;
        ColorRow(String label,int[] colors,IntSupplier selected,IntConsumer select){super(label);this.colors=colors;this.selected=selected;this.select=select;}
        int controlWidth(int w){return colors.length*14;}
        void drawControl(GuiGraphicsExtractor g,int x,int y,int w,int mouseX,int mouseY){
            int sx=x+w-8-colors.length*14+2,sel=selected.getAsInt();
            for(int i=0;i<colors.length;i++){
                int cx=sx+i*14;
                if(i==sel)round(g,cx-2,y+3,14,14,0xFFFFFFFF);
                else if(inside(mouseX,mouseY,cx-2,y+3,14,14))round(g,cx-2,y+3,14,14,0x55FFFFFF);
                round(g,cx,y+5,10,10,colors[i]|0xFF000000);
            }
        }
        boolean click(double mouseX,double mouseY,int x,int y,int w){
            int sx=x+w-8-colors.length*14+2;
            for(int i=0;i<colors.length;i++)if(inside(mouseX,mouseY,sx+i*14-2,y+2,14,16)){select.accept(i);changed();return true;}
            return false;
        }
    }

    private final class ChipRow extends Row {
        final String[] names;final IntPredicate on;final IntConsumer flip;
        ChipRow(String label,String[] names,IntPredicate on,IntConsumer flip){super(label);this.names=names;this.on=on;this.flip=flip;}
        // Label on the first line, chips on a second line, so narrow windows never cut the label.
        @Override int height(){return 34;}
        private int chipWidth(int i){return font.width(names[i])+8;}
        int controlWidth(int w){return 0;}
        void drawControl(GuiGraphicsExtractor g,int x,int y,int w,int mouseX,int mouseY){
            int cx=x+8,cy=y+18;
            for(int i=0;i<names.length;i++){
                int cw=chipWidth(i);boolean active=on.test(i),hover=inside(mouseX,mouseY,cx,cy,cw,12);
                round(g,cx,cy,cw,12,active?(hover?ACCENT_CHIP_HOVER:ACCENT_SOFT):(hover?0x22FFFFFF:0x10FFFFFF));
                text(g,names[i],cx+4,cy+2,active?TEXT:FAINT);
                if(!active)g.fill(cx+3,cy+6,cx+cw-3,cy+7,FAINT);
                cx+=cw+3;
            }
        }
        boolean click(double mouseX,double mouseY,int x,int y,int w){
            int cx=x+8,cy=y+18;
            for(int i=0;i<names.length;i++){int cw=chipWidth(i);if(inside(mouseX,mouseY,cx,cy-2,cw,16)){flip.accept(i);changed();return true;}cx+=cw+3;}
            return false;
        }
    }

    /** Label with a read-only value on the right (and an optional faint note under the label). */
    private final class InfoRow extends Row {
        final String note;final Supplier<String> value;
        InfoRow(String label,String note,Supplier<String> value){super(label);this.note=note;this.value=value;}
        @Override int height(){return note.isEmpty()?20:30;}
        int controlWidth(int w){return Math.min(w/2,font.width(value.get())+4);}
        @Override void draw(GuiGraphicsExtractor g,int x,int y,int w,int mouseX,int mouseY,boolean inView){
            round(g,x,y,w,height(),ROW);
            text(g,fit(label,labelWidth(w)),x+8,y+6,TEXT);
            if(!note.isEmpty())text(g,fit(note,w-16),x+8,y+18,FAINT);
            drawControl(g,x,y,w,mouseX,mouseY);
        }
        void drawControl(GuiGraphicsExtractor g,int x,int y,int w,int mouseX,int mouseY){
            String v=fit(value.get(),w/2);text(g,v,x+w-8-font.width(v),y+6,MUTED);
        }
        boolean click(double mouseX,double mouseY,int x,int y,int w){return false;}
    }

    /** Label with a small button on the right; the whole row is clickable. */
    private class ActionRow extends Row {
        final String button;final Runnable action;
        ActionRow(String label,String button,Runnable action){super(label);this.button=button;this.action=action;}
        String value(){return "";}
        int controlWidth(int w){return font.width(button)+12+(value().isEmpty()?0:font.width(value())+8);}
        void drawControl(GuiGraphicsExtractor g,int x,int y,int w,int mouseX,int mouseY){
            int bw=font.width(button)+10,bx=x+w-6-bw;
            boolean hover=inside(mouseX,mouseY,x,y,w,height());
            round(g,bx,y+4,bw,12,hover?ACCENT_HOVER:ACCENT_SOFT);
            centered(g,button,bx+bw/2,y+6,0xFFFFFFFF);
            String v=value();if(!v.isEmpty())text(g,v,bx-6-font.width(v),y+6,MUTED);
        }
        boolean click(double mouseX,double mouseY,int x,int y,int w){action.run();return true;}
    }

    /** Label with "< value >": click the left half for the previous value, the right half for the next. */
    private final class CycleRow extends Row {
        final String[] values;final IntSupplier get;final IntConsumer set;
        CycleRow(String label,String[] values,IntSupplier get,IntConsumer set){super(label);this.values=values;this.get=get;this.set=set;}
        private int valueWidth(){int m=0;for(String v:values)m=Math.max(m,font.width(v));return m;}
        int controlWidth(int w){return valueWidth()+24;}
        void drawControl(GuiGraphicsExtractor g,int x,int y,int w,int mouseX,int mouseY){
            int cw=controlWidth(w),cx=x+w-6-cw;
            round(g,cx,y+3,cw,14,0x66000000);
            text(g,"‹",cx+4,y+6,inside(mouseX,mouseY,cx,y,cw/2,20)?TEXT:FAINT);
            text(g,"›",cx+cw-8,y+6,inside(mouseX,mouseY,cx+cw/2,y,cw/2,20)?TEXT:FAINT);
            centered(g,values[Math.floorMod(get.getAsInt(),values.length)],cx+cw/2,y+6,TEXT);
        }
        boolean click(double mouseX,double mouseY,int x,int y,int w){
            int cw=controlWidth(w),cx=x+w-6-cw;
            int step=mouseX<cx+cw/2.0?-1:1;
            set.accept(Math.floorMod(get.getAsInt()+step,values.length));changed();return true;
        }
    }

    /** Label on the first line, a text field on the second. Saves while typing whenever the text is valid. */
    private final class TextRow extends Row {
        final String problem;final Predicate<String> valid;final Consumer<String> set;final EditBox box;
        TextRow(String label,String problem,int max,Supplier<String> get,Predicate<String> valid,Consumer<String> set){
            super(label);this.problem=problem;this.valid=valid;this.set=set;
            box=new EditBox(font,0,0,100,10,Component.literal(label));
            box.setBordered(false);box.setMaxLength(max);box.setValue(get.get());
            box.setResponder(v->{if(valid.test(v)){set.accept(v);save();}});
            box.setVisible(false);
            addRenderableWidget(box);rowBoxes.add(box);
        }
        @Override int height(){return 34;}
        int controlWidth(int w){return 0;}
        void drawControl(GuiGraphicsExtractor g,int x,int y,int w,int mouseX,int mouseY){
            boolean ok=valid.test(box.getValue());
            if(!ok){String p=fit(problem,w/2);text(g,p,x+w-8-font.width(p),y+6,0xFFFF7A7A);}
            round(g,x+6,y+17,w-12,13,box.isFocused()?0x88000000:0x55000000);
            box.setX(x+10);box.setY(y+19);box.setWidth(w-20);
            int top=rowsTop(),bottom=contentBottom();
            box.setVisible(y+17>=top&&y+30<=bottom);
        }
        boolean click(double mouseX,double mouseY,int x,int y,int w){
            if(box.isVisible()){setFocused(box);box.setFocused(true);}
            return true;
        }
    }

    private final class LinksRow extends Row {
        final String[] texts;final Runnable[] actions;
        LinksRow(String[] texts,Runnable[] actions){super("");this.texts=texts;this.actions=actions;}
        @Override int height(){return 14;}
        int controlWidth(int w){return 0;}
        @Override void draw(GuiGraphicsExtractor g,int x,int y,int w,int mouseX,int mouseY,boolean inView){
            int lx=x+8;
            for(int i=0;i<texts.length;i++){
                if(i>0){text(g,"·",lx,y+3,FAINT);lx+=font.width("·")+6;}
                boolean hover=inView&&inside(mouseX,mouseY,lx,y,font.width(texts[i]),14);
                text(g,texts[i],lx,y+3,hover?0xFFFFFFFF:MUTED);
                if(hover)g.fill(lx,y+12,lx+font.width(texts[i]),y+13,MUTED);
                lx+=font.width(texts[i])+6;
            }
        }
        void drawControl(GuiGraphicsExtractor g,int x,int y,int w,int mouseX,int mouseY){}
        boolean click(double mouseX,double mouseY,int x,int y,int w){
            int lx=x+8;
            for(int i=0;i<texts.length;i++){
                if(i>0)lx+=font.width("·")+6;
                if(inside(mouseX,mouseY,lx,y,font.width(texts[i]),14)){actions[i].run();return true;}
                lx+=font.width(texts[i])+6;
            }
            return false;
        }
    }
}
