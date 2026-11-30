package nz.temple.client.gui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.setting.NamespaceListSetting;

final class NamespaceListWidget implements SettingWidget<NamespaceListSetting> {
	@Override
	public void draw(SettingRow row, NamespaceListSetting ns) {
		if (row.look == Look.SIMPLE) {
			SimpleLook.openInGlassMenu(row, ns);
			return;
		}
		MenuCanvas c = row.canvas();
		float small = Theme.MENU_SMALL;
		String v = c.ellipsize(ns.describeValue(), Fonts.MEDIUM, small, row.windowW * 0.48f);
		c.text(v, row.right - c.tw(v, Fonts.MEDIUM, small), row.cy(), small, Theme.TEXT_FAINT, Fonts.MEDIUM);
		row.hit(row.hitLeft, row.hitRight, (button, mx, my) -> {
			if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
				ns.reset();
			}
			return null;
		});
	}
}
