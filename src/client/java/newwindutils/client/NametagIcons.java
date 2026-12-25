package newwindutils.client;

import java.util.*;
import java.util.function.ToIntFunction;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;

/** Immutable timer snapshots and shared world/menu icon layout. No tracking writes. */
public final class NametagIcons {
    public record Icon(String itemId,Component name,Component time,float factor){}
    public record Settings(int size,int gap,int perRow,boolean labels,boolean seconds){}
    public record Snapshot(List<Icon> icons,Settings settings){
        public static final Snapshot EMPTY=new Snapshot(List.of(),new Settings(16,4,4,false,true));
        public Snapshot{icons=List.copyOf(icons);}
    }
    public record Prepared(Icon icon,ItemStackRenderState state){}
    public record Placement(Icon icon,float x,float y){}
    public record Layout(List<Placement> placements,int width,int height,int top,int bottom){public Layout{placements=List.copyOf(placements);}}
    private static ItemModelResolver resolver;
    private NametagIcons(){}
    public static String itemFor(String effect){
        return switch(EffectKind.ofEffect(effect)){
            case BIND->"minecraft:ender_pearl";case GAPPLE->"minecraft:golden_apple";
            case ELYTRA->"minecraft:elytra";case FOOD->"minecraft:cooked_beef";
            default->switch(effect){
                case "status:minecraft:poison"->"minecraft:spider_eye";
                case "status:minecraft:wither"->"minecraft:wither_rose";
                case "status:minecraft:slowness"->"minecraft:cobweb";
                case "status:minecraft:weakness"->"minecraft:fermented_spider_eye";
                case "status:minecraft:blindness","status:minecraft:darkness"->"minecraft:ink_sac";
                case "status:minecraft:glowing"->"minecraft:glow_ink_sac";
                case "status:minecraft:levitation"->"minecraft:shulker_shell";
                default->effect.startsWith("status:")?"minecraft:potion":"minecraft:clock";
            };
        };
    }
    public static float factor(ActiveEffectTimer timer,long now,NewwindUtilsConfig c){
        if(!c.nametagIconShrink || timer.durationTicks()==Integer.MAX_VALUE)return 1;
        return c.nametagIconMinimum+(1-c.nametagIconMinimum)*timer.progress(now);
    }
    public static Snapshot snapshot(List<ActiveEffectTimer> timers,long now,NewwindUtilsConfig c){
        if(c.nametagContent==NewwindUtilsConfig.NametagContent.TEXT)return Snapshot.EMPTY;
        List<Icon> icons=new ArrayList<>();
        for(var timer:timers)if(timer.remainingTicks(now)>0){
            int color=c.nametagTimeColors?NametagHud.timeColor(timer.progress(now)):c.nametagColor.rgb(c);
            var name=Component.literal(timer.displayName()).withStyle(s->s.withColor(color).withBold(c.nametagBold));
            var time=Component.literal((timer.displayName().startsWith("~")?"~":"")+OpponentEffectPolicy.time(timer,now,c.nametagDecimals)).withStyle(s->s.withColor(color).withBold(c.nametagBold));
            icons.add(new Icon(itemFor(timer.effectId()),name,time,factor(timer,now,c)));
        }
        return new Snapshot(icons,new Settings(c.nametagIconSize,c.nametagIconSpacing,c.nametagIconsPerRow,c.nametagContent==NewwindUtilsConfig.NametagContent.ICONS_LABELS,c.nametagIconSeconds));
    }
    public static Layout layout(Snapshot snapshot,ToIntFunction<Component> width){
        var s=snapshot.settings();int lines=(s.labels()?1:0)+(s.seconds()?1:0),textHeight=lines*10;
        int step=s.size()+textHeight+s.gap()+4,totalWidth=0;
        List<Placement> positions=new ArrayList<>();
        for(int start=0;start<snapshot.icons().size();start+=s.perRow()){
            var row=snapshot.icons().subList(start,Math.min(start+s.perRow(),snapshot.icons().size()));
            List<Integer> widths=new ArrayList<>();int rowWidth=0;
            for(Icon icon:row){int w=s.size();if(s.labels())w=Math.max(w,width.applyAsInt(icon.name()));if(s.seconds())w=Math.max(w,width.applyAsInt(icon.time()));widths.add(w);rowWidth+=w+s.gap();}
            rowWidth-=s.gap();totalWidth=Math.max(totalWidth,rowWidth);float x=-rowWidth/2F;
            for(int i=0;i<row.size();i++){positions.add(new Placement(row.get(i),x+widths.get(i)/2F,-s.size()/2F-(start/s.perRow())*step));x+=widths.get(i)+s.gap();}
        }
        int rows=(snapshot.icons().size()+s.perRow()-1)/s.perRow();
        int top=rows==0?0:-s.size()-(rows-1)*step,bottom=rows==0?0:textHeight+2;
        return new Layout(positions,totalWidth,bottom-top,top,bottom);
    }
    private static ItemStack stack(Icon icon){return new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(icon.itemId())).orElse(Items.CLOCK));}
    public static List<Prepared> prepare(Snapshot snapshot,LivingEntity player){
        if(snapshot.icons().isEmpty())return List.of();
        if(resolver==null)resolver=new ItemModelResolver(Minecraft.getInstance().getModelManager());
        List<Prepared> result=new ArrayList<>();
        for(Icon icon:snapshot.icons()){var state=new ItemStackRenderState();resolver.updateForLiving(state,stack(icon),ItemDisplayContext.GUI,player);result.add(new Prepared(icon,state));}
        return List.copyOf(result);
    }
    public static void world(NametagHud.Frame frame,PoseStack pose,SubmitNodeCollector collector,int light){
        var client=Minecraft.getInstance();var snapshot=frame.icons();var s=snapshot.settings();var layout=layout(snapshot,client.font::width);
        for(int i=0;i<layout.placements().size();i++){
            var p=layout.placements().get(i);float size=s.size()*p.icon().factor();
            if(i<frame.preparedIcons().size()){
                pose.pushPose();pose.translate(p.x(),p.y(),0);pose.scale(size,-size,size);
                frame.preparedIcons().get(i).state().submit(pose,collector,light,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,0);pose.popPose();
            }
            int line=0;
            if(s.labels())worldText(frame,pose,collector,p.icon().name(),p.x(),p.y()+s.size()/2F+2+line++*10,light);
            if(s.seconds())worldText(frame,pose,collector,p.icon().time(),p.x(),p.y()+s.size()/2F+2+line*10,light);
        }
    }
    private static void worldText(NametagHud.Frame frame,PoseStack pose,SubmitNodeCollector collector,Component text,float center,float y,int light){
        float w=Minecraft.getInstance().font.width(text)/2F;
        if(frame.style().background()!=0)collector.submitTextBackground(pose,center-w-2,y-1,center+w+2,y+10,frame.style().background(),net.minecraft.client.gui.Font.DisplayMode.NORMAL,light);
        if((frame.style().textColor()>>>24)!=0)collector.submitText(pose,center-w,y,text.getVisualOrderText(),frame.style().shadow(),net.minecraft.client.gui.Font.DisplayMode.NORMAL,light,frame.style().textColor(),0,0);
    }
    public static void preview(GuiGraphicsExtractor g,NametagHud.Frame frame){
        var font=Minecraft.getInstance().font;var s=frame.icons().settings();
        for(var p:layout(frame.icons(),font::width).placements()){
            float size=s.size()*p.icon().factor();var pose=g.pose();pose.pushMatrix();pose.translate(p.x()-size/2,p.y()-size/2);pose.scale(size/16,size/16);g.fakeItem(stack(p.icon()),0,0);pose.popMatrix();
            int line=0;if(s.labels())previewText(g,frame,p.icon().name(),p.x(),p.y()+s.size()/2F+2+line++*10);
            if(s.seconds())previewText(g,frame,p.icon().time(),p.x(),p.y()+s.size()/2F+2+line*10);
        }
    }
    private static void previewText(GuiGraphicsExtractor g,NametagHud.Frame frame,Component text,float center,float y){
        var font=Minecraft.getInstance().font;int x=Math.round(center-font.width(text)/2F),yy=Math.round(y);
        if(frame.style().background()!=0)g.fill(x-2,yy-1,x+font.width(text)+2,yy+10,frame.style().background());g.text(font,text,x,yy,frame.style().textColor(),frame.style().shadow());
    }
}
