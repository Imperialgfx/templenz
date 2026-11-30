package nz.temple.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

import java.util.Map;

final class HudHandles {
	private final Ui ui;
	private final HudLayout layout;
	private final Map<String, String> titles;

	HudHandles(Ui ui, HudLayout layout, Map<String, String> titles) {
		this.ui = ui;
		this.layout = layout;
		this.titles = titles;
	}

	void draw(GuiGraphicsExtractor g, Minecraft mc) {
		float baseK = layout.baseK();
		double scale = mc.getWindow().getGuiScale();
		double mx = mc.mouseHandler.xpos() / scale;
		double my = mc.mouseHandler.ypos() / scale;
		String label = null;
		float[] labelRect = null;
		for (Map.Entry<String, float[]> e : layout.entries().entrySet()) {
			float[] r = e.getValue();
			boolean held = e.getKey().equals(layout.dragging());
			float inset = 3 * baseK;
			boolean over = mx >= r[0] - inset && my >= r[1] - inset && mx <= r[0] + r[2] + inset && my <= r[1] + r[3] + inset;
			float x = r[0] - inset;
			float y = r[1] - inset;
			float w = r[2] + inset * 2;
			float h = r[3] + inset * 2;
			int gold = Theme.rgb(Theme.GOLD);
			ui.fill(x, y, w, h, 5 * baseK, held ? Theme.BLACK_33 | gold : over ? Theme.HAIRLINE : Theme.HOVER_SOFT);
			ui.ring(x, y, w, h, 5 * baseK, 1, (held ? 0xE6 : over ? 0xA0 : 0x55) << 24 | gold);
			if (held || over && (label == null || !label.equals(layout.dragging()))) {
				label = e.getKey();
				labelRect = new float[] {x, y, w, h};
			}
		}
		if (label != null) {
			g.nextStratum();
			float s = baseK;
			String text = titles.getOrDefault(label, label) + "  ·  " + Math.round(layout.size(label) * 100) + "%";
			String hint = "scroll to resize";
			float tw = ui.textWidth(text, Fonts.SEMIBOLD, 7.5f * s);
			float hw = ui.textWidth(hint, Fonts.MEDIUM, 7 * s);
			float pw = 14 * s + tw + 8 * s + hw + 8 * s;
			float ph = 13 * s;
			int gw = g.guiWidth();
			float px = Math.max(2, Math.min(gw - pw - 2, labelRect[0]));
			float py = labelRect[1] > ph + 4 * s ? labelRect[1] - ph - 2 * s : labelRect[1] + labelRect[3] + 2 * s;
			nz.temple.client.render.GoldPanel.draw(g, Math.round(px), Math.round(py), Math.round(px + pw), Math.round(py + ph), 0.97f);
			nz.temple.client.render.Icons.draw(g, nz.temple.client.render.Icons.Icon.GRIP, px + 7 * s, py + ph / 2, 7 * s, Theme.GOLD_LIGHT);
			ui.textMiddle(text, px + 13 * s, py + ph / 2, 7.5f * s, Theme.TEXT, Fonts.SEMIBOLD);
			ui.textMiddle(hint, px + 13 * s + tw + 8 * s, py + ph / 2, 7 * s, Theme.TEXT_FAINT, Fonts.MEDIUM);
		}
	}
}
