package nz.temple.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import nz.temple.module.Module;
import nz.temple.setting.Setting;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class ConfigMigrations {
	public sealed interface Change permits ModuleRenamed, SettingRenamed, Rewrite {
	}

	public record ModuleRenamed(String from, String to) implements Change {
	}

	public record SettingRenamed(String module, String from, String to) implements Change {
	}

	public record Rewrite(String what, Consumer<JsonObject> apply) implements Change {
	}

	public record Step(int version, List<Change> changes) {
	}

	private static final List<Step> STEPS = List.of(
			new Step(2, List.of(
					new ModuleRenamed("Ambience", "Air Effects"),
					new ModuleRenamed("Animations", "Hand Tweaks"))),
			new Step(3, List.of(
					new ModuleRenamed("Legit Everywhere", "All Legit"),
					new Rewrite("Realistic Water, Wet Ground and Waving Foliage became sections of Realistic World",
							ConfigMigrations::gatherRealisticWorld))),
			new Step(4, List.of(
					new Rewrite("Protection and Hide Scoreboard became settings of Streamer Mode",
							ConfigMigrations::foldIntoStreamerMode))),
			new Step(5, List.of(
					new Rewrite("Hand Effects (development builds only) folded back into Hand Tweaks", ConfigMigrations::foldHandEffects))));

	private ConfigMigrations() {
	}

	public static int latestVersion() {
		return STEPS.get(STEPS.size() - 1).version();
	}

	public static List<Step> steps() {
		return STEPS;
	}

	public static void migrate(JsonObject modules, int fromVersion) {
		for (Step step : STEPS) {
			if (step.version() <= fromVersion) {
				continue;
			}
			for (Change change : step.changes()) {
				switch (change) {
					case ModuleRenamed r -> move(modules, r.from(), r.to());
					case SettingRenamed r -> {
						JsonElement module = modules.get(r.module());
						if (module != null && module.isJsonObject()) {
							JsonElement settings = module.getAsJsonObject().get("settings");
							if (settings != null && settings.isJsonObject()) {
								move(settings.getAsJsonObject(), r.from(), r.to());
							}
						}
					}
					case Rewrite r -> r.apply().accept(modules);
				}
			}
		}
	}

	private static void move(JsonObject in, String from, String to) {
		if (in.has(from) && !in.has(to)) {
			in.add(to, in.remove(from));
		}
	}

	public static Map<String, Module> moduleNamesAt(Collection<? extends Module> modules, int version) {
		Map<String, Module> names = new LinkedHashMap<>();
		for (Module m : modules) {
			names.put(m.name(), m);
		}
		for (int i = STEPS.size() - 1; i >= 0; i--) {
			Step step = STEPS.get(i);
			if (step.version() <= version) {
				break;
			}
			List<Change> changes = step.changes();
			for (int j = changes.size() - 1; j >= 0; j--) {
				if (changes.get(j) instanceof ModuleRenamed r) {
					Module renamed = names.remove(r.to());
					names.remove(r.from());
					if (renamed != null) {
						names.put(r.from(), renamed);
					}
				}
			}
		}
		return names;
	}

	public static Map<String, Setting<?>> settingKeysAt(Module module, int version) {
		Map<String, Setting<?>> keys = new LinkedHashMap<>();
		for (Setting<?> s : module.allSettings()) {
			keys.put(s.key(), s);
		}
		String name = module.name();
		for (int i = STEPS.size() - 1; i >= 0; i--) {
			Step step = STEPS.get(i);
			if (step.version() <= version) {
				break;
			}
			List<Change> changes = step.changes();
			for (int j = changes.size() - 1; j >= 0; j--) {
				switch (changes.get(j)) {
					case SettingRenamed r -> {
						if (r.module().equals(name)) {
							Setting<?> renamed = keys.remove(r.to());
							keys.remove(r.from());
							if (renamed != null) {
								keys.put(r.from(), renamed);
							}
						}
					}
					case ModuleRenamed r -> {
						if (r.to().equals(name)) {
							name = r.from();
						}
					}
					case Rewrite ignored -> {
					}
				}
			}
		}
		return keys;
	}

	public static JsonElement savedValue(JsonObject settings, Setting<?> setting) {
		if (settings == null) {
			return null;
		}
		JsonElement value = settings.get(setting.key());
		if (value == null && !setting.key().equals(setting.name())) {
			value = settings.get(setting.name());
		}
		return value;
	}

	private static void gatherRealisticWorld(JsonObject mods) {
		String[][] moved = {{"Realistic Water", "Water"}, {"Wet Ground", "Wet ground"}, {"Waving Foliage", "Foliage"}};
		if (mods.has("Realistic World")) {
			return;
		}
		JsonObject settings = new JsonObject();
		boolean any = false;
		boolean on = false;
		for (String[] pair : moved) {
			JsonElement e = mods.get(pair[0]);
			if (e == null || !e.isJsonObject()) {
				continue;
			}
			any = true;
			JsonObject old = e.getAsJsonObject();
			boolean was = old.has("enabled") && old.get("enabled").isJsonPrimitive() && old.get("enabled").getAsJsonPrimitive().isBoolean()
					&& old.get("enabled").getAsBoolean();
			on |= was;
			settings.addProperty(pair[1], was);
			if (old.has("settings") && old.get("settings").isJsonObject()) {
				for (Map.Entry<String, JsonElement> s : old.getAsJsonObject("settings").entrySet()) {
					settings.add(pair[1] + ": " + s.getKey(), s.getValue());
				}
			}
			mods.remove(pair[0]);
		}
		if (!any) {
			return;
		}
		settings.addProperty("Grass", false);
		settings.addProperty("Lighting", false);
		JsonObject world = new JsonObject();
		world.addProperty("enabled", on);
		world.add("settings", settings);
		mods.add("Realistic World", world);
	}

	private static void foldIntoStreamerMode(JsonObject mods) {
		JsonObject protection = asObject(mods.remove("Protection"));
		JsonObject sidebar = asObject(mods.remove("Hide Scoreboard"));
		if (protection == null && sidebar == null) {
			return;
		}
		JsonObject streamer = asObject(mods.get("Streamer Mode"));
		boolean streamerOn = isOn(streamer);
		boolean streamerInUse = streamerOn || hasBind(streamer);
		boolean keyOnly = !streamerInUse && !isOn(protection) && !isOn(sidebar);
		boolean carryProtection = isOn(protection) || keyOnly && hasBind(protection);
		boolean carrySidebar = isOn(sidebar) || keyOnly && hasBind(sidebar);

		JsonObject p = protection == null ? null : asObject(protection.get("settings"));
		String alias = text(p, "Shown name", "Player");
		boolean hideName = carryProtection && flag(p, "Hide username", true) && !alias.isBlank();
		boolean hideInventory = carryProtection && flag(p, "Hide inventory", true);
		boolean hideHotbar = carryProtection && flag(p, "Hide hotbar", true);
		boolean hideScoreboard = carrySidebar;
		boolean fromProtection = hideName || hideInventory || hideHotbar;
		if (!fromProtection && !hideScoreboard) {
			return;
		}

		if (streamer == null) {
			streamer = new JsonObject();
			mods.add("Streamer Mode", streamer);
		}
		JsonObject settings = asObject(streamer.get("settings"));
		if (settings == null) {
			settings = new JsonObject();
			streamer.add("settings", settings);
		}
		settings.addProperty("Hide inventory", hideInventory);
		settings.addProperty("Hide hotbar", hideHotbar);
		settings.addProperty("Hide scoreboard", hideScoreboard);
		if (hideName) {
			settings.addProperty("Hide my name", true);
			settings.addProperty("Shown name", alias);
		}
		if (streamerOn || isOn(protection) && fromProtection || isOn(sidebar) && hideScoreboard) {
			streamer.addProperty("enabled", true);
		}
		if (!hasBind(streamer)) {
			JsonObject from = fromProtection && hasBind(protection) ? protection
					: hideScoreboard && hasBind(sidebar) ? sidebar : null;
			if (from != null) {
				streamer.add("bind", from.get("bind").deepCopy());
				streamer.addProperty("disableOnKeyRelease", flag(from, "disableOnKeyRelease", false));
			}
		}
	}

	private static void foldHandEffects(JsonObject mods) {
		JsonObject effects = asObject(mods.remove("Hand Effects"));
		JsonObject moved = effects == null ? null : asObject(effects.get("settings"));
		if (moved == null) {
			return;
		}
		JsonObject tweaks = asObject(mods.get("Hand Tweaks"));
		if (tweaks == null) {
			tweaks = new JsonObject();
			mods.add("Hand Tweaks", tweaks);
		}
		JsonObject settings = asObject(tweaks.get("settings"));
		if (settings == null) {
			settings = new JsonObject();
			tweaks.add("settings", settings);
		}
		for (String key : new String[] {"Afterimages", "Afterimage colour", "Trail length", "Frame gap", "Wisp", "Wisp colour"}) {
			JsonElement value = moved.get(key);
			if (value != null && !settings.has(key)) {
				settings.add(key, value);
			}
		}
		if (isOn(effects) && (flag(moved, "Afterimages", false) || flag(moved, "Wisp", false))) {
			tweaks.addProperty("enabled", true);
		}
	}

	private static JsonObject asObject(JsonElement e) {
		return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
	}

	private static boolean isOn(JsonObject module) {
		return module != null && flag(module, "enabled", false);
	}

	private static boolean flag(JsonObject in, String key, boolean fallback) {
		JsonElement e = in == null ? null : in.get(key);
		return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() ? e.getAsBoolean() : fallback;
	}

	private static String text(JsonObject in, String key, String fallback) {
		JsonElement e = in == null ? null : in.get(key);
		return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? e.getAsString() : fallback;
	}

	private static boolean hasBind(JsonObject module) {
		JsonElement e = module == null ? null : module.get("bind");
		return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() && e.getAsInt() >= 0;
	}
}
