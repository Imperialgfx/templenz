package nz.temple.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import nz.temple.module.Module;
import nz.temple.module.ModuleManager;
import nz.temple.setting.FileSetting;
import nz.temple.setting.KeybindSetting;
import nz.temple.setting.NameHash;
import nz.temple.setting.Setting;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.zip.DataFormatException;
import java.util.function.LongSupplier;

public final class ConfigManager {
	public static final long SAVE_DELAY_MS = 500;
	public static final long SAVE_RETRY_MS = 5_000;
	public static final int CONFIG_VERSION = ConfigMigrations.latestVersion();

	public enum LoadResult { LOADED, MISSING, CORRUPT }

	public static final String CODE_PREFIX = ShareCode.PREFIX;
	private static final String LEGACY_PREFIX = "TEMPLE1-";
	private static final int CODE_VERSION = 4;
	private final Map<Integer, Module> byHash = new HashMap<>();

	public record ImportResult(boolean ok, int modules, String error) {
		static ImportResult failed(String error) {
			return new ImportResult(false, 0, error);
		}
	}

	private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
	private final Path dir;
	private final ModuleManager modules;
	private final LongSupplier clockMillis;
	private JsonObject extras = new JsonObject();
	private JsonObject keptRoot = new JsonObject();
	private JsonObject keptModules = new JsonObject();
	private final Map<String, JsonObject> keptEntries = new HashMap<>();
	private boolean dirty;
	private boolean quietDirty;
	private boolean applying;
	private long lastChange;
	private long retryAfter;
	private boolean saveFailing;
	private Consumer<Exception> saveFailureListener = e -> {
	};
	private java.util.function.Predicate<Module> heldOn = m -> false;

	public ConfigManager(Path dir, ModuleManager modules, LongSupplier clockMillis) {
		this.dir = dir;
		this.modules = modules;
		this.clockMillis = clockMillis;
		for (Module m : modules.all()) {
			m.addChangeListener(this::markDirty);
		}
		indexHashes();
	}

	public Path file() {
		return dir.resolve("config.json");
	}

	public void holdOn(java.util.function.Predicate<Module> heldOn) {
		this.heldOn = heldOn == null ? m -> false : heldOn;
	}

	public boolean isDirty() {
		return dirty || quietDirty;
	}

	public void markDirty() {
		if (applying) {
			return;
		}
		dirty = true;
		lastChange = clockMillis.getAsLong();
	}

	public void onSaveFailure(Consumer<Exception> listener) {
		saveFailureListener = listener;
	}

	public void tick() {
		long now = clockMillis.getAsLong();
		if (!dirty || now - lastChange < SAVE_DELAY_MS || now < retryAfter) {
			return;
		}
		try {
			save();
		} catch (RuntimeException e) {
			retryAfter = now + SAVE_RETRY_MS;
			if (!saveFailing) {
				saveFailing = true;
				saveFailureListener.accept(e);
			}
		}
	}

	public double getExtra(String key, double fallback) {
		JsonElement e = extras.get(key);
		return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() ? e.getAsDouble() : fallback;
	}

	public void putExtra(String key, double value) {
		extras.addProperty(key, value);
		markDirty();
	}

	public void putExtraQuiet(String key, double value) {
		extras.addProperty(key, value);
		quietDirty = true;
	}

