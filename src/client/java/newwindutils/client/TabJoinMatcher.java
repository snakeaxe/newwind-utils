package newwindutils.client;
import java.util.*;
/** Conservative, short-lived correlation. Never treats timing as a confirmed identity. */
public final class TabJoinMatcher {
    private Map<UUID,String> previous=new HashMap<>();
    private final Map<UUID,Long> removed=new HashMap<>();
    private final Map<UUID,Candidate> candidates=new LinkedHashMap<>();
    /** Players who just disappeared from the tab list: candidates for a hidden "left the game" message. */
    private final Map<UUID,Candidate> leaves=new LinkedHashMap<>();
    private record Candidate(String name,long time){}
    private long initialized=-1;
    public void reset(){previous.clear();removed.clear();candidates.clear();leaves.clear();initialized=-1;}
    public void observe(Map<UUID,String> players,long now){
        if(initialized<0){initialized=now;previous=new HashMap<>(players);return;}
        candidates.entrySet().removeIf(e->now-e.getValue().time()>3000 || !players.containsKey(e.getKey()));
        leaves.entrySet().removeIf(e->now-e.getValue().time()>3000 || players.containsKey(e.getKey()));
        for(var e:previous.entrySet())if(!players.containsKey(e.getKey())){
            removed.put(e.getKey(),now);
            if(e.getValue().matches("[A-Za-z0-9_]{1,16}"))leaves.put(e.getKey(),new Candidate(e.getValue(),now));
        }
        for(var e:players.entrySet())if(!previous.containsKey(e.getKey()) && now-initialized>=10000 && now-removed.getOrDefault(e.getKey(),Long.MIN_VALUE/2)>10000 && e.getValue().matches("[A-Za-z0-9_]{1,16}"))candidates.put(e.getKey(),new Candidate(e.getValue(),now));
        removed.values().removeIf(t->now-t>10000);previous=new HashMap<>(players);
    }
    public String match(long now){candidates.values().removeIf(c->now-c.time()>3000);String result=candidates.size()==1?candidates.values().iterator().next().name():null;candidates.clear();return result;}
    public void namedJoin(String name){candidates.values().removeIf(c->c.name().equalsIgnoreCase(name));}
    /** The one player who left the tab list in the last 3 seconds, or null when none or several did. Consumes the match. */
    public String matchLeave(long now){
        leaves.values().removeIf(c->now-c.time()>3000);
        if(leaves.size()!=1)return null;
        String name=leaves.values().iterator().next().name();leaves.clear();return name;
    }
    /** True while at least one recent tab removal could still be matched. */
    public boolean hasLeaveCandidates(long now){leaves.values().removeIf(c->now-c.time()>3000);return !leaves.isEmpty();}
    public void namedLeave(String name){leaves.values().removeIf(c->c.name().equalsIgnoreCase(name));}
    public void discard(){candidates.clear();leaves.clear();}

}
