package nz.temple.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HotbarSlotsTest {
	@Test
	void slotsAreZeroToEight() {
		assertEquals(9, HotbarSlots.SIZE);
		assertTrue(HotbarSlots.isSlot(0));
		assertTrue(HotbarSlots.isSlot(8));
		assertFalse(HotbarSlots.isSlot(9));
		assertFalse(HotbarSlots.isSlot(-1));
		assertFalse(HotbarSlots.isSlot(36));
	}

	@Test
	void menuSlotsAreThirtySixToFortyFour() {
		assertEquals(36, HotbarSlots.menuSlot(0));
		assertEquals(44, HotbarSlots.menuSlot(8));
		assertThrows(IllegalArgumentException.class, () -> HotbarSlots.menuSlot(9));
		assertThrows(IllegalArgumentException.class, () -> HotbarSlots.menuSlot(-1));
	}

	@Test
	void menuSlotsConvertBackAndMainInventoryDoesNot() {
		for (int slot = 0; slot < HotbarSlots.SIZE; slot++) {
			assertEquals(slot, HotbarSlots.fromMenuSlot(HotbarSlots.menuSlot(slot)));
		}
		assertEquals(-1, HotbarSlots.fromMenuSlot(35));
		assertEquals(-1, HotbarSlots.fromMenuSlot(45));
		assertEquals(-1, HotbarSlots.fromMenuSlot(0));
	}
}
