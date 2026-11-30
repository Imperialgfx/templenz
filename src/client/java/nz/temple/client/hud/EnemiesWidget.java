package nz.temple.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import nz.temple.client.modules.client.HudModule;
import nz.temple.client.render.Draw2D;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Icons;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static nz.temple.client.hud.HudParts.item;

final class EnemiesWidget implements HudWidget {
	private static final float EDGE = Theme.HUD_EDGE;

	private final HudContext ctx;
	private final Ui ui;
	private final HudModule settings;
	private final TargetWidget target;
	private float k = 1;

	EnemiesWidget(HudContext ctx, TargetWidget target) {
		this.ctx = ctx;
		this.ui = ctx.ui;
		this.settings = ctx.settings;
		this.target = target;
	}

	@Override
	public String id() {
		return "enemies";
	}

	@Override
	public String title() {
		return "Enemy armor";
	}

	@Override
	public boolean wanted(HudContext f) {
		return settings.enemyArmor.get();
	}

	@Override
	public void draw(HudContext f) {
		k = f.k();
		enemies(f.g(), f.mc(), f.dark(), f.gw(), f.gh());
	}

	private void enemies(GuiGraphicsExtractor g, Minecraft mc, boolean dark, int gw, int gh) {
		double range = settings.enemyRange.get();
		List<net.minecraft.world.entity.player.Player> list = new ArrayList<>();
		for (var p : mc.level.players()) {
			if (p == mc.player || !p.isAlive() || p.isSpectator() || p.distanceTo(mc.player) > range) {
				continue;
			}
			if (!settings.enemyFriends.get() && ctx.friends() != null && ctx.friends().isFriend(p.getGameProfile().name())) {
				continue;
			}
			if (target.isShowing(p)) {
				continue;
			}
			list.add(p);
		}
		boolean sample = list.isEmpty() && HudOverlay.editing();
		if (sample) {
			list.add(mc.player);
		}
		if (list.isEmpty()) {
			return;
		}
		list.sort(Comparator.comparingDouble(p -> p.distanceTo(mc.player)));
		int shown = Math.min(list.size(), settings.enemyCount.getInt());
		float w = 188 * k;
		float head = 20 * k;
		float rowH = 46 * k;
		float h = head + shown * rowH + 2 * k;
		float[] p = ctx.place("enemies", gw - w - EDGE * 0.7f * k, gh / 2f - h / 2, w, h, gw, gh);
		if (dark) {
			ctx.panel(p[0], p[1], w, h, 7 * k, k);
		} else {
			ui.glass(p[0], p[1], w, h, 13 * k);
		}
		Icons.draw(g, Icons.Icon.CROSSHAIR, p[0] + 12 * k, p[1] + 11 * k, 9.5f * k, Theme.OPAQUE | Theme.rgb(Theme.color(0)));
		ui.textMiddle("NEARBY", p[0] + 21 * k, p[1] + 11 * k, 8 * k, Theme.WHITE_B0, Fonts.SEMIBOLD);
		int players = sample ? 0 : list.size();
		String meta = players + (players == 1 ? " player" : " players") + " in " + Math.round(range) + "m";
		ui.textMiddle(meta, p[0] + w - 9 * k - ui.textWidth(meta, Fonts.MEDIUM, 8 * k), p[1] + 11 * k, 8 * k, Theme.TEXT_GHOST, Fonts.MEDIUM);
		float ry = p[1] + head;
		for (int i = 0; i < shown; i++) {
			if (i > 0) {
				Draw2D.rect(g, p[0] + 9 * k, ry, p[0] + w - 9 * k, ry + Math.max(0.5f, 0.5f * k), Theme.HAIRLINE);
			}
			enemyRow(g, mc, list.get(i), p[0], ry, w);
			ry += rowH;
		}
	}

