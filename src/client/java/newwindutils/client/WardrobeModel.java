package newwindutils.client;

import java.util.*;
import java.util.regex.*;

/** Pure loadout calculations. Preview estimates never enter combat tracking. */
public final class WardrobeModel {
    public enum Slot { HEAD("Helmet"),CHEST("Chest"),LEGS("Leggings"),FEET("Boots"),HAND("Main hand"),OFFHAND("Offhand"); public final String label;Slot(String label){this.label=label;} }
    public record Piece(String key,int upgrade){}
    public record Health(double hp,double percent,double flat,List<String> breakdown){public Health{breakdown=List.copyOf(breakdown);}}
    private static final Pattern HP=Pattern.compile("(?i)^(Increases|Decreases|Reduces) Health Pool by ([0-9.]+)%");
    private static final Pattern UPGRADE_HP=Pattern.compile("(?i)\\+([0-9.]+) Health Pool");
    private WardrobeModel(){}
    public static Slot slot(ItemCatalog.Entry e){
        String id=e.materialId();
        if(id.endsWith("_helmet") || e.id().equals("halloween_hallows_helm"))return Slot.HEAD;
        if(id.endsWith("_chestplate") || id.equals("minecraft:elytra"))return Slot.CHEST;
        if(id.endsWith("_leggings"))return Slot.LEGS;
        if(id.endsWith("_boots"))return Slot.FEET;
        return Slot.HAND;
    }
    public static ItemCatalog.Entry entry(Piece piece){
        if(piece==null || piece.key()==null)return null;
        if(!piece.key().startsWith("vanilla:"))return ItemCatalog.byId(piece.key());
        String id=piece.key().substring(8);if(!id.matches("minecraft:[a-z0-9_]+"))return null;
        String name=id.substring(10).replace('_',' ');name=Character.toUpperCase(name.charAt(0))+name.substring(1);
        return new ItemCatalog.Entry(piece.key(),name,"Vanilla","Vanilla item",name,id,"Vanilla item; no Newwind god effects.",List.of(),"",0,0,List.of(),false,"",true);
    }
    public static List<ItemCatalog.Entry> options(Slot slot,String query){
        boolean offhand=slot==Slot.OFFHAND;
        List<ItemCatalog.Entry> choices=new ArrayList<>(ItemCatalog.all().stream()
                .filter(e->slot(e)==(offhand?Slot.HAND:slot) ||
                        (!offhand && slot!=Slot.HAND && e.id().equals("mysafir"))).toList());
        if(slot!=Slot.HAND && !offhand){
            String suffix=switch(slot){case HEAD->"helmet";case CHEST->"chestplate";case LEGS->"leggings";default->"boots";};
            for(String material:List.of("leather","copper","chainmail","iron","golden","diamond","netherite"))choices.add(entry(new Piece("vanilla:minecraft:"+material+"_"+suffix,-1)));
            if(slot==Slot.HEAD)choices.add(entry(new Piece("vanilla:minecraft:turtle_helmet",-1)));
            if(slot==Slot.CHEST)choices.add(entry(new Piece("vanilla:minecraft:elytra",-1)));
        }else for(String material:List.of("wooden","stone","copper","iron","golden","diamond","netherite"))for(String type:List.of("sword","axe"))choices.add(entry(new Piece("vanilla:minecraft:"+material+"_"+type,-1)));
        if(offhand || slot==Slot.HAND)choices.add(entry(new Piece("vanilla:minecraft:shield",-1)));
        if(offhand)choices.add(entry(new Piece("vanilla:minecraft:totem_of_undying",-1)));
        var order=Comparator.comparing(ItemCatalog.Entry::name,String.CASE_INSENSITIVE_ORDER);
        if(offhand)order=Comparator.comparing((ItemCatalog.Entry e)->!e.materialId().equals("minecraft:shield")).thenComparing(order);
        return choices.stream().filter(e->ItemCatalog.matchesQuery(e,query)).sorted(order).toList();
    }
    public static ItemCatalog.Upgrade upgrade(Piece p){var e=entry(p);return e!=null && p.upgrade()>=0 && p.upgrade()<e.upgrades().size()?e.upgrades().get(p.upgrade()):null;}
    // Some worn items describe only the resulting stat, without naming the upgrade.
    static int wornUpgrade(ItemCatalog.Entry e,List<String> lore,int detected){
        var lines=lore.stream().map(ItemCatalog::normalize).toList();
        if(e.id().equals("halloween_chestplate") && detected>=0 &&
                e.upgrades().get(detected).name().equals("Increases Strength") &&
                lines.contains("slightlyincreasesstrength") && !lines.contains("increasesstrength"))return -1;
        if(detected>=0)return detected;
        for(int i=0;i<e.upgrades().size();i++){
            var up=e.upgrades().get(i);
            if(!up.name().equals("Increased Health Pool"))continue;
            var bonus=UPGRADE_HP.matcher(up.details());
            int percent;
            if(e.id().equals("valentines_paragon"))percent=10;
            else if(bonus.find())percent=(int)Double.parseDouble(bonus.group(1));
            else continue;
            for(String effect:e.effects()){
                var base=HP.matcher(effect);
                if(base.find())percent+=(base.group(1).equalsIgnoreCase("Increases")?1:-1)*(int)Double.parseDouble(base.group(2));
            }
            if(percent>0 && lines.contains("increaseshealthpoolby"+percent))return i;
        }
        return -1;
    }
    public static List<String> effects(Piece piece){
        var e=entry(piece);if(e==null)return List.of();List<String> effects=new ArrayList<>(e.effects());var up=upgrade(piece);
        if(up!=null){
            String details=up.details().replaceFirst("^Description:\\s*","").trim();
            if(details.contains(" -> ")){String[] parts=details.split(" -> ",2);effects.removeIf(line->ItemCatalog.normalize(line).equals(ItemCatalog.normalize(parts[0])));effects.add(parts[1]);}
            else if(details.startsWith("Adds "))effects.add(details.substring(5));
            else if(details.startsWith("Removes ")){String remove=details.substring(8);effects.removeIf(line->ItemCatalog.normalize(line).equals(ItemCatalog.normalize(remove)));effects.add(up.name());}
            else effects.add("Upgrade: "+up.name()+(details.isEmpty()?"":" / "+details));
        }
        return List.copyOf(effects);
    }
    public static Health health(Map<String,Piece> loadout,NewwindUtilsConfig c){
        double sum=0,flat=0;List<String> breakdown=new ArrayList<>();
        for(var selection:loadout.entrySet()){
            var piece=selection.getValue();var e=entry(piece);if(e==null)continue;double percent=0,added=0;
            boolean held=selection.getKey().equals("HAND") || selection.getKey().equals("OFFHAND");
            if(held && slot(e)!=Slot.HAND)continue;
            for(String effect:e.effects()){
                var match=HP.matcher(effect);if(match.find())percent+=(match.group(1).equalsIgnoreCase("Increases")?1:-1)*Double.parseDouble(match.group(2));
            }
            var up=upgrade(piece);
            if(up!=null){
                // Paragon grants one actual heart, independently of the armor upgrade units.
                if(held && e.id().equals("valentines_paragon") && up.name().equals("Increased Health Pool"))added=2;
                else {
                    var match=UPGRADE_HP.matcher(up.details());
                    if(match.find()){double amount=Double.parseDouble(match.group(1));if(c.wardrobeUpgradeFlatHp)added=amount;else percent+=amount;}
                }
            }
            sum+=percent;flat+=added;
            if(percent!=0 || added!=0)breakdown.add(e.name()+":"+(percent==0?"":String.format(Locale.US," %+.0f%%",percent))+(added==0?"":String.format(Locale.US," %+.0f HP",added)));
        }
        double hp=20+20*sum/100+flat;
        return new Health(Math.max(1,hp),sum,flat,breakdown);
    }
    public static List<String> onHit(Map<String,Piece> loadout,NewwindUtilsConfig c){
        var helmet=entry(loadout.get("HEAD"));boolean vigil=helmet!=null && helmet.id().equals("anniversary_vigil");
        var registry=WeaponRegistry.createDefault(c);Map<String,TrackedWeapon> chosen=new LinkedHashMap<>();List<String> notes=new ArrayList<>();
        for(var selection:loadout.entrySet()){
            if(selection.getKey().equals("OFFHAND"))continue;
            var piece=selection.getValue();var e=entry(piece);if(e==null)continue;String up=upgrade(piece)==null?"":ItemCatalog.normalize(upgrade(piece).name());
            String source=switch(e.id()){
                case "stasis"->up.contains("bindtime")?"stasis_upgraded":"stasis";
                case "insipid"->up.contains("allfood")?"insipid_brief_food":up.contains("bindtime")?"insipid_upgraded":"insipid";
                case "voidsteel_leggings"->up.contains("bindtime")?"void_leggings_upgraded":"void_leggings";
                case "easter_leggings"->"easter_leggings_bind";
                case "braxlion"->"braxlion";
                case "anniversary_stylite"->up.contains("longerbind")?"stylite_upgraded":"stylite";
                case "halloween_bloody_mary"->"bloody_mary";
                case "summer_boots"->up.contains("bindsgoldenapples")?"summer_boots_gapple":"";
                default->"";
            };
            if(!source.isEmpty())registry.getWeapons().stream().filter(w->w.id().equals(source)).findFirst().ifPresent(w->WeaponRegistry.considerMeleeSource(chosen,w));
            if(selection.getKey().equals("HAND"))for(var effect:OpponentEffectPolicy.melee(e.id(),up,c))if(effect.ticks()>0)notes.add(effect.label()+": "+String.format(Locale.US,"%.1fs",effect.ticks()/20.0)+" (weapon hit estimate; supplied base duration)");
            if(e.id().equals("anniversary_stylite") && up.contains("longerweakness"))notes.add("Stylite upgraded Weakness duration unknown; no fallback timer.");
            if(e.id().equals("thanksgiving_ocharis") && up.contains("bindsallfood"))notes.add("Arrow hit: Food 3s and Gapple 3s (all-food bind).");
            if(e.id().equals("halloween_horn_of_omigos"))notes.add("Horn use: Bind "+(up.equals("longerbindduration")?"25":"15")+"s within 10 blocks, excluding the blower.");
            if(e.id().equals("acropsis"))notes.add("Acropsis right-click: Bind 10s plus Elytra ("+(up.contains("bindtime")?c.acropsisUpgradedDurationTicks:c.acropsisDurationTicks)/20.0+"s configured).");
            if(e.id().equals("anniversary_vigil")){
                notes.add("Regular Vigil: 1.5x on supported Stasis/Insipid melee weapon timers. Armor-triggered binds are unchanged.");
                if(up.contains("longerweaponeffects"))notes.add("Longer Weapon Effects multiplier unknown; using the confirmed regular 1.5x baseline estimate.");
            }
            if(e.id().equals("halloween_vest_of_thorns"))notes.add("Vest of Thorns: nearby Wither aura; not an on-hit bind.");
            if(selection.getKey().equals("HAND") && source.isEmpty() && !e.effects().isEmpty())notes.add("Weapon abilities (trigger/chance per item): "+String.join("; ",effects(piece)));
        }
        var state=new TargetEffectState(UUID.randomUUID(),"Wardrobe preview");
        for(var source:chosen.values())EffectTimerManager.applySource(state,VigilEffects.scale(source,vigil),null,0,c);
        List<String> result=new ArrayList<>();for(var timer:state.getActiveTimers(0))result.add(timer.displayName()+": "+String.format(Locale.US,"%.1fs",timer.durationTicks()/20.0)+" (configured estimate)");
        result.addAll(notes);if(result.isEmpty())result.add("No configured on-hit bind sources selected.");
        result.add("Conditions, proc chance, target immunities and exact damage are not simulated.");return List.copyOf(result);
    }
}
