package nz.temple.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.Locale;
import java.util.function.IntUnaryOperator;

public final class ColorSetting extends Setting<Integer> {
	public static final int[] SWATCHES = {0xFFFF5A5A, 0xFFFFB340, 0xFFFFD60A, 0xFF34C759, 0xFF5AC8FA, 0xFFAF52DE, 0xFFFFFFFF};
	private static final String THEME = "theme";

	private static IntUnaryOperator palette;

	private int themeRole;
	private boolean custom;

	private static final int GOLD = 0xE9B949;
	private static final int GOLD_LIGHT = 0xFFE3A1;

	public ColorSetting(String name, int defaultArgb) {
		super(name, defaultArgb);
		int rgb = defaultArgb & 0xFFFFFF;
		themeRole = rgb == GOLD ? 1 : rgb == GOLD_LIGHT ? 2 : 0;
	}

	public ColorSetting fixed() {
		themeRole = 0;
		return this;
	}

	public static void palette(IntUnaryOperator source) {
		palette = source;
	}

	public ColorSetting themed() {
		themeRole = 1;
		return this;
	}

	public ColorSetting themedSecondary() {
		themeRole = 2;
		return this;
	}

	public boolean followsTheme() {
		return themeRole != 0 && !custom;
	}

	public int themeRole() {
		return themeRole;
	}

	@Override
	public Integer get() {
		IntUnaryOperator source = palette;
		if (followsTheme() && source != null) {
			return value & 0xFF000000 | source.applyAsInt(themeRole) & 0xFFFFFF;
		}
		return value;
	}

	@Override
	public void set(Integer newValue) {
		if (newValue != null && themeRole != 0) {
			custom = true;
		}
		super.set(newValue);
	}

	@Override
	public void reset() {
		super.set(defaultValue());
		custom = false;
	}

	@Override
	public boolean isDefaultValue() {
		return themeRole != 0 ? !custom : super.isDefaultValue();
	}

	@Override
	protected Integer validate(Integer candidate) {
		return candidate;
	}

	@Override
	public JsonElement toJson() {
		if (followsTheme()) {
			return new JsonPrimitive(THEME);
		}
		return new JsonPrimitive(String.format(Locale.ROOT, "#%08X", value));
	}

	@Override
	public void fromJson(JsonElement json) {
		if (json == null || !json.isJsonPrimitive() || !json.getAsJsonPrimitive().isString()) {
			return;
		}
		String s = json.getAsString();
		if (THEME.equals(s)) {
			reset();
			return;
		}
		if (s.length() == 9 && s.charAt(0) == '#') {
			try {
				int parsed = (int) Long.parseLong(s.substring(1), 16);
				if (themeRole != 0 && parsed == defaultValue()) {
					reset();
				} else {
					set(parsed);
				}
			} catch (NumberFormatException ignored) {
			}
		}
	}

	@Override
	public void writeCompact(java.io.DataOutput out) throws java.io.IOException {
		out.writeInt(value);
	}

	@Override
	public void readCompact(java.io.DataInput in) throws java.io.IOException {
		set(in.readInt());
	}

	@Override
	public boolean trySet(String raw) {
		String s = raw.trim().replace("#", "");
		if (THEME.equalsIgnoreCase(s)) {
			reset();
			return true;
		}
		try {
			long v = Long.parseLong(s, 16);
			if (s.length() <= 6) {
				v |= 0xFF000000L;
			}
			set((int) v);
			return true;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	@Override
	public String describeValue() {
		if (followsTheme()) {
			return "theme";
		}
		return String.format(java.util.Locale.ROOT, "#%08X", value);
	}
}
