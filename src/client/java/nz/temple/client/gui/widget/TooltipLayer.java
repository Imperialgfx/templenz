package nz.temple.client.gui.widget;

import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

import java.util.List;

public final class TooltipLayer {
	private Object hoverKey;
	private Object shownKey;
	private String hoverTitle;
	private String hoverText;
	private double hoverSince;
	private float tipX = Float.MIN_VALUE;
	private float tipY;
	private double tipBorn;
	private double tipSeen;
	private float tipAnchorX = Float.NaN;
	private float tipAnchorY;

	void beginFrame() {
		hoverKey = null;
		tipAnchorX = Float.NaN;
	}

	public void hover(Object key, String title, String text) {
		hoverKey = key;
		hoverTitle = title;
		hoverText = text;
	}

	public void anchorAt(float x, float y) {
		tipAnchorX = x;
		tipAnchorY = y;
	}

	public void draw(MenuCanvas c, boolean suppressed) {
		double time = c.time();
		if (hoverKey != shownKey) {
			shownKey = hoverKey;
			hoverSince = time;
			tipX = Float.MIN_VALUE;
		}
		if (hoverKey == null || hoverText == null || hoverText.isBlank() || time - hoverSince < 0.5 || suppressed) {
			return;
		}
		float maxW = 170;
		List<String> lines = c.wrap(hoverText.trim(), maxW, 8);
		float w = c.tw(hoverTitle, Fonts.SEMIBOLD, 9);
		for (String l : lines) {
			w = Math.max(w, c.tw(l, Fonts.MEDIUM, 8));
		}
		w += 14;
		float h = 18 + lines.size() * 10;
		float wantX = Float.isNaN(tipAnchorX) ? (float) c.mouseX() + 10 : tipAnchorX - w;
		float wantY = Float.isNaN(tipAnchorX) ? (float) c.mouseY() + 12 : tipAnchorY;
		if (wantX + w > c.designW() - 4) {
			wantX = (float) c.mouseX() - w - 8;
		}
		if (wantY + h > c.designH() - 4) {
			wantY = (float) c.mouseY() - h - 6;
		}
		if (tipX == Float.MIN_VALUE || time - tipSeen > 0.25) {
			tipX = wantX;
			tipY = wantY;
			tipBorn = time;
		}
		float follow = 1 - (float) Math.exp(-7.0 * Math.min(0.1, time - tipSeen));
		tipSeen = time;
		tipX += (wantX - tipX) * follow;
		tipY += (wantY - tipY) * follow;

		float age = (float) (time - tipBorn);
		float t = Math.min(1, age / 0.22f);
		float ease = 1 - (1 - t) * (1 - t) * (1 - t);
		float swell = 0.965f + 0.035f * ease;
		float alpha = Math.min(1, 0.72f + 0.28f * ease);
		float cx = tipX + w / 2;
		float cy = tipY + h / 2;
		float x = cx - w * swell / 2;
		float y = cy - h * swell / 2;
		c.goldPanel(x, y, w * swell, h * swell, 0.96f * alpha);
		c.text(hoverTitle, tipX + 7, tipY + 9, 9, Ui.white(alpha), Fonts.SEMIBOLD);
		for (int i = 0; i < lines.size(); i++) {
			c.text(lines.get(i), tipX + 7, tipY + 19 + i * 10, 8, (Math.round(0xCC * alpha) << 24) | Theme.WHITE_RGB, Fonts.MEDIUM);
		}
	}
}
