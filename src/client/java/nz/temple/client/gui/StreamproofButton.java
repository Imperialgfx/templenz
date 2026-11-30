package nz.temple.client.gui;

import nz.temple.client.gui.widget.MenuCanvas;
import nz.temple.client.modules.client.Streamproof;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.module.ModuleManager;

final class StreamproofButton {
	private StreamproofButton() {
	}

	static void draw(MenuCanvas c, Ui ui, ModuleManager modules, boolean interactable, float x) {
		Streamproof streamer = modules.get(Streamproof.class);
		if (streamer == null) {
			return;
		}
		float size = 18;
		float y = 7;
		boolean on = streamer.isEnabled();
		boolean over = interactable && c.hovered(x, y, size, size);
		float glow = c.hoverEase("streamproof-button", over);
		int accent = Theme.rgb(Theme.primary());
		ui.glass(x, y, size, size, size / 2);
		if (on) {
			ui.fill(x + 2, y + 2, size - 4, size - 4, (size - 4) / 2, (Math.round(0x2E + 0x22 * glow) << 24) | accent);
		} else if (glow > 0.02f) {
			ui.fill(x, y, size, size, size / 2, (Math.round(0x30 * glow) << 24) | Theme.rgb(Theme.GOLD));
		}
		c.icon(Icons.Icon.EYE, x + size / 2, y + size / 2, 10, on ? (over ? Theme.TEXT : Theme.OPAQUE | accent)
				: over ? Theme.GOLD_LIGHT : Theme.TEXT_FAINT);
		if (over) {
			c.hover("streamproof", "Streamproof: " + (on ? "on" : "off"), Streamproof.HELP);
		}
		if (interactable) {
			c.hit(x, y, size, size, (button, mx, my) -> {
				streamer.toggle();
				return null;
			});
		}
	}
}
