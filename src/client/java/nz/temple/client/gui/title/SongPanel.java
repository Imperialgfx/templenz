package nz.temple.client.gui.title;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import nz.temple.anim.Spring;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.LogoMark;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static nz.temple.client.gui.title.TitleCanvas.clamp;
import static nz.temple.client.gui.title.TitleCanvas.ease;
import static nz.temple.client.gui.title.TitleCanvas.ellipsize;
import static nz.temple.client.gui.title.TitleCanvas.fade;
import static nz.temple.client.gui.title.TitleCanvas.lerp;
import static nz.temple.client.gui.title.TitleCanvas.mix;
import static nz.temple.client.gui.title.TitleCanvas.smooth;

public final class SongPanel implements SongView {
	private static final float SIDE_X = Theme.TITLE_SIDE_X;
	private static final float MARK_INSET = 3;

	private final TitleCanvas c;
	private final TitleMenu menu;

	private float songShow;
	private String songKey = "";
	private double songKeyAt = -100;
	private float songProgress;
	private int songLine = -1;
	private double songLineAt = -100;
	private nz.temple.music.Lyrics songLyrics;
	private final Spring songScroll = new Spring(-1, 60, 15.5);
	private float songLyricMix;
	private float songDim;
	private final Spring songPill = new Spring(0, 320, 26);
	private final Spring songPillW = new Spring(0, 320, 28);
	private final Spring songPillShow = new Spring(0, 260, 22);

	public SongPanel(TitleCanvas c, TitleMenu menu) {
		this.c = c;
		this.menu = menu;
	}

	private static nz.temple.client.modules.render.Music music() {
		return nz.temple.client.TempleNzClient.module(nz.temple.client.modules.render.Music.class);
	}

	public boolean wanted() {
		nz.temple.client.modules.render.Music m = music();
		return m != null && m.songMenuActive();
	}

	@Override
	public float shown() {
		return songShow;
	}

	@Override
	public float advance() {
		if (wanted() && songShow < 1 && nz.temple.client.render.title.SongBackdrop.covers()) {
			songShow = 1;
		}
		songShow = c.approach(songShow, wanted() ? 1 : 0, 2.5f);
		return ease(songShow);
	}

	@Override
	public void draw(Ui ui, GuiGraphicsExtractor g, float dw, float dh, float open, float show, TitlePanel panel) {
		float s = c.s();
		nz.temple.client.modules.render.Music m = music();
		var track = m.nowPlaying();
		if (track == null) {
			return;
		}
		int accent = m.coverAccent();
		if (!track.key().equals(songKey)) {
			songKey = track.key();
			songKeyAt = c.time();
			songLine = -1;
			songLyrics = null;
		}
		nz.temple.music.Lyrics lyrics = m.songLyrics(track);
		boolean hasLyrics = lyrics != null && !lyrics.isEmpty();
		if (hasLyrics && songLyrics != lyrics) {
			songLyrics = lyrics;
			songScroll.snap(Math.max(-1, startedAt(lyrics, m.lyricTime(track))));
		}
		songLyricMix = c.approach(songLyricMix, hasLyrics ? 1 : 0, 3);
		float lm = smooth(songLyricMix);
		float change = ease(clamp((float) ((c.time() - songKeyAt) / 0.7)));
		float base = show * (1 - 0.95f * ease(open));
		ui.alpha(base);

		float top = 30;
		LogoMark.draw(g, (SIDE_X - MARK_INSET) * s, (top - 11) * s, 22 * s, fade(Theme.TEXT, ui.alpha()));
		c.label("Temple.nz", SIDE_X + 25, top, 15, Theme.TEXT, Fonts.SEMIBOLD);

		float cA = Math.min(dh * 0.46f, dw * 0.3f);
		float cB = Math.min(dh * 0.4f, dw * 0.25f);
		float cover = lerp(cA, cB, lm);
		float cxA = Math.max(SIDE_X, dw * 0.1f);
		float cxB = Math.max(SIDE_X, dw * 0.27f - cB / 2);
		float cx = lerp(cxA, cxB, lm);
		float cyA = dh * 0.44f - cA / 2;
		float cyB = Math.max(56, dh * 0.4f - cB / 2 - 40);
		float cy = lerp(cyA, cyB, lm) + (float) Math.sin(c.time() * 0.8) * 2;
		float breathe = track.playing() ? 0.5f + 0.5f * (float) Math.sin(c.time() * 1.6) : 0;
		ui.shadow(cx - 10, cy - 6, cover + 20, cover + 26, 24, 46 + 10 * breathe, (Math.round((0x70 + 0x30 * breathe) * ui.alpha()) << 24) | Theme.rgb(accent));
		ui.shadow(cx, cy + 8, cover, cover, 18, 24, Theme.BLACK_80);
		net.minecraft.resources.Identifier big = m.bigCover();
		float lift = (1 - change) * 10;
		songDim = c.approach(songDim, track.playing() ? 0 : 1, 6);
		if (big != null) {
			int px = m.bigCoverSize();
			var pose = g.pose();
			pose.pushMatrix();
			pose.translate(cx * s, (cy + lift) * s);
			pose.scale(cover * s / px, cover * s / px);
			g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, big, 0, 0, 0, 0, px, px, px, px, px, px,
					fade(mix(Theme.TEXT, 0xFFB8B8B8, songDim), ui.alpha() * change));
			pose.popMatrix();
		} else {
			ui.fill(cx, cy + lift, cover, cover, 16, Theme.WELL_ACTIVE);
			Icons.draw(g, Icons.Icon.MUSIC, (cx + cover / 2) * s, (cy + cover / 2 + lift) * s, 40 * s, fade(Theme.TEXT_MUTED, ui.alpha()));
		}

