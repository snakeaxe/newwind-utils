package newwindutils.client;

import java.util.*;

/** Which items have an area effect, and how a radius is chosen or measured. Independent of Minecraft objects. */
public final class AreaLogic {
    /** WORN and HELD follow the player, CLOUD stays where it was cast, IMPACT is where the projectile
     *  ends, POOL is a cloud that starts there. */
    public enum Anchor { HELD, WORN, CLOUD, IMPACT, POOL }
    public enum Kind {
        HARM(0xFF5A5A), HELP(0x66E08A), UTILITY(0x6FC3FF);
        public final int rgb;
        Kind(int rgb){this.rgb=rgb;}
    }
    /** Sizes are blocks. {@code sizeUpgrade} enlarges the area; {@code needs} is an upgrade the area does not exist without. */
    public record Spec(String id,Anchor anchor,Kind kind,double radius,double upgraded,String sizeUpgrade,String needs,boolean known){}
    /** What was observed in play for one item. */
    public static class Seen {
        public double max;
        public int hits;
    }
    /** {@code estimate} radii are drawn dashed. */
    public record Radius(double blocks,boolean estimate){}

    static final int HITS_NEEDED=8;
    /** Hits closer than this can come from the swing or Sweeping Edge, so they say nothing about the area. */
    static final double MELEE_REACH=4.5;
    static final double MAX=32;

    private static final Map<String,Spec> SPECS=new LinkedHashMap<>();
    private static void add(String id,Anchor anchor,Kind kind,double radius,double upgraded,String size,String needs){
        SPECS.put(id,new Spec(id,anchor,kind,radius,upgraded,size,needs,id.equals("halloween_horn_of_omigos")));
    }
    static {
        // Newwind publishes no numbers. Everything except Horn of Omigos starts as an estimate until measured or set.
        add("valentines_cupids_scythe",Anchor.HELD,Kind.HARM,5,8,"Increased Radius",null);
        add("summer_blinding_sun",Anchor.HELD,Kind.HARM,5,8,"Larger Burn Radius",null);
        add("halloween_horn_of_omigos",Anchor.HELD,Kind.HARM,10,10,null,null);
        add("easter_case_horn",Anchor.HELD,Kind.HARM,10,15,"Larger Slow Radius",null);
        add("easter_horn_of_cleansing",Anchor.HELD,Kind.HELP,10,10,null,null);
        add("summer_horn_of_damascus",Anchor.HELD,Kind.HELP,10,15,"Larger Heal Radius",null);
        add("anniversary_party_horn",Anchor.HELD,Kind.HELP,10,10,null,null);
        add("valentines_lovers_blade",Anchor.HELD,Kind.HELP,5,8,"Increased Healing Range",null);
        add("valentines_love_magnet",Anchor.HELD,Kind.UTILITY,5,8,"Larger Pull Radius",null);
        add("valentines_harmonia",Anchor.HELD,Kind.UTILITY,5,8,"Larger Effect Radius",null);
        add("anniversary_colorama",Anchor.HELD,Kind.UTILITY,5,8,"Larger Radius",null);
        add("sort_spellbook",Anchor.HELD,Kind.UTILITY,5,5,null,"Sorts Nearby Containers");
        add("halloween_vest_of_thorns",Anchor.WORN,Kind.HARM,5,8,"Larger Decay Radius",null);
        add("halloween_hallows_helm",Anchor.WORN,Kind.UTILITY,5,8,"Larger Scare Radius",null);
        add("halloween_bat_wings",Anchor.WORN,Kind.UTILITY,10,10,null,"Reveals Nearby Invisible");
        add("revelation",Anchor.WORN,Kind.UTILITY,15,15,null,null);
        add("valentines_helmet",Anchor.WORN,Kind.HELP,5,5,null,null);
        add("valentines_chestplate",Anchor.WORN,Kind.HELP,5,5,null,null);
        add("valentines_leggings",Anchor.WORN,Kind.HELP,5,5,null,null);
        add("snowy_blizzard_bag",Anchor.CLOUD,Kind.HARM,3.5,5,"Larger Ice Cloud",null);
        add("summer_sandstorm_bag",Anchor.CLOUD,Kind.HARM,3.5,5,"Larger Sandstorm",null);
        add("heliast",Anchor.POOL,Kind.HARM,3,4,"Larger Pools",null);
        add("epirius",Anchor.IMPACT,Kind.HARM,5,8,"Larger Effect Radius",null);
        add("anniversary_party_popper",Anchor.IMPACT,Kind.HARM,5,8,"Larger Blast",null);
        add("halloween_spitter",Anchor.IMPACT,Kind.HARM,5,5,null,"Binds Nearby");
        add("bysurge",Anchor.IMPACT,Kind.HARM,3,5,"Larger Water Pool",null);
        add("freyras",Anchor.IMPACT,Kind.HARM,3,5,"Larger Lava Pool",null);
        add("anniversary_lampoon",Anchor.IMPACT,Kind.HARM,5,5,null,null);
        add("summer_sponge_cannon",Anchor.IMPACT,Kind.UTILITY,5,8,"Larger Radius",null);
    }
    private AreaLogic(){}

