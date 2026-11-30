package nz.temple.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RotationPriorityTest {
	@Test
	void buildingOutranksCombatOutranksCosmetic() {
		assertTrue(RotationPriority.SCAFFOLD.outranks(RotationPriority.TOWER));
		assertTrue(RotationPriority.TOWER.outranks(RotationPriority.COMBAT));
		assertTrue(RotationPriority.COMBAT.outranks(RotationPriority.COSMETIC));
		assertFalse(RotationPriority.COSMETIC.outranks(RotationPriority.COMBAT));
		assertFalse(RotationPriority.COMBAT.outranks(RotationPriority.TOWER));
		assertFalse(RotationPriority.TOWER.outranks(RotationPriority.SCAFFOLD));
	}

	@Test
	void laterRequestAtTheSamePriorityWins() {
		for (RotationPriority p : RotationPriority.values()) {
			assertTrue(p.outranks(p));
		}
	}

	@Test
	void valuesRiseWithTheDeclaredOrder() {
		RotationPriority[] all = RotationPriority.values();
		for (int i = 1; i < all.length; i++) {
			assertTrue(all[i].value() > all[i - 1].value(), all[i] + " should outrank " + all[i - 1]);
		}
	}
}
