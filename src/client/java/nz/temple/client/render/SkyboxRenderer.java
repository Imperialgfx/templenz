package nz.temple.client.render;

import nz.temple.client.compat.Gpu;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import nz.temple.TempleNz;

import java.util.Optional;
import java.util.OptionalDouble;

public final class SkyboxRenderer {
	private static final Logger LOGGER = LoggerFactory.getLogger(TempleNz.NAME + "/skybox");
	private static final float R = 10f;

	private static RenderPipeline pipeline;
	private static RenderPipeline farPipeline;
	private static Runnable deferred;
	private static Matrix4f deferredView;
	private static GpuBuffer cube;
	private static boolean failed;
	private static RenderPipeline panoramaPipeline;
	private static com.mojang.blaze3d.textures.GpuTexture panorama;
	private static com.mojang.blaze3d.textures.GpuTextureView panoramaView;
	private static final int PANORAMA_W = 768;
	private static final int PANORAMA_H = 384;
	private static com.mojang.blaze3d.textures.GpuTextureView lastTexture;
	private static GpuSampler lastSampler;
	private static Vector4f lastColour;
	private static Vector3f lastOffset;
	private static Matrix4f lastSkyData;
	private static float lastSpin;
	private static float lastTilt;
	private static long lastDrawn;
	private static RenderPass into;

	private SkyboxRenderer() {
	}

	public static boolean draw(RenderTarget target, Identifier texture, int tint, float brightness, float spin, float tilt,
			float twinkle, boolean starField, int fogColor, float fogAmount, int style, float aurora, int palette,
			float constellationAzimuth, int constellation, int skyA, int skyB, boolean themedShader) {
		if (failed || target == null || !ShaderSupport.ok(ShaderSupport.Effect.SKYBOX)) {
			return false;
		}
		try {
			ensure();
			AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(texture);
			GpuSampler sampler = RenderSystem.getSamplerCache()
					.getSampler(AddressMode.REPEAT, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, true);
			boolean late = deferredView != null;
			Matrix4f view = (late ? new Matrix4f(deferredView) : Gpu.modelView()).rotateX(tilt).rotateY(spin);
			Vector4f colour = new Vector4f(((tint >> 16) & 0xFF) / 255f, ((tint >> 8) & 0xFF) / 255f, (tint & 0xFF) / 255f, brightness);
			float seconds = (float) ((System.nanoTime() % 3_600_000_000_000L) / 1e9);
			Matrix4f skyData = new Matrix4f();
			skyData.m00(((fogColor >> 16) & 0xFF) / 255f);
			skyData.m01(((fogColor >> 8) & 0xFF) / 255f);
			skyData.m02((fogColor & 0xFF) / 255f);
			skyData.m03(Math.max(0, Math.min(1, fogAmount)));
			skyData.m10(style);
			skyData.m11(Math.max(0, Math.min(1, aurora)));
			skyData.m12(palette);
			skyData.m13(constellationAzimuth);
			skyData.m20(((skyA >> 16) & 0xFF) / 255f);
			skyData.m21(((skyA >> 8) & 0xFF) / 255f);
			skyData.m22((skyA & 0xFF) / 255f);
			skyData.m23(constellation);
			skyData.m30(((skyB >> 16) & 0xFF) / 255f);
			skyData.m31(((skyB >> 8) & 0xFF) / 255f);
			skyData.m32((skyB & 0xFF) / 255f);
			skyData.m33(themedShader ? 1 : 0);
			float detail = (starField ? 1 : 0) + 2 * Quality.pick(0, 1, 2, 3);
			GpuBufferSlice transform = RenderSystem.getDynamicUniforms()
					.writeTransform(view, colour, new Vector3f(seconds, twinkle, detail), skyData);
			lastTexture = tex.getTextureView();
			lastSampler = sampler;
			lastColour = colour;
			lastOffset = new Vector3f(seconds, twinkle, detail);
			lastSkyData = skyData;
			lastSpin = spin;
			lastTilt = tilt;
			lastDrawn = System.nanoTime();
			RenderSystem.AutoStorageIndexBuffer indices = Gpu.sequentialBuffer(PrimitiveTopology.QUADS);
			GpuBuffer indexBuffer = indices.getBuffer(36);
			RenderPass own = into != null ? null
					: Gpu.openPass(RenderSystem.getDevice().createCommandEncoder(), () -> "Temple skybox", target.getColorTextureView(),
							Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty());
			try {
				RenderPass pass = own != null ? own : into;
				pass.setPipeline(nz.temple.client.compat.Gpu.pipeline(late ? farPipeline : pipeline));
				RenderSystem.bindDefaultUniforms(pass);
				pass.setUniform("DynamicTransforms", transform);
				pass.bindTexture("Sampler0", tex.getTextureView(), sampler);
				Gpu.vertices(pass, cube);
				pass.setIndexBuffer(indexBuffer, indices.type());
				Gpu.drawIndexed(pass, 36, 0, 0);
			} finally {
				if (own != null) {
					own.close();
				}
			}
			return true;
		} catch (RuntimeException e) {
			failed = true;
			LOGGER.error("Skybox disabled: could not draw it", e);
			return false;
		}
	}