	public void save() {
		JsonObject root = new JsonObject();
		root.addProperty("version", CONFIG_VERSION);
		JsonObject mods = new JsonObject();
		for (Module m : modules.all()) {
			JsonObject kept = keptEntries.get(m.name());
			JsonObject o = kept == null ? new JsonObject() : kept.deepCopy();
			o.addProperty("enabled", m.isEnabled() || heldOn.test(m));
			o.add("bind", m.keybind().toJson());
			o.add("disableOnKeyRelease", m.disableOnKeyRelease().toJson());
			o.add("visible", m.visible().toJson());
			JsonObject settings = objectOrEmpty(o.get("settings")).deepCopy();
			JsonObject current = new JsonObject();
			for (Setting<?> s : m.allSettings()) {
				current.add(s.key(), s.toJson());
			}
			for (Map.Entry<String, JsonElement> e : current.entrySet()) {
				settings.add(e.getKey(), e.getValue());
			}
			o.add("settings", settings);
			mods.add(m.name(), o);
		}
		for (Map.Entry<String, JsonElement> e : keptModules.entrySet()) {
			if (!mods.has(e.getKey())) {
				mods.add(e.getKey(), e.getValue().deepCopy());
			}
		}
		root.add("modules", mods);
		root.add("extras", extras);
		for (Map.Entry<String, JsonElement> e : keptRoot.entrySet()) {
			if (!root.has(e.getKey())) {
				root.add(e.getKey(), e.getValue().deepCopy());
			}
		}
		try {
			AtomicFiles.writeString(file(), gson.toJson(root));
			dirty = false;
			quietDirty = false;
			saveFailing = false;
		} catch (IOException e) {
			throw new UncheckedIOException("Could not save " + file(), e);
		}
	}

	public LoadResult load() {
		Path file = file();
		if (!Files.exists(file)) {
			return LoadResult.MISSING;
		}
		JsonObject root;
		try {
			root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException | JsonParseException | IllegalStateException e) {
			backUpBroken(file);
			return LoadResult.CORRUPT;
		}
		JsonObject mods = objectOrEmpty(root.get("modules")).deepCopy();
		ConfigMigrations.migrate(mods, readVersion(root));
		applying = true;
		try {
			Set<String> known = new HashSet<>();
			for (Module m : modules.all()) {
				known.add(m.name());
			}
			keptModules = new JsonObject();
			keptEntries.clear();
			for (Map.Entry<String, JsonElement> e : mods.entrySet()) {
				if (!known.contains(e.getKey())) {
					keptModules.add(e.getKey(), e.getValue());
				}
			}
			for (Module m : modules.all()) {
				JsonElement entry = mods.get(m.name());
				if (entry != null && entry.isJsonObject()) {
					JsonObject o = entry.getAsJsonObject();
					keptEntries.put(m.name(), o);
					apply(m, o);
				}
			}
			extras = objectOrEmpty(root.get("extras"));
			keptRoot = new JsonObject();
			for (Map.Entry<String, JsonElement> e : root.entrySet()) {
				if (!e.getKey().equals("version") && !e.getKey().equals("modules") && !e.getKey().equals("extras")) {
					keptRoot.add(e.getKey(), e.getValue());
				}
			}
		} finally {
			applying = false;
		}
		dirty = false;
		quietDirty = false;
		return LoadResult.LOADED;
	}

	static int readVersion(JsonObject root) {
		JsonElement v = root.get("version");
		if (v != null && v.isJsonPrimitive()) {
			JsonPrimitive p = v.getAsJsonPrimitive();
			try {
				if (p.isNumber() || p.isString()) {
					return Math.max(1, p.getAsInt());
				}
			} catch (NumberFormatException ignored) {
			}
		}
		return 1;
	}

	private static JsonObject objectOrEmpty(JsonElement e) {
		return e != null && e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
	}

	private void apply(Module m, JsonObject o) {
		if (o.has("bind")) {
			m.keybind().fromJson(o.get("bind"));
		}
		if (o.has("disableOnKeyRelease")) {
			m.disableOnKeyRelease().fromJson(o.get("disableOnKeyRelease"));
		}
		if (o.has("visible")) {
			m.visible().fromJson(o.get("visible"));
		}
		if (o.has("settings") && o.get("settings").isJsonObject()) {
			JsonObject settings = o.getAsJsonObject("settings");
			for (Setting<?> s : m.allSettings()) {
				JsonElement saved = ConfigMigrations.savedValue(settings, s);
				if (saved == null) {
					continue;
				}
				try {
					s.fromJson(saved);
				} catch (RuntimeException e) {
				}
				if (!settings.has(s.key())) {
					settings.remove(s.name());
				}
			}
		}
		JsonElement enabled = o.get("enabled");
		if (enabled != null && enabled.isJsonPrimitive() && enabled.getAsJsonPrimitive().isBoolean()) {
			m.setEnabled(enabled.getAsBoolean());
		}
	}

