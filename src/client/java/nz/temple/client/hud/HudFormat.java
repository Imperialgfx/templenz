package nz.temple.client.hud;

import java.util.Locale;

public final class HudFormat {
	private static final int SLOTS = 256;
	private static final String[] PATTERNS = new String[SLOTS];
	private static final long[] BITS = new long[SLOTS];
	private static final String[] TEXT = new String[SLOTS];

	private HudFormat() {
	}

	public static String of(String pattern, double value) {
		long bits = Double.doubleToLongBits(value);
		int slot = (int) ((bits ^ (bits >>> 29) ^ (bits >>> 41)) * 31 + System.identityHashCode(pattern)) & (SLOTS - 1);
		String p = PATTERNS[slot];
		if (BITS[slot] == bits && p != null && (p == pattern || p.equals(pattern))) {
			return TEXT[slot];
		}
		String text = String.format(Locale.ROOT, pattern, value);
		PATTERNS[slot] = pattern;
		BITS[slot] = bits;
		TEXT[slot] = text;
		return text;
	}
}
