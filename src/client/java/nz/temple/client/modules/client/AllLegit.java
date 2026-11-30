package nz.temple.client.modules.client;

import nz.temple.client.TempleNzClient;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.TextSetting;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public final class AllLegit extends Module {
	private final TextSetting alreadyLegit;
	private final BoolSetting applied;

	public AllLegit() {
		super("All Legit", Category.CLIENT, "Turns on the Legit option of every module that has one. Turning it off restores each module's "
				+ "previous setting. You can still change modules individually.");
		alreadyLegit = add(new TextSetting("Already legit", "", 4000, "").internal());
		applied = add(new BoolSetting("Applied", false).internal());
	}

	@Override
	protected void onEnable() {
		if (applied.get() || TempleNzClient.modules() == null) {
			return;
		}
		StringBuilder before = new StringBuilder();
		for (Module m : TempleNzClient.modules().all()) {
			BoolSetting legit = m.legitSetting();
			if (legit != null) {
				if (legit.get()) {
					before.append(m.name()).append(',');
				}
				legit.set(true);
			}
		}
		alreadyLegit.set(before.toString());
		applied.set(true);
	}

	@Override
	protected void onDisable() {
		if (!applied.get() || TempleNzClient.modules() == null) {
			return;
		}
		Set<String> keep = new HashSet<>(Arrays.asList(alreadyLegit.get().split(",")));
		for (Module m : TempleNzClient.modules().all()) {
			BoolSetting legit = m.legitSetting();
			if (legit != null) {
				legit.set(keep.contains(m.name()));
			}
		}
		alreadyLegit.set("");
		applied.set(false);
	}
}
