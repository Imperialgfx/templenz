package nz.temple.client.gui.widget;

import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.setting.ColorSetting;

import java.awt.Color;
import java.util.IdentityHashMap;
import java.util.Map;

public final class ColorPicker {
	private final Map<ColorSetting, float[]> hsv = new IdentityHashMap<>();
	private int lastDetent = Integer.MIN_VALUE;

	public void forget(ColorSetting color) {
		hsv.remove(color);
	}

	public void forgetAll() {
		hsv.clear();
	}

	private static float clamp01(float v) {
		return Math.max(0, Math.min(1, v));
	}

	private float[] hsvOf(ColorSetting color) {
		return hsv.computeIfAbsent(color, key -> {
			int argb = key.get();
			float[] v = Color.RGBtoHSB((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, null);
			return new float[] {v[0], v[1], v[2], ((argb >>> 24) & 0xFF) / 255f};
		});
	}

	private static int hsb(float h, float s, float b) {
		return Theme.OPAQUE | Theme.rgb(Color.HSBtoRGB(h, s, b));
	}

	private void applyHsv(ColorSetting color, float[] v) {
		color.set((Math.round(v[3] * 255) << 24) | Theme.rgb(hsb(v[0], v[1], v[2])));
	}

	public void draw(MenuCanvas c, ColorSetting color, float px, float py, float w) {
		float[] v = hsvOf(color);
		float svW = w - 26;
		float svH = 40;
		int columns = 24;
		for (int i = 0; i < columns; i++) {
			float sat = i / (columns - 1f);
			c.vgrad(px + svW * i / columns, py, svW / columns + 0.8f / c.k(), svH, hsb(v[0], sat, 1), Theme.BLACK);
		}
		float markX = px + svW * v[1];
		float markY = py + svH * (1 - v[2]);
		c.outline(markX - 2, markY - 2, 4, 4, Theme.TEXT);
		float hx = px + svW + 5;
		int bands = 24;
		for (int i = 0; i < bands; i++) {
			c.vgrad(hx, py + svH * i / bands, 8, svH / bands + 0.8f / c.k(), hsb((float) i / bands, 1, 1), hsb((float) (i + 1) / bands, 1, 1));
		}
		c.rect(hx - 1, py + svH * v[0] - 0.75f, 10, 1.5f, Theme.TEXT);
		float ax = px + w - 8;
		c.rect(ax, py, 8, svH, Theme.WELL_ACTIVE);
		int rgb = Theme.rgb(color.get());
		c.vgrad(ax, py, 8, svH, Theme.OPAQUE | rgb, rgb);
		c.rect(ax - 1, py + svH * (1 - v[3]) - 0.75f, 10, 1.5f, Theme.TEXT);

		c.hit(px, py, svW, svH, (button, mx, my) -> {
			MenuCanvas.Drag d = (dx, dy) -> {
				v[1] = clamp01((float) ((dx - px) / svW));
				v[2] = 1 - clamp01((float) ((dy - py) / svH));
				applyHsv(color, v);
				detent(v[1] * 0.5 + v[2] * 0.5, (int) (v[1] * 16) * 17 + (int) (v[2] * 16));
			};
			d.move(mx, my);
			return d;
		});
		c.hit(hx - 1, py, 10, svH, (button, mx, my) -> {
			MenuCanvas.Drag d = (dx, dy) -> {
				v[0] = clamp01((float) ((dy - py) / svH)) * 0.999f;
				applyHsv(color, v);
				detent(1 - v[0], (int) (v[0] * 32));
			};
			d.move(mx, my);
			return d;
		});
		c.hit(ax - 1, py, 10, svH, (button, mx, my) -> {
			MenuCanvas.Drag d = (dx, dy) -> {
				v[3] = 1 - clamp01((float) ((dy - py) / svH));
				applyHsv(color, v);
				detent(v[3], (int) (v[3] * 32));
			};
			d.move(mx, my);
			return d;
		});
		float sy = py + svH + 6;
		for (int i = 0; i < ColorSetting.SWATCHES.length; i++) {
			int swatch = ColorSetting.SWATCHES[i];
			float sx = px + i * 15;
			c.rect(sx, sy, 11, 10, swatch);
			if ((Theme.rgb(swatch)) == Theme.rgb(color.get())) {
				c.outline(sx - 1, sy - 1, 13, 12, Theme.TEXT);
			}
			c.hit(sx, sy, 11, 10, (button, mx, my) -> {
				color.set(swatch);
				forget(color);
				return null;
			});
		}
		String alpha = Math.round(v[3] * 100) + "% opacity";
		c.text(alpha, px + w - c.tw(alpha, Fonts.MEDIUM, 7.5f), sy + 5, 7.5f, Theme.TEXT_FAINT, Fonts.MEDIUM);
	}

	private void detent(double fraction, int notch) {
		if (notch != lastDetent) {
			lastDetent = notch;
			nz.temple.client.audio.UiSounds.slider(fraction);
		}
	}
}
