package nz.temple.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import nz.temple.TempleNz;
import nz.temple.anim.Spring;
import nz.temple.client.TempleNzClient;
import nz.temple.client.gui.popup.ConfirmDialog;
import nz.temple.client.gui.popup.ThemePopup;
import nz.temple.client.gui.widget.EntityPicker;
import nz.temple.client.gui.widget.HudEditToolbar;
import nz.temple.client.gui.widget.MenuCanvas;
import nz.temple.client.gui.widget.Panel;
import nz.temple.client.gui.widget.SettingsPane;
import nz.temple.client.gui.widget.SettingWidgets;
import nz.temple.client.gui.widget.SettingsSession;
import nz.temple.client.gui.widget.TextInput;
import nz.temple.client.gui.widget.ToggleSplash;
import nz.temple.client.input.KeyNames;
import nz.temple.client.modules.client.MenuModule;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.MenuScene;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.client.render.UiScale;
import nz.temple.config.ConfigManager;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.module.ModuleManager;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.EntitySelection;
import nz.temple.setting.KeybindSetting;
import nz.temple.setting.Setting;
import nz.temple.ui.FieldView;
import nz.temple.ui.FocusOrder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleSupplier;
import java.util.function.ToDoubleFunction;

public final class TempleScreen extends Screen {
	private static final float TEXT = Theme.MENU_TEXT;
	private static final float SMALL = Theme.MENU_SMALL;

	private final ModuleManager modules;
	private final ConfigManager config;
	private final Ui ui;
	private final MenuCanvas c;
	private final DoubleSupplier menuScale;
	private final Screen returnScreen;
	private final List<Panel> panels = new ArrayList<>();
	private final List<Spring> springs = new ArrayList<>();
	private final Panel searchPanel = new Panel(null, "search");
	private final TextInput search = new TextInput(200, false);
	private final Spring appear = new Spring(0, 260, 24);
	private final Spring focus = new Spring(0, 300, 30);
	private final ToggleSplash splash = new ToggleSplash();
	private final SettingsSession session = new SettingsSession();
	private final java.util.function.Consumer<Module> toggleListener = this::onToggle;
	private static final Map<String, Float> lastScroll = new java.util.HashMap<>();
	private boolean restored;
	private GuiGraphicsExtractor g;
	private boolean closing;
	private boolean closeScheduled;
	private long lastNanos = System.nanoTime();
	private double time;
	private float base = 1;
	private float k = 1;
	private float tx;
	private float ty;
	private double mouseX;
	private double mouseY;
	private MenuCanvas.Drag activeDrag;
	private boolean draggingHud;
	private boolean editHud;
	private final Spring hudEdit = new Spring(0, 300, 30);
	private final Spring searchFocus = new Spring(0, 300, 30);
	private float[] searchRect;
	private boolean searchFocused;
	private final ConfirmDialog confirm;
	private final ThemePopup themePopup;

	private boolean swallowChar;
	private final SettingsPane pane;
	private final EntityPicker picker;
	private final HudEditToolbar hudToolbar;
	private final Host host = new Host();

	public TempleScreen(ModuleManager modules, ConfigManager config, Ui ui, DoubleSupplier menuScale,
			Screen returnScreen) {
		super(Component.literal(TempleNz.NAME));
		this.modules = modules;
		this.config = config;
		this.ui = ui;
		this.c = new MenuCanvas(ui);
		this.confirm = new ConfirmDialog(c);
		this.themePopup = new ThemePopup(c, modules);
		this.pane = new SettingsPane(c, config, session, host);
		this.picker = new EntityPicker(c, session);
		this.hudToolbar = new HudEditToolbar(c);
		this.menuScale = menuScale;
		this.returnScreen = returnScreen;
		for (Category category : Category.values()) {
			panels.add(new Panel(category, category.name().toLowerCase(Locale.ROOT)));
		}
		appear.target = 1;
		modules.addToggleListener(toggleListener);
	}

	private final class Host implements Panel.PanelHost, SettingsPane.Host {
		@Override
		public MenuCanvas canvas() {
			return c;
		}

