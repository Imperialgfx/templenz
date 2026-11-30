package nz.temple.client.gui.widget;

import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

public final class HudEditToolbar {
	private final MenuCanvas c;

	public HudEditToolbar(MenuCanvas c) {
		this.c = c;
	}

	public void draw(float edit, boolean active, Runnable done, Runnable reset) {
		Ui ui = c.ui();
		String message = "Drag widgets to move them, scroll over one to resize it";
		float messageW = c.tw(message, Fonts.MEDIUM, 8.5f);
		float doneW = toolbarButtonWidth("Done");
		float resetW = toolbarButtonWidth("Reset");
		float h = 22;
		float w = 21 + messageW + 12 + resetW + 5 + doneW + 6;
		float x = (c.designW() - w) / 2;
		float y = c.designH() * 0.14f - (1 - edit) * 16;
		float prev = ui.alpha();
		ui.alpha(prev * edit);
		c.goldPanel(x, y, w, h, 0.96f * edit);
		c.icon(Icons.Icon.MOVE, x + 12, y + h / 2, 9, Theme.GOLD_LIGHT);
		c.text(message, x + 21, y + h / 2, 8.5f, Theme.TEXT, Fonts.MEDIUM);
		if (active) {
			toolbarButton(x + w - 6 - doneW, y + 3.5f, doneW, Icons.Icon.CHECK, "Done", Theme.GOLD_WASH, done);
			toolbarButton(x + w - 6 - doneW - 5 - resetW, y + 3.5f, resetW, Icons.Icon.RESET, "Reset", Theme.WELL_HOVER, reset);
		}
		ui.alpha(prev);
	}

	private float toolbarButtonWidth(String label) {
		return 16 + c.tw(label, Fonts.SEMIBOLD, 8) + 8;
	}

	private void toolbarButton(float x, float y, float w, Icons.Icon glyph, String label, int tint, Runnable action) {
		boolean over = c.hovered(x, y, w, 15);
		float glow = c.hoverEase(glyph, over);
		int alpha = Math.min(255, ((tint >>> 24) & 0xFF) + Math.round(0x50 * glow));
		c.overlayFill(x, y, w, 15, 7.5f, (alpha << 24) | Theme.rgb(tint), 0);
		c.icon(glyph, x + 9, y + 7.5f, 7.5f, Theme.TEXT);
		c.text(label, x + 16, y + 8, 8, Theme.TEXT, Fonts.SEMIBOLD);
		c.hit(x, y, w, 15, (button, mx, my) -> {
			action.run();
			return null;
		});
	}
}
