package nz.temple.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import nz.temple.anim.Spring;
import nz.temple.client.modules.client.HudModule;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

import java.util.List;
import java.util.Locale;

import static nz.temple.client.hud.HudParts.fade;
import static nz.temple.client.hud.HudParts.item;

final class ElytraWidget implements HudWidget {
	private final HudContext ctx;
	private final Ui ui;
	private final HudModule settings;
	private final Spring elytraAppear = new Spring(0, 240, 20);
	private double flightSpeed;
	private double flightClimb;
	private long elytraAt = System.nanoTime() - 1_000_000_000L;
	private boolean elytraDanger;
	private int elytraRockets;
	private String elytraTitle = "ELYTRA";
	private String elytraCount = "";
	private String elytraSpeed = "";
	private String elytraHeight = "";
	private String elytraRate = "";
	private float k = 1;

	ElytraWidget(HudContext ctx) {
		this.ctx = ctx;
		this.ui = ctx.ui;
		this.settings = ctx.settings;
	}

	@Override
	public String id() {
		return "elytra";
	}

	@Override
	public String title() {
		return "Elytra";
	}

	@Override
	public void update(HudContext f) {
		Minecraft mc = f.mc();
		elytraAppear.target = settings.elytraHud.get() && mc.player != null && (mc.player.isFallFlying() || HudOverlay.editing()) ? 1 : 0;
	}

	@Override
	public void springs(List<Spring> out) {
		out.add(elytraAppear);
	}

	@Override
	public void draw(HudContext f) {
		k = f.k();
		elytraHud(f.g(), f.mc(), f.dark(), f.gw(), f.gh());
	}

