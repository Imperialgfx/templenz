package nz.temple.client.util;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class CombatVisibility {
	private CombatVisibility() { }

	public static boolean clear(LocalPlayer player, Vec3 eye, Vec3 point) {
		if (player.level().clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS
				|| player.level().clip(new ClipContext(eye, point, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) return false;
		CollisionContext collision = CollisionContext.of(player);
		Boolean protrusion = BlockGetter.traverseBlocks(eye, point, player, (p, pos) -> {
			var below = pos.below();
			var shape = p.level().getBlockState(below).getCollisionShape(p.level(), below, collision);
			if (shape.isEmpty() || shape.max(Direction.Axis.Y) <= 1) return null;
			return shape.clip(eye, point, below) == null ? null : Boolean.TRUE;
		}, p -> Boolean.FALSE);
		return !protrusion;
	}

	public static Vec3 point(LocalPlayer player, LivingEntity target, Vec3 preferred) {
		if (!target.isAlive() || target.level() != player.level()) return null;
		Vec3 eye = player.getEyePosition();
		if (clear(player, eye, preferred)) return preferred;
		var box = target.getBoundingBox().deflate(0.03);
		double[] xs = {Mth.clamp(preferred.x, box.minX, box.maxX), box.minX, box.maxX};
		double[] zs = {Mth.clamp(preferred.z, box.minZ, box.maxZ), box.minZ, box.maxZ};
		double[] ys = {Mth.clamp(preferred.y, box.minY, box.maxY),
				Mth.clamp(target.getY() + target.getEyeHeight() * 0.95, box.minY, box.maxY),
				box.maxY, box.getCenter().y, box.minY};
		for (double y : ys) {
			for (double x : xs) {
				for (double z : zs) {
					Vec3 point = new Vec3(x, y, z);
					if (clear(player, eye, point)) return point;
				}
			}
		}
		return null;
	}
}
