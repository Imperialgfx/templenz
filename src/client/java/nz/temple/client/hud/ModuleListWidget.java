package nz.temple.client.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import nz.temple.anim.Spring;
import nz.temple.client.modules.client.HudModule;
import nz.temple.client.render.Draw2D;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.module.Module;
import nz.temple.module.ModuleManager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static nz.temple.client.hud.HudParts.fade;

final class ModuleListWidget implements HudWidget {
	private static final float EDGE = Theme.HUD_EDGE;
	private static final float CHIP_H = Theme.HUD_CHIP_H;
	private static final float CHIP_GAP = Theme.HUD_CHIP_GAP;
	private static final int PANEL = Theme.HUD_PANEL;

	private static final class Chip {
		final Spring appear = new Spring(0, 260, 16);
		final Spring y = new Spring(0, 260, 26);
		boolean placed;
		boolean listed;
	}

	private final HudContext ctx;
	private final Ui ui;
	private final HudModule settings;
	private final ModuleManager modules;
	private final Map<Module, Chip> chips = new LinkedHashMap<>();
	private List<Module> listed = List.of();
	private float rowStep;
	private List<Module> listedSource;
	private long listedAt;
	private final Comparator<Module> widestFirst = Comparator.comparingDouble(m -> -labelWidth(m, 10.5f));
	private float k = 1;

	ModuleListWidget(HudContext ctx) {
		this.ctx = ctx;
		this.ui = ctx.ui;
		this.settings = ctx.settings;
		this.modules = ctx.modules;
	}

	@Override
	public String id() {
		return "modules";
	}

	@Override
	public String title() {
		return "Module list";
	}

	@Override
	public void update(HudContext f) {
		k = f.k();
		listed = wantedModules(System.nanoTime());
		rowStep = f.sidebar() ? 12.5f * k : f.dark() ? 20 * k : (CHIP_H + CHIP_GAP) * k;
		float y = 0;
		for (Module m : listed) {
			Chip c = chips.computeIfAbsent(m, key -> new Chip());
			c.listed = true;
			c.appear.target = 1;
			if (!c.placed) {
				c.y.snap(y);
				c.placed = true;
			} else {
				c.y.target = y;
			}
			y += rowStep;
		}
		for (Chip c : chips.values()) {
			if (!c.listed) {
				c.appear.target = 0;
			}
			c.listed = false;
		}
	}

	private List<Module> wantedModules(long nowNanos) {
		if (!settings.moduleList.get()) {
			listedSource = null;
			return List.of();
		}
		List<Module> source = modules.moduleList();
		if (source != listedSource || settings.moduleInfo.get() && nowNanos - listedAt > 250_000_000L) {
			listedSource = source;
			listedAt = nowNanos;
			List<Module> sorted = new ArrayList<>(source);
			sorted.sort(widestFirst);
			listed = sorted;
		}
		return listed;
	}

	@Override
	public void springs(List<Spring> out) {
		for (Chip c : chips.values()) {
			out.add(c.appear);
			out.add(c.y);
		}
	}

	@Override
	public void settled() {
		chips.entrySet().removeIf(e -> e.getValue().appear.target == 0 && e.getValue().appear.x < 0.02);
	}

	@Override
	public boolean wanted(HudContext f) {
		return settings.moduleList.get() || !chips.isEmpty();
	}

	@Override
	public boolean needsPlayer() {
		return false;
	}

	@Override
	public void draw(HudContext f) {
		k = f.k();
		if (f.dark()) {
			darkModuleList(f.g(), f.gw(), f.gh(), listed.size() * rowStep, f.sidebar());
		} else {
			glassModuleList(f.gw(), f.gh(), listed.size() * rowStep);
		}
	}

