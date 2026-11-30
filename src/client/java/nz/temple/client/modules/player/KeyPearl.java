package nz.temple.client.modules.player;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import nz.temple.client.util.DetachedCamera;
import nz.temple.client.util.Hotbar;
import nz.temple.client.util.LegitAim;
import nz.temple.event.TickEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;

public final class KeyPearl extends Module {
	private final BoolSetting legit;
	private Hotbar.Swap home;
	private int returnAt;
	private int startedAt;

	public KeyPearl() {
		super("Key Pearl", Category.PLAYER, "Throws an ender pearl from your hotbar in your look direction and switches back. Bind it to a "
				+ "key.");
		legit = add(new BoolSetting("Legit", false)
				.describe("Switches to the pearl normally, throws it the next tick and switches back shortly after, instead of doing all "
						+ "three in one tick."));
		on(TickEvent.class, e -> tick());
	}

	@Override
	protected void onEnable() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gameMode == null || mc.gui.screen() != null || DetachedCamera.freecam()) {
			setEnabled(false);
			return;
		}
		if (legit.get()) {
			home = Hotbar.remember(mc.player);
			returnAt = 0;
			startedAt = mc.player.tickCount;
			return;
		}
		int pearl = Hotbar.find(mc.player, s -> s.is(Items.ENDER_PEARL));
		if (pearl >= 0) {
			try (Hotbar.Swap swap = Hotbar.swap(mc.player, pearl, true)) {
				mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
			}
		}
		setEnabled(false);
	}

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (!legit.get() || mc.player == null || home == null) {
			return;
		}
		if (returnAt == 0) {
			int slot = Hotbar.find(mc.player, "ender_pearl");
			LegitAim.Step step = LegitAim.useToward(mc.player, slot, null, 0, 0);
			if (step != LegitAim.Step.WORKING || mc.player.tickCount - startedAt > 20) {
				returnAt = mc.player.tickCount + nz.temple.client.util.Human.ticks(3, 7);
			}
			return;
		}
		if (mc.player.tickCount >= returnAt) {
			Hotbar.restore(home);
			home = null;
			setEnabled(false);
		}
	}
}
