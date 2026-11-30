package nz.temple.ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class TextSwap {
	public record Edit(int start, int end, String with) {
	}

	private final String original;
	private final String text;
	private final Edit[] edits;
	private final int[] at;

	private TextSwap(String original, List<Edit> edits) {
		this.original = original;
		this.edits = edits.toArray(new Edit[0]);
		this.at = new int[this.edits.length];
		StringBuilder out = new StringBuilder(original.length() + 16);
		int copied = 0;
		for (int i = 0; i < this.edits.length; i++) {
			Edit e = this.edits[i];
			out.append(original, copied, e.start());
			at[i] = out.length();
			out.append(e.with());
			copied = e.end();
		}
		out.append(original, copied, original.length());
		text = out.toString();
	}

	public static TextSwap of(String original, List<Edit> edits) {
		if (original == null || edits == null || edits.isEmpty()) {
			return null;
		}
		List<Edit> kept = new ArrayList<>(edits.size());
		for (Edit e : edits) {
			if (e == null || e.with() == null || e.start() < 0 || e.end() > original.length() || e.start() >= e.end()
					|| original.substring(e.start(), e.end()).equals(e.with()) || overlaps(e, kept)) {
				continue;
			}
			kept.add(e);
		}
		if (kept.isEmpty()) {
			return null;
		}
		kept.sort(Comparator.comparingInt(Edit::start));
		return new TextSwap(original, kept);
	}

	private static boolean overlaps(Edit e, List<Edit> kept) {
		for (Edit k : kept) {
			if (e.start() < k.end() && k.start() < e.end()) {
				return true;
			}
		}
		return false;
	}

	public static List<Edit> occurrences(String text, String target, String with) {
		List<Edit> out = new ArrayList<>(1);
		if (text == null || target == null || target.isEmpty()) {
			return out;
		}
		for (int i = text.indexOf(target); i >= 0; i = text.indexOf(target, i + target.length())) {
			out.add(new Edit(i, i + target.length(), with));
		}
		return out;
	}

	public String text() {
		return text;
	}

	public String original() {
		return original;
	}

	public Forward forward() {
		return new Forward();
	}

	public int backward(int index, int chars) {
		int j = editAt(index);
		return clamp(j < 0 ? unedited(index) : edits[j].start(), chars);
	}

	public int toText(int offset) {
		int shift = 0;
		for (int i = 0; i < edits.length; i++) {
			Edit e = edits[i];
			if (offset <= e.start()) {
				break;
			}
			if (offset < e.end()) {
				return at[i] + e.with().length();
			}
			shift += e.with().length() - (e.end() - e.start());
		}
		return Math.max(0, Math.min(offset + shift, text.length()));
	}

	private int editAt(int index) {
		for (int i = 0; i < edits.length; i++) {
			if (index < at[i]) {
				return -1;
			}
			if (index < at[i] + edits[i].with().length()) {
				return i;
			}
		}
		return -1;
	}

	private int unedited(int index) {
		int shift = 0;
		for (int i = 0; i < edits.length && at[i] <= index; i++) {
			shift += edits[i].with().length() - (edits[i].end() - edits[i].start());
		}
		return index - shift;
	}

	private int clamp(int index, int chars) {
		return Math.max(0, Math.min(index, original.length() - chars));
	}

	public final class Forward {
		private boolean started;
		private int startEdit = -1;

		private Forward() {
		}

		public int position(int index, int chars) {
			int j = editAt(index);
			if (!started) {
				started = true;
				startEdit = j >= 0 && index == at[j] ? j : -1;
			}
			if (j < 0) {
				return clamp(unedited(index), chars);
			}
			Edit e = edits[j];
			int k = index - at[j];
			int late = Math.max(e.start(), e.end() - chars);
			int position;
			if (k + chars >= e.with().length()) {
				position = late;
			} else if (k == 0 || e.with().charAt(k) == ' ' && startEdit != j) {
				position = e.start();
			} else {
				position = late;
			}
			return clamp(position, chars);
		}
	}
}
