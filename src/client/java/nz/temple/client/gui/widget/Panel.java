package nz.temple.client.gui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import nz.temple.anim.Spring;
import nz.temple.client.input.KeyNames;
import nz.temple.client.modules.client.HudModule;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.module.ModuleManager;
import nz.temple.setting.Setting;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class Panel {
	public interface PanelHost {
		ModuleManager modules();

		String searchTerm();

		Module settingsModule();

		Setting<?> spotlight();

		ToggleSplash splash();

		void toggle(Module m);

		void openSettings(Module m);

		void openSetting(Module m, Setting<?> s);

		void raise(Panel p);

		void save(Panel p);

		void searchRect(float[] rect);
	}

	private static final float WIN_W = Theme.MENU_WINDOW_W;
	private static final float HEADER = Theme.MENU_HEADER_H;
	private static final float ROW = Theme.MENU_ROW_H;
	private static final float RADIUS = Theme.MENU_RADIUS;
	private static final float TEXT = Theme.MENU_TEXT;
	private static final float SMALL = Theme.MENU_SMALL;
	private static final float HEADER_H = Theme.MENU_SECTION_H;
	private static final int FOCUS_RING = Theme.withAlpha(Theme.GOLD, 0xD0);
	private static final float HIT_ROW = Theme.MENU_SEARCH_HIT_H;
	private static final double SETTING_HITS_TTL = 0.25;

	public final Category category;
	public final String key;
	public double x;
	public double y;
	public boolean expanded = true;
	public final Spring open = new Spring(1, 320, 30);
	public float scroll;

	private List<Module> modules = List.of();
	private String modulesTerm;
	private int modulesFor = -1;
	private List<ModuleManager.SettingMatch> settingHits = List.of();
	private String settingHitsTerm;
	private double settingHitsAt = -1;
	private String count;
	private int countOn = -1;
	private int countAll = -1;
	private final Map<Module, MenuCanvas.Handler> rowHandlers = new IdentityHashMap<>();
	private PanelHost rowHandlersFor;

	public Panel(Category category, String key) {
		this.category = category;
		this.key = key;
	}

	public String title() {
		return category == null ? "Search" : category.displayName();
	}

	private static float clamp01(float v) {
		return Math.max(0, Math.min(1, v));
	}

	public static float width() {
		return WIN_W;
	}

	public static float headerHeight() {
		return HEADER;
	}

	public static float rowHeight() {
		return ROW;
	}

	public void clampTo(float designW, float designH) {
		x = Math.max(0, Math.min(Math.max(0, designW - WIN_W), x));
		y = Math.max(0, Math.min(Math.max(0, designH - HEADER), y));
	}

	private List<Module> modules(PanelHost host) {
		ModuleManager all = host.modules();
		String term = category == null ? host.searchTerm() : "";
		int count = all.all().size();
		if (modulesFor != count || !term.equals(modulesTerm)) {
			modules = category == null ? all.search(term) : all.inCategory(category);
			modulesTerm = term;
			modulesFor = count;
			settingHitsAt = -1;
		}
		return modules;
	}

	private List<ModuleManager.SettingMatch> settingHits(PanelHost host, double now) {
		if (category != null) {
			return List.of();
		}
		String term = host.searchTerm();
		if (settingHitsAt < 0 || !term.equals(settingHitsTerm) || now - settingHitsAt > SETTING_HITS_TTL) {
			settingHits = host.modules().searchSettings(term);
			settingHitsTerm = term;
			settingHitsAt = now;
		}
		return settingHits;
	}

	private int focusGroup() {
		return category == null ? -1 : category.ordinal();
	}

	private void scrollTo(Object item, List<Module> list, List<ModuleManager.SettingMatch> settingHits, float listH) {
		float rowTop;
		float rowH = ROW;
		int at = list.indexOf(item);
		if (at >= 0) {
			rowTop = 2 + at * ROW;
		} else {
			int hit = settingHits.indexOf(item);
			if (hit < 0) {
				return;
			}
			rowTop = (list.isEmpty() ? 0 : list.size() * ROW + 3) + HEADER_H + hit * HIT_ROW;
			rowH = HIT_ROW;
		}
		if (rowTop < scroll) {
			scroll = Math.max(0, rowTop - 2);
		} else if (rowTop + rowH > scroll + listH) {
			scroll = rowTop + rowH - listH + 2;
		}
	}

	public void draw(MenuCanvas c, PanelHost host, int index, boolean interactable) {
		Panel p = this;
		Ui ui = c.ui();
		float k = c.k();
		List<Module> list = modules(host);
		List<ModuleManager.SettingMatch> settingHits = settingHits(host, c.time());
		float x = (float) p.x;
		float y = (float) p.y;
		float full = Math.max(1, list.size()) * ROW + 4;
		if (!settingHits.isEmpty()) {
			full = (list.isEmpty() ? 0 : list.size() * ROW + 3) + HEADER_H + settingHits.size() * HIT_ROW + 4;
		}
		float listH = Math.min(full, Math.max(60, c.designH() - y - HEADER - 10));
		float open = clamp01(p.open.xf());
		float h = HEADER + listH * open;
		double offset = index * 0.12;
		ui.glass(x, y, WIN_W, h, RADIUS);
		c.window(x, y, WIN_W, h);
		if (category == null) {
			host.searchRect(new float[] {x, y, x + WIN_W, y + h});
		}
		c.icon(Icons.of(p.category), x + 13, y + HEADER / 2 - 1, 10, Theme.withAlpha(Theme.color(offset), 0xE6));
		c.text(p.title(), x + 22, y + HEADER / 2 + 0.5f, 10.5f, Theme.TEXT, Fonts.SEMIBOLD);
		int on = 0;
		for (Module m : list) {
			if (m.isEnabled() && !m.isAlwaysOn()) {
				on++;
			}
		}
		int all = p.category == null ? list.size() + settingHits.size() : list.size();
		if (p.count == null || on != p.countOn || all != p.countAll) {
			p.countOn = on;
			p.countAll = all;
			p.count = p.category == null ? String.valueOf(all) : on + "/" + all;
		}
		String count = p.count;
		c.text(count, x + WIN_W - 8 - c.tw(count, Fonts.MEDIUM, SMALL), y + HEADER / 2 + 0.5f, SMALL, Theme.TEXT_FAINT, Fonts.MEDIUM);
		if (open > 0.02) {
			c.accentLine(x + 6, y + HEADER - 1.5f, WIN_W - 12, offset);
		}
		if (interactable) {
			c.hit(x, y, WIN_W, HEADER, (button, mx, my) -> {
				if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
					p.expanded = !p.expanded;
					p.open.target = p.expanded ? 1 : 0;
					host.save(p);
					return null;
				}
				if (p.category != null) {
					host.raise(p);
				}
				double ox = mx - p.x;
				double oy = my - p.y;
				return new MenuCanvas.Drag() {
					public void move(double dx, double dy) {
						p.x = Math.max(20 - WIN_W, Math.min(c.designW() - 20, dx - ox));
						p.y = Math.max(0, Math.min(c.designH() - HEADER, dy - oy));
					}

					public void release() {
						host.save(p);
					}
				};
			});
		}
		if (open < 0.02) {
			return;
		}
		float top = y + HEADER;
		Object reveal = interactable ? c.focus().reveal() : null;
		if (reveal != null) {
			scrollTo(reveal, list, settingHits, listH);
		}
		p.scroll = Math.max(0, Math.min(p.scroll, full - listH));
		c.clip(x, top, x + WIN_W, y + h);
		if (list.isEmpty() && settingHits.isEmpty()) {
			c.text(p.category == null ? "No matches" : "Empty", x + 9, top + 2 + ROW / 2, TEXT, Theme.TEXT_GHOST, Fonts.MEDIUM);
		}
		for (int i = 0; i < list.size(); i++) {
			float ry = top + 2 + i * ROW - p.scroll;
			Module m = list.get(i);
			if (interactable) {
				c.focus().add(m, focusGroup());
			}
			if (ry + ROW < top || ry > y + h) {
				continue;
			}
			boolean active = m.isEnabled() && !m.isAlwaysOn();
			int accent = Theme.color(offset + i * 0.04);
			boolean switchRow = m instanceof nz.temple.client.modules.client.AllLegit;
			if (!switchRow) {
				host.splash().draw(c, m, active, accent, x + 3, ry + 0.5f, WIN_W - 6, ROW - 1);
			}
			if (c.focus().isFocused(m)) {
				ui.ring(x + 3, ry + 0.5f, WIN_W - 6, ROW - 1, (ROW - 1) / 2, 1f, FOCUS_RING);
			}
			if (host.settingsModule() == m) {
				ui.ring(x + 3, ry + 0.5f, WIN_W - 6, ROW - 1, (ROW - 1) / 2, 0.75f, Theme.OUTLINE);
			}
			if (interactable && c.hovered(x + 3, ry, WIN_W - 6, ROW)) {
				ui.fill(x + 3, ry + 0.5f, WIN_W - 6, ROW - 1, (ROW - 1) / 2, Theme.HOVER);
				c.hover(m, m.name(), m.description() + (m instanceof HudModule ? "  Right-click to edit the HUD layout."
						: m.isAlwaysOn() ? "" : "  Left-click toggles, right-click opens settings."));
			}
			float rightEdge = x + WIN_W - 8;
			if (switchRow) {
				c.toggleSwitch(m, rightEdge - 18, ry + ROW / 2, active);
				rightEdge -= 18 + 4;
			}
			if (m.keybind().isBound()) {
				String key = KeyNames.name(m.keybind().get());
				float kw = c.tw(key, Fonts.MEDIUM, 7.5f);
				c.text(key, rightEdge - kw, ry + ROW / 2, 7.5f, Theme.TEXT_GHOST, Fonts.MEDIUM);
				rightEdge -= kw + 4;
			}
			String name = c.ellipsize(m.name(), Fonts.MEDIUM, TEXT, rightEdge - x - 10);
			c.text(name, x + 9, ry + ROW / 2, TEXT, active || m.isAlwaysOn() ? Theme.TEXT : Theme.TEXT_DIM, Fonts.MEDIUM);
			if (interactable) {
				c.hit(x + 3, ry, WIN_W - 6, ROW, rowHandler(host, m));
			}
		}
		if (!settingHits.isEmpty()) {
			drawSettingHits(c, host, settingHits, x, top + (list.isEmpty() ? 0 : list.size() * ROW + 3) - p.scroll, top, y + h,
					interactable);
		}
		c.unclip();
	}

	private MenuCanvas.Handler rowHandler(PanelHost host, Module m) {
		if (host != rowHandlersFor) {
			rowHandlers.clear();
			rowHandlersFor = host;
		}
		MenuCanvas.Handler handler = rowHandlers.get(m);
		if (handler == null) {
			handler = (button, mx, my) -> {
				if (button == InputConstants.MOUSE_BUTTON_LEFT && !m.isAlwaysOn()) {
					host.toggle(m);
				} else if (button == InputConstants.MOUSE_BUTTON_LEFT || button == InputConstants.MOUSE_BUTTON_RIGHT) {
					host.openSettings(m);
				}
				return null;
			};
			rowHandlers.put(m, handler);
		}
		return handler;
	}

	private void drawSettingHits(MenuCanvas c, PanelHost host, List<ModuleManager.SettingMatch> hits, float x, float startY,
			float top, float bottom, boolean interactable) {
		Ui ui = c.ui();
		float k = c.k();
		int gold = Theme.rgb(Theme.GOLD);
		if (startY + HEADER_H >= top && startY <= bottom) {
			String caps = "SETTINGS";
			float size = 6.5f;
			float cy = startY + HEADER_H / 2 + 1;
			c.text(caps, x + 9, cy, size, (0xD0 << 24) | gold, Fonts.SEMIBOLD);
			float lineX = x + 9 + c.tw(caps, Fonts.SEMIBOLD, size) + 5;
			c.rect(lineX, cy, x + WIN_W - 9 - lineX, 1f / k, (0x40 << 24) | gold);
		}
		for (int i = 0; i < hits.size(); i++) {
			float ry = startY + HEADER_H + i * HIT_ROW;
			ModuleManager.SettingMatch hit = hits.get(i);
			if (interactable) {
				c.focus().add(hit, focusGroup());
			}
			if (ry + HIT_ROW < top || ry > bottom) {
				continue;
			}
			if (c.focus().isFocused(hit)) {
				ui.ring(x + 3, ry + 0.5f, WIN_W - 6, HIT_ROW - 1, 7, 1f, FOCUS_RING);
			}
			Module m = hit.module();
			Setting<?> s = hit.setting();
			boolean open = host.settingsModule() == m && host.spotlight() == s;
			boolean over = interactable && c.hovered(x + 3, ry, WIN_W - 6, HIT_ROW);
			if (open || over) {
				ui.fill(x + 3, ry + 0.5f, WIN_W - 6, HIT_ROW - 1, 7, ((open ? 0x24 : 0x18) << 24) | gold);
			}
			if (open) {
				ui.ring(x + 3, ry + 0.5f, WIN_W - 6, HIT_ROW - 1, 7, 0.75f, (0x80 << 24) | gold);
			}
			if (over) {
				c.hover(s, s.name() + "  ·  " + m.name(), (s.description().isEmpty() ? "" : s.description() + "  ")
						+ "Click to open it in " + m.name() + ".");
			}
			c.icon(Icons.Icon.SLIDERS, x + 13, ry + HIT_ROW / 2, 8, (0xE6 << 24) | gold);
			float room = WIN_W - 20 - 8;
			c.text(c.ellipsize(s.name(), Fonts.MEDIUM, TEXT, room), x + 20, ry + 7, TEXT, Theme.GOLD_TEXT, Fonts.MEDIUM);
			c.text(c.ellipsize(m.name(), Fonts.MEDIUM, 7, room), x + 20, ry + 15.8f, 7, Theme.TEXT_PALE, Fonts.MEDIUM);
			if (interactable) {
				c.hit(x + 3, ry, WIN_W - 6, HIT_ROW, (button, mx, my) -> {
					if (button == InputConstants.MOUSE_BUTTON_LEFT || button == InputConstants.MOUSE_BUTTON_RIGHT) {
						host.openSetting(m, s);
					}
					return null;
				});
			}
		}
	}
}
