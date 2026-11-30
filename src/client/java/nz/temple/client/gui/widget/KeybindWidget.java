package nz.temple.client.gui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import nz.temple.client.input.KeyNames;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.setting.KeybindSetting;

final class KeybindWidget implements SettingWidget<KeybindSetting> {
	@Override
	public void draw(SettingRow row, KeybindSetting key) {
		MenuCanvas c = row.canvas();
		SettingsSession session = row.session;
		boolean moduleKey = row.moduleKey;
		float cy = row.cy();
		if (row.look == Look.GLASS) {
			float small = Theme.MENU_SMALL;
			String name = session.listening() == key ? "Press a key…" : KeyNames.name(key.get());
			float bw = Math.max(40, c.tw(name, Fonts.SEMIBOLD, small) + 12);
			float pulse = session.listening() == key ? (float) (0.5 - 0.5 * Math.cos(c.time() * Math.PI * 2)) : 0;
			c.ui().fill(row.right - bw, cy - 5.5f, bw, 11, 5.5f, Ui.white(0.1f + 0.2f * pulse));
			c.text(name, row.right - bw + (bw - c.tw(name, Fonts.SEMIBOLD, small)) / 2, cy, small, Theme.TEXT, Fonts.SEMIBOLD);
			row.hit(row.hitLeft, row.hitRight, (button, mx, my) -> {
				if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
					key.set(KeybindSetting.NONE);
					session.stopListening();
				} else if (session.listening() == key) {
					session.stopListening();
				} else {
					session.listen(key, moduleKey);
				}
				return null;
			});
			return;
		}
		String label = session.listening() == key ? "Press a key…" : key.isBound() ? KeyNames.name(key.get()) : "None";
		SimpleLook.pill(row, key, label, row.controlX, row.right, () -> session.listen(key, moduleKey));
		if (row.hovered) {
			row.host.hover(key, moduleKey ? "Keybind" : key.name(), key.description() != null && !key.description().isEmpty() ? key.description()
					: "Click, then press the key to bind. Esc or Backspace clears it.");
		}
	}
}
