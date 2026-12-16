package newwindutils.client;
import java.util.*;
import java.util.regex.Pattern;

/** Bounded, session-only queue; never infers a name from an obscured join. */
public final class WelcomeQueue {
    private static final Pattern JOIN=Pattern.compile("^([A-Za-z0-9_]{1,16}) joined the game[.!]?$");
    private record Entry(String name,long at){}
    private final Deque<Entry> pending=new ArrayDeque<>();
    private final Map<String,Long> seen=new HashMap<>();
    public static final int MAX_JOIN_DELAY_SECONDS=60,MAX_COOLDOWN_SECONDS=300;
    private long connectedAt,lastSent=Long.MIN_VALUE/2;
    public void reset(long now){pending.clear();seen.clear();connectedAt=now;lastSent=Long.MIN_VALUE/2;}
    public void clear(){pending.clear();}
    public static String joined(String message){var m=JOIN.matcher(message.replaceAll("§.","").trim());return m.matches()?m.group(1):null;}
    public static String render(String template,String player){return template==null?"":template.replace("{player}",player).trim();}
    public static boolean valid(String template){
        if(template==null || template.isBlank() || !template.contains("{player}"))return false;
        String sample=render(template,"1234567890123456");
        return sample.length()<=256 && !sample.startsWith("/") && sample.codePoints().noneMatch(c->Character.isISOControl(c) || c==167);
    }
    public void join(String message,String self,long now){
        String name=joined(message);if(name==null || name.equalsIgnoreCase(self) || now-connectedAt<10000)return;
        seen.entrySet().removeIf(e->now-e.getValue()>=60000);
        String key=name.toLowerCase(Locale.ROOT);if(seen.containsKey(key) || pending.size()>=5)return;
        seen.put(key,now);pending.addLast(new Entry(name,now));
    }
    public String poll(String template,long now){
        return poll(template,now,3,5);
    }
    public String poll(String template,long now,int joinDelaySeconds,int cooldownSeconds){
        long delay=Math.max(0,Math.min(MAX_JOIN_DELAY_SECONDS,joinDelaySeconds))*1000L;
        long cooldown=Math.max(1,Math.min(MAX_COOLDOWN_SECONDS,cooldownSeconds))*1000L;
        long expiry=Math.max(15000,delay+cooldown+5000);
        while(!pending.isEmpty() && now-pending.peekFirst().at()>expiry)pending.removeFirst();
        if(!valid(template)){pending.clear();return null;}
        if(pending.isEmpty() || now-lastSent<cooldown || now-pending.peekFirst().at()<delay)return null;
        lastSent=now;return render(template,pending.removeFirst().name());
    }
}