	private static float vanillaBarsTop(Minecraft mc, int gh) {
		var player = mc.player;
		if (player == null || mc.gameMode == null || !mc.gameMode.canHurtPlayer()) {
			return gh - 29;
		}
		float hearts = (float) Math.ceil((player.getMaxHealth() + player.getAbsorptionAmount()) / 2f / 10f);
		int heartRow = Math.max(10 - ((int) hearts - 2), 3);
		float left = 39 + (hearts - 1) * heartRow + (player.getArmorValue() > 0 ? 10 : 0);
		float right = 39 + (player.getAirSupply() < player.getMaxAirSupply() || player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER) ? 10 : 0);
		return gh - Math.max(left, right) - 10;
	}

	private void elytraHud(GuiGraphicsExtractor g, Minecraft mc, boolean dark, int gw, int gh) {
		if (elytraAppear.x < 0.02) {
			return;
		}
		float a = Math.max(0, Math.min(1, elytraAppear.xf()));
		var player = mc.player;
		Vec3 v = player.getDeltaMovement();
		boolean flying = player.isFallFlying();
		if (flying) {
			flightSpeed = v.length() * 20;
			flightClimb = v.y * 20;
		}
		boolean sample = !flying && HudOverlay.editing();
		double speed = sample ? 33.6 : flightSpeed;
		double vy = sample ? -2.4 : flightClimb;
		int bx0 = (int) Math.floor(player.getX());
		int bz0 = (int) Math.floor(player.getZ());
		double ground = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, bx0, bz0);
		double above = Math.max(0, player.getY() - ground);
		double impact = vy < -0.5 ? above / -vy : Double.POSITIVE_INFINITY;
		boolean danger = flying && impact < 2.5 && above < 48;
		ItemStack elytra = player.getItemBySlot(EquipmentSlot.CHEST);
		long nowNanos = System.nanoTime();
		if (nowNanos - elytraAt > 250_000_000L || danger != elytraDanger) {
			elytraAt = nowNanos;
			elytraDanger = danger;
			int rockets = 0;
			var inventory = player.getInventory();
			for (int i = 0; i < inventory.getContainerSize(); i++) {
				ItemStack stack = inventory.getItem(i);
				if (stack.is(net.minecraft.world.item.Items.FIREWORK_ROCKET)) {
					rockets += stack.getCount();
				}
			}
			elytraRockets = rockets;
			elytraCount = rockets + (rockets == 1 ? " rocket" : " rockets");
			elytraTitle = danger ? String.format(Locale.ROOT, "PULL UP  %.1fs", impact) : "ELYTRA";
			elytraSpeed = String.format(Locale.ROOT, "%.1f", speed);
			elytraHeight = String.format(Locale.ROOT, "Y %d", (int) Math.floor(player.getY()));
			elytraRate = String.format(Locale.ROOT, "%s %.1f", vy >= 0 ? "climb" : "sink", Math.abs(vy));
		}
		int rockets = elytraRockets;

		float w = 156 * k;
		float h = 62 * k;
		float[] pos = ctx.place("elytra", gw / 2f - w / 2, vanillaBarsTop(mc, gh) - h - 6, w, h, gw, gh);
		float px = pos[0];
		float py = pos[1] + (1 - a) * 12 * k;
		ui.alpha(a);
		if (dark) {
			ctx.panel(px, py, w, h, 7 * k, k);
		} else {
			ctx.glassPanel(px, py, w, h, 13 * k);
		}
		ui.alpha(1);
		if (danger) {
			float pulse = (float) (0.55 + 0.45 * Math.sin(System.nanoTime() / 1e9 * 14));
			ui.fill(px, py, w, h, 13 * k, fade((Math.round(0x40 * pulse) << 24) | 0xFF3B30, a));
			ui.ring(px, py, w, h, 13 * k, 1.2f * k, fade(0xD0FF453A, a));
		}
		int accent = Theme.OPAQUE | Theme.rgb(Theme.color(0));
		Icons.draw(g, Icons.Icon.ROCKET, px + 12 * k, py + 11 * k, 9.5f * k, fade(danger ? Theme.RED : accent, a));
		String title = elytraTitle;
		ui.textMiddle(title, px + 21 * k, py + 11 * k, 8 * k, fade(danger ? Theme.RED_WARM : Theme.WHITE_B0, a), Fonts.SEMIBOLD);
		String count = elytraCount;
		float cw = ui.textWidth(count, Fonts.MEDIUM, 8 * k);
		ui.textMiddle(count, px + w - 9 * k - cw, py + 11 * k, 8 * k, fade(rockets == 0 ? Theme.WHITE_B0 : Theme.TEXT_LIGHT, a), Fonts.MEDIUM);

		String big = elytraSpeed;
		ui.textMiddle(big, px + 11 * k, py + 31 * k, 18 * k, fade(Theme.TEXT, a), Fonts.SEMIBOLD);
		ui.textMiddle("b/s", px + 13 * k + ui.textWidth(big, Fonts.SEMIBOLD, 18 * k), py + 33.5f * k, 8.5f * k, fade(Theme.TEXT_FAINT, a),
				Fonts.MEDIUM);
		String height = elytraHeight;
		String rate = elytraRate;
		float rx = px + w - 9 * k;
		ui.textMiddle(height, rx - ui.textWidth(height, Fonts.SEMIBOLD, 9.5f * k), py + 26 * k, 9.5f * k, fade(Theme.WHITE_F0, a), Fonts.SEMIBOLD);
		int rateColour = vy >= 0.3 ? Theme.GREEN : vy < -8 ? Theme.RED_WARM : Theme.WHITE_B0;
		ui.textMiddle(rate, rx - ui.textWidth(rate, Fonts.MEDIUM, 8 * k), py + 37 * k, 8 * k, fade(rateColour, a), Fonts.MEDIUM);

		float by = py + h - 11 * k;
		if (!elytra.isEmpty()) {
			item(g, elytra, px + 8 * k, by - 5.5f * k, 11 * k);
		}
		float frac = elytra.isDamageableItem() ? 1 - (float) elytra.getDamageValue() / elytra.getMaxDamage() : 1;
		String pct = Math.round(frac * 100) + "%";
		float pw = ui.textWidth(pct, Fonts.SEMIBOLD, 8 * k);
		float bx = px + 23 * k;
		float bw = w - 23 * k - 13 * k - pw;
		ui.fill(bx, by - 1.75f * k, bw, 3.5f * k, 1.75f * k, fade(Theme.WELL_ACTIVE, a));
		ui.fill(bx, by - 1.75f * k, Math.max(3.5f * k, bw * frac), 3.5f * k, 1.75f * k,
				fade(Ui.lerpColor(Theme.RED, Theme.GREEN, Math.min(1, frac * 1.6f)), a));
		ui.textMiddle(pct, px + w - 9 * k - pw, by, 8 * k, fade(frac < 0.1f ? Theme.RED_WARM : Theme.TEXT_LIGHT, a), Fonts.SEMIBOLD);
	}
}
