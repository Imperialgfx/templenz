package nz.temple.client.gui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.setting.EntitySelection;

final class EntitySelectionWidget implements SettingWidget<EntitySelection> {
	@Override
	public void draw(SettingRow row, EntitySelection sel) {
		SettingHost host = row.host;
		if (row.look == Look.SIMPLE) {
			SimpleLook.pill(row, sel, sel.count() + " selected  ›", row.controlX, row.right, () -> host.openPicker(sel));
			return;
		}
		MenuCanvas c = row.canvas();
		float cy = row.cy();
		float small = Theme.MENU_SMALL;
		String v = sel.count() + " selected";
		float vx = row.right - c.tw(v, Fonts.MEDIUM, small) - 12;
		c.text(v, vx, cy, small, Theme.TEXT_MUTED, Fonts.MEDIUM);
		c.icon(Icons.Icon.CHEVRON_RIGHT, row.right - 4, cy, 8, Theme.TEXT_MUTED);
		row.hit(row.hitLeft, row.hitRight, (button, mx, my) -> {
			if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
				sel.reset();
			} else {
				host.openPicker(sel);
			}
			return null;
		});
	}
}
