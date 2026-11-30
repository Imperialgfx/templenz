package nz.temple.client.gui.popup;

import com.mojang.blaze3d.platform.InputConstants;
import nz.temple.client.gui.widget.MenuCanvas;
import nz.temple.client.modules.client.HudModule;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.module.ModuleManager;

public final class ThemePopup {
	private static final String GRADIENT = "Gradient";
	private static final String MATTE = "Static";

	private final MenuCanvas c;
	private final ModuleManager modules;
	private final nz.temple.client.gui.widget.ColorPicker picker = new nz.temple.client.gui.widget.ColorPicker();
	private boolean open;
	private double born;
	private boolean custom;
	private boolean editingSecond;

	public ThemePopup(MenuCanvas c, ModuleManager modules) {
		this.c = c;
		this.modules = modules;
	}

	public void open() {
		open = true;
		born = c.time();
		HudModule hud = modules.get(HudModule.class);
		custom = hud != null && (hud.currentTheme() < 0 || hud.themeMode.is(MATTE));
		editingSecond = false;
		picker.forgetAll();
	}

	public boolean isOpen() {
		return open;
	}

	public void close() {
		open = false;
	}

	public void key(int key) {
		if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_RETURN) {
			open = false;
		}
	}

	public void draw() {
		HudModule hud = modules.get(HudModule.class);
		float dw = c.designW();
		float dh = c.designH();
		float age = (float) (c.time() - born);
		float t = Math.min(1, age / 0.25f);
		float ease = 1 - (1 - t) * (1 - t) * (1 - t);
		c.rect(0, 0, dw, dh, Math.round(0x80 * ease) << 24);
		c.hit(-10000, -10000, 20000, 20000, (button, mx, my) -> {
			open = false;
			return null;
		});
		int rows = (HudModule.THEMES.length + 1) / 2;
		float cellW = 128;
		float cellH = 26;
		float w = 14 + cellW * 2 + 6 + 14;
		float gridW = cellW * 2 + 6;
		float pickerW = gridW - 70;
		float customH = cellH + 5 + (custom ? 22 + 62 : 0);
		float h = 34 + rows * (cellH + 5) + customH + 36;
		float swell = 0.94f + 0.06f * ease;
		float x = (dw - w) / 2;
		float y = (dh - h) / 2 + (1 - ease) * 8;
		c.goldPanel(x + w * (1 - swell) / 2, y + h * (1 - swell) / 2, w * swell, h * swell, 0.97f * (0.6f + 0.4f * ease));
		c.hit(x, y, w, h, (button, mx, my) -> null);
		c.icon(Icons.Icon.PALETTE, x + 18, y + 16, 10, Theme.OPAQUE | Theme.rgb(Theme.primary()));
		c.text("Theme", x + 28, y + 16, 11.5f, Ui.white(ease), Fonts.SEMIBOLD);
		String hint = "Colours for the HUD, effects and settings";
		c.text(hint, x + w - 14 - c.tw(hint, Fonts.MEDIUM, 7.5f), y + 16, 7.5f, (Math.round(0x99 * ease) << 24) | Theme.WHITE_RGB, Fonts.MEDIUM);
		int current = hud == null || custom ? -1 : hud.currentTheme();
		for (int i = 0; i < HudModule.THEMES.length; i++) {
			String[] theme = HudModule.THEMES[i];
			int c1 = Theme.OPAQUE | Integer.parseInt(theme[1], 16);
			int c2 = Theme.OPAQUE | Integer.parseInt(theme[2], 16);
			float cx = x + 14 + (i % 2) * (cellW + 6);
			float cy = y + 34 + (i / 2) * (cellH + 5);
			boolean over = c.hovered(cx, cy, cellW, cellH);
			float glow = c.hoverEase(theme, over);
			boolean selected = i == current;
			c.overlayFill(cx, cy, cellW, cellH, 8, (Math.round(0x22 + 0x26 * glow + (selected ? 0x20 : 0)) << 24) | Theme.WHITE_RGB, 0);
			if (selected) {
				c.overlayFill(cx, cy, cellW, cellH, 8, Theme.BLACK_E0 | Theme.rgb(c1), 1.4f);
			}
			c.overlayFill(cx + 16, cy + 6, 14, 14, 7, c2, 0);
			c.overlayFill(cx + 7, cy + 6, 14, 14, 7, c1, 0);
			c.text(theme[0], cx + 38, cy + cellH / 2, 9, Theme.WHITE_F0, Fonts.SEMIBOLD);
			if (selected) {
				c.icon(Icons.Icon.CHECK, cx + cellW - 12, cy + cellH / 2, 9, Theme.OPAQUE | Theme.rgb(c1));
			}
			int index = i;
			c.hit(cx, cy, cellW, cellH, (button, mx, my) -> {
				if (hud != null) {
					hud.applyTheme(index);
					hud.themeMode.set(GRADIENT);
					custom = false;
				}
				return null;
			});
		}
		if (hud != null) {
			drawCustom(hud, x + 14, y + 34 + rows * (cellH + 5), gridW, cellH, pickerW);
		}
		String note = "Fine-tune the colours under Client, HUD.";
		c.text(note, x + 14, y + h - 14, 8, (Math.round(0x99 * ease) << 24) | Theme.WHITE_RGB, Fonts.MEDIUM);
		c.confirmButton(x + w - 14 - 60, y + h - 22, 60, "Done", Theme.WELL_STRONG, () -> open = false);
	}

	private void drawCustom(HudModule hud, float x, float y, float w, float cellH, float pickerW) {
		boolean matte = hud.themeMode.is(MATTE);
		int c1 = Theme.OPAQUE | Theme.rgb(hud.accent.get());
		int c2 = Theme.OPAQUE | Theme.rgb(hud.accent2.get());
		boolean over = c.hovered(x, y, w, cellH);
		float glow = c.hoverEase(this, over);
		c.overlayFill(x, y, w, cellH, 8, (Math.round(0x22 + 0x26 * glow + (custom ? 0x20 : 0)) << 24) | Theme.WHITE_RGB, 0);
		if (custom) {
			c.overlayFill(x, y, w, cellH, 8, Theme.BLACK_E0 | Theme.rgb(c1), 1.4f);
		}
		if (!matte) {
			c.overlayFill(x + 16, y + 6, 14, 14, 7, c2, 0);
		}
		c.overlayFill(x + 7, y + 6, 14, 14, 7, c1, 0);
		c.text("Custom", x + 38, y + cellH / 2, 9, Theme.WHITE_F0, Fonts.SEMIBOLD);
		String kind = matte ? "Matte" : "Gradient";
		c.text(kind, x + w - 12 - (custom ? 12 : 0) - c.tw(kind, Fonts.MEDIUM, 8), y + cellH / 2, 8, Theme.TEXT_FAINT, Fonts.MEDIUM);
		if (custom) {
			c.icon(Icons.Icon.CHECK, x + w - 12, y + cellH / 2, 9, c1);
		}
		c.hit(x, y, w, cellH, (button, mx, my) -> {
			custom = true;
			editingSecond = false;
			if (hud.themeMode.is("Rainbow")) {
				hud.themeMode.set(GRADIENT);
			}
			return null;
		});
		if (!custom) {
			return;
		}
		float sy = y + cellH + 5;
		float chipW = 58;
		chip(x, sy, chipW, "Gradient", !matte, () -> hud.themeMode.set(GRADIENT));
		chip(x + chipW + 4, sy, chipW, "Matte", matte, () -> {
			hud.themeMode.set(MATTE);
			editingSecond = false;
		});
		float py = sy + 22;
		colourWell(x, py, "Main", c1, !editingSecond, () -> editingSecond = false);
		if (!matte) {
			colourWell(x, py + 24, "Second", c2, editingSecond, () -> editingSecond = true);
		}
		picker.draw(c, editingSecond && !matte ? hud.accent2 : hud.accent, x + w - pickerW, py, pickerW);
	}

	private void chip(float x, float y, float w, String label, boolean on, Runnable action) {
		boolean over = c.hovered(x, y, w, 16);
		float glow = c.hoverEase(label, over);
		c.overlayFill(x, y, w, 16, 8, on ? Theme.WELL_STRONG : (Math.round(0x14 + 0x18 * glow) << 24) | Theme.WHITE_RGB, 0);
		if (on) {
			c.overlayFill(x, y, w, 16, 8, Theme.BLACK_90 | Theme.rgb(Theme.primary()), 1f);
		}
		c.text(label, x + (w - c.tw(label, Fonts.SEMIBOLD, 8)) / 2, y + 8, 8, on ? Theme.TEXT : Theme.TEXT_MUTED, Fonts.SEMIBOLD);
		c.hit(x, y, w, 16, (button, mx, my) -> {
			action.run();
			return null;
		});
	}

	private void colourWell(float x, float y, String label, int colour, boolean on, Runnable action) {
		float w = 62;
		boolean over = c.hovered(x, y, w, 20);
		float glow = c.hoverEase(label + "well", over);
		c.overlayFill(x, y, w, 20, 7, (Math.round(0x16 + 0x18 * glow + (on ? 0x16 : 0)) << 24) | Theme.WHITE_RGB, 0);
		if (on) {
			c.overlayFill(x, y, w, 20, 7, Theme.OUTLINE, 1f);
		}
		c.overlayFill(x + 5, y + 4, 12, 12, 6, colour, 0);
		c.text(label, x + 22, y + 10, 8, Theme.WHITE_F0, Fonts.MEDIUM);
		c.hit(x, y, w, 20, (button, mx, my) -> {
			action.run();
			return null;
		});
	}
}