	private void darkModuleList(GuiGraphicsExtractor g, int gw, int gh, float totalH, boolean sidebar) {
		float size = 10 * k;
		float maxW = 40 * k;
		for (Module m : chips.keySet()) {
			maxW = Math.max(maxW, labelWidth(m, size) + (sidebar ? 12 : 18) * k);
		}
		float[] p = ctx.place("modules", gw - EDGE * 0.5f * k - maxW, EDGE * 0.5f * k, maxW, Math.max(totalH, 12 * k), gw, gh);
		boolean right = p[0] + maxW / 2 > gw / 2f;
		int index = 0;
		for (Map.Entry<Module, Chip> e : chips.entrySet()) {
			Chip c = e.getValue();
			float a = Math.max(0, Math.min(1, c.appear.xf()));
			Module m = e.getKey();
			float w = labelWidth(m, size) + (sidebar ? 12 : 18) * k;
			float rowY = p[1] + c.y.xf();
			float slide = (1 - a) * (w + 12 * k);
			float x = right ? p[0] + maxW - w + slide : p[0] - slide;
			int alpha = Math.round(a * 255);
			int accent = Theme.color(index * 0.07);
			if (sidebar) {
				float h = 12.5f * k;
				Draw2D.rect(g, x, rowY, x + w, rowY + h, fade(0xB80B0D12, a));
				float barX = right ? x + w - 1.5f * k : x;
				Draw2D.rect(g, barX, rowY, barX + 1.5f * k, rowY + h, (alpha << 24) | Theme.rgb(accent));
				float glowX = right ? x + w - 7 * k : x + 1.5f * k;
				Draw2D.rect(g, glowX, rowY, glowX + 5.5f * k, rowY + h, (Math.round(a * 34) << 24) | Theme.rgb(accent));
				int textColor = Ui.lerpColor(Theme.TEXT, Theme.OPAQUE | accent, 0.4f);
				label(m, x + (right ? 5 : 7) * k, rowY + h / 2, size, fade(textColor, a));
			} else {
				float h = 16 * k;
				ui.alpha(a);
				ui.fill(x, rowY, w, h, 5 * k, PANEL);
				ui.alpha(1);
				Draw2D.rect(g, x + 5 * k, rowY + h - 1.5f * k, x + w - 5 * k, rowY + h - 0.5f * k, (alpha << 24) | Theme.rgb(accent));
				label(m, x + 9 * k, rowY + h / 2, size, fade(Theme.TEXT, a));
			}
			index++;
		}
	}

	private String info(Module m) {
		if (!settings.moduleInfo.get()) {
			return null;
		}
		String info = m.info();
		return info == null || info.isBlank() ? null : info;
	}

	private float labelWidth(Module m, float size) {
		float w = ui.textWidth(m.displayName(), Fonts.SEMIBOLD, size);
		String info = info(m);
		return info == null ? w : w + size * 0.4f + ui.textWidth(info, Fonts.MEDIUM, size);
	}

	private void label(Module m, float x, float cy, float size, int color) {
		String name = m.displayName();
		ui.textMiddle(name, x, cy, size, color, Fonts.SEMIBOLD);
		String info = info(m);
		if (info != null) {
			int dim = (Math.round((color >>> 24) * 0.7f) << 24) | 0xB4BAC4;
			ui.textMiddle(info, x + ui.textWidth(name, Fonts.SEMIBOLD, size) + size * 0.4f, cy, size, dim, Fonts.MEDIUM);
		}
	}

	private void glassModuleList(int gw, int gh, float totalH) {
		float maxW = 44;
		for (Module m : chips.keySet()) {
			maxW = Math.max(maxW, labelWidth(m, 10.5f) + 18);
		}
		float[] p = ctx.place("modules", gw - EDGE * k - maxW * k, EDGE * k, maxW * k, Math.max(totalH, CHIP_H * k), gw, gh);
		float right = p[0] + maxW * k;
		int index = 0;
		for (Map.Entry<Module, Chip> e : chips.entrySet()) {
			Module m = e.getKey();
			Chip c = e.getValue();
			float a = c.appear.xf();
			float w = labelWidth(m, 10.5f) + 18;
			float sx = (0.6f + 0.4f * a) * k;
			float sy = (0.4f + 0.6f * a) * k;
			ui.transform(right - w * sx + (1 - a) * 18 * k, p[1] + c.y.xf() + CHIP_H * k / 2 * (1 - sy / k), sx, sy);
			ui.alpha(Math.max(0, Math.min(1, a)));
			ui.glass(0, 0, w, CHIP_H, CHIP_H / 2);
			ui.fill(0, 0, w, CHIP_H, CHIP_H / 2, ctx.smoke());
			label(m, (w - labelWidth(m, 10.5f)) / 2, CHIP_H / 2, 10.5f, Theme.TEXT);
			index++;
		}
		ui.resetTransform();
		ui.alpha(1);
	}
}
