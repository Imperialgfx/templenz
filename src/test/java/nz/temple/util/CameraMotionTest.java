package nz.temple.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CameraMotionTest {
	private static final double MAX = 600;
	private static final double ACCEL = MAX * CameraMotion.ACCELERATION_PER_SPEED;

	@Test
	void startsFromRestAndNeverExceedsTheAccelerationOrTheTopSpeed() {
		CameraMotion motion = new CameraMotion();
		float yaw = 0, pitch = 0;
		double lastYawVel = 0, lastPitchVel = 0;
		java.util.Random random = new java.util.Random(7);
		for (int frame = 0; frame < 2000; frame++) {
			double dt = 1 / 240.0 + random.nextDouble() * (1 / 30.0 - 1 / 240.0);
			float wantYaw = (float) (Math.floor(frame * dt / 0.05) * 9 % 360);
			float wantPitch = (float) (30 * Math.sin(frame * 0.05));
			float[] step = motion.step(yaw, pitch, wantYaw, wantPitch, dt, MAX, 16);
			double yawVel = step[0] / dt, pitchVel = step[1] / dt;
			assertTrue(Math.hypot(step[0], step[1]) <= MAX * dt + 1e-6, "turn rate at frame " + frame);
			assertTrue(Math.hypot(yawVel - lastYawVel, pitchVel - lastPitchVel) <= ACCEL * dt + 1e-3, "acceleration at frame " + frame);
			lastYawVel = yawVel;
			lastPitchVel = pitchVel;
			yaw += step[0];
			pitch += step[1];
		}
	}

	@Test
	void settlesOnAFixedLookWithoutOvershootingFar() {
		CameraMotion motion = new CameraMotion();
		float yaw = 0, pitch = 0;
		double furthest = 0;
		for (int frame = 0; frame < 240; frame++) {
			float[] step = motion.step(yaw, pitch, 90, -20, 1 / 120.0, MAX, 16);
			yaw += step[0];
			pitch += step[1];
			furthest = Math.max(furthest, yaw);
		}
		assertEquals(90, yaw, 0.05);
		assertEquals(-20, pitch, 0.05);
		assertTrue(furthest < 91, "overshoot " + furthest);
		assertTrue(motion.speed() < 1);
	}

	@Test
	void keepsPaceWithALookThatMovesSteadily() {
		CameraMotion motion = new CameraMotion();
		float yaw = 0;
		float want = 0;
		double dt = 1 / 60.0;
		for (int frame = 0; frame < 300; frame++) {
			want += (float) (120 * dt);
			yaw += motion.step(yaw, 0, want, 0, dt, MAX, 16)[0];
		}
		assertEquals(want + 120 * dt, yaw, 0.25);
	}

	@Test
	void crossesTheYawSeamTheShortWay() {
		CameraMotion motion = new CameraMotion();
		float yaw = 175;
		for (int frame = 0; frame < 240; frame++) {
			yaw += motion.step(yaw, 0, -175, 0, 1 / 120.0, MAX, 16)[0];
		}
		assertEquals(185, yaw, 0.05);
	}

	@Test
	void resetStartsAgainFromRestAndPitchStaysLegal() {
		CameraMotion motion = new CameraMotion();
		for (int frame = 0; frame < 30; frame++) {
			motion.step(0, 0, 180, 0, 1 / 60.0, MAX, 16);
		}
		assertTrue(motion.speed() > 0);
		motion.reset();
		assertEquals(0, motion.speed());
		float[] step = motion.step(0, 89.9f, 0, 120, 1 / 20.0, MAX, 16);
		assertTrue(89.9f + step[1] <= 90.0001f);
		assertThrows(IllegalArgumentException.class, () -> motion.step(0, 0, Float.NaN, 0, 0.01, MAX, 16));
	}
}
