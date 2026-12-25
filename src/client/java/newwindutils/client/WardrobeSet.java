package newwindutils.client;

import java.util.*;
import java.util.regex.*;
import newwindutils.client.WardrobeModel.Piece;
import newwindutils.client.WardrobeModel.Slot;

/** One saved wardrobe set, plus the pure logic for sharing, summarising and comparing sets. */
public final class WardrobeSet {
    public static final int MAX=10,NAME_LENGTH=24;
    private static final String CODE="nwset:";
    public String name;
    public Map<String,Piece> gear=new LinkedHashMap<>();

    public WardrobeSet(){this("My set");}
    public WardrobeSet(String name){this.name=cleanName(name);}
    public WardrobeSet copy(String newName){var set=new WardrobeSet(newName);set.gear.putAll(gear);return set;}

    static String cleanName(String name){
        String clean=name==null?"":name.replaceAll("[;\\p{Cntrl}§]","").trim();
        if(clean.length()>NAME_LENGTH)clean=clean.substring(0,NAME_LENGTH).trim();
        return clean.isEmpty()?"My set":clean;
    }
    static void clean(Map<String,Piece> gear){
        gear.entrySet().removeIf(e->e.getValue()==null || e.getValue().key()==null || !SLOTS.contains(e.getKey()));
    }
    private static final Set<String> SLOTS=Set.of("HEAD","CHEST","LEGS","FEET","HAND","OFFHAND");

    // ---------------------------------------------------------------- sharing

    /** Short enough for one chat message: {@code nwset:Name;item,upgrade;...} with one part per slot. */
    public String code(){
        var code=new StringBuilder(CODE).append(name);
        for(Slot slot:Slot.values()){
            var piece=gear.get(slot.name());code.append(';');
            if(piece!=null)code.append(piece.key()).append(',').append(piece.upgrade());
        }
        return code.toString();
    }
    /** Reads a shared set out of any text, or null when there is no valid code in it. */
    public static WardrobeSet parse(String text){
        int start=text==null?-1:text.indexOf(CODE);if(start<0)return null;
        String[] parts=text.substring(start+CODE.length()).split("\\R",2)[0].trim().split(";",-1);
        if(parts.length!=Slot.values().length+1)return null;
        var set=new WardrobeSet(parts[0]);
        for(Slot slot:Slot.values()){
            String part=parts[slot.ordinal()+1].trim();if(part.isEmpty())continue;
            var m=Pattern.compile("([a-z0-9_:-]+),(-1|[0-9])").matcher(part);if(!m.matches())return null;
            var piece=new Piece(m.group(1),Integer.parseInt(m.group(2)));
            var entry=WardrobeModel.entry(piece);
            if(entry==null || piece.upgrade()>=entry.upgrades().size() || !fits(slot,entry))return null;
            set.gear.put(slot.name(),piece);
        }
        return set.gear.isEmpty()?null:set;
    }
    private static boolean fits(Slot slot,ItemCatalog.Entry entry){
        if(slot==Slot.HAND || slot==Slot.OFFHAND || entry.id().equals("mysafir") || entry.id().startsWith("vanilla:"))return true;
        return WardrobeModel.slot(entry)==slot;
    }

    // ---------------------------------------------------------------- effects

    /** One effect box: {@code value} is empty for effects that only have a name; {@code sources} names the items giving it. */
    public record Effect(String icon,String title,String value,double amount,boolean percent,List<String> sources){}

    private static final Pattern PERCENT=Pattern.compile("(?i)^(Increases|Decreases|Reduces) (.+?) by ([0-9.]+)%$");
    private static final Pattern RESIST=Pattern.compile("(?i)^(Immunity|Resistance) to (?:High )?(.+)$");

    /** Everything the set does apart from health, with the same effect from several items merged into one line. */
    public static List<Effect> effects(Map<String,Piece> gear){
        Map<String,Effect> found=new LinkedHashMap<>();
        for(Slot slot:Slot.values()){
            var piece=gear.get(slot.name());var entry=WardrobeModel.entry(piece);if(entry==null)continue;
            for(String line:WardrobeModel.effects(piece)){
                var effect=read(line,entry.name());if(effect==null)continue;
                found.merge(effect.title(),effect,WardrobeSet::merge);
            }
        }
        // Stats and immunities first; one-off abilities after them.
        return found.values().stream().sorted(Comparator.comparing((Effect e)->e.percent()?0:e.value().isEmpty()?2:1)).toList();
    }
    private static Effect merge(Effect a,Effect b){
        var sources=new ArrayList<>(a.sources());sources.addAll(b.sources());
        if(a.percent()&&b.percent()){
            // Whether the server adds or multiplies these is unknown, so list them instead of claiming a total.
            return new Effect(a.icon(),a.title(),a.value()+" "+b.value(),a.amount()+b.amount(),true,List.copyOf(sources));
        }
        var best=b.amount()>a.amount()?b:a;
        return new Effect(best.icon(),best.title(),best.value(),best.amount(),best.percent(),List.copyOf(sources));
    }
    static Effect read(String line,String item){
        String text=line.startsWith("Upgrade: ")?line.substring(9):line;
        int slash=text.indexOf(" / ");if(slash>0)text=text.substring(0,slash);
        text=text.trim();
        String lower=text.toLowerCase(Locale.ROOT);
        if(text.isEmpty() || lower.contains("health pool"))return null;
        List<String> source=List.of(item+": "+line.replaceFirst("^Upgrade: ",""));
        var m=PERCENT.matcher(text);
        if(m.matches()){
            double amount=Double.parseDouble(m.group(3))*(m.group(1).equalsIgnoreCase("Increases")?1:-1);
            String stat=m.group(2),title=switch(stat.toLowerCase(Locale.ROOT)){
                case "movement speed"->"Speed";
                case "attack speed"->"Attack speed";
                case "incoming damage"->"Damage taken";
                case "jump height"->"Jump height";
                case "xp gain"->"XP gain";
                default->stat;
            };
            return new Effect(icon(title),title,String.format(Locale.US,"%+.0f%%",amount),amount,true,source);
        }
        m=RESIST.matcher(text);
        if(m.matches()){
            boolean immune=m.group(1).equalsIgnoreCase("Immunity");
            String title=sentence(m.group(2));
            return new Effect(icon(title),title,immune?"Immune":"Resistant",immune?2:1,false,source);
        }
        switch(lower){
            case "increases strength","increased strength"->{return new Effect("strength","Strength","Increased",2,false,source);}
            case "slightly increases strength"->{return new Effect("strength","Strength","Slight",1,false,source);}
            case "slight regeneration"->{return new Effect("regeneration","Regeneration","Slight",1,false,source);}
            case "godlike regeneration"->{return new Effect("regeneration","Regeneration","Godlike",2,false,source);}
            default->{return new Effect(icon(text),sentence(text),"",1,false,source);}
        }
    }
    private static String sentence(String text){return text.isEmpty()?text:text.substring(0,1).toUpperCase(Locale.ROOT)+text.substring(1).toLowerCase(Locale.ROOT);}

