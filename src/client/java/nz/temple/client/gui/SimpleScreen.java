package nz.temple.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import nz.temple.TempleNz;
import nz.temple.client.TempleNzClient;
import nz.temple.client.gui.widget.EntityPicker;
import nz.temple.client.gui.widget.Look;
import nz.temple.client.gui.widget.MenuCanvas;
import nz.temple.client.gui.widget.SettingHost;
import nz.temple.client.gui.widget.SettingRow;
import nz.temple.client.gui.widget.SettingWidgets;
import nz.temple.client.gui.widget.SettingsPane;
import nz.temple.client.gui.widget.SettingsSession;
import nz.temple.client.gui.widget.SimpleLook;
import nz.temple.client.gui.widget.TextInput;
import nz.temple.client.input.KeyNames;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.client.render.UiScale;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;
import java.util.function.ToDoubleFunction;

public final class SimpleScreen extends Screen {
	private static final float RADIUS = Theme.SIMPLE_RADIUS;
	private static final float PAD = Theme.SIMPLE_PAD;
	private static final float ROW = Theme.SIMPLE_ROW_H;
	private static final float SHELL_PAD = Theme.SIMPLE_SHELL_PAD;
	private static final float PANEL_GAP = Theme.SIMPLE_PANEL_GAP;
	private static final float TOOLBAR = Theme.SIMPLE_TOOLBAR_H;

	private static final float TITLE = Theme.SIMPLE_TITLE;
	private static final float LABEL = Theme.SIMPLE_LABEL;
	private static final float SMALL = Theme.SIMPLE_SMALL;
	private static final float TINY = Theme.SIMPLE_TINY;

	private static final int TEXT = Theme.SIMPLE_TEXT;
	private static final int DIM = Theme.TEXT_QUIET;
	private static final int FAINT = Theme.TEXT_GHOST;
	private static final int LINE = Theme.HAIRLINE;
	private static final int HOVER = Theme.SIMPLE_HOVER;
	private static final int FIELD = Theme.SIMPLE_FIELD;

	private static final int SHELL = Theme.SIMPLE_SHELL;
	private static final int PANEL = Theme.SIMPLE_PANEL;
	private static final int CARD = Theme.SIMPLE_CARD;
	private static final int CARD_HOVER = Theme.SIMPLE_CARD_HOVER;
	private static final int EDGE = Theme.SIMPLE_EDGE;
	private static final float CARD_H = Theme.SIMPLE_CARD_H;
	private static final float GAP = Theme.SIMPLE_GAP;

	private interface Click {
		void press(int button, double mx);
	}

	private record Header(String title) {
	}

	private static Category lastCategory;
	private static Module lastSelected;
	private static float lastListScroll;
	private static float lastSettingsScroll;

	private final ModuleManager modules;
	private final Ui ui;
	private final Screen returnScreen;
	private final DoubleSupplier menuScale;
	private final MenuCanvas c;
	private final SettingsSession session = new SettingsSession();
	private final SettingRow settingRow = new SettingRow();
	private MenuCanvas.Drag activeDrag;
	private final TextInput search = new TextInput(40, false);
	private boolean searchFocused;
	private double time;
	private long lastNanos = System.nanoTime();
	private Category category = Category.values()[0];
	private Module selected;
	private float listScroll;
	private float settingsScroll;
	private float listShown;
	private float settingsShown;
	private float split;
	private int lastColumns;
	private static final int FOCUS_SETTINGS = 1000;
	private Click focusedClick;
	private java.util.function.Supplier<net.minecraft.world.entity.player.PlayerSkin> ownSkin;
	private boolean onlyOn;
	private boolean swallowChar;
	private float highlightY = Float.NaN;
	private Setting<?> spotlight;
	private double spotlightAt;
	private boolean scrollToSpotlight;
	private float listX0;
	private float setX0;
	private EntitySelection picker;
	private final TextInput pickerTerm = new TextInput(40, false);
	private float pickerScroll;
	private float pickerShown;
	private String hoverHelp;
	private String hoverTitle;
	private GuiGraphicsExtractor g;
	private float s = 1;
	private float mx;
	private float my;
	private final double opened = System.nanoTime() / 1e9;
	private double listChanged = -10;
	private double settingsChanged = -10;
	private final Map<Module, Double> toggledAt = new HashMap<>();

	public SimpleScreen(ModuleManager modules, Ui ui, Screen returnScreen, DoubleSupplier menuScale) {
		super(Component.literal(TempleNz.NAME));
		this.modules = modules;
		this.ui = ui;
		this.returnScreen = returnScreen;
		this.menuScale = menuScale;
		this.c = new MenuCanvas(ui);
		this.settingRow.host = new Host();
		this.settingRow.session = session;
		if (lastCategory != null) {
			category = lastCategory;
		}
		if (lastSelected != null && modules.all().contains(lastSelected)) {
			selected = lastSelected;
			category = lastSelected.category();
			settingsScroll = lastSettingsScroll;
			settingsShown = lastSettingsScroll;
			split = 1;
		}
		listScroll = lastListScroll;
		listShown = lastListScroll;
	}

	private final class Host implements SettingHost {
		@Override
		public MenuCanvas canvas() {
			return c;
		}

		@Override
		public void toggle(BoolSetting setting) {
			setting.toggle();
			nz.temple.client.audio.UiSounds.toggle(setting.get());
		}

		@Override
		public void openPicker(EntitySelection selection) {
			SimpleScreen.this.openPicker(selection);
		}

		@Override
		public void hover(Object key, String title, String help) {
			hoverTitle = title;
			hoverHelp = help;
		}

		@Override
		public void openFullMenu() {
			if (selected != null) {
				SimpleScreen.this.openFullMenu(selected);
			}
		}
	}

	@Override
	public void added() {
		nz.temple.setting.SettingHistory.start();
		nz.temple.client.compat.Input.startTyping(this);
	}