		@Override
		public ModuleManager modules() {
			return modules;
		}

		@Override
		public String searchTerm() {
			return search.text();
		}

		@Override
		public Module settingsModule() {
			return pane.module();
		}

		@Override
		public Setting<?> spotlight() {
			return pane.spotlight();
		}

		@Override
		public ToggleSplash splash() {
			return splash;
		}

		@Override
		public void toggle(Module m) {
			toggleWithConfirm(m);
		}

		@Override
		public void toggle(BoolSetting setting) {
			toggleWithConfirm(setting);
		}

		@Override
		public void toggleModule(Module m) {
			toggleWithConfirm(m);
		}

		@Override
		public void openSettings(Module m) {
			TempleScreen.this.openSettings(m);
		}

		@Override
		public void openSetting(Module m, Setting<?> s) {
			TempleScreen.this.openSetting(m, s);
		}

		@Override
		public void openPicker(EntitySelection selection) {
			picker.open(selection, pane.x(), pane.y(), SettingsPane.width());
		}

		@Override
		public void closed() {
			picker.close();
		}

		@Override
		public void hover(Object key, String title, String help) {
			c.hover(key, title, help);
		}

		@Override
		public void raise(Panel p) {
			panels.remove(p);
			panels.add(p);
		}

		@Override
		public void save(Panel p) {
			savePanel(p);
		}

		@Override
		public void searchRect(float[] rect) {
			searchRect = rect;
		}
	}

	private void onToggle(Module m) {
		if (!m.isAlwaysOn()) {
			splash.toggled(m);
			boolean now = m.isEnabled();
			nz.temple.setting.SettingHistory.record(m, m.name() + (now ? " on" : " off"),
					() -> m.setEnabled(!now), () -> m.setEnabled(now));
		}
	}

	private float baseScale() {
		return (float) (menuScale.getAsDouble() / 0.65) * UiScale.factor();
	}

	@Override
	protected void init() {
		base = baseScale();
		float dw = width / base;
		float dh = height / base;
		float x = 8;
		int column = 0;
		float[] bottoms = new float[panels.size()];
		java.util.Arrays.fill(bottoms, 34 - 12);
		for (Panel p : panels) {
			if (x + Panel.width() > dw - 4 && column > 0) {
				x = 8;
				column = 0;
			}
			float y = Math.min(bottoms[column] + 12, Math.max(34, dh - Panel.headerHeight() - 90));
			p.x = config.getExtra("gui." + p.key + ".x", x);
			p.y = config.getExtra("gui." + p.key + ".y", y);
			p.expanded = config.getExtra("gui." + p.key + ".open", 1) == 1;
			p.open.snap(p.expanded ? 1 : 0);
			float full = Math.max(1, modules.inCategory(p.category).size()) * Panel.rowHeight() + 4;
			bottoms[column] = y + Panel.headerHeight() + Math.min(full, Math.max(60, dh - y - Panel.headerHeight() - 10));
			x += Panel.width() + 6;
			column++;
		}
		for (Panel p : panels) {
			if (Double.isNaN(config.getExtra("gui." + p.key + ".x", Double.NaN)) && p.category == Category.COSMETICS) {
				Panel client = panels.stream().filter(o -> o.category == Category.CLIENT).findFirst().orElse(null);
				if (client != null && !Double.isNaN(config.getExtra("gui." + client.key + ".x", Double.NaN))) {
					p.x = client.x;
					p.y = client.y + Panel.headerHeight() + modules.inCategory(Category.CLIENT).size() * Panel.rowHeight() + 16;
				}
			}
		}
		for (Panel p : panels) {
			p.clampTo(dw, dh);
		}
		searchPanel.x = (dw - Panel.width()) / 2;
		searchPanel.y = 30;
	}

	@Override
	public void added() {
		ui.glassRenderer().reseed();
		nz.temple.setting.SettingHistory.start();
		nz.temple.client.compat.Input.startTyping(this);
	}

