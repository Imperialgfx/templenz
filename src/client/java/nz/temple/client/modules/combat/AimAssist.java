package nz.temple.client.modules.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import nz.temple.client.TempleNzClient;
import nz.temple.client.render.Draw2D;
import nz.temple.client.render.LevelProjection;
import nz.temple.client.util.AimSmoother;
import nz.temple.client.util.TargetFilter;
import nz.temple.event.HudRenderEvent;
import nz.temple.event.TickEvent;
import nz.temple.event.WorldLeaveEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.ColorSetting;
import nz.temple.setting.EntitySelection;
import nz.temple.setting.NumberSetting;
import nz.temple.util.TickCooldown;

import java.util.List;

public final class AimAssist extends Module {
	private final NumberSetting range;
	private final NumberSetting fov;
	private final NumberSetting strength;
	private final NumberSetting smoothing;
	private final EntitySelection targets;
	private final BoolSetting ignoreFriends;
	private final BoolSetting weaponsOnly;
	private final BoolSetting legit;
	private final BoolSetting autoAttack;
	private final NumberSetting attackCharge;
	private final BoolSetting drawFov;
	private final ColorSetting fovColor;
	private final TargetFilter filter;
	private final TickCooldown reaction = new TickCooldown();
	private Entity seen;
	private float needed;
	private int ownClaim = -1;

	public AimAssist() {
		super("Aim Assist", Category.COMBAT, "Pulls your aim toward the nearest target in front of you, and can attack it without clicking.");
		legit = add(new BoolSetting("Legit", false)
				.describe("Only assists while you are clicking (or while Attack without clicking is on), only toward visible targets, "
						+ "and moves toward the nearest point of the hitbox gradually instead of snapping to the head."));
		range = add(new NumberSetting("Range", 5, 2, 8, 0.1, " m")
				.describe("Only assist toward targets this close."));
		fov = add(new NumberSetting("Aim FOV", 60, 10, 180, 5, " deg")
				.describe("Only targets inside this cone in front of you count."));
		strength = add(new NumberSetting("Strength", 25, 1, 100, 1, "%")
				.describe("How fast aim may turn toward the target. Lower values look more natural."));
		smoothing = add(new NumberSetting("Smoothing", 70, 0, 100, 5, "%")
				.describe("How gently the aim eases onto the target. Higher is softer and slower to settle, 0 is the quickest."));
		group("Attack");
		autoAttack = add(new BoolSetting("Attack without clicking", false)
				.describe("Aims and attacks on its own once a target is inside Aim FOV and range, without holding the attack button. "
						+ "It attacks the target once the crosshair is on it and the attack is charged."));
		attackCharge = add(new NumberSetting("Attack charge", 90, 0, 100, 1, "%")
				.describe("Required attack charge before each hit. 100% deals full damage. Legit instead waits a human reaction "
						+ "delay and varies the charge between 90% and full.")
				.visibleWhen(() -> autoAttack.get() && !legit.get()));
		group("FOV circle");
		drawFov = add(new BoolSetting("Draw FOV", false)
				.describe("Draws a circle on screen showing the Aim FOV, so you can see which targets count."));
		fovColor = add(new ColorSetting("FOV color", 0x99FFFFFF).describe("Colour of the FOV circle.")
				.visibleWhen(drawFov::get));
		group();
		targets = add(new EntitySelection("Targets", List.of("minecraft:player"))
				.describe("Which entities to assist toward. Players by default. In the picker, type a category such as monster and "
						+ "press All to add a whole group."));
		ignoreFriends = add(new BoolSetting("Ignore friends", true).describe("Never assist toward friends."));
		weaponsOnly = add(new BoolSetting("Weapons only", false).describe("Only assist while holding a weapon."));
		filter = TargetFilter.of(targets).ignoreFriends(ignoreFriends::get);
		on(TickEvent.class, e -> tick());
		on(WorldLeaveEvent.class, e -> seen = null);
		on(HudRenderEvent.class, e -> {
			if (drawFov.get() && e.context() instanceof TempleNzClient.HudFrame frame) {
				drawFov(frame.graphics());
			}
		});
	}

