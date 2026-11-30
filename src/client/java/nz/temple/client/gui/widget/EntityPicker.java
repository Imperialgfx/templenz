package nz.temple.client.gui.widget;

import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.client.util.EntityCatalog;
import nz.temple.setting.EntitySelection;
import nz.temple.ui.FieldView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToDoubleFunction;

public final class EntityPicker {
	public static final float WIDTH = Theme.MENU_PICKER_W;

	private final MenuCanvas c;
	private final SettingsSession session;
	private EntitySelection picker;
	private final TextInput pickerTerm = new TextInput(60, false);
	private float pickerScroll;
	private double pickX;
	private double pickY;
	private float[] rect;

	public EntityPicker(MenuCanvas c, SettingsSession session) {
		this.c = c;
		this.session = session;
	}

	public boolean isOpen() {
		return picker != null;
	}

	public void close() {
		picker = null;
	}

	public float[] rect() {
		return rect;
	}

	public void open(EntitySelection sel, double paneX, double paneY, float paneW) {
		picker = sel;
		pickerTerm.clear();
		pickerScroll = 0;
		pickX = paneX + paneW + 8 + WIDTH > c.designW() ? paneX - WIDTH - 8 : paneX + paneW + 8;
		pickY = paneY;
	}

	public boolean overScrollArea(double mx, double my) {
		return mx >= pickX && mx <= pickX + WIDTH && my >= pickY;
	}

	public void scrollBy(float amount) {
		pickerScroll += amount;
	}

	public void type(String s) {
		pickerTerm.type(s);
		pickerScroll = 0;
	}

	public boolean key(int key, boolean ctrl) {
		TextInput.Result edit = pickerTerm.key(key, ctrl);
		if (edit == TextInput.Result.CHANGED) {
			pickerScroll = 0;
		}
		return edit != TextInput.Result.IGNORED;
	}

	public static List<EntityCatalog.Entry> results(EntitySelection sel, String term) {
		String t = term.trim().toLowerCase(Locale.ROOT);
		List<EntityCatalog.Entry> out = new ArrayList<>();
		for (EntityCatalog.Entry e : sel.isBlocks() ? nz.temple.client.util.BlockCatalog.entries()
				: sel.isItems() ? nz.temple.client.util.ItemCatalog.entries() : EntityCatalog.entries()) {
			if (t.isEmpty() || e.name().toLowerCase(Locale.ROOT).contains(t) || e.id().contains(t) || e.category().contains(t)) {
				out.add(e);
			}
		}
		return out;
	}