	@Override
	public void removed() {
		if (!popupOnly) {
			for (Panel p : panels) {
				lastScroll.put(p.key, p.scroll);
			}
			pane.remember();
		}
		ui.setMask(List.of(), 1);
		modules.removeToggleListener(toggleListener);
		nz.temple.setting.SettingHistory.stop();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mx, int my, float delta) {
		if (minecraft.level == null) {
			String theme = MenuModule.theme();
			if (theme == null || "Default".equals(theme)) {
				super.extractBackground(graphics, mx, my, delta);
			} else {
				MenuScene.pointer(mx, my);
				MenuScene.draw(graphics, theme, graphics.guiWidth(), graphics.guiHeight());
			}
		}
	}

	private void close() {
		if (!closing) {
			closing = true;
			appear.target = 0;
			session.stopListening();
			session.dropdown(null);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mx, int my, float delta) {
		long now = System.nanoTime();
		double elapsed = Math.min((now - lastNanos) / 1e9, 0.5);
		lastNanos = now;
		time += elapsed;
		if (!restored) {
			restored = true;
			if (!popupOnly) {
				for (Panel p : panels) {
					p.scroll = lastScroll.getOrDefault(p.key, 0f);
				}
				pane.restoreLast(modules);
			}
		}
		focus.target = (pane.isOpen() || picker.isOpen()) ? 1 : 0;
		springs.clear();
		springs.add(appear);
		springs.add(focus);
		for (Panel p : panels) {
			springs.add(p.open);
		}
		springs.add(searchPanel.open);
		hudEdit.target = editHud ? 1 : 0;
		springs.add(hudEdit);
		searchFocus.target = search.isEmpty() ? 0 : 1;
		springs.add(searchFocus);
		Spring.advance(elapsed, springs);
		splash.expire();
		if (closing && appear.x < 0.08 && !closeScheduled) {
			closeScheduled = true;
			minecraft.execute(() -> minecraft.gui.setScreen(returnScreen));
		}

		g = graphics;
		base = baseScale();
		float a = clamp01(appear.xf());
		k = base * (0.94f + 0.06f * a);
		tx = width / 2f - (width / 2f / base) * k;
		ty = height / 2f - (height / 2f / base) * k;
		mouseX = (mx - tx) / k;
		mouseY = (my - ty) / k;
		c.begin(graphics, k, time, mouseX, mouseY, width / base, height / base);

		ui.begin(graphics);
		ui.glassRenderer().placeLayer(graphics);
		ui.transform(tx, ty, k, k);
		ui.alpha(a);

		float edit = clamp01(hudEdit.xf());
		float focused = clamp01(focus.xf());
		float searching = clamp01(searchFocus.xf());
		float dim = (1 - 0.6f * focused) * (1 - edit);
		boolean interactable = focus.x < 0.5 && !editHud && !themePopup.isOpen();
		c.occlusion().clear();
		if (pane.isOpen() && pane.rect() != null && edit < 0.98f) {
			c.occlusion().add(pane.rect());
		}
		if (picker.isOpen() && picker.rect() != null && edit < 0.98f) {
			c.occlusion().add(picker.rect());
		}
		boolean showSearch = !search.isEmpty() && searchRect != null;
		if (showSearch) {
			c.occlusion().add(searchRect);
		}
		ui.alpha(a * dim * (1 - 0.6f * searching));
		if (dim > 0.05f && !popupOnly) {
			drawThemeButton(interactable);
			StreamproofButton.draw(c, ui, modules, interactable, 30);
			if (minecraft.level != null && minecraft.player != null) {
				drawCornerButton(interactable, 53, Icons.Icon.MAP, "map", "Map",
						"The world you have explored, your path and your waypoints. Zoom as far as you like.",
						() -> minecraft.gui.setScreen(new MapScreen(this)));
			}
		}
		for (int i = 0; i < panels.size() && !popupOnly; i++) {
			panels.get(i).draw(c, host, panels.get(i).category.ordinal(), interactable);
		}
		c.occlusion().remove(searchRect);
		if (searching > 0.01f && edit < 0.98f) {
			ui.alpha(a * (1 - edit));
			ui.sheet(Math.round(0x8C * searching * (1 - focused)) << 24);
		}
		ui.alpha(a * dim);
		if (!search.isEmpty()) {
			searchPanel.draw(c, host, 0, interactable);
		} else {
			searchRect = null;
		}
		if (edit < 0.98f && !popupOnly) {
			ui.alpha(a * (1 - edit) * (1 - 0.6f * focused));
			drawSearchBar();
		}
		if (focused > 0.01f && edit < 0.98f) {
			ui.alpha(a * (1 - edit));
			ui.sheet(Math.round(0x8C * focused) << 24);
		}
		ui.alpha(a * (1 - edit));
		c.occlusion().remove(pane.rect());
		if (pane.isOpen() && edit < 0.98f) {
			pane.draw();
		}
		c.occlusion().clear();
		if (picker.isOpen() && edit < 0.98f) {
			picker.draw();
		}
		ui.alpha(a);
		graphics.nextStratum();
		if (session.dropdown() != null) {
			pane.drawDropdown();
		}
		if (editHud) {
			c.clearHits();
		}
		if (edit > 0.02f) {
			hudToolbar.draw(edit, editHud, this::exitHudEdit, () -> {
				if (TempleNzClient.hud() != null) {
					TempleNzClient.hud().resetLayout();
				}
			});
		}
		if (editHud) {
		} else if (confirm.isOpen()) {
			confirm.draw();
		} else if (themePopup.isOpen()) {
			themePopup.draw();
		} else if (popupOnly) {
			popupOnly = false;
			minecraft.execute(() -> minecraft.gui.setScreen(returnScreen));
		} else {
			c.tooltip().draw(c, activeDrag != null || session.dropdown() != null);
		}
		ui.setMask(editHud ? List.of() : c.windows(), editHud ? 1 : 1 - 0.7f * focused);
		ui.resetTransform();
		ui.alpha(1);
		super.extractRenderState(graphics, mx, my, delta);
	}

	private void drawSearchBar() {
		float w = 180;
		float h = 18;
		float x = (c.designW() - w) / 2;
		float y = 7;
		c.window(x - 2 * (h + 5), y, w + 2 * (h + 5), h);
		styleButton(x - 2 * (h + 5), y, h);
		editHudButton(x - h - 5, y, h);
		ui.glass(x, y, w, h, 9);
		String t = search.text();
		boolean empty = t.isEmpty();
		boolean focusedBar = (searchFocused || !empty) && !picker.isOpen() && session.editing() == null;
		if (focusedBar) {
			ui.ring(x, y, w, h, 9, Math.max(0.6f, 1f / k), Theme.withAlpha(Theme.GOLD, 0x70));
		}
		float cy = y + h / 2;
		float lx = x + 9;
		c.icon(Icons.Icon.SEARCH, x + 10, cy - 0.8f, 9, empty ? Theme.TEXT_PALE : Theme.TEXT_SOFT);
		lx += 9;
		String count = empty ? null : (modules.search(t).size() + modules.searchSettings(t).size()) + " found";
		ToDoubleFunction<String> measure = s -> c.tw(s, Fonts.MEDIUM, TEXT);
		FieldView.Window window = search.view().follow(t, search.caret(), measure, w - 27 - (count == null ? 0 : c.tw(count, Fonts.MEDIUM, SMALL) + 8));
		search.drewLine(lx, window, measure);
		c.text(empty ? "Type to search " + modules.all().size() + " modules" : window.text(), lx, cy, TEXT, empty ? Theme.TEXT_PALE : Theme.TEXT, Fonts.MEDIUM);
		if (focusedBar && (time % 1.0) < 0.55) {
			c.rect(lx + (empty ? -1 : c.tw(window.text().substring(0, window.caret()), Fonts.MEDIUM, TEXT) + 1), cy - 5, 1f / k * 1.2f, 10, Theme.TEXT_SOFT);
		}
		if (!empty) {
			c.text(count, x + w - 9 - c.tw(count, Fonts.MEDIUM, SMALL), cy, SMALL, Theme.TEXT_FAINT, Fonts.MEDIUM);
		}
		c.hit(x, y, w, h, (button, mx, my) -> {
			searchFocused = true;
			if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
				search.clear();
			} else {
				search.place(mx, my);
			}
			return null;
		});
	}

