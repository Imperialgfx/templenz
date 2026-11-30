package nz.temple.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import nz.temple.client.render.Draw2D;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

final class RegionWidget implements HudWidget {
	private static final float EDGE = Theme.HUD_EDGE;

	private final HudContext ctx;
	private final Ui ui;
	private final nz.temple.module.ModuleManager modules;
	private float k = 1;

	RegionWidget(HudContext ctx) {
		this.ctx = ctx;
		this.ui = ctx.ui;
		this.modules = ctx.modules;
	}

	@Override
	public String id() {
		return "region";
	}

	@Override
	public String title() {
		return "Donut Region";
	}

	@Override
	public void draw(HudContext f) {
		k = f.k();
		regionWidget(f.g(), f.dark(), f.gw(), f.gh());
	}

	private static int regionColor(String region) {
		return switch (region) {
			case "NA East" -> 0x4C8DFF;
			case "NA West" -> 0x3FBF7F;
			case "EU Central" -> 0xE9B949;
			case "EU West" -> 0xF08A3C;
			case "Asia" -> 0xE5534B;
			case "Oceania" -> 0x9B6BDF;
			default -> 0x8E8E93;
		};
	}

	private void regionWidget(GuiGraphicsExtractor g, boolean dark, int gw, int gh) {
		var region = modules.get(nz.temple.client.modules.player.DonutRegion.class);
		if (region == null || !region.isEnabled()) {
			return;
		}
		int cell = region.cell();
		String where = cell == 0 ? "Off the map" : region.region() + "  ·  " + nz.temple.util.DonutRegions.server(cell);
		String rtp = region.rtpActive() ? "RTP to Goliath " + region.targetGoliath()
				+ "  ·  try " + Math.max(1, region.attempts()) : null;
		float pad = 7 * k;
		float title = 9 * k;
		float small = 7.5f * k;
		if (!region.showMap()) {
			float w = 20 * k + ui.textWidth(where, Fonts.SEMIBOLD, title);
			if (rtp != null) {
				w = Math.max(w, 20 * k + ui.textWidth(rtp, Fonts.MEDIUM, small));
			}
			float h = (rtp != null ? 27 : 17) * k;
			float[] p = ctx.place("region", gw / 2f - w / 2, EDGE * k, w, h, gw, gh);
			if (dark) {
				ctx.panel(p[0], p[1], w, h, 6 * k, k);
			} else {
				ui.glass(p[0], p[1], w, h, 8.5f * k);
			}
			ui.fill(p[0] + 7 * k, p[1] + 8.5f * k - 2.5f * k, 5 * k, 5 * k, 2.5f * k, Theme.OPAQUE | regionColor(region.region()));
			ui.textMiddle(where, p[0] + 15 * k, p[1] + 8.5f * k, title, Theme.TEXT, Fonts.SEMIBOLD);
			if (rtp != null) {
				ui.textMiddle(rtp, p[0] + 15 * k, p[1] + 19.5f * k, small, Theme.GOLD_LIGHT, Fonts.MEDIUM);
			}
			return;
		}
		int n = nz.temple.util.DonutRegions.GRID;
		float gridW = region.mapWidth() * k;
		float cs = gridW / n;
		float head = 13 * k + (rtp != null ? 10 * k : 0);
		float legendRow = 10 * k;
		float legendH = legendRow * 3;
		float w = Math.max(gridW + pad * 2, ui.textWidth(where, Fonts.SEMIBOLD, title) + pad * 2);
		float h = pad + head + gridW + 5 * k + legendH + pad;
		float[] p = ctx.place("region", gw - EDGE * k - w, gh * 0.55f, w, h, gw, gh);
		float x = p[0];
		float y = p[1];
		if (dark) {
			ctx.panel(x, y, w, h, 7 * k, k);
		} else {
			ui.glass(x, y, w, h, 10 * k);
		}
		ui.textMiddle(where, x + pad, y + pad + 4.5f * k, title, cell == 0 ? Theme.TEXT_QUIET : Theme.TEXT, Fonts.SEMIBOLD);
		if (rtp != null) {
			ui.textMiddle(rtp, x + pad, y + pad + 14.5f * k, small, Theme.GOLD_LIGHT, Fonts.MEDIUM);
		}
		float gx = x + (w - gridW) / 2;
		float gy = y + pad + head;
		double s = Minecraft.getInstance().getWindow().getGuiScale();
		var pose = g.pose();
		pose.pushMatrix();
		pose.scale((float) (1 / s), (float) (1 / s));
		int[] xs = new int[n + 1];
		int[] ys = new int[n + 1];
		for (int i = 0; i <= n; i++) {
			xs[i] = (int) Math.round((gx + i * cs) * s);
			ys[i] = (int) Math.round((gy + i * cs) * s);
		}
		g.fill(xs[0] - 1, ys[0] - 1, xs[n] + 1, ys[n] + 1, Theme.BLACK_80);
		for (int row = 0; row < n; row++) {
			for (int col = 0; col < n; col++) {
				g.fill(xs[col], ys[row], xs[col + 1], ys[row + 1],
						0xA6000000 | regionColor(nz.temple.util.DonutRegions.regionAt(col, row)));
			}
		}
		for (int row = 0; row < n; row++) {
			for (int col = 0; col < n; col++) {
				String here = nz.temple.util.DonutRegions.regionAt(col, row);
				if (col + 1 < n) {
					boolean edge = !here.equals(nz.temple.util.DonutRegions.regionAt(col + 1, row));
					g.fill(xs[col + 1] - (edge ? 1 : 0), ys[row], xs[col + 1] + 1, ys[row + 1], edge ? Theme.BLACK_B0 : Theme.BLACK_2E);
				}
				if (row + 1 < n) {
					boolean edge = !here.equals(nz.temple.util.DonutRegions.regionAt(col, row + 1));
					g.fill(xs[col], ys[row + 1] - (edge ? 1 : 0), xs[col + 1], ys[row + 1] + 1, edge ? Theme.BLACK_B0 : Theme.BLACK_2E);
				}
			}
		}
		if (region.rtpActive()) {
			int t = region.targetCell() - 1;
			float pulse = (float) (0.5 + 0.5 * Math.sin(System.nanoTime() / 1e9 * 5));
			frame(g, xs[t % n], ys[t / n], xs[t % n + 1], ys[t / n + 1], Math.max(1, (int) Math.round(s)),
					(Math.round(0x80 + 0x7F * pulse) << 24) | Theme.WHITE_RGB);
		}
		if (cell != 0) {
			int c = cell - 1;
			int x0 = xs[c % n], y0 = ys[c / n], x1 = xs[c % n + 1], y1 = ys[c / n + 1];
			g.fill(x0, y0, x1, y1, Theme.WHITE_4D);
			frame(g, x0, y0, x1, y1, Math.max(1, (int) Math.round(s)), Theme.OPAQUE | Theme.rgb(Theme.GOLD_LIGHT));
			double span = nz.temple.util.DonutRegions.MAX - nz.temple.util.DonutRegions.MIN;
			double dx = (gx + (region.playerX() - nz.temple.util.DonutRegions.MIN) / span * gridW) * s;
			double dy = (gy + (region.playerZ() - nz.temple.util.DonutRegions.MIN) / span * gridW) * s;
			double r = 2.6 * k * s;
			float pulse = (float) ((System.nanoTime() / 1e9 * 0.8) % 1.0);
			ring(g, dx, dy, r * (1.2 + 1.6 * pulse), Math.max(1, s * 0.6), (Math.round(0xC0 * (1 - pulse)) << 24) | Theme.WHITE_RGB);
			disc(g, dx, dy + s * 0.4, r + s * 0.9, 0x70000000);
			disc(g, dx, dy, r + s * 0.7, 0xFF1C1C1E);
			disc(g, dx, dy, r, Theme.TEXT);
		}
		pose.popMatrix();
		float numberSize = cs * 0.48f;
		if (numberSize * s >= 7) {
			for (int row = 0; row < n; row++) {
				for (int col = 0; col < n; col++) {
					if (cell == 1 + col + row * n) {
						continue;
					}
					String number = Integer.toString(nz.temple.util.DonutRegions.goliathAt(col, row));
					float tw = ui.textWidth(number, Fonts.SEMIBOLD, numberSize);
					ui.textMiddle(number, gx + col * cs + (cs - tw) / 2, gy + row * cs + cs / 2, numberSize, Theme.TEXT_SOFT,
							Fonts.SEMIBOLD);
				}
			}
		}
		float ly = gy + gridW + 5 * k;
		float colW = gridW / 2;
		String[] names = nz.temple.util.DonutRegions.REGIONS;
		for (int i = 0; i < names.length; i++) {
			float lx = gx + (i % 2) * colW;
			float cy = ly + (i / 2) * legendRow + legendRow / 2;
			boolean here = names[i].equals(region.region());
			Draw2D.rect(g, lx, cy - 2.5f * k, lx + 5 * k, cy + 2.5f * k, Theme.OPAQUE | regionColor(names[i]));
			ui.textMiddle(ellipsizeHud(names[i], colW - 9 * k, 7 * k), lx + 8 * k, cy, 7 * k,
					here ? Theme.TEXT : Theme.WHITE_A6, here ? Fonts.SEMIBOLD : Fonts.MEDIUM);
		}
	}

