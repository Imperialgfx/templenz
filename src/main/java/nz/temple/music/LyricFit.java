package nz.temple.music;

public final class LyricFit {
	private LyricFit() {
	}

	public record Box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
	}

	public record Panel(double x, double y, double z, double ax, double az, double w, double h, double t) {
		public double reachX() {
			return w / 2 * Math.abs(ax) + t / 2 * Math.abs(az);
		}

		public double reachZ() {
			return w / 2 * Math.abs(az) + t / 2 * Math.abs(ax);
		}
	}

	public static boolean overlaps(Panel p, Box b) {
		if (b.maxY() <= p.y() || b.minY() >= p.y() + p.h()) {
			return false;
		}
		double hw = p.w() / 2;
		double ht = p.t() / 2;
		double nx = -p.az();
		double nz = p.ax();
		double bhx = (b.maxX() - b.minX()) / 2;
		double bhz = (b.maxZ() - b.minZ()) / 2;
		double dx = (b.minX() + b.maxX()) / 2 - p.x();
		double dz = (b.minZ() + b.maxZ()) / 2 - p.z();
		if (Math.abs(dx) >= bhx + p.reachX()) {
			return false;
		}
		if (Math.abs(dz) >= bhz + p.reachZ()) {
			return false;
		}
		if (Math.abs(dx * p.ax() + dz * p.az()) >= hw + bhx * Math.abs(p.ax()) + bhz * Math.abs(p.az())) {
			return false;
		}
		return Math.abs(dx * nx + dz * nz) < ht + bhx * Math.abs(nx) + bhz * Math.abs(nz);
	}

	public static int splitPoint(float[] widths, float space) {
		if (widths.length < 2) {
			return -1;
		}
		float total = 0;
		for (float w : widths) {
			total += w;
		}
		total += space * (widths.length - 1);
		int best = 1;
		float bestWidest = Float.MAX_VALUE;
		float first = 0;
		for (int i = 1; i < widths.length; i++) {
			first += widths[i - 1] + (i > 1 ? space : 0);
			float second = total - first - space;
			float widest = Math.max(first, second);
			if (widest < bestWidest) {
				bestWidest = widest;
				best = i;
			}
		}
		return best;
	}

	public static float rowWidth(float[] widths, float space, int from, int to) {
		float w = 0;
		for (int i = from; i < to; i++) {
			w += widths[i] + (i > from ? space : 0);
		}
		return w;
	}
}
