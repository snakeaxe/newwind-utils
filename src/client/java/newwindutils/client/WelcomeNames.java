package newwindutils.client;
import java.util.*;
public final class WelcomeNames {
    public static Set<String> parse(String text){
        Set<String> out=new LinkedHashSet<>();if(text==null)return out;
        for(String part:text.split("[,;\\s]+"))if(part.matches("[A-Za-z0-9_]{1,16}"))out.add(part.toLowerCase(Locale.ROOT));
        return out;
    }
    public static boolean valid(String text){if(text==null || text.isBlank())return true;return Arrays.stream(text.split("[,;\\s]+")).filter(s->!s.isEmpty()).allMatch(s->s.matches("[A-Za-z0-9_]{1,16}"));}
    public static boolean allowed(String name,boolean whitelist,String allow,String block){return name!=null && !parse(block).contains(name.toLowerCase(Locale.ROOT)) && (!whitelist || parse(allow).contains(name.toLowerCase(Locale.ROOT)));}
}
