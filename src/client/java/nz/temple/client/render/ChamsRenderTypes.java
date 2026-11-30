package nz.temple.client.render;

import nz.temple.client.compat.Gpu;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import nz.temple.TempleNz;
import nz.temple.client.mixin.RenderTypeAccessor;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

public final class ChamsRenderTypes {
	private static final Map<Identifier, RenderType> WALLS = new HashMap<>();
	private static RenderPipeline wallPipeline;

	private ChamsRenderTypes() {
	}

	public enum Depth {
		NONE,
		TESTED,
		TESTED_NO_WRITE
	}

	private static final Map<String, RenderPipeline> PIPELINES = new HashMap<>();
	private record Key(String kind, Object a, boolean b, Object c, Object d) {
	}

	private static final Map<Key, RenderType> TYPES = new HashMap<>();

	public static RenderType flat(Identifier texture) {
		return flat(texture, false);
	}

	public static RenderType flat(Identifier texture, boolean depth) {
		return type("chams_flat", depth ? Depth.TESTED : Depth.NONE, false, texture, null);
	}

	public static RenderType shell(Identifier texture, boolean depth) {
		return type("chams_flat", depth ? Depth.TESTED_NO_WRITE : Depth.NONE, true, texture, null);
	}

	public static RenderType image(Identifier texture, Identifier picture, boolean depth) {
		return type("chams_image", depth ? Depth.TESTED : Depth.NONE, false, texture, picture);
	}

	public static RenderType energy(Identifier texture, boolean depth) {
		return energyType(texture, depth ? Depth.TESTED : Depth.NONE, false);
	}

	public static RenderType glow(Identifier texture, boolean depth) {
		return energyType(texture, depth ? Depth.TESTED_NO_WRITE : Depth.NONE, true);
	}

	public static RenderType hand(Identifier texture) {
		return handType(texture, false, false);
	}

	public static RenderType handGhost(Identifier texture) {
		Key key = new Key("ghost", null, false, texture, null);
		RenderType cached = TYPES.get(key);
		if (cached != null) {
			return cached;
		}
		RenderPipeline pipeline = PIPELINES.computeIfAbsent("hand_chams_ghost", n -> {
			RenderPipeline.Builder builder = custom("pipeline/" + n, "core/hand_chams");
			var vanilla = Gpu.depthStencil(RenderPipelines.ENTITY_TRANSLUCENT);
			builder.withDepthStencilState(new com.mojang.blaze3d.pipeline.DepthStencilState(vanilla.depthTest(), false));
			return RenderPipelines.register(builder.build());
		});
		RenderType type = RenderTypeAccessor.templenz$create("templenz_hand_chams_ghost",
				RenderSetup.builder(pipeline).withTexture("Sampler0", texture).useLightmap().useOverlay().sortOnUpload()
						.createRenderSetup());
		TYPES.put(key, type);
		return type;
	}

	public static RenderType handWalls(Identifier texture) {
		return handType(texture, false, true);
	}

	public static RenderType handGlow(Identifier texture) {
		return handType(texture, true, false);
	}

	public static RenderType knife(Identifier texture) {
		Key key = new Key("knife", null, false, texture, null);
		RenderType cached = TYPES.get(key);
		if (cached != null) {
			return cached;
		}
		RenderPipeline pipeline = PIPELINES.computeIfAbsent("knife_gem", n -> {
			RenderPipeline.Builder builder = custom("pipeline/" + n, "core/knife_gem");
			builder.withDepthStencilState(Gpu.depthStencil(RenderPipelines.ENTITY_TRANSLUCENT));
			return RenderPipelines.register(builder.build());
		});
		RenderType type = RenderTypeAccessor.templenz$create("templenz_knife_gem",
				RenderSetup.builder(pipeline).withTexture("Sampler0", texture).useLightmap().useOverlay().createRenderSetup());
		TYPES.put(key, type);
		return type;
	}

