package newwindutils.client;

public class NewwindUtilsConfig {
    public boolean readableObscuraJoins=true;
    public boolean turkeyAlerts=true, turkeyWaypoint=true;
    public boolean autoWelcomeEnabled=false;
    public int welcomeJoinDelaySeconds=3,welcomeCooldownSeconds=5;
    public boolean autoDaily=false;
    public boolean autoVote=false;
    public String dailiesServer="";
    public java.util.Map<String,Long> dailyReadyAt=new java.util.HashMap<>();
    public boolean welcomeWhitelistOnly=false;
    public String welcomeWhitelist="",welcomeBlacklist="";
    public String autoWelcomeMessage="WB {player}";

    // Troll tab
    public boolean trollLikeEnabled=false,trollDislikeEnabled=false;
    /** When each auto /like or /dislike may run again, keyed server/player/command (from the server's cooldown reply). */
    public java.util.Map<String,Long> trollVoteReadyAt=new java.util.HashMap<>();
    public String trollLikeList="",trollDislikeList="";
    public boolean trollGgEnabled=false;
    public String trollGgWinMessage="GG",trollGgLoseMessage="GG, nice fight";
    public int trollGgCooldownSeconds=5;

    public boolean auctionRemindersEnabled=true,auctionShowTimers=true,auctionShowPopup=true;
    public int auctionLeadSeconds=90;
    public double auctionX=50,auctionY=0,auctionScale=1,auctionPopupX=50,auctionPopupY=25,auctionPopupScale=1.4;
    public java.util.List<AuctionReminderLogic.Entry> auctionReminders=new java.util.ArrayList<>();

    private static final int DEFAULT_STASIS_DURATION_TICKS = 10 * 20;
    private static final int DEFAULT_STASIS_UPGRADED_DURATION_TICKS = 15 * 20;
    private static final int DEFAULT_INSIPID_DURATION_TICKS = 10 * 20;
    private static final int DEFAULT_INSIPID_UPGRADED_DURATION_TICKS = 15 * 20;
    private static final int DEFAULT_INSIPID_BRIEF_FOOD_DURATION_TICKS = 2 * 20;
    private static final int DEFAULT_ACROPSIS_DURATION_TICKS = 10 * 20;
    private static final int DEFAULT_ACROPSIS_UPGRADED_DURATION_TICKS = 15 * 20;
    private static final int DEFAULT_VOID_LEGGINGS_DURATION_TICKS = 7 * 20;
    private static final int DEFAULT_VOID_LEGGINGS_UPGRADED_DURATION_TICKS = 14 * 20;
    private static final int DEFAULT_BRAXLION_DURATION_TICKS = 5 * 20;
    private static final int DEFAULT_EASTER_LEGGINGS_BIND_DURATION_TICKS = 10 * 20;
    private static final int DEFAULT_EASTER_LEGGINGS_CLIP_DURATION_TICKS = 10 * 20;

