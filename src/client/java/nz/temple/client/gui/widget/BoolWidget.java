package nz.temple.client.gui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import nz.temple.setting.BoolSetting;

final class BoolWidget implements SettingWidget<BoolSetting> {
	@Override
	public void draw(SettingRow row, BoolSetting setting) {
		MenuCanvas c = row.canvas();
		SettingHost host = row.host;
		if (row.look == Look.GLASS) {
			c.checkbox(row.right - 8.5f, row.cy(), setting.get(), 0);
			row.hit(row.hitLeft, row.hitRight, (button, mx, my) -> {
				if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
					setting.reset();
				} else {
					host.toggle(setting);
				}
				return null;
			});
		} else {
			SimpleLook.switchControl(c, setting, row.right - 26, row.y + (row.h - 14) / 2, 26, 14,
					setting.get());
			row.hit(row.left, row.right, (button, mx, my) -> {
				host.toggle(setting);
				return null;
			});
		}
	}
}
