package newwindutils.client;

import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class NametagHud {
    private NametagHud() {}
    public record Style(float scale,int spacing,int background,boolean shadow,int textColor) {
        /** textColor carries the opacity; each line's own style sets its color. */
        public static final Style DEFAULT = new Style(1,3,0x40000000,true,0xFFFFFFFF);
    }
    public record Frame(List<Component> lines, double height, Style style,NametagIcons.Snapshot icons,List<NametagIcons.Prepared> preparedIcons) {
        public static final Frame EMPTY = new Frame(List.of(), 0, Style.DEFAULT);
        public Frame(List<Component> lines,double height,Style style){this(lines,height,style,NametagIcons.Snapshot.EMPTY,List.of());}
        public Frame(List<Component> lines,double height) { this(lines,height,Style.DEFAULT); }
        public Frame { lines = List.copyOf(lines);preparedIcons=List.copyOf(preparedIcons); }
        public boolean isEmpty(){return lines.isEmpty() && icons.icons().isEmpty();}
        public Frame prepare(net.minecraft.world.entity.LivingEntity player){return new Frame(lines,height,style,icons,NametagIcons.prepare(icons,player));}
    }
    public interface Access {
        Frame newwindutils$getTimers();
        void newwindutils$setTimers(Frame frame);
    }
    public static Frame frame(List<ActiveEffectTimer> timers,long now,NewwindUtilsConfig config) {
        return new Frame(config.nametagContent==NewwindUtilsConfig.NametagContent.TEXT?lines(timers,now,config):List.of(),config.nametagHeight,
                new Style(config.nametagScale,config.nametagLineSpacing,
                        config.nametagBackground && config.nametagBackgroundOpacity>0 ? config.nametagBackgroundOpacity<<24|config.nametagBackgroundColor : 0,
                        config.nametagShadow,config.nametagTextOpacity<<24|0xFFFFFF),NametagIcons.snapshot(timers,now,config),List.of());
    }
    public static List<Component> lines(List<ActiveEffectTimer> timers,long now) {
        return lines(timers,now,new NewwindUtilsConfig());
    }
    public static List<Component> lines(List<ActiveEffectTimer> timers,long now,NewwindUtilsConfig config) {
        List<Component> lines=new ArrayList<>();
        for(ActiveEffectTimer timer:timers) {
            if(timer.remainingTicks(now)<=0) continue;
            int color=config.nametagTimeColors?timeColor(timer.progress(now)):config.nametagColor.rgb(config);
            String text=timer.displayName()+": "+OpponentEffectPolicy.time(timer,now,config.nametagDecimals);
            lines.add(Component.literal(text).withStyle(style->style.withColor(color).withBold(config.nametagBold)));
        }
        if(config.nametagLayout==NewwindUtilsConfig.NametagLayout.INLINE && !lines.isEmpty()) {
            var joined=Component.empty();
            for(int i=0;i<lines.size();i++) {
                if(i>0) joined.append(Component.literal("  |  ").withStyle(ChatFormatting.GRAY));
                joined.append(lines.get(i));
            }
            return List.of(joined);
        }
        return List.copyOf(lines);
    }
    static int timeColor(float progress) {
        return progress>0.66F?0x5FD65F:progress>0.33F?0xE3C34A:0xE05A5A;
    }
}
