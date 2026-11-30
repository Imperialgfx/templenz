package nz.temple.client.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

final class StaffWidget implements HudWidget {
	private static final float EDGE = Theme.HUD_EDGE;

	private final HudContext ctx;
	private final Ui ui;
	private Supplier<List<nz.temple.client.modules.player.StaffDisplay.Staff>> staffSource = List::of;
	private BooleanSupplier staffShowEmpty = () -> false;
	private BooleanSupplier staffEnabled = () -> false;
	private float k = 1;

	StaffWidget(HudContext ctx) {
		this.ctx = ctx;
		this.ui = ctx.ui;
	}

	@Override
	public String id() {
		return "staff";
	}

	@Override
	public String title() {
		return "Staff";
	}

	void setSource(Supplier<List<nz.temple.client.modules.player.StaffDisplay.Staff>> source, BooleanSupplier showEmpty,
			BooleanSupplier enabled) {
		staffSource = source;
		staffShowEmpty = showEmpty;
		staffEnabled = enabled;
	}

	@SuppressWarnings("unchecked")
	static void bind(HudWidget widget, Supplier<? extends List<?>> source, BooleanSupplier showEmpty, BooleanSupplier enabled) {
		((StaffWidget) widget).setSource((Supplier<List<nz.temple.client.modules.player.StaffDisplay.Staff>>) (Supplier<?>) source,
				showEmpty, enabled);
	}

	@Override
	public void draw(HudContext f) {
		k = f.k();
		staffList(f.g(), f.dark(), f.gw(), f.gh());
	}

	private void staffList(GuiGraphicsExtractor g, boolean dark, int gw, int gh) {
		if (!staffEnabled.getAsBoolean()) {
			return;
		}
		List<nz.temple.client.modules.player.StaffDisplay.Staff> staff = staffSource.get();
		boolean editing = HudOverlay.editing();
		if (staff.isEmpty() && !staffShowEmpty.getAsBoolean() && !editing) {
			return;
		}
		float title = 9.5f * k;
		float size = 8.5f * k;
		float small = 7.5f * k;
		float rowH = 12 * k;
		float pad = 7 * k;
		String head = staff.isEmpty() ? "No staff online" : "Staff  ·  " + staff.size();
		float w = ui.textWidth(head, Fonts.SEMIBOLD, title) + 16 * k;
		for (var s : staff) {
			float rw = ui.textWidth(s.name(), Fonts.MEDIUM, size) + ui.textWidth(tag(s), Fonts.SEMIBOLD, small) + 20 * k;
			w = Math.max(w, rw);
		}
		w += pad * 2;
		float h = pad * 2 + 11 * k + staff.size() * rowH;
		float[] p = ctx.place("staff", gw - EDGE * k - w, gh * 0.38f, w, h, gw, gh);
		float x = p[0];
		float y = p[1];
		if (dark) {
			ctx.panel(x, y, w, h, 7 * k, k);
			ctx.gradientLine(k, g, x + 6 * k, y, w - 12 * k, 1.2f * k, 0.6);
		} else {
			ui.glass(x, y, w, h, 10 * k);
		}
		nz.temple.client.render.Icons.draw(g, nz.temple.client.render.Icons.Icon.EYE, x + pad + 4 * k, y + pad + 4.5f * k, 9 * k,
				staff.isEmpty() ? Theme.TEXT_FAINT : Theme.GOLD_LIGHT);
		ui.textMiddle(head, x + pad + 12 * k, y + pad + 5.5f * k, title, staff.isEmpty() ? Theme.TEXT_QUIET : Theme.TEXT, Fonts.SEMIBOLD);
		float ry = y + pad + 11 * k + rowH / 2 + 1 * k;
		for (var s : staff) {
			int dot = s.spectator() ? Theme.GREY : Theme.GREEN;
			ui.fill(x + pad + 1 * k, ry - 2 * k, 4 * k, 4 * k, 2 * k, dot);
			ui.textMiddle(s.name(), x + pad + 8 * k, ry, size, Theme.TEXT, Fonts.MEDIUM);
			String tag = tag(s);
			float tw = ui.textWidth(tag, Fonts.SEMIBOLD, small);
			ui.textMiddle(tag, x + w - pad - tw, ry, small, s.distance() >= 0 ? Theme.ORANGE : Theme.GOLD_LIGHT, Fonts.SEMIBOLD);
			ry += rowH;
		}
	}

	private static String tag(nz.temple.client.modules.player.StaffDisplay.Staff s) {
		return s.distance() >= 0 ? s.role() + "  " + Math.round(s.distance()) + "m" : s.role();
	}
}
