package newwindutils.client;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.protocol.game.ClientboundCooldownPacket;
public final class OmigosTracker {
    private static net.minecraft.client.multiplayer.ClientLevel world;
    private static final Set<UUID> using=new HashSet<>();
    private static final Map<UUID,Long> activated=new HashMap<>();
    private static ItemStack pending=ItemStack.EMPTY;private static long pendingAt;
    public static int duration(boolean upgraded){return upgraded?500:300;}
    public static boolean inRange(double squaredDistance){return squaredDistance>=0 && squaredDistance<=100;}
    public static TrackedWeapon source(ItemStack item){var entry=ItemCatalog.find(item);if(entry==null || !entry.id().equals("halloween_horn_of_omigos"))return null;
        int i=ItemCatalog.heldState(item,entry).upgradeIndex();boolean upgraded=i>=0 && i<entry.upgrades().size() && ItemCatalog.normalize(entry.upgrades().get(i).name()).equals("longerbindduration");
        return new TrackedWeapon(upgraded?"omigos_upgraded":"omigos","Horn of Omigos","bind","Bind",null,null,duration(upgraded),true,TrackedWeapon.TriggerType.USE_ENTITY,TrackedWeapon.SourceMode.HELD_EITHER);
    }
    private static void ensure(Minecraft c){if(world!=c.level){world=c.level;using.clear();activated.clear();pending=ItemStack.EMPTY;}}
    public static void register(){net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player,level,hand)->{var c=Minecraft.getInstance();ensure(c);if(player==c.player && level.isClientSide() && !player.isSpectator()){var s=player.getItemInHand(hand);if(source(s)!=null && !player.getCooldowns().isOnCooldown(s)){pending=s.copy();pendingAt=level.getGameTime();}}return net.minecraft.world.InteractionResult.PASS;});}
    public static void cooldown(ClientboundCooldownPacket packet){var c=Minecraft.getInstance();ensure(c);if(c.player==null || c.level==null || pending.isEmpty() || packet.duration()<=0)return;
        if(c.level.getGameTime()-pendingAt<=10 && c.player.getCooldowns().getCooldownGroup(pending).equals(packet.cooldownGroup())){activate(c.player,pending);pending=ItemStack.EMPTY;}
    }
    private static void activate(Player blower,ItemStack stack){var c=Minecraft.getInstance();if(c.level==null)return;long now=c.level.getGameTime();var source=source(stack);if(source==null || now-activated.getOrDefault(blower.getUUID(),Long.MIN_VALUE/2)<20)return;
        activated.put(blower.getUUID(),now);for(var target:c.level.players())if(target!=blower && target.isAlive() && !target.isSpectator() && inRange(target.distanceToSqr(blower)))NewwindUtilsClient.getTimerManager().startOrRefresh(target,source,blower.getUUID(),now);
    }
    public static void tick(Minecraft c){ensure(c);if(c.level==null || c.player==null)return;Set<UUID> current=new HashSet<>();for(var p:c.level.players())if(p.isAlive() && p.isUsingItem() && source(p.getUseItem())!=null){current.add(p.getUUID());if(!using.contains(p.getUUID()))activate(p,p.getUseItem());}using.clear();using.addAll(current);long now=c.level.getGameTime();activated.values().removeIf(t->now-t>600);if(now-pendingAt>10)pending=ItemStack.EMPTY;}
}
