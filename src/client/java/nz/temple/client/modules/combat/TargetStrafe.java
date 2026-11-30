package nz.temple.client.modules.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import nz.temple.client.modules.movement.Speed;
import nz.temple.client.util.AimSmoother;
import nz.temple.client.util.Rotations;
import nz.temple.client.util.LegitAim;
import nz.temple.client.util.Steering;
import nz.temple.client.util.Teleport;
import nz.temple.event.TickEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.ModeSetting;
import nz.temple.setting.NumberSetting;

import java.util.List;

public final class TargetStrafe extends Module {
	private final ModeSetting style;
	private final NumberSetting radius;
	private final NumberSetting hugDistance;
	private final BoolSetting weave;
	private final ModeSetting direction;
	private final BoolSetting natural;
	private final BoolSetting sprint;
	private final BoolSetting jump;
	private final BoolSetting onlyOnGround;
	private final BoolSetting followKeys;
	private final NumberSetting hopArc;
	private final NumberSetting viewCone;
	private final NumberSetting switchBias;
	private final NumberSetting pursueRange;
	private final BoolSetting legit;
	private final NumberSetting lookTime;
	private final NumberSetting glance;
	private final KillAura killAura;
	private boolean looking;
	private int lookStart;
	private int lookUntil;
	private int nextLook;
	private final TPAura tpAura;
	private final Speed speed;
	private boolean flip;
	private boolean weaveFlip;
	private int keySide;
	private int blindSign = 1;
	private int targetId = -1;
	private boolean wasGrounded;
	private Vec3 blindTarget;
	private LivingEntity retainedTarget;
	private LocalPlayer owner;

	public TargetStrafe(KillAura killAura, TPAura tpAura, Speed speed) {
		super("Target Strafe", Category.HVH, "Circles or hops around the Kill Aura or TP Aura target, favouring angles outside their view. "
				+ "Requires one of those modules. Works with Speed.");
		this.killAura = killAura;
		this.tpAura = tpAura;
		this.speed = speed;
		legit = add(new BoolSetting("Legit", false)
				.describe("Sprints around the target with your view following your path (only W and sprint held, as a player would), then "
						+ "hands the camera to Kill Aura briefly before each hit and turns back to running."));
		lookTime = add(new NumberSetting("Look time", 0.8, 0.2, 2, 0.1, " s")
				.describe("Maximum time Kill Aura holds your camera on the target for a hit. Ends sooner once the hit lands.")
				.visibleWhen(legit::get));
		glance = add(new NumberSetting("Glance", 25, 0, 60, 5, "°")
				.describe("How far your view turns from your running direction toward the target. Higher keeps them in view and shortens "
						+ "each look; above about 45° you start losing sprint.")
				.visibleWhen(legit::get));
		style = add(new ModeSetting("Style", List.of("Circle", "Vanilla hop", "Blind hop", "Hug"), "Circle")
				.describe("Circle moves around them continuously. Jump orbits with normal jumps. Blind hop hops between their back and side "
						+ "angles. Hug hops around them at very close range, crossing their view every hop."));
		radius = add(new NumberSetting("Radius", 2.6, 1, 5, 0.1, " m")
				.describe("How far from the target to circle.").visibleWhen(() -> !style.is("Hug")));
		hugDistance = add(new NumberSetting("Hug distance", 0.4, 0.2, 1.5, 0.05, " m")
				.describe("Distance between centres. Hitboxes are 0.6 blocks wide, so anything under 0.6 is touching distance. Your speed "
						+ "is carried around the curve mid-hop, since air control alone cannot turn this tightly, and only increases when "
						+ "the target moves away.")
				.visibleWhen(() -> style.is("Hug")));
		weave = add(new BoolSetting("Weave", true)
				.describe("Reverses direction on every landing, so each hop crosses their view instead of circling one way.")
				.visibleWhen(() -> style.is("Hug")));
		natural = add(new BoolSetting("Natural pace", true)
				.describe("Eases into the circle and stays at normal walking speed so movement looks ordinary to the server. Turn off for "
						+ "tighter, faster circling."));
		direction = add(new ModeSetting("Direction", List.of("Right", "Left", "Flip"), "Right")
				.describe("Circle direction. Flip reverses when you hit a wall."));
		group("Behaviour");
		sprint = add(new BoolSetting("Sprint", false)
				.describe("Circle at sprint speed. Off uses walking speed, which is what anti-lagback plugins expect."));
		jump = add(new BoolSetting("Auto jump", false).describe("Jump while circling. Blind hop always jumps when there is a safe landing.")
				.visibleWhen(() -> style.is("Circle")));
		onlyOnGround = add(new BoolSetting("Only on ground", true).describe("Pauses steering while airborne, so you keep control of jumps "
				+ "and knockback."));
		followKeys = add(new BoolSetting("Respect WASD", true).describe("A and D choose the circle direction and S pauses it while held. W "
				+ "keeps circling, so you can hold it for Speed."));
		pursueRange = add(new NumberSetting("Pursue range", 16, 4, 64, 1, " m")
				.describe("If the target leaves Kill Aura range, you follow them up to this distance. Beyond that, or if they die or leave, "
						+ "strafing stops until Kill Aura picks a new target."));
		group("Blind hop");
		hopArc = add(new NumberSetting("Hop arc", 55, 20, 120, 5, "°")
				.describe("Angle moved around the target per blind hop.").visibleWhen(() -> style.is("Blind hop")));
		viewCone = add(new NumberSetting("Target view cone", 120, 30, 180, 5, "°")
				.describe("Angles inside this cone in front of the target are avoided.").visibleWhen(() -> style.is("Blind hop")));
		switchBias = add(new NumberSetting("Direction stability", 20, 0, 100, 5, "%")
				.describe("How strongly the current direction is kept, to prevent switching back and forth.").visibleWhen(() -> style.is("Blind hop")));
		hideWhenLegit(legit, natural, sprint);
		on(TickEvent.class, e -> tick());
	}

