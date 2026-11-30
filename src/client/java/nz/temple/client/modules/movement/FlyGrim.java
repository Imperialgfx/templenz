package nz.temple.client.modules.movement;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;
import nz.temple.client.util.GrimLenience;
import nz.temple.client.util.Motion;
import nz.temple.setting.NumberSetting;

final class FlyGrim {
	private FlyGrim() {
	}

	static void tick(LocalPlayer player, Input k, NumberSetting speed, NumberSetting vertical) {
		if (!GrimLenience.hardCollision(player)) {
			return;
		}
		Vec3 flat = Motion.wishDirection(player).scale(speed.get());
		double y = k.jump() ? vertical.get() : k.shift() ? -vertical.get() : 0.08;
		player.setDeltaMovement(GrimLenience.stepTowards(player.getDeltaMovement(), new Vec3(flat.x, y, flat.z)));
		player.fallDistance = 0;
	}
}
