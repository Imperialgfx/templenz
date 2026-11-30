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

public final class AutoGapple extends Module {
	private final nz.temple.setting.BoolSetting legit;
	private final NumberSetting health;
	private Hotbar.Swap held;
	private int startAt;

	public AutoGapple() {
		super("Auto Gapple", Category.PLAYER, "Eats a golden apple when your health is low.");
		legit = add(new nz.temple.setting.BoolSetting("Legit", false)
				.describe("Switches to the golden apple normally, waits a short reaction delay, then eats it by holding your use key."));
		health = add(new NumberSetting("Health", 12, 2, 19, 1, " hp")
				.describe("Eats a golden apple at or below this health."));
		on(TickEvent.class, e -> tick());
	}

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || mc.gameMode == null) {
			return;
		}
		if (player.isUsingItem()) {
			if (legit.get() && held != null) {
				nz.temple.client.util.Keys.press(mc.options.keyUse, 2);
			}
			if (player.getHealth() > health.get() + 4 && held != null) {
				player.stopUsingItem();
				Hotbar.restore(held);
				held = null;
			}
			return;
		}
		if (held != null && player.getHealth() > health.get()) {
			if (legit.get()) {
				nz.temple.client.util.Keys.release(mc.options.keyUse);
			}
			Hotbar.restore(held);
			held = null;
		}
		if (player.getHealth() > health.get()) {
			return;
		}
		int slot = Hotbar.find(player, s -> Inv.pathContains(s, "golden_apple"));
		if (slot < 0) {
			return;
		}
		if (legit.get()) {
			if (Hotbar.selected(player) != slot) {
				held = Hotbar.swap(player, held, slot);
				startAt = player.tickCount + nz.temple.client.util.Human.reactionTicks();
				return;
			}
			if (player.tickCount < startAt) {
				return;
			}
			nz.temple.client.util.Keys.press(mc.options.keyUse, 2);
			mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
			return;
		}
		held = Hotbar.swap(player, held, slot);
		mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
	}

	@Override
	protected void onDisable() {
		if (held != null) {
			LocalPlayer player = Minecraft.getInstance().player;
			if (player != null && player.isUsingItem()) {
				player.stopUsingItem();
			}
			Hotbar.restore(held);
			held = null;
		}
	}
}
