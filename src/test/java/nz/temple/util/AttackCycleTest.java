package nz.temple.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AttackCycleTest {
	@Test
	void preTickProducerExcludesEndTickProducerUntilNextBoundary() {
		AttackCycle cycle = new AttackCycle();
		Object trigger = new Object(), aura = new Object();
		assertTrue(cycle.allows(trigger, 1));
		cycle.executed(trigger, 1);
		assertFalse(cycle.allows(aura, 1));
		assertFalse(cycle.allows(aura, 2));
		cycle.clear();
		assertTrue(cycle.allows(aura, 1));
	}

	@Test
	void multiTargetBatchKeepsDistinctTargetsButNeverHitsOneTwice() {
		AttackCycle cycle = new AttackCycle();
		Object aura = new Object();
		cycle.executed(aura, 10);
		assertFalse(cycle.allows(aura, 10));
		assertTrue(cycle.allows(aura, 11));
		cycle.executed(aura, 11);
		assertFalse(cycle.allows(aura, 11));
	}

	@Test
	void cancelledAttemptDoesNotPreventAnotherProducerFromActing() {
		AttackCycle cycle = new AttackCycle();
		assertTrue(cycle.allows(new Object(), 1));
		assertTrue(cycle.allows(new Object(), 1));
	}

	@Test
	void manualAttackPreventsAutomaticFollowupWithoutCancellingManualInput() {
		AttackCycle cycle = new AttackCycle();
		Object aura = new Object(), manual = new Object();
		cycle.executed(aura, 1);
		cycle.executed(manual, 2);
		assertFalse(cycle.allows(aura, 3));
		cycle.clear();
		assertTrue(cycle.allows(aura, 1));
	}

	@Test
	void ownershipUsesIdentityRatherThanModuleNamesOrEquality() {
		AttackCycle cycle = new AttackCycle();
		Object first = new String("producer"), second = new String("producer");
		cycle.executed(first, 1);
		assertFalse(cycle.allows(second, 2));
		assertFalse(cycle.allows(null, 2));
	}
}
