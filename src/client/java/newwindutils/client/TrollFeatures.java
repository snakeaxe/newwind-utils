package newwindutils.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Troll tab: Auto GG after a kill or death ({@link TrollVotes} does /like and /dislike).
 * Everything goes through one send queue with a small human-looking delay and a minimum gap, so it can never spam.
 */
public final class TrollFeatures {
    public enum Outcome { WIN, LOSE }
    private record Pending(String text,boolean command,long due){}

    /** Minimum time between any two things this class sends. */
    static final long MIN_GAP_MS=1500;
    private static final Pattern NAME=Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final ArrayDeque<Pending> queue=new ArrayDeque<>();
    private static long lastSent,lastGg;
    private static Object connection;

    private TrollFeatures(){}

    // ---------------------------------------------------------------- pure helpers (regression-tested)

    /** Chat lines ("[Rank] Name: ..." or "<Name> ...") are never death messages, even if they say "by". */
    private static final Pattern CHAT_LINE=Pattern.compile("^(?:\\[[^\\]]*\\]\\s*)*(?:<[A-Za-z0-9_]{1,16}>|[A-Za-z0-9_]{1,16}\\s*[:»])");
    private static final Pattern BY=Pattern.compile("(?i)\\sby\\s");
    /** First player-name-looking word, skipping [rank] tags and symbols. */
    private static String firstName(String s){
        for(String w:s.replaceAll("\\[[^\\]]*\\]"," ").split("[^A-Za-z0-9_]+"))if(NAME.matcher(w).matches())return w;
        return null;
    }
    /**
     * Death messages read "VICTIM ... by KILLER ...whatever": WIN when I am the killer, LOSE when I am the victim,
     * null for anything else (other people's fights, deaths without a killer, chat).
     */
    static Outcome outcome(String plain,String me){
        var f=fight(plain);
        if(f==null||me==null||me.isEmpty())return null;
        if(f[0].equalsIgnoreCase(me))return Outcome.LOSE;
        if(f[1].equalsIgnoreCase(me))return Outcome.WIN;
        return null;
    }
    /** {victim, killer} from a death message, or null. */
    static String[] fight(String plain){
        if(plain==null)return null;
        String s=plain.trim();
        if(CHAT_LINE.matcher(s).find())return null;
        var by=BY.matcher(s);
        if(!by.find())return null;
        String victim=firstName(s.substring(0,by.start())),killer=firstName(s.substring(by.end()));
        if(victim==null||killer==null||victim.equalsIgnoreCase(killer))return null;
        return new String[]{victim,killer};
    }

    // ---------------------------------------------------------------- runtime

    private static long now(){return System.currentTimeMillis();}
    private static String me(){var p=Minecraft.getInstance().player;return p==null?"":p.getGameProfile().name();}
    private static boolean online(String name){
        var net=Minecraft.getInstance().getConnection();
        if(net==null)return false;
        for(var info:net.getListedOnlinePlayers())if(info.getProfile().name().equalsIgnoreCase(name))return true;
        return false;
    }
    private static void enqueue(String text,boolean command,long delay){if(queue.size()<8)queue.add(new Pending(text,command,now()+delay));}

    private static void game(String plain){
        var c=NewwindUtilsConfigManager.get();
        if(c.trollGgEnabled){
            var result=outcome(plain,me());
            // Only fights against real players: "slain by Zombie" is not a GG.
            if(result!=null&&!online(fight(plain)[result==Outcome.WIN?0:1]))result=null;
            if(result!=null&&now()-lastGg>=c.trollGgCooldownSeconds*1000L){
                String text=(result==Outcome.WIN?c.trollGgWinMessage:c.trollGgLoseMessage);
                if(text!=null&&!text.isBlank()&&!text.trim().startsWith("/")){lastGg=now();enqueue(text.trim(),false,800);}
            }
        }
    }

    public static void register(){
        ClientReceiveMessageEvents.ALLOW_GAME.register((message,overlay)->{
            if(!overlay&&Minecraft.getInstance().player!=null)game(message.getString().replaceAll("§.","").trim());
            return true;
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(connection!=c.getConnection()){connection=c.getConnection();queue.clear();}
            if(c.player==null||c.getConnection()==null){queue.clear();return;}
            var next=queue.peek();
            if(next==null||now()<next.due()||now()-lastSent<MIN_GAP_MS)return;
            queue.poll();lastSent=now();
            if(next.command())c.getConnection().sendCommand(next.text());else c.getConnection().sendChat(next.text());
        });
    }

}
