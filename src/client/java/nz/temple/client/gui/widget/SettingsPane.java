package nz.temple.client.gui.widget;

import net.minecraft.client.Minecraft;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.client.util.ModuleHooks;
import nz.temple.client.util.PreviewSpot;
import nz.temple.config.ConfigManager;
import nz.temple.module.Module;
import nz.temple.module.ModuleManager;
import nz.temple.setting.Setting;

import java.util.ArrayList;
import java.util.List;

public final class SettingsPane {
	public interface Host extends SettingHost {
		void toggleModule(Module m);

		void closed();
	}

	private static final float WIDTH = Theme.MENU_SETTINGS_W;
	private static final float SROW = Theme.MENU_SETTING_ROW_H;
	private static final float HEADER_H = Theme.MENU_SECTION_H;
	private static final float PICKER_H = Theme.MENU_COLOR_PICKER_H;
	private static final float RADIUS = Theme.MENU_RADIUS;
	private static final float TEXT = Theme.MENU_TEXT;
	private static final float SMALL = Theme.MENU_SMALL;
	private static final int FOCUS_GROUP = 1000;
	private static final int FOCUS_RING = Theme.withAlpha(Theme.GOLD, 0xD0);

	private record Row(Setting<?> setting, String special, float y, float h) {
	}

	private static Module lastModule;
	private static float lastScroll;

	private final MenuCanvas c;
	private final ConfigManager config;
	private final SettingsSession session;
	private final Host host;
	private final SettingRow settingRow = new SettingRow();

	private Module module;
	private double x;
	private double y;
	private float scroll;
	private Setting<?> spotlight;
	private double spotlightAt;
	private boolean scrollToSpotlight;
	private float[] rect;
	private MenuCanvas.Handler focusedPress;
	private float focusedPressX;

	private List<Row> rows = List.of();
	private float contentH;
	private Module layoutModule;
	private int layoutKey;

	public SettingsPane(MenuCanvas c, ConfigManager config, SettingsSession session, Host host) {
		this.c = c;
		this.config = config;
		this.session = session;
		this.host = host;
		settingRow.host = host;
		settingRow.session = session;
	}

	public static float width() {
		return WIDTH;
	}

	public boolean isOpen() {
		return module != null;
	}

	public Module module() {
		return module;
	}

	public double x() {
		return x;
	}

	public double y() {
		return y;
	}

	public float[] rect() {
		return rect;
	}

	public boolean overScrollArea(double mx, double my) {
		return module != null && mx >= x && mx <= x + WIDTH && my >= y;
	}

	public void scrollBy(float amount) {
		scroll += amount;
	}

	public void toggle(Module m) {
		if (module == m) {
			close();
			return;
		}
		module = m;
		scroll = 0;
		spotlight = null;
		rect = null;
		focusedPress = null;
		session.stopListening();
		session.dropdown(null);
		session.colorOpen(null);
		x = config.getExtra("gui.settings.x", (c.designW() - WIDTH) / 2);
		y = config.getExtra("gui.settings.y", 40);
		x = Math.max(0, Math.min(c.designW() - WIDTH, x));
		y = Math.max(0, Math.min(c.designH() - 60, y));
	}

	public void show(Module m) {
		if (module != m) {
			toggle(m);
		}
	}

	public void close() {
		session.clear();
		module = null;
		focusedPress = null;
	}

	public void jumpTo(Module m, Setting<?> s) {
		show(m);
		spotlight = shownSetting(m, s);
		spotlightAt = c.time();
		scrollToSpotlight = true;
	}

	public static Setting<?> shownSetting(Module m, Setting<?> s) {
		return s;
	}

	public Setting<?> spotlight() {
		return spotlight;
	}

	public void remember() {
		lastModule = module;
		lastScroll = scroll;
	}

	public void restoreLast(ModuleManager modules) {
		if (module == null && lastModule != null && modules.all().contains(lastModule)) {
			toggle(lastModule);
			scroll = lastScroll;
		}
	}

	private int layoutKey() {
		int h = module.isAlwaysOn() ? 1 : 2;
		h = h * 31 + (module.disableOnKeyRelease().isVisible() ? 1 : 0);
		h = h * 31 + ((ModuleHooks.previewable(module)) ? 1 : 0);
		h = h * 31 + System.identityHashCode(session.colorOpen());
		for (List<Setting<?>> group : module.groups()) {
			h = h * 31 + 7;
			for (Setting<?> s : group) {
				if (s.isVisible()) {
					h = h * 31 + System.identityHashCode(s);
				}
			}
		}
		return h;
	}

