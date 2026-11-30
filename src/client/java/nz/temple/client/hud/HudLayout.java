package nz.temple.client.hud;

import net.minecraft.client.Minecraft;
import nz.temple.client.render.Theme;
import nz.temple.client.render.UiScale;
import nz.temple.config.ConfigManager;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

final class HudLayout {
	private static final float MIN_SIZE = Theme.HUD_WIDGET_MIN;
	private static final float MAX_SIZE = Theme.HUD_WIDGET_MAX;

	private final Map<String, float[]> rects = new HashMap<>();
	private final Map<String, Keys> keys = new HashMap<>();
	private ConfigManager config;
	private String dragging;
	private double dragDX;
	private double dragDY;
	private float baseK = 1;

	void setConfig(ConfigManager config) {
		this.config = config;
	}

	void begin(float baseK) {
		this.baseK = baseK;
		rects.clear();
	}

	float baseK() {
		return baseK;
	}

	float[] rect(String id) {
		return rects.get(id);
	}

	Collection<float[]> rects() {
		return rects.values();
	}

	Map<String, float[]> entries() {
		return rects;
	}

	String dragging() {
		return dragging;
	}

	private static final class Keys {
		final String set;
		final String h;
		final String v;
		final String right;
		final String bottom;
		final String scale;

		Keys(String id) {
			set = "hud." + id + ".set";
			h = "hud." + id + ".h";
			v = "hud." + id + ".v";
			right = "hud." + id + ".right";
			bottom = "hud." + id + ".bottom";
			scale = "hud." + id + ".scale";
		}
	}

	private Keys keys(String id) {
		Keys found = keys.get(id);
		if (found == null) {
			found = new Keys(id);
			keys.put(id, found);
		}
		return found;
	}

	float size(String id) {
		return config == null ? 1 : (float) Math.max(MIN_SIZE, Math.min(MAX_SIZE, config.getExtra(keys(id).scale, 1)));
	}

	float kFor(String id) {
		return baseK * size(id);
	}

	boolean press(double mx, double my) {
		for (Map.Entry<String, float[]> e : rects.entrySet()) {
			float[] r = e.getValue();
			if (mx >= r[0] && my >= r[1] && mx <= r[0] + r[2] && my <= r[1] + r[3]) {
				dragging = e.getKey();
				dragDX = mx - r[0];
				dragDY = my - r[1];
				return true;
			}
		}
		return false;
	}

	void drag(double mx, double my) {
		float[] r = dragging == null ? null : rects.get(dragging);
		if (r == null || config == null) {
			return;
		}
		var window = Minecraft.getInstance().getWindow();
		int gw = window.getGuiScaledWidth();
		int gh = window.getGuiScaledHeight();
		double x = Math.max(0, Math.min(gw - r[2], mx - dragDX));
		double y = Math.max(0, Math.min(gh - r[3], my - dragDY));
		boolean right = x + r[2] / 2 > gw / 2.0;
		boolean bottom = y + r[3] / 2 > gh / 2.0;
		double f = UiScale.factor();
		Keys key = keys(dragging);
		config.putExtra(key.set, 1);
		config.putExtra(key.h, (right ? gw - x - r[2] : x) / f);
		config.putExtra(key.v, (bottom ? gh - y - r[3] : y) / f);
		config.putExtra(key.right, right ? 1 : 0);
		config.putExtra(key.bottom, bottom ? 1 : 0);
	}

	void release() {
		dragging = null;
	}

	boolean scroll(double mx, double my, double amount) {
		String id = widgetAt(mx, my);
		if (id == null) {
			return false;
		}
		resize(id, amount > 0 ? 0.1f : -0.1f);
		return true;
	}

	void resize(String id, float step) {
		if (config == null) {
			return;
		}
		float next = Math.round((size(id) + step) * 10) / 10f;
		config.putExtra(keys(id).scale, Math.max(MIN_SIZE, Math.min(MAX_SIZE, next)));
	}

	String widgetAt(double mx, double my) {
		for (Map.Entry<String, float[]> e : rects.entrySet()) {
			float[] r = e.getValue();
			if (mx >= r[0] && my >= r[1] && mx <= r[0] + r[2] && my <= r[1] + r[3]) {
				return e.getKey();
			}
		}
		return null;
	}

	void reset(Collection<String> ids) {
		if (config == null) {
			return;
		}
		for (String id : ids) {
			Keys key = keys(id);
			config.putExtra(key.set, 0);
			config.putExtra(key.scale, 1);
		}
	}

	float topInCorner(float chatRight, int gh) {
		float top = Float.MAX_VALUE;
		for (float[] r : rects.values()) {
			if (r[0] < chatRight && r[1] > gh * 0.5f) {
				top = Math.min(top, r[1]);
			}
		}
		return top;
	}

	float[] place(String id, float defX, float defY, float w, float h, int gw, int gh) {
		float x = defX;
		float y = defY;
		Keys key = keys(id);
		boolean placedByHand = config != null && config.getExtra(key.set, 0) == 1;
		if (placedByHand) {
			double f = UiScale.factor();
			double hOff = config.getExtra(key.h, 0) * f;
			double vOff = config.getExtra(key.v, 0) * f;
			x = (float) (config.getExtra(key.right, 0) == 1 ? gw - hOff - w : hOff);
			y = (float) (config.getExtra(key.bottom, 0) == 1 ? gh - vOff - h : vOff);
		}
		x = Math.max(0, Math.min(gw - w, x));
		y = Math.max(0, Math.min(gh - h, y));
		if (!placedByHand) {
			float gap = 5 * baseK;
			for (int tries = 0; tries < 24; tries++) {
				float[] hit = null;
				for (Map.Entry<String, float[]> e : rects.entrySet()) {
					float[] r = e.getValue();
					if (!e.getKey().equals(id) && x < r[0] + r[2] && x + w > r[0] && y < r[1] + r[3] && y + h > r[1]) {
						hit = r;
						break;
					}
				}
				if (hit == null) {
					break;
				}
				float[][] moves = {
						{x, hit[1] - h - gap},
						{x, hit[1] + hit[3] + gap},
						{x + w / 2 > gw / 2f ? hit[0] - w - gap : hit[0] + hit[2] + gap, y}};
				float bestX = x;
				float bestY = y;
				float best = Float.MAX_VALUE;
				for (float[] m : moves) {
					if (m[0] < 0 || m[1] < 0 || m[0] + w > gw || m[1] + h > gh) {
						continue;
					}
					float d = Math.abs(m[0] - x) + Math.abs(m[1] - y);
					if (d < best) {
						best = d;
						bestX = m[0];
						bestY = m[1];
					}
				}
				if (best == Float.MAX_VALUE) {
					break;
				}
				x = bestX;
				y = bestY;
			}
		}
		rects.put(id, new float[] {x, y, w, h});
		return new float[] {x, y};
	}
}
