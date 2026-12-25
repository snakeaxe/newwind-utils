package newwindutils.client;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.level.*;
import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import net.minecraft.client.renderer.rendertype.RenderTypes;

public final class TurkeyAlerts {
    private static TurkeyAnnouncement.Location target;
    private static Object connection;
    private static String dimension="";
    private static long popupUntil;
    private static final RenderStateDataKey<List<Vec3>> KEY=RenderStateDataKey.create(()->"newwindutils:turkey");
    public static void clear(){target=null;popupUntil=0;}
    public static void notice(String text,boolean overlay){
        var c=Minecraft.getInstance();if(overlay || c.level==null || !NewwindUtilsConfigManager.get().turkeyAlerts)return;
        if(TurkeyAnnouncement.killed(text)){clear();return;}
        var found=TurkeyAnnouncement.spawn(text);if(found==null)return;
        boolean duplicate=found.equals(target) && System.currentTimeMillis()<popupUntil;
        target=found;connection=c.getConnection();dimension=c.level.dimension().toString();
        if(!duplicate)popupUntil=System.currentTimeMillis()+6000;
    }
    public static void register(){
        ClientTickEvents.END_CLIENT_TICK.register(c->{if(c.getConnection()!=connection || c.level==null || !NewwindUtilsConfigManager.get().turkeyAlerts){clear();connection=c.getConnection();}});
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,Identifier.fromNamespaceAndPath("newwindutils","turkey"),(g,d)->{
            var c=Minecraft.getInstance();var cfg=NewwindUtilsConfigManager.get();if(target==null || c.player==null || c.level==null || c.gui.hud.isHidden() || !cfg.turkeyAlerts)return;
            int w=c.getWindow().getGuiScaledWidth();boolean same=dimension.equals(c.level.dimension().toString());
            String line="Turkey-Chan: "+target.x()+" "+target.y()+" "+target.z();
            if(same)line+=" | "+(int)c.player.position().distanceTo(new Vec3(target.x(),target.y(),target.z()))+" blocks";else line+=" | other dimension";
            if(cfg.turkeyWaypoint)label(g,c.font.plainSubstrByWidth(line,w-12),w/2,42,0xFFFFC45C);
            if(System.currentTimeMillis()<popupUntil)label(g,"Turkey-Chan spawned!",w/2,70,0xFFFF70DC);
        });
        LevelExtractionEvents.END_EXTRACTION.register(ctx->{
            var c=Minecraft.getInstance();var cfg=NewwindUtilsConfigManager.get();Vec3 point=null;
            if(target!=null && c.level!=null && !c.gui.hud.isHidden() && cfg.turkeyAlerts && cfg.turkeyWaypoint && dimension.equals(c.level.dimension().toString()))point=new Vec3(target.x()+0.5,target.y(),target.z()+0.5);
            ((FabricRenderState)(Object)ctx.levelState()).setData(KEY,point==null?List.of():List.of(point));
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
            var pointsState=((FabricRenderState)(Object)ctx.levelState()).getDataOrDefault(KEY,List.of());if(pointsState.isEmpty())return;Vec3 p=pointsState.getFirst();
            Vec3 cam=ctx.levelState().cameraRenderState.pos;
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.linesTranslucentNoDepthWrite(),(pose,b)->{
                Vec3[] points={p.add(-1,0,-1),p.add(1,0,-1),p.add(1,0,1),p.add(-1,0,1),p.add(-1,0,-1),p,p.add(0,32,0)};
                for(int i=1;i<points.length;i++){Vec3 a=points[i-1],z=points[i],n=z.subtract(a).normalize();
                    for(Vec3 v:List.of(a,z))b.addVertex(pose,(float)(v.x-cam.x),(float)(v.y-cam.y),(float)(v.z-cam.z)).setColor(0xFFFF70DC).setNormal(pose,(float)n.x,(float)n.y,(float)n.z).setLineWidth(3);
                }
            });
        });
    }
    private static void label(net.minecraft.client.gui.GuiGraphicsExtractor g,String s,int center,int y,int color){
        var font=Minecraft.getInstance().font;var colors=NewwindUtilsConfigManager.get().colors("turkey");int half=font.width(s)/2,back=colors.background(0);
        if((back>>>24)!=0)g.fill(center-half-4,y-3,center+half+4,y+11,back);
        g.centeredText(font,s,center,y,colors.text(color));
    }
    public static void open(Screen parent){var c=NewwindUtilsConfigManager.get();Minecraft.getInstance().gui.setScreen(new SimpleSettingsScreen(parent,"Turkey-Chan alerts","Spawn alert and coordinate marker; clears on kill or disconnect.",()->List.of(
        SimpleSettingsScreen.action(()->"Alerts: "+c.turkeyAlerts,()->{c.turkeyAlerts=!c.turkeyAlerts;if(!c.turkeyAlerts)clear();}),
        SimpleSettingsScreen.action(()->"Waypoint: "+c.turkeyWaypoint,()->c.turkeyWaypoint=!c.turkeyWaypoint),
        SimpleSettingsScreen.action(()->"Clear current waypoint",TurkeyAlerts::clear))));}
}