	private void styleButton(float x, float y, float size) {
		boolean over = c.hovered(x, y, size, size) && !confirm.isOpen();
		ui.glass(x, y, size, size, size / 2);
		float glow = c.hoverEase("style-button", over);
		if (glow > 0.02f) {
			ui.fill(x, y, size, size, size / 2, (Math.round(0x30 * glow) << 24) | Theme.rgb(Theme.GOLD));
		}
		if (over) {
			c.hover("menu-style", "Dark look", "Switches to the dark look: the simple menu (plain panels, a module list and settings side by side) and the "
					+ "dark HUD. Its own button brings back the glass look.");
		}
		int colour = over ? Theme.GOLD_LIGHT : Theme.TEXT_SOFT;
		float cx = x + size / 2;
		float cy = y + size / 2;
		float line = Math.max(0.7f, 1.1f / k);
		ui.ring(cx - 5, cy - 4.5f, 6.5f, 5.5f, 1.6f, line, colour);
		ui.fill(cx - 1.5f, cy - 1, 6.5f, 5.5f, 1.6f, colour);
		c.hit(x, y, size, size, (button, mx, my) -> {
			MenuModule.toggleStyle();
			minecraft.execute(() -> nz.temple.client.TempleNzClient.openMenu(returnScreen));
			return null;
		});
	}

