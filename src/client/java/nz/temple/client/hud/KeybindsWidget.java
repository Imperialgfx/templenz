package nz.temple.client.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import nz.temple.client.input.KeyNames;
import nz.temple.client.modules.client.HudModule;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.module.Module;

import java.util.Comparator;
import java.util.List;

final class KeybindsWidget implements HudWidget {
	private static final float EDGE = Theme.HUD_EDGE;

	private final HudContext ctx;
	private final Ui ui;
	private final HudModule settings;
	private final nz.temple.module.ModuleManager modules;
	private float k = 1;

	KeybindsWidget(HudContext ctx) {
		this.ctx = ctx;
		this.ui = ctx.ui;
		this.settings = ctx.settings;
		this.modules = ctx.modules;
	}

	@Override
	public String id() {
		return "keybinds";
	}

	@Override
	public String title() {
		return "Keybinds";
	}

	@Override
	public boolean wanted(HudContext f) {
		return settings.keybinds.get();
	}

	@Override
	public void draw(HudContext f) {
		k = f.k();
		f.leftY(keybinds(f.g(), f.dark(), f.leftY(), f.gw(), f.gh()) + 6 * k);
	}

	private List<Module> boundModules = List.of();
	private long boundAt;

	private float keybinds(GuiGraphicsExtractor g, boolean dark, float top, int gw, int gh) {
		long nowNanos = System.nanoTime();
		if (nowNanos - boundAt > 250_000_000L) {
			boundAt = nowNanos;
			boundModules = modules.all().stream().filter(m -> m.keybind().isBound())
					.sorted(Comparator.comparing(Module::displayName)).limit(14).toList();
		}
		List<Module> bound = boundModules;
		boolean editing = HudOverlay.editing();
		if (bound.isEmpty() && !editing) {
			return top - 6 * k;
		}
		float size = 9.5f * k;
		float keySize = 8.5f * k;
		float rowH = 15 * k;
		float headH = 20 * k;
		float w = 120 * k;
		for (Module m : bound) {
			w = Math.max(w, ui.textWidth(m.displayName(), Fonts.MEDIUM, size) + ui.textWidth(KeyNames.name(m.keybind().get()), Fonts.SEMIBOLD, keySize)
					+ 44 * k);
		}
		float h = headH + Math.max(1, bound.size()) * rowH + 6 * k;
		float[] p = ctx.place("keybinds", EDGE * 0.7f * k, top, w, h, gw, gh);
		float x = p[0];
		float y = p[1];
		if (dark) {
			ctx.panel(x, y, w, h, 7 * k, k);
			ctx.gradientLine(k, g, x + 4 * k, y, w - 8 * k, 1.2f * k, 0.3);
		} else {
			ctx.glassPanel(x, y, w, h, 11 * k);
		}
		long on = bound.stream().filter(Module::isEnabled).count();
		int accent = Theme.OPAQUE | Theme.rgb(Theme.color(0));
		Icons.draw(g, Icons.Icon.KEYBOARD, x + 13 * k, y + headH / 2 + 0.5f * k, 9.5f * k, accent);
		ui.textMiddle("Keybinds", x + 22 * k, y + headH / 2 + 0.5f * k, 9.5f * k, Theme.TEXT, Fonts.SEMIBOLD);
		String count = on + " on";
		ui.textMiddle(count, x + w - 9 * k - ui.textWidth(count, Fonts.MEDIUM, keySize), y + headH / 2 + 0.5f * k, keySize, Theme.TEXT_QUIET,
				Fonts.MEDIUM);
		ui.fill(x + 9 * k, y + headH, w - 18 * k, Math.max(0.6f, 0.6f * k), 0, Theme.WHITE_24);
		float ry = y + headH + 3 * k;
		if (bound.isEmpty()) {
			ui.textMiddle("No modules bound", x + 9 * k, ry + rowH / 2, size, Theme.TEXT_QUIET, Fonts.MEDIUM);
		}
		for (Module m : bound) {
			boolean enabled = m.isEnabled();
			float cy = ry + rowH / 2;
			float dot = 5 * k;
			ui.fill(x + 10 * k, cy - dot / 2, dot, dot, dot / 2, enabled ? accent : Theme.WELL_STRONG);
			ui.textMiddle(m.displayName(), x + 20 * k, cy, size, enabled ? Theme.TEXT : Theme.TEXT_QUIET, Fonts.MEDIUM);
			String key = KeyNames.name(m.keybind().get());
			float kw = Math.max(14 * k, ui.textWidth(key, Fonts.SEMIBOLD, keySize) + 9 * k);
			float kh = 11 * k;
			float kx = x + w - 9 * k - kw;
			ui.fill(kx, cy - kh / 2, kw, kh, 3.5f * k, enabled ? (Theme.BLACK_40 | Theme.rgb(accent)) : Theme.HAIRLINE);
			ui.textMiddle(key, kx + (kw - ui.textWidth(key, Fonts.SEMIBOLD, keySize)) / 2, cy, keySize, Theme.TEXT, Fonts.SEMIBOLD);
			ry += rowH;
		}
		return y + h;
	}
}
