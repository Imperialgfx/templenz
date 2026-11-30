package nz.temple.client.modules.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import nz.temple.client.TempleNzClient;
import nz.temple.client.render.Quality;
import nz.temple.event.WorldJoinEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.ActionSetting;
import nz.temple.setting.ModeSetting;
import nz.temple.setting.NumberSetting;

import java.util.List;

public final class PerformanceModule extends Module {
	public static final List<String> LEVELS = List.of("Auto", "High", "Balanced", "Low", "Potato");
	private static final String APPLY_TITLE = "Apply low-end Minecraft settings?";
	private static final String APPLY_BODY = "Switches Minecraft's video settings to the Fast preset, keeps ambient occlusion as it is, "
			+ "and lowers render distance to at most 8 chunks (6 on Potato), simulation distance to at most 8 and biome blend "
			+ "to at most 1. Particles are reduced, clouds set to Fast (off on Potato), entity shadows turned off, and the "
			+ "frame limit raised to at least your Target FPS. Nothing else is raised above what you have now. Your current "
			+ "settings are saved, and Undo low-end settings in Performance puts them back.";

	private final ModeSetting graphics;
	private final NumberSetting target;
	private final ModeSetting menuFps;
	private final LowEndPreset lowEnd;

	public PerformanceModule() {
		super("Performance", Category.CLIENT, "Lowers the cost of the client's glass, menu scenes and world effects on slower computers, "
				+ "keeping their look as far as the frame rate allows.", true);
		graphics = add(new ModeSetting("Graphics", LEVELS, "Auto")
				.describe("Auto starts from your graphics card and adjusts while you play to hold the target frame rate, and only "
						+ "lowers detail when that actually makes frames faster. High draws everything at full detail. Balanced "
						+ "blurs glass at a lower resolution and renders menu scenes at screen resolution. Low also uses simpler "
						+ "glass shading, shorter light and fog rays, fewer snow layers and a lighter glow. Potato is the "
						+ "lightest, for integrated graphics and older laptops."));
		add(new ActionSetting("Current level", Quality::name, () -> {
		}).describe("The level Auto is using right now. Menus and worlds are measured separately, so it can differ between them.")
				.visibleWhen(() -> graphics.is("Auto")));
		target = add(new NumberSetting("Target FPS", 60, 30, 240, 5, "")
				.describe("The frame rate Auto tries to hold. It never aims above your Max Framerate setting.")
				.visibleWhen(() -> graphics.is("Auto")));
		menuFps = add(new ModeSetting("Menu FPS", List.of("Auto", "60", "Unlimited"), "Auto")
				.describe("Frame rate outside a world. Auto runs menus at your Max Framerate, or at 60 on the Low and Potato levels "
						+ "so the title scene does not keep a weak graphics card at full load."));
		group("Minecraft settings");
		lowEnd = add(new LowEndPreset(this::fireChanged));
		add(new ActionSetting("Low-end settings", "Apply", this::askLowEnd)
				.describe("Turns Minecraft's own video settings down for a slower computer: the Fast preset, a shorter render "
						+ "distance, fewer particles and no entity shadows. Asks first, and keeps your current settings so you can "
						+ "undo it."));
		add(new ActionSetting("Undo low-end settings", "Undo", this::undoLowEnd)
				.describe("Puts back the Minecraft video settings you had before low-end settings were applied.")
				.visibleWhen(lowEnd::hasUndo));
		on(WorldJoinEvent.class, e -> offerLowEnd());
	}

	private static PerformanceModule get() {
		var modules = TempleNzClient.modules();
		return modules == null ? null : modules.get(PerformanceModule.class);
	}

	public static int choice() {
		PerformanceModule m = get();
		return m == null ? 1 : Math.max(0, LEVELS.indexOf(m.graphics.get()));
	}

	public static int targetFps() {
		PerformanceModule m = get();
		return m == null ? 60 : m.target.getInt();
	}

	public static String menuFps() {
		PerformanceModule m = get();
		return m == null ? "Auto" : m.menuFps.get();
	}

	private static boolean potato() {
		int c = choice();
		return c == 4 || Quality.tier() == Quality.POTATO || c == 0 && LowEndPreset.machineLevel() == Quality.POTATO;
	}

	private void askLowEnd() {
		Minecraft.getInstance().schedule(() -> {
			var mc = Minecraft.getInstance();
			Screen back = mc.gui.screen();
			mc.gui.setScreen(new ConfirmScreen(ok -> {
				mc.gui.setScreen(back);
				if (ok) {
					applyLowEnd();
				}
			}, Component.literal(APPLY_TITLE), Component.literal(APPLY_BODY), Component.literal("Apply"), CommonComponents.GUI_CANCEL));
		});
	}

	private void applyLowEnd() {
		Minecraft.getInstance().execute(() -> {
			var mc = Minecraft.getInstance();
			lowEnd.apply(mc.options, potato(), targetFps());
			mc.options.save();
			var notifications = TempleNzClient.notifications();
			if (notifications != null) {
				notifications.info("Low-end settings applied", "Undo low-end settings puts them back");
			}
		});
	}

	private void undoLowEnd() {
		Minecraft.getInstance().execute(() -> {
			var mc = Minecraft.getInstance();
			if (!lowEnd.hasUndo()) {
				return;
			}
			lowEnd.undo(mc.options);
			mc.options.save();
			var notifications = TempleNzClient.notifications();
			if (notifications != null) {
				notifications.info("Minecraft settings restored", "Your previous video settings are back");
			}
		});
	}

	private void offerLowEnd() {
		if (lowEnd.offered()) {
			return;
		}
		int c = choice();
		boolean slow = c == 3 || c == 4 || c == 0 && LowEndPreset.machineLevel() <= Quality.LOW;
		var mc = Minecraft.getInstance();
		if (!slow || mc.options == null || LowEndPreset.alreadyLight(mc.options)) {
			return;
		}
		var notifications = TempleNzClient.notifications();
		if (notifications != null) {
			lowEnd.markOffered();
			notifications.info("Lighter Minecraft settings may help", "Performance > Low-end settings");
		}
	}
}
