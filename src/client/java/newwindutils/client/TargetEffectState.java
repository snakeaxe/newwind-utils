package newwindutils.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class TargetEffectState {
    private final UUID targetUuid;
    private String lastKnownName;
    private final Map<String, ActiveEffectTimer> activeTimers = new LinkedHashMap<>();

    public TargetEffectState(UUID targetUuid, String lastKnownName) {
        this.targetUuid = targetUuid;
        this.lastKnownName = lastKnownName;
    }

    public UUID getTargetUuid() {
        return targetUuid;
    }

    public String getLastKnownName() {
        return lastKnownName;
    }

    public void setLastKnownName(String lastKnownName) {
        this.lastKnownName = lastKnownName;
    }

    public void startOrRefresh(TrackedWeapon weapon, UUID appliedByUuid, long currentGameTime) {
        String effectId = weapon.effectId();
        long newExpiresAt = currentGameTime + weapon.durationTicks();

        ActiveEffectTimer existing = activeTimers.get(effectId);
        if (existing != null && existing.expiresAtGameTime() > newExpiresAt) {
            return;
        }

        activeTimers.put(
                effectId,
                new ActiveEffectTimer(
                        effectId,
                        weapon.effectDisplayName(),
                        weapon.durationTicks(),
                        newExpiresAt,
                        appliedByUuid
                )
        );
    }

    public void clearPredictedBefore(EffectKind kind,long cutoff){
        activeTimers.values().removeIf(t->EffectKind.ofEffect(t.effectId())==kind && t.expiresAtGameTime()-t.durationTicks()<=cutoff);
    }

    private final java.util.Map<String,Long> statusAuthority=new java.util.HashMap<>();
    private record StatusSource(java.util.UUID player,long tick){}
    private final java.util.Map<String,StatusSource> statusSources=new java.util.HashMap<>();
    public void noteStatusSource(String id,java.util.UUID source,long now){statusSources.put(id,new StatusSource(source,now));}
    public java.util.UUID recentStatusSource(String id,long now){var source=statusSources.get(id);return source!=null && now>=source.tick() && now-source.tick()<=8?source.player():null;}
    public void noteStatusAuthority(String id,long now){statusAuthority.put(id,now);}
    public boolean recentStatusAuthority(String id,long now){Long tick=statusAuthority.get(id);return tick!=null && now>=tick && now-tick<=8;}
    public boolean hasRecentStatusAuthority(long now){return statusAuthority.values().stream().anyMatch(tick->now>=tick && now-tick<=8);}
    public void putExact(ActiveEffectTimer timer){activeTimers.put(timer.effectId(),timer);}
    public void removeEffect(String id){activeTimers.remove(id);}
    public void clearUnobservedPermanentStatuses(){activeTimers.values().removeIf(timer->timer.effectId().startsWith("status:") && timer.durationTicks()==Integer.MAX_VALUE);}
    public void tick(long currentGameTime) {
        Iterator<ActiveEffectTimer> iterator = activeTimers.values().iterator();
        while (iterator.hasNext()) {
            ActiveEffectTimer timer = iterator.next();
            if (timer.remainingTicks(currentGameTime) <= 0) {
                iterator.remove();
            }
        }
    }

    public boolean isEmpty() {
        return activeTimers.isEmpty();
    }

    public List<ActiveEffectTimer> getActiveTimers(long currentGameTime) {
        List<ActiveEffectTimer> result = new ArrayList<>();

        for (ActiveEffectTimer timer : activeTimers.values()) {
            if (timer.remainingTicks(currentGameTime) > 0) {
                result.add(timer);
            }
        }

        result.sort(Comparator.comparingInt(timer -> timer.remainingTicks(currentGameTime)));
        return result;
    }
}