    public double nametagHeight = 0.65;
    public float nametagScale = 1.0F;
    public int nametagLineSpacing = 3;
    public int nametagDecimals = 1;
    public boolean nametagShadow = true;
    public boolean nametagBold = false;
    public boolean nametagBackground = true;
    public int nametagBackgroundOpacity = 64;
    public boolean nametagTimeColors = false;
    public NametagLayout nametagLayout = NametagLayout.STACKED;
    public NametagColor nametagColor = NametagColor.WHITE;
    public int nametagColorR = 255;
    public int nametagColorG = 255;
    public int nametagColorB = 255;
    public boolean showServerCooldowns = true;
    public boolean showRawSelfCooldowns = false;
    public int sharpenEmbersPerLevel=90;
    public int sharpenEggsPerLevel=90;
    public int reinforceCoinsPerLevel=90;
    public int reinforceRemsPerLevel=90;
    public int embersPerEgg=4;
    public int eggsPerStack=64;
    public boolean showOpponentEffects=false,estimateOpponentEffects=true;
    public double arrowStatusTimeMultiplier=1.0;
    public int grimWitherTicks=120,exodianWitherTicks=120,peristalPoisonTicks=100,peristalUpgradedPoisonTicks=180;
    public boolean bindRemindersEnabled=false;
    public double bindReminderLeadSeconds=1.0,bindReminderPopupSeconds=0.9;
    public int bindReminderYPercent=35;
    public double bindReminderScale=1.2;
    public int bindReminderColor=0xFFF1C9,bindReminderBackgroundOpacity=75;
    public String bindReminderFont="minecraft:default";
    public boolean bindReminderBold=false,bindReminderItalic=false,bindReminderShadow=true;
    public java.util.Map<String,BindReminderRule> bindReminderRules=defaultReminderRules();
    private static java.util.Map<String,BindReminderRule> defaultReminderRules(){
        var rules=new java.util.LinkedHashMap<String,BindReminderRule>();rules.put("bind",new BindReminderRule(true,"Bind {player}"));rules.put("gapple_bind",new BindReminderRule(false,"Gapple bind {player}"));rules.put("elytra_bind",new BindReminderRule(false,"Elytra bind {player}"));rules.put("food_bind",new BindReminderRule(false,"Food bind {player}"));rules.put("status:minecraft:poison",new BindReminderRule(false,"Refresh {effect} on {player}"));rules.put("status:minecraft:wither",new BindReminderRule(false,"Refresh {effect} on {player}"));return rules;
    }
    public java.util.Map<String,WardrobeModel.Piece> wardrobe=new java.util.LinkedHashMap<>();
    public boolean wardrobeUpgradeFlatHp=false;
    public java.util.List<CatalogIdentity> catalogIdentities=new java.util.ArrayList<>();
    public java.util.Set<String> hiddenSelfEffects = new java.util.HashSet<>(java.util.List.of("other"));
    public java.util.Set<String> hiddenTargetEffects = new java.util.HashSet<>();
    public java.util.List<CustomItemRule> customItems = new java.util.ArrayList<>();

    public int hudX = 10;
    public int hudY = 10;
    public int maxTargetsShown = 3;
    public int targetCardSpacing = 6;

    // -1 anchors the panel to the right edge, independent of the hotbar.
    public int selfHudX = -1;
    public int selfHudY = 10;
    public boolean showSelfHud = true;
    // 0 means "not set yet": the first load copies the shared hudScale.
    public float selfHudScale = 0F;
    public boolean targetHudEnabled = true;
    public SelfHudStyle selfHudStyle = SelfHudStyle.BARS;
    // -1 = beside the crosshair
    public int selfBarsX = -1, selfBarsY = -1;
    public java.util.List<String> favoriteMods = new java.util.ArrayList<>();

    public int headSize = 20;
    public boolean showPlayerHeads = true;
    public float hudScale = 1.0F;
    public float nameScale = 1.35F;

    public TimerDisplayMode timerDisplayMode = TimerDisplayMode.BAR_AND_SECONDS;
    public TargetHudMode targetHudMode = TargetHudMode.SCREEN;
    public NametagContent nametagContent=NametagContent.TEXT;
    public int nametagIconSize=16,nametagIconSpacing=4,nametagIconsPerRow=4;
    public boolean nametagIconSeconds=true,nametagIconShrink=false;
    public float nametagIconMinimum=0.4F;
    public int barWidth = 110;
    public int barHeight = 6;

    public boolean colorBarsByRemainingTime = true;
    public boolean showOutline = true;
    public boolean shadowText = true;
    public boolean showOnlyLocalInflictedOnTargets = false;
    public boolean showOnlySelfTimers = false;

    public double focusMaxDistance = 48.0;
    public double focusMinDot = 0.55;
    public double focusDistanceWeight = 0.35;

    public int stasisDurationTicks = DEFAULT_STASIS_DURATION_TICKS;
    public int stasisUpgradedDurationTicks = DEFAULT_STASIS_UPGRADED_DURATION_TICKS;
    public int insipidDurationTicks = DEFAULT_INSIPID_DURATION_TICKS;
    public int insipidUpgradedDurationTicks = DEFAULT_INSIPID_UPGRADED_DURATION_TICKS;
    public int insipidBriefFoodDurationTicks = DEFAULT_INSIPID_BRIEF_FOOD_DURATION_TICKS;
    public int acropsisDurationTicks = DEFAULT_ACROPSIS_DURATION_TICKS;
    public int acropsisUpgradedDurationTicks = DEFAULT_ACROPSIS_UPGRADED_DURATION_TICKS;
    public int voidLeggingsDurationTicks = DEFAULT_VOID_LEGGINGS_DURATION_TICKS;
    public int voidLeggingsUpgradedDurationTicks = DEFAULT_VOID_LEGGINGS_UPGRADED_DURATION_TICKS;
    public int braxlionDurationTicks = DEFAULT_BRAXLION_DURATION_TICKS;
    public int easterLeggingsBindDurationTicks = DEFAULT_EASTER_LEGGINGS_BIND_DURATION_TICKS;
    public int easterLeggingsClipDurationTicks = DEFAULT_EASTER_LEGGINGS_CLIP_DURATION_TICKS;

