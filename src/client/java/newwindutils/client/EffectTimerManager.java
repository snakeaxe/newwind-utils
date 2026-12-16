package newwindutils.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class EffectTimerManager {
    private static final String INVISIBLE_NAME_MASK = "\u00A7k-------------\u00A7r";

    private final Map<UUID, TargetEffectState> targets = new LinkedHashMap<>();
    private final Map<UUID,Long> combatHits=new LinkedHashMap<>();
    private net.minecraft.client.multiplayer.ClientLevel combatWorld;
    public static boolean combatVisible(long lastHit,long now,boolean active){return lastHit<=now && (now-lastHit<=600 || active);}
    public void markHit(Player player,long now){
        var level=Minecraft.getInstance().level;if(combatWorld!=level){clear();combatWorld=level;}
        combatHits.put(player.getUUID(),now);targets.computeIfAbsent(player.getUUID(),id->new TargetEffectState(id,player.getName().getString()));
    }


    public void startOrRefresh(Player target, TrackedWeapon weapon, UUID appliedByUuid, long currentGameTime) {
        TargetEffectState state = targets.computeIfAbsent(
                target.getUUID(),
                uuid -> new TargetEffectState(uuid, target.getName().getString())
        );

        state.setLastKnownName(target.getName().getString());
        applySource(state, VigilEffects.scale(weapon,VigilEffects.wornBy(appliedByUuid)), appliedByUuid, currentGameTime, NewwindUtilsConfigManager.get());
    }

    static void applySource(TargetEffectState state, TrackedWeapon weapon, UUID appliedByUuid,
                            long currentGameTime, NewwindUtilsConfig config) {
        if ("all_food".equals(weapon.effectId())) {
            state.startOrRefresh(new TrackedWeapon(weapon.id(), weapon.displayName(), "food_bind", "Food",
                    weapon.requiredCustomModelData(), weapon.requiredLoreLine(), weapon.durationTicks(), weapon.enabled(),
                    weapon.triggerType(), weapon.sourceMode()), appliedByUuid, currentGameTime);
            state.startOrRefresh(new TrackedWeapon(weapon.id(), weapon.displayName(), "gapple_bind", "Gapple",
                    weapon.requiredCustomModelData(), weapon.requiredLoreLine(), weapon.durationTicks(), weapon.enabled(),
                    weapon.triggerType(), weapon.sourceMode()), appliedByUuid, currentGameTime);
        } else {
            state.startOrRefresh(weapon, appliedByUuid, currentGameTime);
        }
        // Acropsis use also applies the user-confirmed 10-second movement Bind.
        // Keep the existing Elytra upgrade duration independent; upgraded movement Bind is unconfirmed.
        if (weapon.id().equals("acropsis") || weapon.id().equals("acropsis_upgraded")) {
            state.startOrRefresh(new TrackedWeapon("acropsis_bind",weapon.displayName(),"bind","Bind",
                    null,null,200,true,weapon.triggerType(),weapon.sourceMode()),appliedByUuid,currentGameTime);
        }
        // Easter leggings apply their personal bind and the elytra clip together.
        // Both have independent durations and therefore independent timer state.
        if ("easter_leggings_bind".equals(weapon.id())) {
            state.startOrRefresh(new TrackedWeapon("easter_leggings_clip", weapon.displayName(), "elytra_bind", "Elytra",
                    weapon.requiredCustomModelData(), weapon.requiredLoreLine(), config.easterLeggingsClipDurationTicks,
                    weapon.enabled(), weapon.triggerType(), weapon.sourceMode()), appliedByUuid, currentGameTime);
        }
    }

    public void updateStatus(Player target,String id,String label,int duration,UUID source,boolean exact,long now){
        TargetEffectState state=targets.computeIfAbsent(target.getUUID(),uuid->new TargetEffectState(uuid,target.getName().getString()));
        OpponentEffectPolicy.record(state,id,label,duration,source,exact,now);
    }
    public void removeStatus(Player target,String id){var state=targets.get(target.getUUID());var client=Minecraft.getInstance();if(state!=null)OpponentEffectPolicy.record(state,id,"",0,null,true,client.level==null?0:client.level.getGameTime());}
    public void tick(long currentGameTime) {
        var level=Minecraft.getInstance().level;if(combatWorld!=level){clear();combatWorld=level;}

        Iterator<TargetEffectState> iterator = targets.values().iterator();

        while (iterator.hasNext()) {
            TargetEffectState state = iterator.next();
            state.tick(currentGameTime);

            if (state.isEmpty() && !state.hasRecentStatusAuthority(currentGameTime) && !combatVisible(combatHits.getOrDefault(state.getTargetUuid(),Long.MIN_VALUE/2),currentGameTime,false)) {
                iterator.remove();
            }
        }
        combatHits.keySet().retainAll(targets.keySet());
    }

    public void clearDeadPlayers(List<? extends Player> players) {
        Iterator<TargetEffectState> iterator = targets.values().iterator();

        while (iterator.hasNext()) {
            TargetEffectState state = iterator.next();
            Player matchedPlayer = findPlayer(players, state.getTargetUuid());
            if (matchedPlayer == null) state.clearUnobservedPermanentStatuses();

            if (matchedPlayer != null && (matchedPlayer.isRemoved() || !matchedPlayer.isAlive())) {
                iterator.remove();combatHits.remove(state.getTargetUuid());
            }
        }
    }

    public List<FocusedTarget> getFocusedTargets(
            Minecraft client,
            long currentGameTime,
            float partialTick,
            NewwindUtilsConfig config
    ) {
        List<FocusedTarget> result = new ArrayList<>();

        if (client.player == null || client.level == null || config.showOnlySelfTimers) {
            return result;
        }

        for(AbstractClientPlayer candidate:client.level.players()){
            if(candidate==client.player || candidate.isRemoved() || !candidate.isAlive())continue;
            Long hit=combatHits.get(candidate.getUUID());if(hit==null)continue;
            TargetEffectState state=targets.get(candidate.getUUID());if(state==null)continue;
            var timers=filterTimersForMainHud(state.getActiveTimers(currentGameTime),config,client.player.getUUID());
            if(!combatVisible(hit,currentGameTime,!timers.isEmpty()))continue;
            result.add(new FocusedTarget(candidate,candidate.isInvisible()?INVISIBLE_NAME_MASK:candidate.getName().getString(),timers));
        }
        result.sort(Comparator.comparingLong((FocusedTarget t)->combatHits.get(t.player().getUUID())).reversed());
        if(result.size()>Math.max(1,config.maxTargetsShown))return new ArrayList<>(result.subList(0,Math.max(1,config.maxTargetsShown)));

        return result;
    }

    public void clear() {
        targets.clear();combatHits.clear();
    }

    public List<ActiveEffectTimer> getTimersForPlayer(Player player, long currentGameTime) {
        TargetEffectState state = targets.get(player.getUUID());
        List<ActiveEffectTimer> result = new ArrayList<>();
        if (state != null) result.addAll(state.getActiveTimers(currentGameTime));
        if (player == Minecraft.getInstance().player)
            return CooldownObservations.selfTimers(result,NewwindUtilsConfigManager.get(),currentGameTime);
        return result;
    }

    public void clearPredictedBefore(Player player,EffectKind kind,long cutoff){
        TargetEffectState state=targets.get(player.getUUID());if(state!=null)state.clearPredictedBefore(kind,cutoff);
    }

    private static Player findPlayer(List<? extends Player> players, UUID targetUuid) {
        for (Player player : players) {
            if (player.getUUID().equals(targetUuid)) {
                return player;
            }
        }
        return null;
    }

    private static List<ActiveEffectTimer> filterTimersForMainHud(
            List<ActiveEffectTimer> timers,
            NewwindUtilsConfig config,
            UUID localPlayerUuid
    ) {
        List<ActiveEffectTimer> filtered = new ArrayList<>();
        for (ActiveEffectTimer timer : timers) {
            if ((timer.effectId().startsWith("status:")?config.showOpponentEffects && (config.estimateOpponentEffects || !timer.displayName().startsWith("~")):EffectKind.ofEffect(timer.effectId()).visible(config,false))
                    ) {
                filtered.add(timer);
            }
        }
        return filtered;
    }

    private record ScoredTarget(
            AbstractClientPlayer player,
            TargetEffectState state,
            List<ActiveEffectTimer> timers,
            double score
    ) {
    }

    public record FocusedTarget(
            AbstractClientPlayer player,
            String displayName,
            List<ActiveEffectTimer> timers
    ) {
    }
}
