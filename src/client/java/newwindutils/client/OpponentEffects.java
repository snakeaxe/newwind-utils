package newwindutils.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import java.util.*;

/** Packet-confirmed durations preferred; locally attributed hit estimates are explicitly marked ~. */
public final class OpponentEffects {
    private record Attempt(List<OpponentEffectPolicy.Spec> effects,long tick,boolean beam,boolean allFood){}
    private record Melee(int target,String identity,String upgrade,long tick,int hurt){}
    private static ClientLevel session;
    private static Attempt attempt,draw;
    private static boolean using;
    private static final Map<Integer,Attempt> arrows=new HashMap<>();
    private static final Map<Integer,Melee> melee=new HashMap<>();
    private OpponentEffects(){}
    private static void ensure(Minecraft client){if(session!=client.level){session=client.level;attempt=null;draw=null;using=false;arrows.clear();melee.clear();}}
    public static String identity(ItemStack weapon){
        var name=weapon.get(DataComponents.ITEM_NAME);var cooldown=weapon.get(DataComponents.USE_COOLDOWN);var model=weapon.get(DataComponents.CUSTOM_MODEL_DATA);
        String group=cooldown==null?"":cooldown.cooldownGroup().map(Object::toString).orElse("");
        String stable=(name==null?"":name.getString())+" "+group+" "+(model==null?"":model.toString());
        return group.isBlank()?stable+" "+weapon.getHoverName().getString():stable;
    }
    private static String upgrade(ItemStack weapon,ItemCatalog.Entry entry){
        if(entry==null){var lore=weapon.get(DataComponents.LORE);return lore==null?"":String.join(" ",lore.lines().stream().map(c->c.getString()).toList());}
        int index=ItemCatalog.heldState(weapon,entry).upgradeIndex();return index<0?"":entry.upgrades().get(index).name();
    }
    private static Attempt capture(Minecraft client,ItemStack weapon){
        if(!weapon.is(Items.BOW) && !weapon.is(Items.CROSSBOW))return null;
        var entry=ItemCatalog.find(weapon);String id=identity(weapon)+(entry==null?"":" "+entry.id());String up=upgrade(weapon,entry);
        boolean edict=ItemCatalog.normalize(id).contains("edict");
        if(!OpponentEffectPolicy.transfersArrows(id,edict,ItemCatalog.normalize(up).contains("transmitsarroweffects")))return null;
        ItemStack arrow=ItemStack.EMPTY;var charged=weapon.get(DataComponents.CHARGED_PROJECTILES);
        if(charged!=null && !charged.isEmpty())arrow=charged.itemCopies().findFirst().orElse(ItemStack.EMPTY);
        if(arrow.isEmpty())arrow=client.player.getProjectile(weapon);
        return new Attempt(specsFromArrow(arrow,NewwindUtilsConfigManager.get().arrowStatusTimeMultiplier),client.level.getGameTime(),edict,entry!=null && OpponentEffectPolicy.ocharisFood(entry.id(),up));
    }
    static List<OpponentEffectPolicy.Spec> specsFromArrow(ItemStack arrow,double multiplier){
        List<OpponentEffectPolicy.Spec> specs=new ArrayList<>();var contents=arrow.get(DataComponents.POTION_CONTENTS);
        if(contents!=null){float scale=arrow.getOrDefault(DataComponents.POTION_DURATION_SCALE,1F)*(float)multiplier;
            contents.forEachEffect(effect->{if(!effect.getEffect().value().isInstantaneous()){
                String key=BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value()).toString();
                specs.add(new OpponentEffectPolicy.Spec(key,effect.getEffect().value().getDisplayName().getString(),effect.isInfiniteDuration()?Integer.MAX_VALUE:effect.getDuration(),effect.getAmplifier()));
            }},scale);
        }
        return List.copyOf(specs);
    }
    public static void register(){net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player,level,hand)->{
        var client=Minecraft.getInstance();if(player==client.player && level.isClientSide() && client.level!=null){ensure(client);var item=player.getItemInHand(hand);if(item.is(Items.BOW) || item.is(Items.CROSSBOW)){attempt=capture(client,item);if(attempt==null)draw=null;}}return net.minecraft.world.InteractionResult.PASS;
    });}
    public static void attack(Player target,ItemStack weapon){var client=Minecraft.getInstance();if(client.level==null)return;ensure(client);var entry=ItemCatalog.find(weapon);melee.put(target.getId(),new Melee(target.getId(),identity(weapon)+(entry==null?"":" "+entry.id()),upgrade(weapon,entry),client.level.getGameTime(),target.hurtTime));}
    private static void apply(Player target,List<OpponentEffectPolicy.Spec> effects){
        var client=Minecraft.getInstance();if(client.level==null || target==client.player || !target.isAlive() || !NewwindUtilsConfigManager.get().estimateOpponentEffects)return;
        for(var spec:effects)if(spec.ticks()>0)NewwindUtilsClient.getTimerManager().updateStatus(target,spec.id(),spec.label()+(spec.amplifier()>0?" "+(spec.amplifier()+1):""),spec.ticks(),client.player.getUUID(),false,client.level.getGameTime());
    }
    private static void applyShot(Player target,Attempt shot){
        apply(target,shot.effects());
        var c=Minecraft.getInstance();if(shot.allFood() && c.player!=null && c.level!=null && target.isAlive()){
            var timer=new TrackedWeapon("ocharis_all_food","Ocharis+","all_food","Food",null,null,60,true,TrackedWeapon.TriggerType.MELEE_HIT,TrackedWeapon.SourceMode.HELD_MAIN_HAND);
            NewwindUtilsClient.getTimerManager().markHit(target,c.level.getGameTime());
            NewwindUtilsClient.getTimerManager().startOrRefresh(target,timer,c.player.getUUID(),c.level.getGameTime());
        }
    }
    private static void applyMelee(Player target,Melee hit){apply(target,OpponentEffectPolicy.melee(hit.identity(),hit.upgrade(),NewwindUtilsConfigManager.get()));}
    public static void tick(Minecraft client){ensure(client);if(client.player==null || client.level==null)return;long now=client.level.getGameTime();
        if(!client.player.isAlive()){melee.clear();arrows.clear();attempt=null;draw=null;using=false;return;}
        boolean active=client.player.isUsingItem();if(active){var current=capture(client,client.player.getUseItem());draw=current;}
        if(using && !active && draw!=null){attempt=new Attempt(draw.effects(),now,draw.beam(),draw.allFood());draw=null;}using=active;
        if(attempt!=null && now-attempt.tick()<=10)for(var entity:client.level.entitiesForRendering())if(entity instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow && arrow.tickCount<=5 && !arrow.isRemoved()){
            var owner=arrow.getOwner();if(owner==client.player || owner==null && arrow.distanceToSqr(client.player)<49)arrows.putIfAbsent(arrow.getId(),attempt);
        }
        arrows.values().removeIf(a->now-a.tick()>600);
        var it=melee.values().iterator();while(it.hasNext()){var hit=it.next();var target=client.level.getEntity(hit.target());if(now-hit.tick()>8 || !(target instanceof Player player) || !player.isAlive()){it.remove();continue;}if(player.hurtTime>hit.hurt()){applyMelee(player,hit);it.remove();}}
    }
    public static void damage(ClientboundDamageEventPacket packet){
        var client=Minecraft.getInstance();if(client.player==null || client.level==null)return;ensure(client);
        var entity=client.level.getEntity(packet.entityId());if(!(entity instanceof Player target) || target==client.player)return;
        boolean own=packet.sourceCauseId()==client.player.getId();if(own)NewwindUtilsClient.getTimerManager().markHit(target,client.level.getGameTime());var arrow=arrows.get(packet.sourceDirectId());
        if(arrow!=null)applyShot(target,arrow);
        else if(own && attempt!=null && attempt.beam() && client.level.getGameTime()-attempt.tick()<=8)applyShot(target,attempt);
        if(own && packet.sourceType().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)){var hit=melee.remove(target.getId());if(hit!=null)applyMelee(target,hit);}
    }
    public static void updated(ClientboundUpdateMobEffectPacket packet){
        var client=Minecraft.getInstance();if(client.player==null || client.level==null)return;ensure(client);var entity=client.level.getEntity(packet.getEntityId());if(!(entity instanceof Player target) || target==client.player)return;
        String id=BuiltInRegistries.MOB_EFFECT.getKey(packet.getEffect().value()).toString();String label=packet.getEffect().value().getDisplayName().getString()+(packet.getEffectAmplifier()>0?" "+(packet.getEffectAmplifier()+1):"");
        NewwindUtilsClient.getTimerManager().updateStatus(target,id,label,packet.getEffectDurationTicks()<0?Integer.MAX_VALUE:packet.getEffectDurationTicks(),null,true,client.level.getGameTime());
    }
    public static void removed(ClientboundRemoveMobEffectPacket packet){var client=Minecraft.getInstance();if(client.level==null)return;var entity=client.level.getEntity(packet.entityId());if(entity instanceof Player player)NewwindUtilsClient.getTimerManager().removeStatus(player,BuiltInRegistries.MOB_EFFECT.getKey(packet.effect().value()).toString());}
}
