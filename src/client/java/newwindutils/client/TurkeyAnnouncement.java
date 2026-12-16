package newwindutils.client;
import java.util.regex.Pattern;
public final class TurkeyAnnouncement {
    public record Location(int x,int y,int z){}
    private static final Pattern SPAWN=Pattern.compile("^Turkey-Chan spawned at:?\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+)[.!]?$",Pattern.CASE_INSENSITIVE);
    public static Location spawn(String text){
        var m=SPAWN.matcher(text.replaceAll("§.","").trim());if(!m.matches())return null;
        try {int x=Integer.parseInt(m.group(1)),y=Integer.parseInt(m.group(2)),z=Integer.parseInt(m.group(3));
            return Math.abs((long)x)<=30000000 && Math.abs((long)z)<=30000000 && y>=-2048 && y<=2048?new Location(x,y,z):null;
        }catch(NumberFormatException e){return null;}
    }
    public static boolean killed(String text){return text.replaceAll("§.","").trim().matches("(?i)^Turkey-Chan killed by\\s+[A-Za-z0-9_]{1,16}[.!]?$");}
}
