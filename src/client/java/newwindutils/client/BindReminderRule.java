package newwindutils.client;
public class BindReminderRule {
    public boolean enabled;
    public String message="Bind {player}";
    public BindReminderRule(){}
    public BindReminderRule(boolean enabled,String message){this.enabled=enabled;this.message=message;}
    private static String clean(String value){return value==null?"":value.replaceAll("(?i)\u00a7[0-9a-fk-or]","").replaceAll("\\s+"," ").trim();}
    public void clamp(){message=clean(message);if(message.isBlank())message="{bind} {player}";if(message.length()>80)message=message.substring(0,80);}
    public String format(String player,String bind){return message.replace("{player}",player).replace("{bind}",bind).replace("{effect}",bind);}
    public BindReminderRule copy(){return new BindReminderRule(enabled,message);}
}
