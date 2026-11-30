package nz.temple.ui;

import org.junit.jupiter.api.Test;

import java.util.function.ToDoubleFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldViewTest {
	private static final ToDoubleFunction<String> CHARS = String::length;

	@Test
	void textThatFitsIsShownWhole() {
		FieldView view = new FieldView();
		FieldView.Window w = view.follow("hello", 5, CHARS, 8);
		assertEquals("hello", w.text());
		assertEquals(5, w.caret());
	}

	@Test
	void caretAtTheEndShowsTheTailWithALeadingEllipsis() {
		FieldView view = new FieldView();
		FieldView.Window w = view.follow("abcdefghij", 10, CHARS, 6);
		assertEquals("…fghij", w.text());
		assertEquals(6, w.caret());
		assertEquals(10, w.sourceIndex(w.caret()));
	}

	@Test
	void movingLeftInsideTheViewDoesNotScroll() {
		FieldView view = new FieldView();
		view.follow("abcdefghij", 10, CHARS, 6);
		FieldView.Window w = view.follow("abcdefghij", 8, CHARS, 6);
		assertEquals("…fghij", w.text());
		assertEquals(4, w.caret());
		assertEquals(8, w.sourceIndex(w.caret()));
	}

	@Test
	void textBeyondTheCaretIsCutWithATrailingEllipsis() {
		FieldView view = new FieldView();
		FieldView.Window w = view.follow("abcdefghij", 6, CHARS, 6);
		assertEquals("…cdef…", w.text());
		assertEquals(5, w.caret());
		assertEquals(6, w.sourceIndex(w.caret()));
	}

	@Test
	void movingLeftOutOfViewBringsContext() {
		FieldView view = new FieldView();
		view.follow("abcdefghij", 10, CHARS, 6);
		FieldView.Window w = view.follow("abcdefghij", 2, CHARS, 6);
		assertEquals("abcde…", w.text());
		assertEquals(2, w.caret());
	}

	@Test
	void homeAndEndShowTheRightEnds() {
		FieldView view = new FieldView();
		assertEquals("…fghij", view.follow("abcdefghij", 10, CHARS, 6).text());
		assertEquals("abcde…", view.follow("abcdefghij", 0, CHARS, 6).text());
		assertEquals("…fghij", view.follow("abcdefghij", 10, CHARS, 6).text());
	}

	@Test
	void everyWindowFitsAndKeepsTheCaretOnTheRightCharacter() {
		String text = "the quick brown fox jumps";
		for (double maxW : new double[] {4, 6, 9, 14}) {
			FieldView view = new FieldView();
			for (int step = 0; step <= 2 * text.length(); step++) {
				int caret = step <= text.length() ? step : 2 * text.length() - step;
				FieldView.Window w = view.follow(text, caret, CHARS, maxW);
				assertTrue(w.text().length() <= maxW, "width " + maxW + " caret " + caret + " shows " + w.text());
				assertEquals(caret, w.sourceIndex(w.caret()), "width " + maxW + " caret " + caret);
			}
		}
	}

	@Test
	void linesScrollOnlyAtTheEdges() {
		FieldView view = new FieldView();
		assertEquals(2, view.firstLine(5, 3, 4));
		assertEquals(2, view.firstLine(5, 3, 3));
		assertEquals(2, view.firstLine(5, 3, 2));
		assertEquals(1, view.firstLine(5, 3, 1));
		assertEquals(0, view.firstLine(2, 3, 1));
	}
}
