package nz.temple.setting;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class NameHash {
	private NameHash() {
	}

	public static int fnv(String text) {
		int h = 0x811C9DC5;
		for (byte b : text.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)) {
			h ^= b & 0xFF;
			h *= 0x01000193;
		}
		return h;
	}

	public static int bits24(String text) {
		return fnv(text) & 0xFFFFFF;
	}

	public static int bits16(String text) {
		int h = fnv(text);
		return (h ^ (h >>> 16)) & 0xFFFF;
	}
}
