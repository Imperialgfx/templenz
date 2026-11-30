package nz.temple.client.render;

import nz.temple.client.compat.Gpu;
import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import nz.temple.TempleNz;
import nz.temple.client.modules.render.Animations;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.Optional;

public final class HandAura {
	private static final Logger LOGGER = LoggerFactory.getLogger(TempleNz.NAME + "/wisp");
	private static final int TRAIL_BYTES = 16 * 3;
	private static final int WISP_BYTES = 16 * 3;
	private static final ByteBuffer TRAIL = ByteBuffer.allocateDirect(TRAIL_BYTES).order(ByteOrder.nativeOrder());
	private static final ByteBuffer WISP = ByteBuffer.allocateDirect(WISP_BYTES).order(ByteOrder.nativeOrder());
	private static final float HAND_FOV = (float) Math.toRadians(70);

	private static RenderPipeline trailPipeline;
	private static RenderPipeline wispPipeline;
	private static GpuBuffer trailConfig;
	private static GpuBuffer wispConfig;
	private static final GpuTexture[] history = new GpuTexture[2];
	private static final GpuTextureView[] historyView = new GpuTextureView[2];
	private static int current;
	private static boolean failed;

	private static Vector3f grip;
	private static Vector3f tip;
	private static float[] lastGrip;
	private static float[] lastTip;
	private static long lastDrawn;

	private HandAura() {
	}

	static void record(List<Afterimages.Part> parts) {
		Afterimages.Part item = null;
		Afterimages.Part arm = null;
		for (Afterimages.Part part : parts) {
			if (part.quads() != null && item == null) {
				item = part;
			} else if (part.model() != null && arm == null) {
				arm = part;
			}
		}
		Vector3f[] ends = item != null ? itemEnds(item) : arm != null ? armEnds(arm) : null;
		Matrix4f modelView = Gpu.modelView();
		grip = ends == null ? null : modelView.transformPosition(ends[0]);
		tip = ends == null ? null : modelView.transformPosition(ends[1]);
	}

	public static void afterHand() {
		Animations a = Animations.active();
		if (failed || a == null || !a.wisp() || Animations.hidesHand() || Gpu.shaderPackActive()
				|| !ShaderSupport.ok(ShaderSupport.Effect.CHAMS)) {
			return;
		}
		Gpu.outsidePass(() -> draw(a));
	}

	private static void draw(Animations a) {
		try {
			Minecraft mc = Minecraft.getInstance();
			RenderTarget main = mc.gameRenderer.mainRenderTarget();
			if (main.getDepthTextureView() == null) {
				return;
			}
			ensure(main);
			long now = System.nanoTime();
			double dt = lastDrawn == 0 ? 1 : (now - lastDrawn) / 1e9;
			lastDrawn = now;
			boolean fresh = dt > 0.25;
			dt = Math.min(dt, 0.1);
			float aspect = (float) main.width / Math.max(1, main.height);
			float[] g = grip == null ? null : onScreen(grip, aspect);
			float[] t = tip == null ? null : onScreen(tip, aspect);
			float[] gm = motion(g, lastGrip, fresh);
			float[] tm = motion(t, lastTip, fresh);
			lastGrip = g;
			lastTip = t;
			float trail = a.wispTrail();
			float decay = fresh ? 0 : (float) Math.exp(-dt * 3.2 / trail);
			float seconds = (float) ((now % 3_600_000_000_000L) / 1e9);
			TRAIL.clear();
			Std140Builder.intoBuffer(TRAIL)
					.putVec4(g == null ? 0 : g[0], g == null ? 0 : g[1], gm[0], gm[1])
					.putVec4(t == null ? 0 : t[0], t == null ? 0 : t[1], tm[0], tm[1])
					.putVec4(decay, (float) (0.1 * dt), seconds, aspect);
			TRAIL.clear();
			int c = a.wispColor();
			WISP.clear();
			Std140Builder.intoBuffer(WISP)
					.putVec4(((c >> 16) & 0xFF) / 255f, ((c >> 8) & 0xFF) / 255f, (c & 0xFF) / 255f, ((c >>> 24) & 0xFF) / 255f)
					.putVec4(1f / main.width, 1f / main.height, a.wispGlow(), aspect)
					.putVec4(a.wispSmoke(), 0, 0, 0);
			WISP.clear();
			var encoder = RenderSystem.getDevice().createCommandEncoder();
			encoder.writeToBuffer(trailConfig.slice(), TRAIL);
			encoder.writeToBuffer(wispConfig.slice(), WISP);
			int next = 1 - current;
			var linear = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
			var nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
			try (RenderPass pass = Gpu.openPass(encoder, () -> "Temple wisp trail", historyView[next], Optional.empty())) {
				pass.setPipeline(Gpu.pipeline(trailPipeline));
				RenderSystem.bindDefaultUniforms(pass);
				pass.setUniform("HandTrail", trailConfig);
				pass.bindTexture("DepthSampler", main.getDepthTextureView(), nearest);
				pass.bindTexture("HistorySampler", historyView[current], linear);
				Gpu.drawFullscreen(pass);
			}
			current = next;
			try (RenderPass pass = Gpu.openPass(encoder, () -> "Temple wisp", main.getColorTextureView(), Optional.empty())) {
				pass.setPipeline(Gpu.pipeline(wispPipeline));
				RenderSystem.bindDefaultUniforms(pass);
				pass.setUniform("HandWisp", wispConfig);
				pass.bindTexture("DepthSampler", main.getDepthTextureView(), nearest);
				pass.bindTexture("TrailSampler", historyView[current], linear);
				Gpu.drawFullscreen(pass);
			}
		} catch (RuntimeException e) {
			failed = true;
			LOGGER.error("Wisp disabled", e);
		}
	}

