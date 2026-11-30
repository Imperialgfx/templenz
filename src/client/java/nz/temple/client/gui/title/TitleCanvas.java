package nz.temple.client.gui.title;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import nz.temple.client.TempleNzClient;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.client.render.UiScale;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.network.chat.FontDescription;

public final class TitleCanvas {
	private static final int ACCENT_FALLBACK = Theme.GOLD;

	public record Hit(float x0, float y0, float x1, float y1, Runnable action, boolean sound) {
		public Hit(float x0, float y0, float x1, float y1, Runnable action) {
			this(x0, y0, x1, y1, action, true);
		}

		public boolean contains(double x, double y) {
			return x >= x0 && x <= x1 && y >= y0 && y <= y1;
		}
	}

	private final List<Hit> hits = new ArrayList<>();
	private final Map<String, float[]> buttonCentres = new HashMap<>();
	private final Map<Integer, Hit> rowHits = new HashMap<>();
	private final Map<String, Float> glow = new HashMap<>();
	private String pressedKey;
	private double pressedKeyAt = -100;
	private double time;
	private long lastNanos = System.nanoTime();
	private float frameDt;
	private float s = 1;
	private float mouseX;
	private float mouseY;
	private int width;
	private int height;

	public Ui ui() {
		return TempleNzClient.ui();
	}

	public void begin(int pointerX, int pointerY, int screenWidth, int screenHeight) {
		long now = System.nanoTime();
		double dt = Math.min(0.1, (now - lastNanos) / 1e9);
		lastNanos = now;
		time += dt;
		frameDt = (float) dt;
		s = UiScale.factor() * 1.08f;
		mouseX = pointerX / s;
		mouseY = pointerY / s;
		width = screenWidth;
		height = screenHeight;
		hits.clear();
		rowHits.clear();
	}

	public double time() {
		return time;
	}

	public float dt() {
		return frameDt;
	}

	public float s() {
		return s;
	}

	public float mouseX() {
		return mouseX;
	}

	public float mouseY() {
		return mouseY;
	}

	public float designW() {
		return width / s;
	}

	public float designH() {
		return height / s;
	}

	public List<Hit> hits() {
		return hits;
	}

	public Map<String, float[]> buttonCentres() {
		return buttonCentres;
	}

	public Map<Integer, Hit> rowHits() {
		return rowHits;
	}

	public Hit hit(float x0, float y0, float x1, float y1, Runnable action) {
		Hit hit = new Hit(x0, y0, x1, y1, action);
		hits.add(hit);
		return hit;
	}

	public Hit hit(float x0, float y0, float x1, float y1, Runnable action, boolean sound) {
		Hit hit = new Hit(x0, y0, x1, y1, action, sound);
		hits.add(hit);
		return hit;
	}

	public boolean over(float x0, float y0, float x1, float y1) {
		return mouseX >= x0 && mouseX <= x1 && mouseY >= y0 && mouseY <= y1;
	}

	public float approach(float value, float target, float rate) {
		return value + (target - value) * (1 - (float) Math.exp(-rate * frameDt));
	}

	public float glow(String key, boolean on) {
		float v = approach(glow.getOrDefault(key, on ? 1f : 0f), on ? 1 : 0, 14);
		glow.put(key, v);
		return v;
	}

	public float pressed(String key) {
		if (!key.equals(pressedKey)) {
			return 0;
		}
		float t = (float) ((time - pressedKeyAt) / 0.2);
		return t >= 1 ? 0 : 1.2f * (float) Math.sin(Math.PI * Math.min(1, t * 1.6f)) * (1 - t);
	}

	public void press(String key, Runnable action) {
		pressedKey = key;
		pressedKeyAt = time;
		action.run();
	}

	public void label(String text, float x, float centerY, float size, int argb, FontDescription font) {
		ui().textMiddle(text, x, centerY, size, argb, font);
	}

	public void blitIcon(GuiGraphicsExtractor g, net.minecraft.resources.Identifier id, float x, float y, float size, float alpha,
			Icons.Icon fallback) {
		if (id == null) {
			Ui ui = ui();
			ui.fill(x, y, size, size, 8, Theme.WELL);
			Icons.draw(g, fallback, (x + size / 2) * s, (y + size / 2) * s, 16 * s, fade(Theme.TEXT_FAINT, alpha));
			return;
		}
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(x * s, y * s);
		pose.scale(size * s / 64f, size * s / 64f);
		g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0, 0, 64, 64, 64, 64, 64, 64, fade(Theme.TEXT, alpha));
		pose.popMatrix();
	}

	public int accent() {
		int c = Theme.primary();
		return c == 0 ? ACCENT_FALLBACK : c;
	}

	public static float clamp(float v) {
		return Math.max(0, Math.min(1, v));
	}

	public static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	public static float smooth(float t) {
		t = clamp(t);
		return t * t * (3 - 2 * t);
	}

	public static int mix(int a, int b, float t) {
		t = clamp(t);
		int out = 0;
		for (int shift = 0; shift < 32; shift += 8) {
			int ca = (a >>> shift) & 0xFF;
			int cb = (b >>> shift) & 0xFF;
			out |= Math.round(ca + (cb - ca) * t) << shift;
		}
		return out;
	}

	public static float ease(float t) {
		float u = 1 - clamp(t);
		return 1 - u * u * u;
	}

	public static int fade(int argb, float a) {
		return (Math.round(((argb >>> 24) & 0xFF) * clamp(a)) << 24) | Theme.rgb(argb);
	}

	public static String cap(String s) {
		return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	public static String ellipsize(Ui ui, String text, FontDescription font, float size, float max) {
		if (text == null) {
			return "";
		}
		if (ui.textWidth(text, font, size) <= max) {
			return text;
		}
		String t = text;
		while (t.length() > 1 && ui.textWidth(t + "…", font, size) > max) {
			t = t.substring(0, t.length() - 1);
		}
		return t + "…";
	}
}
