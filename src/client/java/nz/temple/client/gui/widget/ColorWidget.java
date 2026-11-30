package nz.temple.client.gui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.setting.ColorSetting;

import java.awt.Color;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;

final class ColorWidget implements SettingWidget<ColorSetting> {
	private static final class HexLabel {
		boolean set;
		boolean theme;
		int argb;
		String text;
	}

	private final Map<ColorSetting, HexLabel> hexLabels = new IdentityHashMap<>();

	private String hexLabel(ColorSetting color, int argb) {
		HexLabel label = hexLabels.get(color);
		if (label == null) {
			label = new HexLabel();
			hexLabels.put(color, label);
		}
		boolean theme = color.followsTheme();
		if (!label.set || label.argb != argb || label.theme != theme) {
			label.set = true;
			label.argb = argb;
			label.theme = theme;
			label.text = theme ? "Theme" : String.format(Locale.ROOT, "#%06X", Theme.rgb(argb));
		}
		return label.text;
	}

	@Override
	public void draw(SettingRow row, ColorSetting color) {
		MenuCanvas c = row.canvas();
		Ui ui = c.ui();
		SettingsSession session = row.session;
		float cy = row.cy();
		int argb = color.get();
		if (row.look == Look.GLASS) {
			float small = Theme.MENU_SMALL;
			String hex = hexLabel(color, argb);
			float sw = 24;
			ui.fill(row.right - sw, cy - 4.5f, sw, 9, 3f, Theme.WELL_STRONG);
			ui.fill(row.right - sw, cy - 4.5f, sw, 9, 3f, argb);
			ui.ring(row.right - sw, cy - 4.5f, sw, 9, 3f, Math.max(0.6f, 1f / c.k()), Theme.TEXT_HINT);
			c.text(hex, row.right - sw - 5 - c.tw(hex, Fonts.MEDIUM, small), cy, small, Theme.TEXT_FAINT, Fonts.MEDIUM);
			row.hit(row.hitLeft, row.hitRight, (button, mx, my) -> {
				if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
					color.reset();
					session.colors().forget(color);
				} else {
					session.colorOpen(session.colorOpen() == color ? null : color);
					if (session.colorOpen() != null) {
						session.colors().forget(color);
					}
				}
				return null;
			});
			if (session.colorOpen() == color) {
				session.colors().draw(c, color, row.windowX + 10, row.y + row.h + 2, row.windowW - 20);
			}
			return;
		}
		float x0 = row.controlX;
		ui.fill(x0, cy - 7, 14, 14, 7, Theme.OPAQUE | argb);
		ui.ring(x0, cy - 7, 14, 14, 7, 1, Theme.WELL_STRONG);
		float hx0 = x0 + 22;
		float hx1 = row.right;
		float barY = cy - 4;
		float[] hsb = Color.RGBtoHSB((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, null);
		int segments = 24;
		for (int i = 0; i < segments; i++) {
			float sx = hx0 + (hx1 - hx0) * i / segments;
			float ex = hx0 + (hx1 - hx0) * (i + 1) / segments;
			float r = i == 0 || i == segments - 1 ? 4 : 0;
			ui.fill(sx, barY, ex - sx + 0.5f, 8, r, Theme.OPAQUE | Color.HSBtoRGB(i / (float) segments, 0.85f, 1f));
		}
		float knobX = hx0 + (hx1 - hx0) * hsb[0];
		ui.fill(knobX - 5, barY - 2, 10, 12, 5, Theme.SIMPLE_KNOB);
		ui.ring(knobX - 5, barY - 2, 10, 12, 5, 1, Theme.BLACK_66);
		row.hit(hx0 - 2, hx1 + 2, (button, mx, my) -> {
			setHue(color, (mx - hx0) / Math.max(1, hx1 - hx0));
			return (dx, dy) -> setHue(color, (dx - hx0) / Math.max(1, hx1 - hx0));
		});
	}

	private static void setHue(ColorSetting color, double fraction) {
		int argb = color.get();
		float[] hsb = Color.RGBtoHSB((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, null);
		float sat = Math.max(0.35f, hsb[1]);
		float bri = Math.max(0.45f, hsb[2]);
		int rgb = Color.HSBtoRGB((float) Math.max(0, Math.min(0.999, fraction)), sat, bri) & 0xFFFFFF;
		color.set((argb & Theme.OPAQUE) | rgb);
	}
}