	private static void frame(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int t, int argb) {
		g.fill(x0, y0, x1, y0 + t, argb);
		g.fill(x0, y1 - t, x1, y1, argb);
		g.fill(x0, y0 + t, x0 + t, y1 - t, argb);
		g.fill(x1 - t, y0 + t, x1, y1 - t, argb);
	}

	private static void disc(GuiGraphicsExtractor g, double cx, double cy, double r, int argb) {
		int top = (int) Math.floor(cy - r);
		int bottom = (int) Math.ceil(cy + r);
		for (int y = top; y < bottom; y++) {
			double dy = y + 0.5 - cy;
			if (Math.abs(dy) > r) {
				continue;
			}
			double half = Math.sqrt(r * r - dy * dy);
			g.fill((int) Math.round(cx - half), y, (int) Math.round(cx + half), y + 1, argb);
		}
	}

	private static void ring(GuiGraphicsExtractor g, double cx, double cy, double r, double width, int argb) {
		int top = (int) Math.floor(cy - r);
		int bottom = (int) Math.ceil(cy + r);
		double inner = Math.max(0, r - width);
		for (int y = top; y < bottom; y++) {
			double dy = y + 0.5 - cy;
			if (Math.abs(dy) > r) {
				continue;
			}
			double outerHalf = Math.sqrt(r * r - dy * dy);
			if (Math.abs(dy) >= inner) {
				g.fill((int) Math.round(cx - outerHalf), y, (int) Math.round(cx + outerHalf), y + 1, argb);
				continue;
			}
			double innerHalf = Math.sqrt(inner * inner - dy * dy);
			g.fill((int) Math.round(cx - outerHalf), y, (int) Math.round(cx - innerHalf), y + 1, argb);
			g.fill((int) Math.round(cx + innerHalf), y, (int) Math.round(cx + outerHalf), y + 1, argb);
		}
	}

	private String ellipsizeHud(String s, float max, float size) {
		if (ui.textWidth(s, Fonts.MEDIUM, size) <= max) {
			return s;
		}
		String out = s;
		while (out.length() > 1 && ui.textWidth(out + "…", Fonts.MEDIUM, size) > max) {
			out = out.substring(0, out.length() - 1);
		}
		return out + "…";
	}
}