	private void editHudButton(float x, float y, float size) {
		boolean inWorld = minecraft.level != null && minecraft.player != null;
		boolean over = c.hovered(x, y, size, size) && !confirm.isOpen();
		ui.glass(x, y, size, size, size / 2);
		float glow = c.hoverEase("edit-hud-button", over && inWorld);
		if (glow > 0.02f) {
			ui.fill(x, y, size, size, size / 2, (Math.round(0x30 * glow) << 24) | Theme.rgb(Theme.GOLD));
		}
		if (over) {
			c.hover("edit-hud", "Edit HUD", inWorld ? "Drag the HUD widgets to move them and scroll over one to make it bigger or smaller."
					: "Join a world first: the HUD is only drawn in game.");
		}
		c.icon(Icons.Icon.LAYOUT, x + size / 2, y + size / 2, 10, !inWorld ? Theme.TEXT_TRACE : over ? Theme.GOLD_LIGHT : Theme.TEXT_SOFT);
		c.hit(x, y, size, size, (button, mx, my) -> {
			startHudEdit();
			return null;
		});
	}

	private boolean popupOnly;

	public void popupOnly(String kind) {
		popupOnly = true;
		switch (kind) {
			case "themes" -> themePopup.open();
			default -> themePopup.open();
		}
	}

	private void drawCornerButton(boolean interactable, float x, Icons.Icon glyph, String id, String title, String help, Runnable action) {
		float size = 18;
		float y = 7;
		boolean over = interactable && c.hovered(x, y, size, size);
		float glow = c.hoverEase(id, over);
		ui.glass(x, y, size, size, size / 2);
		if (glow > 0.02f) {
			ui.fill(x, y, size, size, size / 2, (Math.round(0x30 * glow) << 24) | Theme.rgb(Theme.GOLD));
		}
		c.icon(glyph, x + size / 2, y + size / 2, 10, over ? Theme.GOLD_LIGHT : Theme.TEXT_SOFT);
		if (over) {
			c.hover(id, title, help);
		}
		if (interactable) {
			c.hit(x, y, size, size, (button, mx, my) -> {
				minecraft.execute(action);
				return null;
			});
		}
	}

