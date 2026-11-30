package nz.temple.client.gui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.setting.ActionSetting;

final class ActionWidget implements SettingWidget<ActionSetting> {
	@Override
	public void draw(SettingRow row, ActionSetting act) {
		if (row.look == Look.SIMPLE) {
			SimpleLook.pill(row, act, act.label(), row.controlX, row.right, act::press);
			return;
		}
		MenuCanvas c = row.canvas();
		float cy = row.cy();
		float small = Theme.MENU_SMALL;
		String pill = act.label();
		float bw = c.tw(pill, Fonts.SEMIBOLD, small) + 16;
		boolean over = c.hovered(row.right - bw, cy - 5.5f, bw, 11);
		float glow = c.hoverEase(act, over);
		c.ui().fill(row.right - bw, cy - 5.5f, bw, 11, 5.5f, (Math.round((0.34f + 0.26f * glow) * 255) << 24) | Theme.rgb(Theme.GOLD));
		c.text(pill, row.right - bw + 8, cy, small, Theme.TEXT, Fonts.SEMIBOLD);
		row.hit(row.hitLeft, row.hitRight, (button, mx, my) -> {
			if (button == InputConstants.MOUSE_BUTTON_LEFT) {
				act.press();
			}
			return null;
		});
	}
}
