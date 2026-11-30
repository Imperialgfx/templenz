package nz.temple.client.modules.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;
import nz.temple.TempleNz;
import nz.temple.client.compat.Gpu;
import nz.temple.setting.Setting;
import nz.temple.util.GpuClass;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.DataInput;
import java.util.List;
import java.util.function.Function;

final class LowEndPreset extends Setting<String> {
	private static final Logger LOGGER = LoggerFactory.getLogger(TempleNz.NAME + "/performance");
	private static final int MAX_LENGTH = 8192;
	private static final String UNDO = "undo";
	private static final String OFFERED = "offered";

	private record Slot(String key, Function<Options, OptionInstance<?>> option) {
	}

	private static final List<Slot> SLOTS = List.of(
			new Slot("graphicsPreset", Options::graphicsPreset),
			new Slot("renderDistance", Options::renderDistance),
			new Slot("simulationDistance", Options::simulationDistance),
			new Slot("prioritizeChunkUpdates", Options::prioritizeChunkUpdates),
			new Slot("ambientOcclusion", Options::ambientOcclusion),
			new Slot("cloudStatus", Options::cloudStatus),
			new Slot("cloudRange", Options::cloudRange),
			new Slot("particles", Options::particles),
			new Slot("mipmapLevels", Options::mipmapLevels),
			new Slot("entityShadows", Options::entityShadows),
			new Slot("entityDistanceScaling", Options::entityDistanceScaling),
			new Slot("menuBackgroundBlurriness", Options::menuBackgroundBlurriness),
			new Slot("cutoutLeaves", Options::cutoutLeaves),
			new Slot("improvedTransparency", Options::improvedTransparency),
			new Slot("weatherRadius", Options::weatherRadius),
			new Slot("maxAnisotropyBit", Options::maxAnisotropyBit),
			new Slot("textureFiltering", Options::textureFiltering),
			new Slot("biomeBlendRadius", Options::biomeBlendRadius),
			new Slot("framerateLimit", Options::framerateLimit));

	private static int machine = -1;
	private final Runnable changed;

	LowEndPreset(Runnable changed) {
		super("Low-end state", "");
		this.changed = changed;
		internal();
	}

	boolean hasUndo() {
		return state().has(UNDO);
	}

	boolean offered() {
		JsonElement e = state().get(OFFERED);
		return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() && e.getAsBoolean();
	}

	void markOffered() {
		JsonObject s = state();
		s.addProperty(OFFERED, true);
		store(s);
	}

	static int machineLevel() {
		if (machine < 0) {
			machine = GpuClass.classify(Gpu.deviceName(), Gpu.deviceKind(), Runtime.getRuntime().availableProcessors(),
					Runtime.getRuntime().maxMemory() >> 20);
		}
		return machine;
	}

	static boolean alreadyLight(Options options) {
		return options.renderDistance().get() <= 8 && !options.improvedTransparency().get()
				&& options.particles().get() != ParticleStatus.ALL;
	}

	void apply(Options o, boolean potato, int targetFps) {
		if (!hasUndo()) {
			JsonObject snapshot = new JsonObject();
			for (Slot slot : SLOTS) {
				JsonElement value = encode(slot.option().apply(o));
				if (value != null) {
					snapshot.add(slot.key(), value);
				}
			}
			JsonObject s = state();
			s.add(UNDO, snapshot);
			store(s);
		}
		int renderDistance = o.renderDistance().get();
		int simulation = o.simulationDistance().get();
		int biomeBlend = o.biomeBlendRadius().get();
		int mipmaps = o.mipmapLevels().get();
		int cloudRange = o.cloudRange().get();
		int weather = o.weatherRadius().get();
		int anisotropy = o.maxAnisotropyBit().get();
		int blur = o.menuBackgroundBlurriness().get();
		double entityDistance = o.entityDistanceScaling().get();
		boolean ambientOcclusion = o.ambientOcclusion().get();
		CloudStatus clouds = o.cloudStatus().get();
		ParticleStatus particles = o.particles().get();
		int frameLimit = o.framerateLimit().get();

		if (o.graphicsPreset().get() != GraphicsPreset.FAST) {
			o.graphicsPreset().set(GraphicsPreset.FAST);
		} else {
			o.applyGraphicsPreset(GraphicsPreset.FAST);
		}
		lower(o.renderDistance(), renderDistance, potato ? 6 : 8);
		lower(o.simulationDistance(), simulation, 8);
		lower(o.biomeBlendRadius(), biomeBlend, 1);
		lower(o.mipmapLevels(), mipmaps, Integer.MAX_VALUE);
		lower(o.cloudRange(), cloudRange, Integer.MAX_VALUE);
		lower(o.weatherRadius(), weather, Integer.MAX_VALUE);
		lower(o.maxAnisotropyBit(), anisotropy, Integer.MAX_VALUE);
		lower(o.menuBackgroundBlurriness(), blur, Integer.MAX_VALUE);
		o.entityDistanceScaling().set(Math.min(entityDistance, o.entityDistanceScaling().get()));
		o.ambientOcclusion().set(ambientOcclusion);
		o.cloudStatus().set(potato || clouds == CloudStatus.OFF ? CloudStatus.OFF : CloudStatus.FAST);
		o.particles().set(potato || particles == ParticleStatus.MINIMAL ? ParticleStatus.MINIMAL : ParticleStatus.DECREASED);
		o.entityShadows().set(false);
		int wanted = (Math.max(targetFps, 10) + 9) / 10 * 10;
		if (frameLimit < wanted) {
			o.framerateLimit().set(wanted);
		}
	}

	void undo(Options o) {
		JsonObject s = state();
		JsonElement saved = s.get(UNDO);
		if (saved == null || !saved.isJsonObject()) {
			return;
		}
		JsonObject snapshot = saved.getAsJsonObject();
		for (Slot slot : SLOTS) {
			JsonElement value = snapshot.get(slot.key());
			if (value != null) {
				try {
					restore(slot.option().apply(o), value);
				} catch (RuntimeException e) {
					LOGGER.warn("Could not restore {}: {}", slot.key(), e.toString());
				}
			}
		}
		s.remove(UNDO);
		store(s);
	}

	private static void lower(OptionInstance<Integer> option, int before, int cap) {
		option.set(Math.min(cap, Math.min(before, option.get())));
	}

	private static <T> JsonElement encode(OptionInstance<T> option) {
		return option.codec().encodeStart(JsonOps.INSTANCE, option.get()).result().orElse(null);
	}

	private static <T> void restore(OptionInstance<T> option, JsonElement saved) {
		option.codec().parse(JsonOps.INSTANCE, saved).result().ifPresent(option::set);
	}

	private JsonObject state() {
		if (value == null || value.isEmpty()) {
			return new JsonObject();
		}
		try {
			JsonElement e = JsonParser.parseString(value);
			return e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
		} catch (RuntimeException e) {
			return new JsonObject();
		}
	}

	private void store(JsonObject s) {
		String text = s.toString();
		if (text.length() <= MAX_LENGTH) {
			value = text;
			changed.run();
		}
	}

	@Override
	protected String validate(String candidate) {
		return candidate.length() > MAX_LENGTH ? value : candidate;
	}

	@Override
	public boolean isDefaultValue() {
		return true;
	}

	@Override
	public void reset() {
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(value);
	}

	@Override
	public void fromJson(JsonElement json) {
		if (json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isString() && json.getAsString().length() <= MAX_LENGTH) {
			value = json.getAsString();
		}
	}

	@Override
	public void readCompact(DataInput in) {
	}

	@Override
	public boolean trySet(String raw) {
		return false;
	}
}
