package nz.temple.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import nz.temple.event.EventBus;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.module.ModuleManager;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.ModeSetting;
import nz.temple.setting.NameHash;
import nz.temple.setting.NumberSetting;
import nz.temple.setting.Setting;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class ConfigManagerTest {
	static final class Aura extends Module {
		final NumberSetting range = add(new NumberSetting("Range", 4.5, 3, 6, 0.1, " m"));
		final ModeSetting targets = add(new ModeSetting("Targets", List.of("Players", "Mobs"), "Players"));

		Aura() {
			super("Kill Aura", Category.COMBAT, "");
		}
	}

	static final class TriggerBot extends Module {
		final NumberSetting delay = add(new NumberSetting("Delay", 100, 0, 500, 10, " ms"));
		final ModeSetting targets = add(new ModeSetting("Targets", List.of("Players", "Mobs"), "Players"));
		final BoolSetting legit = add(new BoolSetting("Legit", true));

		TriggerBot() {
			super("Trigger Bot", Category.COMBAT, "");
		}
	}


	private record Setup(ModuleManager modules, Aura aura, TriggerBot bot,
			ConfigManager config, AtomicLong clock) {
		TriggerBot implementation() {
			return bot;
		}
	}

	private static Setup setup(Path dir) {
		ModuleManager modules = new ModuleManager(new EventBus());
		Aura aura = modules.register(new Aura());
		TriggerBot bot = modules.register(new TriggerBot());
		AtomicLong clock = new AtomicLong(1_000);
		return new Setup(modules, aura, bot, new ConfigManager(dir, modules, clock::get), clock);
	}

	@Test
	void roundTripsModulesSettingsBindsAndExtras(@TempDir Path dir) {
		Setup a = setup(dir);
		a.aura.setEnabled(true);
		a.aura.range.set(5.2);
		a.aura.targets.set("Mobs");
		a.aura.keybind().set(82);
		a.aura.disableOnKeyRelease().set(true);
		a.aura.visible().set(false);
		a.config.putExtra("menu.x", 120);
		a.config.save();

		Setup b = setup(dir);
		assertEquals(ConfigManager.LoadResult.LOADED, b.config.load());
		assertTrue(b.aura.isEnabled());
		assertEquals(5.2, b.aura.range.get(), 1e-9);
		assertEquals("Mobs", b.aura.targets.get());
		assertEquals(82, b.aura.keybind().get());
		assertTrue(b.aura.disableOnKeyRelease().get());
		assertFalse(b.aura.visible().get());
		assertEquals(120, b.config.getExtra("menu.x", 0));
	}

	@Test
	void savesOnlyAfterDebounceDelay(@TempDir Path dir) {
		Setup s = setup(dir);
		s.aura.range.set(5.0);
		s.clock.addAndGet(499);
		s.config.tick();
		assertFalse(Files.exists(s.config.file()));
		s.clock.addAndGet(1);
		s.config.tick();
		assertTrue(Files.exists(s.config.file()));
	}

	@Test
	void aQuietExtraDoesNotScheduleASaveButRidesAlongWithTheNextOne(@TempDir Path dir) throws Exception {
		Setup s = setup(dir);
		s.config.putExtraQuiet("suggestions.usedSeconds", 60);
		assertTrue(s.config.isDirty(), "unsaved, so the exit save still writes it");
		s.clock.addAndGet(ConfigManager.SAVE_DELAY_MS * 10);
		s.config.tick();
		assertFalse(Files.exists(s.config.file()), "a quiet extra alone never makes the tick save");

		s.aura.range.set(5.0);
		s.clock.addAndGet(ConfigManager.SAVE_DELAY_MS);
		s.config.tick();
		assertTrue(Files.exists(s.config.file()));
		assertFalse(s.config.isDirty());
		Setup b = setup(dir);
		b.config.load();
		assertEquals(60, b.config.getExtra("suggestions.usedSeconds", 0));
	}

	@Test
	void aQuietExtraIsWrittenByAnExplicitSave(@TempDir Path dir) {
		Setup s = setup(dir);
		s.config.putExtraQuiet("suggestions.usedSeconds", 30);
		if (s.config.isDirty()) {
			s.config.save();
		}
		assertFalse(s.config.isDirty());
		Setup b = setup(dir);
		b.config.load();
		assertEquals(30, b.config.getExtra("suggestions.usedSeconds", 0));
		assertFalse(b.config.isDirty(), "loading clears a quiet change too");
	}

	@Test
	void loadingDoesNotScheduleASave(@TempDir Path dir) {
		Setup a = setup(dir);
		a.aura.range.set(5.0);
		a.config.save();
		Setup b = setup(dir);
		b.config.load();
		assertFalse(b.config.isDirty());
	}

	@Test
	void corruptFileIsBackedUpAndDefaultsKept(@TempDir Path dir) throws Exception {
		Setup s = setup(dir);
		Files.createDirectories(dir);
		Files.writeString(s.config.file(), "{ this is not json");
		assertEquals(ConfigManager.LoadResult.CORRUPT, s.config.load());
		assertEquals(4.5, s.aura.range.get());
		assertFalse(Files.exists(s.config.file()));
		try (var files = Files.list(dir)) {
			assertTrue(files.anyMatch(p -> p.getFileName().toString().startsWith("config.broken-")));
		}
	}

	@Test
	void unknownEntriesLeaveKnownOnesAloneAndOutOfRangeIsClamped(@TempDir Path dir) throws Exception {
		Setup s = setup(dir);
		Files.createDirectories(dir);
		Files.writeString(s.config.file(), """
				{"version":1,"modules":{
				  "Kill Aura":{"enabled":false,"bind":-1,"visible":true,"settings":{"Range":99,"Nope":1}},
				  "Ghost Module":{"enabled":true}
				},"extras":{}}
				""");
		assertEquals(ConfigManager.LoadResult.LOADED, s.config.load());
		assertEquals(6.0, s.aura.range.get());
	}

	static final class World extends Module {
		final nz.temple.setting.BoolSetting water = add(new nz.temple.setting.BoolSetting("Water", true));
		final NumberSetting waves = keyed(new NumberSetting("Waves", 60, 0, 100, 5, "%"), "Water: Waves");
		final nz.temple.setting.BoolSetting wet = add(new nz.temple.setting.BoolSetting("Wet ground", false));
		final NumberSetting shine = keyed(new NumberSetting("Shine", 70, 0, 100, 5, "%"), "Wet ground: Shine");
		final nz.temple.setting.BoolSetting foliage = add(new nz.temple.setting.BoolSetting("Foliage", true));
		final nz.temple.setting.BoolSetting grass = add(new nz.temple.setting.BoolSetting("Grass", true));
		final nz.temple.setting.BoolSetting lighting = add(new nz.temple.setting.BoolSetting("Lighting", true));

		World() {
			super("Realistic World", Category.COSMETICS, "");
		}

		private NumberSetting keyed(NumberSetting s, String key) {
			s.keyAs(key);
			return add(s);
		}
	}

	@Test
	void theThreeWorldModulesCarryOverIntoRealisticWorld(@TempDir Path dir) throws Exception {
		Files.writeString(dir.resolve("config.json"), """
				{"version":2,"modules":{
				"Realistic Water":{"enabled":false,"settings":{"Waves":35}},
				"Wet Ground":{"enabled":true,"settings":{"Shine":90}}}}""");
		ModuleManager modules = new ModuleManager(new EventBus());
		World world = modules.register(new World());
		assertEquals(ConfigManager.LoadResult.LOADED, new ConfigManager(dir, modules, () -> 0L).load());
		assertTrue(world.isEnabled());
		assertFalse(world.water.get());
		assertEquals(35, world.waves.get(), 1e-9);
		assertTrue(world.wet.get());
		assertEquals(90, world.shine.get(), 1e-9);
		assertTrue(world.foliage.get());
		assertFalse(world.grass.get());
		assertFalse(world.lighting.get());
	}

	static final class Streamer extends Module {
		final ModeSetting coords = add(new ModeSetting("Coordinates", List.of("Hidden", "Fake offset", "Shown"), "Hidden"));
		final BoolSetting f3 = add(new BoolSetting("Hide F3 position", true));
		final BoolSetting alerts = add(new BoolSetting("Hide in alerts", true));
		final BoolSetting chat = add(new BoolSetting("Block coords in chat", true));
		final BoolSetting server = add(new BoolSetting("Hide server address", true));
		final BoolSetting name = add(new BoolSetting("Hide my name", false));
		final nz.temple.setting.TextSetting alias = add(new nz.temple.setting.TextSetting("Shown name", "Player", 16, "Player"));
		final BoolSetting inventory = add(new BoolSetting("Hide inventory", false));
		final BoolSetting hotbar = add(new BoolSetting("Hide hotbar", false));
		final BoolSetting scoreboard = add(new BoolSetting("Hide scoreboard", false));

		Streamer() {
			super("Streamer Mode", Category.CLIENT, "");
		}
	}

	private static Streamer loadStreamer(Path dir, String file) throws Exception {
		Files.writeString(dir.resolve("config.json"), file);
		ModuleManager modules = new ModuleManager(new EventBus());
		Streamer streamer = modules.register(new Streamer());
		ConfigManager config = new ConfigManager(dir, modules, () -> 0L);
		assertEquals(ConfigManager.LoadResult.LOADED, config.load());
		config.save();
		JsonObject saved = readFile(config).getAsJsonObject("modules");
		assertFalse(saved.has("Protection"), "Protection is gone from the file");
		assertFalse(saved.has("Hide Scoreboard"), "Hide Scoreboard is gone from the file");
		return streamer;
	}

	@Test
	void handEffectsFoldsBackIntoHandTweaks() {
		JsonObject mods = JsonParser.parseString("""
				{"Hand Tweaks":{"enabled":false,"settings":{"Swing":"Stab"}},
				"Hand Effects":{"enabled":true,"settings":{"Afterimages":true,"Trail length":0.6,"Wisp":false,"Slash":true}}}""")
				.getAsJsonObject();
		ConfigMigrations.migrate(mods, 4);
		assertFalse(mods.has("Hand Effects"));
		JsonObject tweaks = mods.getAsJsonObject("Hand Tweaks");
		assertTrue(tweaks.get("enabled").getAsBoolean(), "the afterimages were showing");
		JsonObject settings = tweaks.getAsJsonObject("settings");
		assertEquals("Stab", settings.get("Swing").getAsString());
		assertTrue(settings.get("Afterimages").getAsBoolean());
		assertEquals(0.6, settings.get("Trail length").getAsDouble());
		assertFalse(settings.has("Slash"), "removed effects are not carried over");
	}

	@Test
	void releaseConfigsWithoutHandEffectsAreLeftAlone() {
		JsonObject mods = JsonParser.parseString("""
				{"Hand Tweaks":{"enabled":true,"settings":{"Afterimages":true}}}""").getAsJsonObject();
		JsonObject before = mods.deepCopy();
		ConfigMigrations.migrate(mods, 4);
		assertEquals(before, mods);
	}

	@Test
	void protectionAndHideScoreboardTurnStreamerModeOnWithItsLocationHidingToo(@TempDir Path dir) throws Exception {
		Streamer s = loadStreamer(dir, """
				{"version":3,"modules":{
				"Protection":{"enabled":true,"settings":{"Hide username":true,"Shown name":"Ghost","Hide inventory":true,"Hide hotbar":false}},
				"Hide Scoreboard":{"enabled":true,"bind":75},
				"Streamer Mode":{"enabled":false,"bind":-1,"settings":{"Coordinates":"Fake offset","Hide my name":true,"Shown name":"Bob","Hide in alerts":false}}}}""");
		assertTrue(s.isEnabled());
		assertTrue(s.coords.is("Fake offset"));
		assertTrue(s.f3.get());
		assertFalse(s.alerts.get(), "left as the player set it");
		assertTrue(s.chat.get());
		assertTrue(s.server.get());
		assertTrue(s.name.get());
		assertEquals("Ghost", s.alias.get());
		assertTrue(s.inventory.get());
		assertFalse(s.hotbar.get());
		assertTrue(s.scoreboard.get());
		assertEquals(75, s.keybind().get(), "Streamer Mode had no key, so Hide Scoreboard's moves across");
	}

	@Test
	void streamerModeThatWasOnKeepsItsOwnSettingsAndKey(@TempDir Path dir) throws Exception {
		Streamer s = loadStreamer(dir, """
				{"version":3,"modules":{
				"Protection":{"enabled":true,"bind":80},
				"Streamer Mode":{"enabled":true,"bind":70,"settings":{"Coordinates":"Fake offset","Block coords in chat":false,"Hide my name":true,"Shown name":"Bob"}}}}""");
		assertTrue(s.isEnabled());
		assertTrue(s.coords.is("Fake offset"));
		assertFalse(s.chat.get());
		assertTrue(s.f3.get());
		assertTrue(s.inventory.get());
		assertTrue(s.hotbar.get());
		assertFalse(s.scoreboard.get());
		assertTrue(s.name.get());
		assertEquals("Player", s.alias.get());
		assertEquals(70, s.keybind().get());
	}

	@Test
	void modulesThatWereOffAndUnboundCarryNothingOver(@TempDir Path dir) throws Exception {
		Streamer s = loadStreamer(dir, """
				{"version":3,"modules":{
				"Protection":{"enabled":false,"bind":-1,"settings":{"Hide inventory":true,"Hide hotbar":true}},
				"Hide Scoreboard":{"enabled":false}}}""");
		assertFalse(s.isEnabled());
		assertTrue(s.coords.is("Hidden"), "Streamer Mode's own defaults are left alone");
		assertTrue(s.chat.get());
		assertFalse(s.inventory.get());
		assertFalse(s.hotbar.get());
		assertFalse(s.scoreboard.get());
		assertFalse(s.name.get());
		assertEquals(-1, s.keybind().get());
	}

	@Test
	void anOffProtectionOnAKeyStillDoesWhatItDidWhenTheKeyIsPressed(@TempDir Path dir) throws Exception {
		Streamer s = loadStreamer(dir, """
				{"version":3,"modules":{
				"Protection":{"enabled":false,"bind":80,"settings":{"Hide hotbar":false}}}}""");
		assertFalse(s.isEnabled(), "off until the key is pressed, as Protection was");
		assertEquals(80, s.keybind().get());
		assertTrue(s.coords.is("Hidden"));
		assertTrue(s.chat.get());
		assertTrue(s.name.get());
		assertTrue(s.inventory.get());
		assertFalse(s.hotbar.get());
	}

	@Test
	void aMovedKeyIsHeldOrToggledAsItWasOnItsModule(@TempDir Path dir) throws Exception {
		Streamer held = loadStreamer(dir, """
				{"version":3,"modules":{
				"Protection":{"enabled":false,"bind":80,"disableOnKeyRelease":true}}}""");
		assertEquals(80, held.keybind().get());
		assertTrue(held.disableOnKeyRelease().get(), "hold to hide stays hold to hide");

		Streamer toggled = loadStreamer(dir, """
				{"version":3,"modules":{
				"Protection":{"enabled":false,"bind":80},
				"Streamer Mode":{"enabled":false,"bind":-1,"disableOnKeyRelease":true}}}""");
		assertEquals(80, toggled.keybind().get());
		assertFalse(toggled.disableOnKeyRelease().get());
	}

	@Test
	void anOffModuleOnAKeyIsNotStartedByTheOtherOneBeingOn(@TempDir Path dir) throws Exception {
		Streamer s = loadStreamer(dir, """
				{"version":3,"modules":{
				"Protection":{"enabled":true,"settings":{"Hide username":false,"Hide hotbar":false}},
				"Hide Scoreboard":{"enabled":false,"bind":75}}}""");
		assertTrue(s.isEnabled());
		assertTrue(s.inventory.get());
		assertFalse(s.scoreboard.get(), "the scoreboard was showing, so it still shows");
		assertEquals(-1, s.keybind().get(), "Hide Scoreboard's key would now toggle more than the scoreboard");
	}

	@Test
	void streamerModeOffButOnAKeyKeepsItsLocationSettings(@TempDir Path dir) throws Exception {
		Streamer s = loadStreamer(dir, """
				{"version":3,"modules":{
				"Protection":{"enabled":true,"bind":80,"settings":{"Hide username":false}},
				"Streamer Mode":{"enabled":false,"bind":70}}}""");
		assertTrue(s.isEnabled());
		assertTrue(s.coords.is("Hidden"));
		assertTrue(s.chat.get());
		assertTrue(s.inventory.get());
		assertTrue(s.hotbar.get());
		assertEquals(70, s.keybind().get());
	}

	@Test
	void aBlankProtectionNameHidesNothing(@TempDir Path dir) throws Exception {
		Streamer s = loadStreamer(dir, """
				{"version":3,"modules":{
				"Protection":{"enabled":true,"settings":{"Shown name":"  ","Hide inventory":false,"Hide hotbar":false}}}}""");
		assertFalse(s.isEnabled(), "a blank name hid nothing before, so Streamer Mode is not switched on for it");
		assertFalse(s.name.get());
	}

	@Test
	void missingFileReportsMissing(@TempDir Path dir) {
		assertEquals(ConfigManager.LoadResult.MISSING, setup(dir).config.load());
	}

	@Test
	void shareCodeCarriesOnlyChangesAndReplacesTheReceiversSetup(@TempDir Path dir, @TempDir Path other) {
		Setup sender = setup(dir);
		sender.aura.setEnabled(true);
		sender.aura.range.set(5.2);
		sender.aura.keybind().set(82);
		sender.aura.disableOnKeyRelease().set(true);
		String code = sender.config.exportCode();
		assertTrue(code.startsWith(ConfigManager.CODE_PREFIX));

		Setup receiver = setup(other);
		receiver.aura.targets.set("Mobs");
		receiver.aura.keybind().set(70);
		ConfigManager.ImportResult result = receiver.config.importCode("  " + code + "\n");
		assertTrue(result.ok(), result.error());
		assertTrue(receiver.aura.isEnabled());
		assertEquals(5.2, receiver.aura.range.get(), 1e-9);
		assertEquals("Players", receiver.aura.targets.get(), "settings the sender left default are reset");
		assertEquals(70, receiver.aura.keybind().get(), "keybinds are never shared");
		assertFalse(receiver.aura.disableOnKeyRelease().get(), "keybind behavior is never shared");
		assertTrue(receiver.config.isDirty());
	}

	@Test
	void rejectsForeignOrDamagedCodes(@TempDir Path dir) {
		Setup s = setup(dir);
		s.aura.range.set(5.5);
		assertFalse(s.config.importCode("hello").ok());
		String code = s.config.exportCode();
		assertFalse(s.config.importCode(code.substring(0, code.length() / 2)).ok());
		assertEquals(5.5, s.aura.range.get(), 1e-9, "a failed import changes nothing");
	}

	@Test
	void codesAreShortAndUseOnlyLettersAndDigits(@TempDir Path dir) {
		Setup s = setup(dir);
		s.aura.setEnabled(true);
		s.aura.range.set(5.2);
		s.aura.targets.set("Mobs");
		String code = s.config.exportCode();
		assertTrue(code.matches("[A-Za-z0-9]+"), code);
		assertTrue(code.length() < 40, "too long: " + code.length() + " " + code);
	}

	@Test
	void codesSurviveChatMangling(@TempDir Path dir, @TempDir Path other) {
		Setup sender = setup(dir);
		sender.aura.setEnabled(true);
		sender.aura.range.set(3.7);
		String code = sender.config.exportCode();
		String mangled = "```\n" + code.substring(0, 9) + "​\n " + code.substring(9) + " \n```";

		Setup receiver = setup(other);
		ConfigManager.ImportResult result = receiver.config.importCode(mangled);
		assertTrue(result.ok(), result.error());
		assertTrue(receiver.aura.isEnabled());
		assertEquals(3.7, receiver.aura.range.get(), 1e-9);
	}

	@Test
	void aSingleChangedCharacterIsCaught(@TempDir Path dir) {
		Setup s = setup(dir);
		s.aura.range.set(5.5);
		String code = s.config.exportCode();
		int i = code.length() - 3;
		char swapped = code.charAt(i) == 'a' ? 'b' : 'a';
		ConfigManager.ImportResult result = s.config.importCode(code.substring(0, i) + swapped + code.substring(i + 1));
		assertFalse(result.ok());
		assertEquals(5.5, s.aura.range.get(), 1e-9);
	}

	@Test
	void olderCodesStillLoad(@TempDir Path dir) {
		Setup s = setup(dir);
		String legacy = legacyCode("{\"v\":1,\"m\":{\"Kill Aura\":{\"e\":true,\"s\":{\"Range\":5.2}}}}");
		ConfigManager.ImportResult result = s.config.importCode(legacy);
		assertTrue(result.ok(), result.error());
		assertTrue(s.aura.isEnabled());
		assertEquals(5.2, s.aura.range.get(), 1e-9);
	}

	@Test
	void importIntoAnUnloadedPayloadModuleThenLoadAppliesTheImportedValues(@TempDir Path dir, @TempDir Path other) throws Exception {
		Setup sender = setup(dir);
		sender.bot.setting("Delay").trySet("250");
		sender.bot.setEnabled(true);
		String code = sender.config.exportCode();

		Files.createDirectories(other);
		Files.writeString(other.resolve("config.json"), """
				{"version":2,"modules":{
				  "Trigger Bot":{"enabled":false,"settings":{"Delay":400,"Targets":"Mobs","Legit":false}}
				},"extras":{}}
				""");
		Setup receiver = setup(other);
		assertEquals(ConfigManager.LoadResult.LOADED, receiver.config.load());
		assertEquals(400, ((NumberSetting) receiver.bot.setting("Delay")).get(), 1e-9);

		ConfigManager.ImportResult result = receiver.config.importCode(code);
		assertTrue(result.ok(), result.error());
		assertTrue(receiver.bot.isEnabled());
		TriggerBot implementation = receiver.implementation();
		assertNotNull(implementation);
		assertEquals(250, implementation.delay.get(), 1e-9);
		assertEquals("Players", implementation.targets.get(), "settings the sender left default are reset");
		assertTrue(implementation.legit.get(), "settings the sender left default are reset");
		receiver.config.save();
		Setup again = setup(other);
		again.config.load();
		assertEquals(250, ((NumberSetting) again.bot.setting("Delay")).get(), 1e-9);
		assertEquals("Players", ((ModeSetting) again.bot.setting("Targets")).get());
	}

	private static String legacyCode(String json) {
		java.util.zip.Deflater d = new java.util.zip.Deflater(java.util.zip.Deflater.BEST_COMPRESSION, true);
		d.setInput(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
		d.finish();
		byte[] buf = new byte[1024];
		int n = d.deflate(buf);
		d.end();
		return "TEMPLE1-" + java.util.Base64.getUrlEncoder().withoutPadding()
				.encodeToString(java.util.Arrays.copyOf(buf, n));
	}

	static final class Named extends Module {
		final BoolSetting option = add(new BoolSetting("Option", false));

		Named(String name) {
			super(name, Category.CLIENT, "");
		}
	}

	static final class AuraFlipped extends Module {
		final NumberSetting range = add(new NumberSetting("Range", 4, 0, 10, 0.5, " m"));
		final ModeSetting targets = add(new ModeSetting("Targets", List.of("Animals", "Mobs", "Players"), "Players"));

		AuraFlipped() {
			super("Kill Aura", Category.COMBAT, "");
		}
	}

	private record Renamed(ModuleManager modules, Named airEffects, Named handTweaks, Named ambience, Named allLegit, ConfigManager config) {
		static Renamed in(Path dir) {
			ModuleManager modules = new ModuleManager(new EventBus());
			Named air = modules.register(new Named("Air Effects"));
			Named hand = modules.register(new Named("Hand Tweaks"));
			Named ambience = modules.register(new Named("Ambience"));
			Named legit = modules.register(new Named("All Legit"));
			return new Renamed(modules, air, hand, ambience, legit, new ConfigManager(dir, modules, () -> 0L));
		}
	}

	private static JsonObject readFile(ConfigManager config) throws Exception {
		return JsonParser.parseString(Files.readString(config.file())).getAsJsonObject();
	}

	@Test
	void savedFilesCarryTheCurrentVersion(@TempDir Path dir) throws Exception {
		Setup s = setup(dir);
		s.config.save();
		assertEquals(5, ConfigManager.CONFIG_VERSION);
		assertEquals(ConfigManager.CONFIG_VERSION, readFile(s.config).get("version").getAsInt());
	}

	@Test
	void aVersionOneFileIsLiftedThroughEveryRename(@TempDir Path dir) throws Exception {
		Files.writeString(dir.resolve("config.json"), """
				{"modules":{
				"Ambience":{"enabled":true,"settings":{"Option":true}},
				"Animations":{"enabled":true},
				"Legit Everywhere":{"enabled":true}}}""");
		Renamed r = Renamed.in(dir);
		assertEquals(ConfigManager.LoadResult.LOADED, r.config.load());
		assertTrue(r.airEffects.isEnabled());
		assertTrue(r.airEffects.option.get());
		assertTrue(r.handTweaks.isEnabled());
		assertFalse(r.ambience.isEnabled(), "the old Ambience entry belongs to Air Effects, not to today's Ambience");
		assertTrue(r.allLegit.isEnabled());

		r.config.save();
		JsonObject mods = readFile(r.config).getAsJsonObject("modules");
		assertEquals(ConfigManager.CONFIG_VERSION, readFile(r.config).get("version").getAsInt());
		assertTrue(mods.getAsJsonObject("Air Effects").get("enabled").getAsBoolean());
		assertFalse(mods.has("Animations"), "a moved entry is not kept under its old name");
		assertFalse(mods.has("Legit Everywhere"));
	}

	@Test
	void aVersionTwoFileGetsOnlyTheStepsAfterIt(@TempDir Path dir) throws Exception {
		Files.writeString(dir.resolve("config.json"), """
				{"version":2,"modules":{
				"Ambience":{"enabled":true},
				"Legit Everywhere":{"enabled":true,"settings":{"Option":true}}}}""");
		Renamed r = Renamed.in(dir);
		assertEquals(ConfigManager.LoadResult.LOADED, r.config.load());
		assertTrue(r.ambience.isEnabled(), "by version 2 Ambience meant the module of that name");
		assertFalse(r.airEffects.isEnabled());
		assertTrue(r.allLegit.isEnabled());
		assertTrue(r.allLegit.option.get());
	}

	@Test
	void aCurrentFileIsNotMigratedAndKeepsWhatItHas(@TempDir Path dir) throws Exception {
		Files.writeString(dir.resolve("config.json"), """
				{"version":3,"modules":{
				"Legit Everywhere":{"enabled":true},
				"All Legit":{"enabled":false}}}""");
		Renamed r = Renamed.in(dir);
		assertEquals(ConfigManager.LoadResult.LOADED, r.config.load());
		assertFalse(r.allLegit.isEnabled(), "a version 3 file already had the rename applied: the old entry is somebody else's");
		r.config.save();
		assertTrue(readFile(r.config).getAsJsonObject("modules").has("Legit Everywhere"), "unknown to this build, so kept");
	}

	@Test
	void renamesAreWrittenDownOnceAndReadInBothDirections() {
		ModuleManager modules = new ModuleManager(new EventBus());
		Named air = modules.register(new Named("Air Effects"));
		Named ambience = modules.register(new Named("Ambience"));
		Named legit = modules.register(new Named("All Legit"));
		Map<String, Module> atOne = ConfigMigrations.moduleNamesAt(modules.all(), 1);
		assertSame(air, atOne.get("Ambience"));
		assertSame(legit, atOne.get("Legit Everywhere"));
		assertFalse(atOne.containsValue(ambience), "today's Ambience had no name in version 1");
		Map<String, Module> atTwo = ConfigMigrations.moduleNamesAt(modules.all(), 2);
		assertSame(ambience, atTwo.get("Ambience"));
		assertSame(legit, atTwo.get("Legit Everywhere"));
		Map<String, Module> now = ConfigMigrations.moduleNamesAt(modules.all(), ConfigManager.CONFIG_VERSION);
		assertEquals(Map.of("Air Effects", air, "Ambience", ambience, "All Legit", legit), now);
		assertEquals(ConfigManager.CONFIG_VERSION, ConfigMigrations.steps().get(ConfigMigrations.steps().size() - 1).version());
	}

	@Test
	void unknownEntriesSurviveALoadAndSave(@TempDir Path dir) throws Exception {
		Files.writeString(dir.resolve("config.json"), """
				{"version":3,"profiles":{"active":"pvp"},"modules":{
				"Kill Aura":{"enabled":true,"pinned":true,"settings":{"Range":5.2,"Nope":1,"Later":{"a":[1,2]}}},
				"Ghost Module":{"enabled":true,"settings":{"Thing":3}}},
				"extras":{"menu.x":5}}""");
		Setup s = setup(dir);
		assertEquals(ConfigManager.LoadResult.LOADED, s.config.load());
		assertEquals(5.2, s.aura.range.get(), 1e-9);
		s.aura.range.set(4.0);
		s.config.save();

		JsonObject root = readFile(s.config);
		JsonObject aura = root.getAsJsonObject("modules").getAsJsonObject("Kill Aura");
		assertEquals(4.0, aura.getAsJsonObject("settings").get("Range").getAsDouble(), 1e-9);
		assertEquals(1, aura.getAsJsonObject("settings").get("Nope").getAsInt(), "a setting this build lacks is kept");
		assertEquals("{\"a\":[1,2]}", aura.getAsJsonObject("settings").get("Later").toString());
		assertTrue(aura.get("pinned").getAsBoolean(), "a field of the module entry this build lacks is kept");
		assertEquals(3, root.getAsJsonObject("modules").getAsJsonObject("Ghost Module").getAsJsonObject("settings").get("Thing").getAsInt());
		assertEquals("pvp", root.getAsJsonObject("profiles").get("active").getAsString(), "a top-level key this build lacks is kept");
		assertEquals(5, root.getAsJsonObject("extras").get("menu.x").getAsInt());

		Setup again = setup(dir);
		assertEquals(ConfigManager.LoadResult.LOADED, again.config.load());
		assertEquals(4.0, again.aura.range.get(), 1e-9);
		again.config.save();
		assertTrue(readFile(again.config).getAsJsonObject("modules").has("Ghost Module"));
	}

	@Test
	void aSettingSavedUnderItsOldNameMovesToItsKey(@TempDir Path dir) throws Exception {
		Files.writeString(dir.resolve("config.json"), """
				{"version":3,"modules":{"Realistic World":{"enabled":true,"settings":{"Waves":35}}}}""");
		ModuleManager modules = new ModuleManager(new EventBus());
		World world = modules.register(new World());
		ConfigManager config = new ConfigManager(dir, modules, () -> 0L);
		assertEquals(ConfigManager.LoadResult.LOADED, config.load());
		assertEquals(35, world.waves.get(), 1e-9);
		config.save();
		JsonObject settings = readFile(config).getAsJsonObject("modules").getAsJsonObject("Realistic World").getAsJsonObject("settings");
		assertEquals(35, settings.get("Water: Waves").getAsDouble(), 1e-9);
		assertFalse(settings.has("Waves"), "read once under the old name, saved under the key from then on");
	}

	@Test
	void aCorruptVersionFieldDoesNotFailTheLoad(@TempDir Path dir) throws Exception {
		for (String version : List.of("\"banana\"", "{\"x\":1}", "null", "[]", "-4", "2.5")) {
			Files.writeString(dir.resolve("config.json"), "{\"version\":" + version + ",\"modules\":{\"Kill Aura\":{\"enabled\":true,\"settings\":{\"Range\":5.2}}}}");
			Setup s = setup(dir);
			assertEquals(ConfigManager.LoadResult.LOADED, s.config.load(), version);
			assertTrue(s.aura.isEnabled(), version);
			assertEquals(5.2, s.aura.range.get(), 1e-9, version);
			assertTrue(Files.exists(s.config.file()), "not treated as corrupt: " + version);
		}
		Files.writeString(dir.resolve("config.json"), """
				{"version":"banana","modules":{"Animations":{"enabled":true}}}""");
		Renamed r = Renamed.in(dir);
		assertEquals(ConfigManager.LoadResult.LOADED, r.config.load());
		assertTrue(r.handTweaks.isEnabled());
	}

	@Test
	void malformedEntriesFallBackToDefaultsOneAtATime(@TempDir Path dir) throws Exception {
		Files.writeString(dir.resolve("config.json"), """
				{"version":3,"modules":{
				"Kill Aura":{"enabled":"yes","bind":"R","visible":7,"settings":{"Range":"far","Targets":["Mobs"]}}},
				"extras":"nothing"}""");
		Setup s = setup(dir);
		assertEquals(ConfigManager.LoadResult.LOADED, s.config.load());
		assertFalse(s.aura.isEnabled());
		assertEquals(4.5, s.aura.range.get(), 1e-9);
		assertEquals("Players", s.aura.targets.get());
		assertFalse(s.aura.keybind().isBound());
		assertTrue(s.aura.visible().get());
		assertEquals(1, s.config.getExtra("menu.x", 1));

		for (String modules : List.of("5", "[]", "{\"Kill Aura\":5}", "{\"Kill Aura\":{\"settings\":[1]}}")) {
			Files.writeString(dir.resolve("config.json"), "{\"version\":3,\"modules\":" + modules + "}");
			Setup t = setup(dir);
			assertEquals(ConfigManager.LoadResult.LOADED, t.config.load(), modules);
			assertEquals(4.5, t.aura.range.get(), 1e-9, modules);
		}
		Files.writeString(dir.resolve("config.json"), "[1, 2]");
		assertEquals(ConfigManager.LoadResult.CORRUPT, setup(dir).config.load(), "a file that is not an object at all is corrupt");
	}

	private static String codeVersion3(int moduleHash, boolean on, int rangeSteps, int targetIndex) throws Exception {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (DataOutputStream out = new DataOutputStream(bytes)) {
			out.writeByte(3);
			out.writeByte(moduleHash >> 16);
			out.writeShort(moduleHash);
			out.writeByte(on ? 1 : 0);
			Setting.writeVarInt(out, 2);
			out.writeShort(NameHash.bits16("Range"));
			Setting.writeVarInt(out, 1);
			Setting.writeVarInt(out, rangeSteps);
			out.writeShort(NameHash.bits16("Targets"));
			Setting.writeVarInt(out, 1);
			Setting.writeVarInt(out, targetIndex);
		}
		return ShareCode.encode(bytes.toByteArray());
	}

	@Test
	void codesOfThePreviousVersionStillDecode(@TempDir Path dir) throws Exception {
		Setup s = setup(dir);
		String code = codeVersion3(NameHash.bits24("Kill Aura"), true, 22, 1);
		ConfigManager.ImportResult result = s.config.importCode(code);
		assertTrue(result.ok(), result.error());
		assertTrue(s.aura.isEnabled());
		assertEquals(5.2, s.aura.range.get(), 1e-9);
		assertEquals("Mobs", s.aura.targets.get());
	}

	@Test
	void codesFromBeforeARenameReachTheRenamedModule(@TempDir Path dir) throws Exception {
		Renamed r = Renamed.in(dir);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (DataOutputStream out = new DataOutputStream(bytes)) {
			out.writeByte(2);
			int hash = NameHash.bits24("Ambience");
			out.writeByte(hash >> 16);
			out.writeShort(hash);
			out.writeByte(1);
			Setting.writeVarInt(out, 1);
			out.writeShort(NameHash.bits16("Option"));
			Setting.writeVarInt(out, 1);
			out.writeByte(1);
		}
		ConfigManager.ImportResult result = r.config.importCode(ShareCode.encode(bytes.toByteArray()));
		assertTrue(result.ok(), result.error());
		assertTrue(r.airEffects.isEnabled());
		assertTrue(r.airEffects.option.get());
		assertFalse(r.ambience.isEnabled());

		Renamed again = Renamed.in(dir);
		assertTrue(again.config.importCode(legacyCode("{\"v\":1,\"m\":{\"Animations\":{\"e\":true}}}")).ok());
		assertTrue(again.handTweaks.isEnabled());
		assertFalse(again.ambience.isEnabled());
	}

	@Test
	void codesCarryModesByNameAndNumbersByValue(@TempDir Path dir, @TempDir Path other) {
		Setup sender = setup(dir);
		sender.aura.setEnabled(true);
		sender.aura.range.set(5.2);
		sender.aura.targets.set("Mobs");
		String code = sender.config.exportCode();

		ModuleManager modules = new ModuleManager(new EventBus());
		AuraFlipped receiver = modules.register(new AuraFlipped());
		ConfigManager config = new ConfigManager(other, modules, () -> 0L);
		ConfigManager.ImportResult result = config.importCode(code);
		assertTrue(result.ok(), result.error());
		assertTrue(receiver.isEnabled());
		assertEquals("Mobs", receiver.targets.get(), "found by name although the options moved");
		assertEquals(5.0, receiver.range.get(), 1e-9, "the value itself, snapped to the receiver's slider, not 22 steps from a different minimum");
	}

	@Test
	void codesFromANewerConfigFormatAreRefused(@TempDir Path dir) throws Exception {
		Setup s = setup(dir);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (DataOutputStream out = new DataOutputStream(bytes)) {
			out.writeByte(4);
			Setting.writeVarInt(out, ConfigManager.CONFIG_VERSION + 1);
		}
		ConfigManager.ImportResult result = s.config.importCode(ShareCode.encode(bytes.toByteArray()));
		assertFalse(result.ok());
		assertTrue(result.error().contains("newer"), result.error());
	}

	static final class Unwritable extends Setting<Boolean> {
		Unwritable() {
			super("Broken", false);
		}

		@Override
		protected Boolean validate(Boolean candidate) {
			return candidate;
		}

		@Override
		public JsonElement toJson() {
			throw new IllegalStateException("cannot be written");
		}

		@Override
		public void fromJson(JsonElement json) {
		}
	}

	@Test
	void aSaveThatThrowsSomethingOtherThanIoIsPausedAndReportedOnceToo(@TempDir Path dir) {
		ModuleManager modules = new ModuleManager(new EventBus());
		Module broken = modules.register(new Module("Broken Module", Category.CLIENT, "") {
			{
				add(new Unwritable());
			}
		});
		AtomicLong clock = new AtomicLong(1_000);
		ConfigManager config = new ConfigManager(dir, modules, clock::get);
		List<Exception> failures = new ArrayList<>();
		config.onSaveFailure(failures::add);

		broken.visible().set(false);
		clock.addAndGet(ConfigManager.SAVE_DELAY_MS);
		for (int i = 0; i < 200; i++) {
			clock.addAndGet(1);
			config.tick();
		}
		assertEquals(1, failures.size(), "reported once while the pause lasts");
		assertTrue(config.isDirty());
		assertFalse(Files.exists(config.file()));
	}

	@Test
	void aFailedSaveIsRetriedAfterAPauseAndReportedOnce(@TempDir Path dir) throws Exception {
		Path configDir = dir.resolve("templenz");
		Files.writeString(configDir, "a file where the folder should be");
		Setup s = setup(configDir);
		List<Exception> failures = new ArrayList<>();
		s.config.onSaveFailure(failures::add);

		s.aura.range.set(5.0);
		s.clock.addAndGet(ConfigManager.SAVE_DELAY_MS);
		s.config.tick();
		assertEquals(1, failures.size());
		assertTrue(s.config.isDirty());
		for (int i = 0; i < 100; i++) {
			s.clock.addAndGet(1);
			s.config.tick();
		}
		assertEquals(1, failures.size(), "reported once, not every tick");

		Files.delete(configDir);
		s.clock.addAndGet(ConfigManager.SAVE_RETRY_MS - 101);
		s.config.tick();
		assertFalse(Files.exists(s.config.file()), "still waiting out the pause");
		s.clock.addAndGet(1);
		s.config.tick();
		assertTrue(Files.exists(s.config.file()));
		assertFalse(s.config.isDirty());

		Files.delete(s.config.file());
		Files.delete(configDir);
		Files.writeString(configDir, "in the way again");
		s.aura.range.set(5.5);
		s.clock.addAndGet(ConfigManager.SAVE_DELAY_MS);
		s.config.tick();
		assertEquals(2, failures.size());
	}
}