	private static RenderType handType(Identifier texture, boolean glow, boolean walls) {
		Key key = new Key("hand", walls, glow, texture, null);
		RenderType cached = TYPES.get(key);
		if (cached != null) {
			return cached;
		}
		String name = "hand_chams" + (glow ? "_glow" : "") + (walls ? "_walls" : "");
		RenderPipeline pipeline = PIPELINES.computeIfAbsent(name, n -> {
			RenderPipeline.Builder builder = custom("pipeline/" + n, "core/hand_chams");
			var vanilla = Gpu.depthStencil(RenderPipelines.ENTITY_TRANSLUCENT);
			if (glow) {
				builder.withShaderDefine("GLOW");
				builder.withDepthStencilState(new com.mojang.blaze3d.pipeline.DepthStencilState(vanilla.depthTest(), false));
				builder.withColorTargetState(0, new com.mojang.blaze3d.pipeline.ColorTargetState(
						com.mojang.blaze3d.pipeline.BlendFunction.LIGHTNING));
			} else if (!walls) {
				builder.withDepthStencilState(vanilla);
				builder.withShaderDefine("DEPTH_NUDGE");
			}
			return RenderPipelines.register(builder.build());
		});
		RenderType type = RenderTypeAccessor.templenz$create("templenz_" + name,
				RenderSetup.builder(pipeline).withTexture("Sampler0", texture).useLightmap().useOverlay().sortOnUpload()
						.createRenderSetup());
		TYPES.put(key, type);
		return type;
	}

	private static RenderType energyType(Identifier texture, Depth depth, boolean glow) {
		Key key = new Key("energy", depth, glow, texture, null);
		RenderType cached = TYPES.get(key);
		if (cached != null) {
			return cached;
		}
		String name = "chams_energy" + (glow ? "_glow" : "") + "_" + depth.name().toLowerCase(java.util.Locale.ROOT);
		RenderPipeline pipeline = PIPELINES.computeIfAbsent(name, n -> {
			RenderPipeline.Builder builder = custom("pipeline/" + n, "core/chams_energy");
			if (depth != Depth.NONE) {
				var vanilla = Gpu.depthStencil(RenderPipelines.ENTITY_TRANSLUCENT);
				builder.withDepthStencilState(depth == Depth.TESTED ? vanilla
						: new com.mojang.blaze3d.pipeline.DepthStencilState(vanilla.depthTest(), false));
			}
			if (depth == Depth.TESTED) {
				builder.withShaderDefine("DEPTH_NUDGE");
			}
			if (glow) {
				builder.withShaderDefine("GLOW");
				builder.withColorTargetState(0, new com.mojang.blaze3d.pipeline.ColorTargetState(
						com.mojang.blaze3d.pipeline.BlendFunction.LIGHTNING));
			}
			return RenderPipelines.register(builder.build());
		});
		RenderSetup.RenderSetupBuilder setup = RenderSetup.builder(pipeline).withTexture("Sampler0", texture).useLightmap().useOverlay()
				.sortOnUpload();
		//? if <26.3 {
		if (glow) {
			setup.setOutputTarget(GlowBuffer.TARGET);
		}
		//?}
		RenderType type = RenderTypeAccessor.templenz$create("templenz_" + name, setup.createRenderSetup());
		TYPES.put(key, type);
		return type;
	}

