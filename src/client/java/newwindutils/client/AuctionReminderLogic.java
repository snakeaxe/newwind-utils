package newwindutils.client;

import java.util.*;
import java.util.regex.*;

/** Reads only the server's Time Left field. Parenthesized bid extensions are not time left. */
public final class AuctionReminderLogic {
    public record Duration(long seconds,long precisionSeconds){}
    private static final Pattern UNIT=Pattern.compile("(\\d+)\\s*(days?|d|hours?|h|minutes?|mins?|m|seconds?|secs?|s)(?![a-z])",Pattern.CASE_INSENSITIVE);
    public static Duration parse(String line){
        String s=line.replaceAll("§.","").trim();
        if(!s.toLowerCase(Locale.ROOT).startsWith("time left:"))return null;
        s=s.substring(s.indexOf(':')+1).split("\\(",2)[0].trim();
        Matcher m=UNIT.matcher(s);long seconds=0,precision=Long.MAX_VALUE;int end=0;Set<Character> seen=new HashSet<>();
        while(m.find()){
            if(!s.substring(end,m.start()).matches("[\\s,]*"))return null;
            char unit=Character.toLowerCase(m.group(2).charAt(0));if(!seen.add(unit))return null;
            long factor=switch(unit){case 'd'->86400;case 'h'->3600;case 'm'->60;default->1;};
            try{seconds=Math.addExact(seconds,Math.multiplyExact(Long.parseLong(m.group(1)),factor));}catch(ArithmeticException | NumberFormatException e){return null;}
            precision=Math.min(precision,factor);end=m.end();
        }
        if(precision==Long.MAX_VALUE || !s.substring(end).isBlank() || seconds<=0 || seconds>366L*86400)return null;
        return new Duration(seconds,precision);
    }
    public static class Entry {
        public String id="",server="",name="",seller="";
        public long end,precision=1;
        public boolean alerted;
        public Entry(){}
        public Entry(String id,String server,String name,String seller,long end,long precision){this.id=id;this.server=server;this.name=name;this.seller=seller;this.end=end;this.precision=precision;}
        public boolean due(long now,int lead){return !alerted && end>now && end-now<=lead*1000L;}
    }
    public static String remaining(long millis){long s=Math.max(0,(millis+999)/1000);return s>=86400?s/86400+"d "+(s/3600%24)+"h":s>=3600?s/3600+"h "+(s/60%60)+"m":s/60+":"+String.format(Locale.ROOT,"%02d",s%60);}
    public static double bounded(double v,double min,double max,double fallback){return Double.isFinite(v)?Math.max(min,Math.min(max,v)):fallback;}
    public static boolean refresh(Entry e,Duration d,long now,int leadSeconds){
        long observed=now+d.seconds()*1000;
        // Do not move a coarse countdown forward every tick while its rounded label stays unchanged.
        if(d.precisionSeconds()<e.precision || Math.abs(observed-e.end)>Math.max(d.precisionSeconds(),e.precision)*1000+1500){
            if (observed > e.end && observed - now > leadSeconds * 1000L) e.alerted = false;
            e.end = observed;
            e.precision = d.precisionSeconds();
            return true;
        }
        return false;
    }
}