	private void drawThemeButton(boolean interactable) {
		float size = 18;
		float x = 7;
		float y = 7;
		boolean over = interactable && c.hovered(x, y, size, size);
		float glow = c.hoverEase("theme-button", over);
		int accent = Theme.rgb(Theme.primary());
		ui.glass(x, y, size, size, size / 2);
		ui.fill(x + 2, y + 2, size - 4, size - 4, (size - 4) / 2, (Math.round(0x2E + 0x22 * glow) << 24) | accent);
		c.icon(Icons.Icon.PALETTE, x + size / 2, y + size / 2, 10.5f, over ? Theme.TEXT : Theme.OPAQUE | accent);
		if (over) {
			c.hover("themes", "Theme", "Pick your config's colours: the HUD, every effect and every colour setting you have not "
					+ "set yourself follow it.");
		}
		if (interactable) {
			c.hit(x, y, size, size, (button, mx, my) -> {
				themePopup.open();
				session.dropdown(null);
				session.edit(null);
				searchFocused = false;
				return null;
			});
		}
	}

	private void toggleWithConfirm(Module m) {
		if (m.isEnabled() && m.disableWarning() != null) {
			confirm.show("Turn off " + m.name() + "?", m.disableWarning(), "Turn it off", 0x33FF453A, "Keep on",
					() -> m.setEnabled(false));
			return;
		}
		m.toggle();
		nz.temple.client.audio.UiSounds.toggle(m.isEnabled());
	}

	private void toggleWithConfirm(BoolSetting b) {
		if (!b.get() && b.enableWarning() != null) {
			confirm.show("Turn on " + b.name() + "?", b.enableWarning(), "Turn it on", Theme.GOLD_WASH, "Cancel", () -> {
				b.set(true);
				nz.temple.client.audio.UiSounds.toggle(true);
			});
			return;
		}
		b.toggle();
		nz.temple.client.audio.UiSounds.toggle(b.get());
	}

	private void openSettings(Module m) {
		pane.toggle(m);
		picker.close();
	}

	private void closeSettings() {
		pane.close();
		picker.close();
	}

	private void openSetting(Module m, Setting<?> s) {
		boolean other = pane.module() != m;
		pane.jumpTo(m, s);
		if (other) {
			picker.close();
		}
	}

	private void savePanel(Panel p) {
		if (p.category == null) {
			return;
		}
		config.putExtra("gui." + p.key + ".x", p.x);
		config.putExtra("gui." + p.key + ".y", p.y);
		config.putExtra("gui." + p.key + ".open", p.expanded ? 1 : 0);
	}

	public void editHud() {
		startHudEdit();
	}

	public void showSettings(Module m) {
		if (pane.module() != m) {
			openSettings(m);
		}
	}

	public boolean isEditingHud() {
		return editHud;
	}

	private void startHudEdit() {
		session.dropdown(null);
		session.stopListening();
		session.edit(null);
		if (minecraft.level == null || minecraft.player == null) {
			if (TempleNzClient.notifications() != null) {
				TempleNzClient.notifications().info("Edit HUD", "join a world first, the HUD is only drawn in game");
			}
			return;
		}
		editHud = true;
	}

