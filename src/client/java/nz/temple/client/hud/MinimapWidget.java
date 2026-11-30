package nz.temple.client.hud;

import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

final class MinimapWidget implements HudWidget {
	private static final float EDGE = Theme.HUD_EDGE;

	private final HudContext ctx;
	private final Ui ui;
	private float k = 1;

	MinimapWidget(HudContext ctx) {
		this.ctx = ctx;
		this.ui = ctx.ui;
	}

	@Override
	public String id() {
		return "minimap";
	}

	@Override
	public String title() {
		return "Minimap";
	}

	@Override
	public boolean wanted(HudContext f) {
		nz.temple.client.modules.render.WorldMap map = nz.temple.client.TempleNzClient.module(nz.temple.client.modules.render.WorldMap.class);
		return map != null && map.minimapOn();
	}

	@Override
	public void draw(HudContext f) {
		k = f.k();
		nz.temple.client.modules.render.WorldMap map = nz.temple.client.TempleNzClient.module(nz.temple.client.modules.render.WorldMap.class);
		int gw = f.gw();
		float size = map.minimapSize() * k;
		float[] list = ctx.layout.rect("modules");
		float defY = list != null && list[0] + list[2] > gw / 2f ? list[1] + list[3] + 8 * k : EDGE * k;
		float[] p = ctx.place("minimap", gw - size - EDGE * k, defY, size, size + 18 * k, gw, f.gh());
		map.drawMinimap(f.g(), ui, p[0], p[1], size, k, f.delta().getGameTimeDeltaPartialTick(true));
	}
}
