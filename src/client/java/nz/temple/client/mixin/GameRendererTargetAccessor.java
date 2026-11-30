package nz.temple.client.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameRenderer.class)
public interface GameRendererTargetAccessor {
	//? if >=26 {
	@Mutable
	@Accessor("mainRenderTarget")
	void templenz$setMainTarget(RenderTarget target);
	//?} else {
	/*@Accessor("renderBuffers")
	net.minecraft.client.renderer.RenderBuffers templenz$renderBuffers();

	@Accessor("submitNodeStorage")
	net.minecraft.client.renderer.SubmitNodeStorage templenz$submitNodes();

	@Accessor("fogRenderer")
	net.minecraft.client.renderer.fog.FogRenderer templenz$fog();
	*///?}

	@Accessor("featureRenderDispatcher")
	FeatureRenderDispatcher templenz$features();
}