		float tx = lerp(cx + cover + 30, cx, lm);
		float tw = lerp(Math.max(120, dw - (cxA + cA + 30) - 40), Math.max(120, cB + 40), lm);
		float ty = lerp(cy + 14, cy + cover + 22, lm) + lift;
		float titleSize = lerp(26, 19, lm);
		ui.alpha(base * change);
		String state = track.playing() ? "NOW PLAYING" : "PAUSED";
		c.label(state, tx, ty, 8.5f, mix(Theme.OPAQUE | accent, Theme.TEXT, 0.35f), Fonts.SEMIBOLD);
		ty += lerp(22, 17, lm);
		List<String> title = wrapTitle(ui, track.title(), tw, titleSize);
		for (String line : title) {
			c.label(line, tx, ty, titleSize, Theme.TEXT, Fonts.SEMIBOLD);
			ty += titleSize + 3;
		}
		float artistSize = lerp(14, 12, lm);
		c.label(ellipsize(ui, track.artist(), Fonts.MEDIUM, artistSize, tw), tx, ty, artistSize, Theme.TEXT_LIGHT, Fonts.MEDIUM);
		ty += 18;
		if (!track.album().isEmpty() && !track.album().equals(track.title())) {
			c.label(ellipsize(ui, track.album(), Fonts.MEDIUM, 10, tw), tx, ty, 10, Theme.TEXT_PALE, Fonts.MEDIUM);
			ty += 14;
		}

		double pos = m.position(track);
		double length = track.duration();
		float barW = lerp(Math.min(tw, 300), cB, lm);
		float by = Math.max(ty + 12, (cy + cover - 46) * (1 - lm));
		float target = length > 0 ? (float) clamp((float) (pos / length)) : 0;
		songProgress = c.approach(songProgress, target, Math.abs(target - songProgress) > 0.05f ? 18 : 10);
		ui.fill(tx, by, barW, 3, 1.5f, Theme.WELL_LIT);
		if (length > 0) {
			ui.fill(tx, by, Math.max(3, barW * songProgress), 3, 1.5f, Theme.OPAQUE | accent);
			ui.fill(tx + barW * songProgress - 3.5f, by - 2, 7, 7, 3.5f, Theme.TEXT);
			c.label(clock(pos), tx, by + 12, 8, Theme.TEXT_FAINT, Fonts.MEDIUM);
			String left = "-" + clock(Math.max(0, length - pos));
			c.label(left, tx + barW - ui.textWidth(left, Fonts.MEDIUM, 8), by + 12, 8, Theme.TEXT_FAINT, Fonts.MEDIUM);
		}
		float ctrlY = by + 36;
		float mid = tx + barW / 2;
		songControl(ui, g, mid - 44, ctrlY, 15, Icons.Icon.SKIP_BACK, "song:prev", false, accent, () -> m.command("prev"));
		songControl(ui, g, mid, ctrlY, 19, track.playing() ? Icons.Icon.PAUSE : Icons.Icon.PLAY, "song:play", true, accent,
				() -> m.command("playpause"));
		songControl(ui, g, mid + 44, ctrlY, 15, Icons.Icon.SKIP_FORWARD, "song:next", false, accent, () -> m.command("next"));