	public static void defer(Runnable draw) {
		deferred = draw;
		deferredView = Gpu.modelView();
	}

	public static void register() {
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.AFTER_OPAQUE_TERRAIN.register(ctx -> {
			Runnable draw = deferred;
			deferred = null;
			if (draw != null) {
				Gpu.outsidePass(() -> {
					try {
						draw.run();
					} finally {
						deferredView = null;
					}
				});
			} else {
				deferredView = null;
			}
		});
	}

	public static com.mojang.blaze3d.textures.GpuTextureView panorama() {
		//? if >=26.3 {
		/*
		return null;
		*///?} else {
		if (failed || lastTexture == null || System.nanoTime() - lastDrawn > 250_000_000L) {
			return null;
		}
		try {
			ensure();
			var device = RenderSystem.getDevice();
			if (panorama == null) {
				panorama = Gpu.createTexture(() -> "Temple sky panorama",
						com.mojang.blaze3d.textures.GpuTexture.USAGE_TEXTURE_BINDING | com.mojang.blaze3d.textures.GpuTexture.USAGE_RENDER_ATTACHMENT,
						com.mojang.blaze3d.GpuFormat.RGBA8_UNORM, PANORAMA_W, PANORAMA_H, 1, 1);
				panoramaView = device.createTextureView(panorama);
			}
			Matrix4f turn = new Matrix4f().rotateX(lastTilt).rotateY(lastSpin);
			GpuBufferSlice transform = RenderSystem.getDynamicUniforms().writeTransform(turn, lastColour, lastOffset, lastSkyData);
			try (RenderPass pass = Gpu.openPass(device.createCommandEncoder(), () -> "Temple sky panorama", panoramaView, Optional.empty())) {
				pass.setPipeline(Gpu.pipeline(panoramaPipeline));
				RenderSystem.bindDefaultUniforms(pass);
				pass.setUniform("DynamicTransforms", transform);
				pass.bindTexture("Sampler0", lastTexture, lastSampler);
				Gpu.drawFullscreen(pass);
			}
			return panoramaView;
		} catch (RuntimeException e) {
			failed = true;
			LOGGER.error("Skybox disabled: could not draw its reflection probe", e);
			return null;
		}
		//?}
	}

	public static boolean canDefer() {
		//? if >=26.3 {
		/*return false;
		*///?} else {
		return !failed && ShaderSupport.ok(ShaderSupport.Effect.SKYBOX) && !"false".equals(System.getProperty("temple.sky.defer"));
		//?}
	}

	public static void drawInto(RenderPass pass) {
		into = pass;
	}

	public static RenderPipeline pipeline() {
		ensure();
		return pipeline;
	}

	public static java.util.List<RenderPipeline> pipelines() {
		ensure();
		return panoramaPipeline == null ? java.util.List.of(pipeline, farPipeline) : java.util.List.of(pipeline, farPipeline, panoramaPipeline);
	}

