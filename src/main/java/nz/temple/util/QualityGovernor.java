package nz.temple.util;

import java.util.Arrays;

public final class QualityGovernor {
	public static final int POTATO = 0;
	public static final int LOW = 1;
	public static final int MEDIUM = 2;
	public static final int HIGH = 3;

	static final long SECOND = 1_000_000_000L;
	static final long SETTLE = 750_000_000L;
	static final long MAX_FRAME = 250_000_000L;
	static final double SLOW = 0.92;
	static final double HOLDS = 0.97;
	static final double ROOM = 1.3;
	static final double HELPED = 1.08;
	static final double CLEAR_GAIN = 1.25;
	static final long MEMORY = 120 * SECOND;
	static final long FIRST_PROBE = 20 * SECOND;
	static final long MAX_PROBE = 600 * SECOND;
	static final long FIRST_BLOCK = 60 * SECOND;
	static final long MAX_BLOCK = 480 * SECOND;

	private enum Check { NONE, DOWN, UP, RETRY }

	private int level;
	private long windowStart = -1;
	private int windowFrames;
	private long windowNanos;
	private long settleUntil;
	private int slowWindows;
	private long holdingSince = -1;
	private double prevFps;
	private long levelSince;

	private Check check = Check.NONE;
	private int before;
	private double fpsBefore;
	private int targetBefore;
	private int checkWindows;
	private double checkSum;
	private int checkSlow;

	private long downBlockedUntil;
	private int downFailures;
	private long probeDelay = FIRST_PROBE;
	private long nextProbeAt;
	private double lastFps;

	private final double[] seen = new double[HIGH + 1];
	private final long[] seenAt = new long[HIGH + 1];

	public QualityGovernor(int start) {
		level = clamp(start);
	}

	public int level() {
		return level;
	}

	public double lastFps() {
		return lastFps;
	}

	public void reset(long now) {
		windowStart = -1;
		slowWindows = 0;
		holdingSince = -1;
		prevFps = 0;
		levelSince = now;
		settleUntil = now + SETTLE;
		Arrays.fill(seen, 0);
		if (check != Check.NONE) {
			check = Check.NONE;
		}
	}

	public void force(int to, long now) {
		level = clamp(to);
		check = Check.NONE;
		reset(now);
	}

	public boolean frame(long now, long frameNanos, int targetFps) {
		if (now < settleUntil || frameNanos <= 0 || targetFps <= 0) {
			windowStart = -1;
			return false;
		}
		if (windowStart < 0) {
			windowStart = now;
			windowFrames = 0;
			windowNanos = 0;
			return false;
		}
		windowFrames++;
		windowNanos += Math.min(frameNanos, MAX_FRAME);
		if (now - windowStart < SECOND || windowNanos <= 0) {
			return false;
		}
		double fps = windowFrames * (double) SECOND / windowNanos;
		windowStart = now;
		windowFrames = 0;
		windowNanos = 0;
		lastFps = fps;
		return window(now, fps, targetFps);
	}

	private boolean window(long now, double fps, int target) {
		switch (check) {
			case DOWN -> {
				checkSum += fps;
				if (++checkWindows < 2) {
					return false;
				}
				double after = checkSum / checkWindows;
				check = Check.NONE;
				remember(level, after, now);
				if (after < fpsBefore * HELPED && after < targetBefore * HOLDS) {
					level = before;
					downFailures++;
					downBlockedUntil = now + Math.min(FIRST_BLOCK << Math.min(downFailures - 1, 4), MAX_BLOCK);
					changed(now);
					return true;
				}
				downFailures = 0;
				holdingSince = after >= target * HOLDS ? now : -1;
				return false;
			}
			case UP -> {
				checkSum += fps;
				checkWindows++;
				if (fps < Math.min(target, targetBefore) * SLOW) {
					checkSlow++;
				}
				if (checkSlow >= 2) {
					remember(level, checkSum / checkWindows, now);
					check = Check.NONE;
					level = before;
					probeDelay = Math.min(probeDelay * 2, MAX_PROBE);
					nextProbeAt = now + probeDelay;
					changed(now);
					return true;
				}
				if (checkWindows < 3) {
					return false;
				}
				remember(level, checkSum / checkWindows, now);
				check = Check.NONE;
				probeDelay = FIRST_PROBE;
				holdingSince = now;
				return false;
			}
			case RETRY -> {
				checkSum += fps;
				if (++checkWindows < 2) {
					return false;
				}
				double after = checkSum / checkWindows;
				check = Check.NONE;
				remember(level, after, now);
				probeDelay = Math.min(probeDelay * 2, MAX_PROBE);
				nextProbeAt = now + probeDelay;
				if (fpsBefore >= after * HELPED && after < targetBefore * HOLDS) {
					level = before;
					changed(now);
					return true;
				}
				holdingSince = after >= target * HOLDS ? now : -1;
				return false;
			}
			default -> {
			}
		}
		double pair = prevFps > 0 ? (prevFps + fps) / 2 : 0;
		prevFps = fps;
		if (pair > 0) {
			remember(level, pair, now);
		}
		slowWindows = fps < target * SLOW ? slowWindows + 1 : 0;
		if (slowWindows >= 2 && level > POTATO && now >= downBlockedUntil) {
			before = level;
			fpsBefore = pair;
			targetBefore = target;
			level--;
			start(Check.DOWN, now);
			return true;
		}
		if (fps < target * HOLDS) {
			holdingSince = -1;
			if (pair > 0 && level < HIGH && now >= nextProbeAt && now - levelSince >= probeDelay && !clearlyHelped(pair, now)) {
				before = level;
				fpsBefore = pair;
				targetBefore = target;
				level++;
				start(Check.RETRY, now);
				return true;
			}
			return false;
		}
		if (holdingSince < 0) {
			holdingSince = now;
			return false;
		}
		long held = now - holdingSince;
		boolean room = fps >= target * ROOM;
		if (level < HIGH && now >= nextProbeAt && held >= (room ? 3 * SECOND : probeDelay)) {
			before = level;
			targetBefore = target;
			level++;
			start(Check.UP, now);
			return true;
		}
		return false;
	}

	private boolean clearlyHelped(double fps, long now) {
		double above = seen[level + 1];
		return above > 0 && now - seenAt[level + 1] < MEMORY && fps >= above * CLEAR_GAIN;
	}

	private void remember(int at, double fps, long now) {
		seen[at] = fps;
		seenAt[at] = now;
	}

	private void start(Check kind, long now) {
		check = kind;
		checkWindows = 0;
		checkSum = 0;
		checkSlow = 0;
		changed(now);
	}

	private void changed(long now) {
		slowWindows = 0;
		holdingSince = -1;
		prevFps = 0;
		levelSince = now;
		windowStart = -1;
		settleUntil = now + SETTLE;
	}

	private static int clamp(int level) {
		return Math.max(POTATO, Math.min(HIGH, level));
	}
}
