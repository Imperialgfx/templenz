package nz.temple.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import nz.temple.client.modules.render.RealisticGrass;
import nz.temple.client.modules.render.WavingFoliage;

@Mixin(SectionCompiler.class)
public abstract class FoliageSectionMixin {
	//? if >=26 {
	@WrapOperation(method = "compile", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/client/renderer/block/BlockQuadOutput;FFFLnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;J)V"))
	private void temple$foliageBlock(net.minecraft.client.renderer.block.ModelBlockRenderer renderer,
			net.minecraft.client.renderer.block.BlockQuadOutput output, float x, float y, float z, BlockAndTintGetter level, BlockPos pos,
			BlockState state, net.minecraft.client.renderer.block.dispatch.BlockStateModel model, long seed, Operation<Void> original) {
		temple$block(level, pos, state, y, () -> original.call(renderer, output, x, y, z, level, pos, state, model, seed));
	}
	//?} else {
	/*
	@WrapOperation(method = "compile", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderBatched(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLjava/util/List;)V"))
	private void temple$foliageBlock(net.minecraft.client.renderer.block.BlockRenderDispatcher dispatcher, BlockState state, BlockPos pos,
			BlockAndTintGetter level, com.mojang.blaze3d.vertex.PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer consumer, boolean cull,
			java.util.List<net.minecraft.client.renderer.block.model.BlockModelPart> parts, Operation<Void> original) {
		temple$block(level, pos, state, pos.getY() & 15, () -> original.call(dispatcher, state, pos, level, pose, consumer, cull, parts));
	}
	*///?}

	private static void temple$block(BlockAndTintGetter level, BlockPos pos, BlockState state, float y, Runnable original) {
		if (RealisticGrass.hides(level, pos, state)) {
			return;
		}
		boolean tagged = WavingFoliage.beginBlock(state, y, level, pos);
		try {
			original.run();
		} finally {
			if (tagged) {
				WavingFoliage.endBlock();
			}
		}
	}
}
