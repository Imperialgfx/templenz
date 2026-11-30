//? if <26.3 {
package nz.temple.client.mixin;

import com.mojang.blaze3d.textures.GpuSampler;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import nz.temple.client.render.streamproof.StreamproofRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ChunkSectionsToRender.class, priority = 500)
public abstract class StreamproofTerrainMixin {
	@Shadow
	public abstract void renderGroup(ChunkSectionLayerGroup group, GpuSampler sampler);

	@Inject(method = "renderGroup", at = @At("HEAD"), cancellable = true)
	private void temple$terrainTwice(ChunkSectionLayerGroup group, GpuSampler sampler, CallbackInfo ci) {
		if (StreamproofRenderer.redrawsTerrain(group.outputTarget())) {
			StreamproofRenderer.drawTerrainTwice(() -> renderGroup(group, sampler));
			ci.cancel();
		}
	}
}
//?}