	private void enemyRow(GuiGraphicsExtractor g, Minecraft mc, net.minecraft.world.entity.player.Player player, float x, float y, float w) {
		float face = 24 * k;
		float fx = x + 9 * k;
		float fy = y + 6 * k;
		if (player.hurtTime > 0) {
			ui.fill(fx - 1.5f * k, fy - 1.5f * k, face + 3 * k, face + 3 * k, 5 * k, (Math.round(player.hurtTime / 10f * 200) << 24) | 0xFF3B30);
		}
		if (player instanceof net.minecraft.client.player.AbstractClientPlayer client) {
			var pose = g.pose();
			pose.pushMatrix();
			pose.translate(fx, fy);
			pose.scale(face / 32f, face / 32f);
			PlayerFaceExtractor.extractRenderState(g, client.getSkin(), 0, 0, 32);
			pose.popMatrix();
		}
		float tx = fx + face + 8 * k;
		float right = x + w - 9 * k;
		String name = player.getName().getString();
		boolean friend = ctx.friends() != null && ctx.friends().isFriend(name);
		ui.textMiddle(name, tx, y + 11 * k, 10 * k, friend ? Theme.MINT : Theme.TEXT, Fonts.SEMIBOLD);
		HudParts.pops(ui, g, player, tx + ui.textWidth(name, Fonts.SEMIBOLD, 10 * k) + 5 * k, y + 11 * k, 0.9f * k, 1);
		String dist = HudFormat.of("%.1fm", player == mc.player ? 0 : player.distanceTo(mc.player));
		ui.textMiddle(dist, right - ui.textWidth(dist, Fonts.MEDIUM, 8 * k), y + 11 * k, 8 * k, Theme.TEXT_FAINT, Fonts.MEDIUM);

		float health = player.getHealth() + player.getAbsorptionAmount();
		float frac = Math.max(0, Math.min(1, player.getHealth() / Math.max(1, player.getMaxHealth())));
		String hp = String.valueOf(Math.round(health));
		String armor = String.valueOf(player.getArmorValue());
		float statsW = 11 * k + ui.textWidth(hp, Fonts.SEMIBOLD, 8 * k) + 6 * k + 11 * k + ui.textWidth(armor, Fonts.SEMIBOLD, 8 * k);
		float barY = y + 21 * k;
		float barW = right - tx - statsW - 7 * k;
		ui.fill(tx, barY - 1.5f * k, barW, 3 * k, 1.5f * k, Theme.WELL_ACTIVE);
		ui.fill(tx, barY - 1.5f * k, Math.max(3 * k, barW * frac), 3 * k, 1.5f * k, Ui.lerpColor(Theme.RED, Theme.GREEN, frac));
		if (player.getAbsorptionAmount() > 0) {
			float af = Math.min(1, player.getAbsorptionAmount() / Math.max(1, player.getMaxHealth()));
			ui.fill(tx, barY - 1.5f * k, Math.max(3 * k, barW * af), 3 * k, 1.5f * k, 0xC0FFD60A);
		}
		float sx = right - statsW;
		Icons.draw(g, Icons.Icon.HEART, sx + 4 * k, barY, 8 * k, Theme.PINK);
		ui.textMiddle(hp, sx + 10 * k, barY, 8 * k, Theme.WHITE_F0, Fonts.SEMIBOLD);
		sx += 11 * k + ui.textWidth(hp, Fonts.SEMIBOLD, 8 * k) + 6 * k;
		Icons.draw(g, Icons.Icon.SHIELD, sx + 4 * k, barY, 8 * k, Theme.BLUE_SOFT);
		ui.textMiddle(armor, sx + 10 * k, barY, 8 * k, Theme.WHITE_F0, Fonts.SEMIBOLD);

		float slot = 17 * k;
		float ix = tx;
		float iy = y + 27 * k;
		for (EquipmentSlot s : HudParts.WORN) {
			if (s == EquipmentSlot.MAINHAND) {
				ix += 5 * k;
			}
			ItemStack stack = player.getItemBySlot(s);
			boolean totem = stack.is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING);
			ui.fill(ix, iy, slot - 2 * k, slot - 2 * k, 4 * k, totem ? Theme.GOLD_SLOT : Theme.HOVER);
			if (!stack.isEmpty()) {
				item(g, stack, ix + 1 * k, iy + 0.5f * k, slot - 4 * k);
				if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
					float df = 1 - (float) stack.getDamageValue() / stack.getMaxDamage();
					float bw = slot - 6 * k;
					float bY = iy + slot - 4.2f * k;
					ui.fill(ix + 2 * k, bY, bw, 1.6f * k, 0.8f * k, Theme.BLACK_50);
					ui.fill(ix + 2 * k, bY, Math.max(1.6f * k, bw * df), 1.6f * k, 0.8f * k,
							Ui.lerpColor(Theme.RED, Theme.GREEN, Math.min(1, df * 1.6f)));
				} else if (stack.getCount() > 1) {
					String c = String.valueOf(stack.getCount());
					ui.text(c, ix + slot - 3 * k - ui.textWidth(c, Fonts.SEMIBOLD, 6.5f * k), iy + slot - 9.5f * k, 6.5f * k, Theme.TEXT,
							Fonts.SEMIBOLD);
				}
			}
			ix += slot;
		}
	}
}
