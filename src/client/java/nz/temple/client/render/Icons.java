package nz.temple.client.render;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;
import nz.temple.TempleNz;
import nz.temple.module.Category;

public final class Icons {
	private static final Identifier ATLAS = Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "textures/gui/icons.png");
	private static final int CELL = 32;
	private static final int COLS = 8;
	private static final int ATLAS_W = 256;
	private static final int ATLAS_H = 256;

	public enum Icon {
		CLOSE, CHEVRON_DOWN, CHEVRON_RIGHT, SHARE, DOWNLOAD, LIGHTBULB, SEARCH, SWORDS,
		SKULL, WIND, EYE, SPARKLES, PICKAXE, USER, SETTINGS, MOVE,
		CHECK, RESET, LAYOUT, SLIDERS, KEYBOARD, PLAY, COPY, PASTE,
		UNDO, INFO, GRIP, SHIELD, HEART, GAUGE, ROCKET, CROSSHAIR,
		PALETTE, REFRESH, SMILE, PACKAGE, TRASH, DROPLET, MAP,
		MENU_STYLE,
		PAUSE, SKIP_BACK, SKIP_FORWARD, MUSIC, GLOBE, SERVER, PLUS, PENCIL,
		LOG_OUT, ARROW_LEFT, USERS, MOUNTAIN, CLOCK, FOLDER, SIGNAL, LINK,
		SUN, MOON,
		DISCORD
	}

	private Icons() {
	}

	public static void draw(GuiGraphicsExtractor g, Icon icon, float cx, float cy, float size, int argb) {
		if (size <= 0.5f || (argb >>> 24) == 0) {
			return;
		}
		int i = icon.ordinal();
		int u = (i % COLS) * CELL;
		int v = (i / COLS) * CELL;
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(cx - size / 2, cy - size / 2);
		pose.scale(size / CELL, size / CELL);
		g.blit(RenderPipelines.GUI_TEXTURED, ATLAS, 0, 0, u, v, CELL, CELL, CELL, CELL, ATLAS_W, ATLAS_H, argb);
		pose.popMatrix();
	}

	public static void drawFlipped(GuiGraphicsExtractor g, Icon icon, float cx, float cy, float size, int argb) {
		if (size <= 0.5f || (argb >>> 24) == 0) {
			return;
		}
		int i = icon.ordinal();
		int u = (i % COLS) * CELL;
		int v = (i / COLS) * CELL;
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(cx + size / 2, cy + size / 2);
		pose.rotate((float) Math.PI);
		pose.scale(size / CELL, size / CELL);
		g.blit(RenderPipelines.GUI_TEXTURED, ATLAS, 0, 0, u, v, CELL, CELL, CELL, CELL, ATLAS_W, ATLAS_H, argb);
		pose.popMatrix();
	}

	public static Icon of(Category category) {
		if (category == null) {
			return Icon.SEARCH;
		}
		return switch (category) {
			case COMBAT -> Icon.SWORDS;
			case HVH -> Icon.SKULL;
			case MOVEMENT -> Icon.WIND;
			case RENDER -> Icon.EYE;
			case COSMETICS -> Icon.SPARKLES;
			case WORLD -> Icon.PICKAXE;
			case PLAYER -> Icon.USER;
			case CLIENT -> Icon.SETTINGS;
		};
	}
}
