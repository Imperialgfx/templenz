package nz.temple.client.modules.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import nz.temple.client.util.CombatAttacks;
import nz.temple.client.util.HitTiming;
import nz.temple.client.util.TargetFilter;
import nz.temple.event.PreTickEvent;
import nz.temple.event.WorldLeaveEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.NumberSetting;
import nz.temple.util.TickCooldown;

public final class TriggerBot extends Module {
	private final TargetFilter filter = TargetFilter.living().ignoreFriends();
	private final NumberSetting cooldown;
	private final nz.temple.setting.BoolSetting legit;
	private net.minecraft.world.entity.Entity seen;
	private final TickCooldown reaction = new TickCooldown();
	private float needed;
	private LocalPlayer owner;

	public TriggerBot() {
		super("Trigger Bot", Category.COMBAT, "Attacks whenever your crosshair is on a living entity, without clicking.");
		legit = add(new nz.temple.setting.BoolSetting("Legit", false)
				.describe("Waits a human reaction delay after your crosshair reaches a target, and varies the attack charge between 90% and "
						+ "full."));
		cooldown = add(new NumberSetting("Attack cooldown", 90, 0, 100, 1, "%")
				.describe("Required attack charge before each hit. 100% deals full damage."));
		hideWhenLegit(legit, cooldown);
		on(PreTickEvent.class, e -> tick());
		on(WorldLeaveEvent.class, e -> reset());
	}

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (owner != player) {
			reset();
			owner = player;
		}
		reaction.tick();
		if (player == null || mc.gameMode == null || !player.isAlive() || mc.gui.screen() != null || player.isUsingItem()) {
			seen = null;
			return;
		}
		LivingEntity living = CombatAttacks.crosshairTarget(player);
		if (living == null || !filter.accepts(player, living)) {
			seen = null;
			return;
		}
		if (legit.get()) {
			if (living != seen) {
				seen = living;
				reaction.startMillis(nz.temple.client.util.Human.reactionMs());
				needed = (float) nz.temple.client.util.Human.around(0.96, 0.03, 0.9, 1.0);
			}
			if (!reaction.ready() || player.getAttackStrengthScale(0.5f) < needed) {
				return;
			}
			needed = (float) nz.temple.client.util.Human.around(0.96, 0.03, 0.9, 1.0);
		} else if (player.getAttackStrengthScale(0.5f) < cooldown.get() / 100f) {
			return;
		}
		if (HitTiming.canDamage(player, living) && CombatAttacks.attack(this, player, living)) {
			nz.temple.client.compat.Players.swing(player, InteractionHand.MAIN_HAND);
		}
	}

	@Override
	protected void onDisable() {
		reset();
	}

	private void reset() {
		seen = null;
		owner = null;
		reaction.clear();
		needed = 0;
	}
}
