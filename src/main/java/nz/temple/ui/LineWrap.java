package nz.temple.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

public final class LineWrap {
	public record Line(String text, int start, int end) {
		boolean holds(int position, boolean last) {
			return position >= start && (position < end || last && position == end);
		}
	}

	private LineWrap() {
	}

	public static List<String> prose(String text, ToDoubleFunction<String> width, double maxW) {
		List<String> out = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			String candidate = line.isEmpty() ? word : line + " " + word;
			if (!line.isEmpty() && width.applyAsDouble(candidate) > maxW) {
				out.add(line.toString());
				line = new StringBuilder(word);
			} else {
				line = new StringBuilder(candidate);
			}
		}
		if (!line.isEmpty()) {
			out.add(line.toString());
		}
		return out;
	}

	public static List<Line> editable(String text, ToDoubleFunction<String> width, double maxW) {
		List<Line> out = new ArrayList<>();
		int paraStart = 0;
		while (true) {
			int paraEnd = text.indexOf('\n', paraStart);
			boolean lastPara = paraEnd < 0;
			if (lastPara) {
				paraEnd = text.length();
			}
			wrapParagraph(text, paraStart, paraEnd, width, maxW, out);
			if (lastPara) {
				break;
			}
			paraStart = paraEnd + 1;
		}
		return out;
	}

	private static void wrapParagraph(String text, int from, int to, ToDoubleFunction<String> width, double maxW, List<Line> out) {
		if (from == to) {
			out.add(new Line("", from, to));
			return;
		}
		int lineStart = from;
		int lineEnd = from;
		int wordStart = from;
		while (wordStart <= to) {
			int wordEnd = text.indexOf(' ', wordStart);
			if (wordEnd < 0 || wordEnd > to) {
				wordEnd = to;
			}
			String candidate = text.substring(lineStart, wordEnd);
			if (width.applyAsDouble(candidate) <= maxW) {
				lineEnd = wordEnd;
			} else {
				if (lineEnd > lineStart) {
					out.add(new Line(text.substring(lineStart, lineEnd), lineStart, lineEnd));
					lineStart = lineEnd + 1;
				}
				int at = Math.max(lineStart, wordStart);
				lineStart = at;
				for (int i = wordStart; i < wordEnd; i++) {
					if (width.applyAsDouble(text.substring(lineStart, i + 1)) > maxW && i > lineStart) {
						out.add(new Line(text.substring(lineStart, i), lineStart, i));
						lineStart = i;
					}
				}
				lineEnd = wordEnd;
			}
			if (wordEnd >= to) {
				break;
			}
			wordStart = wordEnd + 1;
		}
		out.add(new Line(text.substring(lineStart, lineEnd), lineStart, lineEnd));
	}

	public static int lineOf(List<Line> lines, int position) {
		for (int i = 0; i < lines.size(); i++) {
			if (lines.get(i).holds(position, i == lines.size() - 1)) {
				return i;
			}
		}
		for (int i = lines.size() - 1; i >= 0; i--) {
			if (position >= lines.get(i).start()) {
				return i;
			}
		}
		return Math.max(0, lines.size() - 1);
	}

	public static int visibleStart(String text, int caret, ToDoubleFunction<String> width, double maxW) {
		if (width.applyAsDouble(text) <= maxW) {
			return 0;
		}
		int start = 0;
		while (start < caret && width.applyAsDouble(text.substring(start, caret)) > maxW) {
			start++;
		}
		return start;
	}

	public static int moveVertically(List<Line> lines, int caret, int delta, ToDoubleFunction<String> width) {
		int row = lineOf(lines, caret);
		int target = row + delta;
		if (target < 0) {
			return 0;
		}
		if (target >= lines.size()) {
			return lines.get(lines.size() - 1).end();
		}
		Line from = lines.get(row);
		double x = width.applyAsDouble(from.text().substring(0, Math.max(0, Math.min(from.text().length(), caret - from.start()))));
		Line to = lines.get(target);
		return to.start() + indexAt(to.text(), x, width);
	}

	public static int indexAt(String text, double x, ToDoubleFunction<String> width) {
		if (x <= 0 || text.isEmpty()) {
			return 0;
		}
		double previous = 0;
		for (int i = 1; i <= text.length(); i++) {
			double w = width.applyAsDouble(text.substring(0, i));
			if (w >= x) {
				return x - previous < w - x ? i - 1 : i;
			}
			previous = w;
		}
		return text.length();
	}
}
