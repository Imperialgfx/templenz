package nz.temple.client.compat;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector4fc;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;

public final class Gpu {
	private static boolean passOpen;
	private static boolean draining;
	private static final java.util.ArrayDeque<Runnable> DEFERRED = new java.util.ArrayDeque<>();
	private static final boolean IRIS = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("iris");

	private Gpu() {
	}

	public static boolean irisSplitsMainPass() {
		return IRIS;
	}

	private static Object irisApi;
	private static java.lang.reflect.Method irisPackInUse;
	private static boolean irisLookedUp;

	public static boolean shaderPackActive() {
		if (!IRIS) {
			return false;
		}
		if (!irisLookedUp) {
			irisLookedUp = true;
			try {
				Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				irisApi = api.getMethod("getInstance").invoke(null);
				irisPackInUse = api.getMethod("isShaderPackInUse");
			} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
				org.slf4j.LoggerFactory.getLogger("templenz/gpu").warn("Iris is installed but its API could not be reached; shader packs go unnoticed", e);
			}
		}
		if (irisPackInUse == null) {
			return false;
		}
		long now = System.nanoTime();
		if (irisChecked && now - irisCheckedAt < 4_000_000L) {
			return irisPackCached;
		}
		irisCheckedAt = now;
		irisChecked = true;
		try {
			irisPackCached = Boolean.TRUE.equals(irisPackInUse.invoke(irisApi));
		} catch (ReflectiveOperationException | RuntimeException e) {
			irisPackCached = false;
		}
		return irisPackCached;
	}

	private static long irisCheckedAt;
	private static boolean irisChecked;
	private static boolean irisPackCached;

	public static void outsidePass(Runnable work) {
		if (passOpen) {
			DEFERRED.add(work);
		} else {
			work.run();
		}
	}

	public static void passOpened() {
		passOpen = true;
	}

	public static void passClosed() {
		passOpen = false;
		if (draining) {
			return;
		}
		draining = true;
		try {
			Runnable next;
			while (!passOpen && (next = DEFERRED.poll()) != null) {
				try {
					next.run();
				} catch (RuntimeException e) {
					org.slf4j.LoggerFactory.getLogger("templenz/gpu").error("Deferred render work failed", e);
				}
			}
		} finally {
			draining = false;
		}
	}

	//? if >=26.3 {
	/*public static com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline pipeline(RenderPipeline pipeline) {
		return RenderSystem.getCompiledPipeline(pipeline);
	}
	*///?} else {
	public static RenderPipeline pipeline(RenderPipeline pipeline) {
		return pipeline;
	}
	//?}

	public static boolean precompile(RenderPipeline pipeline) {
		//? if >=26.3 {
		/*try {
			return RenderSystem.getCompiledPipelineNullable(pipeline) != null;
		} catch (RuntimeException e) {
			return false;
		}
		*///?} else {
		return RenderSystem.getDevice().precompilePipeline(pipeline).isValid();
		//?}
	}

	public static List<ColorTargetState> colorTargets(RenderPipeline pipeline) {
		//? if >=26.3 {
		/*return pipeline.getColorTargetStates();
		*///?} else if >=26 {
		return java.util.Arrays.asList(pipeline.getColorTargetStates());
		//?} else {
		/*int mask = (pipeline.isWriteColor() ? ColorTargetState.WRITE_COLOR : 0) | (pipeline.isWriteAlpha() ? ColorTargetState.WRITE_ALPHA : 0);
		return List.of(new ColorTargetState(pipeline.getBlendFunction(), GpuFormat.RGBA8_UNORM, mask));
		*///?}
	}

	public static List<VertexFormat> vertexBindings(RenderPipeline pipeline) {
		//? if >=26.3 {
		/*return pipeline.getVertexFormatBindings();
		*///?} else if >=26 {
		return java.util.Arrays.asList(pipeline.getVertexFormatBindings());
		//?} else {
		/*return List.of(pipeline.getVertexFormat());
		*///?}
	}

	public static VertexFormat vertexFormat(RenderPipeline pipeline) {
		//? if >=26 {
		return pipeline.getVertexFormatBinding(0);
		//?} else {
		/*return pipeline.getVertexFormat();
		*///?}
	}

	public static PrimitiveTopology topology(RenderPipeline pipeline) {
		//? if >=26 {
		return pipeline.getPrimitiveTopology();
		//?} else {
		/*return PrimitiveTopology.of(pipeline.getVertexFormatMode());
		*///?}
	}

	public static @Nullable DepthStencilState depthStencil(RenderPipeline pipeline) {
		//? if >=26 {
		return pipeline.getDepthStencilState();
		//?} else {
		/*com.mojang.blaze3d.platform.CompareOp test = switch (pipeline.getDepthTestFunction()) {
			case LEQUAL_DEPTH_TEST -> com.mojang.blaze3d.platform.CompareOp.GREATER_THAN_OR_EQUAL;
			case LESS_DEPTH_TEST -> com.mojang.blaze3d.platform.CompareOp.GREATER_THAN;
			case EQUAL_DEPTH_TEST -> com.mojang.blaze3d.platform.CompareOp.EQUAL;
			case GREATER_DEPTH_TEST -> com.mojang.blaze3d.platform.CompareOp.LESS_THAN;
			default -> com.mojang.blaze3d.platform.CompareOp.ALWAYS_PASS;
		};
		if (test == com.mojang.blaze3d.platform.CompareOp.ALWAYS_PASS && !pipeline.isWriteDepth()) {
			return null;
		}
		return new DepthStencilState(test, pipeline.isWriteDepth(), pipeline.getDepthBiasScaleFactor(), pipeline.getDepthBiasConstant());
		*///?}
	}

	public static List<BindGroupLayout> bindGroupLayouts(RenderPipeline pipeline) {
		//? if >=26 {
		return pipeline.getBindGroupLayouts();
		//?} else {
		/*BindGroupLayout.Builder layout = BindGroupLayout.builder();
		pipeline.getSamplers().forEach(layout::withSampler);
		for (var uniform : pipeline.getUniforms()) {
			if (uniform.textureFormat() != null) {
				layout.withUniform(uniform.name(), uniform.type(), format(uniform.textureFormat()));
			} else {
				layout.withUniform(uniform.name(), uniform.type());
			}
		}
		return List.of(layout.build());
		*///?}
	}

	public static Identifier vertexShader(RenderPipeline pipeline) {
		//? if >=26.3 {
		/*return pipeline.getShaders().get(com.mojang.blaze3d.shaders.ShaderType.VERTEX);
		*///?} else {
		return pipeline.getVertexShader();
		//?}
	}

	public static Identifier fragmentShader(RenderPipeline pipeline) {
		//? if >=26.3 {
		/*return pipeline.getShaders().get(com.mojang.blaze3d.shaders.ShaderType.FRAGMENT);
		*///?} else {
		return pipeline.getFragmentShader();
		//?}
	}

	public static TextureTarget textureTarget(String label, int width, int height, boolean depth, GpuFormat color) {
		//? if >=26.3 {
		/*return new TextureTarget(label, width, height, color, depth ? GpuFormat.D32_FLOAT : null);
		*///?} else if >=26 {
		return new TextureTarget(label, width, height, depth, color);
		//?} else {
		/*return nz.temple.client.compat.legacy.LegacyTextures.withFormat(color, () -> new TextureTarget(label, width, height, depth));
		*///?}
	}

	public static GpuTexture createTexture(Supplier<String> label, int usage, GpuFormat format, int width, int height, int layers,
			int mips) {
		//? if >=26 {
		return RenderSystem.getDevice().createTexture(label, usage, format, width, height, layers, mips);
		//?} else {
		/*return nz.temple.client.compat.legacy.LegacyTextures.withFormat(format,
				() -> RenderSystem.getDevice().createTexture(label, usage, format.textureFormat(), width, height, layers, mips));
		*///?}
	}

	public static GpuFormat format(GpuTexture texture) {
		//? if >=26 {
		return texture.getFormat();
		//?} else {
		/*return format(texture.getFormat());
		*///?}
	}

	//? if <26 {
	/*private static GpuFormat format(com.mojang.blaze3d.textures.TextureFormat format) {
		return switch (format) {
			case DEPTH32 -> GpuFormat.D32_FLOAT;
			case RED8, RED8I -> GpuFormat.R8_UNORM;
			default -> GpuFormat.RGBA8_UNORM;
		};
	}
	*///?}

	public static String deviceName() {
		try {
			//? if >=26 {
			return String.valueOf(RenderSystem.getDevice().getDeviceInfo().name());
			//?} else {
			/*return String.valueOf(RenderSystem.getDevice().getRenderer());
			*///?}
		} catch (RuntimeException e) {
			return "";
		}
	}

	public static String deviceKind() {
		try {
			//? if >=26 {
			return RenderSystem.getDevice().getDeviceInfo().type().name();
			//?} else {
			/*return null;
			*///?}
		} catch (RuntimeException e) {
			return null;
		}
	}

	public static boolean depthZeroToOne() {
		//? if >=26 {
		return RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
		//?} else {
		/*return false;
		*///?}
	}

	public static RenderPass openPass(CommandEncoder encoder, Supplier<String> label, GpuTextureView color, Optional<Vector4fc> clear) {
		//? if >=26 {
		return encoder.createRenderPass(label, color, clear);
		//?} else {
		/*return encoder.createRenderPass(label, color, argb(clear));
		*///?}
	}

	public static RenderPass openPass(CommandEncoder encoder, Supplier<String> label, GpuTextureView color, Optional<Vector4fc> clear,
			@Nullable GpuTextureView depth, OptionalDouble clearDepth) {
		//? if >=26 {
		return encoder.createRenderPass(label, color, clear, depth, clearDepth);
		//?} else {
		/*OptionalDouble legacyDepth = clearDepth.isPresent() ? OptionalDouble.of(1 - clearDepth.getAsDouble()) : clearDepth;
		return encoder.createRenderPass(label, color, argb(clear), depth, legacyDepth);
		*///?}
	}

	//? if <26 {
	/*private static java.util.OptionalInt argb(Optional<Vector4fc> colour) {
		return colour.map(c -> java.util.OptionalInt.of(argb(c))).orElse(java.util.OptionalInt.empty());
	}

	private static int argb(Vector4fc c) {
		return net.minecraft.util.ARGB.colorFromFloat(c.w(), c.x(), c.y(), c.z());
	}
	*///?}

	public static void clear(CommandEncoder encoder, GpuTexture texture, Vector4fc colour) {
		//? if >=26 {
		encoder.clearColorTexture(texture, colour);
		//?} else {
		/*encoder.clearColorTexture(texture, argb(colour));
		*///?}
	}

	public static void clearDepthFar(CommandEncoder encoder, GpuTexture depth) {
		//? if >=26 {
		encoder.clearDepthTexture(depth, 0.0);
		//?} else {
		/*encoder.clearDepthTexture(depth, 1.0);
		*///?}
	}

	public static void vertices(RenderPass pass, GpuBuffer buffer) {
		//? if >=26 {
		pass.setVertexBuffer(0, buffer.slice());
		//?} else {
		/*pass.setVertexBuffer(0, buffer);
		*///?}
	}

	public static void drawFullscreen(RenderPass pass) {
		//? if >=26 {
		pass.draw(3, 1, 0, 0);
		//?} else {
		/*pass.draw(0, 3);
		*///?}
	}

	public static void drawIndexed(RenderPass pass, int indexCount, int firstIndex, int baseVertex) {
		//? if >=26 {
		pass.drawIndexed(indexCount, 1, firstIndex, baseVertex, 0);
		//?} else {
		/*pass.drawIndexed(baseVertex, firstIndex, indexCount, 1);
		*///?}
	}

	private static final int RESERVED_INDICES = 1 << 19;

	public static void reserveSequentialIndices() {
		for (PrimitiveTopology topology : new PrimitiveTopology[] {PrimitiveTopology.QUADS, PrimitiveTopology.TRIANGLES,
				PrimitiveTopology.LINES}) {
			sequentialBuffer(topology).getBuffer(RESERVED_INDICES);
		}
	}

	public static RenderSystem.AutoStorageIndexBuffer sequentialBuffer(PrimitiveTopology topology) {
		//? if >=26 {
		return RenderSystem.getSequentialBuffer(topology);
		//?} else {
		/*return RenderSystem.getSequentialBuffer(topology.mode);
		*///?}
	}

	public static void writeRgba(GpuTexture texture, java.nio.ByteBuffer data, int width, int height) {
		//? if >=26 {
		RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, data, 0, 0, 0, 0, width, height);
		//?} else {
		/*RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, data, com.mojang.blaze3d.platform.NativeImage.Format.RGBA,
				0, 0, 0, 0, width, height);
		*///?}
	}

	public static void writeRgbaRect(GpuTexture texture, java.nio.ByteBuffer data, int x, int y, int width, int height) {
		//? if >=26 {
		RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, data, 0, 0, x, y, width, height);
		//?} else {
		/*RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, data, com.mojang.blaze3d.platform.NativeImage.Format.RGBA,
				0, 0, x, y, width, height);
		*///?}
	}

	public static com.mojang.blaze3d.vertex.BufferBuilder bufferBuilder(com.mojang.blaze3d.vertex.ByteBufferBuilder bytes,
			PrimitiveTopology topology, VertexFormat format) {
		//? if >=26 {
		return new com.mojang.blaze3d.vertex.BufferBuilder(bytes, topology, format);
		//?} else {
		/*return new com.mojang.blaze3d.vertex.BufferBuilder(bytes, topology.mode, format);
		*///?}
	}

	public static void blit(net.minecraft.client.gui.GuiGraphicsExtractor g, GpuTextureView view, com.mojang.blaze3d.textures.GpuSampler sampler,
			int x0, int y0, int x1, int y1, float u0, float u1, float v0, float v1) {
		//? if >=26 {
		g.blit(view, sampler, x0, y0, x1, y1, u0, u1, v0, v1);
		//?} else {
		/*((nz.temple.client.mixin.LegacyGuiBlitInvoker) g).templenz$submitBlit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
				view, sampler, x0, y0, x1, y1, u0, u1, v0, v1, -1);
		*///?}
	}

	public static Matrix4f modelView() {
		//? if >=26 {
		return RenderSystem.getModelViewMatrixCopy();
		//?} else {
		/*return new Matrix4f(RenderSystem.getModelViewMatrix());
		*///?}
	}
}