		if (songLyrics != null && lm > 0.01f) {
			ui.alpha(base * lm);
			drawLyricColumn(ui, songLyrics, m.lyricTime(track), Math.max(cxB + cB + 60, dw * 0.5f), 64, dw - 50,
					dh - 76, accent, m.lyricColour(), (1 - lm) * 24);
		}

		drawSongMenu(ui, g, dw, dh, base, panel);
		ui.alpha(1);
	}

	private void drawLyricColumn(Ui ui, nz.temple.music.Lyrics lyrics, double lt, float x0, float y0, float x1, float y1, int accent,
			int colour, float shift) {
		List<nz.temple.music.Lyrics.Line> lines = lyrics.lines();
		int current = startedAt(lyrics, lt);
		int sung = lyrics.indexAt(lt);
		if (current != songLine) {
			songLine = current;
			songLineAt = c.time();
		}
		songScroll.target = Math.max(-1, current);
		Spring.advance(c.dt(), List.of(songScroll));
		float scroll = songScroll.xf();
		float width = x1 - x0;
		float anchor = y0 + (y1 - y0) * 0.38f;
		float base = ui.alpha();
		int whole = (int) Math.floor(scroll);
		int from = Math.max(0, whole - 7);
		int to = Math.min(lines.size() - 1, whole + 10);
		if (to < from) {
			return;
		}
		float[] heights = new float[to - from + 1];
		float[] sizes = new float[heights.length];
		for (int i = from; i <= to; i++) {
			float near = Math.max(0, 1 - Math.abs(i - scroll));
			float size = lerp(15, 21, smooth(near));
			sizes[i - from] = size;
			nz.temple.music.Lyrics.Line line = lines.get(i);
			int rows = line.gap() ? 1 : wrapWords(ui, line, size, width).size();
			heights[i - from] = line.gap() ? size * 1.4f : rows * size * 1.25f + size * 0.75f;
		}
		float before;
		if (whole < from) {
			before = (scroll - from) * heights[0] + heights[0] * 0.5f;
		} else {
			before = 0;
			for (int i = from; i < whole; i++) {
				before += heights[i - from];
			}
			float h = whole <= to ? heights[whole - from] : 0;
			before += h * 0.5f + h * (scroll - whole);
		}
		float y = anchor - before;
		for (int i = from; i <= to; i++) {
			float h = heights[i - from];
			float size = sizes[i - from];
			float d = Math.abs(i - scroll);
			float centre = y + h / 2;
			float edge = Math.min(clamp((centre - y0) / 60), clamp((y1 - centre) / 70));
			float a = lerp(1, 0.34f, clamp(d)) * lerp(1, 0.55f, clamp((d - 1) / 5)) * edge;
			if (a > 0.01f) {
				ui.alpha(base * a);
				nz.temple.music.Lyrics.Line line = lines.get(i);
				float rowY = y + size * 0.6f;
				if (line.gap()) {
					if (i == current) {
						drawGapDots(ui, line, lt, x0 + shift, rowY, size, colour);
					}
				} else {
					boolean live = i == sung;
					drawLyric(ui, line, lt, x0 + shift, rowY, size, width, accent, colour, live, i < current || i == current && !live);
				}
			}
			y += h;
		}
		ui.alpha(base);
	}

	private void drawGapDots(Ui ui, nz.temple.music.Lyrics.Line line, double lt, float x, float y, float size, int colour) {
		double span = Math.max(0.5, line.end() - line.start());
		float p = clamp((float) ((lt - line.start()) / span));
		for (int k = 0; k < 3; k++) {
			float lit = clamp(p * 3 - k);
			float pulse = 0.5f + 0.5f * (float) Math.sin(c.time() * 3 + k * 0.8);
			float r = size * (0.16f + 0.05f * pulse);
			ui.fill(x + k * size * 0.6f, y - r, r * 2, r * 2, r, fade(colour | Theme.OPAQUE, 0.3f + 0.7f * lit));
		}
	}

	private void drawLyric(Ui ui, nz.temple.music.Lyrics.Line line, double time, float x, float y, float size, float width, int accent,
			int colour, boolean live, boolean past) {
		List<List<Integer>> rows = wrapWords(ui, line, size, width);
		List<nz.temple.music.Lyrics.Word> words = line.words();
		float space = ui.textWidth(" ", Fonts.SEMIBOLD, size);
		int at = live ? line.wordAt(time) : -1;
		float rowY = y;
		for (List<Integer> row : rows) {
			float wx = x;
			for (int i : row) {
				String text = words.isEmpty() ? line.text() : words.get(i).text();
				int shade;
				float hop = 0;
				if (!live) {
					shade = Theme.rgb(colour) | (past ? 0xB3000000 : Theme.BLACK_8C);
				} else if (words.isEmpty() || i < at) {
					shade = colour | Theme.OPAQUE;
				} else if (i > at) {
					shade = Theme.rgb(colour) | Theme.BLACK_73;
				} else {
					nz.temple.music.Lyrics.Word w = words.get(i);
					float f = clamp((float) ((time - w.start()) / Math.max(0.05, w.end() - w.start())));
					shade = mix((Theme.rgb(colour)) | Theme.BLACK_8C, Theme.OPAQUE | accent, smooth(f));
					hop = 1.5f * (float) Math.sin(Math.PI * f);
				}
				c.label(text, wx, rowY - hop, size, shade, Fonts.SEMIBOLD);
				wx += ui.textWidth(text, Fonts.SEMIBOLD, size) + space;
			}
			rowY += size * 1.25f;
		}
	}

	private static List<List<Integer>> wrapWords(Ui ui, nz.temple.music.Lyrics.Line line, float size, float width) {
		List<List<Integer>> rows = new ArrayList<>();
		List<nz.temple.music.Lyrics.Word> words = line.words();
		if (words.isEmpty()) {
			rows.add(List.of(0));
			return rows;
		}
		float space = ui.textWidth(" ", Fonts.SEMIBOLD, size);
		List<Integer> row = new ArrayList<>();
		float w = 0;
		for (int i = 0; i < words.size(); i++) {
			float ww = ui.textWidth(words.get(i).text(), Fonts.SEMIBOLD, size);
			if (!row.isEmpty() && w + space + ww > width) {
				rows.add(row);
				row = new ArrayList<>();
				w = 0;
			}
			w += (row.isEmpty() ? 0 : space) + ww;
			row.add(i);
		}
		rows.add(row);
		return rows;
	}

	private static int startedAt(nz.temple.music.Lyrics lyrics, double time) {
		List<nz.temple.music.Lyrics.Line> lines = lyrics.lines();
		int lo = 0;
		int hi = lines.size() - 1;
		int found = -1;
		while (lo <= hi) {
			int mid = (lo + hi) >>> 1;
			if (lines.get(mid).start() <= time) {
				found = mid;
				lo = mid + 1;
			} else {
				hi = mid - 1;
			}
		}
		return found;
	}

	private static List<String> wrapTitle(Ui ui, String title, float max, float size) {
		List<String> out = new ArrayList<>();
		if (ui.textWidth(title, Fonts.SEMIBOLD, size) <= max) {
			out.add(title);
			return out;
		}
		String[] words = title.split(" ");
		StringBuilder line = new StringBuilder();
		int i = 0;
		for (; i < words.length; i++) {
			String candidate = line.isEmpty() ? words[i] : line + " " + words[i];
			if (ui.textWidth(candidate, Fonts.SEMIBOLD, size) > max && !line.isEmpty()) {
				break;
			}
			line = new StringBuilder(candidate);
		}
		out.add(ellipsize(ui, line.toString(), Fonts.SEMIBOLD, size, max));
		if (i < words.length) {
			out.add(ellipsize(ui, String.join(" ", java.util.Arrays.copyOfRange(words, i, words.length)), Fonts.SEMIBOLD, size, max));
		}
		return out;
	}

	private void songControl(Ui ui, GuiGraphicsExtractor g, float x, float y, float r, Icons.Icon icon, String key, boolean main, int accent,
			Runnable action) {
		float s = c.s();
		boolean over = Math.hypot(c.mouseX() - x, c.mouseY() - y) <= r;
		float hov = c.glow(key, over);
		float in = c.pressed(key);
		if (main) {
			ui.fill(x - r + in, y - r + in, (r - in) * 2, (r - in) * 2, r - in, mix(Theme.TEXT_BRIGHT, Theme.TEXT, hov));
			Icons.draw(g, icon, x * s, y * s, 14 * s, fade(Theme.OPAQUE | Theme.rgb(mix(Theme.OPAQUE | accent, Theme.BLACK, 0.55f)), ui.alpha()));
		} else {
			if (hov > 0.01f) {
				ui.fill(x - r, y - r, r * 2, r * 2, r, (Math.round(0x22 * hov) << 24) | Theme.WHITE_RGB);
			}
			Icons.draw(g, icon, x * s, y * s, 13 * s, fade(mix(Theme.TEXT_MUTED, Theme.TEXT, hov), ui.alpha()));
		}
		c.hit(x - r, y - r, x + r, y + r, () -> c.press(key, action));
	}

	private static String clock(double seconds) {
		int t = (int) Math.max(0, Math.round(seconds));
		return t / 60 + ":" + String.format(Locale.ROOT, "%02d", t % 60);
	}

	private void drawSongMenu(Ui ui, GuiGraphicsExtractor g, float dw, float dh, float base, TitlePanel panel) {
		float s = c.s();
		float h = 28;
		float gap = 6;
		float[] widths = new float[menu.size()];
		float total = -gap;
		for (int i = 0; i < menu.size(); i++) {
			widths[i] = 34 + ui.textWidth(menu.get(i).label(), Fonts.SEMIBOLD, 11);
			total += widths[i] + gap;
		}
		float y = dh - 30 - h / 2;
		float x = (dw - total) / 2;
		ui.alpha(base);
		ui.fill(x - 8, y - 6, total + 16, h + 12, (h + 12) / 2, Theme.BLACK_66);
		ui.ring(x - 8, y - 6, total + 16, h + 12, (h + 12) / 2, 1, Theme.HAIRLINE);
		int hover = -1;
		float bx = x;
		for (int i = 0; i < menu.size(); i++) {
			if (c.over(bx, y, bx + widths[i], y + h)) {
				hover = i;
			}
			bx += widths[i] + gap;
		}
		menu.hover(hover);
		int active = menu.active(panel);
		int target = hover >= 0 ? hover : active;
		songPillShow.target = target >= 0 ? 1 : 0;
		Spring.advance(c.dt(), List.of(songPill, songPillW, songPillShow));
		if (target >= 0) {
			float tx = x;
			for (int i = 0; i < target; i++) {
				tx += widths[i] + gap;
			}
			if (songPillShow.x < 0.05) {
				songPill.snap(tx);
				songPillW.snap(widths[target]);
			}
			songPill.target = tx;
			songPillW.target = widths[target];
		}
		float pillShowNow = clamp(songPillShow.xf());
		int accent = music().coverAccent();
		if (pillShowNow > 0.01f) {
			ui.alpha(base * pillShowNow);
			ui.fill(songPill.xf(), y, songPillW.xf(), h, h / 2, Theme.WELL_ACTIVE);
			ui.fill(songPill.xf() + songPillW.xf() / 2 - 8, y + h - 3, 16, 2, 1, Theme.OPAQUE | accent);
		}
		bx = x;
		for (int i = 0; i < menu.size(); i++) {
			TitleMenu.Item item = menu.get(i);
			float t = ease(clamp((float) (c.time() - 0.1 - i * 0.05) / 0.45f));
			boolean disabled = menu.disabled(item);
			float l = c.glow("songitem" + i, i == hover || i == active);
			int colour = disabled ? Theme.TEXT_WHISPER : ((Math.round(0xC7 + (0xFF - 0xC7) * l)) << 24) | Theme.WHITE_RGB;
			float rise = (1 - t) * 8;
			ui.alpha(base * t);
			Icons.draw(g, item.icon(), (bx + 15) * s, (y + h / 2 + rise) * s, 12 * s, fade(colour, base * t));
			c.label(item.label(), bx + 26, y + h / 2 + rise, 11, colour, Fonts.SEMIBOLD);
			if (!disabled) {
				menu.hit(i, bx, y, bx + widths[i], y + h);
			}
			c.buttonCentres().put("song:" + item.label(), new float[] {bx + widths[i] / 2, y + h / 2});
			bx += widths[i] + gap;
		}
		ui.alpha(1);
	}
}
