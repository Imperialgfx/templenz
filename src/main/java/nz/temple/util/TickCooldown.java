package nz.temple.util;

public final class TickCooldown {
	private int left;

	public void start(int ticks) {
		left = Math.max(0, ticks);
	}

	public void startMillis(double millis) {
		start(ticks(millis));
	}

	public void tick() {
		if (left > 0) {
			left--;
		}
	}

	public boolean ready() {
		return left <= 0;
	}

	public boolean waiting() {
		if (left > 0) {
			left--;
			return true;
		}
		return false;
	}

	public int left() {
		return left;
	}

	public void clear() {
		left = 0;
	}

	public static int ticks(double millis) {
		return millis <= 0 ? 0 : (int) Math.ceil(millis / 50.0);
	}
}
