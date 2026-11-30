package nz.temple.client.modules.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import nz.temple.client.TempleNzClient;
import nz.temple.event.TickEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.ModeSetting;
import nz.temple.setting.NumberSetting;

import java.util.List;

public final class Criticals extends Module {
	private final ModeSetting mode;
	private final ModeSetting targets;
	private final NumberSetting minCharge;
	private final BoolSetting onlyAura;
	private final NumberSetting offset;
	private final BoolSetting resetSprint;
	private final NumberSetting interval;
	private final NumberSetting hopHeight;
	private final NumberSetting timeout;
	private final BoolSetting holdIfMoving;
	private final BoolSetting particles;

	private static boolean auraAttack;
	private static Vec3 attackOrigin;
	private static boolean attackCrit;
	private Entity pending;
	private LocalPlayer attacker;
	private int deadline;
	private boolean replaying;
	private boolean restoreSprint;
	private final BoolSetting legit;
	private boolean applied;
	private long lastPacketCrit;

	public Criticals() {
		super("Criticals", Category.COMBAT, "Makes charged attacks critical hits. Packet is instant. Mini jump and Jump perform a real hop "
				+ "and time the hit on the way down.");
		legit = add(new BoolSetting("Legit", false)
				.describe("Only uses real jumps from your jump key and times the hit for the fall. Sprint is released normally instead of "
						+ "with extra sprint packets."));
		mode = add(new ModeSetting("Mode", List.of("Packet", "Mini jump", "Jump"), "Packet")
				.describe("Packet sends a small hop in two movement packets with no visible jump. Mini jump does a short real hop. Jump "
						+ "does a full jump."));
		targets = add(new ModeSetting("Targets", List.of("Living", "Players", "Hostile"), "Living")
				.describe("Which hits get criticals. Players or Hostile avoids wasting crits on animals."));
		minCharge = add(new NumberSetting("Min charge", 90, 0, 100, 5, "%")
				.describe("Minimum attack charge for a crit. Vanilla requires over 90%."));
		onlyAura = add(new BoolSetting("Only Kill Aura", false)
				.describe("Only applies to Kill Aura and TP Aura attacks, not your own clicks."));
		group();
		offset = add(new NumberSetting("Hop offset", 0.0625, 0.01, 0.2, 0.0025, " b")
				.describe("Height of the reported hop. Any value above zero works; smaller values keep the server position closer to yours.")
				.visibleWhen(() -> mode.is("Packet")));
		interval = add(new NumberSetting("Min interval", 0, 0, 1000, 25, " ms")
				.describe("Minimum time between packet crits. Raise this if the server corrects your position.")
				.visibleWhen(() -> mode.is("Packet")));
		hopHeight = add(new NumberSetting("Hop height", 0.2, 0.08, 0.42, 0.01, " b/t")
				.describe("Upward speed of the mini jump. 0.42 is a full jump; lower values land the crit sooner.")
				.visibleWhen(() -> mode.is("Mini jump")));
		timeout = add(new NumberSetting("Hold time", 14, 4, 30, 1, " ticks")
				.describe("How long an attack can wait for the falling tick before it is cancelled.")
				.visibleWhen(() -> !mode.is("Packet")));
		holdIfMoving = add(new BoolSetting("Hop while moving", true)
				.describe("Allows hopping while walking. Off keeps your speed when chasing and only hops while standing still.")
				.visibleWhen(() -> !mode.is("Packet")));
		group();
		resetSprint = add(new BoolSetting("Sprint reset", true)
				.describe("Sprinting prevents crits, so this briefly stops sprinting for the hit and then resumes."));
		particles = add(new BoolSetting("Crit particles", false)
				.describe("Shows crit particles locally right away instead of waiting for the server."));
		timeout.visibleWhen(() -> legit.get() || !mode.is("Packet"));
		holdIfMoving.visibleWhen(() -> legit.get() || !mode.is("Packet"));
		hideWhenLegit(legit, mode, offset, interval, hopHeight, resetSprint);
		on(TickEvent.class, e -> tick());
	}

	public static Criticals instance() {
		return TempleNzClient.modules() == null ? null : TempleNzClient.modules().get(Criticals.class);
	}

	public static void auraAttacking(boolean attacking) {
		auraAttack = attacking;
	}

	public static void attackFrom(Vec3 origin, boolean crit) {
		attackOrigin = origin;
		attackCrit = crit;
	}

	public static boolean packetCrits() {
		Criticals c = instance();
		return c != null && c.isEnabled() && c.mode.is("Packet") && !c.legit.get();
	}

	public static boolean eligible(LocalPlayer p) {
		return !p.isInWater() && !p.isInLava() && !p.onClimbable() && !p.isPassenger()
				&& !p.isFallFlying() && !p.getAbilities().flying && !p.hasEffect(MobEffects.BLINDNESS);
	}

