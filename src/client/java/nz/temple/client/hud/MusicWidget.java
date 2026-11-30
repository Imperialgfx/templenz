package nz.temple.client.hud;

import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

final class MusicWidget implements HudWidget {
	private static final float EDGE = Theme.HUD_EDGE;

	private final HudContext ctx;
	private final Ui ui;
	private float k = 1;

	MusicWidget(HudContext ctx) {
		this.ctx = ctx;
		this.ui = ctx.ui;
	}

	@Override
	public String id() {
		return "music";
	}

	@Override
	public String title() {
		return "Music";
	}

	@Override
	public boolean wanted(HudContext f) {
		nz.temple.client.modules.render.Music music = nz.temple.client.TempleNzClient.module(nz.temple.client.modules.render.Music.class);
		return music != null && music.cardWanted(HudOverlay.editing());
	}

	@Override
	public void draw(HudContext f) {
		k = f.k();
		nz.temple.client.modules.render.Music music = nz.temple.client.TempleNzClient.module(nz.temple.client.modules.render.Music.class);
		float mw = music.cardWidth(k);
		float mh = music.cardHeight(k);
		float[] p = ctx.place("music", (f.gw() - mw) / 2, EDGE * k, mw, mh, f.gw(), f.gh());
		music.drawCard(f.g(), ui, p[0], p[1], k, HudOverlay.editing());
	}
}
