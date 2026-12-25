package newwindutils.client;
import java.util.*;
public final class PlayerNames {
    public static Set<String> parse(String text){
        Set<String> out=new LinkedHashSet<>();if(text==null)return out;
        for(String part:text.split("[,;\\s]+"))if(part.matches("[A-Za-z0-9_]{1,16}"))out.add(part.toLowerCase(Locale.ROOT));
        return out;
    }
    public static boolean valid(String text){if(text==null || text.isBlank())return true;return Arrays.stream(text.split("[,;\\s]+")).filter(s->!s.isEmpty()).allMatch(s->s.matches("[A-Za-z0-9_]{1,16}"));}
}
