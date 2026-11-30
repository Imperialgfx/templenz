package nz.temple.client.modules.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import nz.temple.client.TempleNzClient;
import nz.temple.event.PreTickEvent;
import nz.temple.event.TickEvent;
import nz.temple.event.WorldLeaveEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.ModeSetting;
import nz.temple.setting.NumberSetting;

import java.util.List;

public final class Velocity extends Module {
	private final ModeSetting mode;
	private final NumberSetting horizontal;
	private final NumberSetting vertical;
	private final NumberSetting chance;
	private final BoolSetting explosions;
	private boolean jumpQueued;
	private final BoolSetting legit;
	private int lastHurt;
	private final Object grim;
	private LocalPlayer owner;
	private int jumpTick;

	public Velocity() {
		super("Velocity", Category.COMBAT, "Changes the knockback you take from hits and explosions.");
		legit = add(new BoolSetting("Legit", false)
				.describe("Takes full knockback and reduces it by jumping as it lands, the way players do manually, occasionally missing "
						+ "the timing. Explosions are not affected."));
		mode = add(new ModeSetting("Mode", List.of("Scale", "Cancel", "Jump reset", "Tick", "Grim"), "Scale")
				.describe("Scale reduces knockback by the percentages below. Cancel ignores it completely. Jump reset takes full knockback "
						+ "and jumps as it lands. Tick scales your motion once on the tick you are hurt, for servers that send knockback "
						+ "differently. Grim takes only reductions Grim allows: a jump as the hit lands, a sprint hit on whoever is under "
						+ "your crosshair (which keeps 60%), and a little less while players or mobs are touching you."));
		horizontal = add(new NumberSetting("Horizontal", 90, 0, 100, 1, "%")
				.describe("Horizontal knockback kept. 0% removes it.")
				.visibleWhen(() -> mode.is("Scale") || mode.is("Tick")));
		vertical = add(new NumberSetting("Vertical", 100, 0, 100, 1, "%")
				.describe("Vertical knockback kept. Lower it to avoid being comboed into the air.")
				.visibleWhen(() -> mode.is("Scale") || mode.is("Tick")));
		chance = add(new NumberSetting("Chance", 100, 0, 100, 5, "%")
				.describe("How often it applies. Below 100 some hits are taken in full, which looks more natural."));
		explosions = add(new BoolSetting("Explosions", true)
				.describe("Also changes knockback from explosions (crystals, TNT, beds).")
				.visibleWhen(() -> !mode.is("Tick") && !mode.is("Jump reset") && (!mode.is("Grim"))));
		hideWhenLegit(legit, mode, horizontal, vertical, chance, explosions);
		on(TickEvent.class, e -> tick());
		grim = new VelocityGrim();
		on(PreTickEvent.class, e -> {
			Minecraft mc = Minecraft.getInstance();
			LocalPlayer player = mc.player;
			if (owner != player) {
				reset();
				owner = player;
			}
			if (jumpQueued) {
				jumpQueued = false;
				if (player != null && player.tickCount - jumpTick <= 2 && player.isAlive() && player.onGround()
						&& mc.gui.screen() == null) {
					nz.temple.client.util.Keys.press(mc.options.keyJump, 1);
				}
			}
			((VelocityGrim) grim).preTick(mode.is("Grim") && !legit.get());
		});
		on(WorldLeaveEvent.class, e -> reset());
	}

	private static Velocity active() {
		var modules = TempleNzClient.modules();
		Velocity v = modules == null ? null : modules.get(Velocity.class);
		return v != null && v.isEnabled() ? v : null;
	}

	public static Vec3 knockback(Vec3 incoming, LocalPlayer player) {
		Velocity v = active();
		if (v != null && v.owner != player) {
			v.reset();
			v.owner = player;
		}
		if (v != null && v.legit.get()) {
			v.jumpQueued = player.onGround() && nz.temple.client.util.Human.chance(0.85);
			v.jumpTick = player.tickCount;
			return incoming;
		}
		if (v == null || !v.roll()) {
			return incoming;
		}
		if (v.mode.is("Grim")) {
			return ((VelocityGrim) v.grim).knockback(incoming, player);
		}
		return switch (v.mode.get()) {
			case "Scale" -> v.scale(incoming);
			case "Cancel" -> player.getDeltaMovement();
			case "Jump reset" -> {
				v.jumpQueued = player.onGround();
				v.jumpTick = player.tickCount;
				yield incoming;
			}
			default -> incoming;
		};
	}

	public static Vec3 explosion(Vec3 push) {
		Velocity v = active();
		if (v == null || v.legit.get() || !v.explosions.get() || !v.roll()) {
			return push;
		}
		return switch (v.mode.get()) {
			case "Scale" -> v.scale(push);
			case "Cancel" -> Vec3.ZERO;
			default -> push;
		};
	}

	private Vec3 scale(Vec3 v) {
		return new Vec3(v.x * horizontal.get() / 100.0, v.y * vertical.get() / 100.0, v.z * horizontal.get() / 100.0);
	}

	private boolean roll() {
		return chance.get() >= 100 || Math.random() * 100 < chance.get();
	}

	private void tick() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) {
			return;
		}
		boolean freshHit = player.hurtTime > 0 && player.hurtTime > lastHurt;
		lastHurt = player.hurtTime;
		if (!legit.get() && mode.is("Tick") && freshHit && roll()) {
			player.setDeltaMovement(scale(player.getDeltaMovement()));
		}
	}

	@Override
	protected void onDisable() {
		reset();
	}

	private void reset() {
		jumpQueued = false;
		lastHurt = 0;
		jumpTick = 0;
		owner = null;
		((VelocityGrim) grim).reset();
	}
}
