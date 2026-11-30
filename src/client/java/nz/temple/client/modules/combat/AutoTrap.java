package nz.temple.client.modules.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import nz.temple.client.util.Targets;
import nz.temple.event.TickEvent;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.ModeSetting;
import nz.temple.setting.NumberSetting;

import java.util.ArrayList;
import java.util.List;

public final class AutoTrap extends PlaceModule {
	private final NumberSetting targetRange;
	private final ModeSetting shape;
	private final BoolSetting onlyInHole;
	private final BoolSetting ignoreNaked;
	private final BoolSetting disableWhenDone;

	public AutoTrap() {
		super("Auto Trap", "Builds a cage of obsidian around the nearest enemy.");
		group();
		targetRange = add(new NumberSetting("Target range", 5, 2, 8, 0.5, " m").describe("How far away the enemy can be."));
		shape = add(new ModeSetting("Shape", List.of("Top", "Head", "Full", "Full + roof"), "Full + roof")
				.describe("Top places a roof only. Head surrounds their head. Full surrounds feet and head. Full + roof builds the full "
						+ "cage."));
		onlyInHole = add(new BoolSetting("Only in hole", false)
				.describe("Only trap enemies already standing in a hole."));
		ignoreNaked = add(new BoolSetting("Ignore naked", false).describe("Skip players with no armour."));
		disableWhenDone = add(new BoolSetting("Off when done", false).describe("Turn off once the cage is finished."));
		on(TickEvent.class, e -> tick());
	}

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null || mc.gameMode == null || !hasBlocks(player)) {
			return;
		}
		Player target = Targets.nearestEnemy(player, targetRange.get(), ignoreNaked.get());
		if (target == null || onlyInHole.get() && !Targets.inHole(target)) {
			return;
		}
		List<BlockPos> wanted = positions(target);
		if (placeAll(player, wanted) == 0 && disableWhenDone.get() && done(mc, wanted)) {
			setEnabled(false);
		}
	}

	private static boolean done(Minecraft mc, List<BlockPos> wanted) {
		for (BlockPos p : wanted) {
			if (nz.temple.client.util.Place.replaceable(mc.level, p)) {
				return false;
			}
		}
		return true;
	}

	private List<BlockPos> positions(Player target) {
		BlockPos feet = Targets.feet(target);
		List<BlockPos> out = new ArrayList<>();
		boolean full = shape.is("Full") || shape.is("Full + roof");
		boolean roof = shape.is("Top") || shape.is("Full + roof");
		if (full) {
			for (Direction d : Direction.Plane.HORIZONTAL) {
				out.add(feet.relative(d).below());
			}
			for (Direction d : Direction.Plane.HORIZONTAL) {
				out.add(feet.relative(d));
			}
		}
		if (full || shape.is("Head") || roof) {
			for (Direction d : Direction.Plane.HORIZONTAL) {
				out.add(feet.above().relative(d));
			}
		}
		if (roof) {
			out.add(feet.above(2).relative(Direction.NORTH));
			out.add(feet.above(2));
		}
		return out;
	}
}