	@Override
	public void removed() {
		lastCategory = category;
		lastSelected = selected;
		lastListScroll = listScroll;
		lastSettingsScroll = settingsScroll;
		nz.temple.setting.SettingHistory.stop();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		if (minecraft.level == null) {
			String theme = nz.temple.client.modules.client.MenuModule.theme();
			if (theme == null || "Default".equals(theme)) {
				super.extractBackground(graphics, mouseX, mouseY, delta);
			} else {
				nz.temple.client.render.MenuScene.pointer(mouseX, mouseY);
				nz.temple.client.render.MenuScene.draw(graphics, theme, graphics.guiWidth(), graphics.guiHeight());
			}
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(returnScreen);
	}

	public void select(Module m) {
		category = m.category();
		selected = m;
		settingsScroll = 0;
		settingsShown = 0;
		spotlight = null;
		picker = null;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		long now = System.nanoTime();
		lastFrameDt = (float) Math.min(0.1, (now - lastNanos) / 1e9);
		time += Math.min(0.5, (now - lastNanos) / 1e9);
		lastNanos = now;
		g = graphics;
		s = (float) (menuScale.getAsDouble() / 0.65) * UiScale.factor();
		mx = mouseX / s;
		my = mouseY / s;
		c.begin(graphics, s, time, mx, my, width / s, height / s);
		hoverHelp = null;
		hoverTitle = null;

		ui.begin(graphics);
		ui.glassRenderer().placeLayer(graphics);
		float t = (float) Math.min(1, (now / 1e9 - opened) / 0.34);
		float ease = 1 - (float) Math.pow(1 - t, 5);
		float grow = 0.965f + 0.035f * ease;
		ui.transform(width / 2f * (1 - grow), height / 2f * (1 - grow) + (1 - ease) * 8 * s, s * grow, s * grow);
		float glide = nz.temple.client.modules.client.MenuModule.smoothScrolling() ? 1 - (float) Math.exp(-16 * lastFrameDt) : 1;
		listShown += (listScroll - listShown) * glide;
		settingsShown += (settingsScroll - settingsShown) * glide;
		pickerShown += (pickerScroll - pickerShown) * glide;
		ui.alpha(ease);
		graphics.fill(0, 0, width, height, Math.round(0x78 * ease) << 24);

		float dw = width / s;
		float dh = height / s;
		float w = Math.max(600, Math.min(dw - 32, 880));
		float h = Math.max(300, Math.min(dh - 32, 500));
		float x0 = (dw - w) / 2;
		float y0 = (dh - h) / 2;
		float x1 = x0 + w;
		float y1 = y0 + h;

		float r = ui.corner(RADIUS);
		ui.shadow(x0, y0 + 10, w, h, r, 34, Theme.BLACK_90);
		ui.fill(x0, y0, w, h, r, surface(SHELL));
		ui.ring(x0, y0, w, h, r, 1, EDGE);
		float inner = w - SHELL_PAD * 2 - PANEL_GAP;
		float sideW = Math.max(124, Math.min(inner * 0.2f, 156));
		float py0 = y0 + SHELL_PAD;
		float py1 = y1 - SHELL_PAD;
		float ax0 = x0 + SHELL_PAD;
		float ax1 = ax0 + sideW;
		float bx0 = ax1 + PANEL_GAP;
		float cx1 = x1 - SHELL_PAD;
		float my0 = py0 + TOOLBAR + PANEL_GAP;
		panel(ax0, py0, ax1, py1);
		drawSidebar(ax0, py0, ax1, py1);
		split += ((selected != null ? 1 : 0) - split) * (1 - (float) Math.exp(-12 * lastFrameDt));
		if (Math.abs(split - (selected != null ? 1 : 0)) < 0.002f) {
			split = selected != null ? 1 : 0;
		}
		float full = cx1 - bx0;
		float listSide = Math.max(220, Math.min(full * 0.4f, 270));
		float lx1 = bx0 + full + (listSide - full) * ease(split);
		float sx0 = lx1 + PANEL_GAP;
		boolean settings = split > 0.01f && selected != null && cx1 - sx0 > 60;
		listX0 = bx0;
		setX0 = settings ? sx0 : Float.MAX_VALUE;
		panel(bx0, my0, lx1, py1);
		drawModuleGrid(bx0, my0, lx1, py1);
		if (settings) {
			float alpha = ui.alpha();
			ui.alpha(alpha * split);
			panel(sx0, my0, cx1, py1);
			ui.clip(sx0, my0, cx1, py1);
			drawSettings(sx0, my0, cx1, py1);
			ui.unclip();
			ui.alpha(alpha);
		}
		drawToolbar(bx0, py0, cx1);
		ui.alpha(1);
		ui.resetTransform();
	}

	private void panel(float x0, float y0, float x1, float y1) {
		float r = ui.corner(RADIUS - 5);
		ui.fill(x0, y0, x1 - x0, y1 - y0, r, surface(PANEL));
		ui.ring(x0, y0, x1 - x0, y1 - y0, r, 1, EDGE);
	}

	private static int surface(int base) {
		return Ui.lerpColor(base, Theme.OPAQUE | Theme.rgb(accent()), 0.05f);
	}

	private void drawSearch(float sx0, float sy, float sx1, float sh) {
		float cy = sy + sh / 2;
		boolean empty = search.isEmpty();
		boolean focused = (searchFocused || !empty) && session.editing() == null && session.listening() == null;
		float focus = hoverEase("search", focused);
		float r = ui.corner(8);
		ui.fill(sx0, sy, sx1 - sx0, sh, r, Ui.lerpColor(surface(CARD), surface(CARD_HOVER), focus));
		if (focus > 0.01f) {
			ui.ring(sx0, sy, sx1 - sx0, sh, r, 1, (Math.round(0x70 * focus) << 24) | Theme.rgb(accent()));
		}
		c.icon(Icons.Icon.SEARCH, sx0 + 12, cy, 9.5f, empty ? FAINT : TEXT);
		ToDoubleFunction<String> measure = s -> c.tw(s, Fonts.MEDIUM, SMALL);
		FieldView.Window window = search.view().follow(search.text(), search.caret(), measure, sx1 - sx0 - 30);
		search.drewLine(sx0 + 22, window, measure);
		c.text(empty ? "Search" : window.text(), sx0 + 22, cy, SMALL, empty ? FAINT : TEXT, Fonts.MEDIUM);
		if (focused && (time % 1.0) < 0.55) {
			float caretX = sx0 + 22 + (empty ? -1 : Math.min(c.tw(window.text().substring(0, window.caret()), Fonts.MEDIUM, SMALL) + 1, sx1 - sx0 - 28));
			ui.fill(caretX, cy - 5, 1, 10, 0, TEXT);
		}
		click(sx0, sy, sx1, sy + sh, (b, x) -> {
			searchFocused = true;
			session.edit(null);
			if (b == 1) {
				search.clear();
			} else {
				search.place(x, 0);
			}
		});
	}

	private void matteButton(float x, float y, float size, float glow, boolean lit) {
		int fill = Ui.lerpColor(surface(CARD), surface(CARD_HOVER), glow);
		if (lit) {
			fill = Ui.lerpColor(fill, Theme.OPAQUE | Theme.rgb(accent()), 0.3f);
		}
		ui.fill(x, y, size, size, ui.corner(size * 0.32f), fill);
	}

	private void softFill(float x, float y, float w, float h, float r, int top, int bottom) {
		int bands = 6;
		for (int i = 0; i < bands; i++) {
			if (band(x, y + h * i / bands, x + w, y + h * (i + 1) / bands)) {
				ui.fill(x, y, w, h, r, Ui.lerpColor(top, bottom, (i + 0.5f) / bands));
				ui.unclip();
			}
		}
	}

	private boolean band(float x0, float y0, float x1, float y1) {
		int px0 = Math.round(ui.mapX(x0)), py0 = Math.round(ui.mapY(y0)), px1 = Math.round(ui.mapX(x1)), py1 = Math.round(ui.mapY(y1));
		if (px1 <= px0 || py1 <= py0) {
			return false;
		}
		ui.clip(ui.unmapX(px0 + 0.02), ui.unmapY(py0 + 0.02), ui.unmapX(px1 - 0.02), ui.unmapY(py1 - 0.02));
		return true;
	}

	private void popup(String kind) {
		minecraft.execute(() -> TempleNzClient.openPopup(this, kind));
	}

	private record Tool(Icons.Icon glyph, String label, String help, boolean lit, Runnable action) {
	}

	private List<Tool> tools() {
		boolean inWorld = minecraft.level != null && minecraft.player != null;
		List<Tool> out = new ArrayList<>();
		out.add(new Tool(Icons.Icon.PALETTE, "Themes",
				"Pick your config's colours: the HUD, every effect and every colour setting you have not set yourself.", false,
				() -> popup("themes")));
		out.add(new Tool(Icons.Icon.SHARE, "Publish config",
				"Publish your modules and settings to the config library with a title and description.", false, () -> popup("publish")));
		out.add(new Tool(Icons.Icon.DOWNLOAD, "Config library",
				"Browse configs other players published, search by their 5-character code, vote and comment.", false,
				() -> popup("library")));
		out.add(new Tool(Icons.Icon.LAYOUT, "HUD editor",
				inWorld ? "Drag the HUD widgets to move them and scroll over one to resize it." : "Join a world first: the HUD is only drawn in game.",
				false, () -> {
					if (inWorld) {
						TempleNzClient.openHudEditor(returnScreen);
					}
				}));
		out.add(new Tool(Icons.Icon.MAP, "Map",
				inWorld ? "The world you have explored, your path and your waypoints. Zoom as far as you like."
						: "Join a world first: the map is per server.", false, () -> {
					if (inWorld) {
						minecraft.execute(() -> minecraft.gui.setScreen(new MapScreen(this)));
					}
				}));
		nz.temple.client.modules.client.Streamproof streamproof = modules.get(nz.temple.client.modules.client.Streamproof.class);
		if (streamproof != null) {
			out.add(new Tool(Icons.Icon.EYE, "Streamproof", nz.temple.client.modules.client.Streamproof.HELP, streamproof.isEnabled(),
					streamproof::toggle));
		}
		out.add(new Tool(Icons.Icon.MENU_STYLE, "Glass look", "Back to the glass look: floating glass windows you can drag and "
				+ "arrange, and the glass HUD.", false,
				() -> {
					nz.temple.client.modules.client.MenuModule.toggleStyle();
					minecraft.execute(() -> TempleNzClient.openMenu(returnScreen));
				}));
		return out;
	}

	private void drawSidebar(float x0, float y0, float x1, float y1) {
		int a = Theme.rgb(accent());
		float px0 = x0 + 8;
		float px1 = x1 - 8;
		float cy = y0 + 19;
		float mark = 14;
		nz.temple.client.render.LogoMark.draw(g, ui.mapX(px0 + 4), ui.mapY(cy - mark / 2), mark * s, c.fade(Theme.OPAQUE | a));
		c.text(TempleNz.NAME, px0 + 4 + mark + 6, cy, 11, TEXT, Fonts.SEMIBOLD);
		drawSearch(px0, y0 + 36, px1, 22);

		Category[] all = Category.values();
		float y = y0 + 36 + 22 + 8;
		float labelH = 16;
		float cardH = 58;
		float row = Math.max(15, Math.min((y1 - 8 - cardH - 8 - y - labelH) / all.length, 24));
		float r = ui.corner(7);
		y = sectionLabel("Modules", px0, px1, y, labelH);
		int selectedIndex = -1;
		for (int i = 0; i < all.length; i++) {
			if (all[i] == category && search.isEmpty()) {
				selectedIndex = i;
			}
		}
		if (selectedIndex >= 0) {
			float target = y + selectedIndex * row;
			highlightY = Float.isNaN(highlightY) ? target
					: highlightY + (target - highlightY) * (1 - (float) Math.exp(-14 * lastFrameDt));
			ui.fill(px0, highlightY + 1, px1 - px0, row - 2, r, Ui.lerpColor(surface(CARD), Theme.OPAQUE | a, 0.2f));
			ui.fill(px0 + 2.5f, highlightY + 6, 2.5f, row - 12, 1.25f, Theme.OPAQUE | a);
		}
		for (int i = 0; i < all.length; i++) {
			Category cat = all[i];
			float ry = y + i * row;
			boolean on = i == selectedIndex;
			float g0 = hoverEase(cat, inside(px0, ry, px1, ry + row) && !on);
			if (g0 > 0.01f) {
				ui.fill(px0, ry + 1, px1 - px0, row - 2, r, (Math.round(0x10 * g0) << 24) | Theme.WHITE_RGB);
			}
			float lit = hoverEase(cat, MenuCanvas.SLOT_PICKED, on);
			c.icon(Icons.of(cat), px0 + 16, ry + row / 2, 11, Ui.lerpColor(DIM, Theme.OPAQUE | a, lit));
			int enabled = 0;
			for (Module mm : modules.inCategory(cat)) {
				if (mm.isEnabled() && !mm.isAlwaysOn()) {
					enabled++;
				}
			}
			float labelRight = px1 - 8;
			if (enabled > 0) {
				String count = String.valueOf(enabled);
				float cw = c.tw(count, Fonts.MEDIUM, SMALL);
				c.text(count, px1 - 8 - cw, ry + row / 2, SMALL, on ? DIM : FAINT, Fonts.MEDIUM);
				labelRight = px1 - 8 - cw - 6;
			}
			float lx = px0 + 29;
			c.text(SimpleLook.fit(c, cat.displayName(), Fonts.MEDIUM, LABEL, labelRight - lx), lx, ry + row / 2, LABEL,
					Ui.lerpColor(Ui.lerpColor(DIM, TEXT, g0), TEXT, lit), Fonts.MEDIUM);
			Category pick = cat;
			click(px0, ry, px1, ry + row, (b, x) -> {
				if (category != pick || !search.isEmpty() || selected != null) {
					listChanged = time;
				}
				category = pick;
				search.clear();
				listScroll = 0;
				listShown = 0;
				selected = null;
			});
		}
		drawPlayerCard(px0, y1 - 8 - cardH, px1, cardH);
	}

	private void drawPlayerCard(float x0, float y, float x1, float h) {
		ui.fill(x0, y, x1 - x0, h, ui.corner(10), surface(CARD));
		var user = minecraft.getUser();
		String name = user == null ? "Player" : nz.temple.client.modules.client.StreamerMode.replaceName(user.getName());
		net.minecraft.world.entity.player.PlayerSkin skin = null;
		if (minecraft.player != null) {
			skin = minecraft.player.getSkin();
		} else {
			if (ownSkin == null) {
				ownSkin = minecraft.getSkinManager().createLookup(minecraft.getGameProfile(), false);
			}
			skin = ownSkin.get();
		}
		float face = 24;
		float fx = x0 + 8;
		float fy = y + 8;
		if (skin != null) {
			var pose = g.pose();
			pose.pushMatrix();
			pose.translate(ui.mapX(fx), ui.mapY(fy));
			float k = (ui.mapX(fx + face) - ui.mapX(fx)) / 32f;
			pose.scale(k, k);
			net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(g, skin, 0, 0, 32);
			pose.popMatrix();
		}
		float tx = fx + face + 7;
		float room = x1 - 8 - tx;
		String where = "Main menu";
		String ping = "-";
		if (minecraft.level != null) {
			var server = minecraft.getCurrentServer();
			where = server != null ? server.name : "Singleplayer";
			if (minecraft.getConnection() != null && minecraft.player != null) {
				var info = minecraft.getConnection().getPlayerInfo(minecraft.player.getUUID());
				if (info != null) {
					ping = info.getLatency() + " ms";
				}
			}
		}
		c.text(SimpleLook.fit(c, name, Fonts.SEMIBOLD, LABEL, room), tx, fy + 7, LABEL, TEXT, Fonts.SEMIBOLD);
		c.text(SimpleLook.fit(c, where, Fonts.MEDIUM, TINY, room), tx, fy + 18, TINY, FAINT, Fonts.MEDIUM);
		int on = 0;
		for (Module m : modules.all()) {
			if (m.isEnabled() && !m.isAlwaysOn()) {
				on++;
			}
		}
		float sy = y + h - 12;
		float mid = (x0 + x1) / 2;
		c.text("Ping", x0 + 8, sy, TINY, FAINT, Fonts.MEDIUM);
		c.text(ping, x0 + 8 + c.tw("Ping", Fonts.MEDIUM, TINY) + 4, sy, TINY, DIM, Fonts.SEMIBOLD);
		String count = String.valueOf(on);
		c.text(count, x1 - 8 - c.tw(count, Fonts.SEMIBOLD, TINY), sy, TINY, Theme.OPAQUE | Theme.rgb(accent()), Fonts.SEMIBOLD);
		c.text("On", x1 - 8 - c.tw(count, Fonts.SEMIBOLD, TINY) - 4 - c.tw("On", Fonts.MEDIUM, TINY), sy, TINY, FAINT, Fonts.MEDIUM);
	}

	private void drawToolbar(float x0, float y0, float x1) {
		int a = Theme.rgb(accent());
		List<Tool> tools = tools();
		float size = 22;
		float by = y0 + (TOOLBAR - size) / 2;
		float bx = x1 - tools.size() * (size + 5) + 5;
		float left = bx;
		for (Tool tool : tools) {
			boolean over = inside(bx, by, bx + size, by + size);
			float glow = hoverEase(tool.label(), over);
			matteButton(bx, by, size, glow, tool.lit());
			c.icon(tool.glyph(), bx + size / 2, by + size / 2, 10.5f, tool.lit() || over ? Theme.OPAQUE | a : Theme.TEXT_SOFT);
			if (over) {
				hoverTitle = tool.label();
				hoverHelp = tool.help();
			}
			click(bx, by, bx + size, by + size, (b, x) -> tool.action().run());
			bx += size + 5;
		}
		if (hoverHelp == null || hoverHelp.isEmpty()) {
			return;
		}
		float cy = y0 + TOOLBAR / 2;
		c.icon(Icons.Icon.INFO, x0 + 9, cy, 9, Theme.OPAQUE | a);
		float tx = x0 + 20;
		float maxW = left - 12 - tx;
		List<String> lines = c.wrap((hoverTitle != null ? hoverTitle + ": " : "") + hoverHelp, maxW, TINY);
		int shown = Math.min(2, lines.size());
		float ly = cy - (shown - 1) * 4.5f;
		for (int i = 0; i < shown; i++) {
			String line = lines.get(i);
			if (i == 1 && lines.size() > 2) {
				line = SimpleLook.fit(c, line + " …", Fonts.MEDIUM, TINY, maxW);
			}
			c.text(line, tx, ly, TINY, DIM, Fonts.MEDIUM);
			ly += 9;
		}
	}

	private float sectionLabel(String title, float x0, float x1, float y, float h) {
		c.text(title, x0 + 4, y + h / 2, TINY, FAINT, Fonts.SEMIBOLD);
		float lx = x0 + 4 + c.tw(title, Fonts.SEMIBOLD, TINY) + 6;
		ui.fill(lx, y + h / 2, x1 - 2 - lx, 1, 0, LINE);
		return y + h;
	}

	private float lastFrameDt = 0.016f;

	private static float ease(float t) {
		return t * t * (3 - 2 * t);
	}

	private float frameDt() {
		return lastFrameDt;
	}

	private void drawModuleGrid(float x0, float y0, float x1, float y1) {
		List<Module> list = search.isEmpty() ? modules.inCategory(category) : modules.search(search.text());
		if (onlyOn) {
			List<Module> on = new ArrayList<>(list.size());
			for (Module m : list) {
				if (m.isEnabled() || m.isAlwaysOn()) {
					on.add(m);
				}
			}
			list = on;
		}
		List<nz.temple.module.ModuleManager.SettingMatch> settingHits = search.isEmpty() ? List.of()
				: modules.searchSettings(search.text());
		float gx0 = x0 + 10;
		float gx1 = x1 - 12;
		String heading = search.isEmpty() ? category.displayName() : "Results";
		float filterW = 72;
		c.text(SimpleLook.fit(c, heading, Fonts.SEMIBOLD, TITLE, gx1 - filterW - 12 - gx0), gx0 + 4, y0 + 21, TITLE, TEXT, Fonts.SEMIBOLD);
		drawFilter(gx1 - filterW, y0 + 12, filterW, 18);
		float top = y0 + 40;
		float bottom = y1 - 8;
		int columns = gx1 - gx0 > 420 ? 2 : 1;
		if (columns != lastColumns) {
			if (lastColumns != 0) {
				listChanged = time;
			}
			lastColumns = columns;
		}
		float cw = (gx1 - gx0 - GAP * (columns - 1)) / columns;
		int rows = (list.size() + columns - 1) / columns;
		float content = rows * (CARD_H + GAP) - GAP + (settingHits.isEmpty() ? 0 : 20 + GAP + settingHits.size() * ROW);
		float maxScroll = Math.max(0, content - (bottom - top));
		Object reveal = c.focus().reveal();
		if (reveal != null) {
			float rowTop = -1;
			float rowH = CARD_H;
			int at = list.indexOf(reveal);
			if (at >= 0) {
				rowTop = (at / columns) * (CARD_H + GAP);
			} else if ((at = settingHits.indexOf(reveal)) >= 0) {
				rowTop = rows * (CARD_H + GAP) + 20 + at * ROW;
				rowH = ROW;
			}
			if (rowTop >= 0) {
				if (rowTop < listScroll) {
					listScroll = rowTop;
				} else if (rowTop + rowH > listScroll + (bottom - top)) {
					listScroll = rowTop + rowH - (bottom - top);
				}
			}
		}
		listScroll = Math.max(0, Math.min(listScroll, maxScroll));
		listShown = Math.max(0, Math.min(listShown, maxScroll));
		ui.clip(x0, top, x1, bottom);
		float alpha = ui.alpha();
		for (int i = 0; i < list.size(); i++) {
			float cy = top - listShown + (i / columns) * (CARD_H + GAP);
			c.focus().add(list.get(i), 0);
			if (cy + CARD_H > top && cy < bottom) {
				float t = (float) Math.max(0, Math.min(1, (time - listChanged - i * 0.015) / 0.22));
				float e = 1 - (1 - t) * (1 - t) * (1 - t);
				ui.alpha(alpha * e);
				drawModuleCard(list.get(i), gx0 + (i % columns) * (cw + GAP), cy + (1 - e) * 8, cw, top, bottom);
			}
		}
		ui.alpha(alpha);
		float ry = top - listShown + rows * (CARD_H + GAP);
		if (!settingHits.isEmpty()) {
			if (ry + 20 > top && ry < bottom) {
				int a = Theme.rgb(accent());
				c.text("Settings", gx0 + 4, ry + 11, SMALL, 0xD0000000 | a, Fonts.SEMIBOLD);
				float lineX = gx0 + 8 + c.tw("Settings", Fonts.SEMIBOLD, SMALL);
				ui.fill(lineX, ry + 11, gx1 - lineX, 1, 0, Theme.BLACK_40 | a);
			}
			ry += 20;
			for (nz.temple.module.ModuleManager.SettingMatch hit : settingHits) {
				c.focus().add(hit, 0);
				if (ry + ROW > top && ry < bottom) {
					drawSettingHit(hit, gx0 - 6, gx1 + 6, ry, top, bottom);
				}
				ry += ROW;
			}
		}
		ui.unclip();
		if (maxScroll > 0) {
			float track = bottom - top;
			float thumb = Math.max(18, track * track / content);
			ui.fill(x1 - 7, top + (track - thumb) * listShown / maxScroll, 3, thumb, 1.5f, Theme.WELL_LIT);
		}
		if (list.isEmpty() && settingHits.isEmpty()) {
			c.text(onlyOn && search.isEmpty() ? "Nothing here is switched on" : "Nothing matches", gx0 + 4, top + ROW / 2, LABEL, DIM,
					Fonts.MEDIUM);
		}
	}

	private void drawFilter(float x, float y, float w, float h) {
		float t = hoverEase("filter", onlyOn);
		ui.fill(x, y, w, h, ui.corner(h / 2), surface(SHELL));
		float thumbW = w / 2 - 1.5f;
		ui.fill(x + 1.5f + (w - 3 - thumbW) * t, y + 1.5f, thumbW, h - 3, ui.corner((h - 3) / 2), surface(CARD_HOVER));
		SimpleLook.centered(c, "All", x + w * 0.25f + 0.75f, y + h / 2, SMALL, Ui.lerpColor(TEXT, FAINT, t), Fonts.MEDIUM);
		SimpleLook.centered(c, "On", x + w * 0.75f - 0.75f, y + h / 2, SMALL, Ui.lerpColor(FAINT, TEXT, t), Fonts.MEDIUM);
		click(x, y, x + w, y + h, (b, xx) -> {
			boolean next = xx >= x + w / 2;
			if (next != onlyOn) {
				onlyOn = next;
				listScroll = 0;
				listShown = 0;
				listChanged = time;
			}
		});
	}

	private void drawModuleCard(Module m, float x, float y, float w, float top, float bottom) {
		float h = CARD_H;
		int a = Theme.rgb(accent());
		float r = ui.corner(10);
		boolean visible = Math.min(y + h, bottom) > Math.max(y, top);
		boolean over = visible && inside(x, Math.max(y, top), x + w, Math.min(y + h, bottom));
		float glow = hoverEase(m, over);
		boolean on = m.isEnabled() || m.isAlwaysOn();
		float picked = hoverEase(m, MenuCanvas.SLOT_PICKED, m == selected);
		int fill = Ui.lerpColor(surface(CARD), surface(CARD_HOVER), glow);
		ui.fill(x, y, w, h, r, Ui.lerpColor(fill, Theme.OPAQUE | a, 0.13f * picked));
		if (picked > 0.01f) {
			ui.ring(x, y, w, h, r, 1, (Math.round(0x80 * picked) << 24) | a);
		}
		if (c.focus().isFocused(m)) {
			ui.ring(x, y, w, h, r, 1.5f, Theme.BLACK_E0 | a);
		}
		hit(x, y, x + w, y + h, top, bottom, (b, xx) -> {
			if (b == 0 && !m.isAlwaysOn()) {
				toggle(m);
			} else {
				open(m);
			}
		});

		float right = x + w - 12;
		if (!m.isAlwaysOn()) {
			float swW = 26;
			float swH = 14;
			float swX = right - swW;
			SimpleLook.switchControl(c, m, swX, y + (h - swH) / 2, swW, swH, m.isEnabled());
			hit(swX - 3, y, right + 3, y + h, top, bottom, (b, xx) -> {
				if (b == 1) {
					open(m);
				} else {
					toggle(m);
				}
			});
			right = swX - 7;
		}
		float bs = 17;
		float bx = right - bs;
		float by = y + (h - bs) / 2;
		boolean overButton = visible && inside(bx, by, bx + bs, by + bs);
		float bGlow = hoverEase(m, MenuCanvas.SLOT_BUTTON, overButton);
		ui.fill(bx, by, bs, bs, ui.corner(bs / 2),
				Ui.lerpColor(surface(CARD_HOVER), Ui.lerpColor(surface(CARD_HOVER), Theme.OPAQUE | a, 0.35f), Math.max(bGlow, picked)));
		c.icon(Icons.Icon.SLIDERS, bx + bs / 2, by + bs / 2, 8.5f, overButton || m == selected ? Theme.OPAQUE | a : DIM);
		hit(bx, by, bx + bs, by + bs, top, bottom, (b, xx) -> open(m));
		right = bx - 8;

		float tx = x + 14;
		float room = right - tx;
		String desc = m.description();
		boolean hasDesc = desc != null && !desc.isEmpty();
		float nameY = hasDesc ? y + 14 : y + h / 2;
		c.text(SimpleLook.fit(c, m.displayName(), Fonts.SEMIBOLD, LABEL, room), tx, nameY, LABEL, on ? TEXT : Ui.lerpColor(DIM, TEXT, 0.35f),
				Fonts.SEMIBOLD);
		if (hasDesc) {
			c.text(SimpleLook.fit(c, desc, Fonts.MEDIUM, TINY, room), tx, y + 27, TINY, FAINT, Fonts.MEDIUM);
		}
		if (over) {
			hoverTitle = overButton ? "Settings" : m.displayName();
			hoverHelp = overButton ? "Opens " + m.displayName() + "'s settings." : m.description();
		}
	}

	private void drawSettingHit(nz.temple.module.ModuleManager.SettingMatch hit, float x0, float x1, float ry, float top,
			float bottom) {
		Module m = hit.module();
		Setting<?> setting = hit.setting();
		int a = Theme.rgb(accent());
		boolean over = overRow(x0, x1, ry, top, bottom);
		float ix0 = x0 + 6;
		float ix1 = x1 - 6;
		float glow = hoverEase(setting, MenuCanvas.SLOT_PICKED, over);
		boolean sel = m == selected && spotlight == setting;
		if (c.focus().isFocused(hit)) {
			ui.ring(ix0, ry + 1, ix1 - ix0, ROW - 2, 8, 1.5f, Theme.BLACK_E0 | a);
		}
		if (sel || glow > 0.01f) {
			ui.fill(ix0, ry + 1, ix1 - ix0, ROW - 2, 8, ((sel ? 0x2A : Math.round(0x1C * glow)) << 24) | a);
		}
		c.icon(Icons.Icon.SLIDERS, ix0 + 14, ry + ROW / 2, 9, 0xE6000000 | a);
		float room = ix1 - ix0 - 24 - 10 - 8;
		float nw = Math.min(c.tw(setting.name(), Fonts.MEDIUM, LABEL),
				Math.max(room - c.tw(m.displayName(), Fonts.MEDIUM, TINY), room * 0.64f));
		String owner = SimpleLook.fit(c, m.displayName(), Fonts.MEDIUM, TINY, room - nw);
		c.text(owner, ix1 - 10 - c.tw(owner, Fonts.MEDIUM, TINY), ry + ROW / 2, TINY, FAINT, Fonts.MEDIUM);
		c.text(SimpleLook.fit(c, setting.name(), Fonts.MEDIUM, LABEL, nw + 0.5f), ix0 + 24, ry + ROW / 2, LABEL,
				Ui.lerpColor(Theme.TEXT, Theme.OPAQUE | a, 0.55f), Fonts.MEDIUM);
		if (over) {
			hoverTitle = setting.name() + " in " + m.displayName();
			hoverHelp = (setting.description() == null || setting.description().isEmpty() ? "" : setting.description() + " ")
					+ "Click to open it.";
		}
		hit(x0, ry, x1, ry + ROW, top, bottom, (b, x) -> openSetting(m, setting));
	}

	private void openSetting(Module m, Setting<?> setting) {
		open(m);
		spotlight = SettingsPane.shownSetting(m, setting);
		spotlightAt = time;
		scrollToSpotlight = true;
	}

	private void back() {
		selected = null;
		focusedClick = null;
		spotlight = null;
		session.edit(null);
		session.stopListening();
		picker = null;
		listChanged = time;
	}

	private void toggle(Module m) {
		m.toggle();
		nz.temple.client.audio.UiSounds.toggle(m.isEnabled());
		toggledAt.put(m, time);
	}

	private void open(Module m) {
		if (selected != m) {
			settingsChanged = time;
		}
		selected = m;
		focusedClick = null;
		settingsScroll = 0;
		settingsShown = 0;
		spotlight = null;
		session.edit(null);
		session.stopListening();
		picker = null;
	}

	private void drawSettings(float x0, float y0, float x1, float y1) {
		Module m = selected;
		float t = (float) Math.max(0, Math.min(1, (time - settingsChanged) / 0.25));
		float e = 1 - (1 - t) * (1 - t) * (1 - t);
		float alpha = ui.alpha();
		ui.alpha(alpha * e);
		x0 += (1 - e) * 12;
		x1 += (1 - e) * 12;
		drawSettingsBody(m, x0, y0, x1, y1);
		ui.alpha(alpha);
	}

	private void drawSettingsBody(Module m, float x0, float y0, float x1, float y1) {
		float y = y0 + 12;
		int a = Theme.rgb(accent());
		float bx = x1 - PAD - 22;
		boolean overClose = inside(bx, y + 1, bx + 22, y + 23);
		matteButton(bx, y + 1, 22, hoverEase("close", overClose), false);
		c.icon(Icons.Icon.CLOSE, bx + 11, y + 12, 9, overClose ? Theme.OPAQUE | a : TEXT);
		click(bx, y + 1, bx + 22, y + 23, (b, xx) -> back());
		if (overClose) {
			hoverTitle = "Close";
			hoverHelp = "Closes " + m.displayName() + "'s settings.";
		}
		float px0 = x0 + PAD + 2;
		float px1 = x1 - PAD - 2;
		ui.fill(px0, y, 24, 24, ui.corner(7), Ui.lerpColor(surface(CARD), Theme.OPAQUE | a, 0.2f));
		c.icon(Icons.of(m.category()), px0 + 12, y + 12, 12, Theme.OPAQUE | a);
		float spread = (TITLE - TINY) * Ui.CAP_DROP / 2;
		c.text(SimpleLook.fit(c, m.displayName(), Fonts.SEMIBOLD, TITLE, bx - 6 - (px0 + 32)), px0 + 32, y + 8 - spread, TITLE, TEXT, Fonts.SEMIBOLD);
		String cat = m.category().displayName();
		c.text(cat, px0 + 32, y + 19 + spread, TINY, FAINT, Fonts.MEDIUM);
		y += 32;
		List<String> desc = m.description().isEmpty() ? List.of() : c.wrap(m.description(), px1 - px0, SMALL);
		for (String line : desc.subList(0, Math.min(4, desc.size()))) {
			c.text(line, px0, y + 4, SMALL, DIM, Fonts.MEDIUM);
			y += 11;
		}
		y += 12;

		float top = y;
		float bottom = y1 - 8;
		if (picker != null) {
			drawPicker(px0, px1, top, bottom);
			return;
		}
		List<Object> items = buildItems(m);
		float content = 0;
		for (Object item : items) {
			content += item instanceof Header ? 20 : ROW;
		}
		if (scrollToSpotlight) {
			scrollToSpotlight = false;
			float at = 0;
			for (Object item : items) {
				if (item == spotlight) {
					settingsScroll = at + ROW / 2 - (bottom - top) / 2;
				}
				at += item instanceof Header ? 20 : ROW;
			}
		}
		Object reveal = c.focus().reveal();
		if (reveal != null) {
			float at = 0;
			for (Object item : items) {
				float itemH = item instanceof Header ? 20 : ROW;
				if (item == reveal) {
					if (at < settingsScroll) {
						settingsScroll = Math.max(0, at - 20);
					} else if (at + itemH > settingsScroll + (bottom - top)) {
						settingsScroll = at + itemH - (bottom - top);
					}
				}
				at += itemH;
			}
		}
		settingsScroll = Math.max(0, Math.min(settingsScroll, Math.max(0, content - (bottom - top))));
		settingsShown = Math.max(0, Math.min(settingsShown, Math.max(0, content - (bottom - top))));
		ui.clip(px0 - 6, top, px1 + 6, bottom);
		float ry = top - settingsShown;
		focusedClick = null;
		for (Object item : items) {
			float rowH = item instanceof Header ? 20 : ROW;
			if (!(item instanceof Header)) {
				c.focus().add(item, FOCUS_SETTINGS);
			}
			if (ry + rowH > top && ry < bottom) {
				if (item instanceof Header header) {
					c.text(header.title(), px0, ry + 13, SMALL, FAINT, Fonts.SEMIBOLD);
				} else {
					if (spotlight != null && item == spotlight) {
						float glow = (float) Math.max(0, 1 - Math.max(0, time - spotlightAt - 0.9) / 1.4);
						if (glow > 0) {
							ui.fill(px0 - 6, ry + 1, px1 - px0 + 12, ROW - 2, 8, (Math.round(0x30 * glow) << 24) | a);
						}
					}
					drawSettingRow(m, item, px0, px1, ry, top, bottom);
				}
			}
			ry += rowH;
		}
		ui.unclip();
	}

	private void openPicker(EntitySelection selection) {
		picker = selection;
		pickerTerm.clear();
		pickerScroll = 0;
		pickerShown = 0;
		session.edit(null);
	}

	private List<nz.temple.client.util.EntityCatalog.Entry> pickerResults() {
		return EntityPicker.results(picker, pickerTerm.text());
	}

	private void drawPicker(float x0, float x1, float top, float bottom) {
		EntitySelection sel = picker;
		List<nz.temple.client.util.EntityCatalog.Entry> results = pickerResults();
		int a = Theme.rgb(accent());
		String title = sel.name();
		c.text(title, x0, top + ROW / 2, LABEL, TEXT, Fonts.SEMIBOLD);
		c.text(sel.count() + " selected", x0 + c.tw(title, Fonts.SEMIBOLD, LABEL) + 8, top + ROW / 2, SMALL, FAINT, Fonts.MEDIUM);
		pill("picker-done", "Done", x1 - 46, x1, top, top, bottom, () -> picker = null);
		pill("picker-none", "None", x1 - 92, x1 - 50, top, top, bottom, sel::clear);
		pill("picker-all", "All", x1 - 138, x1 - 96, top, top, bottom, () -> {
			List<String> merged = new ArrayList<>(sel.get());
			results.forEach(e -> merged.add(e.id()));
			sel.setAll(merged);
		});

		float fy = top + ROW + 2;
		float fh = ROW - 8;
		String term = pickerTerm.text();
		ui.fill(x0, fy, x1 - x0, fh, fh / 2, FIELD);
		ToDoubleFunction<String> measure = s -> c.tw(s, Fonts.MEDIUM, SMALL);
		FieldView.Window window = pickerTerm.view().follow(term, pickerTerm.caret(), measure, x1 - x0 - 16);
		pickerTerm.drewLine(x0 + 8, window, measure);
		c.text(term.isEmpty() ? "Type to filter" : window.text(), x0 + 8, fy + fh / 2, SMALL, term.isEmpty() ? FAINT : TEXT, Fonts.MEDIUM);
		if (!term.isEmpty() && (time % 1.0) < 0.55) {
			c.text("|", x0 + 8 + c.tw(window.text().substring(0, window.caret()), Fonts.MEDIUM, SMALL), fy + fh / 2, SMALL, TEXT, Fonts.MEDIUM);
		}
		click(x0, fy, x1, fy + fh, (b, x) -> pickerTerm.place(x, 0));

		float listTop = fy + fh + 6;
		float rowH = 18;
		float max = Math.max(0, results.size() * rowH - (bottom - listTop));
		pickerScroll = Math.max(0, Math.min(pickerScroll, max));
		pickerShown = Math.max(0, Math.min(pickerShown, max));
		ui.clip(x0 - 6, listTop, x1 + 6, bottom);
		for (int i = 0; i < results.size(); i++) {
			float ry = listTop + i * rowH - pickerShown;
			if (ry + rowH <= listTop || ry >= bottom) {
				continue;
			}
			nz.temple.client.util.EntityCatalog.Entry e = results.get(i);
			boolean on = sel.has(e.id());
			float ya = Math.max(ry, listTop);
			float yb = Math.min(ry + rowH, bottom);
			if (inside(x0 - 6, ya, x1 + 6, yb)) {
				ui.fill(x0 - 6, ry + 1, x1 - x0 + 12, rowH - 2, 7, HOVER);
			}
			float cy = ry + rowH / 2;
			ui.fill(x0, cy - 5, 10, 10, 3, on ? Theme.OPAQUE | a : FIELD);
			if (on) {
				c.icon(Icons.Icon.CHECK, x0 + 5, cy, 7, Theme.TEXT);
			}
			float nameX = x0 + 17;
			boolean whole = ry >= listTop && ry + rowH <= bottom;
			if (!sel.isItems() && !sel.isBlocks()) {
				if (whole && g != null) {
					float px = ui.mapX(nameX);
					float py = ui.mapY(ry + 2);
					float size = (rowH - 4) * s;
					MobHeads.draw(g, e.id(), px, py, px + size, py + size);
				}
				nameX += rowH;
			}
			if (sel.isItems() || sel.isBlocks()) {
				if (whole) {
					var stack = sel.isBlocks() ? nz.temple.client.util.BlockCatalog.icon(e.id()) : nz.temple.client.util.ItemCatalog.stack(e.id());
					if (!stack.isEmpty() && g != null) {
						var pose = g.pose();
						pose.pushMatrix();
						pose.translate(ui.mapX(nameX), ui.mapY(ry + 2));
						float scale = (rowH - 4) * s / 16f;
						pose.scale(scale, scale);
						g.item(stack, 0, 0);
						pose.popMatrix();
					}
				}
				nameX += rowH;
			}
			String cat = e.category();
			float catW = c.tw(cat, Fonts.MEDIUM, TINY);
			c.text(SimpleLook.fit(c, e.name(), Fonts.MEDIUM, SMALL, x1 - catW - 10 - nameX), nameX, cy, SMALL, on ? TEXT : DIM, Fonts.MEDIUM);
			c.text(cat, x1 - catW, cy, TINY, FAINT, Fonts.MEDIUM);
			hit(x0 - 6, ry, x1 + 6, ry + rowH, listTop, bottom, (b, xx) -> sel.toggle(e.id()));
		}
		ui.unclip();
	}

	private List<Object> buildItems(Module m) {
		List<Object> items = new ArrayList<>();
		items.add(new Header("Controls"));
		if (!m.isAlwaysOn()) {
			items.add("enabled");
			items.add(m.keybind());
		}
		if (m instanceof nz.temple.client.modules.client.HudModule) {
			items.add("edithud");
		}
		List<List<Setting<?>>> groups = m.groups();
		for (int i = 0; i < groups.size(); i++) {
			List<Object> visible = new ArrayList<>();
			for (Setting<?> setting : groups.get(i)) {
				if (setting.isVisible()) {
					visible.add(setting);
				}
			}
			if (visible.isEmpty()) {
				continue;
			}
			String title = m.groupTitle(i);
			items.add(new Header(title == null || title.isBlank() ? "Settings" : title));
			items.addAll(visible);
		}
		return items;
	}

	private void drawSettingRow(Module m, Object item, float x0, float x1, float ry, float top, float bottom) {
		boolean over = overRow(x0 - 6, x1 + 6, ry, top, bottom);
		boolean focused = c.focus().isFocused(item);
		if (focused) {
			float ya = Math.max(ry, top);
			float yb = Math.min(ry + ROW, bottom);
			ui.ring(x0 - 6, ya + 1, x1 - x0 + 12, yb - ya - 2, 8, 1.5f, Theme.BLACK_E0 | Theme.rgb(accent()));
		}
		float glow = "enabled".equals(item) ? hoverEase(m, MenuCanvas.SLOT_ROW, over) : hoverEase(item, over);
		if (glow > 0.01f) {
			float ya = Math.max(ry, top);
			float yb = Math.min(ry + ROW, bottom);
			ui.fill(x0 - 6, ya + 1, x1 - x0 + 12, yb - ya - 2, 8, Ui.lerpColor(0, HOVER, glow));
		}
		float ty = ry + ROW / 2;
		float controlX = x0 + Math.min((x1 - x0) - 60, Math.round((x1 - x0) * 0.44f));
		if ("enabled".equals(item)) {
			c.text("Active", x0, ty, LABEL, TEXT, Fonts.MEDIUM);
			SimpleLook.switchControl(c, m, x1 - 26, ry + (ROW - 14) / 2, 26, 14, m.isEnabled());
			Click toggleActive = (b, x) -> {
				m.toggle();
				nz.temple.client.audio.UiSounds.toggle(m.isEnabled());
			};
			hit(x0, ry, x1, ry + ROW, top, bottom, toggleActive);
			if (focused) {
				focusedClick = toggleActive;
			}
			if (over) {
				hoverTitle = "Active";
				hoverHelp = "Turn the module on or off. Right-clicking it in the list does the same.";
			}
			return;
		}
		if ("edithud".equals(item)) {
			c.text("HUD layout", x0, ty, LABEL, TEXT, Fonts.MEDIUM);
			Runnable editHud = () -> TempleNzClient.openHudEditor(returnScreen);
			pill(item, "Edit HUD", controlX, x1, ry, top, bottom, editHud);
			if (focused) {
				focusedClick = (b, x) -> editHud.run();
			}
			if (over) {
				hoverTitle = "HUD layout";
				hoverHelp = "Opens Edit HUD: drag the widgets to move them and scroll over one to resize it.";
			}
			return;
		}
		Setting<?> setting = (Setting<?>) item;
		boolean moduleKey = item == m.keybind();
		c.text(item instanceof KeybindSetting ? (moduleKey ? "Keybind" : setting.name())
				: SimpleLook.fit(c, setting.name(), Fonts.MEDIUM, LABEL, controlX - x0 - 8), x0, ty, LABEL, TEXT, Fonts.MEDIUM);
		if (over && !(item instanceof KeybindSetting)) {
			hoverTitle = setting.name();
			hoverHelp = setting.description();
		}
		SettingRow row = settingRow;
		row.look = Look.SIMPLE;
		row.label = setting.name();
		row.moduleKey = moduleKey;
		row.hovered = over;
		row.left = x0;
		row.right = x1;
		row.hitLeft = x0;
		row.hitRight = x1;
		row.y = ry;
		row.h = ROW;
		row.controlX = controlX;
		row.top = top;
		row.bottom = bottom;
		row.primary = null;
		SettingWidgets.draw(row, setting);
		if (focused && row.primary != null) {
			MenuCanvas.Handler press = row.primary;
			focusedClick = (b, x) -> press.press(b, x, 0);
		}
	}

	private static int accent() {
		return Theme.primary();
	}

	private void hit(float x0, float y0, float x1, float y1, float top, float bottom, Click click) {
		float a = Math.max(y0, top);
		float b = Math.min(y1, bottom);
		if (b > a) {
			click(x0, a, x1, b, click);
		}
	}

	private void click(float x0, float y0, float x1, float y1, Click click) {
		c.hit(x0, y0, x1 - x0, y1 - y0, (button, mx, my) -> {
			click.press(button, mx);
			return null;
		});
	}

	private boolean overRow(float x0, float x1, float ry, float top, float bottom) {
		float a = Math.max(ry, top);
		float b = Math.min(ry + ROW, bottom);
		return b > a && inside(x0, a, x1, b);
	}

	private void openFullMenu(Module m) {
		TempleNzClient.openGlassMenu(returnScreen, m);
	}

	private float hoverEase(Object key, boolean over) {
		return hoverEase(key, MenuCanvas.SLOT_HOVER, over);
	}

	private float hoverEase(Object key, int slot, boolean over) {
		return c.ease(key, slot, over, 16, true);
	}

	private void pill(Object key, String label, float x0, float x1, float ry, float top, float bottom, Runnable action) {
		SettingRow r = settingRow;
		r.look = Look.SIMPLE;
		r.y = ry;
		r.h = ROW;
		r.top = top;
		r.bottom = bottom;
		SimpleLook.pill(r, key, label, x0, x1, action);
	}

	private boolean inside(float x0, float y0, float x1, float y1) {
		return mx >= x0 && mx < x1 && my >= y0 && my < y1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (session.listening() != null && KeyNames.bindable(e.button())) {
			session.listening().set(KeyNames.mouse(e.button()));
			session.stopListening();
			return true;
		}
		session.stopListening();
		searchFocused = false;
		c.focus().hide();
		double x = e.x() / s;
		double y = e.y() / s;
		MenuCanvas.Hit hit = c.hitAt(x, y);
		if (hit != null) {
			activeDrag = hit.handler().press(e.button(), x, y);
			if (activeDrag == null) {
				nz.temple.client.audio.UiSounds.tap();
			}
			return true;
		}
		session.edit(null);
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (activeDrag != null) {
			activeDrag.move(e.x() / s, e.y() / s);
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (activeDrag != null) {
			activeDrag.release();
			activeDrag = null;
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		float amount = (float) (-scrollY * ROW * 2);
		double dx = x / s;
		if (dx >= setX0 && picker != null) {
			pickerScroll += amount;
		} else if (dx >= setX0) {
			settingsScroll += amount;
		} else if (dx >= listX0) {
			listScroll += amount;
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int key = e.key();
		swallowChar = false;
		if (session.listening() != null) {
			swallowChar = true;
			if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_BACKSPACE || key == InputConstants.KEY_DELETE) {
				session.listening().set(KeybindSetting.NONE);
			} else if (!(session.listeningModule() && TempleNzClient.isMenuKey(e))) {
				session.listening().set(key);
			}
			session.stopListening();
			return true;
		}
		if (session.editKey(key, (e.modifiers() & InputConstants.MOD_CONTROL) != 0, minecraft.keyboardHandler::getClipboard)) {
			return true;
		}
		if (picker != null) {
			if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
				picker = null;
			} else if (pickerTerm.key(key, (e.modifiers() & InputConstants.MOD_CONTROL) != 0) == TextInput.Result.CHANGED) {
				pickerScroll = 0;
			}
			return true;
		}
		if (key == InputConstants.KEY_ESCAPE && selected != null) {
			back();
			return true;
		}
		if (key == InputConstants.KEY_ESCAPE || TempleNzClient.isMenuKey(e)) {
			onClose();
			return true;
		}
		if (!search.isEmpty()) {
			TextInput.Result edit = search.key(key, (e.modifiers() & InputConstants.MOD_CONTROL) != 0);
			if (edit != TextInput.Result.IGNORED) {
				if (edit == TextInput.Result.CHANGED) {
					listScroll = 0;
				}
				return true;
			}
		}
		if (navigate(key, (e.modifiers() & InputConstants.MOD_CONTROL) != 0, (e.modifiers() & InputConstants.MOD_SHIFT) != 0)) {
			return true;
		}
		return super.keyPressed(e);
	}

	private boolean navigate(int key, boolean ctrl, boolean shift) {
		if (picker != null) {
			return false;
		}
		FocusOrder<Object> focus = c.focus();
		Object row = focus.focused();
		boolean inSettings = focus.visible() && selected != null && focus.focusedGroup() == FOCUS_SETTINGS;
		switch (key) {
			case InputConstants.KEY_TAB -> {
				if (selected == null) {
					focus.step(shift ? -1 : 1);
				} else {
					focus.stepGroup(shift ? -1 : 1);
				}
			}
			case InputConstants.KEY_DOWN, InputConstants.KEY_UP -> {
				int steps = row instanceof Module && !inSettings ? Math.max(1, lastColumns) : 1;
				for (int i = 0; i < steps; i++) {
					focus.stepInGroup(key == InputConstants.KEY_DOWN ? 1 : -1);
				}
			}
			case InputConstants.KEY_LEFT, InputConstants.KEY_RIGHT -> {
				int direction = key == InputConstants.KEY_RIGHT ? 1 : -1;
				if (inSettings) {
					SettingWidgets.adjust(row, direction, shift);
				} else {
					focus.stepInGroup(direction);
				}
			}
			case InputConstants.KEY_HOME -> focus.edge(false);
			case InputConstants.KEY_END -> focus.edge(true);
			case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER, InputConstants.KEY_SPACE -> {
				if (!focus.visible() || key == InputConstants.KEY_SPACE && !search.isEmpty()) {
					return false;
				}
				swallowChar = key == InputConstants.KEY_SPACE;
				if (inSettings) {
					if (focusedClick != null && !(row instanceof nz.temple.setting.NumberSetting)) {
						focusedClick.press(InputConstants.MOUSE_BUTTON_LEFT, c.designW());
					}
				} else if (row instanceof Module m) {
					if (m.isAlwaysOn() || ctrl || shift) {
						open(m);
					} else {
						toggle(m);
					}
				} else if (row instanceof nz.temple.module.ModuleManager.SettingMatch match) {
					openSetting(match.module(), match.setting());
				}
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (!e.isAllowedChatCharacter() || session.listening() != null) {
			return true;
		}
		if (swallowChar) {
			swallowChar = false;
			return true;
		}
		if (session.editType(e.codepointAsString())) {
			return true;
		}
		if (picker != null) {
			if (pickerTerm.type(e.codepointAsString())) {
				pickerScroll = 0;
			}
			return true;
		}
		if (search.type(e.codepointAsString())) {
			c.focus().hide();
			listScroll = 0;
			listChanged = time;
			selected = null;
		}
		return true;
	}
}
