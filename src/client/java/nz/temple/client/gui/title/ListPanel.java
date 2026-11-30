package nz.temple.client.gui.title;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import nz.temple.anim.Spring;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

import static nz.temple.client.gui.title.TitleCanvas.clamp;
import static nz.temple.client.gui.title.TitleCanvas.ease;
import static nz.temple.client.gui.title.TitleCanvas.fade;
import static nz.temple.client.gui.title.TitleCanvas.mix;

public final class ListPanel {
	private static final float SIDE_X = Theme.TITLE_SIDE_X;
	private static final float SIDE_W = Theme.TITLE_SIDE_W;
	private static final float PANEL_GAP = Theme.TITLE_PANEL_GAP;

	private final TitleCanvas c;
	private final Spring scroll = new Spring(0, 260, 30);
	private double scrollTarget;
	private int selected = -1;
	private long lastClickTime;
	private int lastClickRow = -1;
	private double swappedAt = -100;

	public ListPanel(TitleCanvas c) {
		this.c = c;
	}

	public Spring scrollSpring() {
		scroll.target = scrollTarget;
		return scroll;
	}

	public void reset(boolean switched) {
		if (switched) {
			swappedAt = c.time();
		}
		selected = -1;
		scrollTarget = 0;
		scroll.snap(0);
	}

	public int selected() {
		return selected;
	}

	public void select(int index) {
		selected = index;
	}

	public void scrolled(double clicks) {
		scrollTarget -= clicks * 40;
	}