	private List<Row> rows() {
		int key = layoutKey();
		if (module == layoutModule && key == layoutKey) {
			return rows;
		}
		List<Row> out = new ArrayList<>();
		float ry = 3;
		if (!module.isAlwaysOn()) {
			out.add(new Row(null, "header:Controls", ry, HEADER_H));
			ry += HEADER_H;
			out.add(new Row(null, "active", ry, SROW));
			ry += SROW;
			out.add(new Row(module.keybind(), null, ry, SROW));
			ry += SROW;
			if (module.disableOnKeyRelease().isVisible()) {
				out.add(new Row(module.disableOnKeyRelease(), null, ry, SROW));
				ry += SROW;
			}
			out.add(new Row(module.visible(), null, ry, SROW));
			ry += SROW;
		}
		if (ModuleHooks.previewable(module)) {
			out.add(new Row(null, "preview", ry, SROW));
			ry += SROW;
		}
		String lastTitle = null;
		List<List<Setting<?>>> groups = module.groups();
		for (int gi = 0; gi < groups.size(); gi++) {
			List<Setting<?>> visible = groups.get(gi).stream().filter(Setting::isVisible).toList();
			if (visible.isEmpty()) {
				continue;
			}
			String title = module.groupTitle(gi);
			if (!title.equals(lastTitle)) {
				ry += out.isEmpty() ? 0 : 5;
				out.add(new Row(null, "header:" + title, ry, HEADER_H));
				ry += HEADER_H;
				lastTitle = title;
			}
			for (Setting<?> s : visible) {
				float h = SROW + (s == session.colorOpen() ? PICKER_H : 0);
				out.add(new Row(s, null, ry, h));
				ry += h;
			}
		}
		contentH = ry + 4;
		rows = out;
		layoutModule = module;
		layoutKey = key;
		return out;
	}

	public void draw() {
		Module m = module;
		Ui ui = c.ui();
		List<String> desc = m.description().isEmpty() ? List.of() : c.wrap(m.description(), WIDTH - 20, 8.5f);
		float headerH = 26 + desc.size() * 10.5f + (desc.isEmpty() ? 0 : 5);
		List<Row> rows = rows();
		float bodyH = Math.min(contentH, Math.max(60, c.designH() * 0.8f - headerH));
		float px = (float) x;
		float py = (float) y;
		float h = headerH + bodyH;
		rect = new float[] {px, py, px + WIDTH, py + h};
		c.window(px, py, WIDTH, h);
		ui.glass(px, py, WIDTH, h, RADIUS + 2);

		c.text(m.name(), px + 10, py + 13, 12, Theme.TEXT, Fonts.SEMIBOLD);
		String cat = m.category().displayName();
		c.text(cat, px + 16 + c.tw(m.name(), Fonts.SEMIBOLD, 12), py + 13.5f, SMALL, Theme.TEXT_GHOST, Fonts.MEDIUM);
		c.hit(px, py, WIDTH, 24, (button, mx, my) -> {
			double ox = mx - x;
			double oy = my - y;
			return new MenuCanvas.Drag() {
				public void move(double dx, double dy) {
					x = Math.max(20 - WIDTH, Math.min(c.designW() - 20, dx - ox));
					y = Math.max(0, Math.min(c.designH() - 24, dy - oy));
				}

				public void release() {
					config.putExtra("gui.settings.x", x);
					config.putExtra("gui.settings.y", y);
				}
			};
		});
		boolean closeHover = c.hovered(px + WIDTH - 20, py + 5, 14, 16);
		c.closeGlyph("close-settings", px + WIDTH - 13, py + 13, closeHover);
		c.hit(px + WIDTH - 20, py + 5, 14, 16, (button, mx, my) -> {
			close();
			host.closed();
			return null;
		});
		for (int i = 0; i < desc.size(); i++) {
			c.text(desc.get(i), px + 10, py + 27 + i * 10.5f, 8.5f, Theme.TEXT_SUBTLE, Fonts.MEDIUM);
		}
		c.accentLine(px + 8, py + headerH - 2, WIDTH - 16, 0);

		float bodyTop = py + headerH;
		if (scrollToSpotlight) {
			scrollToSpotlight = false;
			for (Row row : rows) {
				if (row.setting() == spotlight) {
					scroll = row.y() + row.h() / 2 - bodyH / 2;
				}
			}
		}
		Object reveal = c.focus().reveal();
		if (reveal != null) {
			for (Row row : rows) {
				if (reveal.equals(focusId(row))) {
					if (row.y() < scroll) {
						scroll = Math.max(0, row.y() - HEADER_H);
					} else if (row.y() + row.h() > scroll + bodyH) {
						scroll = row.y() + row.h() - bodyH + 4;
					}
				}
			}
		}
		scroll = Math.max(0, Math.min(scroll, contentH - bodyH));
		c.clip(px, bodyTop, px + WIDTH, bodyTop + bodyH);
		session.dropdownAnchor(null);
		focusedPress = null;
		for (Row row : rows) {
			float ry = bodyTop + row.y() - scroll;
			Object id = focusId(row);
			if (id != null) {
				c.focus().add(id, FOCUS_GROUP);
			}
			if (ry + row.h() < bodyTop || ry > bodyTop + bodyH) {
				continue;
			}
			if (row.special() != null && row.special().startsWith("header:")) {
				sectionHeader(row.special().substring(7), px, ry);
				continue;
			}
			if (spotlight != null && row.setting() == spotlight) {
				float glow = (float) Math.max(0, 1 - Math.max(0, c.time() - spotlightAt - 0.9) / 1.4);
				if (glow > 0) {
					int gold = Theme.rgb(Theme.GOLD);
					ui.fill(px + 4, ry, WIDTH - 8, SROW, SROW / 2, (Math.round(0x2E * glow) << 24) | gold);
					ui.ring(px + 4, ry, WIDTH - 8, SROW, SROW / 2, 0.75f, (Math.round(0x99 * glow) << 24) | gold);
				}
			}
			drawRow(row, px, ry);
		}
		c.unclip();
		if (session.dropdown() != null && session.dropdownAnchor() == null) {
			session.dropdown(null);
		}
	}