	public String exportCode() {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (DataOutputStream out = new DataOutputStream(bytes)) {
			out.writeByte(CODE_VERSION);
			Setting.writeVarInt(out, CONFIG_VERSION);
			for (Module m : modules.all()) {
				List<Setting<?>> changed = new ArrayList<>();
				for (Setting<?> s : m.allSettings()) {
					if (shareable(s) && !s.isDefaultValue()) {
						changed.add(s);
					}
				}
				boolean on = !m.isAlwaysOn() && m.isEnabled();
				if (!on && changed.isEmpty()) {
					continue;
				}
				int hash = NameHash.bits24(m.name());
				out.writeByte(hash >> 16);
				out.writeShort(hash);
				out.writeByte(on ? 1 : 0);
				Setting.writeVarInt(out, changed.size());
				for (Setting<?> s : changed) {
					out.writeShort(NameHash.bits16(s.key()));
					ByteArrayOutputStream value = new ByteArrayOutputStream();
					try (DataOutputStream v = new DataOutputStream(value)) {
						s.writeCompact(v);
					}
					Setting.writeVarInt(out, value.size());
					value.writeTo(out);
				}
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return ShareCode.encode(bytes.toByteArray());
	}

	public ImportResult importCode(String code) {
		if (code == null || code.isBlank()) {
			return ImportResult.failed("Nothing to import.");
		}
		Map<Module, Shared> shared;
		try {
			shared = code.contains(LEGACY_PREFIX) ? readLegacy(code) : readCode(code);
		} catch (IllegalArgumentException e) {
			return ImportResult.failed(e.getMessage());
		}
		for (Module m : modules.all()) {
			Shared entry = shared.get(m);
			for (Setting<?> s : m.allSettings()) {
				if (shareable(s)) {
					s.reset();
				}
			}
			if (entry != null) {
				entry.apply.forEach(Runnable::run);
			}
			if (!m.isAlwaysOn()) {
				boolean on = entry != null && entry.enabled;
				if (on || m.disableWarning() == null) {
					m.setEnabled(on);
				}
			}
		}
		markDirty();
		return new ImportResult(true, shared.size(), null);
	}

	public static boolean looksLikeCode(String text) {
		return text != null && (text.contains(LEGACY_PREFIX) || ShareCode.looksLike(text));
	}

	private static final class Shared {
		boolean enabled;
		final List<Runnable> apply = new ArrayList<>();
	}

	private Map<Module, Shared> readCode(String code) {
		if (!ShareCode.looksLike(code)) {
			throw new IllegalArgumentException("That isn't a Temple.nz config code.");
		}
		byte[] payload = ShareCode.decode(code);
		Map<Module, Shared> result = new LinkedHashMap<>();
		try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(payload))) {
			int version = in.readUnsignedByte();
			int names = switch (version) {
				case 2 -> 1;
				case 3 -> 2;
				case CODE_VERSION -> Setting.readVarInt(in);
				default -> -1;
			};
			if (names > CONFIG_VERSION || version > CODE_VERSION) {
				throw new IllegalArgumentException("That code is from a newer Temple.nz. Update to load it.");
			}
			if (names < 1) {
				throw new IOException("bad version");
			}
			Map<Integer, Module> moduleByHash = names == CONFIG_VERSION ? byHash : hashed(ConfigMigrations.moduleNamesAt(modules.all(), names));
			boolean positional = version < CODE_VERSION;
			while (in.available() > 0) {
				int hash = (in.readUnsignedByte() << 16) | in.readUnsignedShort();
				Module m = moduleByHash.get(hash);
				boolean on = in.readUnsignedByte() != 0;
				int count = Setting.readVarInt(in);
				Shared entry = new Shared();
				entry.enabled = on;
				Map<Integer, Setting<?>> settingByHash = m == null ? Map.of() : settingHashes(m, names);
				for (int i = 0; i < count; i++) {
					int settingHash = in.readUnsignedShort();
					int length = Setting.readVarInt(in);
					if (length < 0 || length > in.available()) {
						throw new IOException("bad length");
					}
					byte[] value = new byte[length];
					in.readFully(value);
					Setting<?> s = settingByHash.get(settingHash);
					if (s != null && shareable(s)) {
						Setting<?> target = s;
						entry.apply.add(() -> {
							try {
								DataInputStream bytes = new DataInputStream(new ByteArrayInputStream(value));
								if (positional) {
									target.readCompactPositional(bytes);
								} else {
									target.readCompact(bytes);
								}
							} catch (IOException ignored) {
							}
						});
					}
				}
				if (m != null) {
					result.put(m, entry);
				}
			}
		} catch (IOException e) {
			throw new IllegalArgumentException("The code is damaged or incomplete. Copy the whole thing again.");
		}
		return result;
	}

