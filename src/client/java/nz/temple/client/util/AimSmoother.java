package nz.temple.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.function.Function;

public final class AimSmoother {
	private static LivingEntity target;
	private static Function<LivingEntity, Vec3> point;
	private static Object owner;
	private static boolean visibleOnly;
	private static int cameraGeneration;
	private static java.util.function.Consumer<float[]> cameraObserver;
	private static final nz.temple.util.CameraMotion motion = new nz.temple.util.CameraMotion();
	private static int motionGeneration = -1;
	private static Vec3 spot;
	private static float maxPerTick;
	private static float smoothing;
	private static int expires;
	private static int claims;
	private static long last;
	private static Object lastKey;
	private static float lastWantYaw, lastWantPitch;

	private AimSmoother() {
	}

	public static void aim(LocalPlayer player, LivingEntity newTarget, Function<LivingEntity, Vec3> aimPoint, float maxDegreesPerTick, float smooth) {
		aim(null, player, newTarget, aimPoint, maxDegreesPerTick, smooth);
	}

	public static void aim(Object requester, LocalPlayer player, LivingEntity newTarget, Function<LivingEntity, Vec3> aimPoint,
			float maxDegreesPerTick, float smooth) {
		if (owner != requester) cameraGeneration++;
		owner = requester;
		visibleOnly = false;
		target = newTarget;
		point = aimPoint;
		spot = null;
		maxPerTick = maxDegreesPerTick;
		smoothing = Mth.clamp(smooth, 0, 1);
		expires = player.tickCount + 2;
		claims++;
	}

	public static void aimVisible(Object requester, LocalPlayer player, LivingEntity newTarget, Function<LivingEntity, Vec3> aimPoint,
			float maxDegreesPerTick, float smooth) {
		aim(requester, player, newTarget, aimPoint, maxDegreesPerTick, smooth);
		visibleOnly = true;
	}

	public static void cancel(Object requester) {
		if (owner == requester) clear();
	}

	public static void look(LocalPlayer player, Vec3 at, float maxDegreesPerTick, float smooth) {
		if (owner != null) cameraGeneration++;
		owner = null;
		visibleOnly = false;
		target = null;
		point = null;
		spot = at;
		maxPerTick = maxDegreesPerTick;
		smoothing = Mth.clamp(smooth, 0, 1);
		expires = player.tickCount + 2;
		claims++;
	}

	public static int claims() {
		return claims;
	}

	public static boolean active(LocalPlayer player) {
		return (target != null || spot != null) && player.tickCount <= expires;
	}

	public static float offBy(LocalPlayer player, Vec3 at) {
		float[] want = Rotations.toward(player.getEyePosition(), at, player.getYRot());
		return Rotations.angle(player.getYRot(), player.getXRot(), want[0], want[1]);
	}

	public static void frame() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		long now = System.nanoTime();
		float dt = last == 0 ? 0 : Math.min(0.05f, (now - last) / 1e9f);
		last = now;
		boolean aimingEntity = player != null && target != null && point != null && !target.isRemoved() && target.level() == player.level();
		if (player == null || !aimingEntity && spot == null || player.tickCount > expires
				|| mc.gui.screen() != null || DetachedCamera.freecam()) {
			clear();
			return;
		}
		if (dt <= 0) {
			return;
		}
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 preferred = aimingEntity ? point.apply(target) : spot;
		if (preferred == null) {
			clear();
			return;
		}
		Vec3 aim = aimingEntity ? preferred.add(target.getPosition(partial).subtract(target.xo, target.yo, target.zo)) : preferred;
		if (visibleOnly && (!CombatVisibility.clear(player, player.getEyePosition(), preferred)
				|| !CombatVisibility.clear(player, player.getEyePosition(partial), aim))) {
			clear();
			return;
		}
		float yaw = player.getYRot();
		float pitch = player.getXRot();
		float[] want = Rotations.toward(player.getEyePosition(partial), aim, yaw);
		float rate = 28 - 22 * smoothing;
		if (owner != null) {
			if (motionGeneration != cameraGeneration) {
				motion.reset();
				motionGeneration = cameraGeneration;
			}
			float[] step = motion.step(yaw, pitch, want[0], want[1], dt, maxPerTick * 20, rate);
			apply(player, yaw, pitch, step[0], step[1], dt);
			lastKey = null;
			return;
		}
		float k = 1 - (float) Math.exp(-rate * dt);
		float cap = maxPerTick * 20 * dt;
		Object key = aimingEntity ? target : spot;
		float followYaw = 0, followPitch = 0;
		if (key == lastKey || key != null && key.equals(lastKey)) {
			followYaw = Mth.wrapDegrees(want[0] - lastWantYaw);
			followPitch = want[1] - lastWantPitch;
		}
		lastKey = key;
		lastWantYaw = want[0];
		lastWantPitch = want[1];
		float[] follow = capTurn(followYaw, followPitch, cap);
		float[] rest = capTurn((want[0] - yaw - follow[0]) * k, (want[1] - pitch - follow[1]) * k, cap);
		float[] step = capTurn(follow[0] + rest[0], follow[1] + rest[1], cap);
		apply(player, yaw, pitch, step[0], step[1], dt);
	}

	private static void apply(LocalPlayer player, float yaw, float pitch, float stepYaw, float stepPitch, float dt) {
		float newPitch = Mth.clamp(pitch + stepPitch, -90f, 90f);
		stepPitch = newPitch - pitch;
		player.setYRot(yaw + stepYaw);
		player.setXRot(newPitch);
		player.yRotO += stepYaw;
		player.xRotO += stepPitch;
		if (owner != null && cameraObserver != null) {
			cameraObserver.accept(new float[] {stepYaw, stepPitch, dt, maxPerTick, cameraGeneration});
		}
	}

	public static AutoCloseable observeCamera(java.util.function.Consumer<float[]> observer) {
		if (!net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) {
			throw new IllegalStateException("Camera observation is development-only");
		}
		var previous = cameraObserver;
		cameraObserver = observer;
		return () -> { if (cameraObserver == observer) cameraObserver = previous; };
	}

	private static void clear() {
		if (owner != null) cameraGeneration++;
		target = null;
		point = null;
		spot = null;
		owner = null;
		visibleOnly = false;
		lastKey = null;
	}

	private static float[] capTurn(float yaw, float pitch, float cap) {
		float length = (float) Math.sqrt(yaw * yaw + pitch * pitch);
		if (length <= cap || length < 1e-6f) {
			return new float[] {yaw, pitch};
		}
		float f = cap / length;
		return new float[] {yaw * f, pitch * f};
	}
}
