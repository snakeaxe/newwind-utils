package newwindutils.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Auto /like and /dislike for the names on the Troll tab lists. Works like Dailies: it sends the command, then sends it
 * once more so the server answers with the time left, stores that, and waits until it runs out. Players may be offline.
 */
public final class TrollVotes {
    /** Wait after joining before the first command, so Dailies (10s) goes first and their replies don't mix. */
    private static final long START_DELAY_MS=20000;
    /** Retry time when the server never told us a cooldown (e.g. an unknown name). */
    static final long NO_REPLY_RETRY_MS=60*60*1000L;
    private static final Pattern UNITS=Pattern.compile("(?i)(\\d+)\\s*(days?|hours?|hrs?|minutes?|mins?|seconds?|secs?|[dhms])\\b");
    private static final Pattern COOLDOWN_WORDS=Pattern.compile("(?i)cooldown|wait|again in|remaining|left");

    private static Object connection;
    private static long joined,nextSend,sentAt;
    private static String pending,scope="";
    private static boolean checked;

    private TrollVotes(){}

    /** Seconds in a cooldown reply such as "You can like again in 23h 59m 10s"; -1 when it isn't one. */
    static long cooldownSeconds(String message){
        String text=message.replaceAll("§.","").trim();
        if(!COOLDOWN_WORDS.matcher(text).find())return -1;
        var m=UNITS.matcher(text);long seconds=0;boolean found=false;
        try{
            while(m.find()){
                long n=Long.parseLong(m.group(1));char unit=Character.toLowerCase(m.group(2).charAt(0));
                seconds=Math.addExact(seconds,Math.multiplyExact(n,switch(unit){case 'd'->86400;case 'h'->3600;case 'm'->60;default->1;}));found=true;
            }
        }catch(ArithmeticException|NumberFormatException e){return -1;}
        return found&&seconds<=7L*86400?seconds:-1;
    }
    /** Commands to keep running, in order: dislikes first; a name on both lists is only disliked. */
    static List<String> commands(NewwindUtilsConfig c){
        List<String> out=new ArrayList<>();
        var dislikes=WelcomeNames.parse(c.trollDislikeList);
        if(c.trollDislikeEnabled)for(String n:dislikes)out.add("dislike "+n);
        if(c.trollLikeEnabled)for(String n:WelcomeNames.parse(c.trollLikeList))if(!dislikes.contains(n))out.add("like "+n);
        return out;
    }

    private static String key(String command){
        var c=Minecraft.getInstance();
        return Dailies.server()+"/"+(c.player==null?"":c.player.getUUID())+"/"+command.toLowerCase(Locale.ROOT);
    }
    private static boolean onNewwind(){return DailyCooldown.matchesServer(Dailies.server(),NewwindUtilsConfigManager.get().dailiesServer);}

    /** Status text for the settings page: "Ready", "Sending...", or the time left. */
    public static String status(String command){
        var cfg=NewwindUtilsConfigManager.get();
        if(command.equalsIgnoreCase(pending))return "Sending...";
        long at=cfg.trollVoteReadyAt.getOrDefault(key(command),0L);
        long left=at-System.currentTimeMillis();
        return left<=0?"Ready":AuctionReminderLogic.remaining(left);
    }

    public static void notice(String message,boolean overlay){
        if(overlay||pending==null||Minecraft.getInstance().player==null)return;
        for(String daily:DailyCooldown.COMMANDS)if(DailyCooldown.remaining(daily,message)>=0)return; // a Dailies reply, not ours
        long seconds=cooldownSeconds(message);
        if(seconds<0)return;
        var cfg=NewwindUtilsConfigManager.get();
        long now=System.currentTimeMillis();
        cfg.trollVoteReadyAt.put(key(pending),now+(seconds+65)*1000);
        NewwindUtilsConfigManager.save();
        pending=null;nextSend=now+5000;
    }

    public static void register(){ClientTickEvents.END_CLIENT_TICK.register(c->{
        long now=System.currentTimeMillis();String realm=key("");
        if(connection!=c.getConnection()||!scope.equals(realm)){connection=c.getConnection();scope=realm;joined=now;pending=null;nextSend=now+START_DELAY_MS;}
        if(c.player==null||c.level==null||c.getConnection()==null||!onNewwind())return;
        var cfg=NewwindUtilsConfigManager.get();
        if(pending!=null){
            // A successful like says nothing about time, so one follow-up reads the cooldown.
            if(!checked&&now-sentAt>=5000){send(pending);checked=true;sentAt=now;return;}
            if(checked&&now-sentAt>=10000){
                cfg.trollVoteReadyAt.put(key(pending),now+NO_REPLY_RETRY_MS);NewwindUtilsConfigManager.save();
                pending=null;nextSend=now+5000;
            }
            return;
        }
        if(now<nextSend||now-joined<START_DELAY_MS)return;
        for(String command:commands(cfg)){
            if(now<cfg.trollVoteReadyAt.getOrDefault(key(command),0L))continue;
            // Store a retry time first, so a reconnect can't repeat an unanswered attempt right away.
            cfg.trollVoteReadyAt.put(key(command),now+NO_REPLY_RETRY_MS);NewwindUtilsConfigManager.save();
            pending=command;checked=false;sentAt=now;send(command);
            return;
        }
    });}
    private static void send(String command){var c=Minecraft.getInstance();if(c.getConnection()!=null)c.getConnection().sendCommand(command);}
}
