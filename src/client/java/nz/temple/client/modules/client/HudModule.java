package nz.temple.client.modules.client;

import nz.temple.client.render.Theme;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.ColorSetting;
import nz.temple.setting.ModeSetting;
import nz.temple.setting.NumberSetting;

import java.util.List;

public final class HudModule extends Module {
	public final ModeSetting style;
	public final ModeSetting themeMode;
	public final ColorSetting accent;
	public final ColorSetting accent2;
	public final NumberSetting themeSpeed;
	public final NumberSetting hudScale;
	public final NumberSetting effectIntensity;
	public final BoolSetting moduleList;
	public final BoolSetting visualReach;
	public final ModeSetting listStyle;
	public final BoolSetting moduleInfo;
	public final BoolSetting targetHud;
	public final ModeSetting targetPosition;
	public final BoolSetting targetArmor;
	public final BoolSetting targetEffects;
	public final ModeSetting blockInfoPosition;
	public final BoolSetting notifications;
	public final NumberSetting notificationScale;
	public final BoolSetting watermark;
	public final BoolSetting keybinds;
	public final BoolSetting potions;
	public final BoolSetting armor;
	public final BoolSetting coordinates;
	public final BoolSetting fps;
	public final BoolSetting speed;
	public final BoolSetting speedGraph;
	public final BoolSetting adaptLight;
	public final NumberSetting graphLength;
	public final BoolSetting elytraHud;
	public final BoolSetting enemyArmor;
	public final NumberSetting enemyCount;
	public final NumberSetting enemyRange;
	public final BoolSetting enemyFriends;

	public static final String[][] THEMES = {
			{"Temple gold", "E9B949", "FFE3A1"}, {"Rose", "FF5C8A", "FFC2D4"}, {"Ocean", "3FA9F5", "A6E1FF"},
			{"Emerald", "2FBF71", "B4F5CF"}, {"Violet", "9B6BFF", "D9C4FF"}, {"Crimson", "E5484D", "FF9E8A"},
			{"Sunset", "FF7A3D", "FFD36B"}, {"Aqua", "22C7B8", "A7F3E6"}, {"Ice", "7CC8FF", "EAF7FF"},
			{"Mono", "C9CED6", "FFFFFF"}};

	private int lastAccent = Theme.GOLD;

