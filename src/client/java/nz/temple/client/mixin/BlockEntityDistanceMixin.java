package nz.temple.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import nz.temple.client.render.Quality;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityDistanceMixin {
	@Unique
	private static boolean temple$capped;
	@Unique
	private static boolean temple$timing;
	@Unique
	private static long temple$lowSince;
	@Unique
	private static long temple$lastSeen;

	@WrapOperation(method = "tryExtractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;shouldRender(Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/phys/Vec3;)Z"))
	private boolean temple$capDistance(BlockEntityRenderer<?, ?> renderer, BlockEntity blockEntity, Vec3 camera,
			Operation<Boolean> original) {
		if (!original.call(renderer, blockEntity, camera)) {
			return false;
		}
		if (!temple$capActive() || renderer.shouldRenderOffScreen()) {
			return true;
		}
		BlockPos pos = blockEntity.getBlockPos();
		double dx = pos.getX() + 0.5 - camera.x;
		double dy = pos.getY() + 0.5 - camera.y;
		double dz = pos.getZ() + 0.5 - camera.z;
		return dx * dx + dy * dy + dz * dz < 48.0 * 48.0;
	}

	@Unique
	private static boolean temple$capActive() {
		if (!Quality.atMost(Quality.LOW)) {
			temple$capped = false;
			temple$timing = false;
			return false;
		}
		if (temple$capped) {
			return true;
		}
		long now = System.nanoTime();
		if (!temple$timing || now - temple$lastSeen > 1_000_000_000L) {
			temple$timing = true;
			temple$lowSince = now;
		}
		temple$lastSeen = now;
		if (now - temple$lowSince >= 3_000_000_000L) {
			temple$capped = true;
			temple$timing = false;
		}
		return temple$capped;
	}
}
