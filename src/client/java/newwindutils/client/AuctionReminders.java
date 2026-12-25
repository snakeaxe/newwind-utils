package newwindutils.client;

import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import net.minecraft.resources.Identifier;

public final class AuctionReminders {
    private record Selection(String name,String seller,String signature,long at){}
    private record Observed(String name,String seller,String key,AuctionReminderLogic.Duration duration){}
    private static Selection selected;
    private static Selection viewing;
    private static long nextScan;
    private static Observed lastObservation;
    private static Button button;private static Screen buttonScreen;
    private static final Deque<String> alerts=new ArrayDeque<>();
    static final int BACKGROUND=0xB0101620;
    private static String popup="",lastServer="";private static long popupAt;
    private static List<String> lore(ItemStack s){var l=s.get(DataComponents.LORE);return l==null?List.of():l.lines().stream().map(v->v.getString().replaceAll("§.","").trim()).toList();}
    private static String seller(ItemStack s){return lore(s).stream().filter(v->v.startsWith("Seller:")).map(v->v.substring(7).trim()).findFirst().orElse("");}
    private static AuctionReminderLogic.Duration duration(ItemStack s){return lore(s).stream().map(AuctionReminderLogic::parse).filter(Objects::nonNull).findFirst().orElse(null);}
    private static String server(){var c=Minecraft.getInstance();return c.getCurrentServer()==null?"":c.getCurrentServer().ip+"/"+(c.player==null?"":c.player.getUUID());}
    public static void select(Screen screen,ItemStack stack){
        if(!screen.getTitle().getString().equals("Auction List") || duration(stack)==null)return;
        String name=stack.getHoverName().getString(),seller=seller(stack);
        // Seller + item lore distinguish ordinary listings; no undocumented server auction ID is invented.
        String stable=String.join("|",lore(stack).stream().filter(v->!v.startsWith("Time Left:") && !v.startsWith("Bids:") && !v.startsWith("Current Bid:") && !v.startsWith("Highest Bidder:")).toList());
        selected=new Selection(name,seller,name+"|"+stable,System.currentTimeMillis());
    }
    private static Observed observe(AbstractContainerScreen<?> screen){
        String title=screen.getTitle().getString();if(!title.startsWith("Viewing: "))return null;
        String name=title.substring(9).trim();if(name.isEmpty())return null;
        AuctionReminderLogic.Duration d=null;String seller="";
        for(var slot:screen.getMenu().slots){
            if(Minecraft.getInstance().player==null || slot.container==Minecraft.getInstance().player.getInventory())continue;
            var candidate=duration(slot.getItem());if(candidate!=null && (d==null || candidate.precisionSeconds()<d.precisionSeconds()))d=candidate;
            String found=seller(slot.getItem());if(!found.isEmpty())seller=found;
        }
        if(d==null)return null;
        String key=name+"|"+seller;
        if (viewing != null && viewing.name.equals(name)
                && (seller.isEmpty() || viewing.seller.equals(seller))) {
            seller = viewing.seller;
            key = viewing.signature;
        }
        return new Observed(name,seller,key,d);
    }
    public static void register(){
        ScreenEvents.AFTER_INIT.register((client,screen,w,h)->{
            if(!(screen instanceof AbstractContainerScreen<?>) || !screen.getTitle().getString().startsWith("Viewing: "))return;
            if (screen != buttonScreen) {
                viewing = selected != null && System.currentTimeMillis() - selected.at < 5000 ? selected : null;
                selected = null;
            }
            nextScan = 0;
            lastObservation = null;
            buttonScreen=screen;
            button=MenuTheme.builder(Component.literal("Set reminder"),b->set(screen)).bounds(Math.max(2,w/2-75),Math.max(2,(h-222)/2-24),150,20).build();
            button.active=false;Screens.getWidgets(screen).add(button);
        });
        ClientTickEvents.END_CLIENT_TICK.register(AuctionReminders::tick);
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,Identifier.fromNamespaceAndPath("newwindutils","auctions"),g->AuctionReminders.render(g,g.deltaTracker()));
    }
    private static void set(Screen screen){
        if(!(screen instanceof AbstractContainerScreen<?> container))return;var o=observe(container);if(o==null)return;
        var c=NewwindUtilsConfigManager.get();long now=System.currentTimeMillis();String realm=server();if(realm.isEmpty())return;
        var existing=c.auctionReminders.stream().filter(e->e.server.equals(realm) && e.id.equals(o.key)).findFirst().orElse(null);
        if(existing==null){if(c.auctionReminders.size()>=32){message("Remove an old auction reminder first (limit 32).");return;}c.auctionReminders.add(new AuctionReminderLogic.Entry(o.key,realm,o.name,o.seller,now+o.duration.seconds()*1000,o.duration.precisionSeconds()));}
        else{existing.end=now+o.duration.seconds()*1000;existing.precision=o.duration.precisionSeconds();existing.alerted=false;}
        c.auctionRemindersEnabled=true;NewwindUtilsConfigManager.save();
        message("Reminder set: "+o.name+" — "+(o.duration.precisionSeconds()>1?"approx. ":"")+AuctionReminderLogic.remaining(o.duration.seconds()*1000)+". Alert "+c.auctionLeadSeconds+"s before end.");
    }
    private static void message(String s){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal(s));}
    public static void tick(Minecraft client){
        var c=NewwindUtilsConfigManager.get();String realm=server();long now=System.currentTimeMillis();
        if(!realm.equals(lastServer) || client.level==null){alerts.clear();popup="";selected=null;lastServer=realm;}
        var current=client.gui.screen();
        if (current != buttonScreen) {
            viewing = null;
            buttonScreen = null;
            button = null;
        }
        if (selected != null && now - selected.at >= 5000) selected = null;
        boolean changed=c.auctionReminders.removeIf(e->e.end<=now);
        if(now >= nextScan && current == buttonScreen && button != null && buttonScreen instanceof AbstractContainerScreen<?> screen){
            nextScan = now + 500;
            var o=observe(screen);button.active=o!=null;
            if(o==null)button.setMessage(Component.literal("No auction time found"));
            if(o!=null){
                var matches=c.auctionReminders.stream().filter(e->e.server.equals(realm) && e.id.equals(o.key)).toList();
                button.setMessage(Component.literal(matches.isEmpty()?"Set reminder":"Refresh reminder"));
                if (!o.equals(lastObservation) && matches.size() == 1 && viewing != null && o.key.equals(viewing.signature))
                    changed |= AuctionReminderLogic.refresh(matches.getFirst(), o.duration, now, c.auctionLeadSeconds);
                lastObservation = o;
            }
        }
        if(c.auctionRemindersEnabled && client.level!=null)for(var e:c.auctionReminders){if(e.server.equals(realm) && e.due(now,c.auctionLeadSeconds)){e.alerted=true;changed=true;alerts.add("Check AH: "+e.name+" — "+(e.precision>1?"~":"")+AuctionReminderLogic.remaining(e.end-now)+" left");}}
        if(changed)NewwindUtilsConfigManager.save();
        if(c.auctionRemindersEnabled && client.level!=null && !client.gui.hud.isHidden() && now-popupAt>6000 && !alerts.isEmpty()){popup=alerts.removeFirst();popupAt=now;}
    }
    public static void render(GuiGraphicsExtractor g,DeltaTracker delta){
        var client=Minecraft.getInstance();var c=NewwindUtilsConfigManager.get();if(client.level==null || client.player==null || client.gui.hud.isHidden() || !c.auctionRemindersEnabled)return;
        long now=System.currentTimeMillis();String realm=server();var entries=c.auctionReminders.stream().filter(e->e.server.equals(realm) && e.end>now).sorted(Comparator.comparingLong(e->e.end)).toList();
        List<String> lines=new ArrayList<>();for(var e:entries.stream().limit(5).toList())lines.add(e.name+" — "+(e.precision>1?"~":"")+AuctionReminderLogic.remaining(e.end-now));
        if(entries.size()>5)lines.add("+"+(entries.size()-5)+" more (Auction reminders)");
        if(c.auctionShowTimers)draw(g,lines,c.auctionX,c.auctionY,c.auctionScale,0xFFFFFFFF,c.colors("auction"));
        if(c.auctionShowPopup && !popup.isEmpty() && now-popupAt<6000)draw(g,List.of(popup),c.auctionPopupX,c.auctionPopupY,c.auctionPopupScale,ReminderAppearance.fadedColor(0xFFCE70,Math.min(1,(6000-(now-popupAt))/800.0)),c.colors("auctionPopup"));
    }
    /** Draws the countdown list (real reminders, or a sample) for the layout editor; returns {x,y,w,h} on screen. */
    static float[] drawLayoutSample(GuiGraphicsExtractor g){
        var c=NewwindUtilsConfigManager.get();long now=System.currentTimeMillis();String realm=server();
        List<String> lines=new ArrayList<>(c.auctionReminders.stream().filter(e->e.server.equals(realm) && e.end>now).sorted(Comparator.comparingLong(e->e.end)).limit(5)
                .map(e->e.name+" — "+(e.precision>1?"~":"")+AuctionReminderLogic.remaining(e.end-now)).toList());
        if(lines.isEmpty())lines.add("Example auction — 4m 12s");
        return draw(g,lines,c.auctionX,c.auctionY,c.auctionScale,0xFFFFFFFF,c.colors("auction"));
    }
    static float[] drawLayoutPopup(GuiGraphicsExtractor g){
        var c=NewwindUtilsConfigManager.get();
        return draw(g,List.of("Check AH: Example auction — 1m 30s left"),c.auctionPopupX,c.auctionPopupY,c.auctionPopupScale,0xFFFFCE70,c.colors("auctionPopup"));
    }
    static float[] draw(GuiGraphicsExtractor g,List<String> values,double xp,double yp,double scale,int color,HudColors colors){
        if(values.isEmpty())return null;var client=Minecraft.getInstance();int sw=client.getWindow().getGuiScaledWidth(),sh=client.getWindow().getGuiScaledHeight();
        int max=Math.max(1,(int)((sw-12)/scale)-8);List<String> lines=values.stream().map(s->client.font.plainSubstrByWidth(s,max)).toList();int w=lines.stream().mapToInt(client.font::width).max().orElse(0)+8,h=lines.size()*12+6;
        float fitted=(float)Math.min(scale,Math.min((sw-8.0)/w,(sh-8.0)/h));float x=(float)(4+Math.max(0,sw-8-w*fitted)*xp/100),y=(float)(4+Math.max(0,sh-8-h*fitted)*yp/100);
        var pose=g.pose();pose.pushMatrix();pose.translate(x,y);pose.scale(fitted,fitted);g.fill(0,0,w,h,colors.background(BACKGROUND));for(int i=0;i<lines.size();i++)g.text(client.font,lines.get(i),4,3+i*12,colors.text(color),true);pose.popMatrix();
        return new float[]{x,y,w*fitted,h*fitted};
    }
    public static void open(Screen parent){var c=NewwindUtilsConfigManager.get();Minecraft.getInstance().gui.setScreen(new SimpleSettingsScreen(parent,"Auction reminders","Open an AH auction, then press Set reminder. ~ = approximate.",()->{
        List<SimpleSettingsScreen.Row> r=new ArrayList<>();
        r.add(SimpleSettingsScreen.action(()->"Enabled: "+c.auctionRemindersEnabled,()->c.auctionRemindersEnabled=!c.auctionRemindersEnabled));
        r.add(SimpleSettingsScreen.number("Alert before end (seconds)",()->c.auctionLeadSeconds,v->c.auctionLeadSeconds=(int)v,60,120,1));
        r.add(SimpleSettingsScreen.action(()->"Countdowns: "+c.auctionShowTimers,()->c.auctionShowTimers=!c.auctionShowTimers));
        r.add(SimpleSettingsScreen.action(()->"Popup: "+c.auctionShowPopup,()->c.auctionShowPopup=!c.auctionShowPopup));
        r.add(SimpleSettingsScreen.number("Timer horizontal %",()->c.auctionX,v->c.auctionX=v,0,100,1));r.add(SimpleSettingsScreen.number("Timer vertical %",()->c.auctionY,v->c.auctionY=v,0,100,1));r.add(SimpleSettingsScreen.number("Timer text size",()->c.auctionScale,v->c.auctionScale=v,0.5,3,0.05));
        r.add(SimpleSettingsScreen.number("Popup horizontal %",()->c.auctionPopupX,v->c.auctionPopupX=v,0,100,1));r.add(SimpleSettingsScreen.number("Popup vertical %",()->c.auctionPopupY,v->c.auctionPopupY=v,0,100,1));r.add(SimpleSettingsScreen.number("Popup text size",()->c.auctionPopupScale,v->c.auctionPopupScale=v,0.5,3,0.05));
        for(var e:c.auctionReminders)r.add(SimpleSettingsScreen.action(()->"Cancel: "+e.name+" ("+AuctionReminderLogic.remaining(e.end-System.currentTimeMillis())+")",()->c.auctionReminders.remove(e)));
        return r;
    }));}
}
