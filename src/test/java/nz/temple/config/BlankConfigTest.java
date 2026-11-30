package nz.temple.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import nz.temple.event.EventBus;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.module.ModuleManager;
import nz.temple.setting.ColorSetting;
import nz.temple.setting.NumberSetting;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class BlankConfigTest {
	static final class Esp extends Module {
		final ColorSetting color = add(new ColorSetting("Color", 0xFFFFFFFF));
		final NumberSetting range = add(new NumberSetting("Range", 64, 8, 256, 8, " m"));

		Esp() {
			super("ESP", Category.RENDER, "");
		}
	}

	static final class Waypoints extends Module {
		Waypoints() {
			super("Waypoints", Category.RENDER, "");
		}
	}

	static final class Privacy extends Module {
		Privacy() {
			super("Privacy", Category.CLIENT, "");
		}

		@Override
		public String disableWarning() {
			return "servers can detect this client";
		}
	}

	static final class Hud extends Module {
		final NumberSetting scale = add(new NumberSetting("HUD scale", 100, 60, 150, 5, "%"));

		Hud() {
			super("HUD", Category.CLIENT, "", true);
		}
	}

	@Test
	void clearsModulesSettingsAndKeybindsButKeepsProtections() {
		ModuleManager modules = new ModuleManager(new EventBus());
		Esp esp = modules.register(new Esp());
		Waypoints waypoints = modules.register(new Waypoints());
		Privacy privacy = modules.register(new Privacy());
		Hud hud = modules.register(new Hud());
		esp.setEnabled(true);
		esp.color.set(0xFFFF0000);
		esp.range.set(200.0);
		esp.keybind().set(71);
		esp.visible().set(false);
		waypoints.setEnabled(true);
		privacy.setEnabled(false);
		hud.scale.set(140.0);

		assertEquals(2, BlankConfig.apply(modules));

		assertFalse(esp.isEnabled());
		assertFalse(waypoints.isEnabled());
		assertTrue(privacy.isEnabled(), "a protection is switched back on, never left off");
		assertTrue(hud.isEnabled());
		assertEquals(0xFFFFFFFF, esp.color.get());
		assertEquals(64, esp.range.get(), 1e-9);
		assertFalse(esp.keybind().isBound());
		assertTrue(esp.visible().get());
		assertEquals(100, hud.scale.get(), 1e-9);
	}

	@Test
	void anEmptyShareCodeLoadsAsABlankConfig(@TempDir Path dir) {
		ModuleManager modules = new ModuleManager(new EventBus());
		Esp esp = modules.register(new Esp());
		modules.register(new Privacy()).setEnabled(true);
		ConfigManager config = new ConfigManager(dir, modules, () -> 0);
		String blank = new ConfigManager(dir, new ModuleManager(new EventBus()), () -> 0).exportCode();
		esp.setEnabled(true);
		esp.color.set(0xFFFF0000);

		assertTrue(config.importCode(blank).ok());

		assertFalse(esp.isEnabled());
		assertEquals(0xFFFFFFFF, esp.color.get());
		assertTrue(modules.byName("Privacy").isEnabled(), "an import never switches a protection off");
	}
}
