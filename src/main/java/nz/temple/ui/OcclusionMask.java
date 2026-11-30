package nz.temple.ui;

import java.util.ArrayList;
import java.util.List;

public final class OcclusionMask {
	private final List<float[]> occluders = new ArrayList<>();

	public void clear() {
		occluders.clear();
	}

	public void add(float[] rect) {
		if (rect != null) {
			occluders.add(rect);
		}
	}

	public void remove(float[] rect) {
		if (rect != null) {
			occluders.remove(rect);
		}
	}

	public boolean isEmpty() {
		return occluders.isEmpty();
	}

	public boolean occluded(float x0, float y0, float x1, float y1) {
		for (float[] o : occluders) {
			if (x0 < o[2] && o[0] < x1 && y0 < o[3] && o[1] < y1) {
				return true;
			}
		}
		return false;
	}

	public boolean cuts(float x0, float y0, float x1, float y1) {
		return !occluders.isEmpty() && occluded(x0, y0, x1, y1);
	}

	private List<float[]> pieces = new ArrayList<>();
	private List<float[]> piecesSpare = new ArrayList<>();

	public List<float[]> visiblePieces(float x0, float y0, float x1, float y1) {
		List<float[]> pieces = this.pieces;
		List<float[]> spare = piecesSpare;
		pieces.clear();
		pieces.add(new float[] {x0, y0, x1, y1});
		for (float[] o : occluders) {
			List<float[]> next = spare;
			next.clear();
			for (float[] p : pieces) {
				if (!(p[0] < o[2] && o[0] < p[2] && p[1] < o[3] && o[1] < p[3])) {
					next.add(p);
					continue;
				}
				if (p[1] < o[1]) {
					next.add(new float[] {p[0], p[1], p[2], o[1]});
				}
				if (o[3] < p[3]) {
					next.add(new float[] {p[0], o[3], p[2], p[3]});
				}
				float my0 = Math.max(p[1], o[1]);
				float my1 = Math.min(p[3], o[3]);
				if (p[0] < o[0]) {
					next.add(new float[] {p[0], my0, o[0], my1});
				}
				if (o[2] < p[2]) {
					next.add(new float[] {o[2], my0, p[2], my1});
				}
			}
			spare = pieces;
			pieces = next;
		}
		this.pieces = pieces;
		piecesSpare = spare;
		return pieces;
	}

	public static boolean sliver(float[] piece) {
		return piece[2] - piece[0] < 0.05f || piece[3] - piece[1] < 0.05f;
	}
}
