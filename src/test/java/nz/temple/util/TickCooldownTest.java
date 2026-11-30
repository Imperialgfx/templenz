package nz.temple.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TickCooldownTest {
	@Test
	void waitingCountsExactlyTheTicksStarted() {
		TickCooldown c = new TickCooldown();
		c.start(3);
		assertTrue(c.waiting());
		assertTrue(c.waiting());
		assertTrue(c.waiting());
		assertFalse(c.waiting());
		assertFalse(c.waiting());
		assertEquals(0, c.left());
	}

	@Test
	void freshCooldownIsReady() {
		TickCooldown c = new TickCooldown();
		assertTrue(c.ready());
		assertFalse(c.waiting());
	}

	@Test
	void tickAndReadySeparateCountingFromAsking() {
		TickCooldown c = new TickCooldown();
		c.start(2);
		assertFalse(c.ready());
		assertFalse(c.ready());
		c.tick();
		assertFalse(c.ready());
		c.tick();
		assertTrue(c.ready());
		c.tick();
		assertEquals(0, c.left());
	}

	@Test
	void restartAndClear() {
		TickCooldown c = new TickCooldown();
		c.start(5);
		c.tick();
		c.start(1);
		assertEquals(1, c.left());
		c.clear();
		assertTrue(c.ready());
		c.start(-4);
		assertTrue(c.ready());
	}

	@Test
	void millisRoundUpToWholeTicks() {
		assertEquals(0, TickCooldown.ticks(0));
		assertEquals(0, TickCooldown.ticks(-10));
		assertEquals(1, TickCooldown.ticks(1));
		assertEquals(1, TickCooldown.ticks(50));
		assertEquals(2, TickCooldown.ticks(51));
		assertEquals(2, TickCooldown.ticks(1000.0 / 12));
		assertEquals(5, TickCooldown.ticks(250));
		TickCooldown c = new TickCooldown();
		c.startMillis(83);
		assertEquals(2, c.left());
	}
}
