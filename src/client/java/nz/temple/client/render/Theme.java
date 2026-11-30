package nz.temple.client.render;

import nz.temple.client.TempleNzClient;
import nz.temple.client.modules.client.HudModule;

public final class Theme {
	private static final int FALLBACK = 0xFF5AC8FA;

	public static final int GOLD = 0xFFE9B949;
	public static final int GOLD_LIGHT = 0xFFFFE3A1;
	public static final int GOLD_PALE = 0xFFFFD86A;
	public static final int GOLD_TEXT = 0xFFF3D38A;

	public static final int TEXT = 0xFFFFFFFF;
	public static final int TEXT_BRIGHT = 0xF2FFFFFF;
	public static final int TEXT_SOFT = 0xE6FFFFFF;
	public static final int TEXT_LIGHT = 0xE0FFFFFF;
	public static final int TEXT_MUTED = 0xCCFFFFFF;
	public static final int TEXT_DIM = 0xB8FFFFFF;
	public static final int TEXT_QUIET = 0xB3FFFFFF;
	public static final int TEXT_SUBTLE = 0xA8FFFFFF;
	public static final int TEXT_FAINT = 0x99FFFFFF;
	public static final int TEXT_PALE = 0x8CFFFFFF;
	public static final int TEXT_GHOST = 0x80FFFFFF;
	public static final int TEXT_HINT = 0x70FFFFFF;
	public static final int TEXT_TRACE = 0x66FFFFFF;
	public static final int TEXT_WHISPER = 0x59FFFFFF;

	public static final int OUTLINE = 0x55FFFFFF;
	public static final int WELL_STRONG = 0x40FFFFFF;
	public static final int WELL_ACTIVE = 0x33FFFFFF;
	public static final int WELL_LIT = 0x2EFFFFFF;
	public static final int WELL_HOVER = 0x26FFFFFF;
	public static final int HAIRLINE = 0x1FFFFFFF;
	public static final int WELL = 0x1AFFFFFF;
	public static final int HOVER = 0x16FFFFFF;
	public static final int HOVER_SOFT = 0x12FFFFFF;
	public static final int HOVER_ROW = 0x10FFFFFF;

	public static final int GREEN = 0xFF34C759;
	public static final int GREEN_SOFT = 0xFF7CE38B;
	public static final int MINT = 0xFF7CE0A0;
	public static final int RED = 0xFFFF453A;
	public static final int RED_SOFT = 0xFFFF6B6B;
	public static final int RED_WARM = 0xFFFF6B5A;
	public static final int RED_HURT = 0xFFFF3B30;
	public static final int ORANGE = 0xFFFF9F0A;
	public static final int ORANGE_TEXT = 0xFFFFC56B;
	public static final int YELLOW = 0xFFFFD60A;
	public static final int GREY = 0xFF8E8E93;
	public static final int BLUE_SOFT = 0xFF9CC8FF;
	public static final int PINK = 0xFFFF6B7A;
	public static final int DISCORD = 0xFF5865F2;

	public static final int OPAQUE = 0xFF000000;
	public static final int BLACK = 0xFF000000;
	public static final int WHITE_RGB = 0xFFFFFF;

	public static final int BLACK_E0 = 0xE0000000;
	public static final int BLACK_B0 = 0xB0000000;
	public static final int BLACK_90 = 0x90000000;
	public static final int BLACK_80 = 0x80000000;
	public static final int BLACK_73 = 0x73000000;
	public static final int BLACK_66 = 0x66000000;
	public static final int BLACK_60 = 0x60000000;
	public static final int BLACK_59 = 0x59000000;
	public static final int BLACK_50 = 0x50000000;
	public static final int BLACK_40 = 0x40000000;
	public static final int BLACK_33 = 0x33000000;
	public static final int BLACK_2E = 0x2E000000;
	public static final int BLACK_24 = 0x24000000;
	public static final int BLACK_8C = 0x8C000000;

	public static final int WHITE_F0 = 0xF0FFFFFF;
	public static final int WHITE_DD = 0xDDFFFFFF;
	public static final int WHITE_D9 = 0xD9FFFFFF;
	public static final int WHITE_C8 = 0xC8FFFFFF;
	public static final int WHITE_B0 = 0xB0FFFFFF;
	public static final int WHITE_A6 = 0xA6FFFFFF;
	public static final int WHITE_4D = 0x4DFFFFFF;
	public static final int WHITE_38 = 0x38FFFFFF;
	public static final int WHITE_24 = 0x24FFFFFF;
	public static final int WHITE_1C = 0x1CFFFFFF;
	public static final int WHITE_0F = 0x0FFFFFFF;

	public static final int GOLD_WASH = 0x40E9B949;
	public static final int GOLD_SLOT = 0x48E9B949;
	public static final int RED_SOFT_F0 = 0xF0FF6B6B;
	public static final int ON_GOLD = 0xFF15110A;

	public static final int INK = 0xFF0B0D12;
	public static final int HUD_PANEL = 0xD90B0D12;
	public static final int SCRIM = 0xFF05060A;
	public static final int TITLE_PANEL = 0xB00E1014;

