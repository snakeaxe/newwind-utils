package newwindutils.client;
import java.util.regex.Pattern;
public final class DailyCooldown {
    /** Commands the mod can repeat once their server cooldown ends. */
    public static final String[] COMMANDS={"daily","vote"};
    static boolean shouldRun(String command,String server,String configured,boolean autoDaily,boolean autoVote){
        boolean on=switch(command){case "daily"->autoDaily;case "vote"->autoVote;default->false;};
        return on && matchesServer(server,configured);
    }
    /** The chat command sent for a daily key: /vote auto claims every vote site at once (max rank only). */
    public static String serverCommand(String command){return command.equals("vote")?"vote auto":command;}
    public static boolean matchesServer(String server,String configured){
        if(server==null || server.isBlank())return false;
        if(configured!=null && !configured.isBlank())return server.equalsIgnoreCase(configured);
        String host=server.trim().toLowerCase(java.util.Locale.ROOT).split(":",2)[0];
        if(host.endsWith("."))host=host.substring(0,host.length()-1);
        for(String domain:new String[]{"newwind.com","newwindserver.com","newwindserver.net"})
            if(host.equals(domain) || host.endsWith("."+domain))return true;
        return false;
    }
    private static final Pattern UNITS=Pattern.compile("(?i)(\\d+)\\s*(days?|hours?|minutes?|seconds?|[dhms])\\b");
    public static long remaining(String command,String message){
        String text=message.replaceAll("§.","").trim();
        if(!text.matches("(?is)^/?"+command+"(?: auto)?(?: is)? on cooldown\\b.*"))return -1;
        var m=UNITS.matcher(text);long seconds=0;boolean found=false;
        try{while(m.find()){long n=Long.parseLong(m.group(1));char unit=Character.toLowerCase(m.group(2).charAt(0));seconds=Math.addExact(seconds,Math.multiplyExact(n,switch(unit){case 'd'->86400;case 'h'->3600;case 'm'->60;default->1;}));found=true;}}
        catch(ArithmeticException|NumberFormatException e){return -1;}
        return found && seconds<=366L*86400?seconds:-1;
    }
}
