package nz.temple.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import nz.temple.client.modules.client.HudModule;
import nz.temple.client.render.Draw2D;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.LogoMark;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

import java.time.LocalTime;
import java.util.Locale;

final class WatermarkWidget implements HudWidget {
	private static final float EDGE = Theme.HUD_EDGE;

	private final HudContext ctx;
	private final Ui ui;
	private final HudModule settings;
	private float k = 1;

	WatermarkWidget(HudContext ctx) {
		this.ctx = ctx;
		this.ui = ctx.ui;
		this.settings = ctx.settings;
	}

	@Override
	public String id() {
		return "watermark";
	}

	@Override
	public String title() {
		return "Watermark";
	}

	@Override
	public boolean wanted(HudContext f) {
		return settings.watermark.get();
	}

	@Override
	public void draw(HudContext f) {
		k = f.k();
		f.leftY(watermark(f.g(), f.mc(), f.dark(), f.gw(), f.gh()) + 6 * k);
	}

	private String[] watermarkInfo;
	private long watermarkAt;

	private float watermark(GuiGraphicsExtractor g, Minecraft mc, boolean dark, int gw, int gh) {
		long nowNanos = System.nanoTime();
		if (watermarkInfo == null || nowNanos - watermarkAt > 250_000_000L) {
			watermarkAt = nowNanos;
			int ping0 = 0;
			if (mc.getConnection() != null) {
				PlayerInfo pi = mc.getConnection().getPlayerInfo(mc.player.getUUID());
				if (pi != null) {
					ping0 = pi.getLatency();
				}
			}
			LocalTime now0 = LocalTime.now();
			watermarkInfo = java.util.stream.Stream.of(
					nz.temple.client.modules.client.StreamerMode.myName(mc.player.getName().getString()),
					settings.fps.get() ? mc.getFps() + " fps" : null,
					ping0 + " ms",
					String.format(Locale.ROOT, "%02d:%02d", now0.getHour(), now0.getMinute())
			).filter(java.util.Objects::nonNull).toArray(String[]::new);
		}
		String[] info = watermarkInfo;
		if (!dark) {
			float sz = 10f * k;
			float h = 18 * k;
			String brand = "Temple";
			String suffix = ".nz";
			float w = (10 + 13) * k + ui.textWidth(brand, Fonts.SEMIBOLD, sz) + ui.textWidth(suffix, Fonts.SEMIBOLD, sz);
			for (String part : info) {
				w += 12 * k + ui.textWidth(part, Fonts.MEDIUM, sz);
			}
			w += 8 * k;
			float[] p = ctx.place("watermark", EDGE * k, EDGE * k, w, h, gw, gh);
			ctx.glassPanel(p[0], p[1], w, h, h / 2);
			float cx = p[0] + 9 * k;
			float cy = p[1] + h / 2;
			float markSize = 11 * k;
			LogoMark.draw(g, ui.mapX(cx - 0.5f * k), ui.mapY(cy - markSize / 2), ui.mapY(markSize) - ui.mapY(0), Theme.GOLD);
			cx += 13 * k;
			ui.textMiddle(brand, cx, cy, sz, Theme.TEXT, Fonts.SEMIBOLD);
			cx += ui.textWidth(brand, Fonts.SEMIBOLD, sz);
			ui.textMiddle(suffix, cx, cy, sz, Theme.GOLD, Fonts.SEMIBOLD);
			cx += ui.textWidth(suffix, Fonts.SEMIBOLD, sz);
			for (String part : info) {
				cx += 6 * k;
				ui.fill(cx, cy - 5 * k, Math.max(0.6f, 0.9f * k), 10 * k, 0.45f * k, 0x2BFFFFFF);
				cx += 6 * k;
				ui.textMiddle(part, cx, cy, sz, Theme.WHITE_DD, Fonts.MEDIUM);
				cx += ui.textWidth(part, Fonts.MEDIUM, sz);
			}
			return p[1] + h;
		}
		float size = 10 * k;
		float h = 19 * k;
		String[] parts = info;
		String brand = "Temple";
		String suffix = ".nz";
		float brandW = ui.textWidth(brand, Fonts.SEMIBOLD, size) + ui.textWidth(suffix, Fonts.SEMIBOLD, size);
		float w = 9 * k + 10 * k + 6 * k + brandW;
		for (String part : parts) {
			w += 13 * k + ui.textWidth(part, Fonts.MEDIUM, size);
		}
		w += 9 * k;
		float[] p = ctx.place("watermark", EDGE * 0.7f * k, EDGE * 0.7f * k, w, h, gw, gh);
		float x = p[0];
		float y = p[1];
		ctx.panel(x, y, w, h, 5 * k, k);
		ctx.gradientLine(k, g, x + 4 * k, y, w - 8 * k, 1.2f * k, 0);
		float cx = x + 9 * k;
		ui.fill(cx, y + h / 2 - 5 * k, 10 * k, 10 * k, 3 * k, Theme.color(0));
		ui.textMiddle("T", cx + 2.3f * k, y + h / 2, 8.5f * k, Theme.INK, Fonts.SEMIBOLD);
		cx += 16 * k;
		ui.textMiddle(brand, cx, y + h / 2, size, Theme.TEXT, Fonts.SEMIBOLD);
		cx += ui.textWidth(brand, Fonts.SEMIBOLD, size);
		ui.textMiddle(suffix, cx, y + h / 2, size, Theme.color(0.2), Fonts.SEMIBOLD);
		cx += ui.textWidth(suffix, Fonts.SEMIBOLD, size);
		for (String part : parts) {
			cx += 6 * k;
			Draw2D.rect(g, cx, y + 5 * k, cx + Math.max(1, k * 0.8f), y + h - 5 * k, Theme.WELL_ACTIVE);
			cx += 7 * k;
			ui.textMiddle(part, cx, y + h / 2, size, Theme.WHITE_DD, Fonts.MEDIUM);
			cx += ui.textWidth(part, Fonts.MEDIUM, size);
		}
		return y + h;
	}
}
