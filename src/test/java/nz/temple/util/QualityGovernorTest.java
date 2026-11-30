package nz.temple.util;

import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.function.IntToDoubleFunction;
import java.util.function.IntUnaryOperator;

import static nz.temple.util.QualityGovernor.HIGH;
import static nz.temple.util.QualityGovernor.LOW;
import static nz.temple.util.QualityGovernor.MEDIUM;
import static nz.temple.util.QualityGovernor.POTATO;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QualityGovernorTest {
	private static final long S = QualityGovernor.SECOND;
	private static final double SPREAD = 0.035;

	private static final class Noise {
		private final Random random;
		private long segment = -1;
		private double factor = 1;

		Noise(long seed) {
			random = new Random(seed);
		}

		double at(long now) {
			long s = now / (S / 2);
			if (s != segment) {
				segment = s;
				factor = 1 + SPREAD * (2 * random.nextDouble() - 1);
			}
			return factor;
		}
	}

	private static long run(QualityGovernor g, long now, double seconds, int target, IntToDoubleFunction fps) {
		long end = now + (long) (seconds * S);
		while (now < end) {
			long frame = (long) (S / fps.applyAsDouble(g.level()));
			now += frame;
			g.frame(now, frame, target);
		}
		return now;
	}

	private static long run(QualityGovernor g, long now, double seconds, IntUnaryOperator target, IntToDoubleFunction fps, Noise noise) {
		long end = now + (long) (seconds * S);
		while (now < end) {
			int level = g.level();
			long frame = (long) (S / (fps.applyAsDouble(level) * (noise == null ? 1 : noise.at(now))));
			now += frame;
			g.frame(now, frame, target.applyAsInt(level));
		}
		return now;
	}

	@Test
	void fastMachineStaysHigh() {
		QualityGovernor g = new QualityGovernor(HIGH);
		run(g, 0, 120, 60, level -> 240);
		assertEquals(HIGH, g.level());
	}

	@Test
	void slowMachineStepsDownUntilItHoldsTheTarget() {
		QualityGovernor g = new QualityGovernor(HIGH);
		double[] rates = {90, 70, 45, 30};
		run(g, 0, 15, 60, level -> rates[level]);
		assertEquals(LOW, g.level());
	}

	@Test
	void sceneTheClientCannotHelpKeepsItsLooks() {
		QualityGovernor g = new QualityGovernor(HIGH);
		run(g, 0, 30, 60, level -> 40);
		assertEquals(HIGH, g.level());
	}

	@Test
	void probesUpWhenThereIsRoomAndBacksOffWhenThereIsNot() {
		QualityGovernor g = new QualityGovernor(POTATO);
		double[] rates = {200, 120, 50, 30};
		long now = run(g, 0, 20, 60, level -> rates[level]);
		assertEquals(LOW, g.level());
		int changes = 0;
		int atLow = 0;
		int last = g.level();
		for (int i = 0; i < 600; i++) {
			now = run(g, now, 1, 60, level -> rates[level]);
			if (g.level() == LOW) {
				atLow++;
			}
			if (g.level() != last) {
				changes++;
				last = g.level();
			}
		}
		assertTrue(atLow >= 570, "at Low for only " + atLow + " of 600 seconds");
		assertTrue(changes <= 20, "changed level " + changes + " times in ten minutes");
	}

	@Test
	void probeAtTheFrameCapKeepsTheHigherLevelWhenItHolds() {
		QualityGovernor g = new QualityGovernor(LOW);
		run(g, 0, 200, 60, level -> 60);
		assertEquals(HIGH, g.level());
	}

	@Test
	void hitchesDoNotCountAsASlowScene() {
		QualityGovernor g = new QualityGovernor(HIGH);
		long now = 0;
		for (int i = 0; i < 6000; i++) {
			long frame = i % 200 == 0 ? 2 * S : S / 144;
			now += frame;
			g.frame(now, frame, 60);
		}
		assertEquals(HIGH, g.level());
	}

	@Test
	void resetDropsTheOldScene() {
		QualityGovernor g = new QualityGovernor(MEDIUM);
		long now = run(g, 0, 1.5, 60, level -> 30);
		g.reset(now);
		now = run(g, now, 1.5, 60, level -> 300);
		assertEquals(MEDIUM, g.level());
	}

	@Test
	void noiseIsTooSmallToLookLikeAStepThatHelped() {
		assertTrue((1 + SPREAD) / (1 - SPREAD) < QualityGovernor.HELPED);
	}

	@Test
	void noiseAloneNeverWalksTheLevelDown() {
		for (long seed = 1; seed <= 20; seed++) {
			QualityGovernor g = new QualityGovernor(HIGH);
			Noise noise = new Noise(seed);
			long now = 0;
			int below = 0;
			for (int i = 0; i < 600; i++) {
				now = run(g, now, 1, level -> 60, level -> 40, noise);
				if (g.level() < HIGH) {
					below++;
				}
			}
			assertEquals(HIGH, g.level(), "seed " + seed);
			assertTrue(below <= 30, "seed " + seed + ": below High for " + below + " of 600 seconds");
		}
	}

	@Test
	void noisySlowMachineStillStepsDownToTheLevelThatHolds() {
		double[] rates = {90, 70, 45, 30};
		for (long seed = 1; seed <= 20; seed++) {
			QualityGovernor g = new QualityGovernor(HIGH);
			run(g, 0, 25, level -> 60, level -> rates[level], new Noise(seed));
			assertEquals(LOW, g.level(), "seed " + seed);
		}
	}

	@Test
	void aStepDownThatStoppedHelpingIsTriedAgain() {
		for (long seed = 1; seed <= 20; seed++) {
			QualityGovernor g = new QualityGovernor(HIGH);
			Noise noise = new Noise(seed);
			double[] heavy = {45, 45, 45, 20};
			long now = run(g, 0, 20, level -> 60, level -> heavy[level], noise);
			assertEquals(MEDIUM, g.level(), "seed " + seed);
			int high = 0;
			for (int i = 0; i < 300; i++) {
				now = run(g, now, 1, level -> 60, level -> 40, noise);
				if (i >= 150 && g.level() == HIGH) {
					high++;
				}
			}
			assertTrue(high >= 140, "seed " + seed + ": at High for only " + high + " of the last 150 seconds");
			assertEquals(HIGH, g.level(), "seed " + seed);
		}
	}

	@Test
	void aMenuCapThatALowerLevelBringsDoesNotPassForASpeedUp() {
		double[] rates = {60, 60, 100, 70};
		IntUnaryOperator target = level -> level >= MEDIUM ? 144 : 60;
		QualityGovernor g = new QualityGovernor(MEDIUM);
		long now = 0;
		int low = 0;
		for (int i = 0; i < 300; i++) {
			now = run(g, now, 1, target, level -> rates[level], null);
			if (g.level() <= LOW) {
				low++;
			}
		}
		assertTrue(low <= 20, "at Low for " + low + " of 300 seconds");
	}

	@Test
	void aMenuProbeThatLiftsTheCapIsJudgedByTheTargetItLeft() {
		double[] rates = {60, 60, 100, 70};
		IntUnaryOperator target = level -> level >= MEDIUM ? 144 : 60;
		QualityGovernor g = new QualityGovernor(LOW);
		long now = 0;
		int medium = 0;
		for (int i = 0; i < 600; i++) {
			now = run(g, now, 1, target, level -> rates[level], null);
			if (g.level() == MEDIUM) {
				medium++;
			}
		}
		assertTrue(medium >= 500, "at Balanced for only " + medium + " of 600 seconds");
	}
}
