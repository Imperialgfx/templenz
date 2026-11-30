package nz.temple.client.gui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.setting.TextSetting;
import nz.temple.ui.FieldView;

import java.util.function.ToDoubleFunction;

final class TextWidget implements SettingWidget<TextSetting> {
	@Override
	public void draw(SettingRow row, TextSetting text) {
		MenuCanvas c = row.canvas();
		SettingsSession session = row.session;
		float cy = row.cy();
		boolean active = session.editing() == text;
		if (row.look == Look.GLASS) {
			float small = Theme.MENU_SMALL;
			float fw = row.windowW * 0.5f;
			float fx0 = row.right - fw;
			c.ui().fill(fx0, cy - 5.5f, fw, 11, 5.5f, active ? Theme.WELL_ACTIVE : Theme.WELL);
			if (active) {
				c.ui().ring(fx0, cy - 5.5f, fw, 11, 5.5f, Math.max(0.6f, 1f / c.k()), Theme.withAlpha(Theme.GOLD, 0xB0));
			}
			String value = text.get();
			boolean empty = value.isEmpty();
			TextInput input = session.editInput();
			if (active) {
				ToDoubleFunction<String> measure = s -> c.tw(s, Fonts.MEDIUM, small);
				FieldView.Window window = input.view().follow(value, input.caret(), measure, fw - 12);
				input.drewLine(fx0 + 6, window, measure);
				c.text(empty ? text.placeholder() : window.text(), fx0 + 6, cy, small, empty ? Theme.TEXT_HINT : Theme.TEXT, Fonts.MEDIUM);
				if ((c.time() % 1.0) < 0.55) {
					c.rect(fx0 + 6 + (empty ? 0 : c.tw(window.text().substring(0, window.caret()), Fonts.MEDIUM, small)) + 0.5f, cy - 4,
							1f / c.k() * 1.2f, 8, Theme.TEXT_SOFT);
				}
			} else {
				String shown = empty ? text.placeholder() : c.ellipsize(value, Fonts.MEDIUM, small, fw - 12);
				c.text(shown, fx0 + 6, cy, small, empty ? Theme.TEXT_HINT : Theme.TEXT, Fonts.MEDIUM);
			}
			row.hit(row.hitLeft, row.hitRight, (button, mx, my) -> {
				if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
					text.reset();
					session.edit(null);
				} else if (active) {
					if (mx >= fx0 && mx <= fx0 + fw) {
						input.place(mx, my);
					} else {
						session.edit(null);
					}
				} else {
					session.edit(text);
				}
				return null;
			});
			return;
		}
		float small = Theme.SIMPLE_SMALL;
		float x0 = row.controlX;
		float bh = row.h - 8;
		int a = Theme.rgb(Theme.primary());
		c.ui().fill(x0, row.y + 4, row.right - x0, bh, bh / 2, active ? Theme.BLACK_40 : Theme.SIMPLE_FIELD);
		if (active) {
			c.ui().ring(x0, row.y + 4, row.right - x0, bh, bh / 2, 1, Theme.BLACK_90 | a);
		}
		TextInput input = session.editInput();
		if (active) {
			ToDoubleFunction<String> measure = s -> c.tw(s, Fonts.MEDIUM, small);
			FieldView.Window window = input.view().follow(text.get(), input.caret(), measure, row.right - x0 - 14);
			input.drewLine(x0 + 8, window, measure);
			c.text(window.text(), x0 + 8, cy, small, Theme.SIMPLE_TEXT, Fonts.MEDIUM);
			if ((c.time() % 1.0) < 0.55) {
				c.text("|", x0 + 8 + c.tw(window.text().substring(0, window.caret()), Fonts.MEDIUM, small), cy, small, Theme.SIMPLE_TEXT, Fonts.MEDIUM);
			}
		} else {
			String shown = text.get().isEmpty() ? "(empty)" : text.get();
			c.text(SimpleLook.fit(c, shown, Fonts.MEDIUM, small, row.right - x0 - 14), x0 + 8, cy, small,
					!text.get().isEmpty() ? Theme.SIMPLE_TEXT : Theme.TEXT_QUIET, Fonts.MEDIUM);
		}
		row.hit(x0, row.right, (button, mx, my) -> {
			if (active) {
				input.place(mx, my);
			} else {
				session.edit(text);
			}
			return null;
		});
	}
}
