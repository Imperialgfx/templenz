package nz.temple.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import nz.temple.util.AttackCycle;

public final class CombatAttacks {
	private static final Object MANUAL = new Object();
	private static final AttackCycle cycle = new AttackCycle();
	private static LocalPlayer player;
	private static Object source;
	private static long executions;

	private CombatAttacks() {
	}

	public static void beginTick() {
		cycle.clear();
	}

	public static long executionCount() {
		return executions;
	}

	public static void reset() {
		cycle.clear();
		player = null;
		source = null;
		HitTiming.clear();
	}

	public static boolean attack(Object owner, LocalPlayer attacker, LivingEntity target) {
		Minecraft mc = Minecraft.getInstance();
		if (attacker == null || target == null) {
			return false;
		}
		sync(attacker);
		if (attacker != mc.player || mc.gameMode == null || !attacker.isAlive() || !target.isAlive()
				|| target.level() != attacker.level() || !cycle.allows(owner, target.getId())) {
			return false;
		}
		Object previous = source;
		source = owner;
		long before = executions;
		try {
			mc.gameMode.attack(attacker, target);
			return executions != before;
		} finally {
			source = previous;
		}
	}

	public static void executed(LocalPlayer attacker, Entity target) {
		if (target instanceof LivingEntity living) {
			sync(attacker);
			cycle.executed(source == null ? MANUAL : source, target.getId());
			HitTiming.attacked(attacker, living);
			executions++;
		}
	}

	public static LivingEntity crosshairTarget(LocalPlayer attacker) {
		Minecraft mc = Minecraft.getInstance();
		if (!(mc.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof LivingEntity target)
				|| !target.isAlive() || target.level() != attacker.level()) {
			return null;
		}
		return serverRayHits(attacker, target, Math.max(0, attacker.entityInteractionRange() - 0.05), 0) ? target : null;
	}

	public static boolean serverRayHits(LocalPlayer attacker, LivingEntity target, double reach, double inset) {
		if (reach <= 0 || !target.isAlive() || target.level() != attacker.level()) {
			return false;
		}
		Vec3 eye = attacker.getEyePosition();
		Vec3 end = eye.add(Vec3.directionFromRotation(Rotations.serverPitch(attacker), Rotations.serverYaw(attacker)).scale(reach));
		var box = target.getBoundingBox().deflate(inset);
		var point = box.contains(eye) ? java.util.Optional.of(eye) : box.clip(eye, end);
		if (point.isEmpty()) {
			return false;
		}
		return CombatVisibility.clear(attacker, eye, point.get());
	}

	private static void sync(LocalPlayer attacker) {
		if (player != attacker) {
			cycle.clear();
			player = attacker;
		}
	}
}
