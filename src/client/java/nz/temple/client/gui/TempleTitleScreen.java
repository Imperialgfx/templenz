package nz.temple.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import nz.temple.anim.Spring;
import nz.temple.client.TempleNzClient;
import nz.temple.client.audio.UiSounds;
import nz.temple.client.gui.title.ListPanel;
import nz.temple.client.gui.title.PanelContent;
import nz.temple.client.gui.title.ServerListPanel;
import nz.temple.client.gui.title.SongPanel;
import nz.temple.client.gui.title.SongView;
import nz.temple.client.gui.title.TitleCanvas;
import nz.temple.client.gui.title.TitleMenu;
import nz.temple.client.gui.title.TitlePanel;
import nz.temple.client.gui.title.WorldListPanel;
import nz.temple.client.modules.client.MenuModule;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.LogoMark;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.client.render.title.TitleScene;

import java.util.Arrays;
import java.util.List;

import static nz.temple.client.gui.title.TitleCanvas.clamp;
import static nz.temple.client.gui.title.TitleCanvas.ease;
import static nz.temple.client.gui.title.TitleCanvas.fade;
import static nz.temple.client.gui.title.TitleCanvas.mix;

public final class TempleTitleScreen extends TitleScreen {
	private static final float SIDE_X = Theme.TITLE_SIDE_X;
	private static final float SIDE_W = Theme.TITLE_SIDE_W;
	private static final float ROW_H = Theme.TITLE_ROW_H;
	private static final String DISCORD_URL = "https://discord.gg/templ";
	private static final float MARK_INSET = 3;

	private final TitleCanvas c = new TitleCanvas();
	private final TitleMenu menu = new TitleMenu(c);
	private final SongView song = new SongPanel(c, menu);
	private final ListPanel list = new ListPanel(c);
	private final ServerListPanel serverList = new ServerListPanel(c, this);
	private final WorldListPanel worldList = new WorldListPanel(c, this);
	private final Spring pill = new Spring(0, 320, 26);
	private final Spring pillW = new Spring(0, 320, 28);
	private final Spring pillShow = new Spring(0, 260, 22);
	private final Spring panelOpen = new Spring(0, 200, 22);
	private TitlePanel panel = TitlePanel.NONE;
	private TitlePanel shownPanel = TitlePanel.NONE;
	private final float[] lit = new float[8];
	private boolean orbit;

	public TempleTitleScreen() {
		super(false);
	}

	private Ui ui() {
		return TempleNzClient.ui();
	}

	private static boolean blackHole() {
		return MenuModule.blackHole();
	}

	private PanelContent content(TitlePanel which) {
		return which == TitlePanel.SERVERS ? serverList : worldList;
	}

	@Override
	protected void init() {
		menu.items().clear();
		menu.items().add(new TitleMenu.Item("Singleplayer", Icons.Icon.MOUNTAIN, () -> toggle(TitlePanel.WORLDS), TitlePanel.WORLDS));
		menu.items().add(new TitleMenu.Item("Multiplayer", Icons.Icon.GLOBE, () -> {
			if (!minecraft.allowsMultiplayer()) {
				return;
			}
			if (!minecraft.options.skipMultiplayerWarning) {
				minecraft.gui.setScreen(new SafetyScreen(this));
				return;
			}
			toggle(TitlePanel.SERVERS);
		}, TitlePanel.SERVERS));
		menu.items().add(new TitleMenu.Item("Realms", Icons.Icon.SERVER, () -> minecraft.gui.setScreen(new com.mojang.realmsclient.RealmsMainScreen(this)), TitlePanel.NONE));
		menu.items().add(new TitleMenu.Item("Temple", Icons.Icon.SPARKLES, () -> TempleNzClient.openMenu(this), TitlePanel.NONE));
		menu.items().add(new TitleMenu.Item("Options", Icons.Icon.SETTINGS, () -> minecraft.gui.setScreen(nz.temple.client.compat.Screens.options(this, minecraft.options, false)), TitlePanel.NONE));
		menu.items().add(new TitleMenu.Item("Quit", Icons.Icon.LOG_OUT, () -> minecraft.stop(), TitlePanel.NONE));
		if (panel != TitlePanel.NONE) {
			content(panel).load();
		}
	}