	@Override
	protected void onDisable() {
		seen = null;
	}

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		reaction.tick();
		if (player == null || mc.level == null || mc.gui.screen() != null) {
			seen = null;
			return;
		}
		if (weaponsOnly.get()) {
			String p = nz.temple.client.util.Inv.path(player.getMainHandItem());
			if (!p.contains("sword") && !p.contains("axe") && !p.contains("mace") && !p.contains("trident")) {
				return;
			}
		}
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		double maxSq = range.get() * range.get();
		LivingEntity best = null;
		double bestAngle = Math.toRadians(fov.get() / 2.0);
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (!(entity instanceof LivingEntity living) || !filter.accepts(player, living)) {
				continue;
			}
			if (entity.distanceToSqr(eye.x, eye.y, eye.z) > maxSq) {
				continue;
			}
			Vec3 to = living.getEyePosition().subtract(eye).normalize();
			double angle = Math.acos(Math.max(-1, Math.min(1, look.dot(to))));
			if (angle < bestAngle) {
				bestAngle = angle;
				best = living;
			}
		}
		if (best == null) {
			seen = null;
			return;
		}
		float smooth = smoothing.getFloat() / 100f;
		if (legit.get() && (!autoAttack.get() && !mc.options.keyAttack.isDown() || !player.hasLineOfSight(best))) {
			return;
		}
		if (AimSmoother.claims() == ownClaim || !AimSmoother.active(player)) {
			if (legit.get()) {
				AimSmoother.aim(player, best, t -> nz.temple.client.util.LegitAim.nearestPoint(player, t),
						(float) (strength.get() / 100.0 * 20), smooth);
			} else {
				AimSmoother.aim(player, best, LivingEntity::getEyePosition, (float) (strength.get() / 100.0 * 40), smooth);
			}
			ownClaim = AimSmoother.claims();
		}
		if (autoAttack.get()) {
			attack(mc, player, best);
		}
	}

	private void attack(Minecraft mc, LocalPlayer player, LivingEntity target) {
		if (mc.gameMode == null || player.isUsingItem() || player.isHandsBusy() || player.isSpectator()) {
			return;
		}
		if (!(mc.hitResult instanceof EntityHitResult hit) || hit.getEntity() != target) {
			seen = null;
			return;
		}
		LivingEntity living = target;
		if (legit.get()) {
			if (living != seen) {
				seen = living;
				reaction.startMillis(nz.temple.client.util.Human.reactionMs());
				needed = (float) nz.temple.client.util.Human.around(0.96, 0.03, 0.9, 1.0);
			}
			if (!reaction.ready() || player.getAttackStrengthScale(0.5f) < needed) {
				return;
			}
			needed = (float) nz.temple.client.util.Human.around(0.96, 0.03, 0.9, 1.0);
		} else if (player.getAttackStrengthScale(0.5f) < attackCharge.get() / 100f) {
			return;
		}
		if (nz.temple.client.util.CombatAttacks.attack(this, player, living)) {
			nz.temple.client.compat.Players.swing(player, InteractionHand.MAIN_HAND);
			player.resetAttackStrengthTicker();
		}
	}

	private void drawFov(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		float focal = LevelProjection.focalY();
		double half = Math.toRadians(fov.get() / 2.0);
		if (focal <= 0 || mc.gui.screen() != null || half >= Math.toRadians(89)) {
			return;
		}
		float w = mc.getWindow().getGuiScaledWidth();
		float h = mc.getWindow().getGuiScaledHeight();
		float r = (float) (Math.tan(half) * focal * h / 2);
		if (r > Math.hypot(w, h)) {
			return;
		}
		float cx = w / 2f;
		float cy = h / 2f;
		int segments = Math.max(32, Math.min(160, (int) (r / 2)));
		int colour = fovColor.get();
		for (int i = 0; i < segments; i++) {
			double a0 = i * Math.PI * 2 / segments;
			double a1 = (i + 1) * Math.PI * 2 / segments;
			Draw2D.line(g, cx + (float) (Math.cos(a0) * r), cy + (float) (Math.sin(a0) * r),
					cx + (float) (Math.cos(a1) * r), cy + (float) (Math.sin(a1) * r), 1, colour);
		}
	}
}