	private static RenderType type(String shader, Depth depth, boolean shell, Identifier texture, Identifier picture) {
		Key key = new Key(shader, depth, shell, texture, picture);
		RenderType cached = TYPES.get(key);
		if (cached != null) {
			return cached;
		}
		RenderPipeline pipeline = pipeline(shader, depth, shell, picture != null);
		RenderSetup.RenderSetupBuilder setup = RenderSetup.builder(pipeline).withTexture("Sampler0", texture);
		if (picture != null) {
			setup.withTexture("PictureSampler", picture, () -> RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
		}
		RenderType type = RenderTypeAccessor.templenz$create("templenz_" + pipelineName(shader, depth, shell),
				setup.useLightmap().useOverlay().sortOnUpload().createRenderSetup());
		TYPES.put(key, type);
		return type;
	}

	private static String pipelineName(String shader, Depth depth, boolean shell) {
		return shader + (shell ? "_shell" : "") + "_" + depth.name().toLowerCase(java.util.Locale.ROOT);
	}

	private static RenderPipeline pipeline(String shader, Depth depth, boolean shell, boolean picture) {
		String name = pipelineName(shader, depth, shell);
		return PIPELINES.computeIfAbsent(name, n -> {
			RenderPipeline.Builder builder = custom("pipeline/" + n, "core/" + shader);
			if (depth != Depth.NONE) {
				var vanilla = Gpu.depthStencil(RenderPipelines.ENTITY_TRANSLUCENT);
				builder.withDepthStencilState(depth == Depth.TESTED ? vanilla
						: new com.mojang.blaze3d.pipeline.DepthStencilState(vanilla.depthTest(), false));
			}
			if (depth == Depth.TESTED) {
				builder.withShaderDefine("DEPTH_NUDGE");
			}
			if (shell) {
				builder.withShaderDefine("SHELL");
			}
			if (picture) {
				builder.withBindGroupLayout(com.mojang.blaze3d.pipeline.BindGroupLayout.builder().withSampler("PictureSampler").build());
			}
			return RenderPipelines.register(builder.build());
		});
	}

	public static java.util.List<RenderPipeline> pipelines() {
		Identifier any = Identifier.withDefaultNamespace("textures/misc/white.png");
		for (boolean depth : new boolean[] {false, true}) {
			flat(any, depth);
			shell(any, depth);
			image(any, any, depth);
			energy(any, depth);
			glow(any, depth);
		}
		hand(any);
		handWalls(any);
		handGlow(any);
		knife(any);
		java.util.List<RenderPipeline> all = new java.util.ArrayList<>(PIPELINES.values());
		all.addAll(HandAura.pipelines());
		return all;
	}

	private static RenderPipeline.Builder custom(String location, String shader) {
		RenderPipeline source = RenderPipelines.ENTITY_TRANSLUCENT;
		RenderPipeline.Builder builder = RenderPipeline.builder()
				.withLocation(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, location))
				.withVertexShader(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, shader))
				.withFragmentShader(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, shader))
				.withDepthStencilState(Optional.empty())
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
		return builder;
	}

	public static RenderType walls(Identifier texture) {
		return WALLS.computeIfAbsent(texture, ChamsRenderTypes::create);
	}

	private static RenderType create(Identifier texture) {
		if (wallPipeline == null) {
			RenderPipeline source = RenderPipelines.ENTITY_TRANSLUCENT_EMISSIVE;
			RenderPipeline.Builder builder = RenderPipeline.builder()
					.withLocation(Identifier.fromNamespaceAndPath(TempleNz.MOD_ID, "pipeline/chams_walls"))
					.withVertexShader(nz.temple.client.compat.Gpu.vertexShader(source))
					.withFragmentShader(nz.temple.client.compat.Gpu.fragmentShader(source))
					.withDepthStencilState(Optional.empty())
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
			ShaderDefines defines = source.getShaderDefines();
			for (String flag : defines.flags()) {
				builder.withShaderDefine(flag);
			}
			for (var entry : defines.values().entrySet()) {
				String value = entry.getValue();
				try {
					builder.withShaderDefine(entry.getKey(), Integer.parseInt(value));
				} catch (NumberFormatException ignored) {
					builder.withShaderDefine(entry.getKey(), Float.parseFloat(value));
				}
			}
			wallPipeline = RenderPipelines.register(builder.build());
		}
		RenderSetup setup = RenderSetup.builder(wallPipeline)
				.withTexture("Sampler0", texture)
				.useLightmap()
				.useOverlay()
				.sortOnUpload()
				.createRenderSetup();
		return RenderTypeAccessor.templenz$create("templenz_chams_walls", setup);
	}
}
