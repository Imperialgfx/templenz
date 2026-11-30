package nz.temple.ui;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.ToDoubleFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LineWrapTest {
	private static final ToDoubleFunction<String> CHARS = String::length;

	private static List<String> texts(List<LineWrap.Line> lines) {
		return lines.stream().map(LineWrap.Line::text).toList();
	}

	@Test
	void proseWrapsOnSpacesAndKeepsWideWordsWhole() {
		assertEquals(List.of("the quick", "brown fox"), LineWrap.prose("the quick brown fox", CHARS, 9));
		assertEquals(List.of("extraordinarily", "long"), LineWrap.prose("extraordinarily long", CHARS, 5));
	}

	@Test
	void editableKeepsHardBreaksAndEmptyLines() {
		List<LineWrap.Line> lines = LineWrap.editable("one\n\ntwo", CHARS, 10);
		assertEquals(List.of("one", "", "two"), texts(lines));
		assertEquals(0, lines.get(0).start());
		assertEquals(3, lines.get(0).end());
		assertEquals(4, lines.get(1).start());
		assertEquals(5, lines.get(2).start());
		assertEquals(8, lines.get(2).end());
	}

	@Test
	void editableWrapsOnSpacesAndRecordsRanges() {
		List<LineWrap.Line> lines = LineWrap.editable("the quick brown fox", CHARS, 9);
		assertEquals(List.of("the quick", "brown fox"), texts(lines));
		assertEquals(10, lines.get(1).start());
		assertEquals(19, lines.get(1).end());
	}

	@Test
	void editableCutsAWordWiderThanTheBox() {
		List<LineWrap.Line> lines = LineWrap.editable("abcdefghij kl", CHARS, 4);
		assertEquals(List.of("abcd", "efgh", "ij", "kl"), texts(lines));
		assertEquals(4, lines.get(1).start());
		assertEquals(11, lines.get(3).start());
	}

	@Test
	void editableAlwaysHasALastLineForTheCaret() {
		List<LineWrap.Line> lines = LineWrap.editable("", CHARS, 4);
		assertEquals(List.of(""), texts(lines));
		lines = LineWrap.editable("ab\n", CHARS, 4);
		assertEquals(List.of("ab", ""), texts(lines));
		assertEquals(3, lines.get(1).start());
	}

	@Test
	void lineOfPutsTheCaretOnTheRightLine() {
		List<LineWrap.Line> lines = LineWrap.editable("the quick brown fox", CHARS, 9);
		assertEquals(0, LineWrap.lineOf(lines, 0));
		assertEquals(0, LineWrap.lineOf(lines, 9));
		assertEquals(1, LineWrap.lineOf(lines, 10));
		assertEquals(1, LineWrap.lineOf(lines, 19));
		List<LineWrap.Line> cut = LineWrap.editable("abcdefgh", CHARS, 4);
		assertEquals(1, LineWrap.lineOf(cut, 4));
		assertEquals(0, LineWrap.lineOf(cut, 3));
	}

	@Test
	void visibleStartScrollsASingleLineToTheCaret() {
		assertEquals(0, LineWrap.visibleStart("short", 5, CHARS, 10));
		assertEquals(4, LineWrap.visibleStart("abcdefghij", 10, CHARS, 6));
		assertEquals(0, LineWrap.visibleStart("abcdefghij", 3, CHARS, 6));
		assertEquals(2, LineWrap.visibleStart("abcdefghij", 8, CHARS, 6));
	}

	@Test
	void indexAtPicksTheNearestBoundary() {
		assertEquals(0, LineWrap.indexAt("abcd", 0.4, CHARS));
		assertEquals(1, LineWrap.indexAt("abcd", 0.6, CHARS));
		assertEquals(2, LineWrap.indexAt("abcd", 2, CHARS));
		assertEquals(4, LineWrap.indexAt("abcd", 99, CHARS));
		assertEquals(0, LineWrap.indexAt("", 5, CHARS));
	}

	@Test
	void verticalMovesKeepTheColumn() {
		List<LineWrap.Line> lines = LineWrap.editable("abcdef\nxy\nabcdef", CHARS, 10);
		assertEquals(7 + 2, LineWrap.moveVertically(lines, 4, 1, CHARS));
		assertEquals(10 + 2, LineWrap.moveVertically(lines, 9, 1, CHARS));
		assertEquals(7 + 2, LineWrap.moveVertically(lines, 15, -1, CHARS));
	}

	@Test
	void verticalMovesOffTheEdgesGoToTheEnds() {
		List<LineWrap.Line> lines = LineWrap.editable("abc\ndef", CHARS, 10);
		assertEquals(0, LineWrap.moveVertically(lines, 2, -1, CHARS));
		assertEquals(7, LineWrap.moveVertically(lines, 5, 1, CHARS));
	}
}