	private static Object focusId(Row row) {
		if (row.setting() != null) {
			return row.setting();
		}
		String special = row.special();
		return special == null || special.startsWith("header:") ? null : special;
	}

	public boolean activateFocused() {
		if (module == null || focusedPress == null || c.focus().focused() instanceof nz.temple.setting.NumberSetting) {
			return false;
		}
		focusedPress.press(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, focusedPressX, 0);
		return true;
	}

	public boolean adjustFocused(int direction, boolean big) {
		return module != null && SettingWidgets.adjust(c.focus().focused(), direction, big);
	}

	public boolean hasFocus() {
		return module != null && c.focus().visible() && focusedPress != null;
	}

	private void sectionHeader(String title, float x, float ry) {
		String caps = title.toUpperCase(java.util.Locale.ROOT);
		float size = 6.5f;
		float cy = ry + HEADER_H / 2 + 1;
		c.text(caps, x + 10, cy, size, Theme.withAlpha(Theme.GOLD, 0xD0), Fonts.SEMIBOLD);
		float lineX = x + 10 + c.tw(caps, Fonts.SEMIBOLD, size) + 5;
		if (lineX < x + WIDTH - 12) {
			c.rect(lineX, cy, x + WIDTH - 10 - lineX, 1f / c.k(), Theme.HAIRLINE);
		}
	}

