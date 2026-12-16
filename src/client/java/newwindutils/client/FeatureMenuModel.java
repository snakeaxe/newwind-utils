package newwindutils.client;

import java.util.*;

/** Layout and navigation data independent of Minecraft rendering. */
public final class FeatureMenuModel {
    public enum Tab { FEATURES("Features"),SETTINGS("Settings");public final String label;Tab(String label){this.label=label;} }
    public record Card(String id,String title,String subtitle,String description,String icon,int accent,Tab tab){}
    private static final List<Card> CARDS=List.of(
        new Card("dungeons","Dungeon Stats","Loot, runs and leaderboards","Track dungeon earnings, chests, kills and personal bests.","minecraft:chest",0xFFFFCA6A,Tab.FEATURES),
        new Card("dailies","Dailies","Daily rewards","Automatic /daily with cooldown tracking.","minecraft:clock",0xFFFFCA6A,Tab.FEATURES),
        new Card("welcome","Auto Welcome Back","Welcome joining players","Send a customizable welcome in public chat.","minecraft:oak_sign",0xFF72D6B2,Tab.FEATURES),
        new Card("turkey","Turkey-Chan","Spawn alerts and waypoint","Find the coordinates announced in chat.","minecraft:feather",0xFFFF70DC,Tab.FEATURES),
        new Card("auctions","Auction reminders","Watch selected auctions","Set an alert from an AH auction and follow its countdown.","minecraft:gold_ingot",0xFFFFCA6A,Tab.FEATURES),
        new Card("items","Item search","Gods and upgrades","Browse items, abilities, upgrades and material costs.","minecraft:enchanted_book",0xFF66B8FF,Tab.FEATURES),
        new Card("wardrobe","Wardrobe","Plan your loadout","Preview your player loadout, health, defense and effects.","minecraft:armor_stand",0xFFB792FF,Tab.FEATURES),
        new Card("keys","Key drops","Explore rewards","Open a key's drop list and inspect each reward.","minecraft:tripwire_hook",0xFFFFCA6A,Tab.FEATURES),
        new Card("reminders","Bind reminders","Binds and arrow effects","Custom prompts for binds, Poison, Wither and other tracked effects.","minecraft:bell",0xFFFFCA6A,Tab.FEATURES),
        new Card("target","Target HUD","Screen or nametag","Choose a display mode, edit its look and preview timers.","minecraft:clock",0xFF66B8FF,Tab.SETTINGS),
        new Card("self","Self HUD","Your active binds","Choose which effects appear on your self overlay.","minecraft:shield",0xFF72D6B2,Tab.SETTINGS),
        new Card("effects","Opponent effects","Poison, Wither and arrows","Show server-reported effects and labeled weapon/arrow estimates.","minecraft:lingering_potion",0xFF72D6B2,Tab.SETTINGS)
    );
    public record Layout(int x,int y,int width,int height,int viewX,int viewY,int viewWidth,int viewHeight,int columns,int cardWidth,int cardHeight,int gap) {
        public int totalHeight(int cards){return ((cards+columns-1)/columns)*(cardHeight+gap)-gap;}
        public double maxScroll(int cards){return Math.max(0,totalHeight(cards)-viewHeight);}
        public double clampScroll(double value,int cards){return Math.max(0,Math.min(maxScroll(cards),value));}
        public boolean inView(double px,double py){return px>=viewX && px<viewX+viewWidth && py>=viewY && py<viewY+viewHeight;}
    }
    private FeatureMenuModel(){}
    public static List<Card> cards(Tab tab){return CARDS.stream().filter(card->card.tab()==tab).toList();}
    public static List<Card> all(){return CARDS;}
    public static Layout layout(int screenWidth,int screenHeight,Tab tab){
        int width=Math.min(screenWidth-24,Math.min(520,Math.max(280,(int)(screenWidth*0.68)))),height=Math.min(screenHeight-24,Math.min(344,Math.max(224,(int)(screenHeight*0.76)))),x=(screenWidth-width)/2,y=(screenHeight-height)/2;
        int vw=width-42,vh=Math.max(60,height-120),columns=Math.max(1,Math.min(3,(vw+10)/172));
        columns=Math.min(columns,cards(tab).size());if(cards(tab).size()==4 && columns>2)columns=2;
        int gap=8,cw=(vw-(columns-1)*gap)/columns,ch=Math.min(64,vh);
        return new Layout(x,y,width,height,x+16,y+80,vw,vh,columns,cw,ch,gap);
    }
}