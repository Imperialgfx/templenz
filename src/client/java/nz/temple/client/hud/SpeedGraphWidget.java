package nz.temple.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import nz.temple.client.modules.client.HudModule;
import nz.temple.client.render.Draw2D;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

final class SpeedGraphWidget implements HudWidget {
	private static final float EDGE = Theme.HUD_EDGE;

	private final HudContext ctx;
	private final Ui ui;
	private final HudModule settings;
	private final float[] speedSamples = new float[30 * 20];
	private int speedHead;
	private int speedCount;
	private int lastSpeedTick = Integer.MIN_VALUE;
	private float k = 1;

	SpeedGraphWidget(HudContext ctx) {
		this.ctx = ctx;
		this.ui = ctx.ui;
		this.settings = ctx.settings;
	}

	@Override
	public String id() {
		return "speedgraph";
	}

	@Override
	public String title() {
		return "Speed graph";
	}

	@Override
	public void update(HudContext f) {
		sampleSpeed(f.mc());
	}

	@Override
	public boolean wanted(HudContext f) {
		return settings.speedGraph.get();
	}

	@Override
	public void draw(HudContext f) {
		k = f.k();
		speedGraph(f.g(), f.dark(), f.gw(), f.gh(), f.delta().getGameTimeDeltaPartialTick(true));
	}

	private void sampleSpeed(Minecraft mc) {
		if (mc.player == null) {
			speedCount = 0;
			return;
		}
		int tick = mc.player.tickCount;
		if (tick == lastSpeedTick) {
			return;
		}
		if (tick < lastSpeedTick || tick - lastSpeedTick > 40) {
			speedCount = 0;
		}
		lastSpeedTick = tick;
		double dx = mc.player.getX() - mc.player.xo;
		double dy = mc.player.isFallFlying() ? mc.player.getY() - mc.player.yo : 0;
		double dz = mc.player.getZ() - mc.player.zo;
		speedSamples[speedHead] = (float) (Math.sqrt(dx * dx + dy * dy + dz * dz) * 20);
		speedHead = (speedHead + 1) % speedSamples.length;
		speedCount = Math.min(speedSamples.length, speedCount + 1);
	}

	private float smoothSample(float age) {
		int i = (int) Math.floor(age);
		float f = age - i;
		float a = (speedSample(Math.max(0, i - 1)) + speedSample(i) * 2 + speedSample(Math.min(speedCount - 1, i + 1))) / 4;
		int j = Math.min(speedCount - 1, i + 1);
		float b = (speedSample(Math.max(0, j - 1)) + speedSample(j) * 2 + speedSample(Math.min(speedCount - 1, j + 1))) / 4;
		return a + (b - a) * f;
	}

	private float speedSample(int age) {
		return speedSamples[Math.floorMod(speedHead - 1 - age, speedSamples.length)];
	}

	private final nz.temple.client.render.SmoothGraph speedGraphTexture = new nz.temple.client.render.SmoothGraph("speed");
	private float speedScale = 4;
	private long speedScaleNanos;

	private void speedGraph(GuiGraphicsExtractor g, boolean dark, int gw, int gh, float partial) {
		int span = Math.min(speedSamples.length, (int) Math.round(settings.graphLength.get() * 20));
		int n = Math.min(speedCount, span);
		float w = 132 * k;
		float h = 50 * k;
		float[] p = ctx.place("speedgraph", EDGE * 0.7f * k, gh - h - 64 * k, w, h, gw, gh);
		float radius = 9 * k;
		if (dark) {
			ctx.panel(p[0], p[1], w, h, 6 * k, k);
		} else {
			ctx.glassPanel(p[0], p[1], w, h, radius);
		}
		float now = n > 0 ? smoothSample(Math.min(n - 1, 1)) : 0;
		float peak = 0;
		for (int i = 0; i < n; i++) {
			peak = Math.max(peak, speedSample(i));
		}
		int accent = Theme.rgb(Theme.color(0));
		String value = HudFormat.of("%.1f", now);
		float hy = p[1] + 10.5f * k;
		ui.textMiddle(value, p[0] + 9 * k, hy, 10.5f * k, Theme.TEXT, Fonts.SEMIBOLD);
		ui.textMiddle("b/s", p[0] + 11.5f * k + ui.textWidth(value, Fonts.SEMIBOLD, 10.5f * k), hy + 0.5f * k, 7.5f * k, Theme.TEXT_PALE, Fonts.MEDIUM);
		String top = HudFormat.of("max %.1f", peak);
		ui.textMiddle(top, p[0] + w - 9 * k - ui.textWidth(top, Fonts.MEDIUM, 7.5f * k), hy + 0.5f * k, 7.5f * k, 0x73FFFFFF, Fonts.MEDIUM);

		float gx0 = p[0] + 7 * k;
		float gx1 = p[0] + w - 7 * k;
		float gy0 = p[1] + 21 * k;
		float gy1 = p[1] + h - 6 * k;
		float target = Math.max(4, peak * 1.15f);
		long nanos = System.nanoTime();
		float dt = speedScaleNanos == 0 ? 1 : Math.min(0.1f, (nanos - speedScaleNanos) / 1e9f);
		speedScaleNanos = nanos;
		speedScale = target > speedScale ? speedScale + (target - speedScale) * (1 - (float) Math.exp(-14 * dt))
				: speedScale + (target - speedScale) * (1 - (float) Math.exp(-2.5f * dt));
		float max = Math.max(target / 1.15f, speedScale);
		Draw2D.rect(g, gx0, gy1, gx1, gy1 + Math.max(0.5f, 0.5f * k), Theme.HAIRLINE);
		if (n < 2) {
			return;
		}
		float step = (gx1 - gx0) / Math.max(1, span - 1);
		float shift = Math.max(0, Math.min(1, partial));
		int columns = Math.max(2, Math.round((gx1 - gx0) / 1.5f));
		float[] values = new float[columns];
		int count = 0;
		float firstX = gx0;
		float colAges = (gx1 - gx0) / (columns - 1f) / step;
		float half = Math.max(0.75f, colAges * 0.75f);
		int subs = Math.max(3, (int) Math.ceil(half * 2 / 0.25f));
		for (int i = 0; i < columns; i++) {
			float x = gx0 + (gx1 - gx0) * i / (columns - 1f);
			float age = (gx1 - x) / step + shift;
			if (age > n - 1) {
				continue;
			}
			if (count == 0) {
				firstX = x;
			}
			float sum = 0;
			float weights = 0;
			for (int s = 0; s < subs; s++) {
				float u = (s + 0.5f) / subs * 2 - 1;
				float a = Math.max(0, Math.min(n - 1, age + u * half));
				float wgt = 1 - Math.abs(u) * 0.6f;
				sum += smoothSample(a) * wgt;
				weights += wgt;
			}
			values[count++] = Math.min(1, sum / weights / max);
		}
		speedGraphTexture.draw(g, firstX, gy0 - 3 * k, gx1 - firstX + 3 * k, gy1 - gy0 + 3 * k, values, count, accent, 1.1f * k);
	}
}
