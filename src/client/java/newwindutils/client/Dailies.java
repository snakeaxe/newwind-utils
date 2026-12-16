package newwindutils.client;
import net.minecraft.client.Minecraft;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/** Sends enabled commands on the configured server (Newwind by default). */
public final class Dailies {
    private static java.util.concurrent.CompletableFuture<Boolean> saving;
    private static Object connection;private static long joined,nextSend,sentAt;private static String pending="",scope="";private static boolean checked;
    public static String server(){var c=Minecraft.getInstance();return c.getCurrentServer()==null?"":c.getCurrentServer().ip;}
    private static String key(String command){var c=Minecraft.getInstance();return server()+"/"+(c.player==null?"":c.player.getUUID())+"/"+command;}
    private static boolean enabled(String command){var c=NewwindUtilsConfigManager.get();return DailyCooldown.shouldRun(command,server(),c.dailiesServer,c.autoDaily,c.giveDailyKudos);}
    public static void notice(String message,boolean overlay){
        if(overlay || Minecraft.getInstance().player==null)return;
        for(String command:new String[]{"daily","like"}){long seconds=DailyCooldown.remaining(command,message);if(seconds<0)continue;
            var c=NewwindUtilsConfigManager.get();c.dailyReadyAt.put(key(command),System.currentTimeMillis()+(seconds+65)*1000);NewwindUtilsConfigManager.save();
            if(pending.equals(command)){pending="";nextSend=System.currentTimeMillis()+5000;}
        }
    }
    public static void retryPaused() {
        var config = NewwindUtilsConfigManager.get();
        for (String command : new String[]{"daily", "like"}) {
            if (enabled(command) && !pending.equals(command)) config.dailyReadyAt.remove(key(command), -1L);
        }
    }
    public static String status(String command){
        if(!enabled(command))return "OFF";long at=NewwindUtilsConfigManager.get().dailyReadyAt.getOrDefault(key(command),0L);
        if(pending.equals(command))return "Reading cooldown...";if(at<0)return "Paused: no cooldown reply";
        return at==0?"Ready to check":AuctionReminderLogic.remaining(Math.max(0,at-System.currentTimeMillis()));
    }
    public static void register(){ClientTickEvents.END_CLIENT_TICK.register(c->{
        long now=System.currentTimeMillis();String realm=key("");
        if(connection!=c.getConnection() || !scope.equals(realm)){connection=c.getConnection();scope=realm;joined=now;pending="";saving=null;nextSend=now+10000;}
        if(c.player==null || c.level==null || c.getConnection()==null || server().isEmpty())return;
        if(!pending.isEmpty()){
            if (!enabled(pending)) {
                pending = "";
                saving = null;
                return;
            }
            if (saving != null) {
                if (!saving.isDone()) return;
                boolean saved = saving.getNow(false);
                saving = null;
                if (!saved || NewwindUtilsConfigManager.get().dailyReadyAt.getOrDefault(key(pending), 0L) != -1L) {
                    pending = "";
                    return;
                }
                sentAt = now;
                send(pending);
                return;
            }
            // Successful claims don't include the remaining time. One follow-up reads the cooldown.
            if(!checked && now-sentAt>=5000){send(pending);checked=true;sentAt=now;return;}
            if(checked && now-sentAt>=10000){pending="";nextSend=now+5000;}
            return;
        }
        if(now<nextSend || now-joined<10000)return;
        var cfg=NewwindUtilsConfigManager.get();
        for(String command:new String[]{"daily","like"}){long ready=cfg.dailyReadyAt.getOrDefault(key(command),0L);
            if(enabled(command) && ready>=0 && now>=ready){
                // Persist a paused state first: reconnects cannot repeat unanswered attempts.
                cfg.dailyReadyAt.put(key(command), -1L);
                saving = NewwindUtilsConfigManager.saveAsync();
                pending = command;
                checked = false;
                break;
            }
        }
    });}
    private static void send(String command){var c=Minecraft.getInstance();if(c.getConnection()!=null)c.getConnection().sendCommand(command.equals("like")?"like SnakeAxe":"daily");}
}
