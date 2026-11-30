package nz.temple.client.gui.widget;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.FontDescription;
import nz.temple.client.TempleNzClient;
import nz.temple.client.render.Draw2D;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.GlassRenderer;
import nz.temple.client.render.GoldPanel;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.ui.FieldView;
import nz.temple.ui.FocusOrder;
import nz.temple.ui.LineWrap;
import nz.temple.ui.OcclusionMask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

public final class MenuCanvas {
	public interface Drag {
		void move(double mx, double my);

		default void release() {
		}
	}

	@FunctionalInterface
	public interface Handler {
		Drag press(int button, double mx, double my);
	}

	public static final class Hit {
		private float x;
		private float y;
		private float w;
		private float h;
		private Handler handler;

		public float x() {
			return x;
		}

		public float y() {
			return y;
		}

		public float w() {
			return w;
		}

		public float h() {
			return h;
		}

		public Handler handler() {
			return handler;
		}

		public boolean contains(double mx, double my) {
			return mx >= x && my >= y && mx <= x + w && my <= y + h;
		}
	}

	public static final int SLOT_HOVER = 0;
	public static final int SLOT_PICKED = 1;
	public static final int SLOT_BUTTON = 2;
	public static final int SLOT_SWITCH = 3;
	public static final int SLOT_ROW = 4;
	private static final int SLOTS = 5;

	private final Ui ui;
	private final TooltipLayer tooltip = new TooltipLayer();
	private final OcclusionMask occlusion = new OcclusionMask();
	private final List<Hit> hits = new ArrayList<>();
	private final List<Hit> spareHits = new ArrayList<>();
	private final FocusOrder<Object> focus = new FocusOrder<>();
	private final List<float[]> windows = new ArrayList<>();
	private final Map<Object, float[]> hoverEases = new HashMap<>();
	private GuiGraphicsExtractor g;
	private float k = 1;
	private double time;
	private double mouseX;
	private double mouseY;
	private float designW;
	private float designH;
	private float[] clip;

	public MenuCanvas(Ui ui) {
		this.ui = ui;
	}

	public void begin(GuiGraphicsExtractor graphics, float scale, double now, double pointerX, double pointerY, float dw, float dh) {
		g = graphics;
		k = scale;
		time = now;
		mouseX = pointerX;
		mouseY = pointerY;
		designW = dw;
		designH = dh;
		clearHits();
		windows.clear();
		focus.begin();
		tooltip.beginFrame();
	}

	public Ui ui() {
		return ui;
	}

	public FocusOrder<Object> focus() {
		return focus;
	}

	public GuiGraphicsExtractor graphics() {
		return g;
	}

	public float k() {
		return k;
	}

	public double time() {
		return time;
	}

	public double mouseX() {
		return mouseX;
	}

	public double mouseY() {
		return mouseY;
	}

	public float designW() {
		return designW;
	}

	public float designH() {
		return designH;
	}

	public OcclusionMask occlusion() {
		return occlusion;
	}

	public TooltipLayer tooltip() {
		return tooltip;
	}

	public List<float[]> windows() {
		return windows;
	}

	public List<Hit> hits() {
		return hits;
	}

	public void clearHits() {
		for (Hit hit : hits) {
			hit.handler = null;
		}
		spareHits.addAll(hits);
		hits.clear();
	}

	public void window(float x, float y, float w, float h) {
		windows.add(new float[] {ui.mapX(x), ui.mapY(y), ui.mapX(x + w), ui.mapY(y + h)});
	}

	public void hit(float x, float y, float w, float h, Handler handler) {
		if (clip != null) {
			float x0 = Math.max(x, clip[0]);
			float y0 = Math.max(y, clip[1]);
			float x1 = Math.min(x + w, clip[2]);
			float y1 = Math.min(y + h, clip[3]);
			if (x1 <= x0 || y1 <= y0) {
				return;
			}
			addHit(x0, y0, x1 - x0, y1 - y0, handler);
		} else {
			addHit(x, y, w, h, handler);
		}
	}

