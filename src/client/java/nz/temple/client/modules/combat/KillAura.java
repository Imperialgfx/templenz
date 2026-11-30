package nz.temple.client.modules.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import nz.temple.client.TempleNzClient;
import nz.temple.client.util.DetachedCamera;
import nz.temple.client.util.Hotbar;
import nz.temple.client.util.Rotations;
import nz.temple.client.util.TargetFilter;
import nz.temple.event.PreTickEvent;
import nz.temple.event.WorldLeaveEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.EntitySelection;
import nz.temple.setting.ModeSetting;
import nz.temple.setting.NumberSetting;
import nz.temple.util.RotationPriority;
import nz.temple.util.TickCooldown;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class KillAura extends Module {
	private static final double STRICT_REACH_MARGIN = 0.05;

	private final ModeSetting mode;
	private final NumberSetting range;
	private final NumberSetting wallRange;
	private final NumberSetting aimRange;
	private final NumberSetting fov;
	private final ModeSetting priority;
	private final NumberSetting switchDelay;
	private final NumberSetting maxTargets;
	private final EntitySelection targets;
	private final BoolSetting ignoreFriends;
	private final BoolSetting ignoreInvisible;
	private final BoolSetting ignoreNaked;
	private final NumberSetting ignoreNew;
	private final ModeSetting timing;
	private final NumberSetting cooldown;
	private final NumberSetting attackJitter;
	private final NumberSetting minCps;
	private final NumberSetting maxCps;
	private final NumberSetting hitCharge;
	private final BoolSetting waitForCrit;
	private final BoolSetting onlyWeapon;
	private final BoolSetting pauseWhileUsing;
	private final ModeSetting rotation;
	private final NumberSetting rotationSpeed;
	private final NumberSetting smoothing;
	private final ModeSetting aimPoint;
	private final NumberSetting hitAngle;
	private final ModeSetting swing;
	private final BoolSetting legit;
	private final Object grim;
	private final BoolSetting strictHits;
	private final TargetFilter filter;

	private final List<LivingEntity> engaged = new ArrayList<>();
	private LivingEntity current;
	private final TickCooldown attack = new TickCooldown();
	private boolean jittered;
	private final TickCooldown switchHold = new TickCooldown();
	private int switchIndex;
	private int aimHeldUntil;
	private int lastHitTick = -1000;

	public KillAura() {
		super("Kill Aura", Category.COMBAT, "Attacks entities in range automatically, with silent rotations. Intended for servers that "
				+ "allow combat mods.");
		group("General");
		legit = add(new BoolSetting("Legit", false)
				.describe("Only targets visible entities within vanilla reach and a 120° view cone, turns your real camera onto them and "
						+ "only attacks when your crosshair is on them. One target at a time with a normal swing."));
		BoolSetting setting = add(new BoolSetting("Grim", false)
				.describe("Restricts hits to vanilla reach and the last rotation sent to the server, with no hits through blocks. "
						+ "Uses one target per tick and a swing. Applies with either Legit setting. Multi acts like Single."));
		grim = new KillAuraGrim(setting);
		strictHits = add(new BoolSetting("Strict hits", true)
				.describe("Validates hits against the last sent look, vanilla reach and blocking geometry. Uses one target and a swing. "
								+ "Independent of Legit and Grim. Disable for unrestricted reach, wall hits and Multi."));
		mode = add(new ModeSetting("Mode", List.of("Single", "Switch", "Multi"), "Single")
				.describe("Single stays on one target until it dies or leaves range. Switch cycles between targets. Multi hits several "
						+ "targets per swing."));
		range = add(new NumberSetting("Range", 3.2, 2.5, 6, 0.05, " m")
				.describe("Attack reach, measured from your eyes to the target's hitbox. Vanilla reach is 3."));
		wallRange = add(new NumberSetting("Wall range", 0, 0, 6, 0.1, " m")
				.describe("Reach for targets behind walls. 0 never attacks through walls."));
		aimRange = add(new NumberSetting("Aim range", 1, 0, 4, 0.25, " m")
				.describe("Starts turning toward targets this far beyond attack range, so the first hit is not delayed."));
		fov = add(new NumberSetting("FOV", 360, 30, 360, 10, "°")
				.describe("Only targets within this angle in front of you. 360 targets in all directions."));
		priority = add(new ModeSetting("Priority", List.of("Distance", "Health", "Angle", "Armor", "Hurt time"), "Distance")
				.describe("Distance picks the closest. Health picks the lowest health. Angle picks the one nearest your crosshair. Armor "
						+ "picks the weakest armour. Hurt time picks whoever can take damage soonest."));
		switchDelay = add(new NumberSetting("Switch delay", 250, 50, 1000, 25, " ms")
				.describe("How long to stay on each target before switching.")
				.visibleWhen(() -> mode.is("Switch")));
		maxTargets = add(new NumberSetting("Max targets", 3, 2, 8, 1, "")
				.describe("How many entities get hit per swing.")
				.visibleWhen(() -> mode.is("Multi")));
		group("Targets");
		targets = add(new EntitySelection("Targets", List.of("minecraft:player"))
				.describe("Which entities to attack. Players by default. In the picker, type a category such as monster or creature and "
						+ "press All to add a whole group."));
		ignoreFriends = add(new BoolSetting("Ignore friends", true).describe("Never attack players on your friends list."));
		ignoreInvisible = add(new BoolSetting("Ignore invisible", false).describe("Skip invisible entities."));
		ignoreNaked = add(new BoolSetting("Ignore naked", false)
				.describe("Skip players with no armour, which usually means new spawns or bots."));
		ignoreNew = add(new NumberSetting("Ignore new", 0, 0, 100, 5, " ticks")
				.describe("Skip entities that appeared less than this long ago, such as players who just teleported in."));
		group("Timing");
		timing = add(new ModeSetting("Timing", List.of("Cooldown", "CPS"), "Cooldown")
				.describe("Cooldown waits for a full attack charge. CPS clicks at a set rate and sends the real hit on the clicks where it "
						+ "can deal damage."));
		cooldown = add(new NumberSetting("Attack cooldown", 100, 50, 100, 1, "%")
				.describe("Required attack charge before each hit. 100% deals full damage.")
				.visibleWhen(() -> timing.is("Cooldown")));
		attackJitter = add(new NumberSetting("Attack jitter", 40, 0, 300, 10, " ms")
				.describe("Adds a random delay after the attack is charged so hits are not perfectly regular.")
				.visibleWhen(() -> timing.is("Cooldown")));
		minCps = add(new NumberSetting("Min CPS", 9, 1, 20, 0.5, "")
				.describe("Lowest clicks per second.")
				.visibleWhen(() -> timing.is("CPS")));
		maxCps = add(new NumberSetting("Max CPS", 12, 1, 20, 0.5, "")
				.describe("Highest clicks per second. Each click uses a random rate between min and max.")
				.visibleWhen(() -> timing.is("CPS")));
		hitCharge = add(new NumberSetting("Hit charge", 90, 0, 100, 5, "%")
				.describe("Attack charge a click needs to send a real hit. Clicks before that, or while the target cannot take damage "
						+ "yet, only animate your hand, so every hit that is sent lands. Over 90% deals full damage and allows crits.")
				.visibleWhen(() -> timing.is("CPS")));
		waitForCrit = add(new BoolSetting("Wait for crit", true)
				.describe("While airborne, waits until you are falling so the hit is a critical."));
		onlyWeapon = add(new BoolSetting("Only with weapon", false)
				.describe("Only attack while holding a sword, axe, mace, trident or spear."));
		pauseWhileUsing = add(new BoolSetting("Pause while using", true)
				.describe("Pauses while eating, drinking, blocking or drawing a bow."));
		group("Rotation");
		rotation = add(new ModeSetting("Rotation", List.of("Silent", "Client", "None"), "Silent")
				.describe("Silent rotates server-side only, leaving your camera free. Client turns your camera as well. None does not "
						+ "rotate."));
		rotationSpeed = add(new NumberSetting("Rotation speed", 60, 5, 180, 5, "°/t")
				.describe("Maximum turn per tick. Lower is smoother but slower to lock on.")
				.visibleWhen(() -> !rotation.is("None")));
		smoothing = add(new NumberSetting("Smoothing", 55, 0, 100, 5, "%")
				.describe("Slows the turn as it approaches the target instead of snapping. Higher is smoother but locks on slightly later.")
				.visibleWhen(() -> !rotation.is("None")));
		aimPoint = add(new ModeSetting("Aim point", List.of("Nearest", "Chest", "Head"), "Nearest")
				.describe("Where on the hitbox to aim. Nearest turns the least; Chest and Head are steadier.")
				.visibleWhen(() -> !rotation.is("None")));
		hitAngle = add(new NumberSetting("Hit angle", 12, 1, 90, 1, "°")
				.describe("How closely you must be facing the aim point before a hit is allowed.")
				.visibleWhen(() -> !rotation.is("None")));
		swing = add(new ModeSetting("Swing", List.of("Client", "Packet", "None"), "Client")
				.describe("Client plays the normal swing. Packet sends the swing to the server without animating your hand. None sends no "
						+ "swing."));
		rotationSpeed.visibleWhen(() -> legit.get() || !rotation.is("None"));
		smoothing.visibleWhen(() -> legit.get() || !rotation.is("None"));
		hideWhenLegit(legit, wallRange, fov, maxTargets, rotation, hitAngle, swing);
		wallRange.visibleWhen(() -> !strictHits());
		maxTargets.visibleWhen(() -> mode.is("Multi") && !strictHits());
		hitAngle.visibleWhen(() -> !strictHits() && !rotation.is("None"));
		filter = TargetFilter.of(targets).ignoreFriends(ignoreFriends::get).ignoreInvisible(ignoreInvisible::get)
				.ignoreNaked(ignoreNaked::get).ignoreNew(ignoreNew::getInt);
		on(PreTickEvent.class, e -> tick());
		on(WorldLeaveEvent.class, e -> {
			nz.temple.client.util.AimSmoother.cancel(this);
			current = null;
			engaged.clear();
			aimHeldUntil = 0;
			attack.clear();
			jittered = false;
		});
	}

	public LivingEntity target() {
		return isEnabled() ? current : null;
	}

	public List<LivingEntity> targets() {
		return isEnabled() ? List.copyOf(engaged) : List.of();
	}

	public boolean cameraAim() {
		return legit.get() || rotation.is("Client");
	}

	public void holdAim(LocalPlayer player, int ticks) {
		aimHeldUntil = player.tickCount + ticks;
		nz.temple.client.util.AimSmoother.cancel(this);
	}

	private boolean aimHeld(LocalPlayer player) {
		return player.tickCount < aimHeldUntil;
	}

	public int lastHitTick() {
		return lastHitTick;
	}

	public int ticksUntilReady(LocalPlayer player) {
		if (timing.is("CPS")) {
			return attack.left();
		}
		float delay = player.getCurrentItemAttackStrengthDelay();
		float missing = cooldown.getFloat() / 100f - player.getAttackStrengthScale(0.5f);
		return (int) Math.max(0, Math.ceil(missing * delay));
	}

	@Override
	protected void onDisable() {
		nz.temple.client.util.AimSmoother.cancel(this);
		current = null;
		engaged.clear();
		attack.clear();
		jittered = false;
		aimHeldUntil = 0;
	}

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		engaged.clear();
		attack.tick();
		switchHold.tick();
		if (player == null || mc.level == null || mc.gameMode == null || mc.gui.screen() != null
				|| pauseWhileUsing.get() && player.isUsingItem() || onlyWeapon.get() && !holdingWeapon(player)) {
			current = null;
			nz.temple.client.util.AimSmoother.cancel(this);
			return;
		}
		List<LivingEntity> candidates = candidates(player);
		if (candidates.isEmpty()) {
			current = null;
			nz.temple.client.util.AimSmoother.cancel(this);
			attack.clear();
			jittered = false;
			return;
		}
		current = choose(candidates);
		if (legit.get()) {
			if (!aimHeld(player)) {
				nz.temple.client.util.AimSmoother.aimVisible(this, player, current, t -> aim(player, t), rotationSpeed.getFloat(),
						smoothing.getFloat() / 100f);
			}
			if (!nz.temple.client.util.LegitAim.onEntity(current) || !strictReach(player, current) || !timingReady(player)) {
				return;
			}
		} else {
			if (!rotation.is("None") && !(rotation.is("Client") && aimHeld(player))) {
				rotate(player, current);
			}
			if (strictHits() ? !strictReach(player, current) : !inReach(player, current) || !facing(player, current)) {
				return;
			}
			if (!timingReady(player)) {
				return;
			}
		}
		boolean cps = timing.is("CPS");
		if (cps && player.getAttackStrengthScale(0.5f) < hitCharge.get() / 100f
				|| waitForCrit.get() && !player.onGround() && Criticals.eligible(player) && !Criticals.ready(player)
						&& !Criticals.packetCrits() && player.getDeltaMovement().y > -0.5) {
			if (cps) {
				click(player);
			}
			return;
		}
		List<LivingEntity> hits = new ArrayList<>();
		if (nz.temple.client.util.HitTiming.canDamage(player, current)) {
			hits.add(current);
		}
		if (mode.is("Multi") && !strictHits()) {
			for (LivingEntity c : candidates) {
				if (hits.size() >= maxTargets.get()) {
					break;
				}
				if (c != current && inReach(player, c) && nz.temple.client.util.HitTiming.canDamage(player, c)) {
					hits.add(c);
				}
			}
		}
		if (hits.isEmpty()) {
			if (cps) {
				click(player);
			}
			return;
		}
		Criticals.auraAttacking(true);
		try {
			for (LivingEntity hit : hits) {
				ShieldBreaker breaker = TempleNzClient.modules() == null || strictHits() ? null
						: TempleNzClient.modules().get(ShieldBreaker.class);
				try (Hotbar.Swap axe = breaker == null ? null : breaker.select(player, hit, false)) {
					if (nz.temple.client.util.CombatAttacks.attack(this, player, hit)) {
						engaged.add(hit);
						lastHitTick = player.tickCount;
						swing(player);
					}
				}
			}
		} finally {
			Criticals.auraAttacking(false);
		}
		if (!engaged.isEmpty()) {
			scheduleNext();
		}
	}

	private List<LivingEntity> candidates(LocalPlayer player) {
		float viewYaw = DetachedCamera.active() && !DetachedCamera.freecam() ? DetachedCamera.lookYaw() : player.getYRot();
		Vec3 eye = player.getEyePosition();
		double scan = Math.max(range.get(), wallRange.get()) + aimRange.get();
		List<LivingEntity> list = new ArrayList<>();
		for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
			if (!(entity instanceof LivingEntity living) || living.getBoundingBox().distanceToSqr(eye) > scan * scan
					|| !filter.accepts(player, living)) {
				continue;
			}
			if (fov.get() < 360) {
				float needYaw = Rotations.toward(eye, living.getBoundingBox().getCenter(), player.getYRot())[0];
				if (Math.abs(Mth.wrapDegrees(needYaw - player.getYRot())) > fov.get() / 2) {
					continue;
				}
			}
			boolean visible = strictHits() ? aim(player, living) != null : player.hasLineOfSight(living);
			if (!visible && (strictHits() || living.getBoundingBox().distanceToSqr(eye) > sq(wallRange.get() + aimRange.get()))) {
				continue;
			}
			if (legit.get() && (!visible
					|| living.getBoundingBox().distanceToSqr(eye) > sq(player.entityInteractionRange() + aimRange.get())
					|| living != current && Math.abs(Mth.wrapDegrees(Rotations.toward(eye, living.getBoundingBox().getCenter(),
							viewYaw)[0] - viewYaw)) > 60)) {
				continue;
			}
			list.add(living);
		}
		list.sort(comparator(player));
		return list;
	}

	private LivingEntity choose(List<LivingEntity> candidates) {
		if (mode.is("Switch")) {
			if (switchHold.ready()) {
				switchIndex++;
				switchHold.startMillis(switchDelay.get());
			}
			return candidates.get(Math.floorMod(switchIndex, candidates.size()));
		}
		return current != null && candidates.contains(current) ? current : candidates.get(0);
	}

	private Comparator<LivingEntity> comparator(LocalPlayer player) {
		Vec3 eye = player.getEyePosition();
		return switch (priority.get()) {
			case "Health" -> Comparator.comparingDouble(e -> e.getHealth() + e.getAbsorptionAmount());
			case "Angle" -> Comparator.comparingDouble(e -> Math.abs(Mth.wrapDegrees(
					Rotations.toward(eye, e.getBoundingBox().getCenter(), player.getYRot())[0] - player.getYRot())));
			case "Armor" -> Comparator.comparingInt(LivingEntity::getArmorValue);
			case "Hurt time" -> Comparator.comparingInt(e -> e.hurtTime);
			default -> Comparator.comparingDouble(e -> e.getBoundingBox().distanceToSqr(eye));
		};
	}

	private static boolean holdingWeapon(LocalPlayer player) {
		String id = BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()).getPath();
		return id.endsWith("_sword") || id.endsWith("_axe") || id.equals("mace") || id.equals("trident") || id.endsWith("_spear");
	}

	private Vec3 aim(LocalPlayer player, LivingEntity target) {
		AABB box = target.getBoundingBox();
		Vec3 preferred = switch (aimPoint.get()) {
			case "Head" -> new Vec3(box.getCenter().x, box.minY + target.getEyeHeight() * 0.95, box.getCenter().z);
			case "Chest" -> new Vec3(box.getCenter().x, box.minY + (box.maxY - box.minY) * 0.6, box.getCenter().z);
			default -> {
				Vec3 eye = player.getEyePosition();
				double across = (box.maxX - box.minX) * 0.35;
				AABB inner = box.deflate(across, 0.15, across);
				yield new Vec3(Mth.clamp(eye.x, inner.minX, inner.maxX), Mth.clamp(eye.y, inner.minY, inner.maxY),
						Mth.clamp(eye.z, inner.minZ, inner.maxZ));
			}
		};
		return strictHits() ? nz.temple.client.util.CombatVisibility.point(player, target, preferred) : preferred;
	}

	private void rotate(LocalPlayer player, LivingEntity target) {
		boolean silent = rotation.is("Silent");
		if (!silent) {
			if (strictHits()) {
				nz.temple.client.util.AimSmoother.aimVisible(this, player, target, t -> aim(player, t), rotationSpeed.getFloat(), smoothing.getFloat() / 100f);
			} else {
				nz.temple.client.util.AimSmoother.aim(this, player, target, t -> aim(player, t), rotationSpeed.getFloat(), smoothing.getFloat() / 100f);
			}
			return;
		}
		nz.temple.client.util.AimSmoother.cancel(this);
		float fromYaw = Rotations.serverYaw(player);
		float fromPitch = Rotations.serverPitch(player);
		Vec3 lead = strictHits() ? Vec3.ZERO : target.position().subtract(target.xo, target.yo, target.zo);
		Vec3 eye = player.getEyePosition();
		Vec3 point = aim(player, target);
		if (point == null) return;
		float[] want = Rotations.toward(eye, point.add(lead), fromYaw);
		float remaining = Rotations.angle(fromYaw, fromPitch, want[0], want[1]);
		float ease = 1 - smoothing.getFloat() / 100f * 0.8f;
		float step = Math.min(rotationSpeed.getFloat(), Math.max(2f, remaining * ease + 1.5f));
		var next = nz.temple.util.MouseRotation.toward(fromYaw, fromPitch, want[0], want[1], step,
				Minecraft.getInstance().options.sensitivity().get());
		Rotations.request(next.yaw(), next.pitch(), RotationPriority.COMBAT, true);
	}

	private boolean strictHits() {
		return strictHits.get() || legit.get() || KillAuraGrim.on(grim);
	}

	private boolean facing(LocalPlayer player, LivingEntity target) {
		if (rotation.is("None")) {
			return true;
		}
		boolean silent = rotation.is("Silent");
		float yaw = silent ? Rotations.serverYaw(player) : player.getYRot();
		float pitch = silent ? Rotations.serverPitch(player) : player.getXRot();
		Vec3 eye = player.getEyePosition();
		AABB box = target.getBoundingBox().inflate(0.05);
		if (box.contains(eye) || box.clip(eye, eye.add(Vec3.directionFromRotation(pitch, yaw).scale(range.get() + 1))).isPresent()) {
			return true;
		}
		float[] want = Rotations.toward(eye, aim(player, target), yaw);
		return Rotations.angle(yaw, pitch, want[0], want[1]) <= hitAngle.get();
	}

	private boolean strictReach(LocalPlayer player, LivingEntity target) {
		double reach = (legit.get() ? player.entityInteractionRange() : Math.min(range.get(), player.entityInteractionRange()))
				- STRICT_REACH_MARGIN;
		return nz.temple.client.util.CombatAttacks.serverRayHits(player, target, reach, 0.02);
	}

	private boolean inReach(LocalPlayer player, LivingEntity target) {
		double distSq = target.getBoundingBox().distanceToSqr(player.getEyePosition());
		double reach = player.hasLineOfSight(target) ? range.get() : wallRange.get();
		return distSq <= reach * reach;
	}

	private boolean timingReady(LocalPlayer player) {
		if (timing.is("CPS")) {
			return attack.ready();
		}
		if (player.getAttackStrengthScale(0.5f) < cooldown.get() / 100f) {
			attack.clear();
			jittered = false;
			return false;
		}
		if (!jittered) {
			jittered = true;
			attack.startMillis(ThreadLocalRandom.current().nextDouble() * attackJitter.get());
		}
		return attack.ready();
	}

	private void scheduleNext() {
		if (timing.is("CPS")) {
			double lo = Math.min(minCps.get(), maxCps.get());
			double hi = Math.max(minCps.get(), maxCps.get());
			double cps = lo + ThreadLocalRandom.current().nextDouble() * (hi - lo);
			attack.startMillis(1000 / Math.max(1, cps));
		} else {
			attack.clear();
			jittered = false;
		}
	}

	private void click(LocalPlayer player) {
		if (legit.get() || swing.is("Client")) {
			nz.temple.client.compat.Players.swingLocal(player, InteractionHand.MAIN_HAND);
		}
		scheduleNext();
	}

	private void swing(LocalPlayer player) {
		if (legit.get()) {
			nz.temple.client.compat.Players.swing(player, InteractionHand.MAIN_HAND);
			return;
		}
		switch (strictHits() && swing.is("None") ? "Client" : swing.get()) {
			case "Client" -> nz.temple.client.compat.Players.swing(player, InteractionHand.MAIN_HAND);
			case "Packet" -> nz.temple.client.compat.Players.swingPacket(player, InteractionHand.MAIN_HAND);
			default -> {
			}
		}
	}

	private static double sq(double v) {
		return v * v;
	}
}
