package nz.temple.client.modules.player;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import nz.temple.client.util.Hotbar;
import nz.temple.client.util.Inv;
import nz.temple.event.TickEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.NumberSetting;
import nz.temple.util.TickCooldown;

public final class AutoMend extends Module {
	private final nz.temple.setting.BoolSetting legit;
	private final NumberSetting delay;
	private final TickCooldown cooldown = new TickCooldown();
	private Hotbar.Swap home;

	public AutoMend() {
		super("Auto Mend", Category.PLAYER, "Throws experience bottles while you sneak to repair Mending gear.");
		legit = add(new nz.temple.setting.BoolSetting("Legit", false)
				.describe("Switches to the bottles normally, looks at your feet and throws them at an uneven pace while you sneak, then "
						+ "switches back."));
		delay = add(new NumberSetting("Throw delay", 4, 1, 20, 1, " t")
				.describe("Ticks between throws."));
		on(TickEvent.class, e -> tick());
	}

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player != null && home != null && !player.isShiftKeyDown()) {
			Hotbar.restore(home);
			home = null;
		}
		if (player == null || mc.gameMode == null || !player.isShiftKeyDown() || cooldown.waiting()) {
			return;
		}
		if (legit.get()) {
			int slot = Hotbar.find(player, "experience_bottle");
			if (slot < 0) {
				return;
			}
			if (home == null && Hotbar.selected(player) != slot) {
				home = Hotbar.remember(player);
			}
			if (nz.temple.client.util.LegitAim.useToward(player, slot, player.position(), 40, 10)
					== nz.temple.client.util.LegitAim.Step.DONE) {
				cooldown.start(Math.max(delay.getInt(), nz.temple.client.util.Human.ticks(4, 7)));
			}
			return;
		}
		int slot = Hotbar.find(player, s -> Inv.pathContains(s, "experience_bottle"));
		if (slot >= 0) {
			try (Hotbar.Swap bottles = Hotbar.swap(player, slot)) {
				mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
			}
			cooldown.start(delay.getInt());
		}
	}
}
