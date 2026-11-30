package nz.temple.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import nz.temple.client.modules.client.HudModule;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

import java.util.ArrayList;
import java.util.List;

final class InfoWidget implements HudWidget {
	private static final float EDGE = Theme.HUD_EDGE;

	private final HudContext ctx;
	private final Ui ui;
	private final HudModule settings;
	private float k = 1;

	InfoWidget(HudContext ctx) {
		this.ctx = ctx;
		this.ui = ctx.ui;
		this.settings = ctx.settings;
	}

	@Override
	public String id() {
		return "info";
	}

	@Override
	public String title() {
		return "Info";
	}

	@Override
	public void draw(HudContext f) {
		k = f.k();
		infoStack(f.g(), f.mc(), f.dark(), f.gw(), f.gh());
	}

	private void infoStack(GuiGraphicsExtractor g, Minecraft mc, boolean dark, int gw, int gh) {
		List<String> lines = new ArrayList<>();
		if (settings.coordinates.get()) {
			int x = (int) Math.floor(mc.player.getX());
			int y = (int) Math.floor(mc.player.getY());
			int z = (int) Math.floor(mc.player.getZ());
			boolean nether = mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.NETHER;
			lines.add(nether ? nz.temple.client.modules.client.StreamerMode.xyz(x, y, z) + "   Overworld "
					+ nz.temple.client.modules.client.StreamerMode.xz(x * 8, z * 8)
					: nz.temple.client.modules.client.StreamerMode.xyz(x, y, z) + "   Nether "
					+ nz.temple.client.modules.client.StreamerMode.xz(x / 8, z / 8));
		}
		if (settings.speed.get()) {
			double dx = mc.player.getX() - mc.player.xo;
			double dz = mc.player.getZ() - mc.player.zo;
			lines.add(HudFormat.of("%.1f b/s", Math.sqrt(dx * dx + dz * dz) * 20));
		}
		if (settings.fps.get() && !settings.watermark.get()) {
			lines.add(mc.getFps() + " fps");
		}
		if (lines.isEmpty()) {
			return;
		}
		float size = dark ? 9.5f * k : 10.5f * k;
		float rowH = dark ? 13 * k : 20 * k;
		float w = 0;
		for (String line : lines) {
			w = Math.max(w, ui.textWidth(line, dark ? Fonts.MEDIUM : Fonts.SEMIBOLD, size) + (dark ? 14 : 16) * k);
		}
		float h = lines.size() * rowH + (dark ? 6 * k : 0);
		float[] p = ctx.place("info", EDGE * 0.7f * k, gh - h - EDGE * 0.7f * k, w, h, gw, gh);
		if (dark) {
			ctx.panel(p[0], p[1], w, h, 5 * k, k);
			float ry = p[1] + 3 * k;
			for (String line : lines) {
				ui.textMiddle(line, p[0] + 7 * k, ry + rowH / 2, size, Theme.TEXT_LIGHT, Fonts.MEDIUM);
				ry += rowH;
			}
		} else {
			float ry = p[1];
			for (String line : lines) {
				float lw = ui.textWidth(line, Fonts.SEMIBOLD, size) + 16 * k;
				ctx.glassPanel(p[0], ry, lw, 17 * k, 8.5f * k);
				ui.textMiddle(line, p[0] + 8 * k, ry + 8.5f * k, size, Theme.TEXT, Fonts.SEMIBOLD);
				ry += rowH;
			}
		}
	}
}
