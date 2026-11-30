package nz.temple.client.modules.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import nz.temple.client.util.GrimLenience;
import nz.temple.client.util.Keys;
import nz.temple.setting.NumberSetting;

final class SpeedGrim {
	private SpeedGrim() {
	}

	static void tick(LocalPlayer player, Vec3 dir, NumberSetting multiplier) {
		if (player.onGround() && !player.isShiftKeyDown()) {
			Keys.press(Minecraft.getInstance().options.keyJump, 1);
		}
		Vec3 v = player.getDeltaMovement();
		if (GrimLenience.hardCollision(player)) {
			double cap = 0.2873 * multiplier.get() * 2;
			Vec3 to = GrimLenience.stepTowards(v, new Vec3(dir.x * cap, v.y, dir.z * cap));
			player.setDeltaMovement(to.x, v.y, to.z);
			return;
		}
		int pushers = GrimLenience.pushers(player);
		if (pushers > 0) {
			double add = GrimLenience.PUSH_PER_ENTITY * pushers;
			player.setDeltaMovement(v.x + dir.x * add, v.y, v.z + dir.z * add);
		}
	}
}
