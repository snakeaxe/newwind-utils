package newwindutils.client;
import java.util.*;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
public final class ReadableJoins {
    private static final TabJoinMatcher matcher=new TabJoinMatcher();
    private static Object connection,level;
    private static final Pattern HIDDEN=Pattern.compile("^#{3,} joined the game[.!]?$"),NAMED=Pattern.compile("^([A-Za-z0-9_]{1,16}) joined the game[.!]?$");
    private static final Pattern HIDDEN_LEFT=Pattern.compile("^#{3,} left the game[.!]?$"),NAMED_LEFT=Pattern.compile("^([A-Za-z0-9_]{1,16}) left the game[.!]?$");
    /** How long a hidden leave message waits for the tab list to drop the player (the server often sends the message first). */
    private static final long LEAVE_WAIT_MS=2000;
    /** Times at which hidden leave messages arrived and are still waiting for a tab match. */
    private static final ArrayDeque<Long> pendingLeaves=new ArrayDeque<>();
    static boolean hiddenJoin(String s){return HIDDEN.matcher(s).matches();}
    static boolean hiddenLeave(String s){return HIDDEN_LEFT.matcher(s).matches();}
    public static void notice(Component message,boolean overlay){if(overlay)return;observe();String plain=message.getString().replaceAll("§.","").trim();
        var named=NAMED.matcher(plain);if(named.matches())matcher.namedJoin(named.group(1));
        var left=NAMED_LEFT.matcher(plain);if(left.matches())matcher.namedLeave(left.group(1));}
    private static Component leftMessage(String name){
        if(name==null)return Component.literal("Hidden player left the game").withStyle(ChatFormatting.GRAY);
        return Component.literal(name).withStyle(ChatFormatting.YELLOW).append(Component.literal(" left the game").withStyle(ChatFormatting.GRAY)).append(Component.literal(" [Tab match]").withStyle(ChatFormatting.DARK_GRAY));
    }
    private static void show(Component message){Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(message);}
    /** Prints waiting leave messages once the tab list tells us who left, or as "Hidden player" after the wait runs out. */
    private static void flushLeaves(){
        long now=now();
        while(!pendingLeaves.isEmpty()){
            String name=matcher.matchLeave(now);
            if(name!=null){pendingLeaves.poll();show(leftMessage(name));continue;}
            if(now-pendingLeaves.peek()<LEAVE_WAIT_MS)return;
            pendingLeaves.poll();show(leftMessage(null));
        }
    }
    private static long now(){return System.nanoTime()/1_000_000;}
    private static void observe(){var c=Minecraft.getInstance();var net=c.getConnection();if(connection!=net || level!=c.level){matcher.reset();connection=net;level=c.level;}
        if(net==null || c.level==null || c.player==null){pendingLeaves.clear();return;}
        Map<UUID,String> players=new HashMap<>();for(var info:net.getListedOnlinePlayers()){var p=info.getProfile();if(!p.id().equals(c.player.getUUID()))players.put(p.id(),p.name());}matcher.observe(players,now());
        if(!NewwindUtilsConfigManager.get().readableObscuraJoins)matcher.discard();
    }
    public static void register(){ClientTickEvents.END_CLIENT_TICK.register(c->{observe();if(c.player!=null)flushLeaves();});
    // Hidden leaves are held back briefly and re-printed with the name, because the tab list usually updates after the message.
    ClientReceiveMessageEvents.ALLOW_GAME.register((message,overlay)->{
        if(overlay || !NewwindUtilsConfigManager.get().readableObscuraJoins)return true;
        if(!hiddenLeave(message.getString().replaceAll("§.","").trim()))return true;
        observe();pendingLeaves.add(now());flushLeaves();return false;
    });
    ClientReceiveMessageEvents.MODIFY_GAME.register((message,overlay)->{

        if(overlay)return message;observe();String plain=message.getString().replaceAll("§.","").trim();
        var named=NAMED.matcher(plain);if(named.matches()){matcher.namedJoin(named.group(1));return message;}
        if(!NewwindUtilsConfigManager.get().readableObscuraJoins || !hiddenJoin(plain))return message;
        String name=matcher.match(now());
        if(name==null)return
 Component.literal("Hidden player joined the game").withStyle(ChatFormatting.GRAY);
        return Component.literal(name).withStyle(ChatFormatting.YELLOW).append(Component.literal(" joined the game").withStyle(ChatFormatting.GRAY)).append(Component.literal(" [Tab match]").withStyle(ChatFormatting.DARK_GRAY));
    });}
}