	private Map<Module, Shared> readLegacy(String code) {
		String trimmed = code.replaceAll("\\s+", "");
		trimmed = trimmed.substring(trimmed.indexOf(LEGACY_PREFIX) + LEGACY_PREFIX.length());
		JsonObject root;
		try {
			byte[] packed = Base64.getUrlDecoder().decode(trimmed);
			root = JsonParser.parseString(new String(ShareCode.inflate(packed), StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IllegalArgumentException | IllegalStateException | JsonParseException | DataFormatException e) {
			throw new IllegalArgumentException("The code is damaged or incomplete. Copy the whole thing again.");
		}
		if (!root.has("m") || !root.get("m").isJsonObject()) {
			throw new IllegalArgumentException("The code has no settings in it.");
		}
		JsonObject mods = root.getAsJsonObject("m");
		Map<Module, Shared> result = new LinkedHashMap<>();
		for (Map.Entry<String, Module> named : ConfigMigrations.moduleNamesAt(modules.all(), 1).entrySet()) {
			Module m = named.getValue();
			JsonElement element = mods.get(named.getKey());
			if (element == null || !element.isJsonObject()) {
				continue;
			}
			JsonObject o = element.getAsJsonObject();
			Shared entry = new Shared();
			entry.enabled = o.has("e") && o.get("e").isJsonPrimitive() && o.get("e").getAsBoolean();
			JsonObject settings = o.has("s") && o.get("s").isJsonObject() ? o.getAsJsonObject("s") : new JsonObject();
			for (Setting<?> s : m.allSettings()) {
				if (shareable(s) && settings.has(s.name())) {
					JsonElement value = settings.get(s.name());
					entry.apply.add(() -> s.fromJson(value));
				}
			}
			result.put(m, entry);
		}
		return result;
	}

	private static boolean shareable(Setting<?> s) {
		return !(s instanceof KeybindSetting) && !(s instanceof FileSetting);
	}

	private static Map<Integer, Module> hashed(Map<String, Module> byName) {
		Map<Integer, Module> out = new HashMap<>();
		for (Map.Entry<String, Module> e : byName.entrySet()) {
			out.put(NameHash.bits24(e.getKey()), e.getValue());
		}
		return out;
	}

	private static Map<Integer, Setting<?>> settingHashes(Module m, int names) {
		Map<Integer, Setting<?>> out = new HashMap<>();
		for (Map.Entry<String, Setting<?>> e : ConfigMigrations.settingKeysAt(m, names).entrySet()) {
			out.putIfAbsent(NameHash.bits16(e.getKey()), e.getValue());
		}
		return out;
	}

	private void indexHashes() {
		for (Module m : modules.all()) {
			Module clash = byHash.put(NameHash.bits24(m.name()), m);
			if (clash != null) {
				throw new IllegalStateException("Share-code hash clash: " + clash.name() + " / " + m.name());
			}
			String settings = settingHashClash(m);
			if (settings != null) {
				throw new IllegalStateException("Share-code hash clash in " + m.name() + ": " + settings);
			}
		}
	}

	public static String settingHashClash(Module m) {
		Map<Integer, String> seen = new HashMap<>();
		for (Setting<?> s : m.allSettings()) {
			String other = seen.put(NameHash.bits16(s.key()), s.key());
			if (other != null && !other.equalsIgnoreCase(s.key())) {
				return other + " / " + s.key();
			}
		}
		return null;
	}

	private void backUpBroken(Path file) {
		try {
			Files.move(file, dir.resolve("config.broken-" + clockMillis.getAsLong() + ".json"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException ignored) {
		}
	}
}
