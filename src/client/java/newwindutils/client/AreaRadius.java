package newwindutils.client;

import java.util.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.level.*;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Ground circles for area effects. Works from packets and entities, so the particle setting does not matter. */
public final class AreaRadius {
    private record Item(AreaLogic.Spec spec,String key){}
    private record Aura(Player player,Item item){}
    private record Ring(Vec3 center,double radius,int rgb,boolean dashed,float alpha,double[] ground){}
    private record Flash(Vec3 center,double radius,int rgb,boolean dashed,long start){}
    private record Shot(Item item,Vec3 at,int still){}
    /** A cloud from a bag or bow. A bag's is only drawn once the server confirms it or its particles arrive. */
    private static final class Cast {
        final Item item;final Player owner;final Vec3 at;final long tick;
        final Set<String> before;final ArrayDeque<AreaLogic.Point> points=new ArrayDeque<>();
        boolean confirmed;Vec3 center;long lastSeen;double size,oldSize,widest;int packets,entity=-1;
        /** Particle the server sends as whole bursts sized to the cloud, so each one gives the size directly. */
        String burst;
        Cast(Item item,Player owner,Vec3 at,long tick,Set<String> before){this.item=item;this.owner=owner;this.at=at;this.tick=tick;this.before=before;}
        boolean measured(){return center!=null;}
        boolean live(long now){return measured()?now-lastSeen<=(entity>=0?1:burst==null?30:pool()?POOL_LINGER:10):now-tick<=(confirmed?100:40);}
        boolean shown(){return confirmed || measured();}
        boolean pool(){return item.spec().anchor()==AreaLogic.Anchor.POOL;}
        double range(){return pool()?12:24;}
        void see(Vec3 where,double radius,boolean sure,long now){
            boolean first=center==null;
            center=where;lastSeen=now;oldSize=first?radius:size;size=first?radius:size+(radius-size)*(entity>=0 || burst!=null?1:0.35);
            if(sure)widest=Math.max(widest,radius);
        }
    }

    private static final org.slf4j.Logger LOGGER=org.slf4j.LoggerFactory.getLogger("newwindutils-area");
    private static final int SEGMENTS=72,FLASH_TICKS=40,MAX_RINGS=32;
    /** Pools heal every 15 ticks, seen up to 34 ticks after their last particles. */
    private static final int POOL_LINGER=35;
    private static final double RANGE=64,NEAR=48,MIN_RADIUS=0.3;
    private static final RenderStateDataKey<List<Ring>> KEY=RenderStateDataKey.create(()->"newwindutils:area_radius");
    private static final Set<String> MATERIALS=new HashSet<>();
    private static ClientLevel world;
    private static List<Aura> auras=List.of();
    private static final List<Flash> flashes=new ArrayList<>();
    private static final List<Cast> casts=new ArrayList<>();
    /** Recent pools and bag clouds, kept a while after they end so late heals and hits can still be logged. */
    private static final List<Cast> recent=new ArrayList<>();
    private static float health;
    private static final Map<Integer,Shot> shots=new HashMap<>();
    private static final Set<Integer> clouds=new HashSet<>();
    private static final Map<String,Long> recentTypes=new HashMap<>();
    private static final Set<UUID> blowing=new HashSet<>(),swinging=new HashSet<>();
    private static final IdentityHashMap<ItemStack,Optional<Item>> cache=new IdentityHashMap<>();
    private AreaRadius(){}

    private static NewwindUtilsConfig cfg(){return NewwindUtilsConfigManager.get();}
    private static void ensure(Minecraft c){
        if(world==c.level)return;
        world=c.level;auras=List.of();flashes.clear();casts.clear();recent.clear();shots.clear();clouds.clear();recentTypes.clear();blowing.clear();swinging.clear();cache.clear();
    }

    // ---------------------------------------------------------------- items

