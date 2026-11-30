package nz.temple.util;

public final class CameraMotion {
	public static final double ACCELERATION_PER_SPEED = 6;
	private static final double FOLLOW_TIME = 0.08;
	private static final double BRAKING_SHARE = 0.8;

	private double velocityYaw, velocityPitch;
	private double followYaw, followPitch;
	private double lastWantYaw, lastWantPitch;
	private boolean hasWant;

	public void reset() {
		velocityYaw = velocityPitch = 0;
		followYaw = followPitch = 0;
		hasWant = false;
	}

	public float[] step(float yaw, float pitch, float wantYaw, float wantPitch, double dt, double maxSpeed, double gain) {
		if (!Float.isFinite(yaw) || !Float.isFinite(pitch) || !Float.isFinite(wantYaw) || !Float.isFinite(wantPitch)
				|| !Double.isFinite(dt) || !Double.isFinite(maxSpeed) || !Double.isFinite(gain)) {
			throw new IllegalArgumentException("Camera inputs must be finite");
		}
		if (dt <= 0 || maxSpeed <= 0) {
			velocityYaw = velocityPitch = 0;
			return new float[] {0, 0};
		}
		double accel = maxSpeed * ACCELERATION_PER_SPEED;
		if (hasWant) {
			double alpha = 1 - Math.exp(-dt / FOLLOW_TIME);
			followYaw += (Math.IEEEremainder((double) wantYaw - lastWantYaw, 360) / dt - followYaw) * alpha;
			followPitch += (((double) wantPitch - lastWantPitch) / dt - followPitch) * alpha;
		}
		lastWantYaw = wantYaw;
		lastWantPitch = wantPitch;
		hasWant = true;

		double errYaw = Math.IEEEremainder((double) wantYaw - yaw, 360);
		double errPitch = Math.clamp(wantPitch, -90, 90) - (double) pitch;
		double err = Math.hypot(errYaw, errPitch);
		double closing = err < 1e-9 ? 0 : Math.min(gain * err, Math.sqrt(2 * accel * BRAKING_SHARE * err)) / err;
		double wantVelYaw = followYaw + errYaw * closing;
		double wantVelPitch = followPitch + errPitch * closing;
		double wantSpeed = Math.hypot(wantVelYaw, wantVelPitch);
		if (wantSpeed > maxSpeed) {
			wantVelYaw *= maxSpeed / wantSpeed;
			wantVelPitch *= maxSpeed / wantSpeed;
		}
		double dvYaw = wantVelYaw - velocityYaw;
		double dvPitch = wantVelPitch - velocityPitch;
		double dv = Math.hypot(dvYaw, dvPitch);
		double maxDv = accel * dt;
		if (dv > maxDv) {
			dvYaw *= maxDv / dv;
			dvPitch *= maxDv / dv;
		}
		velocityYaw += dvYaw;
		velocityPitch += dvPitch;
		double stepYaw = velocityYaw * dt;
		double stepPitch = Math.clamp(pitch + velocityPitch * dt, -90, 90) - pitch;
		velocityPitch = stepPitch / dt;
		return new float[] {(float) stepYaw, (float) stepPitch};
	}

	public double speed() {
		return Math.hypot(velocityYaw, velocityPitch);
	}
}
