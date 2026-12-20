package newwindutils.client.dungeons;

import java.util.Locale;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * /dstats settings: buttons to customise the HUD.
 *
 *   MOB COUNTER: ON     HUD POSITION (drag the box)
 *   TIMER: ON           HUD CORNER: TOP LEFT
 *   [-] HUD SCALE [+]   SHOW HUD: ON
 *   RESET ALL DATA      TRACKING: ON
 *   HELP                ALL-TIME CHESTS: OFF
 *   LEADERBOARD: OFF    ALL-TIME REWARDS: OFF
 *   SERVER SIDEBAR: SHOWN
 *                 DONE
 */
public class SettingsScreen extends newwindutils.client.MenuScreen {
	private static final float[] SCALES = {0.25f, 0.5f, 0.6f, 0.75f, 0.85f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f, 4.0f};
	private static final int BUTTON_WIDTH = 150;
	private static final int BUTTON_HEIGHT = 20; // keep 20: button textures are made for it
	private static final int ROW = 20;

	private final Screen parent;

	public SettingsScreen(Screen parent) {
		super(Component.literal("Dungeon Stats Settings"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		ModConfig config = DungeonStatsClient.config();
		StatsData stats = DungeonStatsClient.stats();

		int leftX = this.width / 2 - BUTTON_WIDTH - 5;
		int rightX = this.width / 2 + 5;
		int y = 56;
        addRenderableWidget(newwindutils.client.MenuTheme.builder(onOff("All dungeon features",config.enabled),b->{config.enabled=!config.enabled;DungeonStatsClient.saveConfig();b.setMessage(onOff("All dungeon features",config.enabled));}).bounds(leftX,32,BUTTON_WIDTH,20).build());
        addRenderableWidget(newwindutils.client.MenuTheme.builder(onOff("Only in dungeons",config.onlyInDungeons),b->{config.onlyInDungeons=!config.onlyInDungeons;DungeonStatsClient.saveConfig();b.setMessage(onOff("Only in dungeons",config.onlyInDungeons));}).bounds(rightX,32,BUTTON_WIDTH,20).build());

		// --- Left column ---
		addRenderableWidget(newwindutils.client.MenuTheme.builder(onOff("Mob counter", config.showMobCounter), b -> {
			config.showMobCounter = !config.showMobCounter;
			DungeonStatsClient.saveConfig();
			b.setMessage(onOff("Mob counter", config.showMobCounter));
		}).bounds(leftX, y, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		addRenderableWidget(newwindutils.client.MenuTheme.builder(onOff("Timer", config.showTimer), b -> {
			config.showTimer = !config.showTimer;
			DungeonStatsClient.saveConfig();
			b.setMessage(onOff("Timer", config.showTimer));
		}).bounds(leftX, y + ROW, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		// HUD scale: [-] HUD scale: 1.00x [+]
		Button scaleLabel = newwindutils.client.MenuTheme.builder(scaleText(), b -> {
			config.hudScale = 1.0f; // clicking the label itself resets to normal size
			DungeonStatsClient.saveConfig();
			b.setMessage(scaleText());
		}).bounds(leftX + 22, y + ROW * 2, BUTTON_WIDTH - 44, BUTTON_HEIGHT).build();
		addRenderableWidget(newwindutils.client.MenuTheme.builder(Component.literal("-"), b -> changeScale(-1, scaleLabel))
				.bounds(leftX, y + ROW * 2, 20, BUTTON_HEIGHT).build());
		addRenderableWidget(scaleLabel);
		addRenderableWidget(newwindutils.client.MenuTheme.builder(Component.literal("+"), b -> changeScale(1, scaleLabel))
				.bounds(leftX + BUTTON_WIDTH - 20, y + ROW * 2, 20, BUTTON_HEIGHT).build());

		addRenderableWidget(newwindutils.client.MenuTheme.builder(Component.literal("Reset all data"), b ->
				this.minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
					if (confirmed) {
						DungeonStatsClient.resetAllData();
					}
					this.minecraft.gui.setScreen(this);
				}, Component.literal("Reset all Dungeon Stats data?"),
						Component.literal("This deletes every saved run, total, chest count and leaderboard. It can't be undone."))))
				.bounds(leftX, y + ROW * 3, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		addRenderableWidget(newwindutils.client.MenuTheme.builder(Component.literal("Help"), b ->
				this.minecraft.gui.setScreen(new HelpScreen(this)))
				.bounds(leftX, y + ROW * 4, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		// Leaderboard line on the HUD: click to cycle Off -> Fastest -> Personal best -> Top 5 -> Next to beat
		addRenderableWidget(newwindutils.client.MenuTheme.builder(leaderboardText(), b -> {
			int i = ModConfig.LEADERBOARD_MODES.indexOf(config.hudLeaderboardMode);
			config.hudLeaderboardMode = ModConfig.LEADERBOARD_MODES.get((i + 1) % ModConfig.LEADERBOARD_MODES.size());
			DungeonStatsClient.saveConfig();
			b.setMessage(leaderboardText());
		}).bounds(leftX, y + ROW * 5, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		addRenderableWidget(newwindutils.client.MenuTheme.builder(sidebarText(), b -> {
			config.hideSidebar = !config.hideSidebar;
			DungeonStatsClient.saveConfig();
			b.setMessage(sidebarText());
		}).bounds(leftX, y + ROW * 6, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		// --- Right column ---
		addRenderableWidget(newwindutils.client.MenuTheme.builder(Component.literal("HUD position..."), b ->
				this.minecraft.gui.setScreen(new HudPositionScreen(this)))
				.bounds(rightX, y, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		addRenderableWidget(newwindutils.client.MenuTheme.builder(cornerText(), b -> {
			int i = ModConfig.CORNERS.indexOf(config.hudCorner);
			config.hudCorner = ModConfig.CORNERS.get((i + 1) % ModConfig.CORNERS.size());
			DungeonStatsClient.saveConfig();
			b.setMessage(cornerText());
		}).bounds(rightX, y + ROW, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		addRenderableWidget(newwindutils.client.MenuTheme.builder(onOff("Show HUD", stats.hudVisible), b -> {
			stats.hudVisible = !stats.hudVisible;
			DungeonStatsClient.saveStats();
			b.setMessage(onOff("Show HUD", stats.hudVisible));
		}).bounds(rightX, y + ROW * 2, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		addRenderableWidget(newwindutils.client.MenuTheme.builder(onOff("Tracking", stats.tracking), b -> {
			stats.tracking = !stats.tracking;
			DungeonStatsClient.saveStats();
			b.setMessage(onOff("Tracking", stats.tracking));
		}).bounds(rightX, y + ROW * 3, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		addRenderableWidget(newwindutils.client.MenuTheme.builder(onOff("All-time chests", config.showAllTimeChests), b -> {
			config.showAllTimeChests = !config.showAllTimeChests;
			DungeonStatsClient.saveConfig();
			b.setMessage(onOff("All-time chests", config.showAllTimeChests));
		}).bounds(rightX, y + ROW * 4, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		addRenderableWidget(newwindutils.client.MenuTheme.builder(onOff("All-time rewards", config.showAllTimeRewards), b -> {
			config.showAllTimeRewards = !config.showAllTimeRewards;
			DungeonStatsClient.saveConfig();
			b.setMessage(onOff("All-time rewards", config.showAllTimeRewards));
		}).bounds(rightX, y + ROW * 5, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		addRenderableWidget(newwindutils.client.MenuTheme.builder(Component.literal("HUD background..."), b ->
                newwindutils.client.DungeonBackgroundSettings.open(this)).bounds(rightX,y+ROW*6,BUTTON_WIDTH,BUTTON_HEIGHT).build());
        // --- Bottom ---
		addRenderableWidget(newwindutils.client.MenuTheme.builder(Component.literal("Done"), b -> onClose())
				.bounds(this.width / 2 - 100, this.height - 28, 200, BUTTON_HEIGHT).build());
	}

	private void changeScale(int direction, Button label) {
		ModConfig config = DungeonStatsClient.config();
		float current = config.clampedScale();
		float next = current;
		if (direction > 0) {
			for (float s : SCALES) if (s > current + 0.001f) { next = s; break; }
		} else {
			for (int i = SCALES.length - 1; i >= 0; i--) if (SCALES[i] < current - 0.001f) { next = SCALES[i]; break; }
		}
		config.hudScale = next;
		DungeonStatsClient.saveConfig();
		label.setMessage(scaleText());
	}

	private static Component onOff(String name, boolean on) {
		return Component.literal(name + ": " + (on ? "ON" : "OFF"));
	}

	private static Component scaleText() {
		return Component.literal(String.format(Locale.ROOT, "HUD scale: %.2fx", DungeonStatsClient.config().clampedScale()));
	}

	private static Component sidebarText() {
		return Component.literal("Server sidebar: " + (DungeonStatsClient.config().hideSidebar ? "HIDDEN" : "SHOWN"));
	}

	private static Component leaderboardText() {
		String mode = DungeonStatsClient.config().hudLeaderboardMode;
		String label = switch (mode == null ? "off" : mode) {
			case "fastest" -> "Fastest";
			case "personal_best" -> "Personal best";
			case "top5" -> "Top 5";
			case "next_to_beat" -> "Next to beat";
			default -> "OFF";
		};
		return Component.literal("Leaderboard: " + label);
	}

	private static Component cornerText() {
		String corner = DungeonStatsClient.config().hudCorner == null ? "top_left" : DungeonStatsClient.config().hudCorner;
		return Component.literal("HUD corner: " + corner.replace('_', ' '));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {int mouseX=graphics.mouseX(),mouseY=graphics.mouseY();float delta=graphics.partialTicks();
		super.extractRenderState(graphics);
		String title = this.title.getString();
		graphics.text(this.font, title, (this.width - this.font.width(title)) / 2, 15, 0xFFFFFFFF, true);

		// Preview of the HUD, so changes are visible right away.
		StatsHud.draw(graphics);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