	private static float[] motion(float[] now, float[] before, boolean fresh) {
		if (fresh || now == null || before == null) {
			return new float[] {0, 0};
		}
		float dx = now[0] - before[0];
		float dy = now[1] - before[1];
		if (dx * dx + dy * dy > 0.25f) {
			return new float[] {0, 0};
		}
		return new float[] {dx, dy};
	}

	private static float[] onScreen(Vector3f p, float aspect) {
		Vector4f clip = new Matrix4f().setPerspective(HAND_FOV, aspect, 0.05f, 100f).transform(new Vector4f(p, 1));
		if (clip.w <= 1e-4f) {
			return null;
		}
		return new float[] {clip.x / clip.w * 0.5f + 0.5f, clip.y / clip.w * 0.5f + 0.5f};
	}

	private static Vector3f[] itemEnds(Afterimages.Part part) {
		float lo = Float.MAX_VALUE;
		float hi = -Float.MAX_VALUE;
		Vector3fc low = null;
		Vector3fc high = null;
		for (BakedQuad q : part.quads()) {
			for (int i = 0; i < 4; i++) {
				Vector3fc v = q.position(i);
				float s = v.x() + v.y();
				if (s < lo) {
					lo = s;
					low = v;
				}
				if (s > hi) {
					hi = s;
					high = v;
				}
			}
		}
		if (low == null) {
			return null;
		}
		return new Vector3f[] {part.pose().transformPosition(new Vector3f(low)), part.pose().transformPosition(new Vector3f(high))};
	}

	private static Vector3f[] armEnds(Afterimages.Part part) {
		Vector3f[][] out = new Vector3f[1][];
		PoseStack stack = new PoseStack();
		stack.last().pose().set(part.pose());
		stack.last().normal().set(part.normal());
		try {
			part.model().root().visit(stack, (pose, path, index, cube) -> {
				if (out[0] == null) {
					Matrix4f m = new Matrix4f(pose.pose());
					float x = (cube.minX + cube.maxX) / 32f;
					float z = (cube.minZ + cube.maxZ) / 32f;
					out[0] = new Vector3f[] {m.transformPosition(new Vector3f(x, cube.minY / 16f, z)),
							m.transformPosition(new Vector3f(x, cube.maxY / 16f, z))};
				}
			});
		} catch (RuntimeException e) {
		}
		return out[0];
	}

	private static void ensure(RenderTarget main) {
		pipelines();
		var device = RenderSystem.getDevice();
		if (trailConfig == null) {
			trailConfig = device.createBuffer(() -> "Temple wisp trail", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, TRAIL_BYTES);
			wispConfig = device.createBuffer(() -> "Temple wisp", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, WISP_BYTES);
		}
		if (history[0] == null || history[0].getWidth(0) != main.width || history[0].getHeight(0) != main.height) {
			for (int i = 0; i < 2; i++) {
				if (history[i] != null) {
					historyView[i].close();
					history[i].close();
				}
				int index = i;
				history[i] = Gpu.createTexture(() -> "Temple wisp trail " + index,
						GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_COPY_DST, GpuFormat.RGBA8_UNORM,
						main.width, main.height, 1, 1);
				historyView[i] = device.createTextureView(history[i]);
				Gpu.clear(device.createCommandEncoder(), history[i], new org.joml.Vector4f(0, 0, 0, 1));
			}
			lastDrawn = 0;
		}
	}

	public static List<RenderPipeline> pipelines() {
		if (trailPipeline == null) {
			trailPipeline = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
					.withLocation(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "pipeline/hand_trail"))
					.withVertexShader(Identifier.withDefaultNamespace("core/screenquad"))
					.withFragmentShader(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "core/hand_trail"))
					.withBindGroupLayout(BindGroupLayout.builder().withSampler("DepthSampler").build())
					.withBindGroupLayout(BindGroupLayout.builder().withSampler("HistorySampler").build())
					.withBindGroupLayout(BindGroupLayout.builder().withUniform("HandTrail", UniformType.UNIFORM_BUFFER).build())
					.withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_ALL))
					.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
					.build());
			wispPipeline = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
					.withLocation(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "pipeline/hand_wisp"))
					.withVertexShader(Identifier.withDefaultNamespace("core/screenquad"))
					.withFragmentShader(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "core/hand_wisp"))
					.withBindGroupLayout(BindGroupLayout.builder().withSampler("DepthSampler").build())
					.withBindGroupLayout(BindGroupLayout.builder().withSampler("TrailSampler").build())
					.withBindGroupLayout(BindGroupLayout.builder().withUniform("HandWisp", UniformType.UNIFORM_BUFFER).build())
					.withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
					.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
					.build());
		}
		return List.of(trailPipeline, wispPipeline);
	}
}
