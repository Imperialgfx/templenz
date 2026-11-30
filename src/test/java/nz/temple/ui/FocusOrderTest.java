package nz.temple.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FocusOrderTest {
	private static FocusOrder<String> sample() {
		FocusOrder<String> f = new FocusOrder<>();
		f.begin();
		f.add("a1", 0);
		f.add("a2", 0);
		f.add("a3", 0);
		f.add("b1", 1);
		f.add("b2", 1);
		f.add("s1", 9);
		return f;
	}

	@Test
	void tabWalksEveryRowAndWraps() {
		FocusOrder<String> f = sample();
		assertNull(f.focused());
		assertTrue(f.step(1));
		assertEquals("a1", f.focused());
		for (int i = 0; i < 5; i++) {
			f.step(1);
		}
		assertEquals("s1", f.focused());
		f.step(1);
		assertEquals("a1", f.focused());
		f.step(-1);
		assertEquals("s1", f.focused());
	}

	@Test
	void firstShiftTabFocusesTheLastRow() {
		FocusOrder<String> f = sample();
		f.step(-1);
		assertEquals("s1", f.focused());
	}

	@Test
	void upAndDownStayInTheGroupAndStopAtTheEnds() {
		FocusOrder<String> f = sample();
		f.focus("a2");
		f.stepInGroup(1);
		assertEquals("a3", f.focused());
		f.stepInGroup(1);
		assertEquals("a3", f.focused());
		f.stepInGroup(-1);
		f.stepInGroup(-1);
		f.stepInGroup(-1);
		assertEquals("a1", f.focused());
	}

	@Test
	void leftAndRightKeepThePositionAndClamp() {
		FocusOrder<String> f = sample();
		f.focus("a3");
		f.stepGroup(1);
		assertEquals("b2", f.focused());
		f.stepGroup(1);
		assertEquals("s1", f.focused());
		f.stepGroup(1);
		assertEquals("a1", f.focused());
		f.focus("b2");
		f.stepGroup(-1);
		assertEquals("a2", f.focused());
	}

	@Test
	void homeAndEndGoToTheEdgesOfTheGroup() {
		FocusOrder<String> f = sample();
		f.focus("b1");
		f.edge(true);
		assertEquals("b2", f.focused());
		f.edge(false);
		assertEquals("b1", f.focused());
	}

	@Test
	void groupsAreOrderedByRankNotByWhenTheyWereDrawn() {
		FocusOrder<String> f = new FocusOrder<>();
		f.begin();
		f.add("b1", 1);
		f.add("a1", 0);
		f.step(1);
		assertEquals("a1", f.focused());
		f.step(1);
		assertEquals("b1", f.focused());
	}

	@Test
	void theFocusSurvivesAFrameAndHidesOnClick() {
		FocusOrder<String> f = sample();
		f.focus("a2");
		assertTrue(f.isFocused("a2"));
		f.begin();
		f.add("a1", 0);
		f.add("a2", 0);
		assertTrue(f.isFocused("a2"));
		f.begin();
		assertNull(f.reveal());
		f.hide();
		assertFalse(f.isFocused("a2"));
		assertFalse(f.visible());
	}

	@Test
	void aRowThatIsGoneStartsOverFromTheTop() {
		FocusOrder<String> f = sample();
		f.focus("zz");
		f.step(1);
		assertEquals("a1", f.focused());
	}

	@Test
	void movingAsksForTheNextFrameToScrollTheRowIntoView() {
		FocusOrder<String> f = sample();
		f.focus("a1");
		assertNull(f.reveal());
		f.begin();
		assertEquals("a1", f.reveal());
		f.add("a1", 0);
		f.add("a2", 0);
		f.stepInGroup(1);
		f.begin();
		assertEquals("a2", f.reveal());
		f.begin();
		assertNull(f.reveal());
	}

	@Test
	void theFocusedRowKnowsItsGroup() {
		FocusOrder<String> f = sample();
		assertEquals(Integer.MIN_VALUE, f.focusedGroup());
		f.focus("b2");
		assertEquals(1, f.focusedGroup());
		f.focus("gone");
		assertEquals(Integer.MIN_VALUE, f.focusedGroup());
	}

	@Test
	void manyRowsGrowTheBuffers() {
		FocusOrder<Integer> f = new FocusOrder<>();
		f.begin();
		for (int i = 0; i < 300; i++) {
			f.add(i, i / 100);
		}
		f.focus(250);
		f.stepGroup(-1);
		assertEquals(150, f.focused());
		f.edge(true);
		assertEquals(199, f.focused());
	}
}
