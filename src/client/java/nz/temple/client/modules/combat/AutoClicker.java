package nz.temple.client.modules.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import nz.temple.event.TickEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.ModeSetting;
import nz.temple.setting.NumberSetting;

public final class AutoClicker extends Module {
	private final ModeSetting button;
	private final ModeSetting pattern;
	private final NumberSetting minCps;
	private final NumberSetting maxCps;
	private final BoolSetting weaponsOnly;
	private final BoolSetting respectCooldown;
	private final BoolSetting legit;
	private long nextClick;
	private long nextRight;
	private int clicks;
	private int rightClicks;

	public AutoClicker() {
		super("Auto Clicker", Category.COMBAT, "Clicks for you while you hold the mouse button, with randomised timing.");
		button = add(new ModeSetting("Button", java.util.List.of("Left", "Right", "Both"), "Left")
				.describe("Left attacks while you hold left click. Right uses your item or places blocks while you hold right click. "
						+ "Both does each for its own button."));
		legit = add(new BoolSetting("Legit", false)
				.describe("Caps at 12 CPS, varies the gaps between clicks, and occasionally skips a click."));
		pattern = add(new ModeSetting("Pattern", java.util.List.of("Random", "Steady", "Butterfly"), "Random")
				.describe("Random picks each gap between the two speeds. Steady clicks at an even rate. Butterfly clicks in quick pairs "
						+ "with a pause between."));
		minCps = add(new NumberSetting("Min CPS", 9, 1, 20, 0.5, " cps")
				.describe("Slowest click speed. Lower is less noticeable."));
		maxCps = add(new NumberSetting("Max CPS", 13, 1, 20, 0.5, " cps")
				.describe("Fastest click speed. Stay close to normal click rates to avoid detection."));
		weaponsOnly = add(new BoolSetting("Weapons only", true)
				.describe("Left click only clicks while holding a weapon.")
				.visibleWhen(() -> !button.is("Right")));
		respectCooldown = add(new BoolSetting("Respect cooldown", true)
				.describe("Left click waits until the attack is nearly charged before clicking. Keeps full damage and is safer.")
				.visibleWhen(() -> !button.is("Right")));
		hideWhenLegit(legit, pattern);
		on(TickEvent.class, e -> tick());
	}

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || mc.gameMode == null || mc.gui.screen() != null) {
			return;
		}
		if (!button.is("Left") && mc.options.keyUse.isDown()) {
			rightClick(mc, player);
		}
		if (!button.is("Right") && mc.options.keyAttack.isDown()) {
			leftClick(mc, player);
		}
	}

	private long gap(boolean right) {
		double lo = Math.min(minCps.get(), maxCps.get());
		double hi = Math.max(minCps.get(), maxCps.get());
		int count = right ? rightClicks++ : clicks++;
		double gap = switch (pattern.get()) {
			case "Steady" -> 1000 / Math.max(1, (lo + hi) / 2);
			case "Butterfly" -> {
				double mean = 1000 / Math.max(1, lo + Math.random() * (hi - lo));
				yield (count % 2 == 0) ? mean * 0.55 : mean * 1.45;
			}
			default -> 1000 / Math.max(1, lo + Math.random() * (hi - lo));
		};
		if (legit.get()) {
			double cps = nz.temple.client.util.Human.around(Math.min(11, (lo + hi) / 2), 1.6, 5, 12);
			gap = 1000 / cps;
			if (nz.temple.client.util.Human.chance(0.04)) {
				return -(long) gap;
			}
		}
		return (long) gap;
	}

	private void rightClick(Minecraft mc, LocalPlayer player) {
		long now = System.currentTimeMillis();
		if (now < nextRight || player.isUsingItem()) {
			return;
		}
		long gap = gap(true);
		nextRight = now + Math.abs(gap);
		if (gap < 0) {
			return;
		}
		for (InteractionHand hand : InteractionHand.values()) {
			net.minecraft.world.InteractionResult result = net.minecraft.world.InteractionResult.PASS;
			if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit) {
				//? if >=26 {
				result = mc.gameMode.interact(player, hit.getEntity(), hit, hand);
				//?} else {
				/*result = mc.gameMode.interactAt(player, hit.getEntity(), hit, hand);
				if (!result.consumesAction()) {
					result = mc.gameMode.interact(player, hit.getEntity(), hand);
				}
				*///?}
			} else if (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
					&& hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
				result = mc.gameMode.useItemOn(player, hand, hit);
			}
			if (!result.consumesAction() && !player.getItemInHand(hand).isEmpty()) {
				result = mc.gameMode.useItem(player, hand);
			}
			if (result.consumesAction()) {
				if (result instanceof net.minecraft.world.InteractionResult.Success success
						&& success.swingSource() == net.minecraft.world.InteractionResult.SwingSource.CLIENT) {
					nz.temple.client.compat.Players.swing(player, hand);
				}
				return;
			}
		}
	}

	private void leftClick(Minecraft mc, LocalPlayer player) {
		if (weaponsOnly.get() && !nz.temple.client.util.Inv.pathContains(player.getMainHandItem(), "sword")
				&& !nz.temple.client.util.Inv.pathContains(player.getMainHandItem(), "axe")
				&& !nz.temple.client.util.Inv.pathContains(player.getMainHandItem(), "mace")
				&& !nz.temple.client.util.Inv.pathContains(player.getMainHandItem(), "trident")) {
			return;
		}
		if (!(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit)
				|| !(hit.getEntity() instanceof LivingEntity living) || !living.isAlive()) {
			return;
		}
		if (respectCooldown.get() && player.getAttackStrengthScale(0.5f) < 0.92f) {
			return;
		}
		long now = System.currentTimeMillis();
		if (now < nextClick) {
			return;
		}
		long gap = gap(false);
		nextClick = now + Math.abs(gap);
		if (gap < 0) {
			return;
		}
		mc.gameMode.attack(player, living);
		nz.temple.client.compat.Players.swing(player, InteractionHand.MAIN_HAND);
	}
}
