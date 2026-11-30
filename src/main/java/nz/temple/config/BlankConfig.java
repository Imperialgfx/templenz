package nz.temple.config;

import nz.temple.module.Module;
import nz.temple.module.ModuleManager;
import nz.temple.setting.Setting;

public final class BlankConfig {
	private BlankConfig() {
	}

	public static int apply(ModuleManager modules) {
		int off = 0;
		for (Module m : modules.all()) {
			for (Setting<?> s : m.allSettings()) {
				s.reset();
			}
			m.keybind().reset();
			m.disableOnKeyRelease().reset();
			m.visible().reset();
			if (m.isAlwaysOn()) {
				continue;
			}
			boolean protection = m.disableWarning() != null;
			if (m.isEnabled() && !protection) {
				off++;
			}
			m.setEnabled(protection);
		}
		return off;
	}
}
