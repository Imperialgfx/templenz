package nz.temple.client.gui.widget;

import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.FontDescription;

public final class SimpleLook {
	private static final float SMALL = Theme.SIMPLE_SMALL;

	private SimpleLook() {
	}

	private static int accent() {
		return Theme.primary();
	}

	public static void centered(MenuCanvas c, String text, float x, float cy, float size, int argb, FontDescription font) {
		c.text(text, x - c.tw(text, font, size) / 2, cy, size, argb, font);
	}

	public static String fit(MenuCanvas c, String text, FontDescription font, float size, float maxW) {
		return maxW <= 0 || c.tw(text, font, size) <= maxW ? text : c.ellipsize(text, font, size, maxW);
	}

	public static void switchControl(MenuCanvas c, Object key, float x, float y, float w, float h, boolean on) {
		Ui ui = c.ui();
		float t = c.ease(key, MenuCanvas.SLOT_SWITCH, on, 9, true);
		float r = h / 2;
		if (t > 0.01f) {
			ui.shadow(x, y + 1, w, h, r, 7, (Math.round(0x70 * t) << 24) | Theme.rgb(accent()));
		}
		ui.fill(x, y, w, h, r, Ui.lerpColor(Theme.SIMPLE_TRACK, Theme.OPAQUE | Theme.rgb(accent()), t));
		float knob = h - 3;
		float kx = x + 1.5f + (w - 3 - knob) * t;
		ui.fill(kx, y + 1.5f, knob, knob, knob / 2, Theme.SIMPLE_KNOB);
		ui.ring(kx, y + 1.5f, knob, knob, knob / 2, 0.6f, Theme.BLACK_33);
	}

	public static void pill(SettingRow row, Object key, String label, float x0, float x1, Runnable action) {
		MenuCanvas c = row.canvas();
		boolean over = row.over(x0, x1);
		float glow = c.ease(key, MenuCanvas.SLOT_BUTTON, over, 16, true);
		float h = row.h - 8;
		c.ui().fill(x0, row.y + 4, x1 - x0, h, h / 2, Ui.lerpColor(Theme.HAIRLINE, Theme.WHITE_38, glow));
		centered(c, fit(c, label, Fonts.SEMIBOLD, SMALL, x1 - x0 - 16), (x0 + x1) / 2, row.cy(), SMALL, Theme.SIMPLE_TEXT, Fonts.SEMIBOLD);
		if (action != null) {
			row.hit(x0, x1, (b, mx, my) -> {
				action.run();
				return null;
			});
		}
	}

	public static void stepper(SettingRow row, Object key, String value, float x0, float x1) {
		MenuCanvas c = row.canvas();
		boolean over = row.over(x0, x1);
		float glow = c.ease(key, MenuCanvas.SLOT_BUTTON, over, 16, true);
		float h = row.h - 8;
		c.ui().fill(x0, row.y + 4, x1 - x0, h, h / 2, Ui.lerpColor(Theme.HAIRLINE, Theme.WHITE_38, glow));
		float cy = row.cy();
		chevronLeft(c, x0 + 11, cy, 8, Theme.TEXT_QUIET);
		c.icon(Icons.Icon.CHEVRON_RIGHT, x1 - 11, cy, 8, Theme.TEXT_QUIET);
		centered(c, fit(c, value, Fonts.SEMIBOLD, SMALL, x1 - x0 - 34), (x0 + x1) / 2, cy, SMALL, Theme.OPAQUE | Theme.rgb(accent()), Fonts.SEMIBOLD);
	}

	public static void chevronLeft(MenuCanvas c, float cx, float cy, float size, int argb) {
		GuiGraphicsExtractor g = c.graphics();
		Ui ui = c.ui();
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(ui.mapX(cx), ui.mapY(cy));
		pose.rotate((float) (Math.PI / 2));
		Icons.draw(g, Icons.Icon.CHEVRON_DOWN, 0, 0, size * c.k(), c.fade(argb));
		pose.popMatrix();
	}

	public static void openInGlassMenu(SettingRow row, Object setting) {
		SettingHost host = row.host;
		pill(row, setting, "Open in glass menu  ›", row.controlX, row.right, host::openFullMenu);
	}
}