	private void addHit(float x, float y, float w, float h, Handler handler) {
		Hit hit = spareHits.isEmpty() ? new Hit() : spareHits.remove(spareHits.size() - 1);
		hit.x = x;
		hit.y = y;
		hit.w = w;
		hit.h = h;
		hit.handler = handler;
		hits.add(hit);
	}

	public void blockAll() {
		hit(-10000, -10000, 20000, 20000, (button, mx, my) -> null);
	}

	public Hit hitAt(double mx, double my) {
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit hit = hits.get(i);
			if (hit.contains(mx, my)) {
				return hit;
			}
		}
		return null;
	}

	public boolean hovered(float x, float y, float w, float h) {
		if (clip != null && (mouseX < clip[0] || mouseY < clip[1] || mouseX > clip[2] || mouseY > clip[3])) {
			return false;
		}
		return mouseX >= x && mouseY >= y && mouseX <= x + w && mouseY <= y + h;
	}

	public void hover(Object key, String title, String text) {
		tooltip.hover(key, title, text);
	}

	public float hoverEase(Object key, boolean over) {
		return ease(key, SLOT_HOVER, over, 14, false);
	}

	public float ease(Object key, boolean target, float rate, boolean startAtTarget) {
		return ease(key, SLOT_HOVER, target, rate, startAtTarget);
	}

	public float ease(Object key, int slot, boolean target, float rate, boolean startAtTarget) {
		float[] state = hoverEases.get(key);
		if (state == null) {
			state = new float[SLOTS * 2];
			java.util.Arrays.fill(state, -1);
			hoverEases.put(key, state);
		}
		int i = slot * 2;
		if (state[i] < 0) {
			state[i] = startAtTarget && target ? 1 : 0;
			state[i + 1] = (float) time;
		}
		float dt = (float) Math.min(0.1, time - state[i + 1]);
		state[i + 1] = (float) time;
		state[i] += ((target ? 1 : 0) - state[i]) * (1 - (float) Math.exp(-rate * dt));
		return state[i];
	}

	public void clip(float x0, float y0, float x1, float y1) {
		ui.clip(x0, y0, x1, y1);
		clip = new float[] {x0, y0, x1, y1};
	}

	public void unclip() {
		ui.unclip();
		clip = null;
	}

	public int fade(int argb) {
		return (Math.round(((argb >>> 24) & 0xFF) * ui.alpha()) << 24) | Theme.rgb(argb);
	}

	public void drawVisible(float x0, float y0, float x1, float y1, Runnable draw) {
		if (!occlusion.cuts(x0, y0, x1, y1)) {
			draw.run();
			return;
		}
		for (float[] p : occlusion.visiblePieces(x0, y0, x1, y1)) {
			if (OcclusionMask.sliver(p)) {
				continue;
			}
			ui.clip(p[0], p[1], p[2], p[3], true);
			draw.run();
			ui.unclip();
		}
	}

	public void rect(float x, float y, float w, float h, int argb) {
		if (w <= 0 || h <= 0) {
			return;
		}
		int c = fade(argb);
		if (!occlusion.cuts(x, y, x + w, y + h)) {
			Draw2D.rect(g, ui.mapX(x), ui.mapY(y), ui.mapX(x + w), ui.mapY(y + h), c);
			return;
		}
		for (float[] p : occlusion.visiblePieces(x, y, x + w, y + h)) {
			Draw2D.rect(g, ui.mapX(p[0]), ui.mapY(p[1]), ui.mapX(p[2]), ui.mapY(p[3]), c);
		}
	}

	public void vgrad(float x, float y, float w, float h, int top, int bottom) {
		drawVisible(x, y, x + w, y + h, () -> g.fillGradient(Math.round(ui.mapX(x)), Math.round(ui.mapY(y)),
				Math.round(ui.mapX(x + w)), Math.round(ui.mapY(y + h)), fade(top), fade(bottom)));
	}

	public void outline(float x, float y, float w, float h, int argb) {
		float t = 1f / k;
		rect(x, y, w, t, argb);
		rect(x, y + h - t, w, t, argb);
		rect(x, y, t, h, argb);
		rect(x + w - t, y, t, h, argb);
	}

	public void softPanel(float x, float y, float w, float h, int argb) {
		softPanel(x, y, w, h, argb, true);
	}

	public void softPanel(float x, float y, float w, float h, int argb, boolean gold) {
		float r = 2.5f;
		rect(x + r, y, w - r * 2, h, argb);
		rect(x, y + r, w, h - r * 2, argb);
		rect(x + r / 2, y + r / 2, w - r, h - r, argb);
		if (!gold) {
			return;
		}
		int warm = Theme.rgb(Theme.GOLD);
		float edge = Math.max(0.6f, 1.2f / k);
		vgrad(x + r / 2, y + r / 2, w - r, h * 0.55f, Theme.BLACK_2E | warm, 0x08000000 | warm);
		rect(x + r, y, w - r * 2, edge, 0xCC000000 | warm);
		rect(x + r, y + h - edge, w - r * 2, edge, Theme.BLACK_59 | warm);
		rect(x, y + r, edge, h - r * 2, Theme.BLACK_73 | warm);
		rect(x + w - edge, y + r, edge, h - r * 2, Theme.BLACK_73 | warm);
	}

	public void goldPanel(float x, float y, float w, float h, float alpha) {
		GuiGraphicsExtractor graphics = ui.graphics();
		if (graphics == null) {
			softPanel(x, y, w, h, 0xF61A140A);
			return;
		}
		GoldPanel.draw(graphics, Math.round(ui.mapX(x)), Math.round(ui.mapY(y)),
				Math.round(ui.mapX(x + w)), Math.round(ui.mapY(y + h)), alpha);
	}

	public void overlayFill(float x, float y, float w, float h, float radius, int argb, float ring) {
		GlassRenderer glass = TempleNzClient.glass();
		if (glass == null || !glass.available() || !glass.hasOverlayRoom(0, 1)) {
			if (ring == 0) {
				softPanel(x, y, w, h, argb, false);
			}
			return;
		}
		glass.overlayRect(ui.mapX(x), ui.mapY(y), w * k, h * k, radius * k, fade(argb), ring, 0);
	}

	public void accentLine(float x, float y, float w, double offset) {
		int segments = 12;
		float t = 1.2f / k;
		for (int i = 0; i < segments; i++) {
			float u0 = (float) i / segments;
			float u1 = (float) (i + 1) / segments;
			hgrad(x + w * u0, y, w / segments, t, accentAt(offset, u0), accentAt(offset, u1));
		}
	}

	private static int accentAt(double offset, float u) {
		float edge = Math.min(1, Math.min(u, 1 - u) / 0.18f);
		return (Math.round(255 * edge) << 24) | Theme.rgb(Theme.color(offset + u * 0.45));
	}

	public void hgrad(float x, float y, float w, float h, int left, int right) {
		if (w <= 0 || h <= 0) {
			return;
		}
		drawVisible(x, y, x + w, y + h, () -> {
			float X = ui.mapX(x);
			float Y = ui.mapY(y);
			float W = ui.mapX(x + w) - X;
			float H = ui.mapY(y + h) - Y;
			var pose = g.pose();
			pose.pushMatrix();
			pose.mul(new org.joml.Matrix3x2f(0, H, -W, 0, X + W, Y));
			g.fillGradient(0, 0, 1, 1, fade(right), fade(left));
			pose.popMatrix();
		});
	}

	public void checkbox(float x, float cy, boolean on, double offset) {
		float s = 9f;
		float y = cy - s / 2;
		if (on) {
			int c = Theme.color(offset);
			ui.fill(x, y, s, s, 3f, Theme.OPAQUE | c);
			ui.fill(x + 2.6f, y + 2.6f, s - 5.2f, s - 5.2f, 1.2f, Theme.TEXT_BRIGHT);
		} else {
			ui.fill(x, y, s, s, 3f, Theme.WELL);
			ui.ring(x, y, s, s, 3f, Math.max(0.6f, 1f / k), Theme.OUTLINE);
		}
	}

	public void toggleSwitch(Object key, float x, float cy, boolean on) {
		float w = 18;
		float h = 10;
		float y = cy - h / 2;
		float t = ease(key, SLOT_SWITCH, on, 14, false);
		int track = Ui.lerpColor(Theme.WELL_ACTIVE, Theme.OPAQUE | Theme.rgb(Theme.GOLD), t);
		ui.fill(x, y, w, h, h / 2, track);
		if (t < 0.98f) {
			ui.ring(x, y, w, h, h / 2, Math.max(0.6f, 1f / k), (Math.round(0x55 * (1 - t)) << 24) | Theme.WHITE_RGB);
		}
		float knob = h - 3;
		float kx = x + 1.5f + (w - 3 - knob) * t;
		ui.shadow(kx, y + 2, knob, knob, knob / 2, 1.5f, Theme.BLACK_40);
		ui.fill(kx, y + 1.5f, knob, knob, knob / 2, Theme.TEXT);
	}

	public void icon(Icons.Icon icon, float cx, float cy, float size, int argb) {
		int c = fade(argb);
		drawVisible(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2,
				() -> Icons.draw(g, icon, ui.mapX(cx), ui.mapY(cy), size * k, c));
	}

	public void triangle(float cx, float cy) {
		icon(Icons.Icon.CHEVRON_DOWN, cx, cy, 8, Theme.TEXT_MUTED);
	}

	public void closeGlyph(Object key, float cx, float cy, boolean hovered) {
		float glow = hoverEase(key, hovered);
		float r = 6.5f;
		ui.fill(cx - r, cy - r, r * 2, r * 2, r, (Math.round(0x14 + 0x38 * glow) << 24) | Theme.WHITE_RGB);
		if (glow > 0.02f) {
			ui.ring(cx - r, cy - r, r * 2, r * 2, r, Math.max(0.6f, 1f / k),
					(Math.round(0x70 * glow) << 24) | Theme.rgb(Theme.GOLD_LIGHT));
		}
		icon(Icons.Icon.CLOSE, cx, cy, 8.5f, Ui.lerpColor(Theme.WHITE_A6, Theme.TEXT, glow));
	}

	public void itemIcon(net.minecraft.world.item.ItemStack stack, float x, float y, float size) {
		if (stack.isEmpty() || g == null) {
			return;
		}
		drawVisible(x, y, x + size, y + size, () -> {
			var pose = g.pose();
			pose.pushMatrix();
			pose.translate(ui.mapX(x), ui.mapY(y));
			float scale = size * k / 16f;
			pose.scale(scale, scale);
			g.item(stack, 0, 0);
			pose.popMatrix();
		});
	}

	public void mobHead(String id, float x, float y, float size) {
		if (g == null) {
			return;
		}
		drawVisible(x, y, x + size, y + size, () -> {
			float px = ui.mapX(x);
			float py = ui.mapY(y);
			float side = size * k;
			nz.temple.client.gui.MobHeads.draw(g, id, px, py, px + side, py + side);
		});
	}

	public void text(String s, float x, float cy, float size, int argb, FontDescription font) {
		if (occlusion.isEmpty()) {
			ui.textMiddle(s, x, cy, size, argb, font);
			return;
		}
		drawVisible(x - 1, cy - size * 0.6f, x + tw(s, font, size) + 1, cy + size * 0.6f,
				() -> ui.textMiddle(s, x, cy, size, argb, font));
	}

	public float tw(String s, FontDescription font, float size) {
		return ui.textWidth(s, font, size);
	}

	private float measureScale() {
		return (ui.mapY(1) - ui.mapY(0)) * (float) net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();
	}

	private static final class Clipped {
		final FontDescription font;
		final float size;
		final float scale;
		final float max;
		final String out;
		final Clipped next;

		Clipped(FontDescription font, float size, float scale, float max, String out, Clipped next) {
			this.font = font;
			this.size = size;
			this.scale = scale;
			this.max = max;
			this.out = out;
			this.next = next;
		}
	}

	private final Map<String, Clipped> clipped = new HashMap<>();

	public String ellipsize(String s, FontDescription font, float size, float max) {
		float scale = measureScale();
		Clipped head = clipped.get(s);
		int length = 0;
		for (Clipped c = head; c != null; c = c.next, length++) {
			if (c.font == font && c.size == size && c.scale == scale && c.max == max) {
				return c.out;
			}
		}
		String out = clip(s, font, size, max);
		if (clipped.size() >= 1024) {
			clipped.clear();
			head = null;
		}
		clipped.put(s, new Clipped(font, size, scale, max, out, length < 8 ? head : null));
		return out;
	}

	private String clip(String s, FontDescription font, float size, float max) {
		if (tw(s, font, size) <= max) {
			return s;
		}
		if (s.length() <= 1) {
			return s + "…";
		}
		int lo = 1;
		int hi = s.length() - 1;
		while (lo < hi) {
			int mid = (lo + hi + 1) >>> 1;
			if (tw(s.substring(0, mid) + "…", font, size) <= max) {
				lo = mid;
			} else {
				hi = mid - 1;
			}
		}
		return s.substring(0, lo) + "…";
	}

	private static final class Wrapped {
		final float size;
		final float scale;
		final float maxW;
		final List<String> lines;
		final Wrapped next;

		Wrapped(float size, float scale, float maxW, List<String> lines, Wrapped next) {
			this.size = size;
			this.scale = scale;
			this.maxW = maxW;
			this.lines = lines;
			this.next = next;
		}
	}

	private final Map<String, Wrapped> wrapped = new HashMap<>();

	public List<String> wrap(String text, float maxW, float size) {
		float scale = measureScale();
		Wrapped head = wrapped.get(text);
		int length = 0;
		for (Wrapped w = head; w != null; w = w.next, length++) {
			if (w.size == size && w.scale == scale && w.maxW == maxW) {
				return w.lines;
			}
		}
		List<String> lines = List.copyOf(LineWrap.prose(text, s -> tw(s, Fonts.MEDIUM, size), maxW));
		if (wrapped.size() >= 512) {
			wrapped.clear();
			head = null;
		}
		wrapped.put(text, new Wrapped(size, scale, maxW, lines, length < 8 ? head : null));
		return lines;
	}

	public void button(float x, float y, float w, String label, Runnable action) {
		ui.fill(x, y, w, 13, 6.5f, hovered(x, y, w, 13) ? Theme.WELL_ACTIVE : Theme.HAIRLINE);
		text(label, x + (w - tw(label, Fonts.SEMIBOLD, 7.5f)) / 2, y + 6.5f, 7.5f, Theme.TEXT, Fonts.SEMIBOLD);
		hit(x, y, w, 13, (button, mx, my) -> {
			action.run();
			return null;
		});
	}

	public void confirmButton(float x, float y, float w, String label, int tint, Runnable action) {
		confirmButton(label, x, y, w, label, tint, action);
	}

	public void confirmButton(Object key, float x, float y, float w, String label, int tint, Runnable action) {
		boolean over = hovered(x, y, w, Theme.MENU_BUTTON_H);
		float glow = ease(key, SLOT_BUTTON, over, 14, false);
		int alpha = Math.min(255, ((tint >>> 24) & 0xFF) + Math.round(0x50 * glow));
		overlayFill(x, y, w, Theme.MENU_BUTTON_H, 7.5f, (alpha << 24) | Theme.rgb(tint), 0);
		overlayFill(x, y, w, Theme.MENU_BUTTON_H, 7.5f, (Math.round(0x18 + 0x40 * glow) << 24) | Theme.WHITE_RGB, 1);
		text(label, x + (w - tw(label, Fonts.SEMIBOLD, 9)) / 2, y + 8, 9, Theme.TEXT, Fonts.SEMIBOLD);
		hit(x, y, w, Theme.MENU_BUTTON_H, (button, mx, my) -> {
			action.run();
			return null;
		});
	}

	public void field(float x, float y, float w, float h, TextInput input, String placeholder, boolean focused, float ease, Runnable onClick) {
		overlayFill(x, y, w, h, 7, Theme.BLACK_73, 0);
		if (focused) {
			float pulse = (float) (0.5 + 0.5 * Math.sin(time * 3));
			overlayFill(x, y, w, h, 7, (Math.round(0x50 + 0x40 * pulse) << 24) | Theme.rgb(Theme.GOLD), 1);
		}
		if (input.multiline()) {
			editLines(x + 8, y + 9, w - 16, Math.max(1, (int) ((h - 6) / 11)), input, placeholder, focused, ease);
		} else {
			editLine(x + 8, y + h / 2, w - 18, input, placeholder, focused, ease);
		}
		hit(x, y, w, h, (button, mx, my) -> {
			input.place(mx, my);
			if (onClick != null) {
				onClick.run();
			}
			return null;
		});
	}

	public void editLine(float left, float cy, float maxW, TextInput input, String placeholder, boolean caret, float ease) {
		String value = input.text();
		ToDoubleFunction<String> measure = s -> tw(s, Fonts.MEDIUM, 8.5f);
		FieldView.Window window = input.view().follow(value, input.caret(), measure, maxW);
		input.drewLine(left, window, measure);
		if (value.isEmpty()) {
			text(placeholder, left, cy, 8.5f, (Math.round(0x70 * ease) << 24) | Theme.WHITE_RGB, Fonts.MEDIUM);
		}
		text(window.text(), left, cy, 8.5f, (Math.round(0xF0 * ease) << 24) | Theme.WHITE_RGB, Fonts.MEDIUM);
		if (caret && (time % 1.0) < 0.55) {
			rect(left + tw(window.text().substring(0, window.caret()), Fonts.MEDIUM, 8.5f) + (value.isEmpty() ? -1 : 1), cy - 4.5f,
					1f / k * 1.2f, 9, Theme.TEXT_SOFT);
		}
	}

	public void editLines(float left, float ly, float maxW, int maxLines, TextInput input, String placeholder, boolean caret, float ease) {
		String value = input.text();
		ToDoubleFunction<String> measure = s -> tw(s, Fonts.MEDIUM, 8.5f);
		List<LineWrap.Line> lines = LineWrap.editable(value, measure, maxW);
		int caretLine = LineWrap.lineOf(lines, input.caret());
		int first = input.view().firstLine(lines.size(), maxLines, caretLine);
		input.drewLines(left, ly, 11, lines, first, measure);
		if (value.isEmpty()) {
			text(placeholder, left, ly, 8.5f, (Math.round(0x70 * ease) << 24) | Theme.WHITE_RGB, Fonts.MEDIUM);
		}
		for (int i = first; i < Math.min(lines.size(), first + maxLines); i++) {
			text(lines.get(i).text(), left, ly + (i - first) * 11, 8.5f, (Math.round(0xF0 * ease) << 24) | Theme.WHITE_RGB, Fonts.MEDIUM);
		}
		if (caret && (time % 1.0) < 0.55) {
			LineWrap.Line line = lines.get(caretLine);
			String before = line.text().substring(0, Math.max(0, Math.min(line.text().length(), input.caret() - line.start())));
			rect(left + tw(before, Fonts.MEDIUM, 8.5f) + (value.isEmpty() ? -1 : 1), ly + (caretLine - first) * 11 - 4.5f,
					1f / k * 1.2f, 9, Theme.TEXT_SOFT);
		}
	}

	public void scrim(float ease, int maxAlpha) {
		rect(0, 0, designW, designH, Math.round(maxAlpha * ease) << 24);
		blockAll();
	}
}
