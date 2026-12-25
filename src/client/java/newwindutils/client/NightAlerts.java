package newwindutils.client;

import java.util.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

/** Follows the day/night cycle of every visited dimension and warns when night falls in the chosen ones. */
public final class NightAlerts {
    private static final long POPUP_MILLIS=6000,REPEAT_MILLIS=60_000,SAVE_MILLIS=60_000,LIVE_MILLIS=5000;
    static final int DAY_COLOR=0xFFFFE08A,NIGHT_COLOR=0xFFFF8F8F;
    private static Object connection,timedLevel;
    /** Clocks the server has sent since joining, and since entering the current dimension. */
    private static final Map<String,Holder<net.minecraft.world.clock.WorldClock>> known=new HashMap<>();
    private static final Set<String> levelClocks=new HashSet<>();
    private static boolean sharedChecked;
    private static final Map<String,Boolean> wasNight=new HashMap<>();
    private static final Map<String,Long> lastAlert=new HashMap<>();
    private static final Deque<String> alerts=new ArrayDeque<>();
    private static String popup="";
    private static long popupAt,savedAt;
    private NightAlerts(){}

    /** Which server the saved clocks belong to. Every Newwind address is the same server. */
    private static String scope(){
        var c=Minecraft.getInstance();
        if(c.getSingleplayerServer()!=null)return "local/"+c.getSingleplayerServer().getWorldData().getLevelName()+"|";
        String server=Dailies.server();
        return server.isEmpty()?"":(DailyCooldown.matchesServer(server,"")?"newwind":server.toLowerCase(Locale.ROOT))+"|";
    }
    private static String dimensionOf(String key){return key.substring(key.lastIndexOf('|')+1);}
    private static long gameTime(){var level=Minecraft.getInstance().level;return level!=null && level==timedLevel?level.getGameTime():-1;}
    static String name(String key){return WorldClock.name(dimensionOf(key));}

    /** Runs on the client thread after vanilla has applied the packet; servers send one every second. */
    public static void timePacket(ClientboundSetTimePacket packet){
        var client=Minecraft.getInstance();var level=client.level;if(level==null)return;
        if(connection!=client.getConnection())reset(client.getConnection());
        if(timedLevel!=level){timedLevel=level;levelClocks.clear();sharedChecked=false;}
        for(var holder:packet.clockUpdates().keySet())
            holder.unwrapKey().ifPresent(k->{String id=k.identifier().toString();known.put(id,holder);levelClocks.add(id);});
        String scope=scope();if(scope.isEmpty())return;
        var type=level.dimensionType();long now=System.currentTimeMillis(),game=level.getGameTime();
        String here=scope+level.dimension().identifier();
        String clock=type.hasFixedTime()?"":type.defaultClock().flatMap(Holder::unwrapKey).map(k->k.identifier().toString()).orElse("");
        boolean synced=levelClocks.contains(clock);
        var saved=NewwindUtilsConfigManager.get().worldClocks;
        for(var e:saved.entrySet()){
            var world=e.getValue();if(!e.getKey().startsWith(scope) || e.getKey().equals(here))continue;
            if(!world.clock.equals(clock)){
                var holder=known.get(world.clock);if(holder==null)continue;
                var live=level.clockManager().getInstance(holder);
                world.observe(live.totalTicks(),live.rate(),game,now);
            } else if(synced){
                // Same clock id: either one server clock for both dimensions, or a separate time per world.
                var live=level.clockManager().getInstance(known.get(clock));
                if(!sharedChecked && now-world.at<60_000)
                    world.shared=WorldClock.difference(world.ticksAt(now,game),live.totalTicks())<WorldClock.SAME_CLOCK_TICKS;
                if(world.shared)world.observe(live.totalTicks(),live.rate(),game,now);
            }
        }
        if(!synced)return;
        sharedChecked=true;
        var live=level.clockManager().getInstance(known.get(clock));
        var world=saved.computeIfAbsent(here,k->new WorldClock());
        world.clock=clock;world.visited=now;
        world.observe(live.totalTicks(),live.rate(),game,now);
    }
    private static void reset(Object next){
        connection=next;timedLevel=null;known.clear();levelClocks.clear();sharedChecked=false;
        wasNight.clear();lastAlert.clear();alerts.clear();popup="";
    }

