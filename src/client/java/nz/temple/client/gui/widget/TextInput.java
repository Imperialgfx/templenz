package nz.temple.client.gui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import nz.temple.ui.FieldView;
import nz.temple.ui.LineWrap;
import nz.temple.ui.TextBuffer;

import java.util.List;
import java.util.function.ToDoubleFunction;

public final class TextInput {
	public enum Result {
		IGNORED,
		MOVED,
		CHANGED
	}

	private final TextBuffer buffer;
	private final FieldView view = new FieldView();
	private final boolean multiline;

	private List<LineWrap.Line> lines = List.of();
	private ToDoubleFunction<String> measure = String::length;
	private float left;
	private float top;
	private float lineHeight = 1;
	private int firstLine;
	private FieldView.Window window;

	public TextInput(int max, boolean multiline) {
		this.buffer = new TextBuffer(max);
		this.multiline = multiline;
	}

	public TextInput(StringBuilder shared, int max, boolean multiline) {
		this.buffer = new TextBuffer(shared, max);
		this.multiline = multiline;
	}

	public String text() {
		return buffer.text();
	}

	public int length() {
		return buffer.length();
	}

	public boolean isEmpty() {
		return buffer.isEmpty();
	}

	public int caret() {
		return buffer.caret();
	}

	public boolean multiline() {
		return multiline;
	}

	public FieldView view() {
		return view;
	}

	public void set(String value) {
		buffer.set(value);
		view.reset();
	}

	public void clear() {
		buffer.clear();
		view.reset();
	}

	public boolean type(String s) {
		return buffer.insert(s);
	}

	public boolean paste(String s) {
		return buffer.insert(s, multiline);
	}

	public Result key(int key, boolean ctrl) {
		switch (key) {
			case InputConstants.KEY_LEFT -> {
				if (ctrl) {
					buffer.wordLeft();
				} else {
					buffer.left();
				}
				return Result.MOVED;
			}
			case InputConstants.KEY_RIGHT -> {
				if (ctrl) {
					buffer.wordRight();
				} else {
					buffer.right();
				}
				return Result.MOVED;
			}
			case InputConstants.KEY_HOME -> {
				if (multiline && !ctrl && !lines.isEmpty()) {
					buffer.moveTo(lines.get(LineWrap.lineOf(lines, buffer.caret())).start());
				} else {
					buffer.home();
				}
				return Result.MOVED;
			}
			case InputConstants.KEY_END -> {
				if (multiline && !ctrl && !lines.isEmpty()) {
					buffer.moveTo(lines.get(LineWrap.lineOf(lines, buffer.caret())).end());
				} else {
					buffer.end();
				}
				return Result.MOVED;
			}
			case InputConstants.KEY_UP, InputConstants.KEY_DOWN -> {
				if (!multiline || lines.isEmpty()) {
					return Result.IGNORED;
				}
				buffer.moveTo(LineWrap.moveVertically(lines, buffer.caret(), key == InputConstants.KEY_UP ? -1 : 1, measure));
				return Result.MOVED;
			}
			case InputConstants.KEY_BACKSPACE -> {
				return (ctrl ? buffer.backspaceWord() : buffer.backspace()) ? Result.CHANGED : Result.MOVED;
			}
			case InputConstants.KEY_DELETE -> {
				return (ctrl ? buffer.deleteWord() : buffer.delete()) ? Result.CHANGED : Result.MOVED;
			}
			default -> {
				return Result.IGNORED;
			}
		}
	}

	public void drewLine(float left, FieldView.Window window, ToDoubleFunction<String> measure) {
		this.left = left;
		this.window = window;
		this.lines = List.of();
		this.measure = measure;
	}

	void drewLines(float left, float top, float lineHeight, List<LineWrap.Line> lines, int firstLine, ToDoubleFunction<String> measure) {
		this.left = left;
		this.top = top;
		this.lineHeight = lineHeight;
		this.lines = lines;
		this.firstLine = firstLine;
		this.window = null;
		this.measure = measure;
	}

	public void place(double mx, double my) {
		if (!lines.isEmpty()) {
			int row = firstLine + (int) Math.floor((my - (top - lineHeight / 2)) / lineHeight);
			row = Math.max(0, Math.min(lines.size() - 1, row));
			LineWrap.Line line = lines.get(row);
			buffer.moveTo(line.start() + LineWrap.indexAt(line.text(), mx - left, measure));
		} else if (window != null) {
			buffer.moveTo(window.sourceIndex(LineWrap.indexAt(window.text(), mx - left, measure)));
		}
	}
}
