package newwindutils.client.dungeons;
import java.util.List;
import net.minecraft.client.Minecraft;

/** Session-only inference from the dungeon entrance announcement and dungeon sidebar. */
public final class DungeonScope {
    private static Object world;private static long lastEvidence=Long.MIN_VALUE/2;
    private static long clock(){return System.nanoTime()/1_000_000;}
    public static boolean sidebar(List<String> lines){
        boolean lives=false,players=false;
        for(String s:lines){s=s.replaceAll("§.","").trim();lives|=s.startsWith("Lives:");players|=s.startsWith("Players:");}
        return lives&&players;
    }
    public static void tick(Minecraft c){
        if(world!=c.level){world=c.level;lastEvidence=Long.MIN_VALUE/2;}
        if(c.level!=null && sidebar(SidebarReader.sidebarLines(c).stream().map(v->v.getString()).toList()))lastEvidence=clock();
    }
    public static void notice(String text){
        tick(Minecraft.getInstance());
        if(text.replaceAll("§.","").trim().matches("^You have entered .+? #\\d+.*$"))lastEvidence=clock()+10000;
    }
    public static boolean inside(){return Minecraft.getInstance().level!=null && clock()-lastEvidence<5000;}
    public static void reset(){world=null;lastEvidence=Long.MIN_VALUE/2;}
}
