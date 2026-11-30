package nz.temple.client.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import nz.temple.TempleNz;
import nz.temple.client.TempleNzClient;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class ShaderSupport {
	private static final Logger LOGGER = LoggerFactory.getLogger(TempleNz.NAME + "/shaders");

	public enum Effect {
		GLASS("Glass menus"),
		SKYBOX("Skybox"),
		CHAMS("Chams"),
		MESHES("3D cosmetics"),
		FX("Effects"),
		WET_GROUND("Wet Ground"),
		WATER("Realistic Water"),
		FOLIAGE("Waving Foliage"),
		GRASS("Realistic Grass"),
		LIGHTING("Realistic Lighting"),
		SNOW_VOLUME("Snow"),
		SNOW_DRIFTS("Snow drifts"),
		GLOW("Glow"),
		MOTION_BLUR("Motion Blur"),
		WORLD_POST("World effects"),
		SCREEN_FILTER("Colour filter"),
		SONG_BACKDROP("Song backdrop"),
		TITLE_SCENE("Title landscape"),
		BLACK_HOLE("Black hole menu"),
		DROPLETS("Volumetric water"),
		STREAMPROOF("Streamproof overlay");

		private final String label;

		Effect(String label) {
			this.label = label;
		}

		public String label() {
			return label;
		}
	}

	private static final Map<Effect, Supplier<List<RenderPipeline>>> PIPELINES = new EnumMap<>(Effect.class);

	static {
		PIPELINES.put(Effect.GLASS, GlassRenderer::pipelines);
		PIPELINES.put(Effect.SKYBOX, SkyboxRenderer::pipelines);
		PIPELINES.put(Effect.CHAMS, ChamsRenderTypes::pipelines);
		PIPELINES.put(Effect.MESHES, () -> List.of(Meshes.pipeline()));
		PIPELINES.put(Effect.FX, () -> {
			Fx fx = TempleNzClient.effects();
			return fx == null ? List.of() : fx.pipelines();
		});
		PIPELINES.put(Effect.WET_GROUND, nz.temple.client.modules.render.WetGround::pipelines);
		PIPELINES.put(Effect.WATER, nz.temple.client.modules.render.RealisticWater::pipelines);
		PIPELINES.put(Effect.FOLIAGE, nz.temple.client.modules.render.WavingFoliage::pipelines);
		PIPELINES.put(Effect.GRASS, () -> List.of(nz.temple.client.render.grass.GrassRenderer.pipeline()));
		PIPELINES.put(Effect.LIGHTING, nz.temple.client.render.light.LightingPass::pipelines);
		PIPELINES.put(Effect.SNOW_VOLUME, () -> List.of(SnowVolume.pipeline()));
		PIPELINES.put(Effect.SNOW_DRIFTS, nz.temple.client.render.snow.SnowDrifts::pipelines);
		PIPELINES.put(Effect.GLOW, GlowBuffer::pipelines);
		PIPELINES.put(Effect.MOTION_BLUR, () -> List.of(MotionBlur.pipeline()));
		PIPELINES.put(Effect.WORLD_POST, () -> List.of(WorldPost.pipeline()));
		PIPELINES.put(Effect.SCREEN_FILTER, () -> List.of(ScreenFilter.pipeline()));
		PIPELINES.put(Effect.SONG_BACKDROP, () -> List.of(nz.temple.client.render.title.SongBackdrop.pipeline()));
		PIPELINES.put(Effect.TITLE_SCENE, () -> nz.temple.client.render.title.TitleScene.get().pipelines());
		PIPELINES.put(Effect.BLACK_HOLE, () -> nz.temple.client.render.title.BlackHoleScene.get().pipelines());
		PIPELINES.put(Effect.DROPLETS, nz.temple.client.render.water.DropletRenderer::pipelines);
		PIPELINES.put(Effect.STREAMPROOF, nz.temple.client.render.streamproof.StreamproofRenderer::pipelines);
	}

	private static final EnumSet<Effect> UNSUPPORTED = EnumSet.noneOf(Effect.class);
	private static boolean due = true;
	private static List<String> toast = List.of();

	private ShaderSupport() {
	}

	public static boolean ok(Effect effect) {
		return !UNSUPPORTED.contains(effect);
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(ShaderSupport::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.gui.overlay() != null) {
			due = true;
			return;
		}
		if (due) {
			due = false;
			try {
				check();
			} catch (RuntimeException e) {
				LOGGER.error("Could not check the shaders", e);
			}
		}
		if (!toast.isEmpty() && mc.level != null && TempleNzClient.notifications() != null) {
			TempleNzClient.notifications().error("Unsupported on this GPU", String.join(", ", toast) + ": the shaders failed to compile, so these stay off");
			toast = List.of();
		}
	}

	public static synchronized List<String> check() {
		List<String> problems = new ArrayList<>();
		EnumSet<Effect> bad = EnumSet.noneOf(Effect.class);
		int compiled = 0;
		for (Map.Entry<Effect, Supplier<List<RenderPipeline>>> entry : PIPELINES.entrySet()) {
			Effect effect = entry.getKey();
			List<RenderPipeline> pipelines;
			try {
				pipelines = entry.getValue().get();
			} catch (RuntimeException e) {
				bad.add(effect);
				problems.add("building pipelines (" + effect.label() + "): " + e + java.util.Arrays.stream(e.getStackTrace())
						.filter(f -> f.getClassName().startsWith("nz.temple")).findFirst().map(f -> " at " + f).orElse(""));
				continue;
			}
			for (RenderPipeline pipeline : pipelines) {
				try {
					if (nz.temple.client.compat.Gpu.precompile(pipeline)) {
						compiled++;
					} else {
						bad.add(effect);
						problems.add(pipeline.getLocation().toString());
					}
				} catch (RuntimeException e) {
					bad.add(effect);
					problems.add(pipeline.getLocation() + ": " + e);
				}
			}
		}
		UNSUPPORTED.clear();
		UNSUPPORTED.addAll(bad);
		if (bad.isEmpty()) {
			LOGGER.info("All {} shader pipelines compiled", compiled);
			toast = List.of();
		} else {
			List<String> labels = bad.stream().map(Effect::label).toList();
			LOGGER.warn("Shaders unsupported on this GPU, so these effects stay off: {} ({})", String.join(", ", labels), problems);
			toast = labels;
		}
		return problems;
	}
}
