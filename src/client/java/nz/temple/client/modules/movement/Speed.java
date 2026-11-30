package nz.temple.client.modules.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import nz.temple.client.util.Motion;
import nz.temple.client.util.Steering;
import nz.temple.event.TickEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.ModeSetting;
import nz.temple.setting.NumberSetting;

import java.util.List;

public final class Speed extends Module {
	private final nz.temple.setting.BoolSetting legit;
	private final ModeSetting profile;
	private final NumberSetting multiplier;

	public Speed() {
		super("Speed", Category.MOVEMENT, "Increases your ground speed. The safer mode only changes grounded movement. Follows Target "
				+ "Strafe's path while it is active.");
		legit = add(new nz.temple.setting.BoolSetting("Legit", false)
				.describe("Sprint-jumps using your sprint and jump keys only. This is the fastest way to move in vanilla and makes no "
						+ "velocity changes."));
		profile = add(new ModeSetting("Profile", List.of("Standard", "Conservative", "Sprint hop", "Grim"), "Sprint hop")
				.describe("Sprint hop uses normal jumps without changing horizontal velocity. Grim sprint-hops and adds only the speed Grim "
						+ "allows: extra speed while other players or mobs are touching you, and much more within a block of a boat or "
						+ "shulker. The other modes change velocity directly and may be corrected by the server."));
		multiplier = add(new NumberSetting("Multiplier", 1.4, 1, 4, 0.1, "x")
				.describe("Speed multiplier. 1x is vanilla speed."));
		hideWhenLegit(legit, profile, multiplier);
		on(TickEvent.class, e -> tick());
	}

	public boolean hopping(LocalPlayer player) {
		return isEnabled() && (profile.is("Sprint hop") || profile.is("Grim") || legit.get()) && player != null && !player.isInWater() && !player.isInLava();
	}

	private void tick() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (legit.get()) {
			var options = Minecraft.getInstance().options;
			if (player != null && Minecraft.getInstance().gui.screen() == null && !player.isInWater() && !player.isShiftKeyDown()
					&& (Motion.keys(player).forward() || nz.temple.client.util.Steering.direction(player) != null)) {
				nz.temple.client.util.Keys.press(options.keySprint, 2);
				if (player.onGround()) {
					nz.temple.client.util.Keys.press(options.keyJump, 1);
				}
			}
			return;
		}
		if (player == null || !player.onGround() && player.getDeltaMovement().horizontalDistanceSqr() < 1e-4) {
			return;
		}
		if (profile.is("Conservative") && !player.onGround()) {
			return;
		}
		if (Minecraft.getInstance().gui.screen() != null || player.isInWater() || player.isInLava()
				|| player.isFallFlying() || player.isPassenger() || player.isUsingItem()) return;
		Vec3 steered = Steering.direction(player);
		Vec3 dir = steered != null ? steered : Motion.wishDirection(player);
		if (dir.lengthSqr() < 1e-6) {
			return;
		}
		if (profile.is("Grim")) {
			SpeedGrim.tick(player, dir, multiplier);
			return;
		}
		if (profile.is("Sprint hop")) {
			if (player.onGround() && !player.isShiftKeyDown()) {
				nz.temple.client.util.Keys.press(Minecraft.getInstance().options.keyJump, 1);
			} else if (steered != null) {
				Vec3 v = player.getDeltaMovement();
				double speed = Math.sqrt(v.x * v.x + v.z * v.z);
				player.setDeltaMovement(dir.x * speed, v.y, dir.z * speed);
			}
			return;
		}
		double effectiveMultiplier = profile.is("Conservative") ? Math.min(multiplier.get(), 1.15) : multiplier.get();
		double base = 0.2873 * effectiveMultiplier;
		Vec3 v = player.getDeltaMovement();
		player.setDeltaMovement(dir.x * base, v.y, dir.z * base);
	}
}