	private static void ensure() {
		if (pipeline == null) {
			pipeline = build(false);
			farPipeline = build(true);
			//? if <26.3 {
			panoramaPipeline = buildPanorama();
			//?}
		}
		if (cube == null) {
			cube = buildCube();
		}
	}

	private static RenderPipeline buildPanorama() {
		RenderPipeline source = RenderPipelines.END_SKY;
		RenderPipeline.Builder builder = RenderPipeline.builder()
				.withLocation(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "pipeline/skybox_panorama"))
				.withVertexShader(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "core/skybox_panorama"))
				.withFragmentShader(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "core/skybox"))
				.withShaderDefine("PANORAMA")
				.withDepthStencilState(Optional.empty())
				.withCull(false)
				.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
				.withColorTargetState(new com.mojang.blaze3d.pipeline.ColorTargetState(Optional.empty(), com.mojang.blaze3d.GpuFormat.RGBA8_UNORM,
						com.mojang.blaze3d.pipeline.ColorTargetState.WRITE_ALL));
		for (var layout : Gpu.bindGroupLayouts(source)) {
			builder.withBindGroupLayout(layout);
		}
		return RenderPipelines.register(builder.build());
	}

	private static RenderPipeline build(boolean far) {
		RenderPipeline source = RenderPipelines.END_SKY;
		RenderPipeline.Builder builder = RenderPipeline.builder()
				.withLocation(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "pipeline/skybox"))
				.withVertexShader(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "core/skybox"))
				.withFragmentShader(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "core/skybox"))
				.withDepthStencilState(Optional.ofNullable(Gpu.depthStencil(source)))
				.withCull(false)
				.withPrimitiveTopology(Gpu.topology(source));
		for (var layout : Gpu.bindGroupLayouts(source)) {
			builder.withBindGroupLayout(layout);
		}
		for (int i = 0; i < nz.temple.client.compat.Gpu.colorTargets(source).size(); i++) {
			builder.withColorTargetState(i, nz.temple.client.compat.Gpu.colorTargets(source).get(i));
		}
		for (int i = 0; i < nz.temple.client.compat.Gpu.vertexBindings(source).size(); i++) {
			builder.withVertexBinding(i, nz.temple.client.compat.Gpu.vertexBindings(source).get(i));
		}
		if (far) {
			//? if >=26 {
			builder.withShaderDefine("SKY_FAR", Gpu.depthZeroToOne() ? 0f : -1f);
			//?} else {
			/*builder.withShaderDefine("SKY_FAR", 1f);
			*///?}
			var terrain = Gpu.depthStencil(RenderPipelines.SOLID_TERRAIN);
			builder.withDepthStencilState(new com.mojang.blaze3d.pipeline.DepthStencilState(terrain.depthTest(), false));
			builder.withLocation(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "pipeline/skybox_far"));
		}
		return RenderPipelines.register(builder.build());
	}

	private static GpuBuffer buildCube() {
		float[][] faces = {
				{-R, -R, -R, -R, -R, R, R, -R, R, R, -R, -R},
				{-R, R, -R, R, R, -R, R, R, R, -R, R, R},
				{-R, -R, -R, R, -R, -R, R, R, -R, -R, R, -R},
				{-R, -R, R, -R, R, R, R, R, R, R, -R, R},
				{-R, -R, -R, -R, R, -R, -R, R, R, -R, -R, R},
				{R, -R, -R, R, -R, R, R, R, R, R, R, -R},
		};
		try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(24 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
			BufferBuilder builder = Gpu.bufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
			for (float[] f : faces) {
				for (int v = 0; v < 4; v++) {
					builder.addVertex(f[v * 3], f[v * 3 + 1], f[v * 3 + 2]).setUv(0, 0).setColor(0xFFFFFFFF);
				}
			}
			try (MeshData mesh = builder.buildOrThrow()) {
				return RenderSystem.getDevice().createBuffer(() -> "Temple skybox cube", 40, mesh.vertexBuffer());
			}
		}
	}
}
