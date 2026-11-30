package nz.temple.client.modules.render;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import nz.temple.client.TempleNzClient;
import nz.temple.client.util.DetachedCamera;
import nz.temple.event.TickEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.NumberSetting;

public final class Freecam extends Module {
	private final NumberSetting speed;
	private final BoolSetting hideHand;
	private final BoolSetting staySneaked;
	private final BoolSetting mining;
	private final BoolSetting scrollSpeed;

	public Freecam() {
		super("Freecam", Category.RENDER, "Moves the camera freely through loaded terrain while your body stays in place. WASD moves, Space "
				+ "and Shift go up and down, sprint triples speed, the scroll wheel changes speed.");
		speed = add(new NumberSetting("Speed", 0.6, 0.1, 3, 0.1, " b/t").describe("Camera speed."));
		scrollSpeed = add(new BoolSetting("Scroll changes speed", true)
				.describe("Scrolling up or down while the camera is detached changes Speed instead of the hotbar slot."));
		hideHand = add(new BoolSetting("Hide hand", true)
				.describe("Hides your hand and held item while the camera is detached."));
		staySneaked = add(new BoolSetting("Keep body sneaked", true)
				.describe("Keeps sending the sneak state while the camera is detached, so your body stays crouched."));
		mining = add(new BoolSetting("Allow mining", true)
				.describe("Attack still mines: your body breaks the block it was looking at when the camera detached, "
						+ "so you can dig down while watching from elsewhere."));
		on(TickEvent.class, e -> {
			DetachedCamera.hideHand(hideHand.get());
			DetachedCamera.staySneaking(staySneaked.get());
			DetachedCamera.allowMining(mining.get());
			DetachedCamera.tick(this, speed.get());
		});
	}

	@Override
	protected void onEnable() {
		DetachedCamera.hideHand(hideHand.get());
		DetachedCamera.staySneaking(staySneaked.get());
		DetachedCamera.allowMining(mining.get());
		DetachedCamera.begin(this, true);
	}

	@Override
	protected void onDisable() {
		DetachedCamera.end(this);
	}

	public static boolean scroll(double amount) {
		Freecam m = TempleNzClient.module(Freecam.class);
		Minecraft mc = Minecraft.getInstance();
		if (m == null || !m.isEnabled() || !m.scrollSpeed.get() || !DetachedCamera.freecam() || mc.gui.screen() != null || amount == 0) {
			return false;
		}
		m.speed.set(m.speed.get() + Math.signum(amount) * m.speed.step());
		Component text = Component.literal("Freecam speed " + m.speed.display());
		//? if >=26 {
		mc.gui.hud.setOverlayMessage(text, false);
		//?} else {
		/*mc.gui.setOverlayMessage(text, false);
		*///?}
		return true;
	}
}
