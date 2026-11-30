package nz.temple.client.modules.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import nz.temple.client.util.Hotbar;
import nz.temple.client.util.Inv;
import nz.temple.event.TickEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;
import nz.temple.util.TickCooldown;

public final class AutoWeapon extends Module {
	private final BoolSetting swords;
	private final BoolSetting axes;
	private final BoolSetting legit;
	private final TickCooldown reaction = new TickCooldown();
	private boolean reacting;

	public AutoWeapon() {
		super("Auto Weapon", Category.COMBAT, "Switches to your best sword or axe when you start fighting, and back afterwards.");
		legit = add(new BoolSetting("Legit", false)
				.describe("Only switches once your crosshair is on a target, after a reaction delay, and never on the same tick as an "
						+ "attack."));
		swords = add(new BoolSetting("Swords", true).describe("Prefer swords, best material first."));
		axes = add(new BoolSetting("Axes", true).describe("Use an axe if you have no sword."));
		on(TickEvent.class, e -> tick());
	}

	private Hotbar.Swap held;
	private int calmTicks;

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		reaction.tick();
		if (player == null) {
			return;
		}
		boolean fighting = legit.get() ? mc.crosshairPickEntity instanceof net.minecraft.world.entity.LivingEntity
				: mc.options.keyAttack.isDown() || mc.crosshairPickEntity instanceof net.minecraft.world.entity.LivingEntity;
		if (!fighting) {
			reacting = false;
			if (held != null && ++calmTicks > 40) {
				Hotbar.restore(held);
				held = null;
			}
			return;
		}
		calmTicks = 0;
		if (legit.get()) {
			if (!reacting) {
				reacting = true;
				reaction.startMillis(nz.temple.client.util.Human.reactionMs());
			}
			if (!reaction.ready() || nz.temple.client.compat.Players.isSwinging(player)) {
				return;
			}
		}
		int best = Hotbar.findBest(player, this::score, 0);
		if (best >= 0 && best != Hotbar.selected(player)) {
			held = Hotbar.swap(player, held, best);
		}
	}

	private int score(ItemStack stack) {
		String p = Inv.path(stack);
		boolean sword = p.contains("sword");
		boolean axe = p.contains("axe");
		boolean mace = p.contains("mace");
		if (sword && !swords.get()) {
			return -1;
		}
		if (axe && !axes.get()) {
			return -1;
		}
		if (!sword && !axe && !mace && !p.contains("trident")) {
			return -1;
		}
		int material = p.contains("netherite") ? 60 : p.contains("diamond") ? 50 : p.contains("iron") ? 40
				: p.contains("stone") ? 30 : p.contains("gold") ? 25 : p.contains("wood") ? 20 : p.contains("copper") ? 15 : 10;
		int kind = sword ? 300 : mace ? 200 : axe ? 100 : 50;
		return kind + material;
	}

	@Override
	protected void onDisable() {
		Hotbar.restore(held);
		held = null;
	}
}
