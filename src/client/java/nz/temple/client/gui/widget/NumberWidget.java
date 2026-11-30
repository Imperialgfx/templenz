package nz.temple.client.gui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import nz.temple.client.audio.UiSounds;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.setting.NumberSetting;

final class NumberWidget implements SettingWidget<NumberSetting> {
	static void slide(NumberSetting n, double fraction) {
		double before = n.get();
		n.setFraction(fraction);
		if (n.get() != before) {
			UiSounds.slider(n.fraction());
		}
	}

	static void nudge(NumberSetting n, int direction, boolean big) {
		double before = n.get();
		n.set(Math.max(n.min(), Math.min(n.max(), before + direction * n.step() * (big ? 10 : 1))));
		if (n.get() != before) {
			UiSounds.slider(n.fraction());
		}
	}

	@Override
	public void draw(SettingRow row, NumberSetting n) {
		MenuCanvas c = row.canvas();
		Ui ui = c.ui();
		float cy = row.cy();
		if (row.look == Look.GLASS) {
			String v = n.display();
			float valueW = 36;
			float s0 = row.windowX + row.windowW * 0.46f;
			float s1 = row.right - valueW - 6;
			float frac = (float) n.fraction();
			int accent = Theme.color(0);
			ui.fill(s0, cy - 1.5f, s1 - s0, 3f, 1.5f, Theme.WELL_LIT);
			ui.fill(s0, cy - 1.5f, (s1 - s0) * frac, 3f, 1.5f, Theme.OPAQUE | accent);
			ui.fill(s0 + (s1 - s0) * frac - 2f, cy - 4.5f, 4f, 9f, 2f, Theme.TEXT);
			c.text(v, row.right - c.tw(v, Fonts.SEMIBOLD, Theme.MENU_SMALL), cy, Theme.MENU_SMALL, Theme.TEXT, Fonts.SEMIBOLD);
			row.hit(row.hitLeft, row.hitRight, (button, mx, my) -> {
				if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
					n.reset();
					return null;
				}
				if (mx < s0 - 6 || mx > s1 + 6) {
					return null;
				}
				slide(n, (mx - s0) / (s1 - s0));
				return (dx, dy) -> slide(n, (dx - s0) / (s1 - s0));
			});
			return;
		}
		int a = Theme.rgb(Theme.primary());
		float small = Theme.SIMPLE_SMALL;
		String value = n.display();
		float valW = Math.max(30, c.tw(value, Fonts.SEMIBOLD, small) + 12);
		float sx0 = row.controlX;
		float sx1 = row.right - valW - 8;
		float trackY = cy - 2;
		ui.fill(sx0, trackY, sx1 - sx0, 4, 2, Theme.WELL_ACTIVE);
		float fillW = (float) ((sx1 - sx0) * n.fraction());
		if (fillW > 0.5f) {
			ui.fill(sx0, trackY, fillW, 4, 2, Theme.OPAQUE | a);
		}
		float knob = sx0 + fillW;
		ui.fill(knob - 5.5f, cy - 5.5f, 11, 11, 5.5f, Theme.SIMPLE_KNOB);
		ui.ring(knob - 5.5f, cy - 5.5f, 11, 11, 5.5f, 0.6f, Theme.BLACK_33);
		ui.fill(row.right - valW, cy - 7.5f, valW, 15, 7.5f, Theme.SIMPLE_FIELD);
		c.text(value, row.right - valW / 2 - c.tw(value, Fonts.SEMIBOLD, small) / 2, cy, small, Theme.SIMPLE_TEXT, Fonts.SEMIBOLD);
		row.hit(sx0 - 6, sx1 + 6, (button, mx, my) -> {
			slide(n, (mx - sx0) / Math.max(1, sx1 - sx0));
			return (dx, dy) -> slide(n, (dx - sx0) / Math.max(1, sx1 - sx0));
		});
	}
}
