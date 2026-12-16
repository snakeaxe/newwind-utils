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
    static boolean hiddenJoin(String s){return HIDDEN.matcher(s).matches();}
    public static void notice(Component message,boolean overlay){if(overlay)return;observe();var named=NAMED.matcher(message.getString().replaceAll("§.","").trim());if(named.matches())matcher.namedJoin(named.group(1));}
    private static long now(){return System.nanoTime()/1_000_000;}
    private static void observe(){var c=Minecraft.getInstance();var net=c.getConnection();if(connection!=net || level!=c.level){matcher.reset();connection=net;level=c.level;}
        if(net==null || c.level==null || c.player==null)return;
        Map<UUID,String> players=new HashMap<>();for(var info:net.getListedOnlinePlayers()){var p=info.getProfile();if(!p.id().equals(c.player.getUUID()))players.put(p.id(),p.name());}matcher.observe(players,now());
        if(!NewwindUtilsConfigManager.get().readableObscuraJoins)matcher.discard();
    }
    public static void register(){ClientTickEvents.END_CLIENT_TICK.register(c->observe());ClientReceiveMessageEvents.MODIFY_GAME.register((message,overlay)->{
        if(overlay)return message;observe();String plain=message.getString().replaceAll("§.","").trim();
        var named=NAMED.matcher(plain);if(named.matches()){matcher.namedJoin(named.group(1));return message;}
        if(!NewwindUtilsConfigManager.get().readableObscuraJoins || !hiddenJoin(plain))return message;
        String name=matcher.match(now());
        if(name==null)return Component.literal("Hidden player joined the game").withStyle(ChatFormatting.GRAY);
        return Component.literal(name).withStyle(ChatFormatting.YELLOW).append(Component.literal(" joined the game").withStyle(ChatFormatting.GRAY)).append(Component.literal(" [Tab match]").withStyle(ChatFormatting.DARK_GRAY));
    });}
}
