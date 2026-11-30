package nz.temple.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextBufferTest {
	@Test
	void insertsAtTheCaretAndMovesIt() {
		TextBuffer b = new TextBuffer(100);
		b.insert("helo");
		b.left();
		b.insert("l");
		assertEquals("hello", b.text());
		assertEquals(4, b.caret());
		b.end();
		b.insert(" world");
		assertEquals("hello world", b.text());
		b.home();
		assertEquals("", b.beforeCaret());
		assertEquals("hello world", b.afterCaret());
	}

	@Test
	void backspaceAndDeleteWorkOnEitherSideOfTheCaret() {
		TextBuffer b = new TextBuffer(100);
		b.set("abcdef");
		b.moveTo(3);
		assertTrue(b.backspace());
		assertEquals("abdef", b.text());
		assertEquals(2, b.caret());
		assertTrue(b.delete());
		assertEquals("abef", b.text());
		assertEquals(2, b.caret());
		b.home();
		assertFalse(b.backspace());
		b.end();
		assertFalse(b.delete());
	}

	@Test
	void wordMovesAndWordBackspace() {
		TextBuffer b = new TextBuffer(100);
		b.set("one two  three");
		b.wordLeft();
		assertEquals(9, b.caret());
		b.wordLeft();
		assertEquals(4, b.caret());
		b.wordRight();
		assertEquals(7, b.caret());
		b.end();
		assertTrue(b.backspaceWord());
		assertEquals("one two  ", b.text());
		assertTrue(b.backspaceWord());
		assertEquals("one ", b.text());
		assertEquals(4, b.caret());
	}

	@Test
	void tidiesControlCharactersAndRespectsTheLimit() {
		TextBuffer b = new TextBuffer(8);
		assertTrue(b.insert("a\r\tb\nc"));
		assertEquals("a b c", b.text());
		TextBuffer multi = new TextBuffer(8);
		multi.insert("a\nb", true);
		assertEquals("a\nb", multi.text());
		assertTrue(b.insert("12345"));
		assertEquals("a b c123", b.text());
		assertFalse(b.insert("x"));
		assertEquals(8, b.caret());
	}

	@Test
	void sharesABuilderAndClampsTheCaretToItsLength() {
		StringBuilder shared = new StringBuilder("abc");
		TextBuffer b = new TextBuffer(shared, 100);
		b.end();
		shared.setLength(1);
		assertEquals(1, b.caret());
		b.insert("z");
		assertEquals("az", shared.toString());
	}

	@Test
	void deleteWordRemovesTheWordAfterTheCaret() {
		TextBuffer b = new TextBuffer(40);
		b.set("one two  three");
		b.home();
		assertTrue(b.deleteWord());
		assertEquals(" two  three", b.text());
		assertEquals(0, b.caret());
		b.moveTo(4);
		assertTrue(b.deleteWord());
		assertEquals(" two", b.text());
		assertFalse(b.deleteWord());
	}
}