	public boolean key(int key, PanelContent content) {
		int rows = content.rows();
		if (key == InputConstants.KEY_DOWN && rows > 0) {
			selected = Math.min(rows - 1, selected + 1);
			return true;
		}
		if (key == InputConstants.KEY_UP && rows > 0) {
			selected = Math.max(0, selected - 1);
			return true;
		}
		if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) && selected >= 0) {
			content.activate(selected);
			return true;
		}
		if (key == InputConstants.KEY_DELETE && selected >= 0) {
			content.delete(selected, () -> selected = -1);
			return true;
		}
		if (key == InputConstants.KEY_F5 && content.refreshable()) {
			content.load();
			return true;
		}
		return false;
	}

	private float panelX(float dw) {
		return SIDE_X + SIDE_W + PANEL_GAP;
	}

	public void draw(Ui ui, GuiGraphicsExtractor g, float dw, float dh, float open, PanelContent content) {
		float e = ease(open);
		float x = panelX(dw) + (1 - e) * 60;
		float y = 28;
		float w = dw - panelX(dw) - 30;
		float h = dh - 56;
		ui.alpha(e);
		ui.glass(x, y, w, h, 20);
		ui.fill(x, y, w, h, 20, Theme.TITLE_PANEL);
		ui.ring(x, y, w, h, 20, 1, Theme.HAIRLINE);
		c.hit(x, y, x + w, y + h, () -> { }, false);
		float swap = clamp((float) ((c.time() - swappedAt) / 0.3));
		float panelAlpha = e * ease(swap);
		float lift = (1 - ease(swap)) * 6;
		open = Math.min(open, clamp((float) ((c.time() - swappedAt) / 0.55)));
		ui.alpha(panelAlpha);
		c.label(content.title(), x + 22, y + 26 + lift, 17, Theme.TEXT, Fonts.SEMIBOLD);
		c.label(content.subtitle(), x + 22, y + 44 + lift, 9, Theme.TEXT_PALE, Fonts.MEDIUM);

		float ax = x + w - 20;
		for (PanelContent.HeaderAction act : content.headerActions()) {
			float bw = 33 + ui.textWidth(act.label(), Fonts.SEMIBOLD, 9.5f);
			ax -= bw;
			pillButton(ui, g, ax, y + 20, bw, 26, act.label(), act.icon(), act.action(), act.accent());
			ax -= 8;
		}

		float listX = x + 14;
		float listY = y + 64;
		float listW = w - 28;
		float listH = h - 64 - 58;
		int rows = content.rows();
		float rowH = 50;
		float gap = 6;
		float listContent = rows * (rowH + gap) + 4;
		double max = Math.max(0, listContent - listH);
		scrollTarget = Math.max(0, Math.min(max, scrollTarget));
		float sc = (float) Math.max(0, Math.min(max, scroll.x));
		ui.clip(listX - 2, listY, listX + listW + 2, listY + listH, true);
		if (rows == 0) {
			String empty = content.emptyText();
			float ew = ui.textWidth(empty, Fonts.MEDIUM, 10);
			c.label(empty, listX + (listW - ew) / 2, listY + 60, 10, Theme.TEXT_PALE, Fonts.MEDIUM);
		}
		for (int i = 0; i < rows; i++) {
			float ry = listY + 3 + i * (rowH + gap) - sc;
			if (ry + rowH < listY || ry > listY + listH) {
				continue;
			}
			float stagger = ease(clamp((open - 0.3f - i * 0.04f) / 0.5f));
			ui.alpha(panelAlpha * stagger);
			ry += (1 - stagger) * 8;
			boolean over = c.over(listX, Math.max(ry, listY), listX + listW, Math.min(ry + rowH, listY + listH));
			boolean sel = i == selected;
			String key = content.rowKey(i);
			float hov = c.glow(key, over);
			float pick = c.glow(key + ":selected", sel);
			int rest = mix(Theme.WHITE_0F, Theme.HAIRLINE, hov);
			ui.fill(listX, ry, listW, rowH, 12, mix(rest, Theme.withAlpha(c.accent(), 0x2E), pick));
			if (pick > 0.01f) {
				ui.ring(listX, ry, listW, rowH, 12, 1, fade(Theme.withAlpha(c.accent(), 0x8C), pick));
			}
			content.drawRow(ui, g, i, listX, ry, listW, rowH, panelAlpha * stagger);
			int index = i;
			c.rowHits().put(index, c.hit(listX, Math.max(ry, listY), listX + listW, Math.min(ry + rowH, listY + listH),
					() -> clickRow(index, content)));
		}
		ui.unclip();
		ui.alpha(panelAlpha);
		if (max > 0) {
			float track = listH - 8;
			float thumb = Math.max(24, track * listH / listContent);
			float ty = listY + 4 + (float) (sc / max) * (track - thumb);
			ui.fill(listX + listW + 4, ty, 3, thumb, 1.5f, Theme.WELL_STRONG);
		}

		float fy = y + h - 44;
		boolean any = selected >= 0 && selected < rows;
		float fx = x + w - 20;
		String primary = content.primaryLabel();
		float pw = 38 + ui.textWidth(primary, Fonts.SEMIBOLD, 10.5f);
		fx -= pw;
		primaryButton(ui, g, fx, fy, pw, 30, primary, Icons.Icon.PLAY, any, () -> content.activate(selected));
		fx -= 10;
		float ew = 33 + ui.textWidth("Delete", Fonts.SEMIBOLD, 9.5f);
		fx -= ew;
		pillButtonState(ui, g, fx, fy + 2, ew, 26, "Delete", Icons.Icon.TRASH, any, () -> content.delete(selected, () -> selected = -1), false);
		fx -= 8;
		float edw = 33 + ui.textWidth("Edit", Fonts.SEMIBOLD, 9.5f);
		fx -= edw;
		pillButtonState(ui, g, fx, fy + 2, edw, 26, "Edit", Icons.Icon.PENCIL, any, () -> content.edit(selected), false);
		c.label(content.hint(), x + 22, fy + 15, 8.5f, Theme.TEXT_TRACE, Fonts.MEDIUM);
		ui.alpha(1);
	}

	private void pillButton(Ui ui, GuiGraphicsExtractor g, float x, float y, float w, float h, String label, Icons.Icon icon,
			Runnable action, boolean accentTint) {
		pillButtonState(ui, g, x, y, w, h, label, icon, true, action, accentTint);
	}

	private void pillButtonState(Ui ui, GuiGraphicsExtractor g, float x, float y, float w, float h, String label, Icons.Icon icon,
			boolean enabled, Runnable action, boolean accentTint) {
		float s = c.s();
		boolean over = enabled && c.over(x, y, x + w, y + h);
		float hov = c.glow(label, over);
		float live = c.glow(label + ":enabled", enabled);
		float in = c.pressed(label);
		int base = accentTint ? Theme.withAlpha(c.accent(), 0x33) : Theme.WELL;
		int lit = accentTint ? Theme.withAlpha(c.accent(), 0x55) : Theme.WELL_ACTIVE;
		ui.fill(x + in, y + in, w - in * 2, h - in * 2, h / 2 - in, mix(base, lit, hov));
		int colour = mix(Theme.WHITE_4D, mix(Theme.TEXT_LIGHT, Theme.TEXT, hov), live);
		Icons.draw(g, icon, (x + 14) * s, (y + h / 2) * s, 11 * s, fade(colour, ui.alpha()));
		c.label(label, x + 24, y + h / 2, 9.5f, colour, Fonts.SEMIBOLD);
		if (enabled) {
			c.hit(x, y, x + w, y + h, () -> c.press(label, action));
		}
		c.buttonCentres().put(label, new float[] {x + w / 2, y + h / 2});
	}

	private void primaryButton(Ui ui, GuiGraphicsExtractor g, float x, float y, float w, float h, String label, Icons.Icon icon,
			boolean enabled, Runnable action) {
		float s = c.s();
		boolean over = enabled && c.over(x, y, x + w, y + h);
		int a = Theme.rgb(c.accent());
		float hov = c.glow(label, over);
		float live = c.glow(label + ":enabled", enabled);
		float in = c.pressed(label);
		int fill = mix(Theme.WELL, (Math.round(0xD9 + (0xF2 - 0xD9) * hov) << 24) | a, live);
		ui.fill(x + in, y + in, w - in * 2, h - in * 2, h / 2 - in, fill);
		int colour = mix(Theme.WHITE_4D, Theme.ON_GOLD, live);
		Icons.draw(g, icon, (x + 16) * s, (y + h / 2) * s, 11 * s, fade(colour, ui.alpha()));
		c.label(label, x + 27, y + h / 2, 10.5f, colour, Fonts.SEMIBOLD);
		if (enabled) {
			c.hit(x, y, x + w, y + h, () -> c.press(label, action));
		}
	}

	private void clickRow(int index, PanelContent content) {
		long now = System.currentTimeMillis();
		boolean twice = index == lastClickRow && now - lastClickTime < 350;
		lastClickRow = index;
		lastClickTime = now;
		selected = index;
		if (twice) {
			content.activate(index);
		}
	}
}
