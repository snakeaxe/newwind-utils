package newwindutils.client;

/** Player-chosen text and background colors for one HUD. A value of -1 keeps that HUD's own default. */
public final class HudColors {
    public int text=-1,textOpacity=-1,background=-1,backgroundOpacity=-1;

    void clamp(){
        text=rgb(text);background=rgb(background);
        textOpacity=Math.max(-1,Math.min(255,textOpacity));backgroundOpacity=Math.max(-1,Math.min(255,backgroundOpacity));
    }
    private static int rgb(int v){return v<0?-1:v&0xFFFFFF;}
    /** Applies the choices to a default ARGB color; text opacity scales it, so popup fades still work. */
    public int text(int fallback){return tint(fallback,text,textOpacity);}
    public int background(int fallback){
        int alpha=backgroundOpacity<0?fallback>>>24:backgroundOpacity;
        return alpha<<24|(background<0?fallback:background)&0xFFFFFF;
    }
    /** @param rgb replacement color, or -1 to keep the original; @param opacity 0..255, or -1 for full */
    public static int tint(int argb,int rgb,int opacity){
        int alpha=(argb>>>24)*(opacity<0?255:opacity)/255;
        return alpha<<24|(rgb<0?argb:rgb)&0xFFFFFF;
    }

    /** Hue, saturation and value, each 0..1. */
    public static int fromHsv(float h,float s,float v){
        float f=(h-(float)Math.floor(h))*6;int i=(int)f%6;f-=(int)f;
        float p=v*(1-s),q=v*(1-s*f),t=v*(1-s*(1-f));
        float r=i==0||i==5?v:i==1?q:i==4?t:p,g=i==1||i==2?v:i==0?t:i==3?q:p,b=i==3||i==4?v:i==2?t:i==5?q:p;
        return Math.round(r*255)<<16|Math.round(g*255)<<8|Math.round(b*255);
    }
    public static float[] toHsv(int rgb){
        float r=(rgb>>16&255)/255F,g=(rgb>>8&255)/255F,b=(rgb&255)/255F,max=Math.max(r,Math.max(g,b)),d=max-Math.min(r,Math.min(g,b));
        float h=d==0?0:max==r?(g-b)/d:max==g?2+(b-r)/d:4+(r-g)/d;
        h/=6;if(h<0)h+=1;
        return new float[]{h,max==0?0:d/max,max};
    }
    public static String hex(int rgb){return String.format(java.util.Locale.ROOT,"#%06X",rgb&0xFFFFFF);}
    /** Reads "#RRGGBB" (the # is optional); -1 when it isn't a color. */
    public static int parse(String s){
        String v=s==null?"":s.trim();if(v.startsWith("#"))v=v.substring(1);
        return v.matches("[0-9a-fA-F]{6}")?Integer.parseInt(v,16):-1;
    }
}
