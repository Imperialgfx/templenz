package nz.temple.util;

public final class MouseRotation {
	public record Look(float yaw, float pitch) { }

	private MouseRotation() { }

	public static double unit(double sensitivity) {
		double scale = Math.clamp(sensitivity, 0, 1) * 0.6 + 0.2;
		return scale * scale * scale * 1.2;
	}

	public static Look toward(float yaw, float pitch, float wantedYaw, float wantedPitch, float cap, double sensitivity) {
		if (!Float.isFinite(yaw) || !Float.isFinite(pitch) || !Float.isFinite(wantedYaw) || !Float.isFinite(wantedPitch)
				|| !Float.isFinite(cap) || !Double.isFinite(sensitivity)) {
			throw new IllegalArgumentException("Rotation inputs must be finite");
		}
		double dy = Math.IEEEremainder((double) wantedYaw - yaw, 360);
		double dp = Math.clamp(wantedPitch, -90, 90) - Math.clamp(pitch, -90, 90);
		double length = Math.hypot(dy, dp);
		double scale = length == 0 ? 0 : Math.min(1, Math.max(0, cap) / length);
		double unit = unit(sensitivity);
		dy = Math.copySign(Math.floor(Math.abs(dy * scale) / unit) * unit, dy);
		dp = Math.copySign(Math.floor(Math.abs(dp * scale) / unit) * unit, dp);
		return new Look((float) (yaw + dy), (float) (Math.clamp(pitch, -90, 90) + dp));
	}
}
