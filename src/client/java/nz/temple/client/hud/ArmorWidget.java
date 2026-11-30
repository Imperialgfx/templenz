package nz.temple.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import nz.temple.client.modules.client.HudModule;
import nz.temple.client.render.Theme;

final class ArmorWidget implements HudWidget {
	private static final float EDGE = Theme.HUD_EDGE;

	private final HudContext ctx;
	private final HudModule settings;
	private static final int[] EQUIPMENT_ROW = {3, 2, 1, 0};
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
	private float k = 1;

	ArmorWidget(HudContext ctx) {
		this.ctx = ctx;
		this.settings = ctx.settings;
	}

	@Override
	public String id() {
		return "armor";
	}

	@Override
	public String title() {
		return "Armor";
	}

	@Override
	public boolean wanted(HudContext f) {
		return settings.armor.get();
	}

	@Override
	public void draw(HudContext f) {
		k = f.k();
		armor(f.g(), f.mc(), f.gw(), f.gh());
	}

	private void armor(GuiGraphicsExtractor g, Minecraft mc, int gw, int gh) {
		float w = 4 * 18 * k;
		float h = 18 * k;
		float[] p = ctx.place("armor", gw / 2f - w / 2, gh - 66 * k, w, h, gw, gh);
		var pose = g.pose();
		for (int i = 0; i < ARMOR.length; i++) {
			ItemStack stack = mc.player.getItemBySlot(ARMOR[EQUIPMENT_ROW[i]]);
			if (stack.isEmpty()) {
				continue;
			}
			pose.pushMatrix();
			pose.translate(p[0] + (i * 18 + 1) * k, p[1] + 1 * k);
			pose.scale(k, k);
			g.item(stack, 0, 0);
			g.itemDecorations(mc.font, stack, 0, 0);
			pose.popMatrix();
		}
	}
}
