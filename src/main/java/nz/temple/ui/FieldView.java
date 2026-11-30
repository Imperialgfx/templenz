package nz.temple.ui;

import java.util.function.ToDoubleFunction;

public final class FieldView {
	public static final String ELLIPSIS = "…";

	public record Window(String text, int caret, int from) {
		public int sourceIndex(int shownIndex) {
			int lead = text.startsWith(ELLIPSIS) && from > 0 ? 1 : 0;
			return from + Math.max(0, shownIndex - lead);
		}
	}

	private int start;
	private int top;

	public void reset() {
		start = 0;
		top = 0;
	}

	public Window follow(String text, int caret, ToDoubleFunction<String> width, double maxW) {
		int n = text.length();
		caret = Math.max(0, Math.min(n, caret));
		if (width.applyAsDouble(text) <= maxW) {
			start = 0;
			return new Window(text, caret, 0);
		}
		if (start > n) {
			start = n;
		}
		if (caret < start) {
			start = Math.max(0, caret - 4);
		}
		String after = caret < n ? ELLIPSIS : "";
		while (start < caret && width.applyAsDouble(lead(start) + text.substring(start, caret) + after) > maxW) {
			start++;
		}
		String lead = lead(start);
		int end = n;
		String tail = "";
		if (width.applyAsDouble(lead + text.substring(start)) > maxW) {
			end = caret;
			while (end < n && width.applyAsDouble(lead + text.substring(start, end + 1) + ELLIPSIS) <= maxW) {
				end++;
			}
			tail = end < n ? ELLIPSIS : "";
		}
		return new Window(lead + text.substring(start, end) + tail, lead.length() + caret - start, start);
	}

	private static String lead(int start) {
		return start > 0 ? ELLIPSIS : "";
	}

	public int firstLine(int lines, int visible, int caretLine) {
		visible = Math.max(1, visible);
		if (caretLine < top) {
			top = caretLine;
		} else if (caretLine >= top + visible) {
			top = caretLine - visible + 1;
		}
		top = Math.max(0, Math.min(top, Math.max(0, lines - visible)));
		return top;
	}
}
