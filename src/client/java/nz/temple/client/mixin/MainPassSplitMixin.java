//? if >=26.3 {
/*
package nz.temple.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import nz.temple.client.compat.Gpu;
import nz.temple.client.modules.render.RealisticWater;
import nz.temple.client.modules.render.WavingFoliage;
import nz.temple.client.modules.render.WetGround;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;

@Mixin(value = LevelRenderer.class, priority = 1100)
public abstract class MainPassSplitMixin {
	private static final String MAIN_PASS = "lambda$addMainPass$0";

	@Unique
	private Supplier<String> temple$label;
	@Unique
	private GpuTextureView temple$color;
	@Unique
	private GpuTextureView temple$depth;
	@Unique
	private RenderPass temple$first;
	@Unique
	private RenderPass temple$second;

	@Inject(method = MAIN_PASS, at = @At("HEAD"))
	private void temple$beforeMainPass(CallbackInfo ci) {
		temple$second = null;
		WetGround.prepare(ChunkSectionLayerGroup.OPAQUE);
		WavingFoliage.prepare(ChunkSectionLayerGroup.OPAQUE);
		RealisticWater.prepare(ChunkSectionLayerGroup.OPAQUE);
	}

	@WrapOperation(method = MAIN_PASS, at = @At(value = "INVOKE",
			target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"))
	private RenderPass temple$rememberTarget(CommandEncoder encoder, Supplier<String> label, GpuTextureView color,
			Optional<org.joml.Vector4fc> clearColor, GpuTextureView depth, OptionalDouble clearDepth, Operation<RenderPass> original) {
		temple$label = label;
		temple$color = color;
		temple$depth = depth;
		temple$first = original.call(encoder, label, color, clearColor, depth, clearDepth);
		return temple$first;
	}

	@WrapOperation(method = MAIN_PASS, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/LevelRenderer;executeClassicTransparency(Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
	private void temple$splitPass(LevelRenderer self, ChunkSectionsToRender sections, FeatureRenderDispatcher.PreparedFrame frame,
			RenderPass solid, Operation<Void> original) {
		solid.close();
		Gpu.outsidePass(() -> RealisticWater.prepare(ChunkSectionLayerGroup.TRANSLUCENT));
		if (Gpu.irisSplitsMainPass() && solid == temple$first) {
			original.call(self, sections, frame, solid);
			return;
		}
		RenderPass translucent = RenderSystem.getDevice().createCommandEncoder().createRenderPass(temple$label, temple$color, Optional.empty(),
				temple$depth, OptionalDouble.empty());
		RenderSystem.bindDefaultUniforms(translucent);
		temple$second = translucent;
		original.call(self, sections, frame, translucent);
	}

	@WrapOperation(method = MAIN_PASS, at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;close()V"))
	private void temple$closeSecond(RenderPass pass, Operation<Void> original) {
		RenderPass second = temple$second;
		temple$second = null;
		original.call(second != null ? second : pass);
	}
}
*///?}