    private static Item item(ItemStack stack){
        if(stack.isEmpty())return null;
        var known=cache.get(stack);
        if(known==null){known=Optional.ofNullable(identify(stack));cache.put(stack,known);}
        return known.orElse(null);
    }
    private static Item identify(ItemStack stack){
        if(MATERIALS.isEmpty())for(var spec:AreaLogic.all()){var e=ItemCatalog.byId(spec.id());if(e!=null)MATERIALS.add(e.materialId());}
        if(!MATERIALS.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()))return null;
        var entry=ItemCatalog.find(stack);var spec=entry==null?null:AreaLogic.spec(entry.id());if(spec==null)return null;
        var lore=stack.get(DataComponents.LORE);StringBuilder text=new StringBuilder();
        if(lore!=null)for(var line:lore.lines())text.append(ItemCatalog.normalize(line.getString())).append('|');
        String key=AreaLogic.key(spec,text.toString());
        return key==null?null:new Item(spec,key);
    }
    private static List<Item> items(Player p){
        List<Item> out=new ArrayList<>();
        for(var slot:EquipmentSlot.values()){
            Item i=item(p.getItemBySlot(slot));if(i==null)continue;
            boolean hand=slot==EquipmentSlot.MAINHAND || slot==EquipmentSlot.OFFHAND;
            if(hand!=(i.spec().anchor()==AreaLogic.Anchor.WORN) && !out.contains(i))out.add(i);
        }
        return out;
    }
    /** Settings rows: what you hold and wear now, then anything you already changed. */
    public static List<String> editable(){
        var keys=new LinkedHashSet<String>();var c=Minecraft.getInstance();
        if(c.player!=null)for(Item i:items(c.player))keys.add(i.key());
        keys.addAll(new TreeSet<>(cfg().areaRadii.keySet()));
        return List.copyOf(keys);
    }
    public static String name(String key){var e=ItemCatalog.byId(AreaLogic.ofKey(key).id());return (e==null?key:e.name())+(key.endsWith("+")?"+":"");}
    public static double value(String key){return radius(key).blocks();}
    public static String label(String key){
        var r=radius(key);
        return r.blocks()==0?"Off":(r.estimate()?"~":"")+number(r.blocks());
    }
    static String number(double v){return v==Math.rint(v)?Integer.toString((int)v):Double.toString(v);}
    private static AreaLogic.Radius radius(String key){return AreaLogic.radius(key,cfg().areaRadii,cfg().areaSeen);}

    // ---------------------------------------------------------------- what the server reports

    public static void register(){
        UseItemCallback.EVENT.register((player,level,hand)->{
            var c=Minecraft.getInstance();
            if(player==c.player && level==c.level && cfg().areaEnabled && !player.isSpectator()){
                ensure(c);var stack=player.getItemInHand(hand);Item i=item(stack);
                if(i!=null && i.spec().anchor()==AreaLogic.Anchor.CLOUD && !player.getCooldowns().isOnCooldown(stack))cast(player,i,level.getGameTime());
            }
            return InteractionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(AreaRadius::tick);
        LevelExtractionEvents.END_EXTRACTION.register(ctx->((FabricRenderState)(Object)ctx.levelState()).setData(KEY,rings(ctx.deltaTracker().getGameTimeDeltaPartialTick(true))));
        LevelRenderEvents.COLLECT_SUBMITS.register(AreaRadius::submit);
    }
    private static void cast(Player owner,Item item,long now){
        // Spam-clicking must not restart a cloud that is already there.
        for(Cast old:casts)if(old.owner==owner && old.item.equals(item) && old.live(now) && (old.shown() || now-old.tick<10) && old.item.spec().anchor()==AreaLogic.Anchor.CLOUD)return;
        casts.removeIf(old->old.owner==owner && !old.shown());
        var before=new HashSet<String>();recentTypes.forEach((type,tick)->{if(now-tick<=40)before.add(type);});
        var cloud=new Cast(item,owner,owner.position(),now,before);casts.add(cloud);recent.add(cloud);
    }
    /** A cooldown right after a click means the server accepted the bag. */
    public static void cooldown(ClientboundCooldownPacket packet){
        var c=Minecraft.getInstance();ensure(c);if(c.level==null || c.player==null || packet.duration()<=0)return;
        long now=c.level.getGameTime();
        for(Cast cast:casts)if(cast.owner==c.player && now-cast.tick<=20)
            for(var hand:InteractionHand.values()){
                var stack=c.player.getItemInHand(hand);
                if(cast.item.equals(item(stack)) && c.player.getCooldowns().getCooldownGroup(stack).equals(packet.cooldownGroup()))cast.confirmed=true;
            }
    }
    public static void particles(ClientboundLevelParticlesPacket packet){
        var c=Minecraft.getInstance();ensure(c);if(c.level==null || c.player==null || !cfg().areaEnabled)return;
        var id=BuiltInRegistries.PARTICLE_TYPE.getKey(packet.particle().getType());if(id==null)return;
        long now=c.level.getGameTime();String type=id.toString();
        // With a count of 0 the "distance" is a direction, not a spread.
        double spread=packet.count()==0?0:Math.max(packet.xDist(),packet.zDist())*2;
        // Two clouds can be up at once: a particle belongs to the nearer one.
        Cast nearest=null;double best=Double.MAX_VALUE;
        // Overlapping pools: a burst first goes to the pool it continues, wherever that pool landed.
        if(packet.count()>=5)for(Cast cast:casts)if(cast.pool() && type.equals(cast.burst) && cast.measured() && cast.live(now)){
            double d=AreaLogic.mismatch(Math.hypot(packet.x()-cast.center.x,packet.z()-cast.center.z),cast.size,spread);
            if(d<best){nearest=cast;best=d;}
        }
        if(nearest!=null)best=nearest.at.distanceToSqr(packet.x(),packet.y(),packet.z());
        else for(Cast cast:casts){
            if(cast.pool() && type.equals(cast.burst))continue;
            double d=cast.at.distanceToSqr(packet.x(),packet.y(),packet.z());
            if(d<best && d<=cast.range()*cast.range() && !cast.before.contains(type) && cast.live(now)){nearest=cast;best=d;}
        }
        if(nearest!=null){
            if(nearest.burst==null && nearest.entity<0 && packet.count()>=5 && spread>=1.5)nearest.burst=type;
            if(type.equals(nearest.burst) && packet.count()>=5 && nearest.entity<0)nearest.see(new Vec3(packet.x(),nearest.center==null?packet.y():Math.min(nearest.center.y,packet.y()),packet.z()),spread,true,now);
            nearest.points.add(new AreaLogic.Point(type,packet.x(),packet.y(),packet.z(),spread,now));
            if(nearest.packets++<3)LOGGER.debug("{} particle {} count={} spread={}/{} at {} blocks",nearest.item.key(),type,packet.count(),packet.xDist(),packet.zDist(),String.format(Locale.ROOT,"%.1f",Math.sqrt(best)));
            if(nearest.points.size()>2000)nearest.points.poll();
        }
        if(c.player.distanceToSqr(packet.x(),packet.y(),packet.z())<NEAR*NEAR)recentTypes.put(type,now);
    }
    /** Explosions tell the client their exact centre and power; they hurt up to twice that far. */
    public static void explosion(ClientboundExplodePacket packet){
        var c=Minecraft.getInstance();ensure(c);if(c.level==null || !cfg().areaEnabled || !cfg().areaExplosions)return;
        flash(packet.center(),Math.min(AreaLogic.MAX,packet.radius()*2),0xFFB04A,false,c.level.getGameTime());
    }
    /** Your own area weapon hitting something out of melee reach proves its radius is at least that large. */
    public static void damage(ClientboundDamageEventPacket packet){
        var c=Minecraft.getInstance();ensure(c);if(c.level==null || c.player==null || !cfg().areaEnabled)return;
        // Some effects may not name a source, so those are logged too but never learned from.
        boolean mine=packet.sourceCauseId()==c.player.getId();if(!mine && packet.sourceCauseId()>0)return;
        var victim=c.level.getEntity(packet.entityId());if(victim==null || victim==c.player)return;
        // Shows how far a cloud's harm really reaches compared with its particles.
        for(Cast cast:recent)if(cast.measured() && victim.position().distanceToSqr(cast.center)<=cast.range()*cast.range())
            LOGGER.debug("{} hit {} at {} blocks, circle {}, {} ticks after cast, {} after last seen, yours={}",cast.item.key(),BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()),String.format(Locale.ROOT,"%.2f",Math.hypot(victim.getX()-cast.center.x,victim.getZ()-cast.center.z)),String.format(Locale.ROOT,"%.2f",cast.size),c.level.getGameTime()-cast.tick,c.level.getGameTime()-cast.lastSeen,mine);
        // Two harmful items at once would leave it unclear which one hit.
        var harmful=items(c.player).stream().filter(i->i.spec().kind()==AreaLogic.Kind.HARM && (i.spec().anchor()==AreaLogic.Anchor.HELD || i.spec().anchor()==AreaLogic.Anchor.WORN)).toList();
        double reach=victim.position().distanceTo(c.player.position());
        if(reach<=AreaLogic.MAX)for(Item i:harmful)LOGGER.debug("{} held hit {} at {} blocks, yours={} direct={}",i.key(),BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()),String.format(Locale.ROOT,"%.2f",reach),mine,packet.sourceDirectId()==c.player.getId());
        if(!mine || packet.sourceDirectId()!=c.player.getId())return;
        if(harmful.size()==1)AreaLogic.hit(cfg().areaSeen,harmful.getFirst().key(),reach);
    }

    private static void flash(Vec3 center,double radius,int rgb,boolean dashed,long now){
        if(radius<=0)return;if(flashes.size()>=MAX_RINGS)flashes.removeFirst();
        flashes.add(new Flash(center,radius,rgb,dashed,now));
    }
    /** A projectile stopped or vanished here. */
    private static void land(Item item,Player owner,Vec3 at,long now){
        LOGGER.debug("{} landed",item.key());
        if(item.spec().anchor()!=AreaLogic.Anchor.POOL){flash(item,at,now);return;}
        var pool=new Cast(item,owner,at,now,Set.of());pool.confirmed=true;casts.add(pool);recent.add(pool);
    }
    private static void flash(Item item,Vec3 at,long now){var r=radius(item.key());flash(at,r.blocks(),item.spec().kind().rgb,r.estimate(),now);}
    /** Items that keep hurting around whoever has them, rather than once per use. */
    private static boolean alwaysHarmful(AreaLogic.Spec spec){
        return spec.id().equals("halloween_vest_of_thorns") || spec.id().equals("summer_blinding_sun") || spec.id().equals("valentines_cupids_scythe");
    }
    private static void tick(Minecraft c){
        ensure(c);
        if(c.level==null || c.player==null || !cfg().areaEnabled){auras=List.of();flashes.clear();casts.clear();shots.clear();return;}
        long now=c.level.getGameTime();
        if(now%20==0){cache.clear();recentTypes.values().removeIf(t->now-t>100);} // inventory stacks can change in place
        trackPlayers(c,now);trackShots(c,now);
        flashes.removeIf(f->now-f.start()>=FLASH_TICKS || now<f.start());
        trackClouds(c,now);trackHeals(c,now);
    }
    /** Shows how far and how long a pool really heals compared with its circle. */
    private static void trackHeals(Minecraft c,long now){
        recent.removeIf(p->now-Math.max(p.tick,p.lastSeen)>100 || now<p.tick);
        float before=health;health=c.player.getHealth();if(health<=before || before<=0)return;
        for(Cast p:recent)if(p.pool() && p.measured())
            LOGGER.debug("{} heal +{} at {} blocks, circle {}, {} ticks after landing, {} after last burst",p.item.key(),String.format(Locale.ROOT,"%.1f",health-before),
                    String.format(Locale.ROOT,"%.2f",Math.hypot(c.player.getX()-p.center.x,c.player.getZ()-p.center.z)),String.format(Locale.ROOT,"%.2f",AreaLogic.poolReach(p.size,p.widest)),now-p.tick,now-p.lastSeen);
    }
    private static void trackPlayers(Minecraft c,long now){
        List<Aura> next=new ArrayList<>();Set<UUID> nowBlowing=new HashSet<>(),nowSwinging=new HashSet<>();
        for(Player p:c.level.players()){
            boolean self=p==c.player;
            if(!p.isAlive() || p.isSpectator() || p.distanceToSqr(c.player)>RANGE*RANGE)continue;
            // Never give away someone the game is hiding from you.
            if(!self && (!cfg().areaOthers || p.isInvisible()))continue;
            for(Item i:items(p)){
                var spec=i.spec();
                if(self){if(spec.anchor()!=AreaLogic.Anchor.IMPACT && spec.anchor()!=AreaLogic.Anchor.POOL)next.add(new Aura(p,i));continue;}
                if(spec.anchor()==AreaLogic.Anchor.CLOUD && p.isSwinging()){
                    nowSwinging.add(p.getUUID());
                    if(!swinging.contains(p.getUUID()))cast(p,i,now);
                }
                if(p.isUsingItem() && i.equals(item(p.getUseItem()))){
                    nowBlowing.add(p.getUUID());
                    if(!blowing.contains(p.getUUID()) && spec.anchor()==AreaLogic.Anchor.HELD)flash(i,p.position(),now);
                }
                if(alwaysHarmful(spec))next.add(new Aura(p,i));
            }
        }
        blowing.clear();blowing.addAll(nowBlowing);swinging.clear();swinging.addAll(nowSwinging);auras=List.copyOf(next);
    }
    private static void trackShots(Minecraft c,long now){
        Set<Integer> flying=new HashSet<>();List<Runnable> landed=new ArrayList<>();
        for(var e:c.level.entitiesForRendering()){
            if(!(e instanceof Projectile shot) || shot.isRemoved())continue;
            var known=shots.get(shot.getId());
            if(known!=null){
                flying.add(shot.getId());
                // An arrow stuck in a block stays an entity, so landing is when it stops moving.
                int still=known.still()<0?-1:shot.position().distanceToSqr(known.at())<1.0E-4?known.still()+1:0;
                if(still>=2){still=-1;landed.add(()->land(known.item(),c.player,known.at(),now));}
                shots.put(shot.getId(),new Shot(known.item(),shot.position(),still));
                continue;
            }
            if(shot.tickCount>5)continue;
            Player owner=shot.getOwner() instanceof Player p?p:shot.getOwner()==null && shot.distanceToSqr(c.player)<49?c.player:null;
            if(owner==null || owner!=c.player && (!cfg().areaOthers || owner.isInvisible()))continue;
            for(Item i:items(owner))if(i.spec().anchor()==AreaLogic.Anchor.IMPACT || i.spec().anchor()==AreaLogic.Anchor.POOL){
                shots.put(shot.getId(),new Shot(i,shot.position(),0));flying.add(shot.getId());
                LOGGER.debug("{} shot {}",i.key(),BuiltInRegistries.ENTITY_TYPE.getKey(shot.getType()));break;
            }
        }
        shots.entrySet().removeIf(e->{
            if(flying.contains(e.getKey()))return false;
            var s=e.getValue();
            // Farther than this it more likely left view than landed.
            if(s.still()>=0 && s.at().distanceToSqr(c.player.position())<RANGE*RANGE)landed.add(()->land(s.item(),c.player,s.at(),now));
            return true;
        });
        landed.forEach(Runnable::run);
    }
    private static void trackClouds(Minecraft c,long now){
        Set<Integer> present=new HashSet<>();
        for(var e:c.level.entitiesForRendering()){
            if(!(e instanceof AreaEffectCloud cloud) || cloud.isRemoved())continue;
            present.add(cloud.getId());
            if(clouds.add(cloud.getId())){
                if(!casts.isEmpty())LOGGER.debug("area cloud radius={} waiting={}",cloud.getRadius(),cloud.isWaiting());
                // The server's own cloud entity knows its exact size, so it beats guessing from particles.
                casts.stream().filter(k->k.entity<0 && now-k.tick<=100 && k.at.distanceToSqr(cloud.position())<=k.range()*k.range())
                        .min(Comparator.comparingDouble(k->k.at.distanceToSqr(cloud.position()))).ifPresent(k->{k.entity=cloud.getId();k.widest=0;k.center=null;});
            }
            for(Cast cast:casts)if(cast.entity==cloud.getId())cast.see(cloud.position(),cloud.getRadius(),true,now);
        }
        clouds.retainAll(present);
        for(var it=casts.iterator();it.hasNext();){
            Cast cast=it.next();
            while(!cast.points.isEmpty() && now-cast.points.peek().tick()>20)cast.points.poll();
            if(cast.burst!=null){if(cast.lastSeen<now)cast.oldSize=cast.size;}
            else if(cast.entity<0){
                // Prefer the last half second so a shrinking cloud is followed closely.
                var fit=AreaLogic.fit(cast.points.stream().filter(p->now-p.tick()<=10).toList());if(fit==null)fit=AreaLogic.fit(cast.points);
                if(fit!=null)cast.see(new Vec3(fit.x(),fit.y(),fit.z()),fit.radius(),fit.points()>=40,cast.points.getLast().tick());
                else cast.oldSize=cast.size;
            }
            if(cast.live(now))continue;
            it.remove();
            LOGGER.debug("{} ended after {} ticks: widest={} last={} packets={} cloudEntity={}",cast.item.key(),now-cast.tick,cast.widest,cast.size,cast.packets,cast.entity>=0);
            if(cast.widest>1 && cast.widest<=AreaLogic.MAX){
                var seen=new AreaLogic.Seen();seen.max=cast.widest;seen.hits=AreaLogic.HITS_NEEDED;cfg().areaSeen.put(cast.item.key(),seen);
                NewwindUtilsConfigManager.save();
            }
        }
    }

    // ---------------------------------------------------------------- drawing

    private static List<Ring> rings(float partial){
        var c=Minecraft.getInstance();if(c.level==null || c.player==null || world!=c.level || !cfg().areaEnabled || c.gui.hud.isHidden())return List.of();
        List<Ring> out=new ArrayList<>();long now=c.level.getGameTime();
        for(Aura a:auras){
            var i=a.item();
            if(a.player().isRemoved())continue;
            // The preview around you ends once the bag's own cloud is down.
            if(i.spec().anchor()==AreaLogic.Anchor.CLOUD && casts.stream().anyMatch(k->k.owner==a.player() && k.item.equals(i) && k.shown()))continue;
            var r=radius(i.key());add(out,c.level,a.player().getPosition(partial),r.blocks(),i.spec().kind().rgb,r.estimate(),1);
        }
        for(Cast cast:casts){
            var r=radius(cast.item.key());if(!cast.shown() || r.blocks()<=0)continue;
            double size=cast.measured()?AreaLogic.live(cast.oldSize+(cast.size-cast.oldSize)*partial,cast.widest,cfg().areaRadii.get(cast.item.key())):r.blocks();
            if(cast.pool() && cast.burst!=null && cast.entity<0 && !cfg().areaRadii.containsKey(cast.item.key()))size=AreaLogic.poolReach(size,cast.widest);
            add(out,c.level,cast.measured()?cast.center:cast.at,size,cast.item.spec().kind().rgb,!cast.measured() && r.estimate(),1);
        }
        for(var e:c.level.entitiesForRendering())if(e instanceof AreaEffectCloud cloud && cloud.distanceToSqr(c.player)<RANGE*RANGE && casts.stream().noneMatch(k->k.entity==cloud.getId()))
            add(out,c.level,cloud.getPosition(partial),cloud.getRadius(),0xC58BFF,false,1);
        for(Flash f:flashes)add(out,c.level,f.center(),f.radius(),f.rgb(),f.dashed(),Math.max(0,Math.min(1,(FLASH_TICKS-(now-f.start())-partial)/15F)));
        return List.copyOf(out);
    }
    private static void add(List<Ring> out,ClientLevel level,Vec3 at,double radius,int rgb,boolean dashed,float alpha){
        // Also refuses NaN. A circle shrunk to nothing would only produce zero-length lines.
        if(!(radius>=MIN_RADIUS) || radius>100 || out.size()>=MAX_RINGS)return;
        double[] ground=new double[SEGMENTS+1];
        for(int i=0;i<SEGMENTS;i++){double a=i*Math.PI*2/SEGMENTS;ground[i]=ground(level,at.x+Math.cos(a)*radius,at.y,at.z+Math.sin(a)*radius);}
        ground[SEGMENTS]=ground[0];
        out.add(new Ring(at,radius,rgb,dashed,alpha,ground));
    }
    /** Top of the nearest open floor within 4 blocks of the centre's height, or that height when there is none. */
    private static double ground(ClientLevel level,double x,double y,double z){
        var pos=new BlockPos.MutableBlockPos();int bx=(int)Math.floor(x),bz=(int)Math.floor(z),start=(int)Math.floor(y+0.01);double best=Double.NaN;
        for(int by=start+4;by>=start-5;by--){
            pos.set(bx,by,bz);var shape=level.getBlockState(pos).getCollisionShape(level,pos);if(shape.isEmpty())continue;
            double top=by+shape.max(Direction.Axis.Y);
            pos.set(bx,(int)Math.floor(top+0.01),bz);
            if(pos.getY()!=by && !level.getBlockState(pos).getCollisionShape(level,pos).isEmpty())continue;
            if(Double.isNaN(best) || Math.abs(top-y)<Math.abs(best-y))best=top;
        }
        return Double.isNaN(best)?y:best;
    }
    private static void submit(LevelRenderContext ctx){
        var rings=((FabricRenderState)(Object)ctx.levelState()).getDataOrDefault(KEY,List.of());if(rings.isEmpty())return;
        Vec3 cam=ctx.levelState().cameraRenderState.pos;float width=(float)cfg().areaLineWidth;
        ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.linesTranslucentNoDepthWrite(),(pose,b)->{
            for(Ring r:rings){
                int color=(Math.round(230*r.alpha())<<24)|r.rgb();
                for(int i=0;i<SEGMENTS;i++){
                    if(r.dashed() && i%4>=2)continue;
                    Vec3 from=edge(r,i),to=edge(r,i+1),n=to.subtract(from).normalize();
                    if(n.lengthSqr()<0.5)continue;
                    for(Vec3 v:List.of(from,to))b.addVertex(pose,(float)(v.x-cam.x),(float)(v.y-cam.y),(float)(v.z-cam.z)).setColor(color).setNormal(pose,(float)n.x,(float)n.y,(float)n.z).setLineWidth(width);
                }
            }
        });
    }
    private static Vec3 edge(Ring r,int i){
        double a=i*Math.PI*2/SEGMENTS;
        return new Vec3(r.center().x+Math.cos(a)*r.radius(),r.ground()[i]+0.06,r.center().z+Math.sin(a)*r.radius());
    }
}