	private void drawRow(Row r, float x, float ry) {
		Ui ui = c.ui();
		Setting<?> s = r.setting();
		Module mod = module;
		float cy = ry + SROW / 2;
		float lx = x + 10;
		float rx = x + WIDTH - 10;
		String label = "preview".equals(r.special()) ? "Preview"
				: r.special() != null ? "Active" : s == mod.keybind() ? "Keybind" : s.name();
		Object id = focusId(r);
		boolean focused = c.focus().isFocused(id);
		if (focused) {
			ui.ring(x + 4, ry, WIDTH - 8, SROW, SROW / 2, 1f, FOCUS_RING);
		}
		boolean rowHover = c.hovered(x + 4, ry, WIDTH - 8, SROW);
		if (rowHover) {
			ui.fill(x + 4, ry, WIDTH - 8, SROW, SROW / 2, Theme.HOVER_ROW);
			if (s != null) {
				c.hover(s, s.name(), s.description() + "  Right-click resets it.");
			}
		}
		c.text(c.ellipsize(label, Fonts.MEDIUM, TEXT, WIDTH * 0.44f), lx, cy, TEXT, Theme.TEXT_SOFT, Fonts.MEDIUM);

		if ("preview".equals(r.special())) {
			boolean on = mod.isEnabled();
			String pill = on ? "Play" : "Turn on to play";
			float bw = c.tw(pill, Fonts.SEMIBOLD, SMALL) + 14;
			boolean over = c.hovered(rx - bw, cy - 5.5f, bw, 11);
			float glow = c.hoverEase("preview-pill", over && on);
			ui.fill(rx - bw, cy - 5.5f, bw, 11, 5.5f, (Math.round((on ? 0.35f + 0.25f * glow : 0.12f) * 255) << 24)
					| Theme.rgb(Theme.GOLD));
			c.text(pill, rx - bw + 7, cy, SMALL, on ? Theme.TEXT : Theme.TEXT_FAINT, Fonts.SEMIBOLD);
			if (on) {
				c.icon(Icons.Icon.PLAY, rx - bw - 7, cy, 7.5f, Theme.TEXT_MUTED);
			}
			if (rowHover) {
				c.hover("preview-row", "Preview", "Plays the effect a few blocks in front of you. Close the menu to see it clearly.");
			}
			MenuCanvas.Handler play = (button, mx, my) -> {
				Minecraft mc = Minecraft.getInstance();
				if (mod.isEnabled() && mc.player != null) {
					ModuleHooks.preview(mod, PreviewSpot.inFront(mc, 4));
				}
				return null;
			};
			c.hit(x + 4, ry, WIDTH - 8, SROW, play);
			if (focused) {
				focusedPress = play;
				focusedPressX = rx - 1;
			}
			return;
		}
		if (r.special() != null) {
			c.checkbox(rx - 8.5f, cy, mod.isEnabled(), 0);
			MenuCanvas.Handler toggle = (button, mx, my) -> {
				host.toggleModule(mod);
				return null;
			};
			c.hit(x + 4, ry, WIDTH - 8, SROW, toggle);
			if (focused) {
				focusedPress = toggle;
				focusedPressX = rx - 1;
			}
			return;
		}
		SettingRow sr = settingRow;
		sr.look = Look.GLASS;
		sr.label = label;
		sr.moduleKey = s == mod.keybind();
		sr.hovered = rowHover;
		sr.windowX = x;
		sr.windowW = WIDTH;
		sr.left = lx;
		sr.right = rx;
		sr.hitLeft = x + 4;
		sr.hitRight = x + WIDTH - 4;
		sr.y = ry;
		sr.h = SROW;
		sr.primary = null;
		SettingWidgets.draw(sr, s);
		if (focused) {
			focusedPress = sr.primary;
			focusedPressX = rx - 1;
		}
	}

	public void drawDropdown() {
		float[] a = session.dropdownAnchor();
		if (a == null) {
			return;
		}
		nz.temple.setting.ModeSetting mode = session.dropdown();
		List<String> options = mode.options();
		float optH = 12;
		float h = options.size() * optH + 4;
		float dx = a[0];
		float dy = a[1] + a[3] + 1;
		if (dy + h > c.designH() - 4) {
			dy = a[1] - h - 1;
		}
		c.hit(-10000, -10000, 20000, 20000, (button, mx, my) -> {
			session.dropdown(null);
			return null;
		});
		c.goldPanel(dx, dy, a[2], h, 0.96f);
		for (int i = 0; i < options.size(); i++) {
			String option = options.get(i);
			float oy = dy + 2 + i * optH;
			boolean selected = mode.is(option);
			if (selected) {
				c.rect(dx + 2, oy, a[2] - 4, optH, Theme.withAlpha(Theme.color(i * 0.05), 0x40));
			}
			if (c.hovered(dx + 2, oy, a[2] - 4, optH)) {
				c.rect(dx + 2, oy, a[2] - 4, optH, Theme.WHITE_1C);
			}
			c.text(option, dx + 6, oy + optH / 2, 8.5f, selected ? Theme.TEXT : Theme.WHITE_C8, Fonts.MEDIUM);
			c.hit(dx + 2, oy, a[2] - 4, optH, (button, mx, my) -> {
				mode.set(option);
				session.dropdown(null);
				return null;
			});
		}
	}
}
