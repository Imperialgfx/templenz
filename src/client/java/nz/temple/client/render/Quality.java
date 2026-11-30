package nz.temple.client.render;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import net.minecraft.client.Minecraft;
import nz.temple.TempleNz;
import nz.temple.client.compat.Gpu;
import nz.temple.client.modules.client.PerformanceModule;
import nz.temple.util.GpuClass;
import nz.temple.util.QualityGovernor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Quality {
	private static final Logger LOGGER = LoggerFactory.getLogger(TempleNz.NAME + "/quality");
	public static final int POTATO = QualityGovernor.POTATO;
	public static final int LOW = QualityGovernor.LOW;
	public static final int MEDIUM = QualityGovernor.MEDIUM;
	public static final int HIGH = QualityGovernor.HIGH;
	private static final String[] NAMES = {"Potato", "Low", "Balanced", "High"};
	private static final long REFRESH_EVERY = 2_000_000_000L;
	private static final long ERROR_EVERY = 60_000_000_000L;

	private static volatile int tier = HIGH;
	private static int detected = -1;
	private static QualityGovernor world;
	private static QualityGovernor menus;
	private static int lastChoice = -1;
	private static boolean lastInWorld;
	private static long lastFrame;
	private static int refreshHz;
	private static long refreshReadAt;
	private static boolean refreshRead;
	private static long errorAt;
	private static boolean errorLogged;

	private Quality() {
	}

	public static int tier() {
		return tier;
	}

	public static boolean atMost(int level) {
		return tier <= level;
	}

	public static int pick(int high, int medium, int low, int potato) {
		return switch (tier) {
			case HIGH -> high;
			case MEDIUM -> medium;
			case LOW -> low;
			default -> potato;
		};
	}

	public static float pick(float high, float medium, float low, float potato) {
		return switch (tier) {
			case HIGH -> high;
			case MEDIUM -> medium;
			case LOW -> low;
			default -> potato;
		};
	}

	private static int fixed(int choice) {
		return switch (choice) {
			case 1 -> HIGH;
			case 2 -> MEDIUM;
			case 3 -> LOW;
			case 4 -> POTATO;
			default -> -1;
		};
	}

	public static void frame() {
		long now = System.nanoTime();
		long dt = lastFrame == 0 ? 0 : now - lastFrame;
		if (lastFrame != 0 && dt < 200_000L) {
			return;
		}
		lastFrame = now;
		try {
			int choice = PerformanceModule.choice();
			int fixed = fixed(choice);
			if (fixed >= 0) {
				tier = fixed;
				lastChoice = choice;
				return;
			}
			Minecraft mc = Minecraft.getInstance();
			if (detected < 0) {
				detect();
			}
			boolean inWorld = mc.level != null;
			QualityGovernor g = inWorld ? world : menus;
			if (choice != lastChoice || inWorld != lastInWorld) {
				g.reset(now);
				lastChoice = choice;
				lastInWorld = inWorld;
				tier = g.level();
				return;
			}
			FramerateLimitTracker limits = mc.getFramerateLimitTracker();
			FramerateLimitTracker.FramerateThrottleReason reason = limits.getThrottleReason();
			boolean menuCap = reason == FramerateLimitTracker.FramerateThrottleReason.OUT_OF_LEVEL_MENU;
			if (!mc.isWindowActive() || mc.gui.overlay() != null || reason != FramerateLimitTracker.FramerateThrottleReason.NONE && !menuCap) {
				g.reset(now);
				return;
			}
			int limit = menuCap ? 60 : mc.options.framerateLimit().get();
			int target = Math.min(PerformanceModule.targetFps(), limit);
			if (mc.options.enableVsync().get()) {
				int hz = refreshRate(mc, now);
				if (hz > 0) {
					target = Math.min(target, hz);
				}
			}
			int before = g.level();
			if (g.frame(now, dt, target)) {
				LOGGER.info("Graphics {}: {} -> {} ({} FPS, target {})", inWorld ? "in world" : "in menus", NAMES[before], NAMES[g.level()],
						Math.round(g.lastFps()), target);
			}
			tier = g.level();
		} catch (RuntimeException | LinkageError e) {
			tier = HIGH;
			if (!errorLogged || now - errorAt >= ERROR_EVERY) {
				errorLogged = true;
				errorAt = now;
				LOGGER.warn("Graphics Auto failed this frame; drawing at High", e);
			}
		}
	}

	private static int refreshRate(Minecraft mc, long now) {
		if (refreshRead && now - refreshReadAt < REFRESH_EVERY) {
			return refreshHz;
		}
		refreshRead = true;
		refreshReadAt = now;
		try {
			//? if >=26.3 {
			/*var mode = mc.getWindow().getActiveVideoMode();
			refreshHz = mode == null ? 0 : Math.round(mode.getRefreshRate());
			*///?} else {
			refreshHz = mc.getWindow().getRefreshRate();
			//?}
		} catch (RuntimeException e) {
			refreshHz = 0;
		}
		return refreshHz;
	}

	private static void detect() {
		String name = Gpu.deviceName();
		String kind = Gpu.deviceKind();
		detected = GpuClass.classify(name, kind, Runtime.getRuntime().availableProcessors(), Runtime.getRuntime().maxMemory() >> 20);
		world = new QualityGovernor(detected);
		menus = new QualityGovernor(Math.min(HIGH, detected + 1));
		LOGGER.info("Graphics Auto starts at {} for {} ({})", NAMES[detected], name, kind == null ? "unknown type" : kind);
	}

	public static String name() {
		return NAMES[tier];
	}

	public static int detected() {
		return detected;
	}
}
