package newwindutils.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import java.util.UUID;

/** Confirmed regular Vigil multiplier; the Longer Weapon Effects upgrade is not calibrated. */
public final class VigilEffects {
    public static final double BASE_MULTIPLIER=1.5;
    private VigilEffects(){}
    public static boolean appliesTo(TrackedWeapon source){
        return source.triggerType()==TrackedWeapon.TriggerType.MELEE_HIT && source.isHeldSource()
                && (source.id().startsWith("stasis") || source.id().startsWith("insipid"));
    }
    public static TrackedWeapon scale(TrackedWeapon source,boolean wearingVigil){
        if(!wearingVigil || !appliesTo(source))return source;
        return new TrackedWeapon(source.id(),source.displayName(),source.effectId(),source.effectDisplayName(),source.requiredCustomModelData(),source.requiredLoreLine(),
                Math.max(1,(int)Math.round(source.durationTicks()*BASE_MULTIPLIER)),source.enabled(),source.triggerType(),source.sourceMode());
    }
    public static boolean wornBy(UUID actor){
        var client=Minecraft.getInstance();if(actor==null || client.level==null)return false;
        for(var player:client.level.players())if(player.getUUID().equals(actor)){
            var entry=ItemCatalog.find(player.getItemBySlot(EquipmentSlot.HEAD));return entry!=null && entry.id().equals("anniversary_vigil");
        }
        return false;
    }
}
