package nz.temple.client.render;

import nz.temple.client.compat.Gpu;
import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import nz.temple.TempleNz;
import nz.temple.client.modules.render.Ambience;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;

public final class ScreenFilter {
	private static final Logger LOGGER = LoggerFactory.getLogger(TempleNz.NAME + "/filter");
	private static final int CONFIG_BYTES = 64;
	private static final ByteBuffer CONFIG = ByteBuffer.allocateDirect(CONFIG_BYTES).order(ByteOrder.nativeOrder());

	private static RenderPipeline pipeline;
	private static GpuBuffer config;
	private static boolean failed;
	private static boolean done;

	private ScreenFilter() {
	}

	public static void register() {
		LevelRenderEvents.END_MAIN.register(context -> nz.temple.client.compat.Gpu.outsidePass(() -> {
			Ambience a = Ambience.active();
			done = false;
			if (a != null && !a.filterHand()) {
				done = apply(a.grade(), a.tintColor());
			}
		}));
	}

	public static void beforeGui() {
		Minecraft mc = Minecraft.getInstance();
		Ambience a = Ambience.active();
		if (!done && a != null && a.filterHand() && mc.level != null && apply(a.grade(), a.tintColor())) {
			SceneCopy.resolve(mc.gameRenderer.mainRenderTarget());
		}
		done = false;
	}

	private static boolean apply(float[] g, int tint) {
		if (failed || g == null || !ShaderSupport.ok(ShaderSupport.Effect.SCREEN_FILTER) || Gpu.shaderPackActive()) {
			return false;
		}
		try {
			RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
			ensure();
			CONFIG.clear();
			Std140Builder.intoBuffer(CONFIG)
					.putVec4(g[0], g[1], g[2], g[3])
					.putVec4(g[4], g[5], g[6], (float) ((System.nanoTime() % 3_600_000_000_000L) / 1e9))
					.putVec4(((tint >> 16) & 0xFF) / 255f, ((tint >> 8) & 0xFF) / 255f, (tint & 0xFF) / 255f, (float) main.width / Math.max(1, main.height))
					.putVec4(WorldEffects.current() != null ? 1 : 0, 0, 0, 0);
			CONFIG.clear();
			var encoder = RenderSystem.getDevice().createCommandEncoder();
			encoder.writeToBuffer(config.slice(), CONFIG);
			SceneCopy.fullscreen(main, (in, out) -> {
				try (RenderPass pass = Gpu.openPass(encoder, () -> "Temple filter", out, Optional.empty())) {
					pass.setPipeline(nz.temple.client.compat.Gpu.pipeline(pipeline));
					RenderSystem.bindDefaultUniforms(pass);
					pass.setUniform("FilterConfig", config);
					pass.bindTexture("InSampler", in, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
					pass.bindTexture("DepthSampler", main.getDepthTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
					Gpu.drawFullscreen(pass);
				}
			});
			return true;
		} catch (RuntimeException e) {
			failed = true;
			LOGGER.error("Screen filter disabled", e);
			return false;
		}
	}

	private static void ensure() {
		if (config == null) {
			pipeline();
			config = RenderSystem.getDevice().createBuffer(() -> "Temple filter config",
					GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, CONFIG_BYTES);
		}
	}

	public static RenderPipeline pipeline() {
		if (pipeline == null) {
			pipeline = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
					.withLocation(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "pipeline/screen_filter"))
					.withVertexShader(Identifier.withDefaultNamespace("core/screenquad"))
					.withFragmentShader(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "core/screen_filter"))
					.withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
					.withBindGroupLayout(BindGroupLayout.builder().withSampler("DepthSampler").build())
					.withBindGroupLayout(BindGroupLayout.builder().withUniform("FilterConfig", UniformType.UNIFORM_BUFFER).build())
					.withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_ALL))
					.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
					.build());
		}
		return pipeline;
	}
}
