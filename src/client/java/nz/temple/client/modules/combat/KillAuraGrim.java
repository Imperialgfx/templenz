package nz.temple.client.modules.combat;

import nz.temple.setting.BoolSetting;

final class KillAuraGrim {
	private final BoolSetting setting;

	KillAuraGrim(BoolSetting setting) {
		this.setting = setting;
	}

	static BoolSetting setting(Object grim) {
		return ((KillAuraGrim) grim).setting;
	}

	static boolean on(Object grim) {
		return ((KillAuraGrim) grim).setting.get();
	}
}
