package nz.temple.client.gui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.setting.ModeSetting;

import java.util.List;

final class ModeWidget implements SettingWidget<ModeSetting> {
	static void cycle(ModeSetting mode, int direction) {
		List<String> options = mode.options();
		if (!options.isEmpty()) {
			mode.set(options.get(Math.floorMod(mode.index() + direction, options.size())));
		}
	}

	@Override
	public void draw(SettingRow row, ModeSetting mode) {
		MenuCanvas c = row.canvas();
		SettingsSession session = row.session;
		float cy = row.cy();
		if (row.look == Look.GLASS) {
			float b0 = row.windowX + row.windowW * 0.46f;
			float bw = row.right - b0;
			c.ui().fill(b0, cy - 5.5f, bw, 11, 5.5f, session.dropdown() == mode ? Theme.WELL_ACTIVE : Theme.WELL);
			c.text(c.ellipsize(mode.get(), Fonts.MEDIUM, 8.5f, bw - 16), b0 + 5, cy, 8.5f, Theme.TEXT, Fonts.MEDIUM);
			c.triangle(row.right - 6, cy);
			if (session.dropdown() == mode) {
				session.dropdownAnchor(new float[] {b0, cy - 5.5f, bw, 11});
			}
			row.hit(row.hitLeft, row.hitRight, (button, mx, my) -> {
				if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
					mode.reset();
					session.dropdown(null);
				} else {
					session.dropdown(session.dropdown() == mode ? null : mode);
				}
				return null;
			});
			return;
		}
		float x0 = row.controlX;
		float x1 = row.right;
		SimpleLook.stepper(row, mode, mode.get(), x0, x1);
		row.hit(x0, x1, (button, mx, my) -> {
			List<String> options = mode.options();
			int step = button == InputConstants.MOUSE_BUTTON_RIGHT || mx < (x0 + x1) / 2.0 ? -1 : 1;
			mode.set(options.get(Math.floorMod(mode.index() + step, options.size())));
			return null;
		});
	}
}
