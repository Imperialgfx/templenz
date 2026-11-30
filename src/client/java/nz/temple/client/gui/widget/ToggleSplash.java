package nz.temple.client.gui.widget;

import nz.temple.client.render.Fx;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.module.Module;

import java.util.ArrayList;
import java.util.List;

public final class ToggleSplash {
	private static final class Blob {
		final Module module;
		final boolean enabling;
		final long born = System.nanoTime();

		Blob(Module module, boolean enabling) {
			this.module = module;
			this.enabling = enabling;
		}

		double age() {
			return (System.nanoTime() - born) / 1e9;
		}
	}

	private final List<Blob> blobs = new ArrayList<>();

	public void toggled(Module m) {
		blobs.add(new Blob(m, m.isEnabled()));
	}

	public void expire() {
		blobs.removeIf(b -> b.age() > 0.85);
	}

	public void draw(MenuCanvas c, Module m, boolean active, int accent, float x, float y, float w, float h) {
		Ui ui = c.ui();
		float k = c.k();
		Blob blob = null;
		for (Blob b : blobs) {
			if (b.module == m) {
				blob = b;
			}
		}
		float scaleX = 1;
		float scaleY = 1;
		float fade = active ? 1 : 0;
		float sag = 0;
		if (blob != null) {
			double t = Math.min(1, blob.age() / 0.85);
			double drop = 1 - Math.pow(1 - Math.min(1, t / 0.3), 3);
			if (blob.enabling) {
				scaleX = (float) (0.55 + 0.45 * drop);
				scaleY = (float) (0.30 + 0.70 * drop);
				fade = (float) Math.min(1, drop * 1.4);
			} else {
				scaleX = (float) (1 + drop * 0.30);
				scaleY = (float) Math.max(0, 1 - drop * 0.95);
				sag = (float) (drop * h * 0.35);
				fade = (float) Math.max(0, 1 - t * 1.25);
			}
		}
		if (fade <= 0.01f) {
			return;
		}
		float cx = x + w / 2;
		float cy = y + h / 2 + sag;
		float bw = w * scaleX;
		float bh = h * scaleY;
		float bx = cx - bw / 2;
		float by = cy - bh / 2;
		float radius = bh / 2;
		int gold = Theme.rgb(Fx.lerp(accent, Theme.GOLD, 0.35));
		int light = Theme.rgb(Theme.GOLD_LIGHT);
		float prev = ui.alpha();
		ui.alpha(prev * fade);
		if (!ui.glassRenderer().hasRoom(0, 8)) {
			ui.fill(bx, by, bw, bh, radius, Theme.BLACK_66 | gold);
			ui.alpha(prev);
			return;
		}

		ui.shadow(bx + bw * 0.06f, by + bh * 0.22f, bw * 0.88f, bh * 0.9f, radius, 3.5f, 0x4A000000);
		ui.fill(bx, by, bw, bh, radius, Theme.BLACK_33 | gold);
		ui.lens(bx, by, bw, bh, radius, 1f, 0.9f);
		ui.ring(bx, by, bw, bh, radius, Math.max(0.5f, 0.9f / k), Theme.BLACK_59 | light);
		ui.fill(bx + bw * 0.16f, by + bh * 0.17f, bw * 0.26f, bh * 0.3f, bh * 0.15f, Theme.TEXT_PALE);
		ui.fill(bx + bw * 0.12f, by + bh * 0.52f, bw * 0.3f, bh * 0.22f, bh * 0.11f, Theme.WELL_LIT);
		ui.fill(bx + bw * 0.45f, by + bh * 0.66f, bw * 0.42f, bh * 0.26f, bh * 0.13f, Theme.BLACK_40 | light);
		ui.fill(bx + bw * 0.12f, by + bh - Math.max(0.6f, 1.1f / k), bw * 0.76f, Math.max(0.6f, 1.1f / k),
				Math.max(0.3f, 0.5f / k), Theme.BLACK_66 | light);

		if (blob != null) {
			splash(c, blob, cx, cy, w, h, gold, light);
		}
		ui.alpha(prev);
	}

	private void splash(MenuCanvas c, Blob blob, float cx, float cy, float w, float h, int gold, int light) {
		Ui ui = c.ui();
		float k = c.k();
		double t = Math.min(1, blob.age() / 0.85);
		double impact = blob.enabling ? Math.max(0, (t - 0.18) / 0.82) : t;
		if (impact <= 0 || impact >= 1) {
			return;
		}
		float ring = (float) (1 - Math.pow(1 - impact, 2.2));
		float ringFade = (float) Math.pow(1 - impact, 1.6);
		float rw = w * (0.55f + ring * 0.85f);
		float rh = h * (0.7f + ring * 0.75f);
		float prev = ui.alpha();
		ui.alpha(prev * ringFade);
		ui.ring(cx - rw / 2, cy - rh / 2, rw, rh, rh / 2, Math.max(0.5f, 1.1f / k), Theme.BLACK_8C | light);
		ui.alpha(prev);

		int drops = 6;
		for (int i = 0; i < drops; i++) {
			double angle = Math.PI * 2 * i / drops + (blob.enabling ? 0 : 0.5);
			double reach = (w * 0.34 + h * 0.5) * impact;
			double dx = Math.cos(angle) * reach;
			double dy = Math.sin(angle) * reach * 0.42 - Math.sin(impact * Math.PI) * h * 0.45;
			float ds = (float) (h * (0.34 - 0.2 * impact));
			if (ds < 0.6f) {
				continue;
			}
			float dAlpha = (float) Math.pow(1 - impact, 1.4);
			ui.alpha(prev * dAlpha);
			ui.fill((float) (cx + dx) - ds / 2, (float) (cy + dy) - ds / 2, ds, ds, ds / 2, 0x4D000000 | gold);
			ui.lens((float) (cx + dx) - ds / 2, (float) (cy + dy) - ds / 2, ds, ds, ds / 2, 1f, 0.75f);
			ui.alpha(prev);
		}
	}
}