    public static Collection<Spec> all(){return SPECS.values();}
    public static Spec spec(String id){return SPECS.get(id);}

    static boolean hasUpgrade(String normalizedLore,String upgrade){return normalizedLore.contains(ItemCatalog.normalize(upgrade));}
    /** Settings key of an item, with "+" when its area upgrade is on it; null when it has no area effect as it is. */
    static String key(Spec spec,String normalizedLore){
        if(spec.needs()!=null && !hasUpgrade(normalizedLore,spec.needs()))return null;
        return spec.sizeUpgrade()!=null && hasUpgrade(normalizedLore,spec.sizeUpgrade())?spec.id()+"+":spec.id();
    }
    static Spec ofKey(String key){return spec(key.endsWith("+")?key.substring(0,key.length()-1):key);}

    /** Your own setting wins, then what was measured, then the built-in number. */
    static Radius radius(String key,Map<String,Double> manual,Map<String,Seen> seen){
        Double set=manual.get(key);if(set!=null)return new Radius(set,false);
        Spec spec=ofKey(key);double base=key.endsWith("+")?spec.upgraded():spec.radius();
        Seen s=seen.get(key);
        if(s!=null && s.hits>=HITS_NEEDED)return new Radius(roundUp(s.max),false);
        return new Radius(s==null?base:Math.max(base,roundUp(s.max)),!spec.known());
    }
    static double roundUp(double blocks){return Math.min(MAX,Math.ceil(blocks*2-0.01)/2);}

    /** Records a victim hit at this distance; only hits outside melee reach prove anything about the area. */
    static boolean hit(Map<String,Seen> seen,String key,double distance){
        if(!(distance>MELEE_REACH) || distance>MAX)return false;
        Seen s=seen.computeIfAbsent(key,k->new Seen());s.max=Math.max(s.max,distance);if(s.hits<HITS_NEEDED)s.hits++;
        return true;
    }

    /** One particle packet: its centre and how far the server spread the particles. */
    record Point(String type,double x,double y,double z,double spread,long tick){}
    /** {@code points} counts one wide-spread packet as ten single particles. */
    record Cloud(double x,double y,double z,double radius,int points){}
    private static int weight(Point p){return p.spread()>=1?10:1;}
    /** Fits a circle to the cloud's most common particle; null until there is enough to go on. */
    static Cloud fit(Collection<Point> points){
        Map<String,List<Point>> types=new HashMap<>();
        for(Point p:points)types.computeIfAbsent(p.type(),t->new ArrayList<>()).add(p);
        List<Point> best=types.values().stream().max(Comparator.comparingInt(l->l.stream().mapToInt(AreaLogic::weight).sum())).orElse(List.of());
        int weight=best.stream().mapToInt(AreaLogic::weight).sum();
        if(weight<20)return null;
        double x=0,z=0;for(Point p:best){x+=p.x();z+=p.z();}
        x/=best.size();z/=best.size();
        final double cx=x,cz=z;
        double[] far=best.stream().mapToDouble(p->Math.hypot(p.x()-cx,p.z()-cz)+p.spread()).sorted().toArray();
        double floor=best.stream().mapToDouble(Point::y).sorted().skip(best.size()/10).findFirst().orElse(0);
        return new Cloud(cx,floor,cz,far[(int)Math.min(far.length-1,Math.floor(far.length*0.95))],weight);
    }
    /** How badly a burst fits a pool that already sent some: pools stay put and only shrink. Infinite when it is not that pool's. */
    static double mismatch(double fromCenter,double size,double burst){
        return fromCenter>1 || burst>size+0.3?Double.POSITIVE_INFINITY:fromCenter+Math.abs(size-burst);
    }
    /** Heliast heals a little past its particles once it has shrunk: up to 0.3 blocks at 84 ticks and 0.4 at 99 in play. */
    static double poolReach(double size,double widest){return widest<=0?size:size+0.8*(1-Math.min(1,size/widest));}
    /** Size now: a radius you set is the starting size, so it shrinks in step with the real cloud. */
    static double live(double measured,double widest,Double manual){
        if(manual==null)return measured;
        return widest<=0?manual:manual*Math.min(1,measured/widest);
    }
}
