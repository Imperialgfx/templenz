package nz.temple.client.modules.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import nz.temple.client.render.WorldEsp;
import nz.temple.client.util.AimSmoother;
import nz.temple.client.util.Blast;
import nz.temple.client.util.DetachedCamera;
import nz.temple.client.util.Hotbar;
import nz.temple.client.util.LegitAim;
import nz.temple.client.util.Place;
import nz.temple.client.util.Rotations;
import nz.temple.client.util.Targets;
import nz.temple.event.TickEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.ColorSetting;
import nz.temple.setting.ModeSetting;
import nz.temple.setting.NumberSetting;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class CrystalAura extends Module {
	private final BoolSetting legit;
	private final ModeSetting mode;
	private final NumberSetting aimSpeed;
	private final NumberSetting aimSmoothing;
	private final NumberSetting targetRange;
	private final BoolSetting ignoreNaked;
	private final BoolSetting place;
	private final NumberSetting placeRange;
	private final NumberSetting placeDelay;
	private final BoolSetting breakCrystals;
	private final NumberSetting breakRange;
	private final NumberSetting breakDelay;
	private final ModeSetting breakWhich;
	private final NumberSetting minDamage;
	private final NumberSetting maxSelf;
	private final BoolSetting antiSuicide;
	private final NumberSetting facePlaceHealth;
	private final BoolSetting facePlaceHole;
	private final ModeSetting switchMode;
	private final BoolSetting rotate;
	private final BoolSetting throughWalls;
	private final BoolSetting pauseEating;
	private final NumberSetting pauseHealth;
	private final ModeSetting swing;
	private final BoolSetting render;
	private final ColorSetting color;

	private int placeTimer;
	private int breakTimer;
	private BlockPos lastPlace;
	private int shownTicks;
	private final Map<Integer, Long> hitCrystals = new HashMap<>();
	private Player target;
	private EndCrystal aimCrystal;
	private BlockPos aimBase;
	private Vec3 aimPoint;
	private int aimTicks;

	public CrystalAura() {
		super("Crystal Aura", Category.HVH, "Places and breaks end crystals to damage nearby enemies, using the game's explosion "
				+ "calculations. Legit mode uses your real view and only clicks what your crosshair is on.");
		legit = add(new BoolSetting("Legit", false)
				.describe("Turns your camera to the crystal or block, switches hotbar slots normally and only clicks when the crosshair is "
						+ "on it, within vanilla reach and never through walls."));
		mode = add(new ModeSetting("Mode", List.of("Packet", "Legit"), "Packet").internal());
		mode.addListener(() -> {
			if (mode.is("Legit")) {
				legit.set(true);
				mode.set("Packet");
			}
		});
		aimSpeed = add(new NumberSetting("Aim speed", 30, 5, 90, 1, "°/t")
				.describe("How fast the view turns toward the next crystal or block.")
				.visibleWhen(this::legit));
		aimSmoothing = add(new NumberSetting("Aim smoothing", 40, 0, 100, 5, "%")
				.describe("Higher values slow the turn down more as it approaches the target.")
				.visibleWhen(this::legit));
		targetRange = add(new NumberSetting("Target range", 11, 4, 16, 0.5, " m")
				.describe("How far away an enemy can be. Crystals only do damage within 12 blocks."));
		ignoreNaked = add(new BoolSetting("Ignore naked", false).describe("Skip players with no armour."));
		group();
		place = add(new BoolSetting("Place", true).describe("Place new crystals."));
		placeRange = add(new NumberSetting("Place range", 4.5, 1, 6, 0.1, " m")
				.describe("How far from your eyes a crystal may be placed. Legit mode never goes past your real reach.")
				.visibleWhen(place::get));
		placeDelay = add(new NumberSetting("Place delay", 1, 0, 20, 1, " ticks")
				.describe("Ticks between placements.")
				.visibleWhen(place::get));
		breakCrystals = add(new BoolSetting("Break", true).describe("Break crystals near the enemy."));
		breakRange = add(new NumberSetting("Break range", 4.5, 1, 6, 0.1, " m")
				.describe("How far away a crystal can be hit. Legit mode never goes past your real reach.")
				.visibleWhen(breakCrystals::get));
		breakDelay = add(new NumberSetting("Break delay", 1, 0, 20, 1, " ticks")
				.describe("Ticks between breaks.")
				.visibleWhen(breakCrystals::get));
		breakWhich = add(new ModeSetting("Break which", List.of("Smart", "Own", "All"), "Smart")
				.describe("Smart breaks any crystal that does enough damage to the enemy. Own only breaks crystals you placed. All breaks "
						+ "every crystal in range.")
				.visibleWhen(breakCrystals::get));
		group();
		minDamage = add(new NumberSetting("Min damage", 6, 0, 36, 0.5, " hp")
				.describe("Only use a crystal that deals at least this much to the enemy."));
		maxSelf = add(new NumberSetting("Max self damage", 8, 0, 36, 0.5, " hp")
				.describe("Never use a crystal that would deal more than this to you."));
		antiSuicide = add(new BoolSetting("Anti suicide", true)
				.describe("Never uses a crystal that could kill you or pop your totem."));
		facePlaceHealth = add(new NumberSetting("Face place at", 8, 0, 36, 0.5, " hp")
				.describe("At or below this enemy health, any amount of damage is accepted. 0 disables it."));
		facePlaceHole = add(new BoolSetting("Face place in hole", false)
				.describe("Accept any damage when the enemy is in a hole."));
		group();
		switchMode = add(new ModeSetting("Switch", List.of("None", "Normal", "Silent"), "Silent")
				.describe("None only places while holding crystals. Normal switches to crystals and stays. Silent switches for the "
						+ "placement and back. Legit mode always uses Normal."));
		rotate = add(new BoolSetting("Rotate", true).describe("Face each crystal or block before using it.")
				.visibleWhen(() -> !legit()));
		throughWalls = add(new BoolSetting("Through walls", true)
				.describe("Allow placing and breaking where you cannot see.")
				.visibleWhen(() -> !legit()));
		pauseEating = add(new BoolSetting("Pause while eating", true).describe("Hold off while you eat or drink."));
		pauseHealth = add(new NumberSetting("Pause below", 0, 0, 20, 0.5, " hp")
				.describe("Stop completely when your health is at or below this. 0 never pauses."));
		swing = add(new ModeSetting("Swing", List.of("Client", "Packet", "None"), "Client").describe("Swing animation.")
				.visibleWhen(() -> !legit()));
		group();
		render = add(new BoolSetting("Render", true).describe("Highlight the block the last crystal went on."));
		color = add(new ColorSetting("Color", 0xFFE8C872).themed().describe("Highlight colour.").visibleWhen(render::get));
		hideWhenLegit(legit, rotate, throughWalls, swing, switchMode);
		on(TickEvent.class, e -> tick());
	}

	public Player target() {
		return isEnabled() ? target : null;
	}

	private boolean legit() {
		return legit.get();
	}

	@Override
	protected void onDisable() {
		target = null;
		lastPlace = null;
		hitCrystals.clear();
		clearAim();
	}

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (shownTicks > 0 && --shownTicks == 0) {
			lastPlace = null;
		}
		if (player == null || mc.level == null || mc.gameMode == null || player.isDeadOrDying()) {
			target = null;
			clearAim();
			return;
		}
		if (pauseEating.get() && player.isUsingItem() || pauseHealth.get() > 0 && player.getHealth() + player.getAbsorptionAmount() <= pauseHealth.get()) {
			clearAim();
			return;
		}
		List<Player> enemies = Targets.enemies(player, targetRange.get(), ignoreNaked.get());
		target = enemies.isEmpty() ? null : enemies.get(0);
		if (target == null) {
			clearAim();
			return;
		}
		long now = System.currentTimeMillis();
		hitCrystals.values().removeIf(t -> now - t > 1000);
		breakTimer--;
		placeTimer--;
		if (legit()) {
			legitTick(mc, player, enemies);
			return;
		}
		if (breakCrystals.get() && breakTimer <= 0) {
			EndCrystal crystal = chooseBreak(mc, player, enemies, breakRange.get(), throughWalls.get());
			if (crystal != null) {
				face(player, crystal.getBoundingBox().getCenter());
				attack(mc, player, crystal);
			}
		}
		if (place.get() && placeTimer <= 0) {
			placeBest(mc, player, enemies);
		}
	}

	private void legitTick(Minecraft mc, LocalPlayer player, List<Player> enemies) {
		if (mc.gui.screen() != null || DetachedCamera.active()) {
			clearAim();
			return;
		}
		double blockReach = Math.min(placeRange.get(), player.blockInteractionRange());
		double entityReach = Math.min(breakRange.get(), player.entityInteractionRange());
		if (++aimTicks > 20 || aimCrystal != null && (!aimCrystal.isAlive() || !player.hasLineOfSight(aimCrystal))
				|| aimBase != null && !canPlaceOn(mc, aimBase)) {
			clearAim();
		}
		if (aimCrystal == null && aimBase == null) {
			EndCrystal crystal = breakCrystals.get() ? chooseBreak(mc, player, enemies, entityReach, false) : null;
			if (crystal != null) {
				aimCrystal = crystal;
				aimPoint = crystal.getBoundingBox().getCenter();
			} else if (place.get() && (crystalHand(player) != null || !switchMode.is("None"))) {
				BlockPos base = choosePlace(mc, player, enemies, blockReach, true);
				Vec3 point = base == null ? null : LegitAim.visiblePoint(player, base, blockReach);
				if (point != null) {
					aimBase = base;
					aimPoint = point;
				}
			}
			aimTicks = 0;
		}
		if (aimPoint == null) {
			return;
		}
		if (aimCrystal != null) {
			aimPoint = aimCrystal.getBoundingBox().getCenter();
		}
		AimSmoother.look(player, aimPoint, aimSpeed.getFloat(), aimSmoothing.getFloat() / 100f);
		if (aimCrystal != null) {
			if (breakTimer <= 0 && LegitAim.onEntity(aimCrystal)) {
				attack(mc, player, aimCrystal);
				clearAim();
			}
			return;
		}
		InteractionHand hand = crystalHand(player);
		if (hand == null) {
			LegitAim.select(player, Hotbar.find(player, "end_crystal"));
			return;
		}
		BlockHitResult hit = LegitAim.blockUnderCrosshair(aimBase, null);
		if (placeTimer <= 0 && hit != null) {
			if (mc.gameMode.useItemOn(player, hand, hit).consumesAction()) {
				nz.temple.client.compat.Players.swing(player, hand);
				lastPlace = aimBase;
				shownTicks = 20;
				placeTimer = placeDelay.getInt();
			}
			clearAim();
		}
	}

	private void clearAim() {
		aimCrystal = null;
		aimBase = null;
		aimPoint = null;
		aimTicks = 0;
	}

	private EndCrystal chooseBreak(Minecraft mc, LocalPlayer player, List<Player> enemies, double range, boolean walls) {
		Vec3 eye = player.getEyePosition();
		EndCrystal best = null;
		float bestDamage = 0;
		for (EndCrystal crystal : mc.level.getEntitiesOfClass(EndCrystal.class, player.getBoundingBox().inflate(range + 1))) {
			if (!crystal.isAlive() || crystal.getBoundingBox().distanceToSqr(eye) > range * range
					|| !walls && !player.hasLineOfSight(crystal)) {
				continue;
			}
			Long hitAt = hitCrystals.get(crystal.getId());
			if (hitAt != null && System.currentTimeMillis() - hitAt < 150) {
				continue;
			}
			if (breakWhich.is("Own") && (lastPlace == null || !crystal.blockPosition().below().equals(lastPlace))) {
				continue;
			}
			float self = Blast.damage(player, crystal.position(), Blast.CRYSTAL);
			if (!safe(player, self)) {
				continue;
			}
			float damage = breakWhich.is("All") ? 1 : bestAgainst(enemies, crystal.position());
			if (damage <= 0 && !breakWhich.is("Own")) {
				damage = Math.min(0.5f, anyAgainst(enemies, crystal.position()) * 0.05f);
			} else if (damage <= 0) {
				damage = 0.25f;
			}
			if (damage > bestDamage) {
				bestDamage = damage;
				best = crystal;
			}
		}
		return best;
	}

	private BlockPos choosePlace(Minecraft mc, LocalPlayer player, List<Player> enemies, double range, boolean mustSee) {
		Vec3 eye = player.getEyePosition();
		int r = (int) Math.ceil(range);
		BlockPos origin = BlockPos.containing(eye);
		BlockPos best = null;
		float bestScore = 0;
		for (BlockPos base : BlockPos.betweenClosed(origin.offset(-r, -r - 1, -r), origin.offset(r, r, r))) {
			if (Vec3.atCenterOf(base).add(0, 0.5, 0).distanceToSqr(eye) > range * range || !canPlaceOn(mc, base)) {
				continue;
			}
			Vec3 at = new Vec3(base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5);
			float damage = bestAgainst(enemies, at);
			if (damage <= 0) {
				continue;
			}
			float self = Blast.damage(player, at, Blast.CRYSTAL);
			if (!safe(player, self)) {
				continue;
			}
			if (mustSee && !visible(mc, player, base)) {
				continue;
			}
			float score = damage - self * 0.5f;
			if (score > bestScore) {
				bestScore = score;
				best = base.immutable();
			}
		}
		return best;
	}

	private float bestAgainst(List<Player> enemies, Vec3 at) {
		float best = 0;
		for (Player enemy : enemies) {
			if (enemy.distanceToSqr(at) > 144) {
				continue;
			}
			float damage = Blast.damage(enemy, at, Blast.CRYSTAL);
			if (damage >= needed(enemy) && damage > best) {
				best = damage;
			}
		}
		return best;
	}

	private static float anyAgainst(List<Player> enemies, Vec3 at) {
		float best = 0;
		for (Player enemy : enemies) {
			if (enemy.distanceToSqr(at) <= 144) {
				best = Math.max(best, Blast.damage(enemy, at, Blast.CRYSTAL));
			}
		}
		return best;
	}

	private float needed(Player enemy) {
		float health = enemy.getHealth() + enemy.getAbsorptionAmount();
		if (facePlaceHealth.get() > 0 && health <= facePlaceHealth.get() || facePlaceHole.get() && Targets.inHole(enemy)) {
			return Math.min(minDamage.getFloat(), 1.5f);
		}
		return minDamage.getFloat();
	}

	private boolean safe(LocalPlayer player, float self) {
		if (self > maxSelf.get()) {
			return false;
		}
		return !antiSuicide.get() || self < player.getHealth() + player.getAbsorptionAmount() - 1;
	}

	private void attack(Minecraft mc, LocalPlayer player, EndCrystal crystal) {
		mc.gameMode.attack(player, crystal);
		swing(player, InteractionHand.MAIN_HAND);
		hitCrystals.put(crystal.getId(), System.currentTimeMillis());
		breakTimer = breakDelay.getInt();
	}

	private void placeBest(Minecraft mc, LocalPlayer player, List<Player> enemies) {
		InteractionHand hand = crystalHand(player);
		int slot = hand == null ? Hotbar.find(player, "end_crystal") : -1;
		if (hand == null && (slot < 0 || switchMode.is("None"))) {
			return;
		}
		BlockPos best = choosePlace(mc, player, enemies, placeRange.get(), !throughWalls.get());
		if (best == null) {
			return;
		}
		Vec3 click = new Vec3(best.getX() + 0.5, best.getY() + 1, best.getZ() + 0.5);
		face(player, click);
		BlockHitResult hit = new BlockHitResult(click, Direction.UP, best, false);
		if (hand != null) {
			mc.gameMode.useItemOn(player, hand, hit);
			swing(player, hand);
		} else {
			try (Hotbar.Swap crystals = Hotbar.swap(player, slot)) {
				mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
				swing(player, InteractionHand.MAIN_HAND);
				if (!switchMode.is("Silent")) {
					crystals.keep();
				}
			}
		}
		lastPlace = best;
		shownTicks = 20;
		placeTimer = placeDelay.getInt();
	}

	private static InteractionHand crystalHand(LocalPlayer player) {
		if (Place.item("end_crystal").test(player.getOffhandItem())) {
			return InteractionHand.OFF_HAND;
		}
		if (Place.item("end_crystal").test(player.getMainHandItem())) {
			return InteractionHand.MAIN_HAND;
		}
		return null;
	}

	private static boolean canPlaceOn(Minecraft mc, BlockPos base) {
		String id = Place.path(mc.level.getBlockState(base));
		if (!id.equals("obsidian") && !id.equals("bedrock")) {
			return false;
		}
		BlockPos above = base.above();
		if (!mc.level.isEmptyBlock(above)) {
			return false;
		}
		AABB space = new AABB(above.getX(), above.getY(), above.getZ(), above.getX() + 1, above.getY() + 2, above.getZ() + 1);
		for (Entity e : mc.level.getEntities((Entity) null, space)) {
			if (!e.isRemoved() && !(e instanceof EndCrystal crystal && !crystal.isAlive())) {
				return false;
			}
		}
		return true;
	}

	private static boolean visible(Minecraft mc, LocalPlayer player, BlockPos base) {
		Vec3 top = new Vec3(base.getX() + 0.5, base.getY() + 1.0, base.getZ() + 0.5);
		var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(player.getEyePosition(), top,
				net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
		return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.getBlockPos().equals(base);
	}

	private void face(LocalPlayer player, Vec3 at) {
		if (!rotate.get()) {
			return;
		}
		float[] look = Rotations.toward(player.getEyePosition(), at, player.getYRot());
		player.connection.send(new ServerboundMovePlayerPacket.Rot(look[0], look[1], player.onGround(), player.horizontalCollision));
	}

	private void swing(LocalPlayer player, InteractionHand hand) {
		if (legit()) {
			nz.temple.client.compat.Players.swing(player, hand);
			return;
		}
		switch (swing.get()) {
			case "Client" -> nz.temple.client.compat.Players.swing(player, hand);
			case "Packet" -> nz.temple.client.compat.Players.swingPacket(player, hand);
			default -> {
			}
		}
	}

	public void collect(List<WorldEsp.Box> out) {
		if (isEnabled() && render.get() && lastPlace != null) {
			int c = color.get();
			out.add(new WorldEsp.Box(new AABB(lastPlace), 0xFF000000 | (c & 0xFFFFFF), (60 << 24) | (c & 0xFFFFFF), 0.01f));
		}
	}
}
