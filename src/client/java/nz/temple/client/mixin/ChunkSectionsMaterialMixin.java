package nz.temple.client.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuSampler;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import nz.temple.client.modules.render.RealisticWater;
import nz.temple.client.modules.render.WavingFoliage;
import nz.temple.client.modules.render.WetGround;

@Mixin(ChunkSectionsToRender.class)
public abstract class ChunkSectionsMaterialMixin {
	private static RenderPipeline temple$select(ChunkSectionLayerGroup group, RenderPipeline original) {
		RenderPipeline selected = WetGround.pipeline(group, original);
		if (selected == original) {
			selected = WavingFoliage.pipeline(group, original);
		}
		if (selected == original) {
			selected = RealisticWater.pipeline(group, original);
		}
		return selected;
	}

	private static void temple$bind(RenderPass pass, RenderPipeline selected) {
		if (!WetGround.bind(pass, selected) && !RealisticWater.bind(pass, selected)) {
			WavingFoliage.bind(pass, selected);
		}
	}

	//? if >=26.3 {
	/*

	@org.spongepowered.asm.mixin.Unique
	private static ChunkSectionLayerGroup temple$group;

	@org.spongepowered.asm.mixin.Shadow
	protected abstract void render(net.minecraft.client.renderer.chunk.ChunkSectionLayer layer, RenderPass pass,
			com.mojang.blaze3d.buffers.GpuBuffer indices, com.mojang.blaze3d.IndexType indexType, RenderPipeline override,
			RenderPipeline multiDrawOverride);

	@Inject(method = "renderGroup", at = @At("HEAD"))
	private void temple$prepareMaterial(ChunkSectionLayerGroup group, RenderPass pass, GpuSampler sampler,
			com.mojang.blaze3d.textures.GpuTextureView lightmap, boolean wireframe, CallbackInfo ci) {
		temple$group = group;
	}

	@Inject(method = "renderOit", at = @At("HEAD"))
	private void temple$prepareTranslucent(CallbackInfo ci) {
		temple$group = ChunkSectionLayerGroup.TRANSLUCENT;
		nz.temple.client.compat.Gpu.outsidePass(() -> RealisticWater.prepare(ChunkSectionLayerGroup.TRANSLUCENT));
	}

	@Redirect(method = "renderLayers", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;render(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;Lcom/mojang/blaze3d/systems/RenderPass;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/IndexType;Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lcom/mojang/blaze3d/pipeline/RenderPipeline;)V"))
	private void temple$materialPipeline(ChunkSectionsToRender self, net.minecraft.client.renderer.chunk.ChunkSectionLayer layer,
			RenderPass pass, com.mojang.blaze3d.buffers.GpuBuffer indices, com.mojang.blaze3d.IndexType indexType,
			RenderPipeline override, RenderPipeline multiDrawOverride) {
		boolean indirect = self instanceof ChunkSectionsToRender.DrawIndirect;
		RenderPipeline original = indirect ? (multiDrawOverride != null ? multiDrawOverride : layer.pipeline(true))
				: (override != null ? override : layer.pipeline(false));
		RenderPipeline selected = temple$group == null ? original : temple$select(temple$group, original);
		if (selected != original) {
			temple$bind(pass, selected);
			if (indirect) {
				multiDrawOverride = selected;
			} else {
				override = selected;
			}
		}
		render(layer, pass, indices, indexType, override, multiDrawOverride);
	}
	*///?} else {
	@Inject(method = "renderGroup", at = @At("HEAD"))
	private void temple$prepareMaterial(ChunkSectionLayerGroup group, GpuSampler sampler, CallbackInfo ci) {
		WetGround.prepare(group);
		WavingFoliage.prepare(group);
		RealisticWater.prepare(group);
	}

	@Redirect(method = "renderGroup", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/systems/RenderPass;setPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;)V"))
	private void temple$materialPipeline(RenderPass pass, RenderPipeline original,
			ChunkSectionLayerGroup group, GpuSampler sampler) {
		RenderPipeline selected = temple$select(group, original);
		pass.setPipeline(selected);
		temple$bind(pass, selected);
	}
	//?}
}