    // Used when the colour preset is set to "Custom" (each value 0-255)
    public int customColorR = 74;
    public int customColorG = 163;
    public int customColorB = 255;

    public HudColorPreset colorPreset = HudColorPreset.OCEAN;

    public void clamp() {
        welcomeJoinDelaySeconds=clampInt(welcomeJoinDelaySeconds,0,WelcomeQueue.MAX_JOIN_DELAY_SECONDS);
        welcomeCooldownSeconds=clampInt(welcomeCooldownSeconds,1,WelcomeQueue.MAX_COOLDOWN_SECONDS);
        trollGgCooldownSeconds=clampInt(trollGgCooldownSeconds,1,60);
        if(trollVoteReadyAt==null)trollVoteReadyAt=new java.util.HashMap<>();trollVoteReadyAt.values().removeIf(java.util.Objects::isNull);if(trollLikeList==null)trollLikeList="";if(trollDislikeList==null)trollDislikeList="";
        if(trollGgWinMessage==null)trollGgWinMessage="GG";if(trollGgLoseMessage==null)trollGgLoseMessage="GG, nice fight";

        if(autoWelcomeMessage!=null)autoWelcomeMessage=autoWelcomeMessage.replace(":random:","").trim();
        if(dailyReadyAt==null)dailyReadyAt=new java.util.HashMap<>();dailyReadyAt.values().removeIf(java.util.Objects::isNull);if(dailiesServer==null)dailiesServer="";
        sharpenEmbersPerLevel=90;sharpenEggsPerLevel=90;reinforceCoinsPerLevel=90;reinforceRemsPerLevel=90;embersPerEgg=4;eggsPerStack=64;

        focusMaxDistance=64;focusMinDot=0.5;focusDistanceWeight=0.1;showOnlyLocalInflictedOnTargets=false;

        auctionLeadSeconds=Math.max(60,Math.min(120,auctionLeadSeconds));
        auctionX=AuctionReminderLogic.bounded(auctionX,0,100,50);auctionY=AuctionReminderLogic.bounded(auctionY,0,100,0);
        auctionPopupX=AuctionReminderLogic.bounded(auctionPopupX,0,100,50);auctionPopupY=AuctionReminderLogic.bounded(auctionPopupY,0,100,25);
        auctionScale=AuctionReminderLogic.bounded(auctionScale,0.5,3,1);auctionPopupScale=AuctionReminderLogic.bounded(auctionPopupScale,0.5,3,1.4);
        if(auctionReminders==null)auctionReminders=new java.util.ArrayList<>();
        auctionReminders.removeIf(e->e==null || e.id==null || e.server==null || e.name==null || e.end<=0);

        if(!Double.isFinite(arrowStatusTimeMultiplier))arrowStatusTimeMultiplier=1;arrowStatusTimeMultiplier=Math.max(0.1,Math.min(8,arrowStatusTimeMultiplier));
        grimWitherTicks=Math.max(0,Math.min(2400,grimWitherTicks));exodianWitherTicks=Math.max(0,Math.min(2400,exodianWitherTicks));peristalPoisonTicks=Math.max(0,Math.min(2400,peristalPoisonTicks));peristalUpgradedPoisonTicks=Math.max(0,Math.min(2400,peristalUpgradedPoisonTicks));
        if(bindReminderRules==null)bindReminderRules=defaultReminderRules();
        bindReminderRules.values().removeIf(java.util.Objects::isNull);
        for(var reminder:bindReminderRules.values())reminder.clamp();
        for(var e:defaultReminderRules().entrySet()){if(bindReminderRules.get(e.getKey())==null)bindReminderRules.put(e.getKey(),e.getValue());bindReminderRules.get(e.getKey()).clamp();}
        if(!Double.isFinite(bindReminderLeadSeconds))bindReminderLeadSeconds=1;bindReminderLeadSeconds=Math.max(0,Math.min(5,bindReminderLeadSeconds));
        if(!Double.isFinite(bindReminderPopupSeconds))bindReminderPopupSeconds=0.9;bindReminderPopupSeconds=Math.max(0.4,Math.min(2,bindReminderPopupSeconds));
        bindReminderYPercent=Math.max(15,Math.min(75,bindReminderYPercent));
        ReminderAppearance.clamp(this);
        if(wardrobe==null)wardrobe=new java.util.LinkedHashMap<>();
        wardrobe.entrySet().removeIf(e->e.getValue()==null || e.getValue().key()==null || !java.util.Set.of("HEAD","CHEST","LEGS","FEET","HAND","OFFHAND").contains(e.getKey()));
        sharpenEmbersPerLevel=clampInt(sharpenEmbersPerLevel,0,1000000);
        sharpenEggsPerLevel=clampInt(sharpenEggsPerLevel,0,1000000);
        reinforceCoinsPerLevel=clampInt(reinforceCoinsPerLevel,0,1000000);
        reinforceRemsPerLevel=clampInt(reinforceRemsPerLevel,0,1000000);
        embersPerEgg=clampInt(embersPerEgg,1,1000000);eggsPerStack=clampInt(eggsPerStack,1,1000000);
        if(catalogIdentities==null)catalogIdentities=new java.util.ArrayList<>();
        catalogIdentities.removeIf(v->v==null || !v.valid());
        if(hiddenSelfEffects==null)hiddenSelfEffects=new java.util.HashSet<>(java.util.List.of("other"));
        if(hiddenTargetEffects==null)hiddenTargetEffects=new java.util.HashSet<>();
        if (!Float.isFinite(nametagScale)) nametagScale = 1.0F;
        nametagScale = clampFloat(nametagScale, 0.5F, 3.0F);
        nametagLineSpacing = clampInt(nametagLineSpacing, 0, 12);
        nametagDecimals = clampInt(nametagDecimals, 0, 2);
        nametagBackgroundOpacity = clampInt(nametagBackgroundOpacity, 0, 255);
        nametagColorR = clampInt(nametagColorR, 0, 255);
        nametagColorG = clampInt(nametagColorG, 0, 255);
        nametagColorB = clampInt(nametagColorB, 0, 255);
        if (nametagColor == null) nametagColor = NametagColor.WHITE;
        if (nametagLayout == null) nametagLayout = NametagLayout.STACKED;
        if (!Double.isFinite(nametagHeight)) nametagHeight = 0.65;
        nametagHeight = clampDouble(nametagHeight, 0.05, 8.0);
        if (customItems == null) customItems = new java.util.ArrayList<>();
        customItems.removeIf(rule -> rule == null || !rule.valid());
        hudX = clampInt(hudX, 0, 5000);
        hudY = clampInt(hudY, 0, 5000);
        selfHudX = clampInt(selfHudX, -1, 5000);
        selfHudY = clampInt(selfHudY, 0, 5000);
        maxTargetsShown = clampInt(maxTargetsShown, 1, 8);
        targetCardSpacing = clampInt(targetCardSpacing, 0, 30);

        headSize = clampInt(headSize, 12, 48);
        hudScale = clampFloat(hudScale, 0.50F, 3.0F);
        if (!Float.isFinite(selfHudScale) || selfHudScale <= 0) selfHudScale = hudScale;
        selfHudScale = clampFloat(selfHudScale, 0.50F, 3.0F);
        if (selfHudStyle == null) selfHudStyle = SelfHudStyle.BARS;
        selfBarsX = clampInt(selfBarsX, -1, 5000);
        selfBarsY = clampInt(selfBarsY, -1, 5000);
        if (favoriteMods == null) favoriteMods = new java.util.ArrayList<>();
        favoriteMods.removeIf(java.util.Objects::isNull);
        nameScale = clampFloat(nameScale, 0.75F, 3.0F);

        barWidth = clampInt(barWidth, 40, 300);
        barHeight = clampInt(barHeight, 2, 20);

        focusMaxDistance = clampDouble(focusMaxDistance, 8.0, 128.0);
        focusMinDot = clampDouble(focusMinDot, 0.15, 0.95);
        focusDistanceWeight = clampDouble(focusDistanceWeight, 0.0, 2.0);

        // Item effect lengths are built-in data, not user appearance settings.
        stasisDurationTicks = DEFAULT_STASIS_DURATION_TICKS;
        stasisUpgradedDurationTicks = DEFAULT_STASIS_UPGRADED_DURATION_TICKS;
        insipidDurationTicks = DEFAULT_INSIPID_DURATION_TICKS;
        insipidUpgradedDurationTicks = DEFAULT_INSIPID_UPGRADED_DURATION_TICKS;
        insipidBriefFoodDurationTicks = DEFAULT_INSIPID_BRIEF_FOOD_DURATION_TICKS;
        acropsisDurationTicks = DEFAULT_ACROPSIS_DURATION_TICKS;
        acropsisUpgradedDurationTicks = DEFAULT_ACROPSIS_UPGRADED_DURATION_TICKS;
        voidLeggingsDurationTicks = DEFAULT_VOID_LEGGINGS_DURATION_TICKS;
        voidLeggingsUpgradedDurationTicks = DEFAULT_VOID_LEGGINGS_UPGRADED_DURATION_TICKS;
        braxlionDurationTicks = DEFAULT_BRAXLION_DURATION_TICKS;
        easterLeggingsBindDurationTicks = DEFAULT_EASTER_LEGGINGS_BIND_DURATION_TICKS;
        easterLeggingsClipDurationTicks = DEFAULT_EASTER_LEGGINGS_CLIP_DURATION_TICKS;
        grimWitherTicks=120;exodianWitherTicks=120;peristalPoisonTicks=100;peristalUpgradedPoisonTicks=180;arrowStatusTimeMultiplier=1;

        customColorR = clampInt(customColorR, 0, 255);
        customColorG = clampInt(customColorG, 0, 255);
        customColorB = clampInt(customColorB, 0, 255);

        if (timerDisplayMode == null) {
            timerDisplayMode = TimerDisplayMode.BAR_AND_SECONDS;
        }
        if (targetHudMode == null) targetHudMode = TargetHudMode.SCREEN;
        if(nametagContent==null)nametagContent=NametagContent.TEXT;
        nametagIconSize=clampInt(nametagIconSize,8,40);nametagIconSpacing=clampInt(nametagIconSpacing,0,16);nametagIconsPerRow=clampInt(nametagIconsPerRow,1,8);
        if(!Float.isFinite(nametagIconMinimum))nametagIconMinimum=0.4F;
        nametagIconMinimum=Math.max(0.2F,Math.min(1,nametagIconMinimum));

        if (colorPreset == null) {
            colorPreset = HudColorPreset.OCEAN;
        }
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clampFloat(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clampDouble(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public enum SelfHudStyle { BARS, CLASSIC }

    public enum NametagLayout {
        STACKED("Stacked"), INLINE("One line");
        private final String label;
        NametagLayout(String label) { this.label = label; }
        public String label() { return label; }
        public NametagLayout next() { return values()[(ordinal()+1)%values().length]; }
    }
    public enum NametagColor {
        WHITE("White",0xFFFFFF), AQUA("Aqua",0x66DDFF), GOLD("Gold",0xFFD447),
        GREEN("Green",0x88EE88), PINK("Pink",0xFF99DD), RED("Red",0xFF7777), CUSTOM("Custom",0xFFFFFF);
        private final String label;
        private final int rgb;
        NametagColor(String label,int rgb) { this.label=label; this.rgb=rgb; }
        public String label() { return label; }
        public NametagColor next() { return values()[(ordinal()+1)%values().length]; }
        public int rgb(NewwindUtilsConfig config) {
            return this==CUSTOM ? (config.nametagColorR<<16)|(config.nametagColorG<<8)|config.nametagColorB : rgb;
        }
    }

    public enum TimerDisplayMode {
        SECONDS_ONLY("Seconds only"),
        BAR_ONLY("Bar only"),
        BAR_AND_SECONDS("Bar + seconds");

        private final String label;

        TimerDisplayMode(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public boolean showsSeconds() {
            return this == SECONDS_ONLY || this == BAR_AND_SECONDS;
        }

        public boolean showsBar() {
            return this == BAR_ONLY || this == BAR_AND_SECONDS;
        }

        public TimerDisplayMode next() {
            TimerDisplayMode[] values = values();
            return values[(ordinal() + 1) % values.length];
        }

        public TimerDisplayMode previous() {
            TimerDisplayMode[] values = values();
            return values[(ordinal() - 1 + values.length) % values.length];
        }
    }

    public enum NametagContent {
        TEXT("Text"),ICONS("Icons"),ICONS_LABELS("Icons + labels");
        private final String label;NametagContent(String label){this.label=label;}
        public String label(){return label;}
        public NametagContent next(){return values()[(ordinal()+1)%values().length];}
    }
    public enum TargetHudMode {
        SCREEN("Screen HUD"), NAMETAG("Above nametag"), BOTH("Both HUDs");
        private final String label;
        TargetHudMode(String label) { this.label = label; }
        public String label() { return label; }
        public boolean showsScreen() { return this != NAMETAG; }
        public boolean showsNametag() { return this != SCREEN; }
        public TargetHudMode next() { return values()[(ordinal() + 1) % values().length]; }
        public TargetHudMode previous() { return values()[(ordinal() + values().length - 1) % values().length]; }
    }

    public enum HudColorPreset {
        OCEAN("Ocean", 0x900B1220, 0xFF4AA3FF, 0xFF9FD3FF, 0xFFFFFFFF, 0xFF2F7FD6, 0xFF14263A),
        FIRE("Fire", 0x901C0C08, 0xFFFF8A3D, 0xFFFFC266, 0xFFFFFFFF, 0xFFE25A1C, 0xFF3A180D),
        POISON("Poison", 0x9010180C, 0xFF76D64A, 0xFFB9FF8E, 0xFFFFFFFF, 0xFF55B83E, 0xFF162614),
        GOLD("Gold", 0x90201808, 0xFFFFD447, 0xFFFFF0A5, 0xFFFFFFFF, 0xFFE0B63A, 0xFF33260F),
        MONO("Mono", 0x90111111, 0xFFB8B8B8, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF909090, 0xFF2A2A2A),
        CUSTOM("Custom", 0x90111111, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF2A2A2A);

        private final String label;
        private final int backgroundColor;
        private final int outlineColor;
        private final int headerColor;
        private final int textColor;
        private final int barColor;
        private final int barBackgroundColor;

        HudColorPreset(
                String label,
                int backgroundColor,
                int outlineColor,
                int headerColor,
                int textColor,
                int barColor,
                int barBackgroundColor
        ) {
            this.label = label;
            this.backgroundColor = backgroundColor;
            this.outlineColor = outlineColor;
            this.headerColor = headerColor;
            this.textColor = textColor;
            this.barColor = barColor;
            this.barBackgroundColor = barBackgroundColor;
        }

        public String label() {
            return label;
        }

        public int backgroundColor() {
            return this == CUSTOM ? (0x90000000 | scaleRgb(customRgb(), 0.10F)) : backgroundColor;
        }

        public int outlineColor() {
            return this == CUSTOM ? (0xFF000000 | customRgb()) : outlineColor;
        }

        public int headerColor() {
            return this == CUSTOM ? (0xFF000000 | lightenRgb(customRgb(), 0.45F)) : headerColor;
        }

        public int textColor() {
            return textColor;
        }

        public int barColor() {
            return this == CUSTOM ? (0xFF000000 | scaleRgb(customRgb(), 0.85F)) : barColor;
        }

        public int barBackgroundColor() {
            return this == CUSTOM ? (0xFF000000 | scaleRgb(customRgb(), 0.18F)) : barBackgroundColor;
        }

        private static int customRgb() {
            NewwindUtilsConfig config = NewwindUtilsConfigManager.get();
            return (config.customColorR << 16) | (config.customColorG << 8) | config.customColorB;
        }

        private static int scaleRgb(int rgb, float factor) {
            int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * factor));
            int g = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * factor));
            int b = Math.min(255, Math.round((rgb & 0xFF) * factor));
            return (r << 16) | (g << 8) | b;
        }

        private static int lightenRgb(int rgb, float amount) {
            int r = Math.round(((rgb >> 16) & 0xFF) + (255 - ((rgb >> 16) & 0xFF)) * amount);
            int g = Math.round(((rgb >> 8) & 0xFF) + (255 - ((rgb >> 8) & 0xFF)) * amount);
            int b = Math.round((rgb & 0xFF) + (255 - (rgb & 0xFF)) * amount);
            return (Math.min(255, r) << 16) | (Math.min(255, g) << 8) | Math.min(255, b);
        }

        public HudColorPreset next() {
            HudColorPreset[] values = values();
            return values[(ordinal() + 1) % values.length];
        }

        public HudColorPreset previous() {
            HudColorPreset[] values = values();
            return values[(ordinal() - 1 + values.length) % values.length];
        }
    }
}