	public static boolean ready(LocalPlayer p) {
		return eligible(p) && !p.onGround() && p.fallDistance > 0 && p.getDeltaMovement().y < 0
				&& p.getAttackStrengthScale(0) > 0.9f;
	}

	public boolean beforeAttack(LocalPlayer p, Entity target) {
		applied = false;
		if (!isEnabled() || replaying || !applies(p, target)) {
			return false;
		}
		if (attackOrigin != null) {
			if (attackCrit && packetCrits()) {
				packetCrit(p, attackOrigin);
			}
			return false;
		}
		if (ready(p) && !p.isSprinting()) {
			pending = null;
			return false;
		}
		if (mode.is("Packet") && !legit.get()) {
			packetCrit(p, p.position());
			return false;
		}
		return defer(p, target);
	}

	public void afterAttack(LocalPlayer p, Entity target) {
		if (restoreSprint) {
			restoreSprint = false;
			if (p.isSprinting()) {
				p.connection.send(new ServerboundPlayerCommandPacket(p, ServerboundPlayerCommandPacket.Action.START_SPRINTING));
			}
		}
		if (applied && particles.get()) {
			p.crit(target);
		}
		applied = false;
	}

	public static boolean suppressSprint() {
		Criticals c = instance();
		return c != null && c.isEnabled() && c.pending != null;
	}

	private boolean applies(LocalPlayer p, Entity target) {
		if (!(target instanceof LivingEntity living) || !living.isAlive() || !eligible(p)) {
			return false;
		}
		if (onlyAura.get() && !auraAttack) {
			return false;
		}
		if (targets.is("Players") && !(target instanceof Player)
				|| targets.is("Hostile") && !(target instanceof net.minecraft.world.entity.monster.Enemy)) {
			return false;
		}
		return p.getAttackStrengthScale(0.5f) * 100f >= minCharge.get();
	}

	private void packetCrit(LocalPlayer p, Vec3 at) {
		long now = System.currentTimeMillis();
		if (now - lastPacketCrit < interval.get()) {
			return;
		}
		lastPacketCrit = now;
		stopSprint(p);
		double x = at.x;
		double y = at.y;
		double z = at.z;
		boolean collision = p.horizontalCollision;
		nz.temple.client.modules.movement.NoFall.untouched(() -> {
			p.connection.send(new ServerboundMovePlayerPacket.Pos(x, y + offset.get(), z, false, collision));
			p.connection.send(new ServerboundMovePlayerPacket.Pos(x, y, z, false, collision));
		});
		applied = true;
	}

	private void stopSprint(LocalPlayer p) {
		if (legit.get()) {
			p.setSprinting(false);
			return;
		}
		if (resetSprint.get() && p.isSprinting()) {
			p.connection.send(new ServerboundPlayerCommandPacket(p, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
			restoreSprint = true;
		}
	}

	private boolean defer(LocalPlayer p, Entity target) {
		if (!holdIfMoving.get() && p.onGround() && p.getDeltaMovement().horizontalDistanceSqr() > 0.004) {
			return false;
		}
		if (pending != target || attacker != p) {
			pending = target;
			attacker = p;
			deadline = p.tickCount + timeout.getInt();
		}
		hop(p);
		return true;
	}

	private void hop(LocalPlayer p) {
		p.setSprinting(false);
		if (!p.onGround()) {
			return;
		}
		if (legit.get()) {
			nz.temple.client.util.Keys.press(Minecraft.getInstance().options.keyJump, 1);
		} else if (mode.is("Jump")) {
			p.jumpFromGround();
		} else {
			Vec3 v = p.getDeltaMovement();
			p.setDeltaMovement(v.x, hopHeight.get(), v.z);
		}
	}

	private static boolean valid(LocalPlayer p, Entity target) {
		return target.isAlive() && target.level() == p.level() && p.hasLineOfSight(target)
				&& target.getBoundingBox().distanceToSqr(p.getEyePosition()) <= 36;
	}

	private void tick() {
		if (pending == null) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != attacker || mc.gameMode == null || mc.gui.screen() != null || !attacker.isAlive()
				|| attacker.tickCount > deadline || !eligible(attacker) || !valid(attacker, pending)) {
			pending = null;
			return;
		}
		attacker.setSprinting(false);
		if (ready(attacker)) {
			Entity target = pending;
			pending = null;
			replaying = true;
			try {
				mc.gameMode.attack(attacker, target);
				nz.temple.client.compat.Players.swing(attacker, InteractionHand.MAIN_HAND);
				if (particles.get()) {
					attacker.crit(target);
				}
			} finally {
				replaying = false;
			}
		}
	}

	@Override
	protected void onDisable() {
		pending = null;
		attacker = null;
		replaying = false;
		restoreSprint = false;
		applied = false;
	}
}
