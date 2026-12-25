package newwindutils.client;

import java.util.regex.Pattern;

/** The last known time of day in one dimension, and what it should be now. Independent of Minecraft classes. */
public final class WorldClock {
    public static final int DAY=24000,NIGHT_START=13000,NIGHT_END=23000;
    /** Two clocks this close right after a dimension change are the same server clock. */
    public static final double SAME_CLOCK_TICKS=40;
    public static final long KEEP_MILLIS=14L*86400_000;
    private static final Pattern SEASONAL=Pattern.compile("newwind:[a-z_]+_world_20\\d\\d");

    /** Server clock id. Vanilla-style servers sync every clock everywhere, so a different id can be followed remotely. */
    public String clock="";
    public double ticks,rate=1;
    public long gameTime,at,visited;
    /** Seen to run on the same clock as another dimension that uses the same clock id. */
    public boolean shared;

    public void observe(double ticks,double rate,long gameTime,long now){this.ticks=ticks;this.rate=rate;this.gameTime=gameTime;this.at=now;}

    /** @param gameNow the server's current game time, or -1 when unknown */
    public double ticksAt(long now,long gameNow){
        double wall=Math.max(0,(now-at)/50.0),game=gameNow-gameTime;
        // Game time follows lag and restarts exactly, but some servers keep a separate one per world: only trust plausible values.
        boolean trust=gameNow>=0 && game>=0 && game<=wall*1.05+100 && game>=wall*0.5-100;
        return ticks+(trust?game:wall)*rate;
    }
    public static double timeOfDay(double ticks){double t=ticks%DAY;return t<0?t+DAY:t;}
    public static boolean night(double ticks){double t=timeOfDay(ticks);return t>=NIGHT_START && t<NIGHT_END;}
    /** Real milliseconds until night starts (by day) or ends (by night); -1 when time is stopped. */
    public static long untilChange(double ticks,double rate){
        if(!(rate>0))return -1;
        double t=timeOfDay(ticks),target=night(t)?NIGHT_END:NIGHT_START;
        return (long)(timeOfDay(target-t)*50/rate);
    }
    /** Distance between two times of day, going whichever way round is shorter. */
    public static double difference(double a,double b){double d=timeOfDay(a-b);return Math.min(d,DAY-d);}
    public static boolean seasonal(String dimension){return SEASONAL.matcher(dimension).matches();}
    /** "newwind:snowy_world_2026" becomes "Snowy World". */
    public static String name(String dimension){
        String path=dimension.substring(dimension.indexOf(':')+1).replaceFirst("_20\\d\\d$","");
        StringBuilder out=new StringBuilder();
        for(String word:path.split("[_/]+"))if(!word.isEmpty())
            out.append(out.isEmpty()?"":" ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        return out.isEmpty()?dimension:out.toString();
    }
}
