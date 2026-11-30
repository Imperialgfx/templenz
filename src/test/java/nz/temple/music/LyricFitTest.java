package nz.temple.music;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LyricFitTest {
	private static LyricFit.Box block(int x, int y, int z) {
		return new LyricFit.Box(x, y, z, x + 1, y + 1, z + 1);
	}

	@Test
	void aLineAlongXHitsABlockAtItsEndButNotOneBeyondIt() {
		LyricFit.Panel p = new LyricFit.Panel(0, 64, 0.5, 1, 0, 6, 1, 0.2);
		assertTrue(LyricFit.overlaps(p, block(2, 64, 0)), "the block under the line's right end");
		assertTrue(LyricFit.overlaps(p, block(-3, 64, 0)), "the block under the left end");
		assertFalse(LyricFit.overlaps(p, block(3, 64, 0)), "a block that only touches the end");
		assertFalse(LyricFit.overlaps(p, block(0, 64, 1)), "a block beside the line, not in it");
	}

	@Test
	void standingOnTheGroundIsClearButSinkingIntoItIsNot() {
		LyricFit.Panel onTop = new LyricFit.Panel(0.5, 65, 0.5, 1, 0, 2, 1, 0.2);
		assertFalse(LyricFit.overlaps(onTop, block(0, 64, 0)));
		LyricFit.Panel sunk = new LyricFit.Panel(0.5, 64.9, 0.5, 1, 0, 2, 1, 0.2);
		assertTrue(LyricFit.overlaps(sunk, block(0, 64, 0)));
		LyricFit.Panel above = new LyricFit.Panel(0.5, 66.5, 0.5, 1, 0, 2, 1, 0.2);
		assertFalse(LyricFit.overlaps(above, block(0, 65, 0)), "a line that starts above a block's top");
	}

	@Test
	void aDiagonalLineIsTestedExactlyNotByItsBoundingBox() {
		double r = Math.sqrt(0.5);
		LyricFit.Panel p = new LyricFit.Panel(0, 64, 0, r, r, 8, 1, 0.1);
		assertTrue(LyricFit.overlaps(p, block(1, 64, 1)), "on the diagonal");
		assertFalse(LyricFit.overlaps(p, block(2, 64, -3)), "a corner the bounding box covers and the line does not");
		assertFalse(LyricFit.overlaps(p, block(-3, 64, 2)));
	}

	@Test
	void thinShapesLikePanesAndBarsAreCaught() {
		LyricFit.Panel p = new LyricFit.Panel(0, 64, 0.5, 1, 0, 6, 1, 0.2);
		LyricFit.Box pane = new LyricFit.Box(1.4375, 64, 0, 1.5625, 65, 1);
		assertTrue(LyricFit.overlaps(p, pane));
	}

	@Test
	void splitsSoTheWiderRowIsAsNarrowAsPossible() {
		float[] w = {1, 2, 5, 2, 2};
		int split = LyricFit.splitPoint(w, 1);
		float first = LyricFit.rowWidth(w, 1, 0, split);
		float second = LyricFit.rowWidth(w, 1, split, w.length);
		for (int i = 1; i < w.length; i++) {
			float widest = Math.max(LyricFit.rowWidth(w, 1, 0, i), LyricFit.rowWidth(w, 1, i, w.length));
			assertTrue(Math.max(first, second) <= widest, "break at " + split + " beats break at " + i);
		}
		assertEquals(-1, LyricFit.splitPoint(new float[] {4}, 1), "one word cannot be split");
	}
}
