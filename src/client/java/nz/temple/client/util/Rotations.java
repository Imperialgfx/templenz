package nz.temple.client.util;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import nz.temple.util.RotationPriority;

public final class Rotations {
	private static float yaw;
	private static float pitch;
	private static boolean requested;
	private static RotationPriority requestedPriority = RotationPriority.COSMETIC;
	private static float sentYaw;
	private static float sentPitch;
	private static boolean hasSent;
	private static boolean fixMovement;

	private Rotations() {
	}

	public static void request(float newYaw, float newPitch, RotationPriority priority) {
		request(newYaw, newPitch, priority, false);
	}

	public static void request(float newYaw, float newPitch, RotationPriority priority, boolean fixMovement) {
		if (requested && !priority.outranks(requestedPriority)) {
			return;
		}
		Rotations.fixMovement = fixMovement;
		yaw = newYaw;
		pitch = Mth.clamp(newPitch, -90f, 90f);
		requested = true;
		requestedPriority = priority;
	}

	public static boolean consume() {
		boolean r = requested;
		requested = false;
		fixMovement = false;
		return r;
	}

	public static boolean movementFixed() {
		return requested && fixMovement;
	}

	public static boolean pending() {
		return requested;
	}

	public static float requestedYaw() {
		return yaw;
	}

	public static float requestedPitch() {
		return pitch;
	}

	public static void sent(float y, float p) {
		sentYaw = y;
		sentPitch = p;
		hasSent = true;
	}

	public static float serverYaw(LocalPlayer player) {
		return hasSent ? sentYaw : player.getYRot();
	}

	public static float serverPitch(LocalPlayer player) {
		return hasSent ? sentPitch : player.getXRot();
	}

	public static float wholeTurns(float yaw) {
		if (!hasSent) {
			return 0;
		}
		return Math.round((sentYaw - yaw) / 360f) * 360f;
	}

	public static void reset() {
		requested = false;
		fixMovement = false;
		hasSent = false;
	}

	public static float[] toward(Vec3 from, Vec3 to) {
		double dx = to.x - from.x;
		double dy = to.y - from.y;
		double dz = to.z - from.z;
		double flat = Math.sqrt(dx * dx + dz * dz);
		float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, flat));
		return new float[] {yaw, pitch};
	}

	public static float[] toward(Vec3 from, Vec3 to, float nearYaw) {
		float[] r = toward(from, to);
		r[0] = nearYaw + Mth.wrapDegrees(r[0] - nearYaw);
		return r;
	}

	public static float yawOf(Vec3 direction) {
		return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
	}

	public static void setCamera(LocalPlayer player, float yaw, float pitch) {
		player.setYRot(yaw);
		player.setXRot(Mth.clamp(pitch, -90f, 90f));
	}

	public static void setPitch(LocalPlayer player, float pitch, boolean instant) {
		float p = Mth.clamp(pitch, -90f, 90f);
		player.setXRot(p);
		if (instant) {
			player.xRotO = p;
		}
	}

	public static void turnCamera(LocalPlayer player, float yawStep, float pitchStep) {
		player.setYRot(player.getYRot() + yawStep);
		player.setXRot(Mth.clamp(player.getXRot() + pitchStep, -90f, 90f));
		player.yRotO += yawStep;
		player.xRotO += pitchStep;
	}

	public static void facing(LocalPlayer player, float yaw, float pitch, Runnable action) {
		player.connection.send(new ServerboundMovePlayerPacket.Rot(yaw, pitch, player.onGround(), player.horizontalCollision));
		float realYaw = player.getYRot();
		float realPitch = player.getXRot();
		player.setYRot(yaw);
		player.setXRot(pitch);
		try {
			action.run();
		} finally {
			player.setYRot(realYaw);
			player.setXRot(realPitch);
		}
	}

	public static float[] step(float fromYaw, float fromPitch, float toYaw, float toPitch, float maxStep) {
		float dy = Mth.clamp(Mth.wrapDegrees(toYaw - fromYaw), -maxStep, maxStep);
		float dp = Mth.clamp(toPitch - fromPitch, -maxStep, maxStep);
		return new float[] {fromYaw + dy, Mth.clamp(fromPitch + dp, -90f, 90f)};
	}

	public static float angle(float yawA, float pitchA, float yawB, float pitchB) {
		return Math.max(Math.abs(Mth.wrapDegrees(yawA - yawB)), Math.abs(pitchA - pitchB));
	}
}
