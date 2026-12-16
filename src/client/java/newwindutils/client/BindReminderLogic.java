package newwindutils.client;
import java.util.*;
/** Once per observed bind/status expiry; HUD visibility does not control reminder tracking. */
public final class BindReminderLogic {
    private UUID target;
    private final Map<String,Long> history=new HashMap<>(),expiry=new LinkedHashMap<>();
    private final Map<String,String> labels=new HashMap<>();
    public UUID target(){return target;}
    private void clearFocus(){target=null;expiry.clear();labels.clear();}
    public void clear(){clearFocus();history.clear();}
    private static String key(ActiveEffectTimer timer,NewwindUtilsConfig c){
        if(timer.effectId().startsWith("status:"))return timer.effectId();
        var kind=EffectKind.ofEffect(timer.effectId());
        return kind!=EffectKind.OTHER?kind.id:c.bindReminderRules.containsKey(timer.effectId())?timer.effectId():null;
    }
    private static String label(ActiveEffectTimer timer){
        var kind=EffectKind.ofEffect(timer.effectId());
        return switch(kind){case BIND->"Bind";case GAPPLE->"Gapple";case ELYTRA->"Elytra";case FOOD->"Food";default->timer.displayName().replaceFirst("^~","");};
    }
    public List<String> observe(UUID player,String name,List<ActiveEffectTimer> timers,long now,NewwindUtilsConfig c){
        if(!c.bindRemindersEnabled){clear();return List.of();}
        history.values().removeIf(end->now>end+40);
        if(player==null){clearFocus();return List.of();}
        if(!player.equals(target)){clearFocus();target=player;}
        Set<String> seen=new HashSet<>();
        for(var timer:timers){
            String key=key(timer,c);if(key==null)continue;seen.add(key);
            if(key.startsWith("status:") && timer.displayName().startsWith("~") && !c.estimateOpponentEffects){expiry.remove(key);labels.remove(key);continue;}
            if(timer.durationTicks()==Integer.MAX_VALUE){expiry.remove(key);continue;}
            expiry.put(key,timer.expiresAtGameTime());labels.put(key,label(timer));
        }
        // A received early clear is an effect ending now, not a stale countdown to its old expiry.
        for(String key:new ArrayList<>(expiry.keySet()))if(key.startsWith("status:") && !seen.contains(key) && expiry.get(key)>now)expiry.put(key,now);
        List<String> messages=new ArrayList<>();long lead=Math.round(c.bindReminderLeadSeconds*20);
        for(var entry:expiry.entrySet()){
            String key=entry.getKey();long end=entry.getValue();var rule=c.bindReminderRules.get(key);Long prior=history.get(player+":"+key);
            if(rule!=null && rule.enabled && now>=end-lead && now<=end+10 && (prior==null || end>prior)){
                messages.add(rule.format(name,labels.getOrDefault(key,key)));history.put(player+":"+key,end);
            }
        }
        expiry.entrySet().removeIf(e->now>e.getValue()+20);return List.copyOf(new LinkedHashSet<>(messages));
    }
    public static double opacity(double age,double duration){if(age<0 || age>=duration)return 0;return Math.min(1,age/0.08)*Math.min(1,(duration-age)/Math.max(0.1,duration*0.55));}
}
