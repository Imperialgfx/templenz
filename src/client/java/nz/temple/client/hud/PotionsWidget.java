package nz.temple.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.effect.MobEffectInstance;
import nz.temple.client.modules.client.HudModule;
import nz.temple.client.render.Draw2D;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

final class PotionsWidget implements HudWidget {
	private static final float EDGE = Theme.HUD_EDGE;

	private final HudContext ctx;
	private final Ui ui;
	private final HudModule settings;
	private float k = 1;

	PotionsWidget(HudContext ctx) {
		this.ctx = ctx;
		this.ui = ctx.ui;
		this.settings = ctx.settings;
	}

	@Override
	public String id() {
		return "potions";
	}

	@Override
	public String title() {
		return "Effects";
	}

	@Override
	public boolean wanted(HudContext f) {
		return settings.potions.get();
	}

	@Override
	public void draw(HudContext f) {
		k = f.k();
		potions(f.g(), f.mc(), f.dark(), f.leftY(), f.gw(), f.gh());
	}

	private static final class PotionRow {
		String name;
		String left;
		int color;
		boolean ending;
	}

	private final List<PotionRow> rows = new ArrayList<>();
	private long rowsAt = System.nanoTime() - 1_000_000_000L;

	private void potions(GuiGraphicsExtractor g, Minecraft mc, boolean dark, float top, int gw, int gh) {
		long nowNanos = System.nanoTime();
		if (nowNanos - rowsAt > 250_000_000L) {
			rowsAt = nowNanos;
			List<MobEffectInstance> effects = new ArrayList<>(mc.player.getActiveEffects());
			effects.sort(Comparator.comparingInt(MobEffectInstance::getDuration).reversed());
			while (rows.size() > effects.size()) {
				rows.remove(rows.size() - 1);
			}
			while (rows.size() < effects.size()) {
				rows.add(new PotionRow());
			}
			for (int i = 0; i < effects.size(); i++) {
				MobEffectInstance e = effects.get(i);
				PotionRow row = rows.get(i);
				row.name = e.getEffect().value().getDisplayName().getString() + (e.getAmplifier() > 0 ? " " + HudParts.roman(e.getAmplifier() + 1) : "");
				if (e.isInfiniteDuration()) {
					row.left = "∞";
				} else {
					int seconds = e.getDuration() / 20;
					row.left = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
				}
				row.color = Theme.OPAQUE | e.getEffect().value().getColor();
				row.ending = !e.isInfiniteDuration() && e.getDuration() < 200;
			}
		}
		if (rows.isEmpty()) {
			return;
		}
		float size = 9.5f * k;
		float rowH = 13 * k;
		float w = 100 * k;
		for (PotionRow row : rows) {
			w = Math.max(w, ui.textWidth(row.name, Fonts.MEDIUM, size) + ui.textWidth(row.left, Fonts.SEMIBOLD, size) + 30 * k);
		}
		float h = rows.size() * rowH + 8 * k;
		float[] p = ctx.place("potions", EDGE * 0.7f * k, top, w, h, gw, gh);
		if (dark) {
			ctx.panel(p[0], p[1], w, h, 5 * k, k);
		} else {
			ctx.glassPanel(p[0], p[1], w, h, 10 * k);
		}
		float ry = p[1] + 4 * k;
		for (PotionRow row : rows) {
			float cy = ry + rowH / 2;
			Draw2D.rect(g, p[0] + 7 * k, cy - 3 * k, p[0] + 9 * k, cy + 3 * k, row.color);
			ui.textMiddle(row.name, p[0] + 14 * k, cy, size, Theme.WHITE_F0, Fonts.MEDIUM);
			ui.textMiddle(row.left, p[0] + w - 7 * k - ui.textWidth(row.left, Fonts.SEMIBOLD, size), cy, size,
					row.ending ? Theme.RED_WARM : Theme.WHITE_B0, Fonts.SEMIBOLD);
			ry += rowH;
		}
	}
}
