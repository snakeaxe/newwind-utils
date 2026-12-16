package newwindutils.client;
import java.util.*;
public final class OpponentEffectPolicy {
    public record Spec(String id,String label,int ticks,int amplifier){}
    private OpponentEffectPolicy(){}
    public static boolean ocharisFood(String id,String upgrade){return id.equals("thanksgiving_ocharis") && ItemCatalog.normalize(upgrade).contains("bindsallfood");}
    public static boolean transfersArrows(String identity,boolean edict,boolean transmits){String key=ItemCatalog.normalize(identity);return !key.contains("chirop") && (!edict || transmits);}
    public static List<Spec> melee(String identity,String upgrade,NewwindUtilsConfig c){
        String id=ItemCatalog.normalize(identity),up=ItemCatalog.normalize(upgrade);
        if(id.contains("stylite"))return up.contains("longerweakness")?List.of():List.of(new Spec("minecraft:weakness","Weakness",60,-1));
        if(id.contains("peristal"))return List.of(new Spec("minecraft:poison","Poison",up.contains("longerpoisoneffect")?c.peristalUpgradedPoisonTicks:c.peristalPoisonTicks,-1));
        if(id.contains("grimreaper"))return List.of(new Spec("minecraft:wither","Wither",c.grimWitherTicks,-1));
        if(id.contains("exodian"))return List.of(new Spec("minecraft:wither","Wither",c.exodianWitherTicks,-1));return List.of();
    }
    public static void record(TargetEffectState state,String id,String label,int duration,UUID source,boolean exact,long now){
        String key="status:"+id;
        if(!exact && duration>0 && source!=null)state.noteStatusSource(key,source,now);
        var previous=state.getActiveTimers(now).stream().filter(t->t.effectId().equals(key)).findFirst().orElse(null);
        if(exact){state.noteStatusAuthority(key,now);if(source==null)source=state.recentStatusSource(key,now);}
        else if(state.recentStatusAuthority(key,now)){
            if(previous!=null && duration>0 && source!=null)state.putExact(new ActiveEffectTimer(previous.effectId(),previous.displayName(),previous.durationTicks(),previous.expiresAtGameTime(),source));
            return;
        }
        if(!exact && previous!=null && !previous.displayName().startsWith("~"))return;
        if(duration<=0){state.removeEffect(key);return;}
        long end=now+(long)duration;
        if(!exact && previous!=null && previous.expiresAtGameTime()>end){end=previous.expiresAtGameTime();duration=Math.max(duration,previous.durationTicks());label=previous.displayName().substring(1);}
        state.putExact(new ActiveEffectTimer(key,(exact?"":"~")+label,duration,end,source));
    }
    public static String time(ActiveEffectTimer timer,long now,int decimals){return timer.effectId().startsWith("status:") && timer.durationTicks()==Integer.MAX_VALUE?"∞":String.format(Locale.US,"%."+decimals+"fs",timer.remainingSeconds(now));}
}
