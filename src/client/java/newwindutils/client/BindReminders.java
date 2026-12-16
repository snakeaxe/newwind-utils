package newwindutils.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import java.util.*;
public final class BindReminders {
    private static final BindReminderLogic logic=new BindReminderLogic();private static ClientLevel session;
    private static List<String> popup=List.of();private static long shownAt;private static boolean previewOnly;
    private BindReminders(){}
    public static void preview(){session=Minecraft.getInstance().level;logic.clear();previewOnly=true;popup=List.of("Bind ExamplePlayer");shownAt=System.nanoTime();Minecraft.getInstance().gui.setScreen(null);}
    public static void tick(Minecraft client){
        var c=NewwindUtilsConfigManager.get();
        if(session!=client.level){session=client.level;logic.clear();popup=List.of();previewOnly=false;}
        if(previewOnly){if((System.nanoTime()-shownAt)/1_000_000_000.0<c.bindReminderPopupSeconds)return;previewOnly=false;popup=List.of();}
        if(client.player==null || client.level==null || !client.player.isAlive() || !c.bindRemindersEnabled || client.gui.screen()!=null){logic.clear();if(!c.bindRemindersEnabled)popup=List.of();return;}
        long now=client.level.getGameTime();var eye=client.player.getEyePosition();var look=client.player.getViewVector(1).normalize();
        AbstractClientPlayer selected=null;List<ActiveEffectTimer> timers=List.of();double best=-Double.MAX_VALUE;
        for(var candidate:client.level.players()){
            if(candidate==client.player || !candidate.isAlive() || candidate.isRemoved() || !client.player.hasLineOfSight(candidate))continue;
            var values=NewwindUtilsClient.getTimerManager().getTimersForPlayer(candidate,now);
            if(values.isEmpty() && !candidate.getUUID().equals(logic.target()))continue;
            var offset=candidate.getEyePosition().subtract(eye);double distance=offset.length();if(distance<0.01 || distance>c.focusMaxDistance)continue;
            double dot=look.dot(offset.normalize());if(dot<c.focusMinDot)continue;double score=dot*100-distance*c.focusDistanceWeight;
            if(score>best){best=score;selected=candidate;timers=values;}
        }
        var messages=logic.observe(selected==null?null:selected.getUUID(),selected==null?"Opponent":selected.isInvisible()?"Opponent":selected.getName().getString(),timers,now,c);
        if(!messages.isEmpty()){
            if(messages.size()<=2)popup=messages;else popup=List.of(String.join(" / ",messages.subList(0,2)),String.join(" / ",messages.subList(2,messages.size())));
            shownAt=System.nanoTime();
        }
    }
    public static void render(GuiGraphicsExtractor g,DeltaTracker delta){
        var client=Minecraft.getInstance();if(client.player==null || client.level==null || client.gui.screen()!=null || client.gui.hud.isHidden() || popup.isEmpty())return;
        var c=NewwindUtilsConfigManager.get();double age=(System.nanoTime()-shownAt)/1_000_000_000.0;double alpha=BindReminderLogic.opacity(age,c.bindReminderPopupSeconds);if(alpha<=0.03)return;
        int width=client.getWindow().getGuiScaledWidth(),height=client.getWindow().getGuiScaledHeight();
        float top=height*c.bindReminderYPercent/100F;
        ReminderAppearance.draw(g,client.font,c,popup,width/2F,top,(int)(width*0.82),Math.max(1,height-(int)top-8),alpha);
    }
}