	private void exitHudEdit() {
		editHud = false;
		if (MenuModule.simpleMenu()) {
			minecraft.execute(() -> TempleNzClient.openMenu(returnScreen));
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (closing) {
			return true;
		}
		if (session.listening() != null && KeyNames.bindable(e.button())) {
			session.listening().set(KeyNames.mouse(e.button()));
			session.stopListening();
			return true;
		}
		double mx = (e.x() - tx) / k;
		double my = (e.y() - ty) / k;
		searchFocused = false;
		c.focus().hide();
		MenuCanvas.Hit hit = c.hitAt(mx, my);
		if (hit != null) {
			activeDrag = hit.handler().press(e.button(), mx, my);
			if (activeDrag == null) {
				nz.temple.client.audio.UiSounds.tap();
			}
			return true;
		}
		session.stopListening();
		if (editHud && TempleNzClient.hud() != null && e.button() == InputConstants.MOUSE_BUTTON_LEFT && TempleNzClient.hud().press(e.x(), e.y())) {
			draggingHud = true;
			return true;
		}
		if (e.button() == InputConstants.MOUSE_BUTTON_LEFT && pane.isOpen() && !editHud && !inside(pane.rect(), mx, my)
				&& !(picker.isOpen() && inside(picker.rect(), mx, my))) {
			closeSettings();
		}
		return true;
	}

	private static boolean inside(float[] r, double x, double y) {
		return r != null && x >= r[0] && x <= r[2] && y >= r[1] && y <= r[3];
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (draggingHud) {
			TempleNzClient.hud().drag(e.x(), e.y());
		} else if (activeDrag != null) {
			activeDrag.move((e.x() - tx) / k, (e.y() - ty) / k);
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (draggingHud) {
			TempleNzClient.hud().release();
			draggingHud = false;
		}
		if (activeDrag != null) {
			activeDrag.release();
			activeDrag = null;
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		double mx = (x - tx) / k;
		double my = (y - ty) / k;
		float amount = (float) (-scrollY * 30);
		if (editHud) {
			if (TempleNzClient.hud() != null && scrollY != 0) {
				TempleNzClient.hud().scroll(x, y, scrollY);
			}
			return true;
		}
		if (picker.isOpen() && picker.overScrollArea(mx, my)) {
			picker.scrollBy(amount);
			return true;
		}
		if (pane.overScrollArea(mx, my)) {
			pane.scrollBy(amount);
			return true;
		}
		if (!search.isEmpty() && mx >= searchPanel.x && mx <= searchPanel.x + Panel.width() && my >= searchPanel.y) {
			searchPanel.scroll += amount;
			return true;
		}
		for (int i = panels.size() - 1; i >= 0; i--) {
			Panel p = panels.get(i);
			if (mx >= p.x && mx <= p.x + Panel.width() && my >= p.y) {
				p.scroll += amount;
				return true;
			}
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int key = e.key();
		boolean ctrl = (e.modifiers() & InputConstants.MOD_CONTROL) != 0;
		swallowChar = false;
		if (session.listening() != null) {
			swallowChar = true;
			if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_BACKSPACE || key == InputConstants.KEY_DELETE) {
				session.listening().set(KeybindSetting.NONE);
			} else if (!TempleNzClient.isMenuKey(e)) {
				session.listening().set(key);
			}
			session.stopListening();
			return true;
		}
		if (session.editKey(key, ctrl, minecraft.keyboardHandler::getClipboard)) {
			return true;
		}
		if (themePopup.isOpen()) {
			themePopup.key(key);
			return true;
		}
		if (ctrl && (key == InputConstants.KEY_Z || key == InputConstants.KEY_Y) && !confirm.isOpen()) {
			boolean redo = key == InputConstants.KEY_Y || (e.modifiers() & InputConstants.MOD_SHIFT) != 0;
			String label = redo ? nz.temple.setting.SettingHistory.redo() : nz.temple.setting.SettingHistory.undo();
			session.colors().forgetAll();
			session.dropdown(null);
			if (TempleNzClient.notifications() != null) {
				TempleNzClient.notifications().info(redo ? "Redo" : "Undo", label == null ? "nothing to " + (redo ? "redo" : "undo") : label);
			}
			return true;
		}
		if (editHud) {
			if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER
					|| TempleNzClient.isMenuKey(e)) {
				exitHudEdit();
			} else if (TempleNzClient.hud() != null && (key == InputConstants.KEY_EQUALS || key == InputConstants.KEY_ADD
					|| key == InputConstants.KEY_MINUS || key == nz.temple.client.compat.Input.KEY_NUMPAD_SUBTRACT)) {
				double scale = minecraft.getWindow().getGuiScale();
				String id = TempleNzClient.hud().widgetAt(minecraft.mouseHandler.xpos() / scale, minecraft.mouseHandler.ypos() / scale);
				if (id != null) {
					TempleNzClient.hud().resize(id, key == InputConstants.KEY_MINUS || key == nz.temple.client.compat.Input.KEY_NUMPAD_SUBTRACT ? -0.1f : 0.1f);
				}
			}
			return true;
		}
		if (TempleNzClient.isMenuKey(e)) {
			close();
			return true;
		}
		if (key == InputConstants.KEY_ESCAPE) {
			if (confirm.isOpen()) {
				confirm.close();
			} else if (session.dropdown() != null) {
				session.dropdown(null);
			} else if (session.colorOpen() != null) {
				session.colorOpen(null);
			} else if (picker.isOpen()) {
				picker.close();
			} else if (pane.isOpen()) {
				closeSettings();
			} else if (!search.isEmpty()) {
				search.clear();
			} else {
				close();
			}
			return true;
		}
		if (picker.isOpen() ? picker.key(key, ctrl) : !search.isEmpty() && search.key(key, ctrl) != TextInput.Result.IGNORED) {
			return true;
		}
		if (!picker.isOpen() && navigate(key, ctrl, (e.modifiers() & InputConstants.MOD_SHIFT) != 0)) {
			return true;
		}
		if (key == InputConstants.KEY_BACKSPACE) {
			return true;
		}
		if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) && !picker.isOpen() && !search.isEmpty()) {
			List<Module> found = modules.search(search.text());
			if (!found.isEmpty()) {
				Module first = found.get(0);
				if (first.isAlwaysOn() || ctrl) {
					openSettings(first);
				} else {
					first.toggle();
				}
			} else {
				List<nz.temple.module.ModuleManager.SettingMatch> settings = modules.searchSettings(search.text());
				if (!settings.isEmpty()) {
					openSetting(settings.get(0).module(), settings.get(0).setting());
				}
			}
			return true;
		}
		return true;
	}

