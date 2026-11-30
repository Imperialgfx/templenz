package nz.temple.client.hud;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import nz.temple.client.modules.client.HudModule;
import nz.temple.client.render.Draw2D;
import nz.temple.client.render.Projection;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;
import nz.temple.module.ModuleManager;
import nz.temple.social.FriendManager;

final class HudContext {
	private static final int PANEL = Theme.HUD_PANEL;

	final Ui ui;
	final ModuleManager modules;
	final HudModule settings;
	final HudLayout layout;
	private Projection projection;
	private FriendManager friends;

	private Minecraft mc;
	private GuiGraphicsExtractor g;
	private DeltaTracker delta;
	private double elapsed;
	private boolean dark;
	private boolean sidebar;
	private int gw;
	private int gh;
	private float k = 1;
	private float leftY;
	private float light = 0.5f;

	HudContext(Ui ui, ModuleManager modules, HudModule settings, HudLayout layout) {
		this.ui = ui;
		this.modules = modules;
		this.settings = settings;
		this.layout = layout;
	}

	void setProjection(Projection projection) {
		this.projection = projection;
	}

	void setFriends(FriendManager friends) {
		this.friends = friends;
	}

	Projection projection() {
		return projection;
	}

	FriendManager friends() {
		return friends;
	}

	void begin(GuiGraphicsExtractor g, DeltaTracker delta, double elapsed, float baseK) {
		this.mc = Minecraft.getInstance();
		this.g = g;
		this.delta = delta;
		this.elapsed = elapsed;
		this.dark = settings.style.is("Dark");
		this.sidebar = dark && settings.listStyle.is("Sidebar");
		this.gw = g.guiWidth();
		this.gh = g.guiHeight();
		layout.begin(baseK);
		leftY = Theme.HUD_EDGE * baseK;
	}

	void use(HudWidget widget) {
		k = layout.kFor(widget.id());
	}

	Minecraft mc() {
		return mc;
	}

	GuiGraphicsExtractor g() {
		return g;
	}

	DeltaTracker delta() {
		return delta;
	}

	double elapsed() {
		return elapsed;
	}

	boolean dark() {
		return dark;
	}

	boolean sidebar() {
		return sidebar;
	}

	int gw() {
		return gw;
	}

	int gh() {
		return gh;
	}

	float k() {
		return k;
	}

	float baseK() {
		return layout.baseK();
	}

	float leftY() {
		return leftY;
	}

	void leftY(float y) {
		leftY = y;
	}

	float[] place(String id, float defX, float defY, float w, float h, int gw, int gh) {
		return layout.place(id, defX, defY, w, h, gw, gh);
	}

	void updateLight(Minecraft mc, float dt) {
		float want = 0.35f;
		if (mc.level != null && mc.player != null) {
			boolean sky = mc.level.dimensionType().hasSkyLight();
			float day = sky ? 1 - mc.level.getSkyDarken() / 11f : 0.25f;
			var eye = net.minecraft.core.BlockPos.containing(mc.player.getEyePosition());
			float open = sky ? mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, eye) / 15f : 1;
			float up = Math.max(0, -mc.player.getXRot() / 90f);
			want = Math.min(1, day * open * (0.85f + 0.3f * up));
		}
		light += (want - light) * Math.min(1, dt * 2.5f);
	}

	int smoke() {
		float a = settings.adaptLight.get() ? 0.30f + 0.42f * light : 0.35f;
		return (Math.round(a * 255) << 24) | 0x0B0D12;
	}

	void glassPanel(float x, float y, float w, float h, float radius) {
		ui.glass(x, y, w, h, radius);
		ui.fill(x, y, w, h, radius, smoke());
	}

	void panel(float x, float y, float w, float h, float radius, float k) {
		ui.shadow(x, y + 2 * k, w, h, radius, 7 * k, 0x48000000);
		ui.fill(x, y, w, h, radius, PANEL);
	}

	void gradientLine(float k, GuiGraphicsExtractor g, float x, float y, float w, float h, double offset) {
		gradientLine(k, g, x, y, w, h, offset, 255);
	}

	void gradientLine(float k, GuiGraphicsExtractor g, float x, float y, float w, float h, double offset, int alpha) {
		int slices = Math.max(4, Math.round(w / (4 * k)));
		for (int i = 0; i < slices; i++) {
			float s0 = x + w * i / slices;
			float s1 = x + w * (i + 1) / slices;
			float edge = Math.min(1, Math.min(i + 1, slices - i) / (slices * 0.15f));
			Draw2D.rect(g, s0, y, s1 + 0.5f, y + Math.max(1, h), (Math.round(alpha * edge) << 24) | Theme.rgb(Theme.color(offset + (double) i / slices * 0.5)));
		}
	}
}
