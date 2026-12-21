package newwindutils.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;
public final class MenuTheme {
    public static final int BG=0xF4111813,PANEL=0xF01B261F,EDGE=0xFF4D6B58,ACCENT=0xFF3FCB7E,TEXT=0xFFF0FBF4,MUTED=0xFFA8C2B1;
    public static void panel(GuiGraphicsExtractor g,int x,int y,int w,int h){
        if(w<4||h<4)return;g.fill(x+3,y+3,x+w+3,y+h+3,0x66000000);g.fill(x,y,x+w,y+h,BG);g.outline(x,y,w,h,0xFF0C120E);g.outline(x+1,y+1,w-2,h-2,EDGE);
        for(int dx:new int[]{0,w-10})for(int dy:new int[]{0,h-10}){int a=x+dx+2,b=y+dy+2;g.fill(a,b,a+6,b+2,ACCENT);g.fill(a,b,a+2,b+6,ACCENT);}
    }
    public static void tile(GuiGraphicsExtractor g,int x,int y,int w,int h,boolean hover){g.fill(x,y,x+w,y+h,hover?0xFF24452F:PANEL);g.outline(x,y,w,h,hover?ACCENT:EDGE);g.fill(x+1,y+1,x+w-1,y+2,hover?0xFF8FE3B2:0xFF324A3B);}
    public static void heading(GuiGraphicsExtractor g,String text,int center,int y,int available){var font=Minecraft.getInstance().font;float scale=Math.min(1.5F,available/(float)Math.max(1,font.width(text)));var pose=g.pose();pose.pushMatrix();pose.translate(center,y);pose.scale(scale,scale);g.text(font,text,-font.width(text)/2,0,TEXT,true);pose.popMatrix();}
    public static Builder builder(Component text,Button.OnPress action){return new Builder(text,action);}
    public static final class Builder extends Button.Builder {
        private final Component text;private final Button.OnPress action;private int x,y,w=150,h=20;private Tooltip tip;private Button.CreateNarration narration;
        Builder(Component text,Button.OnPress action){super(text,action);this.text=text;this.action=action;}
        @Override public Builder pos(int x,int y){this.x=x;this.y=y;return this;}
        @Override public Builder width(int w){this.w=w;return this;}
        @Override public Builder size(int w,int h){this.w=w;this.h=h;return this;}
        @Override public Builder bounds(int x,int y,int w,int h){return pos(x,y).size(w,h);}
        @Override public Builder tooltip(Tooltip tip){this.tip=tip;return this;}
        @Override public Builder createNarration(Button.CreateNarration n){narration=n;return this;}
        @Override public Button build(){var b=new ThemedButton(x,y,w,h,text,action,narration);if(tip!=null)b.setTooltip(tip);return b;}
    }
    private static final class ThemedButton extends Button {
        ThemedButton(int x,int y,int w,int h,Component text,OnPress action,CreateNarration n){super(x,y,w,h,text,action,n==null?DEFAULT_NARRATION:n);}
        @Override protected void extractContents(GuiGraphicsExtractor g){int mx=g.mouseX(),my=g.mouseY();float tick=g.partialTicks();
            tile(g,getX(),getY(),getWidth(),getHeight(),active&&(isHovered()||isFocused()));var font=Minecraft.getInstance().font;
            String s=font.plainSubstrByWidth(getMessage().getString(),Math.max(1,getWidth()-10));g.centeredText(font,s,getX()+getWidth()/2,getY()+(getHeight()-8)/2,active?TEXT:0xFF778D80
);
        }
    }
}
