package newwindutils.client;

import java.util.*;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;

/** One rendering path for live popups and the settings preview. */
public final class ReminderAppearance {
    private ReminderAppearance(){}
    public static void clamp(NewwindUtilsConfig c){
        if(!Double.isFinite(c.bindReminderScale))c.bindReminderScale=1.2;
        c.bindReminderScale=Math.max(0.5,Math.min(3,c.bindReminderScale));
        c.bindReminderColor&=0xFFFFFF;
        c.bindReminderBackgroundOpacity=Math.max(0,Math.min(255,c.bindReminderBackgroundOpacity));
        c.bindReminderBackgroundColor&=0xFFFFFF;
        c.bindReminderTextOpacity=Math.max(0,Math.min(255,c.bindReminderTextOpacity));
        if(c.bindReminderFont==null || Identifier.tryParse(c.bindReminderFont)==null)c.bindReminderFont="minecraft:default";
    }
    public static Style style(NewwindUtilsConfig c){
        Identifier id=Identifier.tryParse(c.bindReminderFont==null?"minecraft:default":c.bindReminderFont);
        return Style.EMPTY.withFont(new FontDescription.Resource(id==null?Identifier.withDefaultNamespace("default"):id))
                .withBold(c.bindReminderBold).withItalic(c.bindReminderItalic);
    }
    public static Component text(String message,NewwindUtilsConfig c){return Component.literal(message).setStyle(style(c));}
    public static float fit(double requested,int textWidth,int textHeight,int availableWidth,int availableHeight){
        double desired=Double.isFinite(requested)?Math.max(0.5,Math.min(3,requested)):1.2;
        return (float)Math.max(0.01,Math.min(desired,Math.min(Math.max(1,availableWidth)/(double)Math.max(1,textWidth+14),Math.max(1,availableHeight)/(double)Math.max(1,textHeight+7))));
    }
    public static int fadedColor(int rgb,double alpha){return ((int)(Math.max(0,Math.min(1,alpha))*255)<<24)|(rgb&0xFFFFFF);}
    /** Returns {x,y,w,h} of the drawn box on screen, or null when nothing was drawn. */
    public static float[] draw(GuiGraphicsExtractor g,Font font,NewwindUtilsConfig c,List<String> messages,float center,float top,int availableWidth,int availableHeight,double alpha){
        if(messages.isEmpty() || alpha<=0.03)return null;
        List<Component> lines=new ArrayList<>();
        // Keep simultaneous reminders compact; measure the selected font/style, not default glyphs.
        for(String value:messages.subList(0,Math.min(2,messages.size()))){
            String s=value;int max=(int)(Math.max(1,availableWidth)/Math.max(0.5,c.bindReminderScale))-14;
            if(font.width(text(s,c))>max){while(!s.isEmpty() && font.width(text(s+"...",c))>max)s=s.substring(0,s.offsetByCodePoints(s.length(),-1));s+="...";}
            lines.add(text(s,c));
        }
        int w=lines.stream().mapToInt(font::width).max().orElse(0),h=lines.size()*12;
        float scale=fit(c.bindReminderScale,w,h,availableWidth,availableHeight);
        var pose=g.pose();pose.pushMatrix();pose.translate(center,top);pose.scale(scale,scale);
        if(c.bindReminderBackgroundOpacity>0)g.fill(-w/2-7,-5,w/2+7,h+2,((int)(c.bindReminderBackgroundOpacity*alpha)<<24)|c.bindReminderBackgroundColor);
        int color=fadedColor(c.bindReminderColor,alpha*c.bindReminderTextOpacity/255);
        for(int i=0;i<lines.size();i++)g.text(font,lines.get(i),-font.width(lines.get(i))/2,i*12,color,c.bindReminderShadow);
        pose.popMatrix();
        return new float[]{center+(-w/2F-7)*scale,top-5*scale,(w+14)*scale,(h+7)*scale};
    }
}
