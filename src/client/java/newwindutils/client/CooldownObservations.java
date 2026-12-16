package newwindutils.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.protocol.game.ClientboundCooldownPacket;
import net.minecraft.world.item.ItemStack;
import java.util.*;

/** Authoritative local item cooldowns for the Self HUD. */
public final class CooldownObservations {
    private static final Map<String,ActiveEffectTimer> active = new LinkedHashMap<>();
    private static final Map<String,Set<EffectKind>> kinds = new LinkedHashMap<>();
    private static final EnumMap<EffectKind,Long> authority = new EnumMap<>(EffectKind.class);
    private static ClientLevel session;
    private CooldownObservations() {}

    private static void ensureWorld(Minecraft client) {
        if (session != client.level) {
            session=client.level; active.clear(); kinds.clear(); authority.clear();
        }
    }
    public static void tick(Minecraft client) {
        ensureWorld(client);
        if (client.level==null || client.player==null) return;
        active.entrySet().removeIf(e -> e.getValue().remainingTicks(client.level.getGameTime())==0);
        kinds.keySet().retainAll(active.keySet());
        clearStalePredictions(client);
        if (!client.player.isAlive()) { active.clear(); kinds.clear(); authority.clear(); }
    }
    public static void serverCooldown(ClientboundCooldownPacket packet) {
        Minecraft client=Minecraft.getInstance(); ensureWorld(client);
        if (client.level==null || client.player==null) return;
        OmigosTracker.cooldown(packet);
        String group=packet.cooldownGroup().toString();
        if (packet.duration()<=0) { recordServer(group,"",0,client.level.getGameTime());clearStalePredictions(client);return; }
        Set<EffectKind> affected=EnumSet.noneOf(EffectKind.class);
        String label=packet.cooldownGroup().getPath();
        for(int i=0;i<client.player.getInventory().getContainerSize();i++) {
            ItemStack stack=client.player.getInventory().getItem(i);
            if (!stack.isEmpty() && client.player.getCooldowns().getCooldownGroup(stack).equals(packet.cooldownGroup())) {
                label=stack.getHoverName().getString();
                EffectKind kind=EffectKind.ofCooldown(group,label,stack);
                if(kind!=EffectKind.OTHER)affected.add(kind);
            }
        }
        if(affected.isEmpty())affected.add(EffectKind.ofCooldownName(group+" "+label));
        recordServer(group,label,packet.duration(),client.level.getGameTime(),affected);
        clearStalePredictions(client);
    }
    // Kept independent of packet/client objects to make exact duration/reset behavior verifiable.
    static void recordServer(String group, String label, int ticks, long now) {
        recordServer(group,label,ticks,now,Set.of(EffectKind.ofCooldownName(group+" "+label)));
    }
    static void recordServer(String group,String label,int ticks,long now,Set<EffectKind> affected){
        if (ticks<=0) { active.remove(group);kinds.remove(group);return; }
        kinds.put(group,Set.copyOf(affected));
        for(EffectKind kind:affected)if(kind!=EffectKind.OTHER)authority.put(kind,now);
        active.put(group,new ActiveEffectTimer("server:"+group,"Server: "+label,ticks,now+ticks,null));
    }
    public static List<ActiveEffectTimer> activeTimers(long now) {
        return active.values().stream().filter(t->t.remainingTicks(now)>0).toList();
    }
    public static List<ActiveEffectTimer> selfTimers(List<ActiveEffectTimer> predicted,NewwindUtilsConfig config,long now){
        List<SelfEffectSummary.Evidence> evidence=new ArrayList<>();
        if(config.showServerCooldowns) for(var entry:active.entrySet()) for(EffectKind kind:kinds.getOrDefault(entry.getKey(),Set.of()))
            evidence.add(new SelfEffectSummary.Evidence(kind,entry.getValue()));
        List<ActiveEffectTimer> result=SelfEffectSummary.summarize(predicted,evidence,
                config.showServerCooldowns?authority:Map.of(),config,now);
        if(config.showRawSelfCooldowns && config.showServerCooldowns)result.addAll(activeTimers(now));
        return result;
    }
    private static void clearStalePredictions(Minecraft client){
        if(client.player==null || client.level==null)return;
        long now=client.level.getGameTime();
        for(var entry:authority.entrySet()){
            EffectKind kind=entry.getKey();
            boolean stillActive=active.entrySet().stream().anyMatch(e->e.getValue().remainingTicks(now)>0 && kinds.getOrDefault(e.getKey(),Set.of()).contains(kind));
            if(!stillActive)NewwindUtilsClient.getTimerManager().clearPredictedBefore(client.player,kind,entry.getValue()+8);
        }
    }
}