    public static void register(){
        ClientTickEvents.END_CLIENT_TICK.register(NightAlerts::tick);
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,Identifier.fromNamespaceAndPath("newwindutils","night"),NightAlerts::render);
    }
    /** Every tracked world on this server, seasonal worlds first. */
    static List<String> worlds(){
        String scope=scope();if(scope.isEmpty())return List.of();
        return NewwindUtilsConfigManager.get().worldClocks.keySet().stream().filter(k->k.startsWith(scope))
                .sorted(Comparator.comparing((String k)->!WorldClock.seasonal(dimensionOf(k))).thenComparing(NightAlerts::name)).toList();
    }
    static boolean watched(String key){
        return NewwindUtilsConfigManager.get().nightWorlds.getOrDefault(key,WorldClock.seasonal(dimensionOf(key)));
    }
    static void toggle(String key){NewwindUtilsConfigManager.get().nightWorlds.put(key,!watched(key));wasNight.remove(key);}

    private static void tick(Minecraft client){
        if(connection!=client.getConnection())reset(client.getConnection());
        var c=NewwindUtilsConfigManager.get();
        if(client.level==null || client.player==null)return;
        long now=System.currentTimeMillis(),game=gameTime();
        if(now-savedAt>SAVE_MILLIS){if(savedAt!=0 && !worlds().isEmpty())NewwindUtilsConfigManager.save();savedAt=now;}
        if(!c.nightAlertsEnabled){wasNight.clear();alerts.clear();popup="";return;}
        // Wait for this dimension's first time packet: until then there is no game time to compare with.
        if(game<0)return;
        for(String key:worlds()){
            if(!watched(key))continue;
            var world=c.worldClocks.get(key);double ticks=world.ticksAt(now,game);
            boolean night=WorldClock.night(ticks),due=night || WorldClock.night(ticks+c.nightLeadSeconds*20*world.rate);
            Boolean before=wasNight.put(key,due);
            if(before==null || before || !due || now-lastAlert.getOrDefault(key,0L)<REPEAT_MILLIS)continue;
            lastAlert.put(key,now);
            alert(night?"It's night in "+name(key)+"!":"Night in "+name(key)+" in "+c.nightLeadSeconds+"s");
        }
        if(now-popupAt>POPUP_MILLIS && !alerts.isEmpty()){popup=alerts.removeFirst();popupAt=now;}
    }
    private static void alert(String message){
        var c=NewwindUtilsConfigManager.get();
        if(c.nightPopup)alerts.add(message);
        if(c.nightSound)Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(),1F,1F));
    }
    static void test(){popup="";popupAt=0;alert("It's night in Snowy World!");}

    /** For example "Night, 4:10 left" or "Day, night in 6:02". A leading ~ marks an estimate. */
    static String status(String key){
        var world=NewwindUtilsConfigManager.get().worldClocks.get(key);if(world==null)return "";
        long now=System.currentTimeMillis();double ticks=world.ticksAt(now,gameTime());
        return describe(ticks,world.rate,now-world.at<LIVE_MILLIS);
    }
    private static String describe(double ticks,double rate,boolean live){
        boolean night=WorldClock.night(ticks);long left=WorldClock.untilChange(ticks,rate);
        if(left<0)return night?"Night, time stopped":"Day, time stopped";
        String time=(live?"":"~")+AuctionReminderLogic.remaining(left);
        return night?"Night, "+time+" left":"Day, night in "+time;
    }
    /** One line per watched world, red while it is night there unless the player chose a text color. */
    private static List<String> timerLines(){
        return worlds().stream().filter(NightAlerts::watched).limit(4).map(k->{String s=status(k);return (s.startsWith("Night") && NewwindUtilsConfigManager.get().colors("night").text<0?"\u00a7c":"")+name(k)+": "+s;}).toList();
    }
    private static void render(GuiGraphicsExtractor g,net.minecraft.client.DeltaTracker delta){
        var client=Minecraft.getInstance();var c=NewwindUtilsConfigManager.get();
        if(client.level==null || client.player==null || client.gui.hud.isHidden() || !c.nightAlertsEnabled)return;
        long now=System.currentTimeMillis();
        if(c.nightShowTimer)AuctionReminders.draw(g,timerLines(),c.nightX,c.nightY,c.nightScale,DAY_COLOR,c.colors("night"));
        if(c.nightPopup && !popup.isEmpty() && now-popupAt<POPUP_MILLIS)AuctionReminders.draw(g,List.of(popup),c.nightPopupX,c.nightPopupY,c.nightPopupScale,
                ReminderAppearance.fadedColor(NIGHT_COLOR,Math.min(1,(POPUP_MILLIS-(now-popupAt))/800.0)),c.colors("nightPopup"));
    }
    /** Samples for the layout editor; both return {x,y,w,h} on screen. */
    static float[] drawLayoutTimer(GuiGraphicsExtractor g){
        var c=NewwindUtilsConfigManager.get();
        var lines=timerLines();
        return AuctionReminders.draw(g,lines.isEmpty()?List.of("Snowy World: Day, night in 6:02"):lines,c.nightX,c.nightY,c.nightScale,DAY_COLOR,c.colors("night"));
    }
    static float[] drawLayoutPopup(GuiGraphicsExtractor g){
        var c=NewwindUtilsConfigManager.get();
        return AuctionReminders.draw(g,List.of("It's night in Snowy World!"),c.nightPopupX,c.nightPopupY,c.nightPopupScale,NIGHT_COLOR,c.colors("nightPopup"));
    }
}
