package nz.temple.client.render;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix3x2fStack;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import nz.temple.TempleNz;

public final class LogoMark {
	private static final float UNIT = 128f;

	private static final float[][] SHAPES = {
			{64, 4, 126, 50, 126, 68, 64, 24, 2, 68, 2, 50},
			{12, 72, 116, 72, 116, 88, 12, 88},
			{54, 88, 74, 88, 74, 108, 64, 124, 54, 108},
			{92, 88, 112, 88, 112, 106, 104, 114, 92, 114},
			{16, 88, 36, 88, 36, 100, 30, 100, 30, 107, 22, 107, 22, 99, 16, 99},
			{24, 110, 31, 110, 31, 116, 24, 116},
			{33, 118, 38, 118, 38, 123, 33, 123},
			{18, 120, 22, 120, 22, 124, 18, 124},
	};

	private LogoMark() {
	}

	public static float width(float size) {
		return size;
	}

	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "textures/gui/logo.png");
	private static final int TEXTURE_SIZE = 192;

	public static void draw(GuiGraphicsExtractor g, float x, float y, float size, int argb) {
		int s = Math.max(1, Math.round(size));
		g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, Math.round(x), Math.round(y), 0, 0, s, s,
				TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE);
	}

	public static void drawSpinning(GuiGraphicsExtractor g, float x, float y, float size, int argb, double time) {
		double angle = time * 0.45;
		float cos = (float) Math.cos(angle);
		float sin = (float) Math.sin(angle);
		float face = Math.max(0.08f, Math.abs(cos));
		int alpha = (argb >>> 24) & 0xFF;
		if (alpha == 0) {
			alpha = 0xFF;
		}
		int side = Math.round(size);
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(x + size / 2, y + size / 2);
		pose.scale(face, 1);
		pose.translate(-size / 2, -size / 2);

		int layers = 10;
		float depth = size * 0.1f * Math.abs(sin) / Math.max(face, 0.08f);
		float direction = Math.signum(sin) * Math.signum(cos == 0 ? 1 : cos);
		for (int i = layers; i >= 1; i--) {
			float offset = depth * i / layers * -direction;
			float shade = 0.20f + 0.55f * (1 - (float) i / layers);
			pose.pushMatrix();
			pose.translate(offset, 0);
			blit(g, 0, 0, side, side, alpha << 24 | shade(shade));
			pose.popMatrix();
		}
		blit(g, 0, 0, side, side, alpha << 24 | 0xFFFFFF);
		pose.popMatrix();

		float gleam = Math.max(0, cos) * Math.abs(sin);
		if (gleam > 0.05f) {
			float band = Math.max(1, size * face * 0.18f);
			float gx = x + size / 2 + size * face * 0.45f * sin - band / 2;
			g.fill(Math.round(gx), Math.round(y + size / 6), Math.round(gx + band), Math.round(y + size - size / 6),
					Math.round(gleam * 38) << 24 | 0xFFFFFF);
		}
	}

	private static void blit(GuiGraphicsExtractor g, int x, int y, int w, int h, int tint) {
		g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, w, h, TEXTURE_SIZE, TEXTURE_SIZE,
				TEXTURE_SIZE, TEXTURE_SIZE, tint);
	}

	private static int shade(float brightness) {
		int v = Math.max(0, Math.min(255, Math.round(brightness * 255)));
		return v << 16 | v << 8 | v;
	}

	public static void drawGeometry(GuiGraphicsExtractor g, float x, float y, float size, int argb) {
		float scale = size / UNIT;
		for (float[] shape : SHAPES) {
			fillPolygon(g, shape, x, y, scale, argb);
		}
	}

	private static int tint(int argb) {
		int alpha = (argb >>> 24) & 0xFF;
		return (alpha == 0 ? 0xFF : alpha) << 24 | 0xFFFFFF;
	}

	private static void fillPolygon(GuiGraphicsExtractor g, float[] poly, float ox, float oy, float scale, int argb) {
		int points = poly.length / 2;
		float minY = Float.MAX_VALUE;
		float maxY = -Float.MAX_VALUE;
		for (int i = 0; i < points; i++) {
			float py = oy + poly[i * 2 + 1] * scale;
			minY = Math.min(minY, py);
			maxY = Math.max(maxY, py);
		}
		int y0 = (int) Math.floor(minY);
		int y1 = (int) Math.ceil(maxY);
		float[] crossings = new float[points];
		for (int y = y0; y < y1; y++) {
			float sampleY = y + 0.5f;
			int found = 0;
			for (int i = 0; i < points; i++) {
				int j = (i + 1) % points;
				float ay = oy + poly[i * 2 + 1] * scale;
				float by = oy + poly[j * 2 + 1] * scale;
				if (ay == by || sampleY < Math.min(ay, by) || sampleY >= Math.max(ay, by)) {
					continue;
				}
				float ax = ox + poly[i * 2] * scale;
				float bx = ox + poly[j * 2] * scale;
				crossings[found++] = ax + (sampleY - ay) / (by - ay) * (bx - ax);
			}
			if (found < 2) {
				continue;
			}
			java.util.Arrays.sort(crossings, 0, found);
			for (int i = 0; i + 1 < found; i += 2) {
				int left = Math.round(crossings[i]);
				int right = Math.round(crossings[i + 1]);
				if (right > left) {
					g.fill(left, y, right, y + 1, argb);
				}
			}
		}
	}
}
