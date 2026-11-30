package nz.temple.client.map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix3x2fStack;
import nz.temple.client.render.Draw2D;
import nz.temple.client.util.ServerKey;
import nz.temple.client.util.Waypoints;

import java.util.List;

public final class MapRenderer {
	private MapRenderer() {
	}

	public record View(float sx, float sy, double cx, double cz, float scale, float angle) {
		public float[] toScreen(double x, double z) {
			double dx = (x - cx) * scale;
			double dz = (z - cz) * scale;
			if (angle != 0) {
				double c = Math.cos(angle);
				double s = Math.sin(angle);
				double rx = dx * c - dz * s;
				dz = dx * s + dz * c;
				dx = rx;
			}
			return new float[] {(float) (sx + dx), (float) (sy + dz)};
		}

		public double[] toWorld(double px, double py) {
			double dx = px - sx;
			double dz = py - sy;
			if (angle != 0) {
				double c = Math.cos(-angle);
				double s = Math.sin(-angle);
				double rx = dx * c - dz * s;
				dz = dx * s + dz * c;
				dx = rx;
			}
			return new double[] {cx + dx / scale, cz + dz / scale};
		}
	}

	public static void tiles(GuiGraphicsExtractor g, View v, float radiusPx, int limit) {
		MapStore store = MapStore.get();
		double half = radiusPx / v.scale();
		int tx0 = (int) Math.floor((v.cx() - half) / MapStore.TILE);
		int tx1 = (int) Math.floor((v.cx() + half) / MapStore.TILE);
		int tz0 = (int) Math.floor((v.cz() - half) / MapStore.TILE);
		int tz1 = (int) Math.floor((v.cz() + half) / MapStore.TILE);
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(v.sx(), v.sy());
		if (v.angle() != 0) {
			pose.rotate(v.angle());
		}
		for (MapStore.Tile t : store.tilesIn(tx0, tz0, tx1, tz1, limit)) {
			var id = store.texture(t);
			if (id == null) {
				continue;
			}
			float px = (float) ((t.tx * (double) MapStore.TILE - v.cx()) * v.scale());
			float pz = (float) ((t.tz * (double) MapStore.TILE - v.cz()) * v.scale());
			pose.pushMatrix();
			pose.translate(px, pz);
			pose.scale(v.scale(), v.scale());
			g.blit(id, 0, 0, MapStore.TILE, MapStore.TILE, 0, 1, 0, 1);
			pose.popMatrix();
		}
		pose.popMatrix();
	}

	public static void trail(GuiGraphicsExtractor g, View v, List<int[]> trail, float x0, float y0, float x1, float y1, int argb, float width) {
		float minStep = 2.5f;
		double cos = v.angle() != 0 ? Math.cos(v.angle()) : 1;
		double sin = v.angle() != 0 ? Math.sin(v.angle()) : 0;
		Cull cull = Cull.of(v, x0, y0, x1, y1);
		float[] at = new float[2];
		float lx = 0;
		float ly = 0;
		boolean hasLast = false;
		int qx = 0;
		int qz = 0;
		boolean haveQ = false;
		boolean pending = false;
		for (int[] p : trail) {
			int px = p[0];
			int pz = p[1];
			if (px == MapStore.BREAK) {
				hasLast = false;
				haveQ = false;
				pending = false;
				continue;
			}
			if (cull != null && skippable(cull, px, pz, haveQ, qx, qz)) {
				pending = true;
				qx = px;
				qz = pz;
				haveQ = true;
				continue;
			}
			if (pending) {
				screen(v, cos, sin, qx + 0.5, qz + 0.5, at);
				lx = at[0];
				ly = at[1];
				hasLast = true;
				pending = false;
			}
			qx = px;
			qz = pz;
			haveQ = true;
			screen(v, cos, sin, px + 0.5, pz + 0.5, at);
			float sx = at[0];
			float sy = at[1];
			if (hasLast) {
				float dx = sx - lx;
				float dy = sy - ly;
				if (dx * dx + dy * dy < minStep * minStep) {
					continue;
				}
				boolean visible = !(Math.max(sx, lx) < x0 || Math.min(sx, lx) > x1
						|| Math.max(sy, ly) < y0 || Math.min(sy, ly) > y1);
				if (visible) {
					nz.temple.client.render.Sprites.line(g, lx, ly, sx, sy, width, argb);
				}
			}
			lx = sx;
			ly = sy;
			hasLast = true;
		}
	}

