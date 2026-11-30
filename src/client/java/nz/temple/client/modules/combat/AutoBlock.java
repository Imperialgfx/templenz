package nz.temple.client.modules.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import nz.temple.client.util.Keys;
import nz.temple.client.util.TargetFilter;
import nz.temple.event.TickEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.NumberSetting;
import nz.temple.util.TickCooldown;

public final class AutoBlock extends Module {
	private final NumberSetting range;
	private final BoolSetting ignoreFriends;
	private final BoolSetting legit;
	private final TargetFilter enemies;
	private final TickCooldown reaction = new TickCooldown();
	private boolean reacting;

	public AutoBlock() {
		super("Auto Block", Category.COMBAT, "Raises your shield when an enemy gets close. Requires a shield in your offhand.");
		legit = add(new BoolSetting("Legit", false)
				.describe("Only blocks after a human reaction delay, only against visible enemies facing you, and lowers the shield while "
						+ "you attack."));
		range = add(new NumberSetting("Range", 4, 2, 6, 0.1, " m")
				.describe("Block when an enemy is closer than this."));
		ignoreFriends = add(new BoolSetting("Ignore friends", true).describe("Do not block for friends."));
		enemies = TargetFilter.players().ignoreFriends(ignoreFriends::get);
		on(TickEvent.class, e -> tick());
	}

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		reaction.tick();
		if (player == null) {
			return;
		}
		boolean shield = nz.temple.client.util.Inv.pathContains(player.getOffhandItem(), "shield");
		LivingEntity near = shield ? enemies.nearest(player, range.get(), TargetFilter.Distance.EYE_TO_POSITION) : null;
		if (legit.get()) {
			if (near != null && (!player.hasLineOfSight(near) || !facingYou(near, player) || mc.options.keyAttack.isDown())) {
				near = null;
			}
			if (near == null) {
				reacting = false;
			} else if (!reacting) {
				reacting = true;
				reaction.startMillis(nz.temple.client.util.Human.reactionMs());
			}
			Keys.set(mc.options.keyUse, near != null && reaction.ready());
			return;
		}
		Keys.set(mc.options.keyUse, near != null);
	}

	private static boolean facingYou(LivingEntity enemy, LocalPlayer you) {
		net.minecraft.world.phys.Vec3 look = enemy.getLookAngle();
		net.minecraft.world.phys.Vec3 to = you.getEyePosition().subtract(enemy.getEyePosition()).normalize();
		return look.dot(to) > 0.5;
	}

	@Override
	protected void onDisable() {
		Keys.release(Minecraft.getInstance().options.keyUse);
	}
}