	private Vec3 heading = Vec3.ZERO;

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null || !player.isAlive() || player.isDeadOrDying() || !auraOn()) {
			resetTarget();
			return;
		}
		if (player != owner) {
			resetTarget();
			owner = player;
		}
		LivingEntity auraTarget = auraTarget();
		if (aliveWith(player, auraTarget)) {
			retainedTarget = auraTarget;
		}
		LivingEntity target = retainedTarget;
		if (!aliveWith(player, target)) {
			resetTarget();
			return;
		}
		if (mc.gui.screen() != null) {
			stopSteering();
			return;
		}
		boolean airborne = !player.onGround();
		boolean blind = style.is("Blind hop");
		boolean vanillaHop = style.is("Vanilla hop");
		boolean hug = style.is("Hug");
		double ring = hug ? hugDistance.get() : radius.get();
		boolean hopping = jump.get() || blind || vanillaHop || hug || speed != null && speed.hopping(player);
		if (onlyOnGround.get() && airborne && !hopping) {
			stopSteering();
			return;
		}
		if (followKeys.get()) {
			if (mc.options.keyDown.isDown()) {
				stopSteering();
				return;
			}
			if (mc.options.keyLeft.isDown() != mc.options.keyRight.isDown()) {
				keySide = mc.options.keyLeft.isDown() ? -1 : 1;
			}
		}
		Vec3 theirStep = new Vec3(target.getX() - target.xo, 0, target.getZ() - target.zo);
		double lead = hug ? 2 : 0;
		Vec3 toTarget = new Vec3(target.getX() + theirStep.x * lead - player.getX(), 0,
				target.getZ() + theirStep.z * lead - player.getZ());
		double dist = toTarget.length();
		if (target != auraTarget && dist > pursueRange.get()) {
			resetTarget();
			return;
		}
		if (dist < 1e-3) {
			stopSteering();
			return;
		}
		Vec3 away = toTarget.scale(1 / dist);
		boolean returning = dist > ring + 1;
		if (hug && weave.get() && player.onGround() && !wasGrounded) {
			weaveFlip = !weaveFlip;
		}
		if (blind && !returning && (target.getId() != targetId || player.onGround() && !wasGrounded || player.horizontalCollision)) {
			chooseBlindSide(player, target);
			targetId = target.getId();
		}
		Vec3 wish;
		if (returning) {
			blindTarget = null;
			wish = away;
		} else if (blind && blindTarget != null) {
			wish = blindTarget.subtract(player.position()).multiply(1, 0, 1).normalize();
		} else {
			boolean right = keySide != 0 ? keySide > 0 : direction.is("Right") || (direction.is("Flip") && !flip);
			right ^= hug && weaveFlip;
			Vec3 tangent = new Vec3(-away.z * (right ? 1 : -1), 0, away.x * (right ? 1 : -1));
			double error = dist - ring;
			double limit = hug ? 2.5 : 0.8;
			double radial = Math.max(-limit, Math.min(limit, error * (hug ? 3.5 : 0.7)));
			wish = tangent.add(away.scale(radial)).normalize();
		}
		if (legit.get()) {
			wish = legitView(player, target, wish, away, dist, ring, returning);
		}
		double follow = legit.get() ? 0.35 : hug ? 1 : natural.get() ? 0.35 : 0.75;
		heading = heading.lengthSqr() < 1e-6 ? wish : heading.add(wish.subtract(heading).scale(follow));
		if (heading.lengthSqr() < 1e-6) {
			heading = wish;
		}
		Steering.steer(player, heading, legit.get() || sprint.get());
		if (hug && airborne && !legit.get() && (speed == null || !speed.hopping(player))) {
			Vec3 v = player.getDeltaMovement();
			double pace = Math.sqrt(v.x * v.x + v.z * v.z);
			if (dist > ring + 0.15) {
				pace = Math.max(pace, Math.min(0.6, theirStep.length() + 0.1));
			}
			Vec3 along = heading.normalize();
			player.setDeltaMovement(along.x * pace, v.y, along.z * pace);
		}
		if ((jump.get() || vanillaHop || blind || hug) && !airborne && (!blind || validLanding(player, target, blindSign))) {
			Steering.requestJump();
		}
		if (!airborne && player.horizontalCollision) {
			if (canHop(player, heading)) {
				Steering.requestJump();
			} else if (++blockedTicks > 6) {
				keySide = keySide == 0 ? (direction.is("Left") ? 1 : -1) : -keySide;
				blockedTicks = 0;
			}
		} else {
			blockedTicks = 0;
		}
		if (direction.is("Flip") && player.horizontalCollision && !canHop(player, heading)) {
			flip = !flip;
		}
		wasGrounded = player.onGround();
	}

	private int blockedTicks;

	private static boolean canHop(LocalPlayer player, Vec3 dir) {
		if (dir.lengthSqr() < 1e-6) {
			return false;
		}
		Minecraft mc = Minecraft.getInstance();
		Vec3 ahead = player.position().add(dir.normalize().scale(0.6));
		BlockPos front = BlockPos.containing(ahead.x, player.getY() + 0.1, ahead.z);
		boolean wall = !mc.level.getBlockState(front).getCollisionShape(mc.level, front).isEmpty();
		BlockPos above = front.above();
		BlockPos above2 = front.above(2);
		BlockPos head = BlockPos.containing(player.getX(), player.getY() + 2.1, player.getZ());
		return wall && mc.level.getBlockState(above).getCollisionShape(mc.level, above).isEmpty()
				&& mc.level.getBlockState(above2).getCollisionShape(mc.level, above2).isEmpty()
				&& mc.level.getBlockState(head).getCollisionShape(mc.level, head).isEmpty();
	}

	private Vec3 legitView(LocalPlayer player, LivingEntity target, Vec3 wish, Vec3 toward, double dist, double ring, boolean returning) {
		int now = player.tickCount;
		boolean aura = killAura != null && killAura.isEnabled();
		double reach = player.entityInteractionRange() + 0.5;
		boolean inReach = target.getBoundingBox().distanceToSqr(player.getEyePosition()) <= reach * reach;
		if (looking) {
			boolean hit = aura && killAura.lastHitTick() > lookStart;
			if (!inReach || now >= lookUntil || hit && now - killAura.lastHitTick() >= 3) {
				looking = false;
				nextLook = now + 3;
			}
		} else if (inReach && !returning && now >= nextLook && (!aura || killAura.ticksUntilReady(player) <= 4)) {
			looking = true;
			lookStart = now;
			lookUntil = now + Math.max(4, Math.round(lookTime.getFloat() * 20));
			if (aura) {
				killAura.holdAim(player, 0);
			}
		}
		if (looking) {
			if (!aura || !killAura.cameraAim() || killAura.target() != target) {
				AimSmoother.aim(player, target, t -> LegitAim.nearestPoint(player, t), 30f, 0.45f);
			}
			Vec3 side = wish.subtract(toward.scale(wish.dot(toward)));
			if (side.lengthSqr() < 1e-6) {
				return wish;
			}
			double inward = dist > ring - 0.3 ? 0.7 : 0.3;
			return side.normalize().scale(0.75).add(toward.scale(inward)).normalize();
		}
		if (aura) {
			killAura.holdAim(player, 2);
		}
		Vec3 run = heading.lengthSqr() > 1e-6 ? heading : wish;
		float runYaw = Rotations.yawOf(run);
		float enemyYaw = Rotations.yawOf(toward);
		float lean = Mth.clamp(Mth.wrapDegrees(enemyYaw - runYaw), -glance.getFloat(), glance.getFloat());
		double yaw = Math.toRadians(runYaw + lean);
		Vec3 eye = player.getEyePosition();
		double chest = target.getY() + target.getBbHeight() * 0.6;
		Vec3 at = new Vec3(eye.x - Math.sin(yaw) * 6, eye.y + (chest - eye.y) * 0.5, eye.z + Math.cos(yaw) * 6);
		AimSmoother.look(player, at, 35f, 0.35f);
		return wish;
	}

	private void chooseBlindSide(LocalPlayer player, LivingEntity target) {
		double right = blindScore(player, target, 1);
		double left = blindScore(player, target, -1);
		if (!Double.isFinite(right) && !Double.isFinite(left)) {
			return;
		}
		blindSign = right + (blindSign < 0 ? switchBias.get() / 100.0 : 0)
				<= left + (blindSign > 0 ? switchBias.get() / 100.0 : 0) ? 1 : -1;
		blindTarget = blindCandidate(player, target, blindSign);
	}

	private double blindScore(LocalPlayer player, LivingEntity target, int sign) {
		Vec3 candidate = blindCandidate(player, target, sign);
		if (candidate == null) {
			return Double.POSITIVE_INFINITY;
		}
		if (!landingFits(player, candidate)) {
			return Double.POSITIVE_INFINITY;
		}
		Vec3 radial = candidate.subtract(target.position()).multiply(1, 0, 1).normalize();
		Vec3 targetForward = Vec3.directionFromRotation(0, target.getYRot()).multiply(1, 0, 1).normalize();
		double dot = targetForward.dot(radial);
		double cone = Math.cos(Math.toRadians(viewCone.get() * 0.5));
		return dot * 2 + (dot > cone ? (dot - cone) * 7 : 0) + candidate.distanceToSqr(player.position()) * 0.025;
	}

	private boolean validLanding(LocalPlayer player, LivingEntity target, int sign) {
		return blindTarget != null && landingFits(player, blindTarget);
	}

	private Vec3 blindCandidate(LocalPlayer player, LivingEntity target, int sign) {
		Vec3 radial = player.position().subtract(target.position()).multiply(1, 0, 1);
		if (radial.lengthSqr() < 1e-5) {
			return null;
		}
		return target.position().add(target.getDeltaMovement().multiply(1, 0, 1))
				.add(rotate(radial.normalize(), Math.toRadians(hopArc.get()) * sign).scale(radius.get()));
	}

	private static boolean landingFits(LocalPlayer player, Vec3 candidate) {
		Minecraft mc = Minecraft.getInstance();
		for (int dy : new int[] {0, 1, -1}) {
			BlockPos feet = BlockPos.containing(candidate.x, player.getY() + dy, candidate.z);
			BlockPos below = feet.below();
			if (Teleport.fits(player, Vec3.atBottomCenterOf(feet))
					&& mc.level.getBlockState(below).isFaceSturdy(mc.level, below, Direction.UP)
					&& mc.level.getFluidState(feet).isEmpty()) {
				return true;
			}
		}
		return false;
	}

	private static Vec3 rotate(Vec3 vector, double angle) {
		double cos = Math.cos(angle);
		double sin = Math.sin(angle);
		return new Vec3(vector.x * cos - vector.z * sin, 0, vector.x * sin + vector.z * cos);
	}

	private boolean aliveWith(LocalPlayer player, LivingEntity target) {
		if (player == null || target == null || !player.isAlive() || player.isDeadOrDying()
				|| !target.isAlive() || target.isRemoved() || target.isDeadOrDying()) {
			return false;
		}
		if (target.level() != player.level()) {
			return false;
		}
		return true;
	}

	private void stopSteering() {
		heading = Vec3.ZERO;
		Steering.stop();
	}

	private void resetTarget() {
		stopSteering();
		targetId = -1;
		wasGrounded = false;
		blindTarget = null;
		retainedTarget = null;
		looking = false;
		keySide = 0;
	}

	private boolean auraOn() {
		return killAura != null && killAura.isEnabled() || tpAura != null && tpAura.isEnabled();
	}

	private LivingEntity auraTarget() {
		LivingEntity target = killAura != null ? killAura.target() : null;
		return target != null ? target : tpAura != null ? tpAura.target() : null;
	}

	@Override
	protected void onDisable() {
		resetTarget();
		owner = null;
	}
}