	private static void screen(View v, double cos, double sin, double x, double z, float[] out) {
		double dx = (x - v.cx()) * v.scale();
		double dz = (z - v.cz()) * v.scale();
		if (v.angle() != 0) {
			double rx = dx * cos - dz * sin;
			dz = dx * sin + dz * cos;
			dx = rx;
		}
		out[0] = (float) (v.sx() + dx);
		out[1] = (float) (v.sy() + dz);
	}

	private record Cull(long bx0, long bz0, long bx1, long bz1, long cx, long cz, long near, long step2, long slack2) {
		private static final double NEAR_PX = 1 << 20;

		static Cull of(View v, float x0, float y0, float x1, float y1) {
			double scale = v.scale();
			if (!(scale >= 1e-4) || Double.isInfinite(scale) || !(x1 >= x0) || !(y1 >= y0)) {
				return null;
			}
			double e = 1.5 * 0x1p-24 * (Math.abs(v.sx()) + Math.abs(v.sy()) + 2 * NEAR_PX) + 1e-3;
			double near = Math.min(NEAR_PX / scale / 2, 1 << 29);
			double[][] corners = {v.toWorld(x0, y0), v.toWorld(x1, y0), v.toWorld(x0, y1), v.toWorld(x1, y1)};
			double minX = Double.POSITIVE_INFINITY;
			double minZ = Double.POSITIVE_INFINITY;
			double maxX = Double.NEGATIVE_INFINITY;
			double maxZ = Double.NEGATIVE_INFINITY;
			for (double[] c : corners) {
				minX = Math.min(minX, c[0]);
				minZ = Math.min(minZ, c[1]);
				maxX = Math.max(maxX, c[0]);
				maxZ = Math.max(maxZ, c[1]);
			}
			if (!Double.isFinite(minX) || !Double.isFinite(minZ) || !Double.isFinite(maxX) || !Double.isFinite(maxZ)
					|| Math.abs(v.cx()) > 1 << 30 || Math.abs(v.cz()) > 1 << 30) {
				return null;
			}
			long pad = (long) Math.ceil((3 * e + 1) / scale) + 1;
			long step = (long) Math.ceil((5.01 + 2 * e) / scale);
			long slack = (long) Math.ceil(2.5 / scale) + 1;
			return new Cull(
					clamp(Math.floor(minX) - pad), clamp(Math.floor(minZ) - pad),
					clamp(Math.ceil(maxX) + pad), clamp(Math.ceil(maxZ) + pad),
					(long) Math.floor(v.cx()), (long) Math.floor(v.cz()), (long) near,
					step * step, 2 * slack * slack);
		}

		private static long clamp(double x) {
			double lim = 0x1p31;
			return (long) Math.max(-lim, Math.min(lim, x));
		}
	}

	private static boolean skippable(Cull c, int px, int pz, boolean haveQ, int qx, int qz) {
		if (Math.abs(px - c.cx) > c.near || Math.abs(pz - c.cz) > c.near) {
			return false;
		}
		long out = Math.min(1L << 30, Math.max(Math.max(c.bx0 - px, px - c.bx1), Math.max(c.bz0 - pz, pz - c.bz1)));
		if (out <= 0) {
			return false;
		}
		if (!haveQ) {
			return true;
		}
		if (Math.abs(qx - c.cx) > c.near || Math.abs(qz - c.cz) > c.near) {
			return false;
		}
		long dx = (long) px - qx;
		long dz = (long) pz - qz;
		long d2 = dx * dx + dz * dz;
		return d2 >= c.step2 && out * out > 2 * d2 + c.slack2;
	}

	public static void players(GuiGraphicsExtractor g, View v, float dot, int argb) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		for (Player p : mc.level.players()) {
			if (p == mc.player) {
				continue;
			}
			float[] s = v.toScreen(p.getX(), p.getZ());
			Draw2D.circle(g, s[0], s[1], dot + 1, 0xC0000000);
			Draw2D.circle(g, s[0], s[1], dot, argb);
		}
	}

	public static double[] where(Waypoints.Waypoint w, String dim) {
		return w.showsIn(dim) ? w.in(dim) : null;
	}

	public static String dimension() {
		String d = ServerKey.dimension();
		return d == null ? "overworld" : d;
	}
}
