package newwindutils.client;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;

/** Observe original server messages for features without hiding any chat. */
public final class ChatMessageObservers {
    private ChatMessageObservers(){}
    public static void register(){
        ClientReceiveMessageEvents.ALLOW_GAME.register((message,overlay)->{
            newwindutils.client.dungeons.DungeonStatsClient.receive(message,overlay);
            Dailies.notice(message.getString(),overlay);
            TrollVotes.notice(message.getString(),overlay);
            AutoWelcome.notice(message.getString(),overlay);
            TurkeyAlerts.notice(message.getString(),overlay);
            ReadableJoins.notice(message,overlay);
            return true;
        });
        ClientReceiveMessageEvents.ALLOW_CHAT.register((message,signed,sender,type,time)->{
            if(sender==null)newwindutils.client.dungeons.DungeonStatsClient.receiveChat(message);
            return true;
        });
    }
}