	private boolean navigate(int key, boolean ctrl, boolean shift) {
		FocusOrder<Object> focus = c.focus();
		boolean enter = key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER;
		if (session.dropdown() != null) {
			if (key == InputConstants.KEY_UP || key == InputConstants.KEY_LEFT || key == InputConstants.KEY_DOWN || key == InputConstants.KEY_RIGHT) {
				SettingWidgets.adjust(session.dropdown(), key == InputConstants.KEY_UP || key == InputConstants.KEY_LEFT ? -1 : 1, false);
				return true;
			}
			if (enter || key == InputConstants.KEY_SPACE) {
				session.dropdown(null);
				swallowChar = key == InputConstants.KEY_SPACE;
				return true;
			}
			return false;
		}
		switch (key) {
			case InputConstants.KEY_TAB -> focus.step(shift ? -1 : 1);
			case InputConstants.KEY_DOWN -> focus.stepInGroup(1);
			case InputConstants.KEY_UP -> focus.stepInGroup(-1);
			case InputConstants.KEY_HOME -> focus.edge(false);
			case InputConstants.KEY_END -> focus.edge(true);
			case InputConstants.KEY_LEFT, InputConstants.KEY_RIGHT -> {
				int direction = key == InputConstants.KEY_RIGHT ? 1 : -1;
				if (!(focus.visible() && pane.adjustFocused(direction, shift))) {
					focus.stepGroup(direction);
				}
			}
			case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER, InputConstants.KEY_SPACE -> {
				if (!focus.visible() || key == InputConstants.KEY_SPACE && !search.isEmpty()) {
					return false;
				}
				swallowChar = key == InputConstants.KEY_SPACE;
				Object row = focus.focused();
				if (pane.activateFocused()) {
					return true;
				}
				if (row instanceof Module m) {
					if (m.isAlwaysOn() || ctrl || shift) {
						openSettings(m);
					} else {
						host.toggle(m);
					}
				} else if (row instanceof nz.temple.module.ModuleManager.SettingMatch match) {
					openSetting(match.module(), match.setting());
				}
				return true;
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (!e.isAllowedChatCharacter() || session.listening() != null || editHud) {
			return true;
		}
		if (swallowChar) {
			swallowChar = false;
			return true;
		}
		if (session.editType(e.codepointAsString())) {
			return true;
		}
		if (picker.isOpen()) {
			picker.type(e.codepointAsString());
		} else {
			search.type(e.codepointAsString());
			c.focus().hide();
			searchPanel.scroll = 0;
		}
		return true;
	}

	private static float clamp01(float v) {
		return Math.max(0, Math.min(1, v));
	}
}