	public void draw() {
		Ui ui = c.ui();
		float k = c.k();
		List<EntityCatalog.Entry> results = results(picker, pickerTerm.text());
		float x = (float) pickX;
		float y = (float) pickY;
		float headerH = 44;
		float rowH = 13;
		float listH = Math.min(results.size() * rowH + 4, Math.max(60, c.designH() * 0.7f));
		float h = headerH + listH;
		rect = new float[] {x, y, x + WIDTH, y + h};
		c.window(x, y, WIDTH, h);
		ui.glass(x, y, WIDTH, h, Theme.MENU_RADIUS);
		String title = picker.isBlocks() ? "Blocks" : picker.isItems() ? "Items" : "Entities";
		c.text(title, x + 10, y + 12, 11, Theme.TEXT, Fonts.SEMIBOLD);
		c.text(picker.count() + " selected", x + 16 + c.tw(title, Fonts.SEMIBOLD, 11), y + 12.5f, Theme.MENU_SMALL, Theme.TEXT_FAINT, Fonts.MEDIUM);
		c.closeGlyph("close-picker", x + WIDTH - 12, y + 12, c.hovered(x + WIDTH - 19, y + 4, 14, 16));
		c.hit(x, y, WIDTH, 22, (button, mx, my) -> {
			double ox = mx - pickX;
			double oy = my - pickY;
			return (dx, dy) -> {
				pickX = Math.max(20 - WIDTH, Math.min(c.designW() - 20, dx - ox));
				pickY = Math.max(0, Math.min(c.designH() - 22, dy - oy));
			};
		});
		c.hit(x + WIDTH - 19, y + 4, 14, 16, (button, mx, my) -> {
			picker = null;
			return null;
		});
		String term = pickerTerm.text();
		ui.fill(x + 8, y + 24, WIDTH - 76, 13, 6.5f, Theme.WELL);
		ToDoubleFunction<String> measure = s -> c.tw(s, Fonts.MEDIUM, Theme.MENU_SMALL);
		FieldView.Window window = pickerTerm.view().follow(term, pickerTerm.caret(), measure, WIDTH - 76 - 8);
		pickerTerm.drewLine(x + 12, window, measure);
		c.text(term.isEmpty() ? "Type to filter" : window.text(), x + 12, y + 30.5f, Theme.MENU_SMALL, term.isEmpty() ? Theme.TEXT_GHOST : Theme.TEXT, Fonts.MEDIUM);
		if (session.editing() == null && (c.time() % 1.0) < 0.55) {
			c.rect(x + 12 + (term.isEmpty() ? -1 : c.tw(window.text().substring(0, window.caret()), Fonts.MEDIUM, Theme.MENU_SMALL) + 0.5f),
					y + 30.5f - 4, 1f / k * 1.2f, 8, Theme.TEXT_SOFT);
		}
		c.hit(x + 8, y + 24, WIDTH - 76, 13, (button, mx, my) -> {
			pickerTerm.place(mx, my);
			return null;
		});
		c.button(x + WIDTH - 64, y + 24, 26, "All", () -> {
			List<String> merged = new ArrayList<>(picker.get());
			results.forEach(e -> merged.add(e.id()));
			picker.setAll(merged);
		});
		c.button(x + WIDTH - 34, y + 24, 26, "None", picker::clear);
		c.accentLine(x + 8, y + headerH - 2, WIDTH - 16, 0.3);

		float top = y + headerH;
		pickerScroll = Math.max(0, Math.min(pickerScroll, results.size() * rowH + 4 - listH));
		c.clip(x, top, x + WIDTH, top + listH);
		for (int i = 0; i < results.size(); i++) {
			float ry = top + 2 + i * rowH - pickerScroll;
			if (ry + rowH < top || ry > top + listH) {
				continue;
			}
			EntityCatalog.Entry e = results.get(i);
			boolean on = picker.has(e.id());
			if (c.hovered(x + 4, ry, WIDTH - 8, rowH)) {
				ui.fill(x + 4, ry, WIDTH - 8, rowH, rowH / 2, Theme.HOVER_SOFT);
			}
			c.checkbox(x + 9, ry + rowH / 2, on, i * 0.02);
			float nameX = x + 23;
			if (picker.isItems() || picker.isBlocks()) {
				c.itemIcon(picker.isBlocks() ? nz.temple.client.util.BlockCatalog.icon(e.id()) : nz.temple.client.util.ItemCatalog.stack(e.id()),
						x + 22, ry + 1.5f, rowH - 3);
				nameX += rowH;
			} else {
				c.mobHead(e.id(), x + 22, ry + 1.5f, rowH - 3);
				nameX += rowH;
			}
			c.text(c.ellipsize(e.name(), Fonts.MEDIUM, 8.5f, WIDTH - 80), nameX, ry + rowH / 2, 8.5f, on ? Theme.TEXT : Theme.TEXT_DIM, Fonts.MEDIUM);
			String cat = e.category();
			c.text(cat, x + WIDTH - 10 - c.tw(cat, Fonts.MEDIUM, 7), ry + rowH / 2, 7, Theme.TEXT_HINT, Fonts.MEDIUM);
			c.hit(x + 4, ry, WIDTH - 8, rowH, (button, mx, my) -> {
				picker.toggle(e.id());
				return null;
			});
		}
		c.unclip();
	}
}
