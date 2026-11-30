package nz.temple.ui;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class TextSwapTest {
	private static final String NAME = "ttpg";

	private static Function<String, TextSwap> hide(String alias) {
		return s -> TextSwap.of(s, TextSwap.occurrences(s, NAME, alias));
	}

	private interface Reader {
		boolean accept(int position, int codepoint);
	}

	private static boolean iterate(String text, int offset, Reader reader, Function<String, TextSwap> swaps) {
		TextSwap swap = swaps.apply(text);
		if (swap == null) {
			return walk(text, offset, reader);
		}
		TextSwap.Forward forward = swap.forward();
		return walk(swap.text(), swap.toText(offset), (p, cp) -> reader.accept(forward.position(p, Character.charCount(cp)), cp));
	}

	private static boolean walk(String text, int offset, Reader reader) {
		for (int i = offset; i < text.length(); i++) {
			int cp = text.codePointAt(i);
			if (!reader.accept(i, cp)) {
				return false;
			}
			i += Character.charCount(cp) - 1;
		}
		return true;
	}

	private static void iterateBackwards(String text, Reader reader, Function<String, TextSwap> swaps) {
		TextSwap swap = swaps.apply(text);
		String walked = swap == null ? text : swap.text();
		for (int i = walked.length() - 1; i >= 0; i--) {
			int cp = walked.codePointBefore(i + 1);
			int chars = Character.charCount(cp);
			i -= chars - 1;
			if (!reader.accept(swap == null ? i : swap.backward(i, chars), cp)) {
				return;
			}
		}
	}

	private static String head(String text, int width, Function<String, TextSwap> swaps) {
		int[] left = {width};
		int[] end = {0};
		iterate(text, 0, (p, cp) -> {
			if (--left[0] >= 0) {
				end[0] = p + Character.charCount(cp);
				return true;
			}
			return false;
		}, swaps);
		return text.substring(0, end[0]);
	}

	private static String tail(String text, int width, Function<String, TextSwap> swaps) {
		int[] used = {0};
		int[] start = {text.length()};
		iterateBackwards(text, (p, cp) -> {
			if (++used[0] > width) {
				return false;
			}
			start[0] = p;
			return true;
		}, swaps);
		return text.substring(start[0]);
	}

	private static final class LineBreaker implements Reader {
		private final int maxWidth;
		private int lineBreak = -1;
		private int lastSpace = -1;
		private boolean hadNonZeroWidthChar;
		private int width;
		private int nextChar;

		LineBreaker(int maxWidth) {
			this.maxWidth = maxWidth;
		}

		@Override
		public boolean accept(int position, int codepoint) {
			switch (codepoint) {
				case '\n':
					lineBreak = position;
					return false;
				case ' ':
					lastSpace = position;
				default:
					width++;
					if (hadNonZeroWidthChar && width > maxWidth) {
						lineBreak = lastSpace != -1 ? lastSpace : position;
						return false;
					}
					hadNonZeroWidthChar = true;
					nextChar = position + Character.charCount(codepoint);
					return true;
			}
		}

		int split() {
			return lineBreak != -1 ? lineBreak : nextChar;
		}
	}

	private static List<String> lines(String text, int width, Function<String, TextSwap> swaps, List<Integer> cuts) {
		List<String> lines = new ArrayList<>();
		int start = 0;
		for (int guard = 0; start < text.length(); guard++) {
			if (guard > text.length() + 1) {
				fail("line breaking made no progress at " + start + " of \"" + text + "\" (width " + width + ")");
			}
			LineBreaker breaker = new LineBreaker(width);
			if (iterate(text, start, breaker, swaps)) {
				lines.add(text.substring(start));
				break;
			}
			int k = breaker.split();
			assertTrue(k > start && k <= text.length(), "split " + k + " outside (" + start + ", " + text.length() + "]");
			lines.add(text.substring(start, k));
			cuts.add(k);
			char c = text.charAt(k);
			start = c == ' ' || c == '\n' ? k + 1 : k;
		}
		return lines;
	}

	private static boolean splitsName(String text, int at) {
		for (int i = text.indexOf(NAME); i >= 0; i = text.indexOf(NAME, i + NAME.length())) {
			if (at > i && at < i + NAME.length()) {
				return true;
			}
		}
		return false;
	}

	@Test
	void chatBoxWithANameShorterThanTheAliasNoLongerCutsPastItsEnd() {
		String typed = "/give ttpg d";
		Function<String, TextSwap> swaps = hide("Streamer1");
		assertEquals("/give Streamer1 d", swaps.apply(typed).text());
		assertEquals(typed, head(typed, 320, swaps));
		for (int w = 0; w <= 20; w++) {
			String shown = head(typed, w, swaps);
			assertTrue(typed.startsWith(shown));
			assertTrue(!splitsName(typed, shown.length()) || shown.endsWith("/give t"), "head \"" + shown + "\" at width " + w);
		}
	}

	@Test
	void headKeepsTheWholeNameWhenTheAliasFitsAndNoneOfItWhenNothingDoes() {
		Function<String, TextSwap> swaps = hide("Streamer1");
		String text = "hi ttpg!";
		assertEquals("hi ", head(text, 3, swaps));
		assertEquals("hi ttpg", head(text, 12, swaps));
		assertEquals("hi ttpg!", head(text, 13, swaps));
		for (int w = 5; w < 12; w++) {
			assertEquals("hi ttpg", head(text, w, swaps));
		}
		assertEquals("hi t", head(text, 4, swaps));
	}

	@Test
	void tailTakesTheNameWholeOrNotAtAll() {
		Function<String, TextSwap> swaps = hide("Streamer1");
		String text = "/msg ttpg yo";
		for (int w = 0; w <= 20; w++) {
			String shown = tail(text, w, swaps);
			assertTrue(text.endsWith(shown));
			assertTrue(!splitsName(text, text.length() - shown.length()), "tail \"" + shown + "\" at width " + w);
		}
		assertEquals(" yo", tail(text, 3, swaps));
		assertEquals("ttpg yo", tail(text, 4, swaps));
	}

	@Test
	void lineBreakingAlwaysMovesOnAndKeepsTheNameOnOneLine() {
		String[] texts = {"ttpg", "ttpg says hello to everyone here", "hello there ttpg", "a ttpg b ttpg c", "xxttpgxx", "<ttpg> hi ttpg"};
		String[] aliases = {"P", "Player", "Streamer1", "Cool Guy", "A B C D", "ttpg2", "Guy😀"};
		for (String alias : aliases) {
			Function<String, TextSwap> swaps = hide(alias);
			for (String text : texts) {
				for (int w = 0; w <= 40; w++) {
					List<Integer> cuts = new ArrayList<>();
					List<String> lines = lines(text, w, swaps, cuts);
					assertEquals(text.replace(" ", ""), String.join("", lines).replace(" ", ""), "lines lost text");
					if (w >= alias.length() + 2) {
						for (int cut : cuts) {
							assertTrue(!splitsName(text, cut), "\"" + text + "\" with \"" + alias + "\" at width " + w + ": " + lines);
						}
					}
				}
			}
		}
	}

	@Test
	void everyReportedPositionIsInsideTheOriginal() {
		String[] aliases = {"", "P", "Streamer1", "Cool Guy", "😀", "a😀b😀"};
		for (String alias : aliases) {
			for (String text : new String[]{"ttpg", "ttpgttpg", "x ttpg y", "😀ttpg😀"}) {
				TextSwap swap = hide(alias).apply(text);
				if (swap == null) {
					continue;
				}
				for (int offset = 0; offset <= text.length(); offset++) {
					TextSwap.Forward forward = swap.forward();
					walk(swap.text(), swap.toText(offset), (p, cp) -> {
						int at = forward.position(p, Character.charCount(cp));
						assertTrue(at >= 0 && at + Character.charCount(cp) <= text.length(), at + " in \"" + text + "\"");
						return true;
					});
				}
			}
		}
	}

	@Test
	void offsetsInsideAReplacedRangeSkipItsRest() {
		TextSwap swap = hide("Streamer1").apply("ab ttpg cd");
		assertNotNull(swap);
		assertEquals(0, swap.toText(0));
		assertEquals(3, swap.toText(3));
		assertEquals(12, swap.toText(4));
		assertEquals(12, swap.toText(7));
		assertEquals(13, swap.toText(8));
		assertEquals(swap.text().length(), swap.toText(99));
	}

	@Test
	void earlierEditsWinAndNoOpEditsAreDropped() {
		TextSwap swap = TextSwap.of("ttpg12 $5", List.of(new TextSwap.Edit(0, 4, "Player"), new TextSwap.Edit(2, 6, "999B"),
				new TextSwap.Edit(8, 9, "1B")));
		assertNotNull(swap);
		assertEquals("Player12 $1B", swap.text());
		assertNull(TextSwap.of("ttpg", List.of(new TextSwap.Edit(0, 4, "ttpg"))));
		assertNull(TextSwap.of("ttpg", TextSwap.occurrences("ttpg", "zz", "x")));
		assertEquals("Player and Player", TextSwap.of("ttpg and ttpg", TextSwap.occurrences("ttpg and ttpg", NAME, "Player")).text());
	}
}
