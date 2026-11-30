package nz.temple.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

public final class Targets {
	private static final TargetFilter ENEMIES = TargetFilter.players().ignoreFriends();
	private static final TargetFilter ARMOURED_ENEMIES = TargetFilter.players().ignoreFriends().ignoreNaked(() -> true);

	private Targets() {
	}

	public static List<Player> enemies(LocalPlayer self, double range, boolean ignoreNaked) {
		List<Player> out = new ArrayList<>();
		for (LivingEntity e : (ignoreNaked ? ARMOURED_ENEMIES : ENEMIES).within(self, range, TargetFilter.Distance.POSITION)) {
			out.add((Player) e);
		}
		return out;
	}

	public static Player nearestEnemy(LocalPlayer self, double range, boolean ignoreNaked) {
		List<Player> list = enemies(self, range, ignoreNaked);
		return list.isEmpty() ? null : list.get(0);
	}

	public static BlockPos feet(Player p) {
		return BlockPos.containing(p.getX(), p.getY() + 0.2, p.getZ());
	}

	public static boolean inHole(Player p) {
		Minecraft mc = Minecraft.getInstance();
		BlockPos f = feet(p);
		for (Direction d : Direction.Plane.HORIZONTAL) {
			if (!Place.solid(mc.level, f.relative(d))) {
				return false;
			}
		}
		return true;
	}
}
