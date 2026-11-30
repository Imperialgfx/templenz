package nz.temple.client.modules.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import nz.temple.event.TickEvent;
import nz.temple.module.Category;
import nz.temple.module.Module;
import nz.temple.setting.BoolSetting;
import nz.temple.setting.NumberSetting;

import java.util.ArrayList;
import java.util.List;

public final class Reach extends Module {
	private static final double VANILLA = 3.0;
	private static final double SERVER_LIMIT = 5.8;
	private static final double HIT_FROM = 2.5;
	private static final double SAMPLE = 0.3;
	private static volatile Reach instance;

	private final NumberSetting range;
	private final BoolSetting infinite;
	private final NumberSetting maxDistance;
	private final NumberSetting step;

	public Reach() {
		super("Reach", Category.COMBAT, "Increases how far you can hit entities. Hits past 6 blocks are paperclipped: you are moved to "
				+ "the target and back on the server for the hit only.");
		instance = this;
		range = add(new NumberSetting("Range", 3.6, 1, 10, 0.1, " m")
				.describe("Entity reach distance. Vanilla is 3 blocks. Past 6 blocks hits are paperclipped."));
		infinite = add(new BoolSetting("Infinite", false)
				.describe("Hits anything you can see up to Max distance, paperclipping every hit past 6 blocks."));
		maxDistance = add(new NumberSetting("Max distance", 64, 10, 200, 1, " m")
				.describe("Furthest hit in Infinite mode.")
				.visibleWhen(infinite::get));
		step = add(new NumberSetting("Step", 9, 2, 9.9, 0.1, " m")
				.describe("Distance moved per packet when paperclipping. Servers reject steps of 10 blocks or more; lower is safer "
						+ "but sends more packets."));
		range.addListener(this::apply);
		infinite.addListener(this::apply);
		maxDistance.addListener(this::apply);
		on(TickEvent.class, e -> apply());
	}

	public static Reach instance() {
		return instance;
	}

	private double reach() {
		return infinite.get() ? maxDistance.get() : range.get();
	}

	private void apply() {
		AttributeInstance attr = attribute();
		if (attr != null && isEnabled()) {
			attr.setBaseValue(reach());
		}
	}

	@Override
	protected void onDisable() {
		AttributeInstance attr = attribute();
		if (attr != null) {
			attr.setBaseValue(VANILLA);
		}
	}

	private static AttributeInstance attribute() {
		LocalPlayer player = Minecraft.getInstance().player;
		return player == null ? null : player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
	}

	private List<Vec3> back;

	public boolean beforeAttack(LocalPlayer p, Entity target) {
		back = null;
		if (!isEnabled()) {
			return false;
		}
		Vec3 eye = p.getEyePosition();
		AABB box = target.getBoundingBox();
		double distance = Math.sqrt(box.distanceToSqr(eye));
		if (distance <= SERVER_LIMIT || distance > reach() + 1) {
			return false;
		}
		List<Vec3> path = path(p, target);
		if (path == null) {
			return false;
		}
		send(p, path);
		List<Vec3> reverse = new ArrayList<>(path.size());
		for (int i = path.size() - 2; i >= 0; i--) {
			reverse.add(path.get(i));
		}
		reverse.add(p.position());
		back = reverse;
		return true;
	}

	public void afterAttack(LocalPlayer p) {
		if (back != null) {
			List<Vec3> path = back;
			back = null;
			send(p, path);
		}
	}

	private static void send(LocalPlayer p, List<Vec3> points) {
		boolean collision = p.horizontalCollision;
		nz.temple.client.modules.movement.NoFall.untouched(() -> {
			for (Vec3 v : points) {
				p.connection.send(new ServerboundMovePlayerPacket.Pos(v.x, v.y, v.z, false, collision));
			}
		});
	}

	private List<Vec3> path(LocalPlayer p, Entity target) {
		Vec3 start = p.position();
		Vec3 end = standingSpot(p, target);
		if (end == null) {
			return null;
		}
		List<Vec3> straight = new ArrayList<>();
		if (segment(p, start, end, straight)) {
			return straight;
		}
		double top = Math.max(start.y, end.y);
		for (int lift = 2; lift <= 24; lift += 2) {
			double y = top + lift;
			Vec3 up = new Vec3(start.x, y, start.z);
			Vec3 over = new Vec3(end.x, y, end.z);
			List<Vec3> route = new ArrayList<>();
			if (segment(p, start, up, route) && segment(p, up, over, route) && segment(p, over, end, route)) {
				return route;
			}
		}
		return null;
	}

	private static Vec3 standingSpot(LocalPlayer p, Entity target) {
		Vec3 t = target.position();
		Vec3 toYou = p.position().subtract(t);
		Vec3 flat = new Vec3(toYou.x, 0, toYou.z);
		Vec3 dir = flat.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : flat.normalize();
		for (double d = HIT_FROM; d >= 0.6; d -= 0.4) {
			for (double dy : new double[] {0, 1, -1, 2}) {
				Vec3 spot = new Vec3(t.x + dir.x * d, t.y + dy, t.z + dir.z * d);
				if (free(p, spot)) {
					return spot;
				}
			}
		}
		return null;
	}

	private boolean segment(LocalPlayer p, Vec3 a, Vec3 b, List<Vec3> out) {
		Vec3 d = b.subtract(a);
		double length = d.length();
		if (length < 1e-4) {
			return true;
		}
		int samples = (int) Math.ceil(length / SAMPLE);
		for (int i = 1; i <= samples; i++) {
			if (!free(p, a.add(d.scale((double) i / samples)))) {
				return false;
			}
		}
		int steps = (int) Math.ceil(length / step.get());
		for (int i = 1; i <= steps; i++) {
			out.add(a.add(d.scale((double) i / steps)));
		}
		return true;
	}

	private static boolean free(LocalPlayer p, Vec3 at) {
		AABB box = p.getBoundingBox().move(at.subtract(p.position()));
		return p.level().noCollision(p, box);
	}
}