	public static int companion(int argb) {
		int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
		r += (255 - r) * 55 / 100;
		g += (255 - g) * 55 / 100;
		b += (255 - b) * 55 / 100;
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	private void followAccent() {
		int second = accent2.get() & 0xFFFFFF;
		boolean automatic = second == (Theme.GOLD_LIGHT & 0xFFFFFF) || second == (companion(lastAccent) & 0xFFFFFF);
		for (String[] t : THEMES) {
			automatic |= Integer.parseInt(t[1], 16) == (lastAccent & 0xFFFFFF) && Integer.parseInt(t[2], 16) == second;
		}
		lastAccent = accent.get();
		if (automatic && (accent.get() & 0xFFFFFF) != (Theme.GOLD & 0xFFFFFF)) {
			accent2.set(companion(accent.get()));
		} else if (automatic) {
			accent2.set(Theme.GOLD_LIGHT);
		}
	}

	public void applyTheme(int index) {
		String[] t = THEMES[index];
		accent.set(0xFF000000 | Integer.parseInt(t[1], 16));
		accent2.set(0xFF000000 | Integer.parseInt(t[2], 16));
		if (themeMode.is("Rainbow")) {
			themeMode.set("Gradient");
		}
	}

	public int currentTheme() {
		for (int i = 0; i < THEMES.length; i++) {
			if ((accent.get() & 0xFFFFFF) == Integer.parseInt(THEMES[i][1], 16)
					&& (accent2.get() & 0xFFFFFF) == Integer.parseInt(THEMES[i][2], 16)) {
				return i;
			}
		}
		return -1;
	}

	public HudModule() {
		super("HUD", Category.CLIENT, "Theme colours and HUD elements. Use the Edit HUD button next to the menu search bar to move and "
				+ "resize widgets.", true);
		style = add(new ModeSetting("HUD look", List.of("Glass", "Dark"), "Glass")
				.describe("Glass uses glass panels with gold accents, matching the menu. Dark uses compact tinted panels."));
		themeMode = add(new ModeSetting("Accent mode", List.of("Static", "Gradient", "Rainbow"), "Gradient")
				.describe("How accent colours are applied across the HUD, menu and effects. Gradient blends between the two accent colours."));
		accent = add(new ColorSetting("Accent color", Theme.GOLD).fixed().describe("Main accent colour. Gold matches the Temple.nz logo.")
				.visibleWhen(() -> !themeMode.is("Rainbow")));
		accent2 = add(new ColorSetting("Accent color 2", Theme.GOLD_LIGHT).fixed().describe("Second colour used by the gradient.")
				.visibleWhen(() -> themeMode.is("Gradient")));
		accent.addListener(this::followAccent);
		themeSpeed = add(new NumberSetting("Accent speed", 1, 0.1, 4, 0.1, "x").describe("How fast gradients and rainbow colours move.")
				.visibleWhen(() -> !themeMode.is("Static")));
		hudScale = add(new NumberSetting("HUD scale", 100, 60, 150, 5, "%")
				.describe("Size of HUD widgets. This is independent of Minecraft's GUI scale."));
		visualReach = add(new BoolSetting("Visuals reach render distance", true)
				.describe("ESP, chams, tracers, nametags, item ESP and storage ESP reach at least your render distance, regardless of their "
						+ "own Range setting. Turn off to use each module's own range."));
		adaptLight = add(new BoolSetting("Adapt to light", true)
				.describe("Darkens glass widgets in bright daylight so white text stays readable, and lightens them at night and "
						+ "underground."));
		effectIntensity = add(new NumberSetting("Effect intensity", 100, 0, 150, 5, "%")
				.describe("Scales the strength of all visual effects at once, without changing each module's own brightness."));
		group();
		moduleList = add(new BoolSetting("Module list", true)
				.describe("Lists enabled modules in the top-right corner."));
		listStyle = add(new ModeSetting("List style", List.of("Chips", "Sidebar"), "Chips")
				.describe("Chips shows each module as a separate tag. Sidebar shows stacked rows with an accent edge (Dark look only).")
				.visibleWhen(moduleList::get));
		moduleInfo = add(new BoolSetting("Module info", true)
				.describe("Shows a short detail after some module names, such as how many chunks Chunk Finder has flagged.")
				.visibleWhen(moduleList::get));
		targetHud = add(new BoolSetting("Target HUD", true)
				.describe("Shows your combat target's face, health, armour, distance and win chance."));
		targetPosition = add(new ModeSetting("Target HUD placement", List.of("Side", "Follow target"), "Side")
				.describe("Side keeps the card at the right edge of the screen, where the nearby players list goes, out of the way of the "
						+ "middle; drag it in Edit HUD to move it. Follow target keeps the card next to your target.")
				.visibleWhen(targetHud::get));
		targetArmor = add(new BoolSetting("Armor on target card", true)
				.describe("Shows your target's armour and held items with durability next to the target card. Enemy armour then leaves your "
						+ "target out.")
				.visibleWhen(targetHud::get));
		targetEffects = add(new BoolSetting("Target effects", true)
				.describe("Shows your target's potion effects, with level and remaining time when the server provides it.")
				.visibleWhen(targetHud::get));
		blockInfoPosition = add(new ModeSetting("Block info position", List.of("Follow block", "Fixed"), "Follow block")
				.describe("Where Block Highlight's info card goes. Follow block keeps it next to the block you are looking at. Fixed keeps "
						+ "it where you place it in Edit HUD."));
		notifications = add(new BoolSetting("Notifications", true)
				.describe("Shows a notification when a module is turned on or off. Errors are always shown."));
		notificationScale = add(new NumberSetting("Notification size", 55, 30, 150, 5, "%")
				.describe("Size of the notifications in the bottom-right corner."));
		group();
		watermark = add(new BoolSetting("Watermark", true)
				.describe("A bar in the top-left with the client logo, your name, FPS, ping and time."));
		keybinds = add(new BoolSetting("Keybinds", true)
				.describe("Lists bound modules with their keys and on/off state."));
		potions = add(new BoolSetting("Potions", true)
				.describe("Active potion effects with level and remaining time."));
		armor = add(new BoolSetting("Armor", false)
				.describe("Your armour and its durability above the hotbar."));
		coordinates = add(new BoolSetting("Coordinates", true)
				.describe("Your X, Y and Z, with the matching Nether coordinates."));
		fps = add(new BoolSetting("FPS", true)
				.describe("Shows your FPS: in the watermark when it is on, otherwise with the coordinates and speed."));
		speed = add(new BoolSetting("Speed", true)
				.describe("Your speed in blocks per second."));
		group("Extra widgets");
		speedGraph = add(new BoolSetting("Speed graph", false)
				.describe("A graph of your speed over the last few seconds, with current and peak speed."));
		graphLength = add(new NumberSetting("Graph length", 10, 3, 30, 1, " s").describe("How many seconds the graph covers.")
				.visibleWhen(speedGraph::get));
		elytraHud = add(new BoolSetting("Elytra HUD", true)
				.describe("While gliding, shows speed, altitude, climb rate, elytra durability and remaining fireworks, and warns you "
						+ "before you hit the ground."));
		enemyArmor = add(new BoolSetting("Enemy armor", false)
				.describe("Shows nearby players' armour and held items with durability, armour points, health and totem pops."));
		enemyCount = add(new NumberSetting("Players shown", 3, 1, 6, 1, "").describe("How many nearby players are shown.")
				.visibleWhen(enemyArmor::get));
		enemyRange = add(new NumberSetting("Enemy range", 32, 8, 128, 4, " m").describe("Maximum distance for a player to be shown.")
				.visibleWhen(enemyArmor::get));
		enemyFriends = add(new BoolSetting("Include friends", false).describe("Include friends.")
				.visibleWhen(enemyArmor::get));
	}
}