	@Override
	public void tick() {
		serverList.tick();
	}

	@Override
	public void removed() {
		serverList.removed();
		worldList.close();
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
	public void extractBackground(GuiGraphicsExtractor graphics, int mx, int my, float a) {
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		c.begin(mx, my, width, height);
		float s = c.s();
		panelOpen.target = panel == TitlePanel.NONE ? 0 : 1;
		if (panel != TitlePanel.NONE) {
			shownPanel = panel;
		}
		Spring.advance(c.dt(), List.of(pill, pillW, pillShow, panelOpen, list.scrollSpring()));

		float open = clamp(panelOpen.xf());
		float songIn = song.advance();
		boolean hole = blackHole();
		if (hole != orbit) {
			orbit = hole;
			Arrays.fill(lit, 0);
			pillShow.snap(0);
		}
		boolean scene = songIn < 0.999f;
		if (!scene) {
		} else if (hole && nz.temple.client.render.title.BlackHoleScene.get().available()) {
			nz.temple.client.render.title.BlackHoleScene.get().pointer(mx, my, width, height);
			nz.temple.client.render.title.BlackHoleScene.get().request(open, 0, MenuModule.sceneHighQuality());
		} else if (!hole && TitleScene.get().available()) {
			TitleScene.get().pointer(mx, my, width, height);
			TitleScene.get().request(0.62f, open, 0, MenuModule.sceneHighQuality());
		} else {
			nz.temple.client.render.MenuScene.draw(g, "", width, height);
		}

		if (songIn > 0.001f) {
			nz.temple.client.render.title.SongBackdrop.request(songIn);
		}
		Ui ui = ui();
		ui.begin(g);
		ui.glassRenderer().placeLayer(g);
		ui.transform(0, 0, s, s);
		float dw = width / s;
		float dh = height / s;
		if (songIn < 0.999f) {
			ui.master(1 - songIn);
			if (hole) {
				drawOrbit(ui, g, dw, dh, open);
			} else {
				ui.shadow(-60, -40, SIDE_X + SIDE_W + 80, dh + 80, 60, 70, Theme.BLACK_59);
				drawSide(ui, g, dw, dh);
			}
			ui.master(1);
		}
		if (songIn > 0.001f) {
			song.draw(ui, g, dw, dh, open, songIn, panel);
		}
		if (open > 0.01f) {
			list.draw(ui, g, dw, dh, open, content(shownPanel));
		} else {
			shownPanel = TitlePanel.NONE;
		}
		drawCorner(ui, g, dw);
		ui.alpha(1);
		String version = TempleNzClient.versionLabel();
		c.label(version, dw - 8 - ui.textWidth(version, Fonts.MEDIUM, 6.5f), dh - 8, 6.5f, Theme.TEXT_GHOST, Fonts.MEDIUM);
		ui.resetTransform();
		drawSceneSwap(g);
	}

	private double sceneSwapAt = -100;
	private boolean sceneSwapped = true;
	private static final double SWAP_DOWN = 0.22;
	private static final double SWAP_UP = 0.45;

	private void drawCorner(Ui ui, GuiGraphicsExtractor g, float dw) {
		float size = 20;
		float y = 6;
		float appear = ease(clamp((float) (c.time() - 0.2) / 0.5f));
		ui.alpha(appear);
		float x = dw - 12 - size;
		boolean hole = MenuModule.blackHole();
		cornerButton(ui, g, x, y, size, hole ? Icons.Icon.SUN : Icons.Icon.MOON, "corner:scene",
				hole ? "Landscape" : "Black hole", false, this::swapScene);
	}

	private void cornerButton(Ui ui, GuiGraphicsExtractor g, float x, float y, float size, Icons.Icon icon, String key, String tip,
			boolean gold, Runnable action) {
		float s = c.s();
		boolean over = c.mouseX() >= x && c.mouseX() <= x + size && c.mouseY() >= y && c.mouseY() <= y + size;
		float hov = c.glow(key, over);
		float in = c.pressed(key);
		int a = Theme.rgb(c.accent());
		ui.glass(x + in, y + in, size - in * 2, size - in * 2, size / 2 - in);
		int tint = gold ? mix((0x2E << 24) | a, (0x55 << 24) | a, hov) : mix(Theme.BLACK_24, Theme.WELL_LIT, hov);
		ui.fill(x + in, y + in, size - in * 2, size - in * 2, size / 2 - in, tint);
		int colour = gold ? mix(Theme.OPAQUE | a, Theme.TEXT, hov * 0.6f) : mix(Theme.WHITE_D9, Theme.TEXT, hov);
		Icons.draw(g, icon, (x + size / 2) * s, (y + size / 2) * s, 11 * s, fade(colour, ui.alpha()));
		if (hov > 0.02f) {
			float tw = ui().textWidth(tip, Fonts.MEDIUM, 8.5f);
			c.label(tip, x + size / 2 - tw / 2, y + size + 9 + (1 - hov) * -3, 8.5f, fade(Theme.WHITE_D9, hov), Fonts.MEDIUM);
		}
		c.hit(x, y, x + size, y + size, () -> c.press(key, action));
		c.buttonCentres().put(key, new float[] {x + size / 2, y + size / 2});
	}

	private void swapScene() {
		if (c.time() - sceneSwapAt < SWAP_DOWN + SWAP_UP) {
			return;
		}
		sceneSwapAt = c.time();
		sceneSwapped = false;
	}

	private void drawSceneSwap(GuiGraphicsExtractor g) {
		double t = c.time() - sceneSwapAt;
		if (t > SWAP_DOWN + SWAP_UP) {
			return;
		}
		float dark;
		if (t < SWAP_DOWN) {
			dark = ease(clamp((float) (t / SWAP_DOWN)));
		} else {
			if (!sceneSwapped) {
				sceneSwapped = true;
				MenuModule.swapScene();
			}
			dark = 1 - ease(clamp((float) ((t - SWAP_DOWN) / SWAP_UP)));
		}
		g.fill(0, 0, width, height, (Math.round(255 * dark) << 24) | 0x05060A);
	}

	private void drawSide(Ui ui, GuiGraphicsExtractor g, float dw, float dh) {
		float s = c.s();
		float intro = clamp((float) (c.time() / 0.9));
		float top = 34;
		float markSize = 22 * s;
		float appear = ease(clamp((float) (c.time() - 0.05) / 0.5f));
		LogoMark.draw(g, (SIDE_X - MARK_INSET) * s, (top - 11) * s + (1 - appear) * -6 * s, markSize, fade(Theme.TEXT, appear));
		ui.alpha(appear);
		c.label("Temple.nz", SIDE_X + 25, top, 15, Theme.TEXT, Fonts.SEMIBOLD);
		discordChip(ui, g, SIDE_X + 35 + ui.textWidth("Temple.nz", Fonts.SEMIBOLD, 15), top);
		String who = minecraft.getUser() == null ? "" : minecraft.getUser().getName();
		c.label("Welcome back, " + who, SIDE_X, top + 26, 9, Theme.TEXT_FAINT, Fonts.MEDIUM);

		float y = Math.max(118, dh / 2 - menu.size() * ROW_H / 2 - 20);
		int hover = -1;
		for (int i = 0; i < menu.size(); i++) {
			float ry = y + i * (ROW_H + 4);
			if (c.mouseX() >= SIDE_X - 8 && c.mouseX() <= SIDE_X + SIDE_W && c.mouseY() >= ry && c.mouseY() <= ry + ROW_H) {
				hover = i;
			}
		}
		menu.hover(hover);
		int active = menu.active(panel);
		int target = hover >= 0 ? hover : active;
		pillShow.target = target >= 0 ? 1 : 0;
		if (target >= 0) {
			float ty = y + target * (ROW_H + 4);
			float tw = 37 + ui.textWidth(menu.get(target).label(), Fonts.SEMIBOLD, 12.5f) + 16;
			if (pillShow.x < 0.05) {
				pill.snap(ty);
				pillW.snap(tw);
			}
			pill.target = ty;
			pillW.target = tw;
		}
		float show = clamp(pillShow.xf());
		if (show > 0.01f) {
			float py = pill.xf();
			float pw = Math.max(30, pillW.xf());
			ui.alpha(show);
			ui.glass(SIDE_X - 10, py, pw, ROW_H, ROW_H / 2);
			ui.fill(SIDE_X - 10, py, pw, ROW_H, ROW_H / 2, Theme.BLACK_59);
			ui.ring(SIDE_X - 10, py, pw, ROW_H, ROW_H / 2, 1, Theme.WELL_HOVER);
			ui.fill(SIDE_X - 4, py + ROW_H / 2 - 7, 3, 14, 1.5f, (Math.round(0xFF * show) << 24) | Theme.rgb(c.accent()));
			ui.alpha(1);
		}
		for (int i = 0; i < menu.size(); i++) {
			TitleMenu.Item item = menu.get(i);
			float ry = y + i * (ROW_H + 4);
			float t = ease(clamp((float) (c.time() - 0.12 - i * 0.055) / 0.45f));
			float slide = (1 - t) * -26;
			boolean on = i == hover || i == active;
			boolean disabled = menu.disabled(item);
			float press = menu.press(i);
			if (i < lit.length) {
				lit[i] = c.approach(lit[i], on ? 1 : 0, 16);
			}
			float l = i < lit.length ? lit[i] : on ? 1 : 0;
			float nudge = 5 * ease(l) - 2 * press * press;
			int colour = disabled ? Theme.TEXT_WHISPER : ((Math.round(0xC7 + (0xFF - 0xC7) * l)) << 24) | Theme.WHITE_RGB;

			ui.alpha(t);
			float cy = ry + ROW_H / 2;
			Icons.draw(g, item.icon(), (SIDE_X + 6.5f + slide + nudge) * s, cy * s, 13 * s, fade(colour, t));
			c.label(item.label(), SIDE_X + 22 + slide + nudge, cy, 12.5f, colour, Fonts.SEMIBOLD);
			if (!disabled) {
				menu.hit(i, SIDE_X - 10, ry, SIDE_X + SIDE_W, ry + ROW_H);
			}
		}
		ui.alpha(intro);

		float by = dh - 44;
		float x = SIDE_X;
		String[] links = {"Language", "Accessibility", "Credits"};
		Runnable[] actions = {
				() -> minecraft.gui.setScreen(new LanguageSelectScreen(this, minecraft.options, minecraft.getLanguageManager())),
				() -> minecraft.gui.setScreen(new AccessibilityOptionsScreen(this, minecraft.options)),
				() -> minecraft.gui.setScreen(new CreditsAndAttributionScreen(this))};
		for (int i = 0; i < links.length; i++) {
			float w = ui.textWidth(links[i], Fonts.MEDIUM, 8.5f);
			boolean over = c.mouseX() >= x - 2 && c.mouseX() <= x + w + 2 && c.mouseY() >= by - 6 && c.mouseY() <= by + 6;
			c.label(links[i], x, by, 8.5f, over ? Theme.TEXT_BRIGHT : Theme.TEXT_GHOST, Fonts.MEDIUM);
			c.hit(x - 2, by - 6, x + w + 2, by + 6, actions[i]);
			x += w + 12;
		}
		String version = "Minecraft " + SharedConstants.getCurrentVersion().name() + "  ·  Temple.nz";
		c.label(version, SIDE_X, dh - 24, 8, Theme.TEXT_WHISPER, Fonts.MEDIUM);
		ui.alpha(1);
	}

	private void drawOrbit(Ui ui, GuiGraphicsExtractor g, float dw, float dh, float open) {
		float s = c.s();
		float calm = 1 - ease(open);
		float top = Math.max(34, dh * 0.15f);
		float rightX = Math.min(dw - 150, dw * 0.78f);
		float rightY = Math.min(dh - 3 * (ROW_H + 4) - 12, dh * 0.7f);
		float[][] at = new float[menu.size()][];
		float[] group = new float[menu.size()];
		int lower = 0;
		for (int i = 0; i < menu.size(); i++) {
			TitleMenu.Item item = menu.get(i);
			if (item.panel() != TitlePanel.NONE) {
				at[i] = new float[] {SIDE_X, top + i * (ROW_H + 4)};
				group[i] = 1;
			} else if (item.label().equals("Quit")) {
				float w = itemWidth(ui, item);
				at[i] = new float[] {dw / 2 - w / 2 + 10, dh / 2 - ROW_H / 2};
				group[i] = calm;
			} else {
				at[i] = new float[] {rightX, rightY + lower++ * (ROW_H + 4)};
				group[i] = calm;
			}
		}
		int hover = -1;
		for (int i = 0; i < menu.size(); i++) {
			float w = itemWidth(ui, menu.get(i));
			if (group[i] > 0.5f && c.mouseX() >= at[i][0] - 10 && c.mouseX() <= at[i][0] - 10 + w && c.mouseY() >= at[i][1] && c.mouseY() <= at[i][1] + ROW_H) {
				hover = i;
			}
		}
		menu.hover(hover);

		float appear = ease(clamp((float) (c.time() - 0.05) / 0.6f)) * calm;
		if (appear > 0.01f) {
			float ny = Math.max(top + 2 * (ROW_H + 4) + 40, dh * 0.62f);
			ui.alpha(appear);
			c.label("Orbiting", SIDE_X, ny, 9, Theme.TEXT_PALE, Fonts.MEDIUM);
			LogoMark.draw(g, (SIDE_X - MARK_INSET) * s, (ny + 16) * s, 22 * s, fade(Theme.TEXT, appear));
			c.label("Temple.nz", SIDE_X + 25, ny + 27, 15, Theme.TEXT, Fonts.SEMIBOLD);
			discordChip(ui, g, SIDE_X + 35 + ui.textWidth("Temple.nz", Fonts.SEMIBOLD, 15), ny + 27);
		}

		for (int i = 0; i < menu.size(); i++) {
			TitleMenu.Item item = menu.get(i);
			float x = at[i][0];
			float ry = at[i][1];
			float t = ease(clamp((float) (c.time() - 0.12 - i * 0.055) / 0.45f)) * group[i];
			boolean active = item.panel() != TitlePanel.NONE && item.panel() == panel;
			boolean disabled = menu.disabled(item);
			float press = menu.press(i);
			if (i < lit.length) {
				lit[i] = c.approach(lit[i], i == hover || active ? 1 : 0, 16);
			}
			float l = i < lit.length ? lit[i] : 0;
			if (t < 0.01f) {
				continue;
			}
			float w = itemWidth(ui, item);
			if (l > 0.01f) {
				ui.alpha(t * l);
				ui.glass(x - 10, ry, w, ROW_H, ROW_H / 2);
				ui.fill(x - 10, ry, w, ROW_H, ROW_H / 2, Theme.BLACK_59);
				ui.ring(x - 10, ry, w, ROW_H, ROW_H / 2, 1, Theme.WELL_HOVER);
				if (active) {
					ui.fill(x - 4, ry + ROW_H / 2 - 7, 3, 14, 1.5f, (Math.round(0xFF * l) << 24) | Theme.rgb(c.accent()));
				}
			}
			float nudge = (item.label().equals("Quit") ? 0 : 3 * ease(l)) - 2 * press * press;
			int colour = disabled ? Theme.TEXT_WHISPER : ((Math.round(0xC7 + (0xFF - 0xC7) * l)) << 24) | Theme.WHITE_RGB;
			ui.alpha(t);
			float cy = ry + ROW_H / 2;
			Icons.draw(g, item.icon(), (x + 6.5f + nudge) * s, cy * s, 13 * s, fade(colour, t));
			c.label(item.label(), x + 22 + nudge, cy, 12.5f, colour, Fonts.SEMIBOLD);
			if (!disabled && group[i] > 0.5f) {
				menu.hit(i, x - 10, ry, x - 10 + w, ry + ROW_H);
			}
		}
		ui.alpha(clamp((float) (c.time() / 0.9)) * calm);
		String version = "Minecraft " + SharedConstants.getCurrentVersion().name() + "  ·  Temple.nz";
		c.label(version, SIDE_X, dh - 24, 8, Theme.TEXT_WHISPER, Fonts.MEDIUM);
		ui.alpha(1);
	}

	private void discordChip(Ui ui, GuiGraphicsExtractor g, float x, float cy) {
		float s = c.s();
		String text = "Discord";
		float h = 18;
		float w = 29 + ui.textWidth(text, Fonts.SEMIBOLD, 9);
		float y = cy - h / 2;
		boolean over = c.mouseX() >= x && c.mouseX() <= x + w && c.mouseY() >= y && c.mouseY() <= y + h;
		float hov = c.glow("link:discord", over);
		float in = c.pressed("link:discord");
		ui.glass(x + in, y + in, w - in * 2, h - in * 2, h / 2 - in);
		ui.fill(x + in, y + in, w - in * 2, h - in * 2, h / 2 - in, mix(Theme.BLACK_24, 0xB35865F2, hov));
		ui.ring(x + in, y + in, w - in * 2, h - in * 2, h / 2 - in, 1, mix(Theme.WELL_HOVER, Theme.WHITE_4D, hov));
		int colour = mix(Theme.TEXT_LIGHT, Theme.TEXT, hov);
		Icons.draw(g, Icons.Icon.DISCORD, (x + 13) * s, cy * s, 11 * s, fade(colour, ui.alpha()));
		c.label(text, x + 22, cy, 9, colour, Fonts.SEMIBOLD);
		c.hit(x, y, x + w, y + h, () -> c.press("link:discord", () -> openLink(DISCORD_URL)));
		c.buttonCentres().put("link:discord", new float[] {x + w / 2, cy});
	}

	private float itemWidth(Ui ui, TitleMenu.Item item) {
		return 37 + ui.textWidth(item.label(), Fonts.SEMIBOLD, 12.5f) + 6;
	}

	private void toggle(TitlePanel which) {
		if (panel == which) {
			closePanel();
			return;
		}
		boolean switched = panel != TitlePanel.NONE;
		if (!switched) {
			UiSounds.panel(true);
		}
		panel = which;
		list.reset(switched);
		content(which).load();
	}

	private void closePanel() {
		if (panel != TitlePanel.NONE) {
			UiSounds.panel(false);
			panel = TitlePanel.NONE;
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
			return super.mouseClicked(event, doubleClick);
		}
		double x = event.x() / c.s();
		double y = event.y() / c.s();
		List<TitleCanvas.Hit> hits = c.hits();
		for (int i = hits.size() - 1; i >= 0; i--) {
			TitleCanvas.Hit hit = hits.get(i);
			if (hit.contains(x, y)) {
				if (hit.sound()) {
					UiSounds.soft();
				}
				hit.action().run();
				return true;
			}
		}
		if (panel != TitlePanel.NONE && x > SIDE_X + SIDE_W) {
			closePanel();
			return true;
		}
		if (x > SIDE_X + SIDE_W && song.shown() < 0.5f && !blackHole() && TitleScene.get().available()) {
			TitleScene.get().press(event.x(), event.y(), width, height);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && !blackHole() && TitleScene.get().available()) {
			TitleScene.get().drag(event.x(), event.y(), width, height);
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && !blackHole() && TitleScene.get().available()) {
			int letter = TitleScene.get().pressedLetter();
			if (TitleScene.get().release() && letter >= 0) {
				UiSounds.note(letter);
			}
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (panel != TitlePanel.NONE) {
			list.scrolled(sy);
			return true;
		}
		return super.mouseScrolled(mx, my, sx, sy);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (panel != TitlePanel.NONE) {
			if (key == InputConstants.KEY_ESCAPE) {
				closePanel();
				return true;
			}
			if (list.key(key, content(panel))) {
				return true;
			}
		}
		return super.keyPressed(event);
	}

	private static void openLink(String url) {
		nz.temple.client.compat.Platform.openUri(url);
	}
}
