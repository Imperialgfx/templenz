package nz.temple.client.modules.combat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import nz.temple.client.util.Hotbar;
import nz.temple.client.util.Inv;
import nz.temple.event.TickEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;

public final class ShieldBreaker extends Module {
	private final BoolSetting legit;
	private Hotbar.Swap held;
	private int calm;

	public ShieldBreaker() {
		super("Shield Breaker", Category.COMBAT, "Switches to an axe in your hotbar when you attack a player who is blocking, then switches "
				+ "back.");
		legit = add(new BoolSetting("Legit", false)
				.describe("Switches to the axe normally and keeps it until the shield is disabled, then switches back shortly after, "
						+ "instead of swapping within a single tick."));
		on(TickEvent.class, e -> tick());
	}

	public Hotbar.Swap select(LocalPlayer p, Entity target, boolean tellServer) {
		if (!isEnabled() || !(target instanceof LivingEntity living) || !living.isUsingItem()
				|| !living.getUseItem().is(Items.SHIELD)) return null;
		int axe = Hotbar.find(p, s -> Inv.path(s).endsWith("_axe"));
		if (axe < 0) {
			return null;
		}
		if (legit.get()) {
			if (Hotbar.selected(p) != axe && held == null) {
				held = Hotbar.remember(p);
			}
			calm = 0;
			p.getInventory().setSelectedSlot(axe);
			return null;
		}
		return Hotbar.swap(p, axe, tellServer);
	}

	private void tick() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || held == null) {
			return;
		}
		boolean blocking = Minecraft.getInstance().crosshairPickEntity instanceof LivingEntity l && l.isUsingItem()
				&& l.getUseItem().is(Items.SHIELD);
		calm = blocking ? 0 : calm + 1;
		if (calm > 12) {
			Hotbar.restore(held);
			held = null;
		}
	}

	@Override
	protected void onDisable() {
		Hotbar.restore(held);
		held = null;
	}
}
