package nz.temple.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OcclusionMaskTest {
	@Test
	void anUncoveredBoxIsNotCut() {
		OcclusionMask mask = new OcclusionMask();
		assertFalse(mask.cuts(0, 0, 10, 10));
		mask.add(new float[] {20, 20, 30, 30});
		assertFalse(mask.occluded(0, 0, 10, 10));
		assertFalse(mask.cuts(0, 0, 10, 10));
		assertTrue(mask.occluded(15, 15, 25, 25));
		List<float[]> pieces = mask.visiblePieces(0, 0, 10, 10);
		assertEquals(1, pieces.size());
		assertArrayEquals(new float[] {0, 0, 10, 10}, pieces.get(0));
	}

	@Test
	void aCoveredMiddleLeavesFourPieces() {
		OcclusionMask mask = new OcclusionMask();
		mask.add(new float[] {4, 4, 6, 6});
		List<float[]> pieces = mask.visiblePieces(0, 0, 10, 10);
		assertEquals(4, pieces.size());
		assertArrayEquals(new float[] {0, 0, 10, 4}, pieces.get(0));
		assertArrayEquals(new float[] {0, 6, 10, 10}, pieces.get(1));
		assertArrayEquals(new float[] {0, 4, 4, 6}, pieces.get(2));
		assertArrayEquals(new float[] {6, 4, 10, 6}, pieces.get(3));
	}

	@Test
	void aFullyCoveredBoxHasNoPiecesAndRemovalRestoresIt() {
		OcclusionMask mask = new OcclusionMask();
		float[] window = {0, 0, 10, 10};
		mask.add(window);
		assertTrue(mask.visiblePieces(2, 2, 8, 8).isEmpty());
		mask.remove(window);
		assertTrue(mask.isEmpty());
		assertEquals(1, mask.visiblePieces(2, 2, 8, 8).size());
	}

	@Test
	void twoOccludersCutInTurn() {
		OcclusionMask mask = new OcclusionMask();
		mask.add(new float[] {0, 0, 5, 10});
		mask.add(new float[] {5, 0, 10, 5});
		List<float[]> pieces = mask.visiblePieces(0, 0, 10, 10);
		assertEquals(1, pieces.size());
		assertArrayEquals(new float[] {5, 5, 10, 10}, pieces.get(0));
	}

	@Test
	void sliversAreKeptByTheMaskAndReportedForCallersThatClip() {
		OcclusionMask mask = new OcclusionMask();
		mask.add(new float[] {0, 0, 9.98f, 10});
		List<float[]> pieces = mask.visiblePieces(0, 0, 10, 10);
		assertEquals(1, pieces.size());
		assertTrue(OcclusionMask.sliver(pieces.get(0)));
		assertFalse(OcclusionMask.sliver(new float[] {0, 0, 1, 1}));
	}
}
