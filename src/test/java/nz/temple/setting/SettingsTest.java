package nz.temple.setting;

import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class SettingsTest {
	@Test
	void numberClampsAndSnapsToStep() {
		NumberSetting range = new NumberSetting("Range", 4.5, 3, 6, 0.1, " m");
		range.set(9.0);
		assertEquals(6.0, range.get());
		range.set(4.23);
		assertEquals(4.2, range.get(), 1e-9);
		range.set(-1.0);
		assertEquals(3.0, range.get());
	}

	@Test
	void numberFormatsWithStepDecimalsAndUnit() {
		assertEquals("4.5 m", new NumberSetting("Range", 4.5, 3, 6, 0.1, " m").display());
		assertEquals("100%", new NumberSetting("Cooldown", 100, 0, 100, 1, "%").display());
		assertEquals("6.0 hp", new NumberSetting("Min", 6, 0, 36, 0.5, " hp").display());
	}

	@Test
	void listenersFireOnlyOnRealChange() {
		BoolSetting rotate = new BoolSetting("Rotate", true);
		AtomicInteger calls = new AtomicInteger();
		rotate.addListener(calls::incrementAndGet);
		rotate.set(true);
		rotate.set(false);
		rotate.set(false);
		assertEquals(1, calls.get());
	}

	@Test
	void modeRejectsUnknownOption() {
		ModeSetting targets = new ModeSetting("Targets", List.of("Players", "Mobs", "All"), "Players");
		targets.set("Mobs");
		targets.set("Nope");
		assertEquals("Mobs", targets.get());
		assertEquals(1, targets.index());
	}

	@Test
	void colorRoundTripsThroughJson() {
		ColorSetting color = new ColorSetting("Color", 0xFF5AC8FA);
		ColorSetting copy = new ColorSetting("Color", 0xFFFFFFFF);
		copy.fromJson(color.toJson());
		assertEquals(0xFF5AC8FA, copy.get());
		assertEquals("#FF5AC8FA", color.toJson().getAsString());
	}

	@Test
	void fromJsonIgnoresWrongTypes() {
		NumberSetting n = new NumberSetting("Speed", 2, 0.1, 10, 0.1, "");
		n.fromJson(new JsonPrimitive("fast"));
		assertEquals(2.0, n.get());
		BoolSetting b = new BoolSetting("On", false);
		b.fromJson(new JsonPrimitive(5));
		assertFalse(b.get());
	}

	@Test
	void visibilityFollowsCondition() {
		ModeSetting mode = new ModeSetting("Mode", List.of("Packet", "Jump"), "Packet");
		NumberSetting height = new NumberSetting("Height", 0.4, 0.1, 1, 0.05, "").visibleWhen(() -> mode.is("Jump"));
		assertFalse(height.isVisible());
		mode.set("Jump");
		assertTrue(height.isVisible());
		assertTrue(mode.isVisible());
	}

	@Test
	void keybindNoneIsMinusOne() {
		KeybindSetting bind = new KeybindSetting("Keybind", KeybindSetting.NONE);
		assertFalse(bind.isBound());
		bind.set(82);
		assertTrue(bind.isBound());
		bind.set(-50);
		assertEquals(KeybindSetting.NONE, bind.get());
	}

	@Test
	void openModeKeepsAChoiceNotYetListed() {
		ModeSetting model = ModeSetting.open("Model", List.of("A"), "A");
		model.fromJson(new JsonPrimitive("Downloaded later"));
		assertEquals("Downloaded later", model.get());
		model.setOptions(List.of("A", "Downloaded later"));
		assertEquals(1, model.index());
		model.set("");
		assertEquals("Downloaded later", model.get());
		ModeSetting fixed = new ModeSetting("Fixed", List.of("A", "B"), "A");
		fixed.set("C");
		assertEquals("A", fixed.get());
		assertThrows(IllegalStateException.class, () -> fixed.setOptions(List.of("C")));
	}

	private static byte[] compact(Setting<?> s) throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (DataOutputStream out = new DataOutputStream(bytes)) {
			s.writeCompact(out);
		}
		return bytes.toByteArray();
	}

	private static void readCompact(Setting<?> s, byte[] bytes) throws IOException {
		s.readCompact(new DataInputStream(new ByteArrayInputStream(bytes)));
	}

	private static void readPositional(Setting<?> s, byte[] bytes) throws IOException {
		s.readCompactPositional(new DataInputStream(new ByteArrayInputStream(bytes)));
	}

	@Test
	void numberCompactCarriesTheValueNotThePosition() throws IOException {
		NumberSetting range = new NumberSetting("Range", 4.5, 3, 6, 0.1, " m");
		range.set(5.2);
		byte[] bytes = compact(range);
		assertTrue(bytes.length <= 2, "5.2 should pack into two bytes, got " + bytes.length);

		NumberSetting same = new NumberSetting("Range", 4.5, 3, 6, 0.1, " m");
		readCompact(same, bytes);
		assertEquals(5.2, same.get(), 1e-9);

		NumberSetting changed = new NumberSetting("Range", 4, 0, 10, 0.5, " m");
		readCompact(changed, bytes);
		assertEquals(5.0, changed.get(), 1e-9);

		for (double v : new double[] {0, 7, -8, 100, 1234.5, -2.5, 0.000001, 999999.999999}) {
			NumberSetting any = new NumberSetting("Any", 0, -1_000_000, 1_000_000, 0.000001, "");
			any.set(v);
			NumberSetting copy = new NumberSetting("Any", 0, -1_000_000, 1_000_000, 0.000001, "");
			readCompact(copy, compact(any));
			assertEquals(any.get(), copy.get(), 1e-9, String.valueOf(v));
		}
		NumberSetting small = new NumberSetting("Small", 0, -10, 10, 1, "");
		small.set(7.0);
		assertEquals(1, compact(small).length, "a small whole number is one byte");
	}

	@Test
	void numberPositionalReadIsStepsAboveTheMinimum() throws IOException {
		NumberSetting range = new NumberSetting("Range", 4.5, 3, 6, 0.1, " m");
		readPositional(range, new byte[] {22});
		assertEquals(5.2, range.get(), 1e-9);
	}

	@Test
	void modeCompactFindsTheOptionByNameAfterReordering() throws IOException {
		ModeSetting targets = new ModeSetting("Targets", List.of("Players", "Mobs"), "Players");
		targets.set("Mobs");
		byte[] bytes = compact(targets);
		assertEquals(2, bytes.length);

		ModeSetting reordered = new ModeSetting("Targets", List.of("Animals", "Mobs", "Players"), "Players");
		readCompact(reordered, bytes);
		assertEquals("Mobs", reordered.get());

		ModeSetting without = new ModeSetting("Targets", List.of("Players", "Animals"), "Players");
		readCompact(without, bytes);
		assertEquals("Players", without.get(), "an option the receiver lacks leaves the default");

		ModeSetting byIndex = new ModeSetting("Targets", List.of("Animals", "Mobs", "Players"), "Players");
		readPositional(byIndex, new byte[] {1});
		assertEquals("Mobs", byIndex.get());
	}

	@Test
	void openModeCompactCarriesTheText() throws IOException {
		ModeSetting model = ModeSetting.open("Model", List.of("A"), "A");
		model.fromJson(new JsonPrimitive("Downloaded later"));
		ModeSetting receiver = ModeSetting.open("Model", List.of("A", "B"), "A");
		readCompact(receiver, compact(model));
		assertEquals("Downloaded later", receiver.get(), "not in the receiver's list yet, kept all the same");
	}

	@Test
	void nameHashesAreStable() {
		assertEquals(0x6DAC78, NameHash.bits24("Kill Aura"));
		assertEquals(0xF60E, NameHash.bits16("Range"));
		assertEquals(0x8D8E, NameHash.bits16("Mobs"));
		assertEquals(NameHash.bits16("mobs"), NameHash.bits16("MOBS"), "case does not matter");
	}
}
