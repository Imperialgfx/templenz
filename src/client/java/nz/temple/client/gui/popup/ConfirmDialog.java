package nz.temple.client.gui.popup;

import nz.temple.client.gui.widget.MenuCanvas;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;

import java.util.List;

public final class ConfirmDialog {
	private record Request(String title, String body, String yes, int yesTint, String no, Runnable action) {
	}

	private final MenuCanvas c;
	private Request open;

	public ConfirmDialog(MenuCanvas c) {
		this.c = c;
	}

	public void show(String title, String body, String yes, int yesTint, String no, Runnable action) {
		open = new Request(title, body, yes, yesTint, no, action);
	}

	public boolean isOpen() {
		return open != null;
	}

	public void close() {
		open = null;
	}

	public void draw() {
		Request dialog = open;
		float dw = c.designW();
		float dh = c.designH();
		c.rect(0, 0, dw, dh, 0x99000000);
		c.hit(-10000, -10000, 20000, 20000, (button, mx, my) -> null);

		List<String> body = c.wrap(dialog.body(), 218, 9);
		float w = 246;
		float h = 34 + body.size() * 11 + 30;
		float x = (dw - w) / 2;
		float y = (dh - h) / 2;
		c.goldPanel(x, y, w, h, 0.97f);
		c.text(dialog.title(), x + 14, y + 17, 11.5f, Theme.TEXT, Fonts.SEMIBOLD);
		float ty = y + 32;
		for (String line : body) {
			c.text(line, x + 14, ty + 5, 9, Theme.WHITE_C8, Fonts.MEDIUM);
			ty += 11;
		}
		float by = y + h - 22;
		c.confirmButton("confirm-yes", x + w - 14 - 78, by, 78, dialog.yes(), dialog.yesTint(), () -> {
			dialog.action().run();
			open = null;
		});
		c.confirmButton("confirm-no", x + w - 14 - 78 - 66, by, 60, dialog.no(), Theme.WELL_HOVER, () -> open = null);
	}
}
