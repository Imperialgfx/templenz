package nz.temple.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TimeAgoTest {
	private static final long NOW = 10_000_000;

	@Test
	void readsEachRange() {
		assertEquals("just now", TimeAgo.of(NOW - 30, NOW));
		assertEquals("1 min ago", TimeAgo.of(NOW - 60, NOW));
		assertEquals("59 min ago", TimeAgo.of(NOW - 3599, NOW));
		assertEquals("1 h ago", TimeAgo.of(NOW - 3600, NOW));
		assertEquals("23 h ago", TimeAgo.of(NOW - 86399, NOW));
		assertEquals("1 d ago", TimeAgo.of(NOW - 86400, NOW));
		assertEquals("29 d ago", TimeAgo.of(NOW - 86400L * 29, NOW));
		assertEquals("1 mo ago", TimeAgo.of(NOW - 86400L * 30, NOW));
		assertEquals("4 mo ago", TimeAgo.of(NOW - 86400L * 125, NOW));
	}

	@Test
	void aFutureTimeReadsAsJustNow() {
		assertEquals("just now", TimeAgo.of(NOW + 500, NOW));
	}
}
