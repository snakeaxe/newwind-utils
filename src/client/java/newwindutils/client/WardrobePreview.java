package newwindutils.client;

import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;

/** UI-only entities still require a render ID in Minecraft 26.3. Never added to a level. */
public final class WardrobePreview {
    private static final AtomicInteger NEXT_ID=new AtomicInteger(-1000000);
    private WardrobePreview(){}
    static void assignId(Entity entity){entity.setId(NEXT_ID.getAndDecrement());}
    public static net.minecraft.client.player.RemotePlayer player(net.minecraft.client.multiplayer.ClientLevel level,com.mojang.authlib.GameProfile profile){
        var player=new net.minecraft.client.player.RemotePlayer(level,profile);
        assignId(player);player.setNoGravity(true);
        return player;
    }
    public static ArmorStand create(Level level){
        ArmorStand stand=new ArmorStand(level,0,0,0);
        assignId(stand);
        stand.setShowArms(true);stand.setNoBasePlate(true);stand.setNoGravity(true);
        return stand;
    }
}
