//? if >=26.3 {
/*
package nz.temple.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.frontend.shaders.PipelineBuilder;
import net.minecraft.resources.Identifier;
import nz.temple.client.compat.ShaderLocations;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(PipelineBuilder.class)
public abstract class ShaderLocationsMixin {
	@WrapOperation(method = "generateBackendCreateInfo", at = @At(value = "INVOKE",
			target = "Lcom/mojang/renderpearl/frontend/shaders/PipelineBuilder;loadShaderSource(Lnet/minecraft/resources/Identifier;Lcom/mojang/renderpearl/api/pipeline/ShaderType;Lcom/mojang/renderpearl/api/pipeline/ShaderSource;)Ljava/lang/String;"))
	private String temple$locations(Identifier id, ShaderType type, ShaderSource source, Operation<String> original,
			RenderPipeline pipeline, ShaderSource pipelineSource,
			it.unimi.dsi.fastutil.objects.ReferenceArrayList<?> shaders, it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<?> locations) {
		String text = original.call(id, type, source);
		if (text == null || !"templenz".equals(id.getNamespace())) {
			return text;
		}
		Identifier fragmentId = pipeline.getShaders().get(ShaderType.FRAGMENT);
		Identifier vertexId = pipeline.getShaders().get(ShaderType.VERTEX);
		String fragment = type == ShaderType.FRAGMENT ? text
				: fragmentId == null ? null : original.call(fragmentId, ShaderType.FRAGMENT, source);
		String vertex = type == ShaderType.VERTEX ? text
				: vertexId == null ? null : original.call(vertexId, ShaderType.VERTEX, source);
		Map<String, Integer> fixed = fragment == null ? Map.of() : ShaderLocations.explicitInputs(fragment);
		ShaderLocations.Vertex laidOut = vertex == null ? null : ShaderLocations.vertex(vertex, fixed);
		if (type == ShaderType.VERTEX) {
			return laidOut == null ? text : laidOut.source();
		}
		return ShaderLocations.fragment(text, laidOut == null ? Map.of() : laidOut.outputs());
	}
}
*///?}
