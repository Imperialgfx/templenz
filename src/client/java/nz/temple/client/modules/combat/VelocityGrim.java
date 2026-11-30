package nz.temple.client.modules.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import nz.temple.client.compat.Players;
import nz.temple.client.util.CombatAttacks;
import nz.temple.client.util.GrimLenience;
import nz.temple.client.util.HitTiming;
import nz.temple.client.util.Keys;
import nz.temple.client.util.TargetFilter;

final class VelocityGrim {
	private final TargetFilter filter = TargetFilter.living().ignoreFriends();
	private boolean hit;
	private int hitTick;

	Vec3 knockback(Vec3 incoming, LocalPlayer player) {
		hit = true;
		hitTick = player.tickCount;
		return push(incoming, player);
	}

	void preTick(boolean active) {
		if (hit) {
			hit = false;
			LocalPlayer player = Minecraft.getInstance().player;
			if (active && player != null && player.tickCount - hitTick <= 2) {
				reduce(Minecraft.getInstance());
			}
		}
	}

	void reset() {
		hit = false;
		hitTick = 0;
	}

	private static Vec3 push(Vec3 v, LocalPlayer player) {
		double off = GrimLenience.PUSH_PER_ENTITY * GrimLenience.pushers(player);
		return new Vec3(Math.signum(v.x) * Math.max(0, Math.abs(v.x) - off), v.y, Math.signum(v.z) * Math.max(0, Math.abs(v.z) - off));
	}

	private void reduce(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null || !player.isAlive() || mc.gui.screen() != null) {
			return;
		}
		if (player.onGround()) {
			Keys.press(mc.options.keyJump, 1);
		}
		var target = CombatAttacks.crosshairTarget(player);
		if (target != null && filter.accepts(player, target) && !player.isUsingItem() && player.isSprinting()
				&& player.getAttackStrengthScale(0.5f) > 0.9f && HitTiming.canDamage(player, target)
				&& CombatAttacks.attack(this, player, target)) {
			Players.swing(player, InteractionHand.MAIN_HAND);
		}
	}
}
