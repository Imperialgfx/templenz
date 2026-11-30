package nz.temple.ui;

public final class TimeAgo {
	private TimeAgo() {
	}

	public static String of(long epochSeconds) {
		return of(epochSeconds, System.currentTimeMillis() / 1000);
	}

	public static String of(long epochSeconds, long nowSeconds) {
		long s = Math.max(0, nowSeconds - epochSeconds);
		if (s < 60) {
			return "just now";
		}
		if (s < 3600) {
			return s / 60 + " min ago";
		}
		if (s < 86400) {
			return s / 3600 + " h ago";
		}
		if (s < 86400L * 30) {
			return s / 86400 + " d ago";
		}
		return s / (86400L * 30) + " mo ago";
	}
}
