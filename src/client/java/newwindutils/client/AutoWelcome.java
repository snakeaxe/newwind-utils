package newwindutils.client;
import net.minecraft.client.Minecraft;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class AutoWelcome {
    private static final WelcomeQueue queue=new WelcomeQueue();
    private static Object connection;
    private static long now(){return System.nanoTime()/1_000_000;}
    private static void observe(){var c=Minecraft.getInstance();if(connection!=c.getConnection()){connection=c.getConnection();queue.reset(now());}}
    public static void clear(){queue.clear();}
    public static void notice(String message,boolean overlay){
        observe();var c=Minecraft.getInstance();if(overlay || c.player==null || c.level==null || !NewwindUtilsConfigManager.get().autoWelcomeEnabled)return;
        var cfg=NewwindUtilsConfigManager.get();if(WelcomeNames.allowed(WelcomeQueue.joined(message),cfg.welcomeWhitelistOnly,cfg.welcomeWhitelist,cfg.welcomeBlacklist))queue.join(message,c.player.getGameProfile().name(),now());
    }
    public static void register(){ClientTickEvents.END_CLIENT_TICK.register(c->{
        observe();var cfg=NewwindUtilsConfigManager.get();
        if(c.player==null || c.level==null || c.getConnection()==null || !cfg.autoWelcomeEnabled){queue.clear();return;}
        String text=queue.poll(cfg.autoWelcomeMessage,now(),cfg.welcomeJoinDelaySeconds,cfg.welcomeCooldownSeconds);
        if(text!=null)c.getConnection().sendChat(text);
    });}
}
