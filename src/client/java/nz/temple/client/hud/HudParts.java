package nz.temple.client.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import nz.temple.client.render.Fonts;
import nz.temple.client.render.Theme;
import nz.temple.client.render.Ui;

final class HudParts {
	static final EquipmentSlot[] WORN = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
			EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};

	private HudParts() {
	}

	static int fade(int argb, float a) {
		return (Math.round(((argb >>> 24) & 0xFF) * Math.max(0, Math.min(1, a))) << 24) | Theme.rgb(argb);
	}

	static String roman(int n) {
		return switch (n) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			case 5 -> "V";
			default -> String.valueOf(n);
		};
	}

	static void item(GuiGraphicsExtractor g, ItemStack stack, float x, float y, float size) {
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.scale(size / 16f, size / 16f);
		g.item(stack, 0, 0);
		pose.popMatrix();
	}

	static void durability(Ui ui, float k, ItemStack stack, float ix, float iy, float slot, float a) {
		if (!stack.isDamageableItem() || stack.getMaxDamage() <= 0) {
			return;
		}
		float df = 1 - (float) stack.getDamageValue() / stack.getMaxDamage();
		float bw = slot - 6 * k;
		float bY = iy + slot - 4.2f * k;
		ui.fill(ix + 2 * k, bY, bw, 1.6f * k, 0.8f * k, fade(Theme.BLACK_50, a));
		ui.fill(ix + 2 * k, bY, Math.max(1.6f * k, bw * df), 1.6f * k, 0.8f * k,
				fade(Ui.lerpColor(Theme.RED, Theme.GREEN, Math.min(1, df * 1.6f)), a));
	}

	static void mobHead(GuiGraphicsExtractor g, LivingEntity entity, float x, float y, float size) {
		int x0 = Math.round(x), y0 = Math.round(y), x1 = Math.round(x + size), y1 = Math.round(y + size);
		if (x1 - x0 < 4) {
			return;
		}
		float scale = Math.max(0.05f, entity.getScale());
		double head = Math.max(0.5, Math.min(1.6, entity.getBbWidth() * 1.1));
		double headY = Math.min(entity.getEyeHeight() + head * 0.1, entity.getBbHeight() - head * 0.35);
		float yOffset = (float) ((headY - entity.getBbHeight() / 2) / scale);
		int pixels = Math.max(1, Math.round((float) ((y1 - y0) / head * scale)));
		net.minecraft.client.gui.screens.inventory.InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0, y0, x1, y1, pixels, yOffset,
				(x0 + x1) / 2f, (y0 + y1) / 2f, entity);
	}

	static void pops(Ui ui, GuiGraphicsExtractor g, LivingEntity entity, float x, float cy, float scale, float a) {
		if (entity == null) {
			return;
		}
		int count = nz.temple.client.util.TotemTracker.count(entity.getId());
		if (count <= 0) {
			return;
		}
		long since = Math.max(0, System.currentTimeMillis() - nz.temple.client.util.TotemTracker.lastPopMillis(entity.getId()));
		String ago = since < 1000 ? "now" : since < 60_000 ? since / 1000 + "s" : since / 60_000 + "m";
		String label = count + (count == 1 ? " pop" : " pops") + "  ·  " + ago;
		float flare = Math.max(0, 1 - since / 900f);
		float size = 8 * scale;
		float icon = 9 * scale;
		float w = icon + 4 * scale + ui.textWidth(label, Fonts.SEMIBOLD, size) + 8 * scale;
		float h = 11 * scale;
		ui.fill(x, cy - h / 2, w, h, h / 2, fade((Math.round(0x40 + 0x70 * flare) << 24) | Theme.rgb(Theme.GOLD), a));
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(x + 3 * scale, cy - icon / 2);
		pose.scale(icon / 16f, icon / 16f);
		g.item(new ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING), 0, 0);
		pose.popMatrix();
		ui.textMiddle(label, x + 4 * scale + icon, cy, size, fade(Ui.lerpColor(Theme.GOLD_LIGHT, Theme.TEXT, flare), a), Fonts.SEMIBOLD);
	}
}
