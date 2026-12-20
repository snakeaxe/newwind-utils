package newwindutils.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Pixel-drawn armory panels: no resource pack or custom font required. */
final class ArmoryTheme {
    static final int GOLD=0xFFB69557,LIGHT=0xFFF1D59A,PLUM=0xFF271D30;
    static void panel(GuiGraphicsExtractor g,int x,int y,int w,int h){
        g.fill(x+3,y+3,x+w+3,y+h+3,0x90000000);g.fill(x,y,x+w,y+h,0xFA17121D);
        g.outline(x,y,w,h,GOLD);g.outline(x+3,y+3,w-6,h-6,0xFF55405D);
        for(int dx:new int[]{0,w-14})for(int dy:new int[]{0,h-14}){
            int a=x+dx+5,b=y+dy+5;g.outline(a,b,5,5,LIGHT);g.fill(a+2,b+2,a+3,b+3,0xFF74558A);
        }
    }
    static Button button(String label,int x,int y,int w,int h,Runnable action,boolean selected){
        return new Button(x,y,w,h,Component.literal(label),b->action.run(),supplier->supplier.get()){
            @Override protected void extractContents(GuiGraphicsExtractor g){int mx=g.mouseX(),my=g.mouseY();float tick=g.partialTicks();
                boolean over=active&&(isHovered()||isFocused());int a=getX(),b=getY(),ww=getWidth(),hh=getHeight();
                g.fill(a+1,b,a+ww-1,b+hh,selected?0xFF51335E:over?0xFF3D2C46:PLUM);
                g.outline(a,b,ww,hh,selected||over?LIGHT:active?GOLD:0xFF594B60);
                g.fill(a+2,b+1,a+ww-2,b+2,selected?0xFFB88BC7:0xFF624D69);
                var font=Minecraft.getInstance().font;g.centeredText(font,font.plainSubstrByWidth(getMessage().getString(),Math.max(1,ww-8)),a+ww/2,b+(hh-8)/2,active?0xFFF1E7D7:0xFF9B8D9F);
            }
        };
    }
}