	public static final int SIMPLE_SHELL = 0xFF0D0C10;
	public static final int SIMPLE_PANEL = 0xFF141318;
	public static final int SIMPLE_CARD = 0xFF1D1B22;
	public static final int SIMPLE_CARD_HOVER = 0xFF27252E;
	public static final int SIMPLE_EDGE = 0x12FFFFFF;
	public static final int SIMPLE_TEXT = 0xFFF4F4F7;
	public static final int SIMPLE_KNOB = 0xFFFAFAFC;
	public static final int SIMPLE_TRACK = 0xFF36343E;
	public static final int SIMPLE_FIELD = 0x1FFFFFFF;
	public static final int SIMPLE_HOVER = 0x14FFFFFF;

	public static final float MENU_WINDOW_W = 116;
	public static final float MENU_HEADER_H = 20;
	public static final float MENU_ROW_H = 15;
	public static final float MENU_SETTINGS_W = 240;
	public static final float MENU_SETTING_ROW_H = 15;
	public static final float MENU_SECTION_H = 13;
	public static final float MENU_SEARCH_HIT_H = 21;
	public static final float MENU_COLOR_PICKER_H = 62;
	public static final float MENU_PICKER_W = 190;
	public static final float MENU_RADIUS = 9;
	public static final float MENU_TEXT = 9.5f;
	public static final float MENU_SMALL = 8f;
	public static final float MENU_BUTTON_H = 15;
	public static final float MENU_TOP_INSET = 7;
	public static final float MENU_CORNER_BUTTON = 18;
	public static final float MENU_SEARCH_W = 180;
	public static final float MENU_SEARCH_H = 18;
	public static final float MENU_OPTION_H = 12;
	public static final float MENU_POPUP_W = 300;
	public static final float MENU_DIALOG_W = 246;
	public static final float MENU_TOOLTIP_W = 170;
	public static final float MENU_LIBRARY_W = 460;
	public static final float MENU_LIBRARY_H = 330;
	public static final float MENU_LIBRARY_ROW_H = 44;

	public static final float SIMPLE_RADIUS = 18;
	public static final float SIMPLE_PAD = 12;
	public static final float SIMPLE_ROW_H = 24;
	public static final float SIMPLE_SHELL_PAD = 8;
	public static final float SIMPLE_PANEL_GAP = 7;
	public static final float SIMPLE_TOOLBAR_H = 26;
	public static final float SIMPLE_TITLE = 14f;
	public static final float SIMPLE_LABEL = 9.5f;
	public static final float SIMPLE_SMALL = 8.5f;
	public static final float SIMPLE_TINY = 7.5f;
	public static final float SIMPLE_CARD_H = 40;
	public static final float SIMPLE_GAP = 6;

	public static final float HUD_EDGE = 10;
	public static final float HUD_CHIP_H = 17;
	public static final float HUD_CHIP_GAP = 4;
	public static final float HUD_CARD_W = 168;
	public static final float HUD_CARD_H = 54;
	public static final float HUD_WIDGET_MIN = 0.5f;
	public static final float HUD_WIDGET_MAX = 2.5f;

	public static final float TITLE_SIDE_X = 30;
	public static final float TITLE_SIDE_W = 214;
	public static final float TITLE_ROW_H = 30;
	public static final float TITLE_PANEL_GAP = 26;

	public static int withAlpha(int argb, int alpha) {
		return (Math.max(0, Math.min(255, alpha)) << 24) | (argb & 0xFFFFFF);
	}

	public static int fade(int argb, float factor) {
		return withAlpha(argb, Math.round(((argb >>> 24) & 0xFF) * Math.max(0, Math.min(1, factor))));
	}

	public static int rgb(int argb) {
		return argb & 0xFFFFFF;
	}
	private static HudModule hud;

	private Theme() {
	}

	private static HudModule hud() {
		if (hud == null && TempleNzClient.modules() != null) {
			hud = TempleNzClient.modules().get(HudModule.class);
		}
		return hud;
	}

	public static double time() {
		return System.nanoTime() / 1e9;
	}

	public static float intensity() {
		HudModule h = hud();
		return h == null ? 1f : h.effectIntensity.getFloat() / 100f;
	}

	public static int primary() {
		HudModule h = hud();
		return h == null ? FALLBACK : h.accent.get();
	}

	public static int secondary() {
		HudModule h = hud();
		return h == null ? 0xFFAF52DE : h.accent2.get();
	}

	public static int color(double offset) {
		HudModule h = hud();
		if (h == null) {
			return FALLBACK;
		}
		double t = time() * h.themeSpeed.get();
		return switch (h.themeMode.get()) {
			case "Gradient" -> Fx.lerp(h.accent.get(), h.accent2.get(), (Math.sin((t * 0.5 + offset) * Math.PI * 2) + 1) / 2);
			case "Rainbow" -> Fx.hue(t * 0.15 + offset);
			default -> h.accent.get();
		};
	}

	public static int flow(int a, int b, double offset) {
		HudModule h = hud();
		double speed = h == null ? 1 : h.themeSpeed.get();
		return Fx.lerp(a, b, (Math.sin((time() * speed * 0.5 + offset) * Math.PI * 2) + 1) / 2);
	}
}