    /** Closest vanilla potion icon for an effect. */
    private static String icon(String text){
        String t=text.toLowerCase(Locale.ROOT);
        String[][] icons={
            {"slow falling","slow_falling"},{"fall damage","slow_falling"},{"attack speed","haste"},{"damage taken","resistance"},{"slow","slowness"},
            {"fire","fire_resistance"},{"burn","fire_resistance"},{"lava","fire_resistance"},{"night","night_vision"},{"vision","night_vision"},
            {"blind","blindness"},{"invisib","invisibility"},{"hides","invisibility"},{"obscur","invisibility"},{"bind","slowness"},
            {"wither","wither"},{"decay","wither"},{"poison","poison"},{"weak","weakness"},{"levitat","levitation"},{"hunger","hunger"},
            {"freez","slowness"},{"frost","slowness"},{"ice","slowness"},{"water","water_breathing"},{"depth","water_breathing"},{"breathing","water_breathing"},
            {"leap","jump_boost"},{"jump","jump_boost"},{"hop ","jump_boost"},{"climb","jump_boost"},{"speed","speed"},{"warp","speed"},
            {"heal","regeneration"},{"absorption","absorption"},{"strength","strength"},{"damage","strength"},{"weapon","strength"},
            {"resistan","resistance"},{"protection","resistance"},{"explo","resistance"},{"durability","resistance"},{"highlight","glowing"},{"reveal","glowing"}};
        for(String[] pair:icons)if(t.contains(pair[0]))return pair[1];
        return "luck";
    }

    // ---------------------------------------------------------------- comparing

    /** One tooltip line; {@code better} is positive for a gain, negative for a loss and 0 when it is just different. */
    public record Change(String text,int better){}

    public static Change number(String label,double from,double to,String unit){
        double change=to-from;
        if(Math.abs(change)<0.05)return null;
        return new Change((change>0?"+":"-")+trim(Math.abs(change))+unit+" "+label,change>0?1:-1);
    }
    static String trim(double value){return Math.abs(value-Math.rint(value))<0.05?String.format(Locale.US,"%.0f",value):String.format(Locale.US,"%.1f",value);}

    /** What changes in effects when going from one set to another. */
    public static List<Change> compare(Map<String,Piece> from,Map<String,Piece> to){
        Map<String,Effect> before=new LinkedHashMap<>(),after=new LinkedHashMap<>();
        effects(from).forEach(e->before.put(e.title(),e));effects(to).forEach(e->after.put(e.title(),e));
        List<Change> result=new ArrayList<>();
        for(var e:after.values()){
            var old=before.get(e.title());
            if(old!=null && old.value().equals(e.value()))continue;
            if(e.percent())result.add(new Change(e.title()+": "+(old==null?"0%":old.value())+" -> "+e.value(),direction(e.title(),e.amount()-(old==null?0:old.amount()))));
            else result.add(old==null?new Change((e.value().isEmpty()?"Gains: ":"Gains ")+describe(e),1):new Change(sentence(describe(old))+" -> "+describe(e),direction(e.title(),e.amount()-old.amount())));
        }
        for(var e:before.values())if(!after.containsKey(e.title()))
            result.add(e.percent()?new Change(e.title()+": "+e.value()+" -> 0%",direction(e.title(),-e.amount())):new Change((e.value().isEmpty()?"Loses: ":"Loses ")+describe(e),-1));
        return result;
    }
    private static String describe(Effect e){
        String title=e.title().toLowerCase(Locale.ROOT);
        return switch(e.value()){
            case ""->title;
            case "Immune"->title+" immunity";
            case "Resistant"->title+" resistance";
            default->e.value().toLowerCase(Locale.ROOT)+" "+title;
        };
    }
    private static int direction(String title,double change){return (int)Math.signum(title.equals("Damage taken")?-change:change);}
}
