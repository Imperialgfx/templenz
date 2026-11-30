package nz.temple.client.gui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.client.util.FilePicker;
import nz.temple.setting.FileSetting;

final class FileWidget implements SettingWidget<FileSetting> {
	@Override
	public void draw(SettingRow row, FileSetting file) {
		if (row.look == Look.SIMPLE) {
			SimpleLook.openInGlassMenu(row, file);
			return;
		}
		MenuCanvas c = row.canvas();
		float cy = row.cy();
		float small = Theme.MENU_SMALL;
		boolean waiting = FilePicker.isOpen();
		String pill = waiting ? "Choosing…" : file.isDefault() ? "Choose…" : "Change";
		float bw = c.tw(pill, Fonts.SEMIBOLD, small) + 12;
		boolean over = c.hovered(row.right - bw, cy - 5.5f, bw, 11);
		float pulse = waiting ? (float) (0.5 - 0.5 * Math.cos(c.time() * Math.PI * 2)) : 0;
		c.ui().fill(row.right - bw, cy - 5.5f, bw, 11, 5.5f, (Math.round((over ? 0.55f : 0.34f + 0.3f * pulse) * 255) << 24)
				| Theme.rgb(Theme.GOLD));
		c.text(pill, row.right - bw + 6, cy, small, Theme.TEXT, Fonts.SEMIBOLD);
		String v = file.isDefault() ? "Default" : c.ellipsize(file.fileName(), Fonts.MEDIUM, small, row.windowW * 0.5f - bw - 10);
		c.text(v, row.right - bw - 6 - c.tw(v, Fonts.MEDIUM, small), cy, small, file.isDefault() ? Theme.TEXT_GHOST : Theme.TEXT_MUTED, Fonts.MEDIUM);
		if (row.hovered && !file.isDefault()) {
			row.host.hover(file, file.name(), file.get() + "  Right-click to go back to the built-in default.");
		}
		row.hit(row.hitLeft, row.hitRight, (button, mx, my) -> {
			if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
				file.reset();
			} else {
				FilePicker.choose(file);
			}
			return null;
		});
	}
}
