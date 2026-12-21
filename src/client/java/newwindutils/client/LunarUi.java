package newwindutils.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Drawing helpers for the Lunar-style menus: flat, dark, softly rounded. */
public final class LunarUi {
    public static final int WINDOW=0xEC0F1612,SIDEBAR=0x10FFFFFF,ROW=0x0FFFFFFF,ROW_HOVER=0x1CFFFFFF,
            ACCENT=0xFF2FBF71,ACCENT_HOVER=0xFF48D488,ACCENT_SOFT=0x552FBF71,ACCENT_CHIP_HOVER=0x772FBF71,
            ACCENT_TINT=0x302FBF71,ACCENT_FAINT=0x142FBF71,
            TEXT=0xFFEEF6F1,MUTED=0xFFA6B8AD,FAINT=0xFF7A8E82,
            GREEN=0xFF2E9A57,GREEN_HOVER=0xFF3AB067,RED=0xFFB5434A,RED_HOVER=0xFFC9535A,SWITCH_OFF=0xFF4E5A53,
            OPEN=0xFF34473C,OPEN_HOVER=0xFF43604F,BADGE=0xFFE0A33C;

    /** Multiplies a colour's alpha by {@code alpha} (0..1). */
    public static int fade(int color,float alpha){
        int a=Math.round(((color>>>24)&0xFF)*Math.max(0,Math.min(1,alpha)));
        return (a<<24)|(color&0xFFFFFF);
    }

    private LunarUi(){}

    static Font font(){return Minecraft.getInstance().font;}

    /** Rectangle with 2px rounded corners on the chosen sides. */
    public static void round(GuiGraphicsExtractor g,int x,int y,int w,int h,int color,boolean top,boolean bottom){
        if(w<=0||h<=0)return;
        if(w<5||h<5){g.fill(x,y,x+w,y+h,color);return;}
        int t=top?2:0,b=bottom?2:0;
        if(top){g.fill(x+2,y,x+w-2,y+1,color);g.fill(x+1,y+1,x+w-1,y+2,color);}
        g.fill(x,y+t,x+w,y+h-b,color);
        if(bottom){g.fill(x+1,y+h-2,x+w-1,y+h-1,color);g.fill(x+2,y+h-1,x+w-2,y+h,color);}
    }
    public static void round(GuiGraphicsExtractor g,int x,int y,int w,int h,int color){round(g,x,y,w,h,color,true,true);}

    /** Pill-shaped on/off switch, 22x11. */
    public static void toggle(GuiGraphicsExtractor g,int x,int y,boolean on){
        int w=22,h=11;
        round(g,x,y,w,h,on?GREEN:SWITCH_OFF);
        int kx=on?x+w-10:x+2;
        round(g,kx,y+2,8,7,0xFFFFFFFF);
    }

    private static final String[] STAR={
            "....X....",
            "....X....",
            "...XXX...",
            "XXXXXXXXX",
            ".XXXXXXX.",
            "..XXXXX..",
            "..XXXXX..",
            ".XXX.XXX.",
            ".XX...XX.",
            "X.......X"};
    /** 9x10 pixel five-point star. */
    public static void star(GuiGraphicsExtractor g,int x,int y,int color){
        for(int r=0;r<STAR.length;r++){
            String row=STAR[r];int c=0;
            while(c<row.length()){
                if(row.charAt(c)!='X'){c++;continue;}
                int start=c;while(c<row.length()&&row.charAt(c)=='X')c++;
                g.fill(x+start,y+r,x+c,y+r+1,color);
            }
        }
    }

    public static boolean inside(double mx,double my,int x,int y,int w,int h){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}

    public static String fit(String s,int width){return font().plainSubstrByWidth(s,Math.max(1,width));}

    public static void text(GuiGraphicsExtractor g,String s,int x,int y,int color){g.text(font(),s,x,y,color,false);}
    public static void centered(GuiGraphicsExtractor g,String s,int cx,int y,int color){g.text(font(),s,cx-font().width(s)/2,y,color,false);}
}
