package nz.temple.ui;

public final class TextBuffer {
	private final StringBuilder text;
	private final int max;
	private int caret;

	public TextBuffer(int max) {
		this(new StringBuilder(), max);
	}

	public TextBuffer(StringBuilder shared, int max) {
		this.text = shared;
		this.max = Math.max(0, max);
		this.caret = shared.length();
	}

	public String text() {
		return text.toString();
	}

	public int length() {
		return text.length();
	}

	public boolean isEmpty() {
		return text.isEmpty();
	}

	public int max() {
		return max;
	}

	public int caret() {
		caret = Math.max(0, Math.min(caret, text.length()));
		return caret;
	}

	public String beforeCaret() {
		return text.substring(0, caret());
	}

	public String afterCaret() {
		return text.substring(caret());
	}

	public void set(String value) {
		text.setLength(0);
		caret = 0;
		insert(value == null ? "" : value, true);
		caret = text.length();
	}

	public void clear() {
		text.setLength(0);
		caret = 0;
	}

	public boolean insert(String s) {
		return insert(s, false);
	}

	public boolean insert(String s, boolean newlines) {
		if (s == null || s.isEmpty()) {
			return false;
		}
		int at = caret();
		StringBuilder clean = new StringBuilder();
		for (int i = 0; i < s.length() && text.length() + clean.length() < max; i++) {
			char c = s.charAt(i);
			if (c == '\r') {
				continue;
			}
			if (c == '\n' && !newlines) {
				c = ' ';
			}
			clean.append(c == '\t' ? ' ' : c);
		}
		if (clean.isEmpty()) {
			return false;
		}
		text.insert(at, clean);
		caret = at + clean.length();
		return true;
	}

	public boolean backspace() {
		int at = caret();
		if (at == 0) {
			return false;
		}
		text.deleteCharAt(at - 1);
		caret = at - 1;
		return true;
	}

	public boolean backspaceWord() {
		int at = caret();
		if (at == 0) {
			return false;
		}
		int from = at;
		while (from > 0 && text.charAt(from - 1) == ' ') {
			from--;
		}
		while (from > 0 && text.charAt(from - 1) != ' ' && text.charAt(from - 1) != '\n') {
			from--;
		}
		text.delete(from, at);
		caret = from;
		return true;
	}

	public boolean delete() {
		int at = caret();
		if (at >= text.length()) {
			return false;
		}
		text.deleteCharAt(at);
		return true;
	}

	public boolean deleteWord() {
		int at = caret();
		int n = text.length();
		if (at >= n) {
			return false;
		}
		int to = at;
		while (to < n && text.charAt(to) == ' ') {
			to++;
		}
		while (to < n && text.charAt(to) != ' ' && text.charAt(to) != '\n') {
			to++;
		}
		text.delete(at, to);
		return true;
	}

	public void left() {
		caret = Math.max(0, caret() - 1);
	}

	public void right() {
		caret = Math.min(text.length(), caret() + 1);
	}

	public void wordLeft() {
		int at = caret();
		while (at > 0 && text.charAt(at - 1) == ' ') {
			at--;
		}
		while (at > 0 && text.charAt(at - 1) != ' ' && text.charAt(at - 1) != '\n') {
			at--;
		}
		caret = at;
	}

	public void wordRight() {
		int at = caret();
		int n = text.length();
		while (at < n && text.charAt(at) == ' ') {
			at++;
		}
		while (at < n && text.charAt(at) != ' ' && text.charAt(at) != '\n') {
			at++;
		}
		caret = at;
	}

	public void home() {
		caret = 0;
	}

	public void end() {
		caret = text.length();
	}

	public void moveTo(int position) {
		caret = Math.max(0, Math.min(text.length(), position));
	}

	@Override
	public String toString() {
		return text();
	}
}
